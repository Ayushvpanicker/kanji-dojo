package com.kanjidojo.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanjidojo.app.data.JlptLevel
import com.kanjidojo.app.data.KanjiFontStyle
import com.kanjidojo.app.data.MascotMessage
import com.kanjidojo.app.data.MascotMood
import com.kanjidojo.app.data.VocabCard
import com.kanjidojo.app.ui.theme.KanjiDojoTheme
import com.kanjidojo.app.ui.theme.MonoFontFamily
import com.kanjidojo.app.ui.theme.kanjiFontFamily

private val M3Decel = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

private data class SentenceSplit(
    val before: String,
    val matched: String,
    val after: String,
    val found: Boolean,
)

private data class ClozeQuestion(
    val card: VocabCard,
    val options: List<VocabCard>,
    val split: SentenceSplit,
)

private data class ClozeStats(
    val answered: Int = 0,
    val correct: Int = 0,
    val streak: Int = 0,
)

private fun splitSentenceTarget(sentence: String, word: String, primaryKanji: String): SentenceSplit {
    val exactIdx = sentence.indexOf(word)
    if (exactIdx != -1) {
        return SentenceSplit(
            before = sentence.substring(0, exactIdx),
            matched = word,
            after = sentence.substring(exactIdx + word.length),
            found = true,
        )
    }

    val kanjiRegex = Regex("[\u4E00-\u9FAF]")
    for (len in (word.length - 1) downTo 1) {
        val prefix = word.substring(0, len)
        if (!kanjiRegex.containsMatchIn(prefix)) continue
        val idx = sentence.indexOf(prefix)
        if (idx != -1) {
            return SentenceSplit(
                before = sentence.substring(0, idx),
                matched = prefix,
                after = sentence.substring(idx + prefix.length),
                found = true,
            )
        }
    }

    if (primaryKanji.isNotEmpty()) {
        val kIdx = sentence.indexOf(primaryKanji)
        if (kIdx != -1) {
            return SentenceSplit(
                before = sentence.substring(0, kIdx),
                matched = primaryKanji,
                after = sentence.substring(kIdx + primaryKanji.length),
                found = true,
            )
        }
    }

    return SentenceSplit(before = sentence, matched = "", after = "", found = false)
}

