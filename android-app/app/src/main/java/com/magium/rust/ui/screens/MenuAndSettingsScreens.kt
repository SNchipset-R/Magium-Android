package com.magium.rust.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magium.rust.LocaleOptionDto
import com.magium.rust.MagiumTab
import com.magium.rust.MagiumTtsPrefs
import com.magium.rust.R
import com.magium.rust.UiStrings
import com.magium.rust.UpdateInfo
import com.magium.rust.UserSettingsDto
import com.magium.rust.VoicePlaybackState
import com.magium.rust.ui.components.MagiumPillPrefs
import com.magium.rust.ui.theme.AllMagiumFonts
import com.magium.rust.ui.theme.AllMagiumPalettes
import com.magium.rust.ui.theme.LocalMagiumPalette
import com.magium.rust.ui.theme.resolveFontFamily

@Composable
fun MenuScreen(
    ui: Map<String, String>,
    locale: String,
    hasCheckpoint: Boolean,
    hasQuickSave: Boolean,
    sceneHeader: String,
    appVersion: String,
    updateInfo: UpdateInfo?,
    isCheckingUpdate: Boolean,
    updateDownloadProgress: Float?,
    bottomContentPadding: PaddingValues,
    onNavigate: (MagiumTab) -> Unit,
    onNewGame: () -> Unit,
    onQuickLoad: () -> Unit,
    onLoadCheckpoint: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    var showNewGameConfirm by remember { mutableStateOf(false) }

    if (showNewGameConfirm) {
        AlertDialog(
            onDismissRequest = { showNewGameConfirm = false },
            containerColor = p.surfaceElevated,
            title = { Text(ui["menuNewGameText"] ?: "Start New Game?", color = p.textPrimary) },
            text = {
                Text(
                    "Your current unsaved progress will be reset to Book 1 - Chapter 1. Saved slots and unlocked achievements remain safe.",
                    color = p.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNewGameConfirm = false
                        onNewGame()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.failure),
                ) { Text(ui["localeYes"] ?: "Restart") }
            },
            dismissButton = {
                TextButton(onClick = { showNewGameConfirm = false }) { Text(ui["localeNo"] ?: "Cancel", color = p.textSecondary) }
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 18.dp,
                bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero_crest") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.2.dp, p.borderAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black)
                                .border(1.5.dp, p.borderAccent, RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.magium_logo),
                                contentDescription = "Magium",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "MAGIUM",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp,
                            letterSpacing = 4.sp,
                            color = p.gold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "By SNchipset • v$appVersion",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.sp,
                                letterSpacing = 1.1.sp,
                            ),
                            color = p.textPrimary.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = sceneHeader,
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.textSecondary,
                        )
                    }
                }
            }

            if (updateInfo != null && updateInfo.isNewer) {
                item(key = "menu_update_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = p.goldSoft,
                        border = BorderStroke(1.2.dp, p.gold),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = p.gold)
                                Text("${UiStrings.t(locale, "menu_update_ready", "Update Ready")}: v${updateInfo.latestVersion}", style = MaterialTheme.typography.titleMedium, color = p.gold)
                            }
                            Text(updateInfo.changelog.take(220), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp), color = p.textPrimary)
                            if (updateDownloadProgress != null) {
                                LinearProgressIndicator(
                                    progress = { updateDownloadProgress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = p.gold,
                                    trackColor = p.border,
                                )
                            } else {
                                Button(
                                    onClick = onDownloadUpdate,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                                ) {
                                    Text("${UiStrings.t(locale, "updates_download_install", "Download & Install")} v${updateInfo.latestVersion}", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                MenuActionCard(
                    title = ui["menuBackToGameText"] ?: "Back to game",
                    subtitle = sceneHeader,
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    accent = p.gold,
                    onClick = { onNavigate(MagiumTab.STORY) },
                )
            }
            if (hasQuickSave) {
                item {
                    MenuActionCard(
                        title = UiStrings.t(locale, "history_quick_load", "Quick Load"),
                        subtitle = UiStrings.t(locale, "menu_quick_load_sub", "Restore your latest instant quick save"),
                        icon = Icons.Rounded.FlashOn,
                        accent = p.gold,
                        onClick = onQuickLoad,
                    )
                }
            }
            item {
                MenuActionCard(
                    title = ui["menuLoadCheckpointText"] ?: "Load from last checkpoint",
                    subtitle = if (hasCheckpoint) UiStrings.t(locale, "menu_checkpoint_ready_sub", "Return to your latest chapter checkpoint") else UiStrings.t(locale, "menu_checkpoint_none_sub", "No checkpoint saved yet"),
                    icon = Icons.Rounded.Restore,
                    accent = p.success,
                    enabled = hasCheckpoint,
                    onClick = onLoadCheckpoint,
                )
            }
            item {
                MenuActionCard(
                    title = ui["menuSaveLoadText"] ?: "Save / Load game",
                    subtitle = UiStrings.t(locale, "menu_saves_sub", "50 save slots + file backup & import"),
                    icon = Icons.Rounded.Bookmarks,
                    accent = p.gold,
                    onClick = { onNavigate(MagiumTab.SAVES) },
                )
            }
            item {
                MenuActionCard(
                    title = ui["menuAchievementsText"] ?: "Achievements",
                    subtitle = UiStrings.t(locale, "menu_achievements_sub", "Explore trophies across Books 1, 2 & 3"),
                    icon = Icons.Rounded.EmojiEvents,
                    accent = p.magicGold,
                    onClick = { onNavigate(MagiumTab.ACHIEVEMENTS) },
                )
            }
            item {
                MenuActionCard(
                    title = ui["menuSettingsText"] ?: "Settings",
                    subtitle = UiStrings.t(locale, "menu_settings_sub", "Eye filter, magnifier, 10 themes, 8 fonts & 20 languages"),
                    icon = Icons.Rounded.Tune,
                    accent = p.aura,
                    onClick = { onNavigate(MagiumTab.SETTINGS) },
                )
            }
            item {
                MenuActionCard(
                    title = if (isCheckingUpdate) UiStrings.t(locale, "menu_checking_updates", "Checking GitHub releases…") else UiStrings.t(locale, "menu_check_updates", "Check for Updates"),
                    subtitle = "${UiStrings.t(locale, "menu_current_version", "Current version")}: v$appVersion",
                    icon = Icons.Rounded.SystemUpdateAlt,
                    accent = p.success,
                    enabled = !isCheckingUpdate,
                    onClick = onCheckUpdates,
                )
            }
            item {
                MenuActionCard(
                    title = ui["menuNewGameText"] ?: "New game / Restart book",
                    subtitle = UiStrings.t(locale, "menu_new_game_sub", "Begin anew from Book 1 - Chapter 1"),
                    icon = Icons.Rounded.Refresh,
                    accent = p.failure,
                    onClick = { showNewGameConfirm = true },
                )
            }
            item {
                MenuActionCard(
                    title = ui["menuAboutText"] ?: "About",
                    subtitle = UiStrings.t(locale, "menu_about_sub", "Tribute to Cristian Mihailescu & credits"),
                    icon = Icons.Rounded.Info,
                    accent = p.textSecondary,
                    onClick = { onNavigate(MagiumTab.ABOUT) },
                )
            }
        }
    }
}

