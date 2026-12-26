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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.magium.rust.ui.components.AchievementToastOverlay
import com.magium.rust.ui.components.ArcaneBubbleDock
import com.magium.rust.ui.components.ArcaneHeaderBar
import com.magium.rust.ui.screens.*
import com.magium.rust.ui.theme.LocalMagiumPalette
import com.magium.rust.ui.theme.MagiumTheme
import com.magium.rust.ui.theme.paletteById
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: MagiumViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.state.collectAsState()
            val settings = uiState.snapshot?.settings
            val themeId = settings?.theme ?: "obsidian-grimoire"
            val locale = settings?.locale ?: "en"
            val keepScreenOn = settings?.keepScreenOn ?: false
            val palette = paletteById(themeId)

            LaunchedEffect(palette.isDark) {
                val barStyle = if (palette.isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            LaunchedEffect(keepScreenOn) {
                if (keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            val layoutDir = if (locale == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                MagiumTheme(themeId = themeId) {
                    MagiumAppRoot(uiState = uiState, viewModel = viewModel)
                }
            }
        }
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
    var showQuickReaderSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var dockExpanded by remember { mutableStateOf(false) }

    // Predictive Back navigation: collapse dock first, then Settings/About -> Menu, else -> Story
    BackHandler(enabled = dockExpanded || uiState.currentTab != MagiumTab.STORY) {
        when {
            dockExpanded -> dockExpanded = false
            uiState.currentTab == MagiumTab.SETTINGS || uiState.currentTab == MagiumTab.ABOUT ->
                viewModel.navigate(MagiumTab.MENU)
            else -> viewModel.navigate(MagiumTab.STORY)
        }
    }

    // Status & error snackbars
    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        val msg = uiState.errorMessage ?: uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearStatus()
        }
    }

    // Auto-dismiss achievement toast queue cleanly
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(p.backgroundAccent, p.background, p.background),
                ),
            ),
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

            // Story header: "Magium" in Serif above, "Book X - Chapter Y" cleanly below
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
                    // Extra bottom room so scrolling content clears the floating bubble comfortably
                    val bottomPad = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 72.dp)
                    when (uiState.currentTab) {
                        MagiumTab.STORY -> StoryScreen(
                            scene = activeScene,
                            settings = snap.settings,
                            locales = snap.locales,
                            history = snap.history,
                            isTranslating = uiState.isTranslating,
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
                            hasCheckpoint = activeScene.hasCheckpoint,
                            hasQuickSave = activeScene.hasQuickSave,
                            sceneHeader = activeScene.header,
                            bottomContentPadding = bottomPad,
                            onNavigate = { viewModel.navigate(it) },
                            onNewGame = { viewModel.newGame() },
                            onQuickLoad = { viewModel.quickLoad() },
                            onLoadCheckpoint = { viewModel.loadCheckpoint() },
                        )
                        MagiumTab.SETTINGS -> SettingsScreen(
                            settings = snap.settings,
                            locales = snap.locales,
                            ui = snap.ui,
                            bottomContentPadding = bottomPad,
                            onUpdateSettings = { viewModel.updateSettings(it) },
                            onActivateCheatMode = { viewModel.activateCheatMode() },
                        )
                        MagiumTab.ABOUT -> AboutScreen(
                            ui = snap.ui,
                            bottomContentPadding = bottomPad,
                        )
                    }

                    // Collapsible Floating Bubble Dock overlaid cleanly at bottom
                    ArcaneBubbleDock(
                        currentTab = uiState.currentTab,
                        availablePoints = activeScene.availablePoints,
                        ui = snap.ui,
                        hapticsEnabled = snap.settings.hapticsEnabled,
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
    }
}
