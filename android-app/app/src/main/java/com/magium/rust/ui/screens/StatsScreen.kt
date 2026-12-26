package com.magium.rust.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magium.rust.StatCheckBannerDto
import com.magium.rust.StatEntryDto
import com.magium.rust.StatsViewDto
import com.magium.rust.ui.components.StatCheckCallout
import com.magium.rust.ui.theme.LocalMagiumPalette
import kotlinx.coroutines.delay

private val STAT_DESCRIPTIONS = mapOf(
    "strength" to "Raw physical power for lifting boulders, breaking restraints, and overpowering enemies in melee.",
    "agility" to "Running speed and quick bursts of movement to dodge hazards or close distance fast.",
    "toughness" to "Endurance and resistance to heavy blows, poison, heat, and magical shockwaves.",
    "reflexes" to "Split-second reaction time for dodging arrows, spells, and ambush attacks.",
    "hearing" to "Keen ears for detecting distant footsteps, whispered secrets, and hidden foes.",
    "perception" to "Sharp eyes for spotting traps, subtle tells, clues, and weaknesses in combat.",
    "ancient_languages" to "Ability to read ancient runes, inscriptions, and speak with beasts and spirits.",
    "combat_technique" to "Martial skill with swords, daggers, crossbows, and tactical hand-to-hand fighting.",
    "premonition" to "A sixth sense warning Barry of imminent danger moments before it strikes.",
    "bluff" to "Concealing your aura and intentions so powerful mages cannot read you.",
    "magical_sense" to "Perceiving magical auras, illusions, enchantments, and hidden spells around you.",
    "aura_hardening" to "Reinforcing your aura against mental intrusion, soul attacks, and aura manipulation.",
    "magical_power" to "Raw arcane output channeled during Barry's magical awakening.",
    "magical_knowledge" to "Deep intuitive mastery over complex spellcraft and magical theory.",
)

