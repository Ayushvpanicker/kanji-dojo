package com.kanjidojo.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanjidojo.app.data.CardProgress
import com.kanjidojo.app.data.JlptLevel
import com.kanjidojo.app.data.KanjiRepository
import com.kanjidojo.app.data.LevelFilter
import com.kanjidojo.app.data.MasteryStatus
import com.kanjidojo.app.data.SrsEngine
import com.kanjidojo.app.data.StudyFilter
import com.kanjidojo.app.ui.theme.KanjiDojoTheme
import com.kanjidojo.app.ui.theme.MonoFontFamily

private data class ChapterRowModel(
    val no: Int,
    val title: String,
    val subtitle: String,
    val kanjiCount: Int,
    val totalVocab: Int,
    val masteredVocab: Int,
    val learningVocab: Int,
)

private val ALL_CHAPTERS = (1..20).toSet()
private val FIRST_HALF_CHAPTERS = (1..10).toSet()
private val SECOND_HALF_CHAPTERS = (11..20).toSet()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeckSheet(
    levelFilter: LevelFilter,
    selectedChapters: Set<Int>,
    studyFilter: StudyFilter,
    progressMap: Map<String, CardProgress>,
    starredIds: Set<String>,
    repository: KanjiRepository,
    onSelectLevel: (LevelFilter) -> Unit,
    onSelectChapters: (Set<Int>) -> Unit,
    onToggleChapter: (Int) -> Unit,
    onSelectStudyFilter: (StudyFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val chapterRows = remember(levelFilter, progressMap, repository) {
        buildChapterRows(levelFilter, progressMap, repository)
    }
    val queueCounts = remember(levelFilter, selectedChapters, progressMap, starredIds, repository) {
        computeQueueCounts(levelFilter, selectedChapters, progressMap, starredIds, repository)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.fg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text(
                        text = "章・デッキ · Deck & Chapters",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.fg,
                    )
                    Text(
                        text = "${selectedChapters.size}/20 chapters · ${queueCounts[StudyFilter.ALL] ?: 0} words",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = colors.muted,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "JLPT LEVEL",
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .padding(4.dp),
            ) {
                listOf(
                    Triple(LevelFilter.ALL, "All", "N3 + N4"),
                    Triple(LevelFilter.N3, "N3", "376字"),
                    Triple(LevelFilter.N4, "N4", "200字"),
                ).forEach { (level, title, sub) ->
                    val active = levelFilter == level
                    Surface(
                        onClick = { onSelectLevel(level) },
                        shape = RoundedCornerShape(9.dp),
                        color = if (active) colors.surface else colors.surface2,
                        border = if (active) BorderStroke(1.dp, colors.line) else null,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 6.dp),
                        ) {
                            Text(
                                text = title,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) colors.accent else colors.muted,
                            )
                            Text(
                                text = sub,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = colors.muted,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "STUDY QUEUE",
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
            )
            Spacer(modifier = Modifier.height(6.dp))

            val queueItems = listOf(
                Triple(StudyFilter.DUE, "Due", Icons.Rounded.Book),
                Triple(StudyFilter.ALL, "All", Icons.Rounded.Layers),
                Triple(StudyFilter.STARRED, "Starred", Icons.Rounded.Star),
                Triple(StudyFilter.UNSEEN, "Unseen", Icons.Rounded.AutoAwesome),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                queueItems.forEach { (filter, label, icon) ->
                    val active = studyFilter == filter
                    Surface(
                        onClick = { onSelectStudyFilter(filter) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) colors.accentSoft else colors.surface,
                        border = BorderStroke(1.dp, if (active) colors.accent else colors.line),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) colors.accent else colors.muted,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) colors.accent else colors.fg,
                            )
                            Text(
                                text = "${queueCounts[filter] ?: 0}",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = if (active) colors.accent else colors.muted,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PresetChip("All", onClick = { onSelectChapters(ALL_CHAPTERS) })
                PresetChip("1–10", onClick = { onSelectChapters(FIRST_HALF_CHAPTERS) })
                PresetChip("11–20", onClick = { onSelectChapters(SECOND_HALF_CHAPTERS) })
                Spacer(modifier = Modifier.weight(1f))
                PresetChip("Clear", isMuted = true, onClick = { onSelectChapters(emptySet()) })
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = colors.line)
            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
            ) {
                items(chapterRows, key = { it.no }) { row ->
                    val checked = row.no in selectedChapters
                    val masteredFrac = if (row.totalVocab > 0) row.masteredVocab.toFloat() / row.totalVocab else 0f
                    val learningFrac = if (row.totalVocab > 0) row.learningVocab.toFloat() / row.totalVocab else 0f

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (checked) colors.surface2.copy(alpha = 0.65f) else colors.surface,
                        border = BorderStroke(1.dp, if (checked) colors.line else colors.line.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleChapter(row.no) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleChapter(row.no) },
                                colors = CheckboxDefaults.colors(checkedColor = colors.accent),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = row.no.toString().padStart(2, '0'),
                                            fontFamily = MonoFontFamily,
                                            fontSize = 11.sp,
                                            color = colors.muted,
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = row.title,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = colors.fg,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "${row.kanjiCount}字",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        color = colors.muted,
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = row.subtitle,
                                        fontSize = 11.sp,
                                        color = colors.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${row.masteredVocab}/${row.totalVocab}",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.sp,
                                        color = colors.muted,
                                    )
                                }

                                Spacer(modifier = Modifier.height(5.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.line.copy(alpha = 0.6f)),
                                ) {
                                    if (masteredFrac > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(masteredFrac.coerceIn(0f, 1f))
                                                .background(colors.ok),
                                        )
                                    }
                                    if (learningFrac > 0f) {
                                        val rem = (1f - masteredFrac).coerceAtLeast(0f)
                                        val frac = (learningFrac.coerceAtMost(rem) / rem.coerceAtLeast(0.001f)).coerceIn(0f, 1f)
                                        if (rem > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(frac)
                                                    .background(colors.indigo),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    isMuted: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (isMuted) colors.surface else colors.surface2,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (isMuted) colors.muted else colors.fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

private fun buildChapterRows(
    levelFilter: LevelFilter,
    progressMap: Map<String, CardProgress>,
    repository: KanjiRepository,
): List<ChapterRowModel> {
    val totalByChapter = HashMap<Int, Int>()
    val masteredByChapter = HashMap<Int, Int>()
    val learningByChapter = HashMap<Int, Int>()

    for (card in repository.vocabCards) {
        val matches = when (levelFilter) {
            LevelFilter.ALL -> true
            LevelFilter.N3 -> card.level == JlptLevel.N3
            LevelFilter.N4 -> card.level == JlptLevel.N4
        }
        if (!matches) continue
        totalByChapter[card.chapterNo] = (totalByChapter[card.chapterNo] ?: 0) + 1
        when (SrsEngine.getMasteryStatus(progressMap[card.id])) {
            MasteryStatus.MASTERED ->
                masteredByChapter[card.chapterNo] = (masteredByChapter[card.chapterNo] ?: 0) + 1
            MasteryStatus.LEARNING ->
                learningByChapter[card.chapterNo] = (learningByChapter[card.chapterNo] ?: 0) + 1
            MasteryStatus.NEW -> Unit
        }
    }

    if (levelFilter == LevelFilter.ALL) {
        val n4List = repository.chapters[JlptLevel.N4].orEmpty().associateBy { it.no }
        val n3List = repository.chapters[JlptLevel.N3].orEmpty().associateBy { it.no }
        return (1..20).map { no ->
            val n4 = n4List[no]
            val n3 = n3List[no]
            val uniqueKanji = LinkedHashSet<String>().apply {
                if (n4 != null) addAll(n4.kanjiChars)
                if (n3 != null) addAll(n3.kanjiChars)
            }
            ChapterRowModel(
                no = no,
                title = listOfNotNull(n4?.title, n3?.title).filter { it.isNotEmpty() }.joinToString(" · "),
                subtitle = listOfNotNull(n4?.titleEn, n3?.titleEn).filter { it.isNotEmpty() }.joinToString(" / "),
                kanjiCount = uniqueKanji.size,
                totalVocab = totalByChapter[no] ?: 0,
                masteredVocab = masteredByChapter[no] ?: 0,
                learningVocab = learningByChapter[no] ?: 0,
            )
        }
    }

    val list = repository.getChaptersForLevel(levelFilter)
    return list.map { ch ->
        ChapterRowModel(
            no = ch.no,
            title = ch.title,
            subtitle = ch.titleEn,
            kanjiCount = ch.kanjiChars.size,
            totalVocab = totalByChapter[ch.no] ?: ch.vocabCount,
            masteredVocab = masteredByChapter[ch.no] ?: 0,
            learningVocab = learningByChapter[ch.no] ?: 0,
        )
    }
}

private fun computeQueueCounts(
    levelFilter: LevelFilter,
    selectedChapters: Set<Int>,
    progressMap: Map<String, CardProgress>,
    starredIds: Set<String>,
    repository: KanjiRepository,
): Map<StudyFilter, Int> {
    val activeCards = repository.getVocabForSelection(levelFilter, selectedChapters)
    val now = System.currentTimeMillis()
    var due = 0
    var starred = 0
    var unseen = 0
    for (card in activeCards) {
        val prog = progressMap[card.id]
        if (SrsEngine.isCardDue(prog, now)) due += 1
        if (prog == null) unseen += 1
        if (card.id in starredIds) starred += 1
    }
    return mapOf(
        StudyFilter.DUE to due,
        StudyFilter.ALL to activeCards.size,
        StudyFilter.STARRED to starred,
        StudyFilter.UNSEEN to unseen,
    )
}
