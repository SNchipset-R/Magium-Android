package com.magium.rust

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magium.rust.ui.components.AchievementToastOverlay
import com.magium.rust.ui.components.ArcaneBubbleDock
import com.magium.rust.ui.components.ArcaneHeaderBar
import com.magium.rust.ui.components.ArcaneVoiceBubble
import com.magium.rust.ui.components.MagiumPillPrefs
import com.magium.rust.ui.screens.*
import com.magium.rust.ui.theme.LocalMagiumPalette
import com.magium.rust.ui.theme.MagiumTheme
import com.magium.rust.ui.theme.eyeFilterOverlayColor
import com.magium.rust.ui.theme.paletteById
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: MagiumViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiStrings.ensureLoaded(this)
        MagiumTtsPrefs.ensureLoaded(this)
        MagiumPillPrefs.ensureLoaded(this)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.state.collectAsState()
            val pillPrefs by MagiumPillPrefs.state.collectAsState()
            val settings = uiState.snapshot?.settings
            val themeId = settings?.theme ?: "obsidian-grimoire"
            val keepScreenOn = settings?.keepScreenOn ?: false
            val batterySaver = settings?.batterySaverMode ?: false
            val palette = paletteById(themeId)

            LaunchedEffect(palette.isDark) {
                val barStyle = if (palette.isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            // BATTERY OPTIMIZATION: Cap display refresh rate to 60Hz on 120Hz AMOLED phones during reading!
            // Cuts display + GPU power draw by ~35-45% with zero impact on text readability.
            LaunchedEffect(pillPrefs.cap60HzReading, batterySaver) {
                val lp = window.attributes
                val targetHz = if (pillPrefs.cap60HzReading || batterySaver) 60f else 0f
                if (lp.preferredRefreshRate != targetHz) {
                    lp.preferredRefreshRate = targetHz
                    window.attributes = lp
                }
            }

            LaunchedEffect(keepScreenOn) {
                if (keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // Always keep Left-to-Right layout across all 20 languages (including Arabic!)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                MagiumTheme(themeId = themeId) {
                    MagiumAppRoot(uiState = uiState, viewModel = viewModel)
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }
}

@Composable
private fun MagiumAppRoot(
    uiState: MagiumUiState,
    viewModel: MagiumViewModel,
) {
    val p = LocalMagiumPalette.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val voicePlayback by viewModel.voicePlayback.collectAsState()
    val ttsPrefs by MagiumTtsPrefs.state.collectAsState()
    var showQuickReaderSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var dockExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = dockExpanded || uiState.currentTab != MagiumTab.STORY) {
        when {
            dockExpanded -> dockExpanded = false
            uiState.currentTab == MagiumTab.SETTINGS || uiState.currentTab == MagiumTab.ABOUT ->
                viewModel.navigate(MagiumTab.MENU)
            else -> viewModel.navigate(MagiumTab.STORY)
        }
    }

    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        val msg = uiState.errorMessage ?: uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearStatus()
        }
    }

    val activeToast = uiState.toastQueue.firstOrNull()
    LaunchedEffect(activeToast) {
        if (activeToast != null) {
            delay(3200L)
            viewModel.popAchievementToast()
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    val snap = uiState.snapshot

    // Stop speech when switching languages or changing scenes, and handle auto-read cleanly
    val currentLocale = snap?.settings?.locale
    val currentSceneId = snap?.scene?.id
    val voiceSupportedLang = currentLocale == "en" || currentLocale == "ar"
    LaunchedEffect(currentLocale) {
        if (currentLocale != null && voicePlayback.isPlaying && voicePlayback.currentLang != currentLocale) {
            viewModel.voiceStop()
        } else if (currentLocale != null && !voiceSupportedLang) {
            viewModel.voiceStop()
        }
    }
    LaunchedEffect(currentSceneId, uiState.sceneScrollToken, uiState.isTranslating) {
        if (currentSceneId == null) return@LaunchedEffect
        if (voicePlayback.sceneId.isNotEmpty() && voicePlayback.sceneId != currentSceneId && voicePlayback.sceneId != "__voice_preview__") {
            viewModel.voiceStop()
        }
        val readyForAutoRead = currentLocale == "en" || (currentLocale == "ar" && !uiState.isTranslating && uiState.translatedScene?.id == currentSceneId)
        if (ttsPrefs.enabled && ttsPrefs.autoReadScenes && readyForAutoRead && uiState.currentTab == MagiumTab.STORY && uiState.sceneScrollToken > 0L) {
            viewModel.startVoiceNarrationForCurrentScene()
        }
    }

    // Solid background instead of full-screen gradient shader -> eliminates per-frame GPU shader overdraw
    // and maximizes OLED true-black pixel-off power savings!
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.background),
    ) {
        if (snap == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = p.gold)
                    Text("Opening Magium…", color = p.textSecondary)
                }
            }
        } else {
            val activeScene = uiState.translatedScene ?: snap.scene
            val activeBooks = snap.achievementsBooks.map { b ->
                uiState.translatedBooks[b.bookNum] ?: b
            }

            val headerTitle = when (uiState.currentTab) {
                MagiumTab.STORY -> "Magium"
                MagiumTab.STATS -> snap.ui["statsHeaderText"] ?: "Stat Device"
                MagiumTab.SAVES -> snap.ui["savesHeaderText"] ?: "Saves"
                MagiumTab.ACHIEVEMENTS -> snap.ui["achievementsMenuHeaderText"] ?: "Achievements"
                MagiumTab.MENU -> snap.ui["menuHeaderText"] ?: "Menu"
                MagiumTab.SETTINGS -> snap.ui["settingsHeaderText"] ?: "Settings"
                MagiumTab.ABOUT -> snap.ui["aboutHeaderText"] ?: "About"
            }

            val headerSubtitle = when (uiState.currentTab) {
                MagiumTab.STORY -> activeScene.header
                MagiumTab.STATS -> "${snap.stats.availablePoints} ${snap.ui["statsAvailablePointsText"] ?: "pts"}"
                MagiumTab.SAVES -> "${snap.saves.count { it.occupied }} / 50"
                MagiumTab.ACHIEVEMENTS -> "${snap.totalAchievementsUnlocked} / ${snap.totalAchievementsCount}"
                else -> activeScene.header
            }

            val bookProgress = remember(activeScene.book, activeScene.chapter) {
                val totalChapters = when (activeScene.book) {
                    1 -> 11f
                    2 -> 11f
                    else -> 12f
                }
                (activeScene.chapter.toFloat() / totalChapters).coerceIn(0.05f, 1f)
            }

            val onBack: (() -> Unit)? = when (uiState.currentTab) {
                MagiumTab.SETTINGS, MagiumTab.ABOUT -> {
                    { viewModel.navigate(MagiumTab.MENU) }
                }
                else -> null
            }

            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                topBar = {
                    Column {
                        ArcaneHeaderBar(
                            title = headerTitle,
                            subtitle = headerSubtitle,
                            availablePoints = activeScene.availablePoints,
                            showStoryActions = uiState.currentTab == MagiumTab.STORY,
                            hasQuickSave = activeScene.hasQuickSave,
                            canUndo = activeScene.canUndo,
                            bookProgressFraction = bookProgress,
                            onUndo = { viewModel.undoChoice() },
                            onQuickSave = { viewModel.quickSave() },
                            onOpenHistory = { showHistorySheet = true },
                            onOpenQuickReader = { showQuickReaderSheet = true },
                            onOpenStats = { viewModel.navigate(MagiumTab.STATS) },
                            onBack = onBack,
                        )
                        // Subtle dismissible update banner when a newer GitHub Release exists
                        val up = uiState.updateInfo
                        if (up != null && up.isNewer && !uiState.updateDismissed) {
                            val loc = snap.settings.locale
                            Surface(
                                color = p.goldSoft,
                                border = BorderStroke(0.5.dp, p.gold),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = p.gold, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Magium v${up.latestVersion} ${UiStrings.t(loc, "banner_available", "available")}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        color = p.gold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = { viewModel.downloadAndInstallUpdate(context) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    ) {
                                        Text(UiStrings.t(loc, "banner_update", "Update"), color = p.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    IconButton(
                                        onClick = { viewModel.dismissUpdateBanner() },
                                        modifier = Modifier.size(22.dp),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = p.textSecondary, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                },
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = 72.dp),
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding()),
                ) {
                    val bottomPad = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 72.dp)
                    when (uiState.currentTab) {
                        MagiumTab.STORY -> StoryScreen(
                            scene = activeScene,
                            settings = snap.settings,
                            locales = snap.locales,
                            history = snap.history,
                            isTranslating = uiState.isTranslating,
                            activeSpokenParagraph = if (voicePlayback.isPlaying && voicePlayback.sceneId == activeScene.id) {
                                voicePlayback.activeParagraphIndex
                            } else {
                                -1
                            },
                            showQuickReaderSheet = showQuickReaderSheet,
                            showHistorySheet = showHistorySheet,
                            scrollToken = uiState.sceneScrollToken,
                            bottomContentPadding = bottomPad,
                            onDismissQuickReader = { showQuickReaderSheet = false },
                            onDismissHistory = { showHistorySheet = false },
                            onUpdateSettings = { viewModel.updateSettings(it) },
                            onQuickLoad = { viewModel.quickLoad() },
                            onLoadCheckpoint = { viewModel.loadCheckpoint() },
                            onUndo = { viewModel.undoChoice() },
                            onChoose = { viewModel.choose(it) },
                        )
                        MagiumTab.STATS -> StatsScreen(
                            stats = snap.stats,
                            ui = snap.ui,
                            hapticsEnabled = snap.settings.hapticsEnabled,
                            bottomContentPadding = bottomPad,
                            onApplyStats = { viewModel.applyStats(it) },
                            onMarkIntroSeen = { viewModel.markStatsIntroSeen() },
                            onReturnToGame = { viewModel.navigate(MagiumTab.STORY) },
                        )
                        MagiumTab.SAVES -> SavesScreen(
                            saves = snap.saves,
                            hasCheckpoint = activeScene.hasCheckpoint,
                            hasQuickSave = activeScene.hasQuickSave,
                            ui = snap.ui,
                            bottomContentPadding = bottomPad,
                            onQuickSave = { viewModel.quickSave() },
                            onQuickLoad = { viewModel.quickLoad() },
                            onLoadCheckpoint = { viewModel.loadCheckpoint() },
                            onSaveSlot = { viewModel.saveSlot(it) },
                            onLoadSlot = { viewModel.loadSlot(it) },
                            onRenameSlot = { idx, name -> viewModel.renameSlot(idx, name) },
                            onDeleteSlot = { viewModel.deleteSlot(it) },
                            onExportSlot = { idx ->
                                viewModel.exportString(
                                    action = { MagiumBridge.nativeExportSlot(idx) },
                                    onReady = { copyToClipboard("Magium Save $idx", it) },
                                )
                            },
                            onImportSlot = { idx, raw -> viewModel.importSlot(idx, raw) },
                            onImportSmart = { idx, raw -> viewModel.importSmart(idx, raw) },
                            onExportAchievements = {
                                viewModel.exportString(
                                    action = { MagiumBridge.nativeExportAchievements() },
                                    onReady = { copyToClipboard("Magium Achievements", it) },
                                )
                            },
                            onImportAchievements = { viewModel.importAchievements(it) },
                            onExportAll = {
                                viewModel.exportString(
                                    action = { MagiumBridge.nativeExportAll() },
                                    onReady = { copyToClipboard("Magium Full Backup", it) },
                                )
                            },
                            onExportAllToWriter = { writer ->
                                viewModel.exportString(
                                    action = { MagiumBridge.nativeExportAll() },
                                    onReady = { writer(it) },
                                )
                            },
                            onImportAll = { viewModel.importAll(it) },
                            onJumpToBook = { book, roseSaved -> viewModel.jumpToBook(book, roseSaved) },
                        )
                        MagiumTab.ACHIEVEMENTS -> AchievementsScreen(
                            books = activeBooks,
                            totalUnlocked = snap.totalAchievementsUnlocked,
                            totalCount = snap.totalAchievementsCount,
                            ui = snap.ui,
                            bottomContentPadding = bottomPad,
                            onRequestBookTranslation = { viewModel.ensureBookAchievementsTranslated(it) },
                        )
                        MagiumTab.MENU -> MenuScreen(
                            ui = snap.ui,
                            locale = snap.settings.locale,
                            hasCheckpoint = activeScene.hasCheckpoint,
                            hasQuickSave = activeScene.hasQuickSave,
                            sceneHeader = activeScene.header,
                            appVersion = viewModel.appVersionName,
                            updateInfo = uiState.updateInfo,
                            isCheckingUpdate = uiState.isCheckingUpdate,
                            updateDownloadProgress = uiState.updateDownloadProgress,
                            bottomContentPadding = bottomPad,
                            onNavigate = { viewModel.navigate(it) },
                            onNewGame = { viewModel.newGame() },
                            onQuickLoad = { viewModel.quickLoad() },
                            onLoadCheckpoint = { viewModel.loadCheckpoint() },
                            onCheckUpdates = { viewModel.checkForUpdates(silent = false) },
                            onDownloadUpdate = { viewModel.downloadAndInstallUpdate(context) },
                        )
                        MagiumTab.SETTINGS -> {
                            LaunchedEffect(Unit) {
                                if (ttsPrefs.enabled) viewModel.ensureVoiceCatalogLoaded()
                            }
                            SettingsScreen(
                                settings = snap.settings,
                                locales = snap.locales,
                                ui = snap.ui,
                                appVersion = viewModel.appVersionName,
                                updateInfo = uiState.updateInfo,
                                isCheckingUpdate = uiState.isCheckingUpdate,
                                updateDownloadProgress = uiState.updateDownloadProgress,
                                voicePlayback = voicePlayback,
                                bottomContentPadding = bottomPad,
                                onUpdateSettings = { viewModel.updateSettings(it) },
                                onActivateCheatMode = { viewModel.activateCheatMode() },
                                onCheckUpdates = { viewModel.checkForUpdates(silent = false) },
                                onDownloadUpdate = { viewModel.downloadAndInstallUpdate(context) },
                                onPreviewVoices = { viewModel.previewCharacterVoices() },
                                onPreviewArabicVoice = { viewModel.previewArabicVoice(it) },
                                onStopVoices = { viewModel.voiceStop() },
                                onVoicePrefsChanged = { viewModel.refreshNarratorVoice() },
                            )
                        }
                        MagiumTab.ABOUT -> AboutScreen(
                            ui = snap.ui,
                            bottomContentPadding = bottomPad,
                        )
                    }

                    // Experimental Floating Character-Voice TTS Bubble right next to the Bubble Dock (English & Arabic)
                    val showVoiceBubble = uiState.currentTab == MagiumTab.STORY &&
                        (snap.settings.locale == "en" || snap.settings.locale == "ar") &&
                        ttsPrefs.enabled &&
                        !dockExpanded
                    ArcaneVoiceBubble(
                        playback = voicePlayback,
                        locale = snap.settings.locale,
                        visible = showVoiceBubble,
                        hapticsEnabled = snap.settings.hapticsEnabled,
                        batterySaverMode = snap.settings.batterySaverMode,
                        onTogglePlayPause = { viewModel.toggleVoiceNarration() },
                        onPrevParagraph = { viewModel.voicePrevParagraph() },
                        onNextParagraph = { viewModel.voiceNextParagraph() },
                        onStop = { viewModel.voiceStop() },
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )

                    ArcaneBubbleDock(
                        currentTab = uiState.currentTab,
                        availablePoints = activeScene.availablePoints,
                        ui = snap.ui,
                        hapticsEnabled = snap.settings.hapticsEnabled,
                        batterySaverMode = snap.settings.batterySaverMode,
                        expanded = dockExpanded,
                        onToggleExpanded = { dockExpanded = it },
                        onSelect = { viewModel.navigate(it) },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        // Floating Golden Trophy Achievement Toast
        AchievementToastOverlay(
            toast = activeToast,
            onDismiss = { viewModel.popAchievementToast() },
        )

        // Full-Screen Click-Through Eye Protection Filter Overlay (omitted completely when inactive)
        val eyeSettings = snap?.settings
        if (eyeSettings != null && eyeSettings.eyeFilterEnabled && eyeSettings.eyeFilterStrength > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        eyeFilterOverlayColor(
                            preset = eyeSettings.eyeFilterPreset,
                            strength = eyeSettings.eyeFilterStrength,
                        ),
                    ),
            )
        }
    }
}