@Composable
fun StatsScreen(
    stats: StatsViewDto,
    ui: Map<String, String>,
    hapticsEnabled: Boolean,
    bottomContentPadding: PaddingValues,
    onApplyStats: (Map<String, Long>) -> Unit,
    onMarkIntroSeen: () -> Unit,
    onReturnToGame: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    val haptic = LocalHapticFeedback.current

    var pendingDeltas by remember(stats) { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var infoStat by remember { mutableStateOf<StatEntryDto?>(null) }
    val totalPending = pendingDeltas.values.sum()
    val remainingPoints = (stats.availablePoints - totalPending).coerceAtLeast(0L)

    // Iconic Ch6-Eiden-vs-dragon easter egg: dramatic countdown from 10 down to actual values
    var easterEggCounter by remember(stats.maximizedEasterEgg) {
        mutableIntStateOf(if (stats.maximizedEasterEgg) 10 else -1)
    }
    LaunchedEffect(stats.maximizedEasterEgg) {
        if (stats.maximizedEasterEgg) {
            for (v in 10 downTo 0) {
                easterEggCounter = v
                delay(1500L)
            }
            easterEggCounter = -1
        }
    }

    infoStat?.let { st ->
        AlertDialog(
            onDismissRequest = { infoStat = null },
            containerColor = p.surfaceElevated,
            title = { Text(st.label, color = p.gold, style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = STAT_DESCRIPTIONS[st.key] ?: "Increases Barry's aptitude for ${st.label} checks throughout Varathia.",
                    color = p.textPrimary,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                )
            },
            confirmButton = {
                TextButton(onClick = { infoStat = null }) {
                    Text("Close", color = p.gold)
                }
            },
        )
    }

    if (!stats.statsIntroSeen) {
        AlertDialog(
            onDismissRequest = onMarkIntroSeen,
            containerColor = p.surfaceElevated,
            titleContentColor = p.gold,
            textContentColor = p.textPrimary,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Diamond, contentDescription = null, tint = p.gold)
                    Text(
                        text = ui["statsHeaderText"] ?: "Stat Device",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stats.introText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.textPrimary,
                    )
                    StatCheckCallout(
                        StatCheckBannerDto(text = stats.exampleFail, success = false),
                    )
                    StatCheckCallout(
                        StatCheckBannerDto(text = stats.exampleSuccess, success = true),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onMarkIntroSeen,
                    colors = ButtonDefaults.buttonColors(containerColor = p.gold, contentColor = p.background),
                ) {
                    Text(ui["statsIntroductionButton"] ?: "Continue to stats screen")
                }
            },
        )
    }

    fun incrementStat(key: String) {
        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val cur = pendingDeltas[key] ?: 0L
        pendingDeltas = pendingDeltas + (key to (cur + 1L))
    }

    fun decrementStat(key: String) {
        val cur = pendingDeltas[key] ?: 0L
        if (cur > 1L) {
            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            pendingDeltas = pendingDeltas + (key to (cur - 1L))
        } else if (cur == 1L) {
            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            pendingDeltas = pendingDeltas - key
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val columns = if (maxWidth >= 600.dp) 3 else 2

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Arcane Stat Device Core Banner
            item(key = "stat_core_banner") {
                val displayedPoints = if (easterEggCounter >= 0) {
                    maxOf(easterEggCounter.toLong(), remainingPoints)
                } else {
                    remainingPoints
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.2.dp, p.borderAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(p.goldSoft, Color.Transparent, p.auraContainer),
                                ),
                            )
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = (ui["statsAvailablePointsText"] ?: "Available Points").uppercase(),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 11.sp,
                                        letterSpacing = 1.4.sp,
                                    ),
                                    color = p.gold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (stats.maximizedEasterEgg && easterEggCounter >= 0) {
                                        "STAT DEVICE OVERDRIVE"
                                    } else {
                                        "Max level: ${stats.maxStat} • Tap i for stat lore"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = p.textSecondary,
                                )
                            }
                            Text(
                                text = displayedPoints.toString(),
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 38.sp,
                                color = p.gold,
                            )
                        }
                    }
                }
            }

            // Book 3 Ch 11+ Magical Awakening Stats
            val magicStats = stats.stats.filter { it.category == "magic" }
            if (magicStats.isNotEmpty()) {
                item(key = "magic_section_title") {
                    SectionLabel(title = "MAGICAL AWAKENING", color = p.magicGold)
                }
                item(key = "magic_grid") {
                    StatGridRows(
                        items = magicStats,
                        columns = 2,
                        pendingDeltas = emptyMap(),
                        remainingPoints = 0,
                        easterEggCounter = easterEggCounter,
                        onIncrement = {},
                        onDecrement = {},
                        onInfo = { infoStat = it },
                    )
                }
            }

            // Core Stats Grid
            val coreStats = stats.stats.filter { it.category != "magic" && it.category != "aura" }
            item(key = "core_section_title") {
                SectionLabel(title = "CORE ATTRIBUTES", color = p.gold)
            }
            item(key = "core_grid") {
                StatGridRows(
                    items = coreStats,
                    columns = columns,
                    pendingDeltas = pendingDeltas,
                    remainingPoints = remainingPoints,
                    easterEggCounter = easterEggCounter,
                    onIncrement = { incrementStat(it) },
                    onDecrement = { decrementStat(it) },
                    onInfo = { infoStat = it },
                )
            }

            // Book 3 Ch 4+ Aura Mastery Stats
            val auraStats = stats.stats.filter { it.category == "aura" }
            if (auraStats.isNotEmpty()) {
                item(key = "aura_section_title") {
                    SectionLabel(title = "AURA MASTERY", color = p.aura)
                }
                item(key = "aura_grid") {
                    StatGridRows(
                        items = auraStats,
                        columns = columns,
                        pendingDeltas = pendingDeltas,
                        remainingPoints = remainingPoints,
                        easterEggCounter = easterEggCounter,
                        onIncrement = { incrementStat(it) },
                        onDecrement = { decrementStat(it) },
                        onInfo = { infoStat = it },
                    )
                }
            }

            // Pending Confirmation Controls
            item(key = "confirm_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnimatedVisibility(visible = totalPending > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { pendingDeltas = emptyMap() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, p.border),
                            ) {
                                Text(
                                    text = ui["statsCancelText"] ?: "Cancel changes",
                                    color = p.textPrimary,
                                )
                            }
                            Button(
                                onClick = {
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    val toCommit = pendingDeltas
                                    pendingDeltas = emptyMap()
                                    onApplyStats(toCommit)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = p.gold,
                                    contentColor = p.background,
                                ),
                            ) {
                                Text(
                                    text = "${ui["statsConfirmText"] ?: "Confirm"} (+$totalPending)",
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onReturnToGame,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, p.borderAccent),
                    ) {
                        Text(
                            text = ui["statsReturnToGameText"] ?: "Return to game",
                            color = p.gold,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(title: String, color: Color) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(
            fontSize = 11.5.sp,
            letterSpacing = 1.5.sp,
        ),
        color = color,
        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
    )
}

