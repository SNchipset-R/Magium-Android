package com.magium.rust.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magium.rust.HistoryEntryDto
import com.magium.rust.LocaleOptionDto
import com.magium.rust.SceneViewDto
import com.magium.rust.UserSettingsDto
import com.magium.rust.ui.components.ArcaneChoiceCard
import com.magium.rust.ui.components.ArcaneDivider
import com.magium.rust.ui.components.CheckpointCallout
import com.magium.rust.ui.components.IlluminatedParagraph
import com.magium.rust.ui.components.StatCheckCallout
import com.magium.rust.ui.theme.AllMagiumPalettes
import com.magium.rust.ui.theme.LocalMagiumPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryScreen(
    scene: SceneViewDto,
    settings: UserSettingsDto,
    locales: List<LocaleOptionDto>,
    history: List<HistoryEntryDto>,
    isTranslating: Boolean,
    showQuickReaderSheet: Boolean,
    showHistorySheet: Boolean,
    scrollToken: Long,
    bottomContentPadding: PaddingValues,
    onDismissQuickReader: () -> Unit,
    onDismissHistory: () -> Unit,
    onUpdateSettings: (UserSettingsDto) -> Unit,
    onQuickLoad: () -> Unit,
    onLoadCheckpoint: () -> Unit,
    onUndo: () -> Unit,
    onChoose: (Int) -> Unit,
) {
    val p = LocalMagiumPalette.current
    val maxWidthDp = when (settings.readingWidth) {
        "compact" -> 540.dp
        "wide" -> 880.dp
        else -> 700.dp
    }

    if (showQuickReaderSheet) {
        ModalBottomSheet(
            onDismissRequest = onDismissQuickReader,
            containerColor = p.surfaceElevated,
            contentColor = p.textPrimary,
        ) {
            QuickReaderSheetContent(
                settings = settings,
                locales = locales,
                onUpdateSettings = onUpdateSettings,
            )
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = onDismissHistory,
            containerColor = p.surfaceElevated,
            contentColor = p.textPrimary,
        ) {
            StoryHistorySheetContent(
                history = history,
                hasQuickSave = scene.hasQuickSave,
                hasCheckpoint = scene.hasCheckpoint,
                canUndo = scene.canUndo,
                onUndo = {
                    onDismissHistory()
                    onUndo()
                },
                onQuickLoad = {
                    onDismissHistory()
                    onQuickLoad()
                },
                onLoadCheckpoint = {
                    onDismissHistory()
                    onLoadCheckpoint()
                },
            )
        }
    }

    AnimatedContent(
        targetState = scene to scrollToken,
        transitionSpec = {
            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(140))
        },
        label = "SceneTransition",
    ) { (currentScene, token) ->
        val listState = rememberLazyListState()
        LaunchedEffect(token) {
            listState.scrollToItem(0)
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = maxWidthDp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 16.dp,
                    bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "translating_pill") {
                    AnimatedVisibility(visible = isTranslating) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = p.goldSoft,
                            border = BorderStroke(1.dp, p.borderAccent),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = p.gold,
                                )
                                Text(
                                    text = "Translating scene…",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = p.gold,
                                )
                            }
                        }
                    }
                }

                if (currentScene.checkpointReached) {
                    item(key = "checkpoint_banner") {
                        CheckpointCallout(text = currentScene.checkpointBanner)
                    }
                }

                if (currentScene.statChecks.isNotEmpty()) {
                    itemsIndexed(
                        items = currentScene.statChecks,
                        key = { idx, sc -> "sc_${idx}_${sc.text}" },
                    ) { _, check ->
                        StatCheckCallout(banner = check)
                    }
                }

                itemsIndexed(
                    items = currentScene.paragraphs,
                    key = { idx, _ -> "para_${currentScene.id}_$idx" },
                ) { idx, para ->
                    IlluminatedParagraph(
                        text = para,
                        isOpeningParagraph = idx == 0,
                        fontScale = settings.fontScale,
                        lineHeightScale = settings.lineHeightScale,
                        fontFamilyId = settings.fontFamily,
                        justifyText = settings.justifyText,
                        dropCapEnabled = settings.dropCap,
                    )
                }

                if (currentScene.choices.isNotEmpty()) {
                    item(key = "divider_${currentScene.id}") {
                        ArcaneDivider()
                    }

                    itemsIndexed(
                        items = currentScene.choices,
                        key = { idx, ch -> "choice_${currentScene.id}_${idx}_${ch.target}" },
                    ) { _, choice ->
                        ArcaneChoiceCard(
                            choice = choice,
                            fontScale = settings.fontScale,
                            hapticsEnabled = settings.hapticsEnabled,
                            onClick = { onChoose(choice.index) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickReaderSheetContent(
    settings: UserSettingsDto,
    locales: List<LocaleOptionDto>,
    onUpdateSettings: (UserSettingsDto) -> Unit,
) {
    val p = LocalMagiumPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Reader Appearance",
            style = MaterialTheme.typography.titleLarge,
            color = p.gold,
        )

        // Horizontal 10-Theme Swatch Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AllMagiumPalettes.forEach { pal ->
                val selected = settings.theme == pal.id
                Surface(
                    onClick = { onUpdateSettings(settings.copy(theme = pal.id)) },
                    shape = RoundedCornerShape(14.dp),
                    color = pal.surface,
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) pal.gold else pal.border),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(pal.background)
                                .border(2.dp, pal.gold, CircleShape),
                        )
                        Text(
                            text = pal.displayName,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = pal.textPrimary,
                        )
                    }
                }
            }
        }

        // Font Family Pills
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
                    color = if (active) p.goldSoft else p.surface,
                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                ) {
                    Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) p.gold else p.textPrimary)
                    }
                }
            }
        }

        // Font Size & Spacing
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Font Size", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Text("${(settings.fontScale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
            }
            Slider(
                value = settings.fontScale,
                onValueChange = { onUpdateSettings(settings.copy(fontScale = it)) },
                valueRange = 0.75f..1.50f,
                colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Line Spacing", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Text("${(settings.lineHeightScale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
            }
            Slider(
                value = settings.lineHeightScale,
                onValueChange = { onUpdateSettings(settings.copy(lineHeightScale = it)) },
                valueRange = 0.85f..1.40f,
                colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
            )
        }

        // Quick Language Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            locales.forEach { loc ->
                val active = settings.locale == loc.code
                Surface(
                    onClick = { onUpdateSettings(settings.copy(locale = loc.code)) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) p.goldSoft else p.surface,
                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                ) {
                    Text(
                        text = loc.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) p.gold else p.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StoryHistorySheetContent(
    history: List<HistoryEntryDto>,
    hasQuickSave: Boolean,
    hasCheckpoint: Boolean,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onQuickLoad: () -> Unit,
    onLoadCheckpoint: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Journey Log",
            style = MaterialTheme.typography.titleLarge,
            color = p.gold,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (canUndo) {
                OutlinedButton(
                    onClick = onUndo,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, p.gold),
                ) {
                    Icon(Icons.Rounded.Undo, contentDescription = null, tint = p.gold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Undo", color = p.gold, fontSize = 12.5.sp)
                }
            }
            Button(
                enabled = hasQuickSave,
                onClick = onQuickLoad,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Quick Load", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            }
            OutlinedButton(
                enabled = hasCheckpoint,
                onClick = onLoadCheckpoint,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.borderAccent),
            ) {
                Text("Checkpoint", color = p.gold, fontSize = 12.5.sp)
            }
        }

        if (history.isEmpty()) {
            Text(
                text = "Your recent choices in this session will appear here.",
                style = MaterialTheme.typography.bodyMedium,
                color = p.textSecondary,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(history.reversed()) { entry ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = p.surface,
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = entry.header,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                                color = p.gold,
                            )
                            if (entry.excerpt.isNotBlank()) {
                                Text(
                                    text = entry.excerpt,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                    color = p.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SubdirectoryArrowRight,
                                    contentDescription = null,
                                    tint = p.success,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = entry.choiceText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                    ),
                                    color = p.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
