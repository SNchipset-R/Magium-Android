package com.magium.rust.ui.screens

import android.os.Build
import android.widget.Magnifier
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.magium.rust.HistoryEntryDto
import com.magium.rust.LocaleOptionDto
import com.magium.rust.SceneViewDto
import com.magium.rust.UiStrings
import com.magium.rust.UserSettingsDto
import com.magium.rust.ui.components.ArcaneChoiceCard
import com.magium.rust.ui.components.ArcaneDivider
import com.magium.rust.ui.components.CheckpointCallout
import com.magium.rust.ui.components.IlluminatedParagraph
import com.magium.rust.ui.components.MagiumPillPrefs
import com.magium.rust.ui.components.StatCheckCallout
import com.magium.rust.ui.components.createMagnifierPillOverlayDrawable
import com.magium.rust.ui.theme.AllMagiumFonts
import com.magium.rust.ui.theme.AllMagiumPalettes
import com.magium.rust.ui.theme.LocalMagiumPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryScreen(
    scene: SceneViewDto,
    settings: UserSettingsDto,
    locales: List<LocaleOptionDto>,
    history: List<HistoryEntryDto>,
    isTranslating: Boolean,
    activeSpokenParagraph: Int = -1,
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
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(context) { MagiumPillPrefs.ensureLoaded(context) }
    val pillPrefs by MagiumPillPrefs.state.collectAsState()
    val isRtlText = settings.locale == "ar" || settings.locale == "ur"

    val maxWidthDp = when (settings.readingWidth) {
        "compact" -> 540.dp
        "wide" -> 880.dp
        else -> 700.dp
    }

    val (magWidthDp, magHeightDp) = when (settings.magnifierSize) {
        "compact" -> 184.dp to 66.dp
        "large" -> 284.dp to 98.dp
        else -> 234.dp to 82.dp
    }

    // Hardware-accelerated pill Magnifier (Android 9+ / API 28+) with crisp thin rim overlay (API 29+)
    val magnifier = remember(
        view,
        settings.magnifierEnabled,
        settings.magnifierZoom,
        settings.magnifierSize,
        pillPrefs,
        p.gold,
        p.isDark,
    ) {
        if (!settings.magnifierEnabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            null
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val wPx = with(density) { magWidthDp.roundToPx() }
            val hPx = with(density) { magHeightDp.roundToPx() }
            val rimPx = with(density) { pillPrefs.rimThicknessDp.dp.toPx() }
            val overlayDrawable = createMagnifierPillOverlayDrawable(
                rimStyle = pillPrefs.rimStyle,
                rimThicknessPx = rimPx,
                densityScale = density.density,
                accentColor = p.gold,
                isDarkTheme = p.isDark,
                showReticle = pillPrefs.showReticle,
            )
            Magnifier.Builder(view)
                .setSize(wPx, hPx)
                .setInitialZoom(settings.magnifierZoom.coerceIn(1.25f, 3.0f))
                .setCornerRadius(hPx / 2f) // True pill shape
                .setElevation(with(density) { 14.dp.toPx() })
                .setClippingEnabled(true)
                .setOverlay(overlayDrawable)
                .setDefaultSourceToMagnifierOffset(
                    0,
                    with(density) { (-pillPrefs.offsetAboveFingerDp).dp.roundToPx() },
                )
                .build()
        } else {
            @Suppress("DEPRECATION")
            Magnifier(view)
        }
    }

    DisposableEffect(magnifier) {
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { magnifier?.dismiss() }
            }
        }
    }

    var containerRootOffset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var isAppResumed by remember { mutableStateOf(true) }

    // Automatically dismiss hardware Magnifier when app goes to background or screen locks (0% background GPU drain)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, magnifier) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                isAppResumed = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { magnifier?.dismiss() }
                }
            } else if (event == Lifecycle.Event.ON_RESUME) {
                isAppResumed = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val alwaysOnActive = isAppResumed &&
        settings.magnifierEnabled &&
        pillPrefs.alwaysOn &&
        magnifier != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
        !showQuickReaderSheet &&
        !showHistorySheet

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
                locale = settings.locale,
                hasQuickSave = scene.hasQuickSave,
                hasCheckpoint = scene.hasCheckpoint,
                canUndo = scene.canUndo,
                isRtlText = isRtlText,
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

    val paragraphGap = (14f * settings.paragraphSpacing).dp
    val listState = rememberLazyListState()
    LaunchedEffect(scrollToken) {
        listState.scrollToItem(0)
    }

    // Gently keep the currently spoken paragraph visible during TTS narration
    LaunchedEffect(activeSpokenParagraph, scene.id) {
        if (activeSpokenParagraph >= 0) {
            val baseOffset = 1 + (if (scene.checkpointReached) 1 else 0) + scene.statChecks.size
            val targetItem = baseOffset + activeSpokenParagraph
            val visible = listState.layoutInfo.visibleItemsInfo.map { it.index }
            if (targetItem !in visible) {
                runCatching { listState.animateScrollToItem(targetItem) }
            }
        }
    }

    // Battery-friendly throttled refresh of Always-On Magnifier (~20fps while scrolling + 1 crisp final frame)
    // Cuts GPU PixelCopy readbacks by ~85% on 120Hz displays!
    LaunchedEffect(listState, alwaysOnActive, magnifier, scene.id, isTranslating, activeSpokenParagraph) {
        if (!alwaysOnActive || magnifier == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@LaunchedEffect
        runCatching { magnifier.update() }
        var lastUpdateMs = 0L
        snapshotFlow {
            Triple(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
                listState.isScrollInProgress,
            )
        }.collect { (_, _, scrolling) ->
            val now = android.os.SystemClock.uptimeMillis()
            if (!scrolling || now - lastUpdateMs >= 48L) {
                lastUpdateMs = now
                runCatching { magnifier.update() }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val nextRoot = coords.positionInRoot()
                val nextSize = coords.size
                if (containerRootOffset != nextRoot) containerRootOffset = nextRoot
                if (containerSize != nextSize) containerSize = nextSize
            }
            .pointerInput(
                magnifier,
                settings.magnifierEnabled,
                pillPrefs.alwaysOn,
                settings.magnifierDelayMs,
                settings.hapticsEnabled,
            ) {
                // Press-and-hold magnifier runs only when Always-On draggable mode is OFF
                if (magnifier == null || pillPrefs.alwaysOn || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@pointerInput
                val moveSlopPx = 22f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var currentPos = down.position
                    var active = false
                    var movedTooMuch = false
                    var lastShowMs = 0L

                    val holdJob = scope.launch {
                        delay(settings.magnifierDelayMs.toLong().coerceIn(250L, 1200L))
                        if (!movedTooMuch) {
                            active = true
                            if (settings.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            lastShowMs = android.os.SystemClock.uptimeMillis()
                            magnifier.show(
                                containerRootOffset.x + currentPos.x,
                                containerRootOffset.y + currentPos.y,
                            )
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            currentPos = change.position
                            if (!active) {
                                if ((currentPos - down.position).getDistance() > moveSlopPx) {
                                    movedTooMuch = true
                                    holdJob.cancel()
                                }
                            } else {
                                // Throttle GPU PixelCopy to ~30fps during finger drag
                                val now = android.os.SystemClock.uptimeMillis()
                                if (now - lastShowMs >= 32L) {
                                    lastShowMs = now
                                    magnifier.show(
                                        containerRootOffset.x + currentPos.x,
                                        containerRootOffset.y + currentPos.y,
                                    )
                                }
                            }
                        }
                    } finally {
                        holdJob.cancel()
                        if (active) {
                            magnifier.dismiss()
                        }
                    }
                }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        val currentScene = scene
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
                verticalArrangement = Arrangement.spacedBy(paragraphGap),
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
                                    text = UiStrings.t(settings.locale, "story_translating", "Translating…"),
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
                    val isSpoken = activeSpokenParagraph == idx
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isSpoken) {
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(p.goldSoft.copy(alpha = 0.55f))
                                        .border(1.dp, p.gold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        IlluminatedParagraph(
                            text = para,
                            isOpeningParagraph = idx == 0,
                            fontScale = settings.fontScale,
                            lineHeightScale = settings.lineHeightScale,
                            fontFamilyId = settings.fontFamily,
                            justifyText = settings.justifyText,
                            dropCapEnabled = settings.dropCap,
                            isRtlText = isRtlText,
                        )
                    }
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
                            choiceStyle = settings.choiceStyle,
                            hapticsEnabled = settings.hapticsEnabled,
                            isRtlText = isRtlText,
                            onClick = { onChoose(choice.index) },
                        )
                    }
                }
            }

            // Isolated Always-On Draggable Magnifier Layer:
            // Dragging updates ONLY this tiny child composable — ZERO recomposition of LazyColumn or story text!
            AlwaysOnMagnifierLayer(
                active = alwaysOnActive,
                magnifier = magnifier,
                magWidthDp = magWidthDp,
                magHeightDp = magHeightDp,
                containerRootOffset = containerRootOffset,
                containerSize = containerSize,
                onClose = { MagiumPillPrefs.update(context) { it.copy(alwaysOn = false) } },
            )
        }
    }