@Composable
private fun StatGridRows(
    items: List<StatEntryDto>,
    columns: Int,
    pendingDeltas: Map<String, Long>,
    remainingPoints: Long,
    easterEggCounter: Int,
    onIncrement: (String) -> Unit,
    onDecrement: (String) -> Unit,
    onInfo: (StatEntryDto) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { stat ->
                    val pending = pendingDeltas[stat.key] ?: 0L
                    val effectiveVal = stat.value + pending
                    val canSpend = stat.spendable && remainingPoints > 0 && effectiveVal < stat.maxValue
                    StatCard(
                        stat = stat,
                        effectiveVal = effectiveVal,
                        pending = pending,
                        canSpend = canSpend,
                        easterEggCounter = easterEggCounter,
                        modifier = Modifier.weight(1f),
                        onIncrement = { if (canSpend) onIncrement(stat.key) },
                        onDecrement = { if (pending > 0) onDecrement(stat.key) },
                        onInfo = { onInfo(stat) },
                    )
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    stat: StatEntryDto,
    effectiveVal: Long,
    pending: Long,
    canSpend: Boolean,
    easterEggCounter: Int,
    modifier: Modifier = Modifier,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onInfo: () -> Unit,
) {
    val p = LocalMagiumPalette.current
    val accent = when (stat.category) {
        "magic" -> p.magicGold
        "aura" -> p.aura
        "senses" -> p.success
        else -> p.gold
    }
    val shownVal = if (easterEggCounter >= 0) {
        maxOf(easterEggCounter.toLong(), effectiveVal)
    } else {
        effectiveVal
    }

    val isHighlighted = pending > 0
    Surface(
        onClick = onIncrement,
        enabled = stat.spendable,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (isHighlighted) accent.copy(alpha = 0.14f) else p.surface,
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 1.dp,
            color = when {
                isHighlighted -> accent
                canSpend -> accent.copy(alpha = 0.45f)
                else -> p.border
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = stat.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = p.textPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                )
                IconButton(
                    onClick = onInfo,
                    modifier = Modifier.size(22.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Stat Lore",
                        tint = p.textSecondary.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = shownVal.toString(),
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = if (shownVal > 0) accent else p.textSecondary,
                    )
                    if (stat.spendable) {
                        Text(
                            text = "/ ${stat.maxValue}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.textSecondary,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                }

                if (pending > 0 || canSpend) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (pending > 0) {
                            Surface(
                                onClick = onDecrement,
                                shape = CircleShape,
                                color = p.surfaceElevated,
                                border = BorderStroke(1.dp, p.border),
                                modifier = Modifier.size(26.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "Undo point",
                                        tint = p.textPrimary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                        if (canSpend) {
                            Surface(
                                onClick = onIncrement,
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, accent),
                                modifier = Modifier.size(26.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add point",
                                        tint = accent,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Segmented Arcane Crystal Level Meter
            if (stat.spendable && stat.maxValue in 1..10) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (seg in 1..stat.maxValue.toInt()) {
                        val filled = seg <= effectiveVal
                        val isNew = seg > stat.value && seg <= effectiveVal
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    when {
                                        isNew -> accent
                                        filled -> accent.copy(alpha = 0.72f)
                                        else -> p.border.copy(alpha = 0.65f)
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }
}
