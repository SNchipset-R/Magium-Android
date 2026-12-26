package com.magium.rust.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magium.rust.BookAchievementsDto
import com.magium.rust.R
import com.magium.rust.ui.theme.LocalMagiumPalette

private enum class TrophyFilter { ALL, UNLOCKED, LOCKED }

@Composable
fun AchievementsScreen(
    books: List<BookAchievementsDto>,
    totalUnlocked: Int,
    totalCount: Int,
    ui: Map<String, String>,
    bottomContentPadding: PaddingValues,
    onRequestBookTranslation: (Int) -> Unit,
) {
    val p = LocalMagiumPalette.current
    var selectedBookIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(TrophyFilter.ALL) }
    val expandedChapters = remember { mutableStateMapOf<String, Boolean>() }

    val selectedBook = books.getOrNull(selectedBookIndex) ?: books.firstOrNull()
    LaunchedEffect(selectedBook?.bookNum) {
        selectedBook?.let { onRequestBookTranslation(it.bookNum) }
    }

    val progress = if (totalCount > 0) totalUnlocked.toFloat() / totalCount.toFloat() else 0f

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = bottomContentPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Overall Mastery Card
            item(key = "mastery_header") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = p.surfaceElevated,
                    border = BorderStroke(1.2.dp, p.borderAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.magium_trophy),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp),
                                )
                                Column {
                                    Text(
                                        text = ui["achievementsMenuHeaderText"] ?: "Achievements",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = p.textPrimary,
                                    )
                                    Text(
                                        text = "$totalUnlocked / $totalCount",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = p.textSecondary,
                                    )
                                }
                            }
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = p.gold,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = p.gold,
                            trackColor = p.border,
                        )
                    }
                }
            }

            // Book Selector Pills
            item(key = "book_selector") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    books.forEachIndexed { idx, book ->
                        val active = idx == selectedBookIndex
                        Surface(
                            onClick = { selectedBookIndex = idx },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) p.goldSoft else p.surface,
                            border = BorderStroke(1.dp, if (active) p.gold else p.border),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = book.bookLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) p.gold else p.textPrimary,
                                )
                                Text(
                                    text = "${book.unlockedCount}/${book.totalCount}",
                                    fontSize = 11.sp,
                                    color = p.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Search + Filter Chips
            item(key = "search_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = p.textSecondary) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = p.textSecondary)
                                }
                            }
                        },
                        placeholder = { Text("Search achievements…", color = p.textSecondary) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            TrophyFilter.ALL to "All",
                            TrophyFilter.UNLOCKED to "Unlocked",
                            TrophyFilter.LOCKED to "Locked",
                        ).forEach { (mode, label) ->
                            val active = filter == mode
                            Surface(
                                onClick = { filter = mode },
                                shape = RoundedCornerShape(20.dp),
                                color = if (active) p.goldSoft else p.surface,
                                border = BorderStroke(1.dp, if (active) p.gold else p.border),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = if (active) p.gold else p.textSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Chapters Accordion
            if (selectedBook != null) {
                val query = searchQuery.trim().lowercase()
                val filteredChapters = selectedBook.chapters.mapNotNull { ch ->
                    val matchingItems = ch.items.filter { item ->
                        val statusMatch = when (filter) {
                            TrophyFilter.ALL -> true
                            TrophyFilter.UNLOCKED -> item.unlocked
                            TrophyFilter.LOCKED -> !item.unlocked
                        }
                        val textMatch = query.isEmpty() ||
                            item.title.lowercase().contains(query) ||
                            item.caption.lowercase().contains(query)
                        statusMatch && textMatch
                    }
                    if (matchingItems.isEmpty() && (query.isNotEmpty() || filter != TrophyFilter.ALL)) {
                        null
                    } else {
                        ch to matchingItems
                    }
                }

                items(
                    items = filteredChapters,
                    key = { (ch, _) -> "b${selectedBook.bookNum}_ch${ch.chapterNum}" },
                ) { (ch, itemsToShow) ->
                    val chKey = "b${selectedBook.bookNum}_ch${ch.chapterNum}"
                    val expanded = query.isNotEmpty() || filter != TrophyFilter.ALL || (expandedChapters[chKey] ?: (ch.chapterNum == 1))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = p.surface,
                        border = BorderStroke(1.dp, if (ch.unlockedCount == ch.totalCount && ch.totalCount > 0) p.borderAccent else p.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedChapters[chKey] = !expanded }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = ch.chapterLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = p.textPrimary,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${ch.unlockedCount} / ${ch.totalCount}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (ch.unlockedCount > 0) p.gold else p.textSecondary,
                                    )
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = p.textSecondary,
                                    )
                                }
                            }

                            AnimatedVisibility(visible = expanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsToShow.forEach { ach ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (ach.unlocked) p.goldSoft else p.surfaceElevated,
                                            border = BorderStroke(
                                                1.dp,
                                                if (ach.unlocked) p.gold.copy(alpha = 0.55f) else p.border,
                                            ),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(if (ach.unlocked) p.gold.copy(alpha = 0.2f) else p.background)
                                                        .border(1.dp, if (ach.unlocked) p.gold else p.border, CircleShape),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (ach.unlocked) {
                                                        Image(
                                                            painter = painterResource(id = R.drawable.magium_trophy),
                                                            contentDescription = null,
                                                            modifier = Modifier.size(22.dp),
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Lock,
                                                            contentDescription = null,
                                                            tint = p.textSecondary,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = ach.title,
                                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                                                        color = if (ach.unlocked) p.textPrimary else p.textSecondary,
                                                    )
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = ach.caption,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                                        color = p.textSecondary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
