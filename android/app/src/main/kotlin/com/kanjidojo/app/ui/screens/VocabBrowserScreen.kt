package com.kanjidojo.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanjidojo.app.data.CardProgress
import com.kanjidojo.app.data.JlptLevel
import com.kanjidojo.app.data.KanjiFontStyle
import com.kanjidojo.app.data.MasteryStatus
import com.kanjidojo.app.data.SrsEngine
import com.kanjidojo.app.data.VocabCard
import com.kanjidojo.app.ui.theme.KanjiDojoTheme
import com.kanjidojo.app.ui.theme.MonoFontFamily
import com.kanjidojo.app.ui.theme.kanjiFontFamily

private enum class BrowserFilter(val label: String) {
    ALL("All"),
    NEW("New"),
    LEARNING("Learning"),
    MASTERED("Mastered"),
    STARRED("Starred"),
}

@Composable
fun VocabBrowserScreen(
    cards: List<VocabCard>,
    progressMap: Map<String, CardProgress>,
    starredIds: Set<String>,
    kanjiFontStyle: KanjiFontStyle,
    onToggleStar: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onInspectKanji: (String, JlptLevel?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KanjiDojoTheme.colors
    val jpFont = kanjiFontFamily(kanjiFontStyle)

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(BrowserFilter.ALL) }

    val normalizedQuery = query.trim().lowercase()
    val filteredCards = remember(cards, progressMap, starredIds, statusFilter, normalizedQuery) {
        cards.filter { card ->
            val statusMatches = when (statusFilter) {
                BrowserFilter.ALL -> true
                BrowserFilter.STARRED -> card.id in starredIds
                BrowserFilter.NEW -> SrsEngine.getMasteryStatus(progressMap[card.id]) == MasteryStatus.NEW
                BrowserFilter.LEARNING -> SrsEngine.getMasteryStatus(progressMap[card.id]) == MasteryStatus.LEARNING
                BrowserFilter.MASTERED -> SrsEngine.getMasteryStatus(progressMap[card.id]) == MasteryStatus.MASTERED
            }
            if (!statusMatches) return@filter false
            if (normalizedQuery.isEmpty()) return@filter true
            card.word.lowercase().contains(normalizedQuery) ||
                card.reading.lowercase().contains(normalizedQuery) ||
                card.romaji.lowercase().contains(normalizedQuery) ||
                card.meaning.lowercase().contains(normalizedQuery)
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val horizontalPad = if (maxWidth < 360.dp) 12.dp else 16.dp
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = horizontalPad, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        // Search & Filter Toolbar
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Vocab Deck Explorer",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = jpFont,
                        color = colors.fg,
                    )
                    Text(
                        text = "${filteredCards.size} / ${cards.size}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted,
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            text = "Search kanji, kana, romaji, or meaning",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.muted,
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.muted,
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.line,
                        focusedContainerColor = colors.bg,
                        unfocusedContainerColor = colors.bg,
                        focusedTextColor = colors.fg,
                        unfocusedTextColor = colors.fg,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BrowserFilter.entries.forEach { filter ->
                        val active = statusFilter == filter
                        FilterChip(
                            selected = active,
                            onClick = { statusFilter = filter },
                            label = {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.accentSoft,
                                selectedLabelColor = colors.accent,
                                containerColor = colors.bg,
                                labelColor = colors.muted,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = colors.line,
                                selectedBorderColor = colors.accent,
                            ),
                        )
                    }
                }
            }
        }

        if (filteredCards.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No matching vocabulary found",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.fg,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Try clearing your search query or adjusting chapter filters in the Deck sheet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 104.dp),
            ) {
                items(
                    items = filteredCards,
                    key = { it.id },
                ) { card ->
                    VocabItemCard(
                        card = card,
                        mastery = SrsEngine.getMasteryStatus(progressMap[card.id]),
                        isStarred = card.id in starredIds,
                        jpFont = jpFont,
                        onToggleStar = { onToggleStar(card.id) },
                        onSpeak = { onSpeak(card.word) },
                        onInspectKanji = { ch -> onInspectKanji(ch, card.level) },
                    )
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VocabItemCard(
    card: VocabCard,
    mastery: MasteryStatus,
    isStarred: Boolean,
    jpFont: androidx.compose.ui.text.font.FontFamily,
    onToggleStar: () -> Unit,
    onSpeak: () -> Unit,
    onInspectKanji: (String) -> Unit,
) {
    val colors = KanjiDojoTheme.colors

    val (masteryLabel, masteryTint, masteryBg, masteryBorder) = when (mastery) {
        MasteryStatus.NEW -> Quad("New", colors.muted, colors.surface2, colors.line)
        MasteryStatus.LEARNING -> Quad("Learning", colors.indigo, colors.indigoSoft, colors.indigo.copy(alpha = 0.35f))
        MasteryStatus.MASTERED -> Quad("Mastered", colors.ok, colors.okSoft, colors.ok.copy(alpha = 0.35f))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = card.word,
                            fontFamily = jpFont,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.fg,
                        )
                        Text(
                            text = card.reading,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.indigo,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                        Text(
                            text = card.romaji,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }
                    Text(
                        text = card.meaning,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.fg,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onSpeak,
                        modifier = Modifier
                            .size(34.dp)
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                            .background(colors.bg, RoundedCornerShape(9.dp)),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Speak ${card.word}",
                            tint = colors.muted,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    IconButton(
                        onClick = onToggleStar,
                        modifier = Modifier
                            .size(34.dp)
                            .border(
                                1.dp,
                                if (isStarred) colors.warn.copy(alpha = 0.5f) else colors.line,
                                RoundedCornerShape(9.dp),
                            )
                            .background(
                                if (isStarred) colors.accentSoft else colors.bg,
                                RoundedCornerShape(9.dp),
                            ),
                    ) {
                        Icon(
                            imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (isStarred) "Unstar ${card.word}" else "Star ${card.word}",
                            tint = if (isStarred) colors.warn else colors.muted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            if (card.sentence.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.bg,
                    border = BorderStroke(1.dp, colors.line.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = card.sentence,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.line.copy(alpha = 0.7f)),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = masteryBg,
                        border = BorderStroke(1.dp, masteryBorder),
                    ) {
                        Text(
                            text = masteryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = masteryTint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.bg,
                        border = BorderStroke(1.dp, colors.line),
                    ) {
                        Text(
                            text = "${card.level.label} · Ch.${card.chapterNo}",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = colors.muted,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }

                if (card.kanjiChars.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        card.kanjiChars.forEach { ch ->
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = colors.bg,
                                border = BorderStroke(1.dp, colors.line),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { onInspectKanji(ch) },
                            ) {
                                Text(
                                    text = ch,
                                    fontFamily = jpFont,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.fg,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