@Composable
private fun MenuActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = p.surface,
        border = BorderStroke(1.dp, p.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = if (enabled) 0.14f else 0.06f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accent else p.textSecondary.copy(alpha = 0.45f),
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) p.textPrimary else p.textSecondary.copy(alpha = 0.55f),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                    color = p.textSecondary,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = p.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun SettingsScreen(
    settings: UserSettingsDto,
    locales: List<LocaleOptionDto>,
    ui: Map<String, String>,
    appVersion: String,
    updateInfo: UpdateInfo?,
    isCheckingUpdate: Boolean,
    updateDownloadProgress: Float?,
    voicePlayback: VoicePlaybackState,
    bottomContentPadding: PaddingValues,
    onUpdateSettings: (UserSettingsDto) -> Unit,
    onActivateCheatMode: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onPreviewVoices: () -> Unit,
    onPreviewArabicVoice: (String) -> Unit,
    onStopVoices: () -> Unit,
    onVoicePrefsChanged: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    val context = LocalContext.current
    val loc = settings.locale
    fun t(key: String, fallback: String): String = UiStrings.t(loc, key, fallback)
    LaunchedEffect(context) {
        MagiumPillPrefs.ensureLoaded(context)
        MagiumTtsPrefs.ensureLoaded(context)
    }
    val pillPrefs by MagiumPillPrefs.state.collectAsState()
    val ttsPrefs by MagiumTtsPrefs.state.collectAsState()
    var showCheatConfirm by remember { mutableStateOf(false) }
    var langQuery by remember { mutableStateOf("") }

    // Local debounced slider drafts (commits to Rust/disk only on drag finish -> huge battery win!)
    var eyeStrengthDraft by remember(settings.eyeFilterStrength) { mutableFloatStateOf(settings.eyeFilterStrength) }
    var magZoomDraft by remember(settings.magnifierZoom) { mutableFloatStateOf(settings.magnifierZoom) }
    var magDelayDraft by remember(settings.magnifierDelayMs) { mutableFloatStateOf(settings.magnifierDelayMs.toFloat()) }
    var magRimThickDraft by remember(pillPrefs.rimThicknessDp) { mutableFloatStateOf(pillPrefs.rimThicknessDp) }
    var magOffsetDraft by remember(pillPrefs.offsetAboveFingerDp) { mutableFloatStateOf(pillPrefs.offsetAboveFingerDp.toFloat()) }
    var ttsRateDraft by remember(ttsPrefs.speechRate) { mutableFloatStateOf(ttsPrefs.speechRate) }
    var ttsPitchDraft by remember(ttsPrefs.narratorPitch) { mutableFloatStateOf(ttsPrefs.narratorPitch) }
    var fontScaleDraft by remember(settings.fontScale) { mutableFloatStateOf(settings.fontScale) }
    var lineHeightDraft by remember(settings.lineHeightScale) { mutableFloatStateOf(settings.lineHeightScale) }
    var paraSpaceDraft by remember(settings.paragraphSpacing) { mutableFloatStateOf(settings.paragraphSpacing) }

    if (showCheatConfirm) {
        AlertDialog(
            onDismissRequest = { showCheatConfirm = false },
            containerColor = p.surfaceElevated,
            title = { Text(ui["settingsCheatModeText"] ?: "Cheat mode", color = p.gold) },
            text = {
                Text(
                    text = (ui["settingsCheatModeModalText"]
                        ?: "This option will give you 50 stat points to maximize all stats. This affects your current save irreversibly. Continue?")
                        .replace("<br>", "\n")
                        .replace("<br/>", "\n"),
                    color = p.textPrimary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCheatConfirm = false
                        onActivateCheatMode()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                ) { Text(ui["localeYes"] ?: "Yes") }
            },
            dismissButton = {
                TextButton(onClick = { showCheatConfirm = false }) { Text(ui["localeNo"] ?: "No", color = p.textSecondary) }
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Eye Protection Filter Section
            item(key = "eye_filter_section") {
                SettingsSectionCard(title = t("eye_section_title", "Eye Protection Filter"), icon = Icons.Rounded.Visibility) {
                    SettingsToggleRow(
                        title = t("eye_enable_title", "Enable eye protection filter"),
                        subtitle = t("eye_enable_sub", "Reduces blue light with a warm screen tint across the entire app"),
                        checked = settings.eyeFilterEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(eyeFilterEnabled = it)) },
                    )
                    if (settings.eyeFilterEnabled) {
                        Text(t("eye_tone_label", "Filter Tone"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        val presets = listOf(
                            Triple("amber", t("eye_preset_amber", "Amber"), Color(0xFFFFA834)),
                            Triple("warm", t("eye_preset_warm", "Warm"), Color(0xFFFF9838)),
                            Triple("sepia", t("eye_preset_sepia", "Sepia"), Color(0xFFC48B45)),
                            Triple("rose", t("eye_preset_rose", "Rose"), Color(0xFFFF8898)),
                            Triple("night-dim", t("eye_preset_dimmer", "Dimmer"), Color(0xFF3A3530)),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            presets.forEach { (id, label, swatch) ->
                                val active = settings.eyeFilterPreset == id
                                Surface(
                                    onClick = { onUpdateSettings(settings.copy(eyeFilterPreset = id)) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(1.dp, p.border, CircleShape),
                                        )
                                        Text(label, fontSize = 10.5.sp, color = if (active) p.gold else p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t("eye_strength_label", "Filter Strength"), style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            Text("${(eyeStrengthDraft * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
                        }
                        Slider(
                            value = eyeStrengthDraft,
                            onValueChange = { eyeStrengthDraft = it },
                            onValueChangeFinished = { onUpdateSettings(settings.copy(eyeFilterStrength = eyeStrengthDraft)) },
                            valueRange = 0.05f..0.60f,
                            colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                        )
                    }
                }
            }

            // 2. Magnifying Pill Section
            item(key = "magnifier_section") {
                SettingsSectionCard(title = t("mag_section_title", "Magnifying Pill"), icon = Icons.Rounded.ZoomIn) {
                    SettingsToggleRow(
                        title = t("mag_enable_title", "Enable press-and-hold magnifying pill"),
                        subtitle = t("mag_enable_sub", "Press and hold on any story text to reveal a floating zoomed pill lens with a crisp thin rim"),
                        checked = settings.magnifierEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(magnifierEnabled = it)) },
                    )
                    if (settings.magnifierEnabled) {
                        SettingsToggleRow(
                            title = t("mag_always_on_title", "Always-on draggable magnifier"),
                            subtitle = t("mag_always_on_sub", "Keeps the glass pill floating on screen so you can drag it freely edge-to-edge or scroll underneath it"),
                            checked = pillPrefs.alwaysOn,
                            onCheckedChange = { checked -> MagiumPillPrefs.update(context) { it.copy(alwaysOn = checked) } },
                        )
                        // Live preview of the pill border layer
                        val previewBorderColor = when (pillPrefs.rimStyle) {
                            "frost" -> if (p.isDark) Color(0xDDF4F7FF) else Color(0xCCFFFFFF)
                            "minimal" -> if (p.isDark) Color(0x88E0E4EC) else Color(0x882A2E38)
                            "none" -> Color.Transparent
                            else -> p.gold
                        }
                        val previewWidth = when (settings.magnifierSize) {
                            "compact" -> 168.dp
                            "large" -> 236.dp
                            else -> 204.dp
                        }
                        val previewHeight = when (settings.magnifierSize) {
                            "compact" -> 52.dp
                            "large" -> 68.dp
                            else -> 60.dp
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(previewWidth)
                                    .height(previewHeight)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(p.background)
                                    .then(
                                        if (pillPrefs.rimStyle != "none") {
                                            Modifier.border(
                                                width = magRimThickDraft.dp,
                                                color = previewBorderColor,
                                                shape = RoundedCornerShape(percent = 50),
                                            )
                                        } else {
                                            Modifier.border(1.dp, p.border.copy(alpha = 0.4f), RoundedCornerShape(percent = 50))
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (pillPrefs.showReticle) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(top = 4.dp)
                                            .width(1.6.dp)
                                            .height(5.dp)
                                            .background(previewBorderColor.takeIf { it != Color.Transparent } ?: p.gold),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 4.dp)
                                            .width(1.6.dp)
                                            .height(5.dp)
                                            .background(previewBorderColor.takeIf { it != Color.Transparent } ?: p.gold),
                                    )
                                }
                                Text(
                                    text = "Magium  ${String.format("%.1f", magZoomDraft)}×",
                                    fontFamily = resolveFontFamily(settings.fontFamily),
                                    fontSize = (13f * magZoomDraft.coerceIn(1.25f, 1.9f)).sp,
                                    color = p.textPrimary,
                                    maxLines = 1,
                                )
                            }
                        }

                        Text(t("mag_rim_label", "Pill Border Layer"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "gold" to t("mag_rim_gold", "Gold Rim"),
                                "frost" to t("mag_rim_frost", "Frost"),
                                "minimal" to t("mag_rim_minimal", "Thin Ink"),
                                "none" to t("mag_rim_off", "Off"),
                            ).forEach { (id, label) ->
                                val active = pillPrefs.rimStyle == id
                                Surface(
                                    onClick = { MagiumPillPrefs.update(context) { it.copy(rimStyle = id) } },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp, horizontal = 3.dp), contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp), color = if (active) p.gold else p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        if (pillPrefs.rimStyle != "none") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(t("mag_rim_thick_label", "Border Layer Thickness"), style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                                Text("${String.format("%.1f", magRimThickDraft)} dp", style = MaterialTheme.typography.labelLarge, color = p.gold)
                            }
                            Slider(
                                value = magRimThickDraft,
                                onValueChange = { magRimThickDraft = it },
                                onValueChangeFinished = { MagiumPillPrefs.update(context) { it.copy(rimThicknessDp = magRimThickDraft) } },
                                valueRange = 1.0f..3.0f,
                                colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                            )
                        }

                        SettingsToggleRow(
                            title = t("mag_reticle_title", "Show edge focus ticks"),
                            subtitle = t("mag_reticle_sub", "Tiny top & bottom center ticks on the pill rim to align with your text"),
                            checked = pillPrefs.showReticle,
                            onCheckedChange = { checked -> MagiumPillPrefs.update(context) { it.copy(showReticle = checked) } },
                        )

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t("mag_zoom_label", "Zoom Magnification"), style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            Text("${String.format("%.2f", magZoomDraft)}×", style = MaterialTheme.typography.labelLarge, color = p.gold)
                        }
                        Slider(
                            value = magZoomDraft,
                            onValueChange = { magZoomDraft = it },
                            onValueChangeFinished = { onUpdateSettings(settings.copy(magnifierZoom = magZoomDraft)) },
                            valueRange = 1.25f..3.0f,
                            colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                        )

                        Text(t("mag_size_label", "Pill Size"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "compact" to t("mag_size_compact", "Compact"),
                                "medium" to t("mag_size_medium", "Medium"),
                                "large" to t("mag_size_large", "Large"),
                            ).forEach { (id, label) ->
                                val active = settings.magnifierSize == id
                                Surface(
                                    onClick = { onUpdateSettings(settings.copy(magnifierSize = id)) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Box(Modifier.padding(vertical = 9.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) p.gold else p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t("mag_offset_label", "Lens Height Above Finger"), style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            Text("${magOffsetDraft.toInt()} dp", style = MaterialTheme.typography.labelLarge, color = p.gold)
                        }
                        Slider(
                            value = magOffsetDraft,
                            onValueChange = { magOffsetDraft = it },
                            onValueChangeFinished = { MagiumPillPrefs.update(context) { it.copy(offsetAboveFingerDp = magOffsetDraft.toInt()) } },
                            valueRange = 56f..115f,
                            colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                        )

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t("mag_delay_label", "Hold Duration"), style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            Text("${magDelayDraft.toInt()} ms", style = MaterialTheme.typography.labelLarge, color = p.gold)
                        }
                        Slider(
                            value = magDelayDraft,
                            onValueChange = { magDelayDraft = it },
                            onValueChangeFinished = { onUpdateSettings(settings.copy(magnifierDelayMs = magDelayDraft.toInt())) },
                            valueRange = 250f..1000f,
                            colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                        )
                    }
                }
            }

            // 2b. Experimental: Narrator & Character-Voice TTS (Arabic & English)
            item(key = "experimental_tts_section") {
                val isAr = loc == "ar"
                SettingsSectionCard(
                    title = t("tts_section_title", "Experimental: Narrator & Character TTS"),
                    icon = Icons.Rounded.RecordVoiceOver,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = p.goldSoft,
                            border = BorderStroke(1.dp, p.gold),
                        ) {
                            Text(
                                text = t("tts_badge", "EXPERIMENTAL · ARABIC & ENGLISH"),
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
                                color = p.gold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        val statusBadge = if (isAr) {
                            "${voicePlayback.narratorVoiceLabelAr} · ${voicePlayback.hdArabicNeuralCount} HD"
                        } else {
                            "${voicePlayback.narratorVoiceLabelEn} · ${voicePlayback.hdEnglishNeuralCount} HD"
                        }
                        Text(
                            text = statusBadge,
                            fontSize = 11.sp,
                            color = p.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Text(
                        text = t("tts_desc", "Floating voice bubble next to the dock that narrates Arabic & English scenes with a Male Narrator, HD Neural character voices, and natural situational emotions."),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = p.textSecondary,
                    )

                    SettingsToggleRow(
                        title = t("tts_enable_title", "Show floating TTS bubble next to dock"),
                        subtitle = t("tts_enable_sub", "Available on the Story screen for Arabic & English"),
                        checked = ttsPrefs.enabled,
                        onCheckedChange = { checked ->
                            MagiumTtsPrefs.update(context) { it.copy(enabled = checked) }
                            if (!checked) onStopVoices()
                        },
                    )

                    if (ttsPrefs.enabled) {
                        SettingsToggleRow(
                            title = t("tts_neural_title", "Use best HD Neural voices (most human)"),
                            subtitle = t("tts_neural_sub", "Prioritizes studio-grade Neural voice models when online, with automatic offline fallback"),
                            checked = ttsPrefs.preferNeuralOnline,
                            onCheckedChange = { checked ->
                                MagiumTtsPrefs.update(context) { it.copy(preferNeuralOnline = checked) }
                                onVoicePrefsChanged()
                            },
                        )

                        // Arabic Voice Picker (every real Arabic voice detected on the device + Auto Best Male HD!)
                        Text(
                            text = "${t("tts_ar_voice_label", "Arabic Narrator Voice")} (${voicePlayback.availableArabicVoices})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.textSecondary,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val autoSelected = ttsPrefs.arabicNarratorVoiceId == "auto"
                            Surface(
                                onClick = {
                                    MagiumTtsPrefs.update(context) { it.copy(arabicNarratorVoiceId = "auto") }
                                    onVoicePrefsChanged()
                                    onPreviewArabicVoice("auto")
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (autoSelected) p.goldSoft else p.surfaceElevated,
                                border = BorderStroke(1.dp, if (autoSelected) p.gold else p.border),
                            ) {
                                Text(
                                    text = t("tts_ar_voice_auto", "Auto (Best Male HD)"),
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                                    color = if (autoSelected) p.gold else p.textPrimary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                )
                            }
                            voicePlayback.arabicVoiceChoices.forEach { choice ->
                                val active = ttsPrefs.arabicNarratorVoiceId == choice.id
                                Surface(
                                    onClick = {
                                        MagiumTtsPrefs.update(context) { it.copy(arabicNarratorVoiceId = choice.id) }
                                        onVoicePrefsChanged()
                                        onPreviewArabicVoice(choice.id)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Text(
                                        text = choice.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                                        color = if (active) p.gold else p.textPrimary,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }

                        // English Male Narrator Accent Selector
                        Text(t("tts_en_accent_label", "English Narrator Accent (Male)"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "US" to t("tts_accent_us", "US Male"),
                                "GB" to t("tts_accent_uk", "UK Male"),
                                "AU" to t("tts_accent_au", "AU Male"),
                            ).forEach { (id, label) ->
                                val active = ttsPrefs.narratorAccent == id
                                Surface(
                                    onClick = {
                                        MagiumTtsPrefs.update(context) { it.copy(narratorAccent = id) }
                                        onVoicePrefsChanged()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp), color = if (active) p.gold else p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        // 4 Storytelling Styles
                        Text(t("tts_style_label", "Narration Style"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "storyteller" to t("tts_style_story", "Storyteller"),
                                "dramatic" to t("tts_style_dramatic", "Dramatic"),
                                "calm" to t("tts_style_calm", "Calm"),
                                "energetic" to t("tts_style_energetic", "Lively"),
                            ).forEach { (id, label) ->
                                val active = ttsPrefs.readingStyle == id
                                Surface(
                                    onClick = { MagiumTtsPrefs.update(context) { it.copy(readingStyle = id) } },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp, horizontal = 3.dp), contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp), color = if (active) p.gold else p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        // Narrator Pitch Slider
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t("tts_pitch_label", "Narrator Voice Depth / Pitch"), style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            Text("${String.format("%.2f", ttsPitchDraft)}×", style = MaterialTheme.typography.labelLarge, color = p.gold)
                        }
                        Slider(
                            value = ttsPitchDraft,
                            onValueChange = { ttsPitchDraft = it },
                            onValueChangeFinished = { MagiumTtsPrefs.update(context) { it.copy(narratorPitch = ttsPitchDraft) } },
                            valueRange = 0.80f..1.15f,
                            colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                        )

                        // Narration Speed Slider
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(t("tts_speed_label", "Narration Speed"), style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            Text("${String.format("%.2f", ttsRateDraft)}×", style = MaterialTheme.typography.labelLarge, color = p.gold)
                        }
                        Slider(
                            value = ttsRateDraft,
                            onValueChange = { ttsRateDraft = it },
                            onValueChangeFinished = { MagiumTtsPrefs.update(context) { it.copy(speechRate = ttsRateDraft) } },
                            valueRange = 0.70f..1.50f,
                            colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                        )

                        // Paragraph Pause Length
                        Text(t("tts_pause_label", "Pause Between Paragraphs"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                150L to t("tts_pause_short", "Short"),
                                320L to t("tts_pause_natural", "Natural"),
                                550L to t("tts_pause_book", "Audiobook"),
                            ).forEach { (ms, label) ->
                                val active = ttsPrefs.paragraphPauseMs == ms
                                Surface(
                                    onClick = { MagiumTtsPrefs.update(context) { it.copy(paragraphPauseMs = ms) } },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp), color = if (active) p.gold else p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        // Sleep Timer
                        Text(t("tts_sleep_label", "Sleep Timer"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                0 to t("mag_rim_off", "Off"),
                                10 to "10m",
                                20 to "20m",
                                30 to "30m",
                            ).forEach { (mins, label) ->
                                val active = ttsPrefs.sleepTimerMinutes == mins
                                Surface(
                                    onClick = { MagiumTtsPrefs.update(context) { it.copy(sleepTimerMinutes = mins) } },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp), color = if (active) p.gold else p.textPrimary)
                                    }
                                }
                            }
                        }

                        SettingsToggleRow(
                            title = t("tts_expressive_title", "Character voices & situational tones"),
                            subtitle = t("tts_expressive_sub", "Distinct HD neural voices per character with natural emotional delivery"),
                            checked = ttsPrefs.expressiveVoices,
                            onCheckedChange = { checked -> MagiumTtsPrefs.update(context) { it.copy(expressiveVoices = checked) } },
                        )

                        SettingsToggleRow(
                            title = t("tts_phonetic_title", "Fluent Arabic name pronunciation"),
                            subtitle = t("tts_phonetic_sub", "Pronounces English names like Barry, Rose & Daren naturally in Arabic speech while keeping English on screen"),
                            checked = ttsPrefs.arabicPhoneticNames,
                            onCheckedChange = { checked -> MagiumTtsPrefs.update(context) { it.copy(arabicPhoneticNames = checked) } },
                        )

                        SettingsToggleRow(
                            title = t("tts_choices_title", "Read choices aloud"),
                            subtitle = t("tts_choices_sub", "Narrates available story choices after finishing the scene text"),
                            checked = ttsPrefs.readChoicesAloud,
                            onCheckedChange = { checked -> MagiumTtsPrefs.update(context) { it.copy(readChoicesAloud = checked) } },
                        )

                        SettingsToggleRow(
                            title = t("tts_auto_title", "Auto-read new scenes"),
                            subtitle = t("tts_auto_sub", "Automatically begin narrating each scene after picking a choice"),
                            checked = ttsPrefs.autoReadScenes,
                            onCheckedChange = { checked -> MagiumTtsPrefs.update(context) { it.copy(autoReadScenes = checked) } },
                        )

                        OutlinedButton(
                            onClick = {
                                if (voicePlayback.isPlaying) onStopVoices() else onPreviewVoices()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, p.gold),
                        ) {
                            Icon(
                                imageVector = if (voicePlayback.isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = p.gold,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (voicePlayback.isPlaying) {
                                    "${t("tts_stop_sample", "Stop Sample")} (${voicePlayback.localizedSpeaker(loc)})"
                                } else {
                                    t("tts_test_voices", "Test Narrator & Character Voices")
                                },
                                color = p.gold,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // 3. 10 Curated Themes
            item(key = "theme_picker") {
                SettingsSectionCard(title = "${t("themes_section_title", "Themes")} (${AllMagiumPalettes.size})", icon = Icons.Rounded.Palette) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AllMagiumPalettes.chunked(2).forEach { rowPals ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                rowPals.forEach { pal ->
                                    val selected = settings.theme == pal.id
                                    Surface(
                                        onClick = { onUpdateSettings(settings.copy(theme = pal.id)) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        color = pal.surface,
                                        border = BorderStroke(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) pal.gold else pal.border,
                                        ),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Box(Modifier.size(16.dp).clip(CircleShape).background(pal.background).border(1.5.dp, pal.gold, CircleShape))
                                                    Box(Modifier.size(16.dp).clip(CircleShape).background(pal.gold))
                                                    Box(Modifier.size(16.dp).clip(CircleShape).background(pal.aura))
                                                }
                                                if (selected) {
                                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = pal.gold, modifier = Modifier.size(17.dp))
                                                }
                                            }
                                            Text(pal.displayName, style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp), color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(pal.subtitle, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp), color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                                if (rowPals.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 4. 20 Languages Switcher (Native EN/FR + 18 Fast Name-Protected Languages)
            item(key = "language_picker") {
                val filteredLocales = remember(locales, langQuery) {
                    val q = langQuery.trim().lowercase()
                    if (q.isEmpty()) locales else locales.filter {
                        it.name.lowercase().contains(q) || it.code.lowercase().contains(q)
                    }
                }
                SettingsSectionCard(
                    title = "${ui["settingsLanguageText"] ?: "Language"} (${locales.size})",
                    icon = Icons.Rounded.Translate,
                ) {
                    Text(
                        text = t("lang_info", "English & Français use native built-in game files. All other 18 languages protect character names and pre-cache upcoming scenes for instant loading."),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = p.textSecondary,
                    )
                    OutlinedTextField(
                        value = langQuery,
                        onValueChange = { langQuery = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = p.textSecondary) },
                        placeholder = { Text(t("lang_search_hint", "Search 20 languages…"), color = p.textSecondary) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filteredLocales.chunked(2).forEach { rowLocs ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowLocs.forEach { loc ->
                                    val active = settings.locale == loc.code
                                    Surface(
                                        onClick = { onUpdateSettings(settings.copy(locale = loc.code)) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) p.goldSoft else p.surfaceElevated,
                                        border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) p.gold else p.border),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = loc.name,
                                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp),
                                                color = if (active) p.gold else p.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (active) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = p.gold, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                                if (rowLocs.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    SettingsToggleRow(
                        title = t("lang_auto_title", "Auto-translate story scenes"),
                        subtitle = t("lang_auto_sub", "Fast parallel translation with offline caching for non-native languages"),
                        checked = settings.autoTranslateStory,
                        onCheckedChange = { onUpdateSettings(settings.copy(autoTranslateStory = it)) },
                    )
                }
            }

            // 5. Typography, 8 Bundled Fonts & Layout Customization
            item(key = "typography_settings") {
                SettingsSectionCard(title = t("typo_section_title", "Typography & Layout"), icon = Icons.Rounded.TextFields) {
                    Text("${t("typo_font_family", "Font Family")} (${AllMagiumFonts.size} ${t("typo_fonts_unit", "fonts")})", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AllMagiumFonts.chunked(2).forEach { rowFonts ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowFonts.forEach { fontOpt ->
                                    val active = settings.fontFamily == fontOpt.id
                                    Surface(
                                        onClick = { onUpdateSettings(settings.copy(fontFamily = fontOpt.id)) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) p.goldSoft else p.surfaceElevated,
                                        border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                    ) {
                                        Box(Modifier.padding(vertical = 10.dp, horizontal = 8.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = fontOpt.displayName,
                                                fontFamily = fontOpt.family,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (active) p.gold else p.textPrimary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                                if (rowFonts.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    Text(t("typo_choice_style", "Choice Card Style"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "pillar" to t("typo_choice_pillar", "Accent Pillar"),
                            "card" to t("typo_choice_card", "Rounded Card"),
                            "minimal" to t("typo_choice_minimal", "Minimal"),
                        ).forEach { (id, label) ->
                            val active = settings.choiceStyle == id
                            Surface(
                                onClick = { onUpdateSettings(settings.copy(choiceStyle = id)) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) p.goldSoft else p.surfaceElevated,
                                border = BorderStroke(1.dp, if (active) p.gold else p.border),
                            ) {
                                Box(Modifier.padding(vertical = 9.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                    Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (active) p.gold else p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    Text(t("typo_page_width", "Page Width"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "compact" to t("typo_width_compact", "Compact"),
                            "balanced" to t("typo_width_balanced", "Balanced"),
                            "wide" to t("typo_width_wide", "Wide"),
                        ).forEach { (id, label) ->
                            val active = settings.readingWidth == id
                            Surface(
                                onClick = { onUpdateSettings(settings.copy(readingWidth = id)) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) p.goldSoft else p.surfaceElevated,
                                border = BorderStroke(1.dp, if (active) p.gold else p.border),
                            ) {
                                Box(Modifier.padding(vertical = 9.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) p.gold else p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(t("typo_font_size", "Font Size"), style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                        Text("${(fontScaleDraft * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
                    }
                    Slider(
                        value = fontScaleDraft,
                        onValueChange = { fontScaleDraft = it },
                        onValueChangeFinished = { onUpdateSettings(settings.copy(fontScale = fontScaleDraft)) },
                        valueRange = 0.75f..1.50f,
                        colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(t("typo_line_spacing", "Line Spacing"), style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                        Text("${(lineHeightDraft * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
                    }
                    Slider(
                        value = lineHeightDraft,
                        onValueChange = { lineHeightDraft = it },
                        onValueChangeFinished = { onUpdateSettings(settings.copy(lineHeightScale = lineHeightDraft)) },
                        valueRange = 0.85f..1.40f,
                        colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(t("typo_para_spacing", "Paragraph Spacing"), style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                        Text("${(paraSpaceDraft * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
                    }
                    Slider(
                        value = paraSpaceDraft,
                        onValueChange = { paraSpaceDraft = it },
                        onValueChangeFinished = { onUpdateSettings(settings.copy(paragraphSpacing = paraSpaceDraft)) },
                        valueRange = 0.70f..1.60f,
                        colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = p.background,
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = t("typo_preview_sample", "They say there is a very fine line between bravery and stupidity. As I stand here in the middle of this forest..."),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = resolveFontFamily(settings.fontFamily),
                                fontSize = (17.5f * fontScaleDraft).sp,
                                lineHeight = (29.0f * fontScaleDraft * lineHeightDraft).sp,
                                textAlign = if (settings.justifyText) TextAlign.Justify else if (loc == "ar" || loc == "ur") TextAlign.Right else TextAlign.Start,
                            ),
                            color = p.textPrimary,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            // 6. Battery & Reader Experience
            item(key = "battery_and_reader") {
                SettingsSectionCard(title = t("battery_section_title", "Battery & Reader Experience"), icon = Icons.Rounded.BatterySaver) {
                    SettingsToggleRow(
                        title = if (loc == "ar") "\u200Fوضع القراءة الموفر للطاقة (60Hz)" else "Power-efficient 60Hz reading mode",
                        subtitle = if (loc == "ar") "\u200Fيخفض معدل التحديث إلى 60Hz أثناء القراءة لتوفير 35-45% من بطارية الشاشة والمعالج" else "Caps display to 60Hz during reading to save ~35–45% OLED & GPU battery on 120Hz screens",
                        checked = pillPrefs.cap60HzReading,
                        onCheckedChange = { checked -> MagiumPillPrefs.update(context) { it.copy(cap60HzReading = checked) } },
                    )
                    SettingsToggleRow(
                        title = t("battery_saver_title", "Battery Saver Mode"),
                        subtitle = t("battery_saver_sub", "Disables animations & predictive pre-fetching to maximize battery life"),
                        checked = settings.batterySaverMode,
                        onCheckedChange = { onUpdateSettings(settings.copy(batterySaverMode = it)) },
                    )
                    SettingsToggleRow(
                        title = t("reader_justify_title", "Justified paragraphs"),
                        subtitle = t("reader_justify_sub", "Align story text evenly to both margins"),
                        checked = settings.justifyText,
                        onCheckedChange = { onUpdateSettings(settings.copy(justifyText = it)) },
                    )
                    SettingsToggleRow(
                        title = t("reader_dropcap_title", "Illuminated drop caps"),
                        subtitle = t("reader_dropcap_sub", "Highlight the opening letter of each scene"),
                        checked = settings.dropCap,
                        onCheckedChange = { onUpdateSettings(settings.copy(dropCap = it)) },
                    )
                    SettingsToggleRow(
                        title = t("reader_haptics_title", "Haptic feedback"),
                        subtitle = t("reader_haptics_sub", "Subtle tactile pulse when making choices"),
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(hapticsEnabled = it)) },
                    )
                    SettingsToggleRow(
                        title = t("reader_awake_title", "Keep screen awake"),
                        subtitle = t("reader_awake_sub", "Prevent the display from dimming while reading"),
                        checked = settings.keepScreenOn,
                        onCheckedChange = { onUpdateSettings(settings.copy(keepScreenOn = it)) },
                    )
                }
            }

            // 7. In-App GitHub Updater
            item(key = "updater_section") {
                SettingsSectionCard(title = t("updates_section_title", "App Updates (GitHub Releases)"), icon = Icons.Rounded.SystemUpdate) {
                    Text(
                        text = "${t("updates_installed_prefix", "Installed version")}: v$appVersion • ${t("updates_source_label", "Source")}: SNchipset-R/Magium-Android",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textSecondary,
                    )
                    if (updateInfo != null && updateInfo.isNewer) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = p.goldSoft,
                            border = BorderStroke(1.dp, p.gold),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("${t("updates_new_available", "New version available")}: v${updateInfo.latestVersion}", style = MaterialTheme.typography.titleMedium, color = p.gold)
                                Text(updateInfo.changelog, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp), color = p.textPrimary)
                                if (updateDownloadProgress != null) {
                                    LinearProgressIndicator(
                                        progress = { updateDownloadProgress },
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                        color = p.gold,
                                        trackColor = p.border,
                                    )
                                } else {
                                    Button(
                                        onClick = onDownloadUpdate,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                                    ) {
                                        Text(t("updates_download_install", "Download & Install Update"), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        enabled = !isCheckingUpdate && updateDownloadProgress == null,
                        onClick = onCheckUpdates,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, p.borderAccent),
                    ) {
                        Text(
                            text = if (isCheckingUpdate) t("updates_checking", "Checking GitHub…") else t("updates_check_now", "Check for Updates Now"),
                            color = p.gold,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // 8. Cheat Mode
            item(key = "cheat_mode") {
                Surface(
                    onClick = { showCheatConfirm = true },
                    shape = RoundedCornerShape(18.dp),
                    color = p.surface,
                    border = BorderStroke(1.dp, p.failure.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = p.gold)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ui["settingsCheatModeText"] ?: "Cheat mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = p.textPrimary,
                            )
                            Text(
                                text = t("cheat_sub", "Grant 50 available stat points to your current run"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalMagiumPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = p.surface,
        border = BorderStroke(1.dp, p.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(icon, contentDescription = null, tint = p.gold, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = p.gold)
            }
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val p = LocalMagiumPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp), color = p.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp), color = p.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.background,
                checkedTrackColor = p.gold,
            ),
        )
    }
}

@Composable
fun AboutScreen(
    ui: Map<String, String>,
    bottomContentPadding: PaddingValues,
) {
    val p = LocalMagiumPalette.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 20.dp,
                bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.2.dp, p.borderAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "In Memory of Cristian Mihailescu",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 21.sp),
                            color = p.gold,
                        )
                        Text(
                            text = (ui["aboutIntroText"]
                                ?: "Magium is a Choose Your Own Adventure game initially written and developed by Cristian Mihailescu.")
                                .replace("<br>", "\n\n")
                                .replace("<br/>", "\n\n")
                                .trim(),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 25.sp),
                            color = p.textPrimary,
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = p.surface,
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Magium — By SNchipset",
                            style = MaterialTheme.typography.titleMedium,
                            color = p.gold,
                        )
                        Text(
                            text = "• Complete Books 1, 2 & 3 with seamless book transitions (zero achievement locks)\n" +
                                "• 20 Languages (Native English & Français + 18 fast name-protected languages including Arabic & Indian languages)\n" +
                                "• Eye Protection Filter, Press-and-Hold Magnifying Pill, 10 Themes & 8 Bundled Fonts\n" +
                                "• Built-in GitHub Releases Updater + Linux & Windows Desktop Editions\n" +
                                "• Story Data & Preservation: thuiop/magium-dev (MIT License)",
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = p.textSecondary,
                        )
                    }
                }
            }
        }
    }
}
