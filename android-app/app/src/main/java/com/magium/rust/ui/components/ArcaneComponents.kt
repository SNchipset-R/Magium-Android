package com.magium.rust.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magium.rust.AchievementToastDto
import com.magium.rust.ChoiceViewDto
import com.magium.rust.MagiumTab
import com.magium.rust.R
import com.magium.rust.StatCheckBannerDto
import com.magium.rust.ui.theme.LocalMagiumPalette
import com.magium.rust.ui.theme.resolveFontFamily

@Composable
fun ArcaneHeaderBar(
    title: String,
    subtitle: String?,
    availablePoints: Long,
    showStoryActions: Boolean,
    hasQuickSave: Boolean,
    canUndo: Boolean,
    bookProgressFraction: Float,
    onUndo: () -> Unit,
    onQuickSave: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenQuickReader: () -> Unit,
    onOpenStats: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val p = LocalMagiumPalette.current
    Surface(
        color = p.surface.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = p.gold,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }

                // Editorial Serif Title ("Magium") with Book & Chapter cleanly underneath (no icon/logo)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        letterSpacing = 0.6.sp,
                        color = if (showStoryActions) p.gold else p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.2.sp,
                            ),
                            color = p.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (showStoryActions) {
                    if (canUndo) {
                        IconButton(
                            onClick = onUndo,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Undo,
                                contentDescription = "Undo choice",
                                tint = p.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onQuickSave,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = "Quick Save",
                            tint = if (hasQuickSave) p.gold else p.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Journey Log",
                            tint = p.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenQuickReader,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Text(
                            text = "Aa",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = p.gold,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                } else {
                    Spacer(Modifier.width(8.dp))
                }

                // Quick Stat Device Pill
                val hasPoints = availablePoints > 0
                Surface(
                    onClick = onOpenStats,
                    shape = RoundedCornerShape(18.dp),
                    color = if (hasPoints) p.goldSoft else p.surfaceElevated,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (hasPoints) p.gold else p.border,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Stats",
                            tint = if (hasPoints) p.gold else p.textSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (hasPoints) "+$availablePoints" else "0",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (hasPoints) p.gold else p.textPrimary,
                        )
                    }
                }
            }

            // Subtle hairline reading progress bar along bottom edge of header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(p.border.copy(alpha = 0.6f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(bookProgressFraction.coerceIn(0.03f, 1f))
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(listOf(p.gold.copy(alpha = 0.65f), p.gold)),
                        ),
                )
            }
        }
    }
}

/**
 * Collapsible floating bottom dock hidden inside a single tactile bubble.
 * Tapping the bubble expands the full 5-tab navigation dock; tapping any tab
 * or the close pill collapses it back into the compact floating orb.
 */
