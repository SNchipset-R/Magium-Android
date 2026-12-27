package com.magium.rust.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.magium.rust.R
import com.magium.rust.UpdateInfo
import com.magium.rust.UserSettingsDto
import com.magium.rust.ui.components.MagiumPillPrefs
import com.magium.rust.ui.theme.AllMagiumFonts
import com.magium.rust.ui.theme.AllMagiumPalettes
import com.magium.rust.ui.theme.LocalMagiumPalette
import com.magium.rust.ui.theme.resolveFontFamily

@Composable
fun MenuScreen(
    ui: Map<String, String>,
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
                                Text("Update Ready: v${updateInfo.latestVersion}", style = MaterialTheme.typography.titleMedium, color = p.gold)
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
                                    Text("Download & Install v${updateInfo.latestVersion}", fontWeight = FontWeight.Bold)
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
                        title = "Quick Load",
                        subtitle = "Restore your latest instant quick save",
                        icon = Icons.Rounded.FlashOn,
                        accent = p.gold,
                        onClick = onQuickLoad,
                    )
                }
            }
            item {
                MenuActionCard(
                    title = ui["menuLoadCheckpointText"] ?: "Load from last checkpoint",
                    subtitle = if (hasCheckpoint) "Return to your latest chapter checkpoint" else "No checkpoint saved yet",
                    icon = Icons.Rounded.Restore,
                    accent = p.success,
                    enabled = hasCheckpoint,
                    onClick = onLoadCheckpoint,
                )
            }
            item {
                MenuActionCard(
                    title = ui["menuSaveLoadText"] ?: "Save / Load game",
                    subtitle = "50 save slots + file backup & import",
                    icon = Icons.Rounded.Bookmarks,
                    accent = p.gold,
                    onClick = { onNavigate(MagiumTab.SAVES) },
                )
            }
            item {
                MenuActionCard(
                    title = ui["menuAchievementsText"] ?: "Achievements",
                    subtitle = "Explore trophies across Books 1, 2 & 3",
                    icon = Icons.Rounded.EmojiEvents,
                    accent = p.magicGold,
                    onClick = { onNavigate(MagiumTab.ACHIEVEMENTS) },
                )
            }
            item {
                MenuActionCard(
                    title = ui["menuSettingsText"] ?: "Settings",
                    subtitle = "Eye filter, magnifier, 10 themes, 8 fonts & 20 languages",
                    icon = Icons.Rounded.Tune,
                    accent = p.aura,
                    onClick = { onNavigate(MagiumTab.SETTINGS) },
                )
            }
            item {
                MenuActionCard(
                    title = if (isCheckingUpdate) "Checking GitHub releases…" else "Check for Updates",
                    subtitle = "Current version: v$appVersion (GitHub Releases)",
                    icon = Icons.Rounded.SystemUpdateAlt,
                    accent = p.success,
                    enabled = !isCheckingUpdate,
                    onClick = onCheckUpdates,
                )
            }
            item {
                MenuActionCard(
                    title = ui["menuNewGameText"] ?: "New game / Restart book",
                    subtitle = "Begin anew from Book 1 - Chapter 1",
                    icon = Icons.Rounded.Refresh,
                    accent = p.failure,
                    onClick = { showNewGameConfirm = true },
                )
            }
            item {
                MenuActionCard(
                    title = ui["menuAboutText"] ?: "About",
                    subtitle = "Tribute to Cristian Mihailescu & credits",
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
    bottomContentPadding: PaddingValues,
    onUpdateSettings: (UserSettingsDto) -> Unit,
    onActivateCheatMode: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    val context = LocalContext.current
    LaunchedEffect(context) { MagiumPillPrefs.ensureLoaded(context) }
    val pillPrefs by MagiumPillPrefs.state.collectAsState()
    var showCheatConfirm by remember { mutableStateOf(false) }
    var langQuery by remember { mutableStateOf("") }

    // Local debounced slider drafts (commits to Rust/disk only on drag finish -> huge battery win!)
    var eyeStrengthDraft by remember(settings.eyeFilterStrength) { mutableFloatStateOf(settings.eyeFilterStrength) }
    var magZoomDraft by remember(settings.magnifierZoom) { mutableFloatStateOf(settings.magnifierZoom) }
    var magDelayDraft by remember(settings.magnifierDelayMs) { mutableFloatStateOf(settings.magnifierDelayMs.toFloat()) }
    var magRimThickDraft by remember(pillPrefs.rimThicknessDp) { mutableFloatStateOf(pillPrefs.rimThicknessDp) }
    var magOffsetDraft by remember(pillPrefs.offsetAboveFingerDp) { mutableFloatStateOf(pillPrefs.offsetAboveFingerDp.toFloat()) }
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
                SettingsSectionCard(title = "Eye Protection Filter", icon = Icons.Rounded.Visibility) {
                    SettingsToggleRow(
                        title = "Enable eye protection filter",
                        subtitle = "Reduces blue light with a warm screen tint across the entire app",
                        checked = settings.eyeFilterEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(eyeFilterEnabled = it)) },
                    )
                    if (settings.eyeFilterEnabled) {
                        Text("Filter Tone", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        val presets = listOf(
                            Triple("amber", "Amber", Color(0xFFFFA834)),
                            Triple("warm", "Warm", Color(0xFFFF9838)),
                            Triple("sepia", "Sepia", Color(0xFFC48B45)),
                            Triple("rose", "Rose", Color(0xFFFF8898)),
                            Triple("night-dim", "Dimmer", Color(0xFF3A3530)),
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
                                        Text(label, fontSize = 10.5.sp, color = if (active) p.gold else p.textPrimary, maxLines = 1)
                                    }
                                }
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Filter Strength", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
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
                SettingsSectionCard(title = "Magnifying Pill", icon = Icons.Rounded.ZoomIn) {
                    SettingsToggleRow(
                        title = "Enable press-and-hold magnifying pill",
                        subtitle = "Press and hold on any story text to reveal a floating zoomed pill lens with a crisp thin rim",
                        checked = settings.magnifierEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(magnifierEnabled = it)) },
                    )
                    if (settings.magnifierEnabled) {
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

                        Text("Pill Border Layer", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "gold" to "Gold Rim",
                                "frost" to "Frost",
                                "minimal" to "Thin Ink",
                                "none" to "Off",
                            ).forEach { (id, label) ->
                                val active = pillPrefs.rimStyle == id
                                Surface(
                                    onClick = { MagiumPillPrefs.update(context) { it.copy(rimStyle = id) } },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp), color = if (active) p.gold else p.textPrimary, maxLines = 1)
                                    }
                                }
                            }
                        }

                        if (pillPrefs.rimStyle != "none") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Border Layer Thickness", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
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
                            title = "Show edge focus ticks",
                            subtitle = "Tiny top & bottom center ticks on the pill rim to align with your text",
                            checked = pillPrefs.showReticle,
                            onCheckedChange = { checked -> MagiumPillPrefs.update(context) { it.copy(showReticle = checked) } },
                        )

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Zoom Magnification", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            Text("${String.format("%.2f", magZoomDraft)}×", style = MaterialTheme.typography.labelLarge, color = p.gold)
                        }
                        Slider(
                            value = magZoomDraft,
                            onValueChange = { magZoomDraft = it },
                            onValueChangeFinished = { onUpdateSettings(settings.copy(magnifierZoom = magZoomDraft)) },
                            valueRange = 1.25f..3.0f,
                            colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                        )

                        Text("Pill Size", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("compact" to "Compact", "medium" to "Medium", "large" to "Large").forEach { (id, label) ->
                                val active = settings.magnifierSize == id
                                Surface(
                                    onClick = { onUpdateSettings(settings.copy(magnifierSize = id)) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                        Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) p.gold else p.textPrimary)
                                    }
                                }
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Lens Height Above Finger", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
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
                            Text("Hold Duration", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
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

            // 3. 10 Curated Themes
            item(key = "theme_picker") {
                SettingsSectionCard(title = "Themes (${AllMagiumPalettes.size})", icon = Icons.Rounded.Palette) {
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
                        text = "English & Français use native built-in game files. All other 18 languages (Arabic LTR, Indian & global) protect character names like \"Rose\" and pre-cache upcoming scenes for instant loading.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = p.textSecondary,
                    )
                    OutlinedTextField(
                        value = langQuery,
                        onValueChange = { langQuery = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = p.textSecondary) },
                        placeholder = { Text("Search 20 languages…", color = p.textSecondary) },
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
                        title = "Auto-translate story scenes",
                        subtitle = "Fast parallel translation with offline caching for non-native languages",
                        checked = settings.autoTranslateStory,
                        onCheckedChange = { onUpdateSettings(settings.copy(autoTranslateStory = it)) },
                    )
                }
            }

            // 5. Typography, 8 Bundled Fonts & Layout Customization
            item(key = "typography_settings") {
                SettingsSectionCard(title = "Typography & Layout", icon = Icons.Rounded.TextFields) {
                    Text("Font Family (${AllMagiumFonts.size} fonts)", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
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

                    Text("Choice Card Style", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("pillar" to "Accent Pillar", "card" to "Rounded Card", "minimal" to "Minimal").forEach { (id, label) ->
                            val active = settings.choiceStyle == id
                            Surface(
                                onClick = { onUpdateSettings(settings.copy(choiceStyle = id)) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) p.goldSoft else p.surfaceElevated,
                                border = BorderStroke(1.dp, if (active) p.gold else p.border),
                            ) {
                                Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                    Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (active) p.gold else p.textPrimary)
                                }
                            }
                        }
                    }

                    Text("Page Width", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("compact" to "Compact", "balanced" to "Balanced", "wide" to "Wide").forEach { (id, label) ->
                            val active = settings.readingWidth == id
                            Surface(
                                onClick = { onUpdateSettings(settings.copy(readingWidth = id)) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) p.goldSoft else p.surfaceElevated,
                                border = BorderStroke(1.dp, if (active) p.gold else p.border),
                            ) {
                                Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) p.gold else p.textPrimary)
                                }
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Font Size", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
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
                        Text("Line Spacing", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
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
                        Text("Paragraph Spacing", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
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
                            text = "They say there is a very fine line between bravery and stupidity. As I stand here in the middle of this forest...",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = resolveFontFamily(settings.fontFamily),
                                fontSize = (17.5f * fontScaleDraft).sp,
                                lineHeight = (29.0f * fontScaleDraft * lineHeightDraft).sp,
                                textAlign = if (settings.justifyText) TextAlign.Justify else TextAlign.Start,
                            ),
                            color = p.textPrimary,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            // 6. Battery & Reader Experience
            item(key = "battery_and_reader") {
                SettingsSectionCard(title = "Battery & Reader Experience", icon = Icons.Rounded.BatterySaver) {
                    SettingsToggleRow(
                        title = "Battery Saver Mode",
                        subtitle = "Disables animations & predictive pre-fetching to maximize battery life",
                        checked = settings.batterySaverMode,
                        onCheckedChange = { onUpdateSettings(settings.copy(batterySaverMode = it)) },
                    )
                    SettingsToggleRow(
                        title = "Justified paragraphs",
                        subtitle = "Align story text evenly to both margins",
                        checked = settings.justifyText,
                        onCheckedChange = { onUpdateSettings(settings.copy(justifyText = it)) },
                    )
                    SettingsToggleRow(
                        title = "Illuminated drop caps",
                        subtitle = "Highlight the opening letter of each scene",
                        checked = settings.dropCap,
                        onCheckedChange = { onUpdateSettings(settings.copy(dropCap = it)) },
                    )
                    SettingsToggleRow(
                        title = "Haptic feedback",
                        subtitle = "Subtle tactile pulse when making choices",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(hapticsEnabled = it)) },
                    )
                    SettingsToggleRow(
                        title = "Keep screen awake",
                        subtitle = "Prevent the display from dimming while reading",
                        checked = settings.keepScreenOn,
                        onCheckedChange = { onUpdateSettings(settings.copy(keepScreenOn = it)) },
                    )
                }
            }

            // 7. In-App GitHub Updater
            item(key = "updater_section") {
                SettingsSectionCard(title = "App Updates (GitHub Releases)", icon = Icons.Rounded.SystemUpdate) {
                    Text(
                        text = "Installed version: v$appVersion • Source: SNchipset-R/Magium-Android",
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
                                Text("New version available: v${updateInfo.latestVersion}", style = MaterialTheme.typography.titleMedium, color = p.gold)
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
                                        Text("Download & Install Update", fontWeight = FontWeight.Bold)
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
                            text = if (isCheckingUpdate) "Checking GitHub…" else "Check for Updates Now",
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
                                text = "Grant 50 available stat points to your current run",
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
