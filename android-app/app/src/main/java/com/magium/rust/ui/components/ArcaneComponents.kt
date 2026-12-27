package com.magium.rust.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magium.rust.AchievementToastDto
import com.magium.rust.ChoiceViewDto
import com.magium.rust.MagiumTab
import com.magium.rust.R
import com.magium.rust.StatCheckBannerDto
import com.magium.rust.VoicePlaybackState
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
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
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
 * Custom drawn Arcane Vector Icons for the collapsible Bubble Dock — unique, crisp,
 * geometric fantasy emblems (Grimoire, Faceted Crystal, Wax-Seal Scroll, Chalice, Astrolabe).
 */
@Composable
private fun ArcaneGlyphIcon(
    tab: MagiumTab,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (tab) {
            MagiumTab.STORY -> {
                // Open Grimoire with center spine & bookmark ribbon
                val leftPage = Path().apply {
                    moveTo(w * 0.50f, h * 0.24f)
                    quadraticTo(w * 0.30f, h * 0.16f, w * 0.12f, h * 0.24f)
                    lineTo(w * 0.12f, h * 0.78f)
                    quadraticTo(w * 0.30f, h * 0.72f, w * 0.50f, h * 0.80f)
                }
                val rightPage = Path().apply {
                    moveTo(w * 0.50f, h * 0.24f)
                    quadraticTo(w * 0.70f, h * 0.16f, w * 0.88f, h * 0.24f)
                    lineTo(w * 0.88f, h * 0.78f)
                    quadraticTo(w * 0.70f, h * 0.72f, w * 0.50f, h * 0.80f)
                }
                drawPath(leftPage, tint, style = stroke)
                drawPath(rightPage, tint, style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.24f), Offset(w * 0.50f, h * 0.80f), sw)
            }
            MagiumTab.STATS -> {
                // Faceted Arcane Stat Crystal
                val crystal = Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    lineTo(w * 0.84f, h * 0.38f)
                    lineTo(w * 0.50f, h * 0.92f)
                    lineTo(w * 0.16f, h * 0.38f)
                    close()
                }
                drawPath(crystal, tint, style = stroke)
                drawLine(tint, Offset(w * 0.16f, h * 0.38f), Offset(w * 0.84f, h * 0.38f), sw * 0.8f)
                drawLine(tint, Offset(w * 0.50f, h * 0.08f), Offset(w * 0.50f, h * 0.92f), sw * 0.7f)
            }
            MagiumTab.SAVES -> {
                // Wax-Sealed Ribbon Bookmark
                val ribbon = Path().apply {
                    moveTo(w * 0.24f, h * 0.14f)
                    lineTo(w * 0.76f, h * 0.14f)
                    lineTo(w * 0.76f, h * 0.88f)
                    lineTo(w * 0.50f, h * 0.68f)
                    lineTo(w * 0.24f, h * 0.88f)
                    close()
                }
                drawPath(ribbon, tint, style = stroke)
                drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.50f, h * 0.40f))
            }
            MagiumTab.ACHIEVEMENTS -> {
                // Crowned Trophy Chalice
                val cup = Path().apply {
                    moveTo(w * 0.24f, h * 0.16f)
                    lineTo(w * 0.76f, h * 0.16f)
                    lineTo(w * 0.68f, h * 0.50f)
                    quadraticTo(w * 0.50f, h * 0.64f, w * 0.32f, h * 0.50f)
                    close()
                }
                drawPath(cup, tint, style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.57f), Offset(w * 0.50f, h * 0.82f), sw)
                drawLine(tint, Offset(w * 0.30f, h * 0.84f), Offset(w * 0.70f, h * 0.84f), sw)
                drawArc(tint, startAngle = 90f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.10f, h * 0.20f), size = Size(w * 0.22f, h * 0.24f), style = stroke)
                drawArc(tint, startAngle = -90f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.68f, h * 0.20f), size = Size(w * 0.22f, h * 0.24f), style = stroke)
            }
            else -> {
                // Four-Point Arcane Compass Rose
                val rose = Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    lineTo(w * 0.62f, h * 0.38f)
                    lineTo(w * 0.92f, h * 0.50f)
                    lineTo(w * 0.62f, h * 0.62f)
                    lineTo(w * 0.50f, h * 0.92f)
                    lineTo(w * 0.38f, h * 0.62f)
                    lineTo(w * 0.08f, h * 0.50f)
                    lineTo(w * 0.38f, h * 0.38f)
                    close()
                }
                drawPath(rose, tint, style = stroke)
                drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.50f))
            }
        }
    }
}

