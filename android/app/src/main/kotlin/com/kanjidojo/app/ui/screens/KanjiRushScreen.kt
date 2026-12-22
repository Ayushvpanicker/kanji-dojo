package com.kanjidojo.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanjidojo.app.data.KanjiFontStyle
import com.kanjidojo.app.data.MascotMessage
import com.kanjidojo.app.data.MascotMood
import com.kanjidojo.app.data.VocabCard
import com.kanjidojo.app.ui.theme.KanjiDojoTheme
import com.kanjidojo.app.ui.theme.MonoFontFamily
import com.kanjidojo.app.ui.theme.kanjiFontFamily
import kotlinx.coroutines.delay

private const val BLITZ_SECONDS = 60
private const val ROUND_SIZE = 6
private const val CLEAR_BONUS_SECONDS = 2
private val M3Decel = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

private enum class RushVariant {
    BLITZ,
    CHILL,
}

private enum class RushPhase {
    READY,
    PLAYING,
    SUMMARY,
}

private data class MismatchPair(
    val leftId: String,
    val rightId: String,
)

private fun pickRoundCards(
    deckCards: List<VocabCard>,
    fallbackPool: List<VocabCard>,
    recentIds: MutableSet<String>,
): List<VocabCard> {
    fun uniqueBatch(source: List<VocabCard>): List<VocabCard> {
        val picked = ArrayList<VocabCard>(ROUND_SIZE)
        val seenWords = HashSet<String>()
        for (card in source.shuffled()) {
            if (seenWords.add(card.word)) {
                picked.add(card)
                if (picked.size >= ROUND_SIZE) break
            }
        }
        return picked
    }

    val freshDeck = deckCards.filter { it.id !in recentIds }
    var result = uniqueBatch(freshDeck)
    if (result.size < ROUND_SIZE) {
        result = uniqueBatch(deckCards)
    }
    if (result.size < ROUND_SIZE) {
        val usedIds = result.mapTo(HashSet()) { it.id }
        val usedWords = result.mapTo(HashSet()) { it.word }
        val extra = uniqueBatch(fallbackPool)
        val combined = ArrayList(result)
        for (item in extra) {
            if (combined.size >= ROUND_SIZE) break
            if (usedIds.add(item.id) && usedWords.add(item.word)) {
                combined.add(item)
            }
        }
        result = combined
    }

    result.forEach { recentIds.add(it.id) }
    if (recentIds.size >= deckCards.size) {
        recentIds.clear()
    }
    return result
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KanjiRushScreen(
    cards: List<VocabCard>,
    fallbackPool: List<VocabCard>,
    bestScore: Int,
    kanjiFontStyle: KanjiFontStyle,
    hapticsEnabled: Boolean = true,
    onRecordScore: (Int) -> Unit,
    onSpeak: (String) -> Unit,
    onMoodChange: (MascotMood, MascotMessage?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KanjiDojoTheme.colors
    val jpFont = kanjiFontFamily(kanjiFontStyle)
    val haptic = LocalHapticFeedback.current
    val recentIds = remember { LinkedHashSet<String>() }
    val deckKey = remember(cards) {
        cards.take(15).joinToString(",") { it.id } + ":${cards.size}"
    }

    var variant by remember { mutableStateOf(RushVariant.BLITZ) }
    var phase by remember { mutableStateOf(RushPhase.READY) }
    var timeLeft by remember { mutableIntStateOf(BLITZ_SECONDS) }

    var leftCards by remember { mutableStateOf<List<VocabCard>>(emptyList()) }
    var rightCards by remember { mutableStateOf<List<VocabCard>>(emptyList()) }
    var selectedLeftId by remember { mutableStateOf<String?>(null) }
    var selectedRightId by remember { mutableStateOf<String?>(null) }
    var matchedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var mismatchPair by remember { mutableStateOf<MismatchPair?>(null) }
    var pendingRefill by remember { mutableStateOf(false) }

    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var maxMultiplier by remember { mutableIntStateOf(1) }
    var pairsMatched by remember { mutableIntStateOf(0) }
    var mistakes by remember { mutableIntStateOf(0) }
    var roundsCleared by remember { mutableIntStateOf(0) }
    var popMessage by remember { mutableStateOf<String?>(null) }
    var popToken by remember { mutableIntStateOf(0) }
    var isNewBest by remember { mutableStateOf(false) }
    var scoreRecorded by remember { mutableStateOf(false) }

    val shakeOffset = remember { Animatable(0f) }

    fun loadBoard(clearRecent: Boolean) {
        if (clearRecent) {
            recentIds.clear()
        }
        val batch = pickRoundCards(cards, fallbackPool, recentIds)
        leftCards = batch
        rightCards = batch.shuffled()
        selectedLeftId = null
        selectedRightId = null
        matchedIds = emptySet()
        mismatchPair = null
        pendingRefill = false
    }

    fun resetSession(nextVariant: RushVariant = variant, startImmediately: Boolean = false) {
        variant = nextVariant
        phase = if (startImmediately) RushPhase.PLAYING else RushPhase.READY
        timeLeft = BLITZ_SECONDS
        score = 0
        combo = 0
        maxMultiplier = 1
        pairsMatched = 0
        mistakes = 0
        roundsCleared = 0
        popMessage = null
        isNewBest = false
        scoreRecorded = false
        loadBoard(clearRecent = true)
    }

    LaunchedEffect(deckKey) {
        resetSession(variant, startImmediately = false)
    }

    // Blitz 1-second countdown loop
    LaunchedEffect(variant, phase) {
        if (variant == RushVariant.BLITZ && phase == RushPhase.PLAYING) {
            while (timeLeft > 0 && phase == RushPhase.PLAYING) {
                delay(1000L)
                timeLeft = (timeLeft - 1).coerceAtLeast(0)
            }
        }
    }

    // End Blitz session cleanly when timer reaches zero
    LaunchedEffect(variant, phase, timeLeft) {
        if (variant == RushVariant.BLITZ && phase == RushPhase.PLAYING && timeLeft == 0) {
            phase = RushPhase.SUMMARY
            if (!scoreRecorded && score > 0) {
                scoreRecorded = true
                if (score > bestScore) {
                    isNewBest = true
                    onMoodChange(
                        MascotMood.CELEBRATE,
                        MascotMessage("新記録だ！コン！", "New personal best: $score pts!"),
                    )
                }
                onRecordScore(score)
            }
        }
    }

    // Auto-clear mismatch highlight and run crisp shake
    LaunchedEffect(mismatchPair) {
        val pair = mismatchPair ?: return@LaunchedEffect
        shakeOffset.snapTo(0f)
        for (target in listOf(-8f, 8f, -5f, 5f, 0f)) {
            shakeOffset.animateTo(target, tween(45))
        }
        delay(220L)
        if (mismatchPair == pair) {
            mismatchPair = null
        }
    }

    // Auto-refill next 6 pairs after clearing board
    LaunchedEffect(pendingRefill) {
        if (!pendingRefill) return@LaunchedEffect
        delay(320L)
        if (phase != RushPhase.SUMMARY) {
            loadBoard(clearRecent = false)
        }
    }

    // Auto-clear floating combo pop text
    LaunchedEffect(popToken) {
        if (popToken == 0) return@LaunchedEffect
        delay(950L)
        popMessage = null
    }

    fun showPop(text: String) {
        popMessage = text
        popToken += 1
    }

    fun evaluatePair(leftId: String, rightId: String) {
        if (leftId == rightId) {
            val nextMatched = matchedIds + leftId
            matchedIds = nextMatched
            selectedLeftId = null
            selectedRightId = null

            val nextCombo = combo + 1
            val multiplier = nextCombo.coerceAtMost(5)
            val gained = 10 * multiplier

            combo = nextCombo
            maxMultiplier = maxOf(maxMultiplier, multiplier)
            score += gained
            pairsMatched += 1

            leftCards.firstOrNull { it.id == leftId }?.let { onSpeak(it.word) }
            if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }

            if (nextMatched.size == leftCards.size && leftCards.isNotEmpty()) {
                roundsCleared += 1
                if (variant == RushVariant.BLITZ) {
                    timeLeft += CLEAR_BONUS_SECONDS
                    showPop("Cleared! +$gained · +${CLEAR_BONUS_SECONDS}s")
                } else {
                    showPop("Cleared! +$gained")
                }
                onMoodChange(
                    MascotMood.CELEBRATE,
                    MascotMessage("全問クリア！やったね！", "Board cleared with x$multiplier combo!"),
                )
                pendingRefill = true
            } else {
                showPop(if (multiplier > 1) "+$gained · x$multiplier" else "+$gained")
                onMoodChange(
                    MascotMood.HAPPY,
                    MascotMessage(
                        if (multiplier >= 3) "コンボ x$multiplier！速い！" else "ナイス！",
                        "+$gained pts${if (multiplier > 1) " (x$multiplier)" else ""}",
                    ),
                )
            }
        } else {
            mismatchPair = MismatchPair(leftId, rightId)
            combo = 0
            mistakes += 1
            selectedLeftId = null
            selectedRightId = null
            if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            onMoodChange(
                MascotMood.ENCOURAGE,
                MascotMessage("おしい！落ち着いて！", "Close! Check the reading carefully."),
            )
        }
    }

    fun tapLeft(cardId: String) {
        if (phase == RushPhase.SUMMARY || cardId in matchedIds || mismatchPair != null || pendingRefill) return
        if (phase == RushPhase.READY) {
            phase = RushPhase.PLAYING
        }
        val right = selectedRightId
        if (right != null) {
            evaluatePair(cardId, right)
        } else {
            selectedLeftId = if (selectedLeftId == cardId) null else cardId
        }
    }

    fun tapRight(cardId: String) {
        if (phase == RushPhase.SUMMARY || cardId in matchedIds || mismatchPair != null || pendingRefill) return
        if (phase == RushPhase.READY) {
            phase = RushPhase.PLAYING
        }
        val left = selectedLeftId
        if (left != null) {
            evaluatePair(left, cardId)
        } else {
            selectedRightId = if (selectedRightId == cardId) null else cardId
        }
    }

    val currentMultiplier = (combo + 1).coerceAtMost(5)
    val totalAttempts = pairsMatched + mistakes
    val accuracy = if (totalAttempts > 0) ((pairsMatched * 100f) / totalAttempts).toInt() else 100

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val horizontalPad = if (maxWidth < 360.dp) 12.dp else 16.dp
        val columnGap = if (maxWidth < 360.dp) 8.dp else 10.dp
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPad, vertical = 14.dp)
                .padding(bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        // Header & Speed Controls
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kanji Rush",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = jpFont,
                            color = colors.fg,
                        )
                        Text(
                            text = "Pair kanji words with their reading & meaning",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        VariantTogglePill(
                            selected = variant,
                            onSelect = { resetSession(it, startImmediately = false) },
                        )
                        IconButton(
                            onClick = { resetSession(variant, startImmediately = false) },
                            modifier = Modifier
                                .size(32.dp)
                                .border(1.dp, colors.line, RoundedCornerShape(9.dp)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Restart Kanji Rush",
                                tint = colors.muted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (variant == RushVariant.BLITZ) {
                        val urgent = timeLeft <= 10 && phase == RushPhase.PLAYING
                        StatPill(
                            icon = Icons.Rounded.Schedule,
                            label = "${timeLeft}s",
                            tint = if (urgent) colors.accent else colors.fg,
                            bg = if (urgent) colors.accentSoft else colors.bg,
                            border = if (urgent) colors.accent else colors.line,
                        )
                    }
                    StatPill(
                        icon = Icons.Rounded.Bolt,
                        label = "$score pts",
                        tint = colors.fg,
                        bg = colors.bg,
                        border = colors.line,
                    )
                    StatPill(
                        icon = Icons.Rounded.LocalFireDepartment,
                        label = "x$currentMultiplier",
                        tint = if (combo >= 2) colors.accent else colors.muted,
                        bg = if (combo >= 2) colors.accentSoft else colors.bg,
                        border = if (combo >= 2) colors.accent.copy(alpha = 0.4f) else colors.line,
                    )
                    StatPill(
                        icon = Icons.Rounded.EmojiEvents,
                        label = "Best $bestScore",
                        tint = colors.warn,
                        bg = colors.bg,
                        border = colors.line,
                    )

                    if (variant == RushVariant.BLITZ && phase == RushPhase.READY) {
                        Button(
                            onClick = { phase = RushPhase.PLAYING },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.surface,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Start",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    } else if (variant == RushVariant.CHILL && phase != RushPhase.SUMMARY && pairsMatched > 0) {
                        OutlinedButton(
                            onClick = { phase = RushPhase.SUMMARY },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            border = BorderStroke(1.dp, colors.line),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Text(
                                text = "Finish",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.fg,
                            )
                        }
                    }
                }
            }
        }

        // Round Status & Combo Pop Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = buildString {
                    append("Round ${roundsCleared + 1} · ${matchedIds.size}/${leftCards.size} matched")
                    if (variant == RushVariant.BLITZ && phase == RushPhase.READY) {
                        append(" · Tap any tile to begin")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = MonoFontFamily,
                color = colors.muted,
            )

            AnimatedVisibility(
                visible = popMessage != null,
                enter = fadeIn(tween(140, easing = M3Decel)) + scaleIn(tween(140, easing = M3Decel), initialScale = 0.9f),
                exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.94f),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.okSoft,
                    border = BorderStroke(1.dp, colors.ok.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.ok,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = popMessage.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = colors.ok,
                        )
                    }
                }
            }
        }

        if (phase == RushPhase.SUMMARY) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.accentSoft,
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                    ) {
                        Box(
                            modifier = Modifier.size(52.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    Text(
                        text = if (variant == RushVariant.BLITZ) "Time's Up!" else "Sprint Complete",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.fg,
                        textAlign = TextAlign.Center,
                    )

                    if (isNewBest) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.accentSoft,
                            border = BorderStroke(1.dp, colors.warn.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = "New Personal Best!",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SummaryStatBox("Score", "$score", colors.accent, Modifier.weight(1f))
                        SummaryStatBox("Pairs", "$pairsMatched", colors.fg, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SummaryStatBox("Accuracy", "$accuracy%", colors.ok, Modifier.weight(1f))
                        SummaryStatBox("Max Combo", "x$maxMultiplier", colors.indigo, Modifier.weight(1f))
                    }

                    Button(
                        onClick = { resetSession(variant, startImmediately = variant == RushVariant.BLITZ) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.surface,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play Again",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        } else {
            // 6-Pair Matching Board (2 columns side-by-side)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(columnGap),
            ) {
                Column(
                    modifier = Modifier.weight(0.95f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "VOCAB WORD",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = colors.muted,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    leftCards.forEach { card ->
                        val isMatched = card.id in matchedIds
                        val isSelected = selectedLeftId == card.id
                        val isMismatch = mismatchPair?.leftId == card.id

                        val bg = when {
                            isMatched -> colors.okSoft
                            isMismatch -> colors.accentSoft
                            isSelected -> colors.accentSoft
                            else -> colors.surface
                        }
                        val border = when {
                            isMatched -> colors.ok.copy(alpha = 0.45f)
                            isMismatch -> colors.accent
                            isSelected -> colors.accent
                            else -> colors.line
                        }

                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = bg,
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .alpha(if (isMatched) 0.58f else 1f)
                                .graphicsLayer {
                                    translationX = if (isMismatch) shakeOffset.value else 0f
                                }
                                .clip(RoundedCornerShape(13.dp))
                                .clickable(enabled = !isMatched) { tapLeft(card.id) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = card.word,
                                    fontFamily = jpFont,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.fg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isMatched) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Matched",
                                        tint = colors.ok,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = colors.bg,
                                        border = BorderStroke(1.dp, colors.line),
                                    ) {
                                        Text(
                                            text = card.level.label,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 10.sp,
                                            color = colors.muted,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1.25f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "READING & MEANING",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = colors.muted,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    rightCards.forEach { card ->
                        val isMatched = card.id in matchedIds
                        val isSelected = selectedRightId == card.id
                        val isMismatch = mismatchPair?.rightId == card.id

                        val bg = when {
                            isMatched -> colors.okSoft
                            isMismatch -> colors.accentSoft
                            isSelected -> colors.indigoSoft
                            else -> colors.surface
                        }
                        val border = when {
                            isMatched -> colors.ok.copy(alpha = 0.45f)
                            isMismatch -> colors.accent
                            isSelected -> colors.indigo
                            else -> colors.line
                        }

                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = bg,
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .alpha(if (isMatched) 0.58f else 1f)
                                .graphicsLayer {
                                    translationX = if (isMismatch) shakeOffset.value else 0f
                                }
                                .clip(RoundedCornerShape(13.dp))
                                .clickable(enabled = !isMatched) { tapRight(card.id) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = card.reading,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.indigo,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = card.meaning,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.fg,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isMatched) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Matched",
                                        tint = colors.ok,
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
private fun VariantTogglePill(
    selected: RushVariant,
    onSelect: (RushVariant) -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.bg,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Row(modifier = Modifier.padding(2.dp)) {
            listOf(
                Triple(RushVariant.BLITZ, "60s", Icons.Rounded.Schedule),
                Triple(RushVariant.CHILL, "Chill", Icons.Rounded.AllInclusive),
            ).forEach { (variant, label, icon) ->
                val active = selected == variant
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) colors.surface else colors.bg,
                    border = if (active) BorderStroke(1.dp, colors.line) else null,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelect(variant) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (active) {
                                if (variant == RushVariant.BLITZ) colors.accent else colors.indigo
                            } else {
                                colors.muted
                            },
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) colors.fg else colors.muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
    border: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
            )
        }
    }
}

@Composable
private fun SummaryStatBox(
    title: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val colors = KanjiDojoTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.bg,
        border = BorderStroke(1.dp, colors.line),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = MonoFontFamily,
                color = colors.muted,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
            )
        }
    }
}