@Composable
fun ArcaneBubbleDock(
    currentTab: MagiumTab,
    availablePoints: Long,
    ui: Map<String, String>,
    hapticsEnabled: Boolean,
    expanded: Boolean,
    onToggleExpanded: (Boolean) -> Unit,
    onSelect: (MagiumTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalMagiumPalette.current
    val haptic = LocalHapticFeedback.current

    val items = listOf(
        Triple(MagiumTab.STORY, ui["navStory"] ?: "Story", Icons.AutoMirrored.Rounded.MenuBook),
        Triple(MagiumTab.STATS, ui["navStats"] ?: "Stats", Icons.Rounded.Diamond),
        Triple(MagiumTab.SAVES, ui["navSaves"] ?: "Saves", Icons.Rounded.Bookmarks),
        Triple(MagiumTab.ACHIEVEMENTS, ui["navTrophies"] ?: "Trophies", Icons.Rounded.EmojiEvents),
        Triple(MagiumTab.MENU, ui["navMenu"] ?: "Menu", Icons.Rounded.GridView),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = if (expanded) Alignment.Center else Alignment.BottomEnd,
    ) {
        AnimatedContent(
            targetState = expanded,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.86f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                )) togetherWith (fadeOut(tween(130)) + scaleOut(targetScale = 0.88f))
            },
            label = "BubbleDockTransition",
        ) { isOpen ->
            if (!isOpen) {
                // Collapsed single floating bubble
                Surface(
                    onClick = {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onToggleExpanded(true)
                    },
                    shape = CircleShape,
                    color = p.surfaceElevated.copy(alpha = 0.96f),
                    border = BorderStroke(1.5.dp, p.gold.copy(alpha = 0.8f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val currentIcon = items.firstOrNull { (tab, _, _) ->
                            currentTab == tab ||
                                (tab == MagiumTab.MENU && (currentTab == MagiumTab.SETTINGS || currentTab == MagiumTab.ABOUT))
                        }?.third ?: Icons.Rounded.GridView

                        Icon(
                            imageVector = currentIcon,
                            contentDescription = "Open navigation",
                            tint = p.gold,
                            modifier = Modifier.size(24.dp),
                        )

                        if (availablePoints > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(p.gold)
                                    .border(1.5.dp, p.surfaceElevated, CircleShape),
                            )
                        }
                    }
                }
            } else {
                // Expanded full navigation dock with compact close bubble
                Surface(
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = p.surfaceElevated.copy(alpha = 0.97f),
                    border = BorderStroke(1.2.dp, p.borderAccent),
                    shadowElevation = 16.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items.forEach { (tab, label, icon) ->
                            val selected = currentTab == tab ||
                                (tab == MagiumTab.MENU && (currentTab == MagiumTab.SETTINGS || currentTab == MagiumTab.ABOUT))

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (selected) p.goldSoft else Color.Transparent)
                                    .clickable {
                                        if (hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelect(tab)
                                        onToggleExpanded(false)
                                    }
                                    .padding(vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = if (selected) p.gold else p.textSecondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    if (tab == MagiumTab.STATS && availablePoints > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 6.dp, y = (-3).dp)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(p.gold),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = label,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) p.gold else p.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Collapse back into bubble button
                        Surface(
                            onClick = { onToggleExpanded(false) },
                            shape = CircleShape,
                            color = p.surface,
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Hide dock",
                                    tint = p.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCheckCallout(banner: StatCheckBannerDto) {
    val p = LocalMagiumPalette.current
    val fg = when {
        banner.deviceLocked -> p.failure
        banner.success -> p.success
        else -> p.failure
    }
    val bg = when {
        banner.deviceLocked -> p.failureContainer
        banner.success -> p.successContainer
        else -> p.failureContainer
    }
    val icon: ImageVector = when {
        banner.deviceLocked -> Icons.Rounded.Lock
        banner.success -> Icons.Rounded.Verified
        else -> Icons.Rounded.Cancel
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = banner.text.removePrefix("[").removeSuffix("]").trim(),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                color = fg,
            )
        }
    }
}

@Composable
fun CheckpointCallout(text: String) {
    val p = LocalMagiumPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = p.goldSoft,
        border = BorderStroke(1.dp, p.gold.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.BookmarkAdded,
                contentDescription = null,
                tint = p.gold,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text.removePrefix("[").removeSuffix("]").trim(),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                color = p.gold,
            )
        }
    }
}

@Composable
fun IlluminatedParagraph(
    text: String,
    isOpeningParagraph: Boolean,
    fontScale: Float,
    lineHeightScale: Float,
    fontFamilyId: String,
    justifyText: Boolean,
    dropCapEnabled: Boolean,
) {
    val p = LocalMagiumPalette.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fontFamily = resolveFontFamily(fontFamilyId)
    val baseSize = (17.5f * fontScale).sp
    val lineHeight = (29.0f * fontScale * lineHeightScale).sp
    val alignment = if (justifyText) TextAlign.Justify else TextAlign.Start

    val firstChar = text.firstOrNull()
    val useDropCap = dropCapEnabled &&
        !isRtl &&
        isOpeningParagraph &&
        firstChar != null &&
        firstChar.isLetter() &&
        text.length > 40

    if (useDropCap) {
        val annotated = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = p.gold,
                    fontSize = (28.0f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                ),
            ) {
                append(firstChar)
            }
            append(text.substring(1))
        }
        Text(
            text = annotated,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = fontFamily,
                fontSize = baseSize,
                lineHeight = lineHeight,
                textAlign = alignment,
            ),
            color = p.textPrimary,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = fontFamily,
                fontSize = baseSize,
                lineHeight = lineHeight,
                textAlign = alignment,
            ),
            color = p.textPrimary,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun ArcaneDivider() {
    val p = LocalMagiumPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(listOf(Color.Transparent, p.borderAccent)),
                ),
        )
        Box(
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .size(8.dp)
                .rotate(45f)
                .background(p.gold.copy(alpha = 0.85f)),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(listOf(p.borderAccent, Color.Transparent)),
                ),
        )
    }
}