@Composable
private fun ArcaneOrbEmblem(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension * 0.40f
        val sw = size.minDimension * 0.08f
        drawCircle(tint, radius = r, center = c, style = Stroke(width = sw))
        val star = Path().apply {
            moveTo(c.x, c.y - r * 0.78f)
            lineTo(c.x + r * 0.24f, c.y - r * 0.24f)
            lineTo(c.x + r * 0.78f, c.y)
            lineTo(c.x + r * 0.24f, c.y + r * 0.24f)
            lineTo(c.x, c.y + r * 0.78f)
            lineTo(c.x - r * 0.24f, c.y + r * 0.24f)
            lineTo(c.x - r * 0.78f, c.y)
            lineTo(c.x - r * 0.24f, c.y - r * 0.24f)
            close()
        }
        drawPath(star, tint)
    }
}

/**
 * Fluid spring-animated Collapsible Bubble Dock with custom Arcane Vector Icons.
 * Expands horizontally right out of the floating astrolabe orb with smooth spring bounce
 * and orb rotation (simplified cleanly in Battery Saver Mode).
 */
@Composable
fun ArcaneBubbleDock(
    currentTab: MagiumTab,
    availablePoints: Long,
    ui: Map<String, String>,
    hapticsEnabled: Boolean,
    batterySaverMode: Boolean,
    expanded: Boolean,
    onToggleExpanded: (Boolean) -> Unit,
    onSelect: (MagiumTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalMagiumPalette.current
    val haptic = LocalHapticFeedback.current

    val items = listOf(
        MagiumTab.STORY to (ui["navStory"] ?: "Story"),
        MagiumTab.STATS to (ui["navStats"] ?: "Stats"),
        MagiumTab.SAVES to (ui["navSaves"] ?: "Saves"),
        MagiumTab.ACHIEVEMENTS to (ui["navTrophies"] ?: "Trophies"),
        MagiumTab.MENU to (ui["navMenu"] ?: "Menu"),
    )

    val orbRotation by animateFloatAsState(
        targetValue = if (expanded) 135f else 0f,
        animationSpec = if (batterySaverMode) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "OrbSpin",
    )
    val dockElevation by animateDpAsState(
        targetValue = if (expanded) 16.dp else 10.dp,
        animationSpec = if (batterySaverMode) tween(0) else tween(220),
        label = "DockElev",
    )
    val orbScale by animateFloatAsState(
        targetValue = if (expanded) 0.92f else 1.0f,
        animationSpec = if (batterySaverMode) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "OrbScale",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = p.surfaceElevated.copy(alpha = 0.97f),
            border = BorderStroke(if (expanded) 1.3.dp else 1.5.dp, if (expanded) p.borderAccent else p.gold.copy(alpha = 0.85f)),
            shadowElevation = dockElevation,
            modifier = Modifier.widthIn(max = 580.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(
                    visible = expanded,
                    enter = if (batterySaverMode) fadeIn(tween(0)) else expandHorizontally(
                        expandFrom = Alignment.End,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ) + fadeIn(tween(180)),
                    exit = if (batterySaverMode) fadeOut(tween(0)) else shrinkHorizontally(
                        shrinkTowards = Alignment.End,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ) + fadeOut(tween(130)),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items.forEach { (tab, label) ->
                            val selected = currentTab == tab ||
                                (tab == MagiumTab.MENU && (currentTab == MagiumTab.SETTINGS || currentTab == MagiumTab.ABOUT))

                            Column(
                                modifier = Modifier
                                    .widthIn(min = 56.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (selected) p.goldSoft else Color.Transparent)
                                    .clickable {
                                        if (hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelect(tab)
                                        onToggleExpanded(false)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box {
                                    ArcaneGlyphIcon(
                                        tab = tab,
                                        tint = if (selected) p.gold else p.textSecondary,
                                    )
                                    if (tab == MagiumTab.STATS && availablePoints > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 5.dp, y = (-2).dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(p.gold),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) p.gold else p.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Morphing Astrolabe Toggle Orb
                Surface(
                    onClick = {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onToggleExpanded(!expanded)
                    },
                    shape = CircleShape,
                    color = if (expanded) p.surface else p.goldSoft,
                    border = BorderStroke(1.2.dp, if (expanded) p.border else p.gold),
                    modifier = Modifier
                        .size(48.dp)
                        .scale(orbScale),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (expanded) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close navigation",
                                tint = p.gold,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(orbRotation - 135f),
                            )
                        } else {
                            ArcaneOrbEmblem(
                                tint = p.gold,
                                modifier = Modifier.rotate(orbRotation),
                            )
                            if (availablePoints > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(7.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(p.gold)
                                        .border(1.5.dp, p.surfaceElevated, CircleShape),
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
private fun ArcaneSoundWaveIcon(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(21.dp)) {
        val w = size.width
        val h = size.height
        val sw = w * 0.11f
        val cy = h * 0.50f
        val heights = if (isPlaying) {
            floatArrayOf(0.28f, 0.62f, 0.88f, 0.54f, 0.30f)
        } else {
            floatArrayOf(0.22f, 0.44f, 0.66f, 0.44f, 0.22f)
        }
        val xs = floatArrayOf(0.16f, 0.33f, 0.50f, 0.67f, 0.84f)
        for (i in heights.indices) {
            val half = (h * heights[i]) / 2f
            drawLine(
                color = tint,
                start = Offset(w * xs[i], cy - half),
                end = Offset(w * xs[i], cy + half),
                strokeWidth = sw,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Experimental floating Character-Voice TTS Bubble positioned cleanly beside the Bubble Dock.
 * Tapping starts/pauses English character-voice narration; when active, a sleek compact player
 * pill springs open to show the current character speaker, situational mood, and skip/stop controls.
 */
@Composable
fun ArcaneVoiceBubble(
    playback: VoicePlaybackState,
    locale: String,
    visible: Boolean,
    hapticsEnabled: Boolean,
    batterySaverMode: Boolean,
    onTogglePlayPause: () -> Unit,
    onPrevParagraph: () -> Unit,
    onNextParagraph: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalMagiumPalette.current
    val haptic = LocalHapticFeedback.current
    val active = playback.isPlaying || playback.isPaused

    AnimatedVisibility(
        visible = visible,
        enter = if (batterySaverMode) fadeIn(tween(0)) else fadeIn(tween(180)),
        exit = if (batterySaverMode) fadeOut(tween(0)) else fadeOut(tween(120)),
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 82.dp, top = 14.dp, bottom = 14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = p.surfaceElevated.copy(alpha = 0.97f),
            border = BorderStroke(
                width = if (playback.isPlaying) 1.6.dp else 1.2.dp,
                color = if (playback.isPlaying) p.gold else p.borderAccent,
            ),
            shadowElevation = if (active) 14.dp else 9.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(
                    visible = active,
                    enter = if (batterySaverMode) fadeIn(tween(0)) else expandHorizontally(
                        expandFrom = Alignment.End,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ) + fadeIn(tween(160)),
                    exit = if (batterySaverMode) fadeOut(tween(0)) else shrinkHorizontally(
                        shrinkTowards = Alignment.End,
                        animationSpec = tween(140),
                    ) + fadeOut(tween(120)),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Column(
                            modifier = Modifier.widthIn(min = 64.dp, max = 116.dp),
                        ) {
                            Text(
                                text = playback.localizedSpeaker(locale),
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                                color = p.gold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val pausedTag = if (playback.isPaused) {
                                if (locale == "ar") " · متوقف" else " · Paused"
                            } else {
                                ""
                            }
                            Text(
                                text = "${playback.currentMood.localizedLabel(locale)}$pausedTag",
                                fontSize = 9.5.sp,
                                color = p.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = onPrevParagraph,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous paragraph",
                                tint = p.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onNextParagraph,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next paragraph",
                                tint = p.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onStop,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop narration",
                                tint = p.failure,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }

                // Main Voice Orb Button (Play / Pause)
                Surface(
                    onClick = {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onTogglePlayPause()
                    },
                    shape = CircleShape,
                    color = if (playback.isPlaying) p.gold else p.goldSoft,
                    border = BorderStroke(1.2.dp, p.gold),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            playback.isPlaying -> Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = "Pause narration",
                                tint = p.background,
                                modifier = Modifier.size(22.dp),
                            )
                            playback.isPaused -> Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Resume narration",
                                tint = p.gold,
                                modifier = Modifier.size(22.dp),
                            )
                            else -> ArcaneSoundWaveIcon(
                                isPlaying = false,
                                tint = p.gold,
                            )
                        }
                        if (!active) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(p.aura)
                                    .border(1.dp, p.surfaceElevated, CircleShape),
                            )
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
    isRtlText: Boolean = false,
) {
    val p = LocalMagiumPalette.current
    val fontFamily = resolveFontFamily(fontFamilyId)
    val baseSize = (17.5f * fontScale).sp
    val lineHeight = (29.0f * fontScale * lineHeightScale).sp
    val alignment = when {
        justifyText -> TextAlign.Justify
        isRtlText -> TextAlign.Right
        else -> TextAlign.Start
    }
    val direction = if (isRtlText) TextDirection.Rtl else TextDirection.Ltr

    val firstChar = text.firstOrNull()
    val isAsciiLetter = firstChar != null && firstChar in 'A'..'Z'
    val useDropCap = !isRtlText && dropCapEnabled && isOpeningParagraph && isAsciiLetter && text.length > 40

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
                textDirection = direction,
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
                textDirection = direction,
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

@Composable
fun ArcaneChoiceCard(
    choice: ChoiceViewDto,
    fontScale: Float,
    choiceStyle: String,
    hapticsEnabled: Boolean,
    isRtlText: Boolean = false,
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

    val shape = when (choiceStyle) {
        "minimal" -> RoundedCornerShape(12.dp)
        "card" -> RoundedCornerShape(20.dp)
        else -> RoundedCornerShape(16.dp)
    }

    Surface(
        onClick = {
            if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            onClick()
        },
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = when {
            choiceStyle == "minimal" -> Color.Transparent
            isSpecial -> p.surfaceElevated
            else -> p.surface
        },
        border = BorderStroke(
            width = if (isSpecial) 1.3.dp else 1.dp,
            color = if (isSpecial) accent.copy(alpha = 0.6f) else p.border,
        ),
        shadowElevation = if (choiceStyle == "minimal") 0.dp else if (isSpecial) 4.dp else 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (choiceStyle == "minimal") {
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(
                                accent.copy(alpha = if (isSpecial) 0.14f else 0.08f),
                                Color.Transparent,
                            ),
                        )
                    },
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (choiceStyle == "pillar") {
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
                }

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
                            textAlign = if (isRtlText) TextAlign.Right else TextAlign.Start,
                            textDirection = if (isRtlText) TextDirection.Rtl else TextDirection.Ltr,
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