private fun buildClozeQuestion(
    card: VocabCard,
    deckCards: List<VocabCard>,
    fallbackPool: List<VocabCard>,
): ClozeQuestion {
    val distractors = ArrayList<VocabCard>(3)
    val usedWords = HashSet<String>().apply { add(card.word) }

    val candidateSources = listOf(
        deckCards.filter { it.id != card.id && it.word != card.word && it.level == card.level }.shuffled(),
        deckCards.filter { it.id != card.id && it.word != card.word }.shuffled(),
        fallbackPool.filter { it.id != card.id && it.word != card.word && it.level == card.level }.shuffled(),
        fallbackPool.filter { it.id != card.id && it.word != card.word }.shuffled(),
    )

    for (source in candidateSources) {
        for (candidate in source) {
            if (distractors.size >= 3) break
            if (usedWords.add(candidate.word)) {
                distractors.add(candidate)
            }
        }
        if (distractors.size >= 3) break
    }

    return ClozeQuestion(
        card = card,
        options = (listOf(card) + distractors).shuffled(),
        split = splitSentenceTarget(card.sentence, card.word, card.primaryKanji),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentenceForgeScreen(
    cards: List<VocabCard>,
    fallbackPool: List<VocabCard>,
    kanjiFontStyle: KanjiFontStyle,
    hapticsEnabled: Boolean = true,
    onSpeak: (String) -> Unit,
    onInspectKanji: (String, JlptLevel?) -> Unit,
    onRecordAnswer: (cardId: String, isCorrect: Boolean) -> Unit,
    onMoodChange: (MascotMood, MascotMessage?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KanjiDojoTheme.colors
    val jpFont = kanjiFontFamily(kanjiFontStyle)
    val haptic = LocalHapticFeedback.current
    val sentenceCards = remember(cards) {
        cards.filter { it.sentence.isNotBlank() }
    }
    val deckKey = remember(sentenceCards) {
        sentenceCards.take(16).joinToString(",") { it.id } + ":${sentenceCards.size}"
    }

    var queue by remember { mutableStateOf<List<VocabCard>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var question by remember { mutableStateOf<ClozeQuestion?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var showHint by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf(ClozeStats()) }

    fun resetQueue(resetCounters: Boolean) {
        val shuffled = sentenceCards.shuffled()
        queue = shuffled
        index = 0
        selectedId = null
        showHint = false
        question = shuffled.firstOrNull()?.let { buildClozeQuestion(it, cards, fallbackPool) }
        if (resetCounters) {
            stats = ClozeStats()
        }
    }

    LaunchedEffect(deckKey) {
        resetQueue(resetCounters = false)
    }

    fun selectOption(option: VocabCard) {
        val current = question ?: return
        if (selectedId != null) return
        selectedId = option.id
        val isCorrect = option.id == current.card.id

        stats = stats.copy(
            answered = stats.answered + 1,
            correct = stats.correct + if (isCorrect) 1 else 0,
            streak = if (isCorrect) stats.streak + 1 else 0,
        )
        onRecordAnswer(current.card.id, isCorrect)
        onSpeak(current.card.sentence)

        if (hapticsEnabled) {
            haptic.performHapticFeedback(
                if (isCorrect) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress,
            )
        }

        if (isCorrect) {
            onMoodChange(
                MascotMood.HAPPY,
                MascotMessage("すごい！その通り！", "Spot on — ${current.card.word}!"),
            )
        } else {
            onMoodChange(
                MascotMood.ENCOURAGE,
                MascotMessage("ドンマイ！次いこう！", "Answer: ${current.card.word} (${current.card.reading})"),
            )
        }
    }

    fun advanceNext() {
        if (sentenceCards.isEmpty()) return
        var activeQueue = queue
        var nextIndex = index + 1
        if (nextIndex >= activeQueue.size) {
            activeQueue = sentenceCards.shuffled()
            queue = activeQueue
            nextIndex = 0
        }
        index = nextIndex
        selectedId = null
        showHint = false
        question = activeQueue.getOrNull(nextIndex)?.let {
            buildClozeQuestion(it, cards, fallbackPool)
        }
    }

    if (sentenceCards.isEmpty() || question == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "No Example Sentences in Selection",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.fg,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Open the Deck drawer to select chapters with example sentences for Sentence Forge.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        return
    }

    val activeQuestion = question!!
    val isRevealed = selectedId != null
    val isCorrect = selectedId == activeQuestion.card.id
    val accuracy = if (stats.answered > 0) ((stats.correct * 100f) / stats.answered).toInt() else 100

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val horizontalPad = if (maxWidth < 360.dp) 12.dp else 16.dp
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPad, vertical = 14.dp)
                .padding(bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        // Session Telemetry Header
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sentence Forge",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.fg,
                        fontFamily = jpFont,
                    )
                    Text(
                        text = "Fill the blank with the right kanji word",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MetricChip(
                        label = "${stats.correct}/${stats.answered}",
                        tint = colors.fg,
                        border = colors.line,
                        bg = colors.bg,
                    )
                    MetricChip(
                        label = "$accuracy%",
                        tint = colors.ok,
                        border = colors.ok.copy(alpha = 0.35f),
                        bg = colors.okSoft,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.bg,
                        border = BorderStroke(1.dp, colors.line),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = colors.warn,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${stats.streak}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = colors.fg,
                            )
                        }
                    }
                    IconButton(
                        onClick = { resetQueue(resetCounters = true) },
                        modifier = Modifier
                            .size(32.dp)
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset session",
                            tint = colors.muted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Animated Question Card
        AnimatedContent(
            targetState = activeQuestion.card.id to index,
            transitionSpec = {
                (fadeIn(tween(220, easing = M3Decel)) +
                    slideInVertically(tween(220, easing = M3Decel)) { it / 16 })
                    .togetherWith(
                        fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 20 },
                    )
            },
            label = "SentenceForgeCard",
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Card Metadata & Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.surface2,
                                border = BorderStroke(1.dp, colors.line),
                            ) {
                                Text(
                                    text = "${activeQuestion.card.level.label} · Ch.${activeQuestion.card.chapterNo}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoFontFamily,
                                    color = colors.fg,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = activeQuestion.card.chapterTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                                maxLines = 1,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showHint = !showHint },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, colors.line),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(
                                    imageVector = if (showHint) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = if (showHint) colors.muted else colors.indigo,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (showHint) "Hide" else "Hint",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.fg,
                                )
                            }

                            OutlinedButton(
                                onClick = { onSpeak(activeQuestion.card.sentence) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, colors.line),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Speak sentence",
                                    tint = colors.accent,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Audio",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.fg,
                                )
                            }
                        }
                    }

                    // Sentence Cloze Box
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.bg,
                        border = BorderStroke(1.dp, colors.line),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val sentenceText = buildAnnotatedString {
                                if (activeQuestion.split.found) {
                                    append(activeQuestion.split.before)
                                    if (isRevealed) {
                                        withStyle(
                                            SpanStyle(
                                                color = if (isCorrect) colors.ok else colors.accent,
                                                fontWeight = FontWeight.Bold,
                                                background = if (isCorrect) colors.okSoft else colors.accentSoft,
                                            ),
                                        ) {
                                            append(" ${activeQuestion.split.matched} ")
                                        }
                                    } else {
                                        withStyle(
                                            SpanStyle(
                                                color = colors.accent,
                                                fontWeight = FontWeight.Bold,
                                                background = colors.accentSoft,
                                            ),
                                        ) {
                                            append(" ＿＿＿ ")
                                        }
                                    }
                                    append(activeQuestion.split.after)
                                } else {
                                    append(activeQuestion.card.sentence)
                                    append(" ")
                                    withStyle(
                                        SpanStyle(
                                            color = colors.accent,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    ) {
                                        append(if (isRevealed) activeQuestion.card.word else "＿＿＿")
                                    }
                                }
                            }

                            Text(
                                text = sentenceText,
                                fontFamily = jpFont,
                                fontSize = 24.sp,
                                lineHeight = 36.sp,
                                color = colors.fg,
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(colors.line),
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Target: ${activeQuestion.card.meaning}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.fg,
                                )

                                if (showHint || isRevealed) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = colors.indigoSoft,
                                        border = BorderStroke(1.dp, colors.indigo.copy(alpha = 0.3f)),
                                    ) {
                                        Text(
                                            text = "${activeQuestion.card.reading} (${activeQuestion.card.romaji})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.indigo,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4 Choice Tiles
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        activeQuestion.options.forEachIndexed { idx, option ->
                            val isSelected = selectedId == option.id
                            val isAnswer = option.id == activeQuestion.card.id

                            val tileBg = when {
                                isRevealed && isAnswer -> colors.okSoft
                                isRevealed && isSelected && !isAnswer -> colors.accentSoft
                                else -> colors.surface
                            }
                            val tileBorder = when {
                                isRevealed && isAnswer -> colors.ok
                                isRevealed && isSelected && !isAnswer -> colors.accent
                                else -> colors.line
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = tileBg,
                                border = BorderStroke(1.dp, tileBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = !isRevealed) { selectOption(option) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = colors.surface2,
                                            border = BorderStroke(1.dp, colors.line),
                                        ) {
                                            Box(
                                                modifier = Modifier.size(28.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "${idx + 1}",
                                                    fontFamily = MonoFontFamily,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colors.muted,
                                                )
                                            }
                                        }

                                        Column {
                                            Text(
                                                text = option.word,
                                                fontFamily = jpFont,
                                                fontSize = 21.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.fg,
                                            )
                                            if (isRevealed) {
                                                Text(
                                                    text = "${option.reading} · ${option.meaning}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.muted,
                                                )
                                            }
                                        }
                                    }

                                    if (isRevealed && isAnswer) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Correct answer",
                                            tint = colors.ok,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else if (isRevealed && isSelected && !isAnswer) {
                                        Icon(
                                            imageVector = Icons.Rounded.Cancel,
                                            contentDescription = "Incorrect selection",
                                            tint = colors.accent,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Reveal Footer with Kanji Inspector Chips & Next Button
                    if (isRevealed) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface2.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, colors.line),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isCorrect) Icons.Rounded.AutoAwesome else Icons.Rounded.Cancel,
                                        contentDescription = null,
                                        tint = if (isCorrect) colors.ok else colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (isCorrect) {
                                            "Correct: ${activeQuestion.card.word} (${activeQuestion.card.reading})"
                                        } else {
                                            "Answer: ${activeQuestion.card.word} (${activeQuestion.card.reading})"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isCorrect) colors.ok else colors.accent,
                                    )
                                }

                                if (activeQuestion.card.kanjiChars.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "Kanji:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.muted,
                                            modifier = Modifier.align(Alignment.CenterVertically),
                                        )
                                        activeQuestion.card.kanjiChars.forEach { ch ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = colors.surface,
                                                border = BorderStroke(1.dp, colors.line),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { onInspectKanji(ch, activeQuestion.card.level) },
                                            ) {
                                                Text(
                                                    text = ch,
                                                    fontFamily = jpFont,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.fg,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = { advanceNext() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.surface,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Next Sentence",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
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

@Composable
private fun MetricChip(
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    border: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}