@Composable
private fun BoxScope.AlwaysOnMagnifierLayer(
    active: Boolean,
    magnifier: Magnifier?,
    magWidthDp: androidx.compose.ui.unit.Dp,
    magHeightDp: androidx.compose.ui.unit.Dp,
    containerRootOffset: Offset,
    containerSize: IntSize,
    onClose: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    val density = LocalDensity.current
    var focusPos by remember { mutableStateOf<Offset?>(null) }
    var lastShowMs by remember { mutableLongStateOf(0L) }

    fun computeLensDisplayCenter(focus: Offset, size: IntSize): Offset {
        val wPx = with(density) { magWidthDp.toPx() }
        val hPx = with(density) { magHeightDp.toPx() }
        val gapPx = with(density) { 26.dp.toPx() }
        val minMagX = (wPx / 2f + 6f).coerceAtMost(size.width / 2f)
        val maxMagX = (size.width - wPx / 2f - 6f).coerceAtLeast(minMagX)
        val magX = focus.x.coerceIn(minMagX, maxMagX)

        val aboveY = focus.y - hPx / 2f - gapPx
        val minMagY = hPx / 2f + 6f
        val maxMagY = (size.height - hPx / 2f - 76f).coerceAtLeast(minMagY)
        val magY = if (aboveY >= minMagY) {
            aboveY.coerceIn(minMagY, maxMagY)
        } else {
            (focus.y + hPx / 2f + gapPx).coerceIn(minMagY, maxMagY)
        }
        return Offset(magX, magY)
    }

    // Push throttled (~30fps) updates to hardware Magnifier without recomposing StoryScreen!
    LaunchedEffect(active, containerSize, containerRootOffset, focusPos, magnifier) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || magnifier == null) return@LaunchedEffect
        if (!active) {
            runCatching { magnifier.dismiss() }
            return@LaunchedEffect
        }
        if (containerSize.width <= 0 || containerSize.height <= 0) return@LaunchedEffect
        val focus = focusPos ?: Offset(
            x = containerSize.width / 2f,
            y = (containerSize.height * 0.42f).coerceIn(80f, (containerSize.height - 120f).coerceAtLeast(80f)),
        ).also { focusPos = it }

        val now = android.os.SystemClock.uptimeMillis()
        val wait = 30L - (now - lastShowMs)
        if (wait > 0L) delay(wait)
        lastShowMs = android.os.SystemClock.uptimeMillis()

        val displayCenter = computeLensDisplayCenter(focus, containerSize)
        val srcX = (containerRootOffset.x + focus.x).coerceIn(
            containerRootOffset.x + 2f,
            containerRootOffset.x + containerSize.width - 2f,
        )
        val srcY = (containerRootOffset.y + focus.y).coerceIn(
            containerRootOffset.y + 4f,
            containerRootOffset.y + containerSize.height - 4f,
        )
        runCatching {
            magnifier.show(
                srcX,
                srcY,
                containerRootOffset.x + displayCenter.x,
                containerRootOffset.y + displayCenter.y,
            )
        }
    }

    val currentFocus = focusPos
    if (!active || currentFocus == null || containerSize.width <= 0 || containerSize.height <= 0) return

    val wPx = with(density) { magWidthDp.toPx() }
    val hPx = with(density) { magHeightDp.toPx() }
    val displayCenter = computeLensDisplayCenter(currentFocus, containerSize)
    val puckWidthDp = 78.dp
    val puckHeightDp = 26.dp

    fun applyDrag(dragAmount: Offset) {
        val prev = focusPos ?: currentFocus
        val edgePad = with(density) { 4.dp.toPx() }
        val minX = edgePad
        val maxX = (containerSize.width - edgePad).coerceAtLeast(minX)
        val minY = with(density) { 18.dp.toPx() }
        val maxY = (containerSize.height - with(density) { 96.dp.toPx() }).coerceAtLeast(minY)
        focusPos = Offset(
            x = (prev.x + dragAmount.x).coerceIn(minX, maxX),
            y = (prev.y + dragAmount.y).coerceIn(minY, maxY),
        )
    }

    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset {
                IntOffset(
                    x = (displayCenter.x - wPx / 2f).roundToInt(),
                    y = (displayCenter.y - hPx / 2f).roundToInt(),
                )
            }
            .size(magWidthDp, magHeightDp)
            .pointerInput(containerSize, magWidthDp, magHeightDp) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    applyDrag(dragAmount)
                }
            },
    )

    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset {
                IntOffset(
                    x = (currentFocus.x - with(density) { 5.dp.toPx() }).roundToInt(),
                    y = (currentFocus.y + with(density) { 10.dp.toPx() }).roundToInt(),
                )
            }
            .size(10.dp)
            .clip(CircleShape)
            .background(p.gold.copy(alpha = 0.22f))
            .border(1.4.dp, p.gold.copy(alpha = 0.9f), CircleShape),
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = p.surfaceElevated.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, p.gold.copy(alpha = 0.85f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset {
                val puckWPx = with(density) { puckWidthDp.toPx() }
                val puckHPx = with(density) { puckHeightDp.toPx() }
                val px = (currentFocus.x - puckWPx / 2f)
                    .coerceIn(6f, (containerSize.width - puckWPx - 6f).coerceAtLeast(6f))
                val py = (currentFocus.y + with(density) { 24.dp.toPx() })
                    .coerceIn(6f, (containerSize.height - puckHPx - 76f).coerceAtLeast(6f))
                IntOffset(px.roundToInt(), py.roundToInt())
            }
            .size(puckWidthDp, puckHeightDp)
            .pointerInput(containerSize, magWidthDp, magHeightDp) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    applyDrag(dragAmount)
                }
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenWith,
                contentDescription = "Drag magnifier",
                tint = p.gold,
                modifier = Modifier.size(15.dp),
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(20.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close always-on magnifier",
                    tint = p.textSecondary,
                    modifier = Modifier.size(13.dp),
                )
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
    val context = LocalContext.current
    val pillPrefs by MagiumPillPrefs.state.collectAsState()
    val loc = settings.locale
    var fontDraft by remember(settings.fontScale) { mutableFloatStateOf(settings.fontScale) }
    var lineDraft by remember(settings.lineHeightScale) { mutableFloatStateOf(settings.lineHeightScale) }
    var eyeDraft by remember(settings.eyeFilterStrength) { mutableFloatStateOf(settings.eyeFilterStrength) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = UiStrings.t(loc, "qr_title", "Quick Reader"),
                style = MaterialTheme.typography.titleLarge,
                color = p.gold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Quick Magnifying Pill Toggle Chip
                Surface(
                    onClick = { onUpdateSettings(settings.copy(magnifierEnabled = !settings.magnifierEnabled)) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (settings.magnifierEnabled) p.goldSoft else p.surface,
                    border = BorderStroke(1.dp, if (settings.magnifierEnabled) p.gold else p.border),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomIn,
                            contentDescription = "Magnifying Pill",
                            tint = if (settings.magnifierEnabled) p.gold else p.textSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (settings.magnifierEnabled) UiStrings.t(loc, "qr_lens_on", "Lens ON") else UiStrings.t(loc, "qr_lens", "Lens"),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = if (settings.magnifierEnabled) p.gold else p.textSecondary,
                        )
                    }
                }
                if (settings.magnifierEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Surface(
                        onClick = {
                            MagiumPillPrefs.update(context) { it.copy(alwaysOn = !it.alwaysOn) }
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = if (pillPrefs.alwaysOn) p.goldSoft else p.surface,
                        border = BorderStroke(1.dp, if (pillPrefs.alwaysOn) p.gold else p.border),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenWith,
                                contentDescription = "Always-on draggable lens",
                                tint = if (pillPrefs.alwaysOn) p.gold else p.textSecondary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (pillPrefs.alwaysOn) "Pin ON" else "Pin",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                color = if (pillPrefs.alwaysOn) p.gold else p.textSecondary,
                            )
                        }
                    }
                }
                // Quick Eye Protection Filter Chip
                Surface(
                    onClick = { onUpdateSettings(settings.copy(eyeFilterEnabled = !settings.eyeFilterEnabled)) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (settings.eyeFilterEnabled) p.goldSoft else p.surface,
                    border = BorderStroke(1.dp, if (settings.eyeFilterEnabled) p.gold else p.border),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = "Eye filter",
                            tint = if (settings.eyeFilterEnabled) p.gold else p.textSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (settings.eyeFilterEnabled) UiStrings.t(loc, "qr_eye_on", "Eye ON") else UiStrings.t(loc, "qr_eye_filter", "Eye Filter"),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                            color = if (settings.eyeFilterEnabled) p.gold else p.textSecondary,
                        )
                    }
                }
            }
        }

        if (settings.eyeFilterEnabled) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(UiStrings.t(loc, "qr_eye_warmth", "Eye Filter Warmth"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Text("${(eyeDraft * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
            }
            Slider(
                value = eyeDraft,
                onValueChange = { eyeDraft = it },
                onValueChangeFinished = { onUpdateSettings(settings.copy(eyeFilterStrength = eyeDraft)) },
                valueRange = 0.05f..0.60f,
                colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
            )
        }

        // 10-Theme Horizontal Swatch Strip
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

        // 8-Font Horizontal Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AllMagiumFonts.forEach { fontOpt ->
                val active = settings.fontFamily == fontOpt.id
                Surface(
                    onClick = { onUpdateSettings(settings.copy(fontFamily = fontOpt.id)) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) p.goldSoft else p.surface,
                    border = BorderStroke(1.dp, if (active) p.gold else p.border),
                ) {
                    Text(
                        text = fontOpt.displayName,
                        fontFamily = fontOpt.family,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = if (active) p.gold else p.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Debounced Font Size & Line Spacing Sliders (zero disk-write spam!)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(UiStrings.t(loc, "typo_font_size", "Font Size"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Text("${(fontDraft * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
            }
            Slider(
                value = fontDraft,
                onValueChange = { fontDraft = it },
                onValueChangeFinished = { onUpdateSettings(settings.copy(fontScale = fontDraft)) },
                valueRange = 0.75f..1.50f,
                colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(UiStrings.t(loc, "typo_line_spacing", "Line Spacing"), style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Text("${(lineDraft * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = p.gold)
            }
            Slider(
                value = lineDraft,
                onValueChange = { lineDraft = it },
                onValueChangeFinished = { onUpdateSettings(settings.copy(lineHeightScale = lineDraft)) },
                valueRange = 0.85f..1.40f,
                colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.gold),
            )
        }

        // 20-Language Horizontal Strip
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
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = if (active) p.gold else p.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StoryHistorySheetContent(
    history: List<HistoryEntryDto>,
    locale: String,
    hasQuickSave: Boolean,
    hasCheckpoint: Boolean,
    canUndo: Boolean,
    isRtlText: Boolean,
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
            text = UiStrings.t(locale, "history_title", "Journey Log"),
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
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, tint = p.gold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(UiStrings.t(locale, "history_undo", "Undo"), color = p.gold, fontSize = 12.5.sp)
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
                Text(UiStrings.t(locale, "history_quick_load", "Quick Load"), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            }
            OutlinedButton(
                enabled = hasCheckpoint,
                onClick = onLoadCheckpoint,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, p.borderAccent),
            ) {
                Text(UiStrings.t(locale, "history_checkpoint", "Checkpoint"), color = p.gold, fontSize = 12.5.sp)
            }
        }

        if (history.isEmpty()) {
            Text(
                text = UiStrings.t(locale, "history_empty", "Your recent choices in this session will appear here."),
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
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 12.5.sp,
                                        textAlign = if (isRtlText) TextAlign.Right else TextAlign.Start,
                                        textDirection = if (isRtlText) TextDirection.Rtl else TextDirection.Ltr,
                                    ),
                                    color = p.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(),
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
                                        textAlign = if (isRtlText) TextAlign.Right else TextAlign.Start,
                                        textDirection = if (isRtlText) TextDirection.Rtl else TextDirection.Ltr,
                                    ),
                                    color = p.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