/**
 * Refined editorial choice card — uses a glowing accent pillar + subtle diamond
 * ornament & soft layered gradient instead of Roman numerals (I, II, III).
 */
@Composable
fun ArcaneChoiceCard(
    choice: ChoiceViewDto,
    fontScale: Float,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    val haptic = LocalHapticFeedback.current

    val isSpecial = choice.special != null
    val accent = when (choice.special) {
        "stats" -> p.aura
        "checkpoint_save", "checkpoint_load", "saves" -> p.gold
        "restart" -> p.failure
        else -> p.gold
    }
    val badgeIcon: ImageVector? = when (choice.special) {
        "stats" -> Icons.Rounded.Diamond
        "checkpoint_save" -> Icons.Rounded.BookmarkAdded
        "checkpoint_load" -> Icons.Rounded.Restore
        "saves" -> Icons.Rounded.Bookmarks
        "restart" -> Icons.Rounded.Refresh
        else -> null
    }

    Surface(
        onClick = {
            if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            onClick()
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isSpecial) p.surfaceElevated else p.surface,
        border = BorderStroke(
            width = if (isSpecial) 1.3.dp else 1.dp,
            color = if (isSpecial) accent.copy(alpha = 0.6f) else p.border,
        ),
        shadowElevation = if (isSpecial) 4.dp else 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isSpecial) 0.14f else 0.08f),
                            Color.Transparent,
                        ),
                    ),
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Sleek vertical illuminated accent pillar on the leading edge
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.45f),
                                    accent,
                                    accent.copy(alpha = 0.45f),
                                ),
                            ),
                        ),
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (badgeIcon != null) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        // Delicate rotated diamond rune instead of I / II / III
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .rotate(45f)
                                .background(accent.copy(alpha = 0.85f)),
                        )
                    }

                    Text(
                        text = choice.text,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = (15.5f * fontScale.coerceIn(0.85f, 1.3f)).sp,
                            lineHeight = (23f * fontScale.coerceIn(0.85f, 1.3f)).sp,
                        ),
                        color = p.textPrimary,
                    )

                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.75f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AchievementToastOverlay(
    toast: AchievementToastDto?,
    onDismiss: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (toast != null) {
            Surface(
                onClick = onDismiss,
                shape = RoundedCornerShape(18.dp),
                color = p.surfaceElevated,
                border = BorderStroke(1.5.dp, p.gold),
                shadowElevation = 14.dp,
                modifier = Modifier.widthIn(max = 520.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(p.goldSoft)
                            .border(1.dp, p.gold, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.magium_trophy),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = toast.title.uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 11.sp,
                                letterSpacing = 1.2.sp,
                            ),
                            color = p.gold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = toast.caption,
                            style = MaterialTheme.typography.titleMedium,
                            color = p.textPrimary,
                        )
                    }
                }
            }
        }
    }
}
