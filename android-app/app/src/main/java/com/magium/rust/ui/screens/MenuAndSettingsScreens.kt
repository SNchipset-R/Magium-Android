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
import com.magium.rust.UserSettingsDto
import com.magium.rust.ui.theme.AllMagiumPalettes
import com.magium.rust.ui.theme.LocalMagiumPalette
import com.magium.rust.ui.theme.resolveFontFamily

@Composable
fun MenuScreen(
    ui: Map<String, String>,
    hasCheckpoint: Boolean,
    hasQuickSave: Boolean,
    sceneHeader: String,
    bottomContentPadding: PaddingValues,
    onNavigate: (MagiumTab) -> Unit,
    onNewGame: () -> Unit,
    onQuickLoad: () -> Unit,
    onLoadCheckpoint: () -> Unit,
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
                                .size(68.dp)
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
                            text = "By SNchipset",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 12.5.sp,
                                letterSpacing = 1.2.sp,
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
                    subtitle = "50 save slots + import & export",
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
                    subtitle = "10 themes, 5 languages, typography & reader options",
                    icon = Icons.Rounded.Tune,
                    accent = p.aura,
                    onClick = { onNavigate(MagiumTab.SETTINGS) },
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
    bottomContentPadding: PaddingValues,
    onUpdateSettings: (UserSettingsDto) -> Unit,
    onActivateCheatMode: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    var showCheatConfirm by remember { mutableStateOf(false) }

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
            // 10 Curated Themes (2-column Visual Cards)
            item(key = "theme_picker") {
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Themes", style = MaterialTheme.typography.titleMedium, color = p.gold)
                            Text("${AllMagiumPalettes.size} themes", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp), color = p.textSecondary)
                        }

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
                                                        Box(
                                                            modifier = Modifier
                                                                .size(18.dp)
                                                                .clip(CircleShape)
                                                                .background(pal.background)
                                                                .border(1.5.dp, pal.gold, CircleShape),
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .size(18.dp)
                                                                .clip(CircleShape)
                                                                .background(pal.gold),
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .size(18.dp)
                                                                .clip(CircleShape)
                                                                .background(pal.aura),
                                                        )
                                                    }
                                                    if (selected) {
                                                        Icon(
                                                            Icons.Rounded.CheckCircle,
                                                            contentDescription = null,
                                                            tint = pal.gold,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = pal.displayName,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp),
                                                    color = pal.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = pal.subtitle,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                                    color = pal.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    if (rowPals.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // 5-Language Switcher + Auto-Translate Story Toggle
            item(key = "language_picker") {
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
                        Text(
                            text = ui["settingsLanguageText"] ?: "Language",
                            style = MaterialTheme.typography.titleMedium,
                            color = p.gold,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            locales.chunked(2).forEach { rowLocs ->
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
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = loc.name,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                                                    color = if (active) p.gold else p.textPrimary,
                                                )
                                                if (active) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = p.gold, modifier = Modifier.size(17.dp))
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
                            subtitle = "Translates chapters for العربية, Español & Deutsch and caches them offline",
                            checked = settings.autoTranslateStory,
                            onCheckedChange = { onUpdateSettings(settings.copy(autoTranslateStory = it)) },
                        )
                    }
                }
            }

            // Typography & Layout Settings + Live Preview
            item(key = "typography_settings") {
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
                        Text("Reading Typography", style = MaterialTheme.typography.titleMedium, color = p.gold)

                        // Font Family
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("serif" to "Serif", "sans" to "Sans", "mono" to "Mono").forEach { (id, label) ->
                                val active = settings.fontFamily == id
                                Surface(
                                    onClick = { onUpdateSettings(settings.copy(fontFamily = id)) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            fontFamily = resolveFontFamily(id),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) p.gold else p.textPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        // Reading Width (great for big-screen phones & tablets)
                        Text("Page Width", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("compact" to "Compact", "balanced" to "Balanced", "wide" to "Wide").forEach { (id, label) ->
                                val active = settings.readingWidth == id
                                Surface(
                                    onClick = { onUpdateSettings(settings.copy(readingWidth = id)) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) p.goldSoft else p.surfaceElevated,
                                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                                ) {
                                    Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) p.gold else p.textPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Font Size", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            Text("${(settings.fontScale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
                        }
                        Slider(
                            value = settings.fontScale,
                            onValueChange = { onUpdateSettings(settings.copy(fontScale = it)) },
                            valueRange = 0.75f..1.50f,
                            colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
                        )

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Line Spacing", style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                            Text("${(settings.lineHeightScale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
                        }
                        Slider(
                            value = settings.lineHeightScale,
                            onValueChange = { onUpdateSettings(settings.copy(lineHeightScale = it)) },
                            valueRange = 0.85f..1.40f,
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
                                    fontSize = (17.5f * settings.fontScale).sp,
                                    lineHeight = (29.0f * settings.fontScale * settings.lineHeightScale).sp,
                                    textAlign = if (settings.justifyText) TextAlign.Justify else TextAlign.Start,
                                ),
                                color = p.textPrimary,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }

            // Reader Experience Toggles
            item(key = "reader_toggles") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = p.surface,
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Reader Experience", style = MaterialTheme.typography.titleMedium, color = p.gold)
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
            }

            // Cheat Mode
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
                            text = "• Books Included: Complete Books 1, 2 & 3\n" +
                                "• Languages: English, العربية (RTL), Español, Français, Deutsch\n" +
                                "• Story Data & Preservation: thuiop/magium-dev (MIT License)\n" +
                                "• Save Compatibility: Full LZ-String Base64 save transfer\n" +
                                "• Modern Android: Edge-to-edge display, adaptive large-screen layout & predictive back",
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = p.textSecondary,
                        )
                    }
                }
            }
        }
    }
}
