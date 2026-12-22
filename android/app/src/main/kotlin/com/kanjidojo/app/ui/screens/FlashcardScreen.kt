package com.kanjidojo.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanjidojo.app.data.CardDirection
import com.kanjidojo.app.data.CardProgress
import com.kanjidojo.app.data.JlptLevel
import com.kanjidojo.app.data.KanjiFontStyle
import com.kanjidojo.app.data.KanjiRepository
import com.kanjidojo.app.data.MascotMessage
import com.kanjidojo.app.data.MascotMood
import com.kanjidojo.app.data.MasteryStatus
import com.kanjidojo.app.data.SrsEngine
import com.kanjidojo.app.data.SrsRating
import com.kanjidojo.app.data.StudyFilter
import com.kanjidojo.app.data.VocabCard
import com.kanjidojo.app.ui.theme.KanjiColors
import com.kanjidojo.app.ui.theme.KanjiDojoTheme
import com.kanjidojo.app.ui.theme.MonoFontFamily
import com.kanjidojo.app.ui.theme.kanjiFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val KANJI_PREFIX_REGEX = Regex("^[\\u4e00-\\u9faf\\u3400-\\u4dbf々]+")

@Composable
fun FlashcardScreen(
    activeDeckCards: List<VocabCard>,
    studyQueue: List<VocabCard>,
    studyFilter: StudyFilter,
    progressMap: Map<String, CardProgress>,
    starredIds: Set<String>,
    cardDirection: CardDirection,
    furiganaVisible: Boolean,
    kanjiFontStyle: KanjiFontStyle,
    canUndo: Boolean,
    repository: KanjiRepository,
    onRateCard: (String, SrsRating) -> Unit,
    onUndo: () -> String?,
    onToggleStar: (String) -> Unit,
    onToggleFurigana: () -> Unit,
    onChangeDirection: (CardDirection) -> Unit,
    onChangeFontStyle: (KanjiFontStyle) -> Unit,
    onSelectStudyFilter: (StudyFilter) -> Unit,
    onInspectKanji: (String, JlptLevel?) -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit = {},
    onMoodChange: (MascotMood, MascotMessage) -> Unit = { _, _ -> },
    hapticsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = KanjiDojoTheme.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    var cursorIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var showContextClue by remember { mutableStateOf(false) }
    var sessionReviewed by remember { mutableIntStateOf(0) }
    var sessionCompleted by remember { mutableStateOf(false) }
    var activeStamp by remember { mutableStateOf<SrsRating?>(null) }
    var autoListenActive by remember { mutableStateOf(false) }

    val safeIndex = if (studyQueue.isNotEmpty()) cursorIndex.coerceIn(0, studyQueue.lastIndex) else 0
    val currentCard = if (!sessionCompleted) studyQueue.getOrNull(safeIndex) else null

    val dragX = remember { Animatable(0f) }

    LaunchedEffect(studyFilter) {
        cursorIndex = 0
        sessionCompleted = false
    }

    LaunchedEffect(currentCard?.id, studyFilter) {
        isFlipped = false
        showContextClue = false
        dragX.snapTo(0f)
    }

    LaunchedEffect(activeStamp) {
        if (activeStamp != null) {
            delay(720L)
            activeStamp = null
        }
    }

    LaunchedEffect(autoListenActive, currentCard?.id, studyQueue.size) {
        val card = currentCard
        if (!autoListenActive || card == null) {
            if (card == null) autoListenActive = false
            return@LaunchedEffect
        }
        onSpeak(card.word)
        delay(2200L)
        if (!autoListenActive) return@LaunchedEffect
        isFlipped = true
        onMoodChange(
            MascotMood.THINKING,
            MascotMessage("聞いてみよう！", "Auto-listen: check reading & sentence"),
        )
        onSpeak(card.sentence.ifEmpty { card.word })
        delay(2800L)
        if (!autoListenActive) return@LaunchedEffect
        if (studyQueue.size > 1) {
            isFlipped = false
            showContextClue = false
            cursorIndex = (safeIndex + 1) % studyQueue.size
        } else {
            autoListenActive = false
        }
    }

    fun handleFlip() {
        if (currentCard == null) return
        if (hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        val next = !isFlipped
        isFlipped = next
        if (next) {
            onMoodChange(
                MascotMood.THINKING,
                MascotMessage("意味を覚えてる？", "Check the reading & kanji breakdown!"),
            )
        }
    }

    fun handleRate(rating: SrsRating) {
        val card = currentCard ?: return
        if (hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        onRateCard(card.id, rating)
        sessionReviewed += 1
        isFlipped = false
        showContextClue = false
        activeStamp = rating

        when (rating) {
            SrsRating.AGAIN -> onMoodChange(
                MascotMood.ENCOURAGE,
                MascotMessage("大丈夫、もう一回！", "No worries, we will review it soon!"),
            )
            SrsRating.HARD -> onMoodChange(
                MascotMood.ENCOURAGE,
                MascotMessage("ナイス粘り！", "Tough one conquered!"),
            )
            SrsRating.GOOD -> onMoodChange(
                MascotMood.HAPPY,
                MascotMessage("いい調子だよ！", "Great recall!"),
            )
            SrsRating.EASY -> onMoodChange(
                MascotMood.CELEBRATE,
                MascotMessage("完璧！すごいね！", "Effortless mastery!"),
            )
        }

        if (studyFilter == StudyFilter.ALL || studyFilter == StudyFilter.STARRED) {
            if (safeIndex + 1 >= studyQueue.size) {
                sessionCompleted = true
            } else {
                cursorIndex = safeIndex + 1
            }
        } else {
            if (studyQueue.size <= 1) {
                cursorIndex = 0
            } else if (safeIndex >= studyQueue.size - 1) {
                cursorIndex = (studyQueue.size - 2).coerceAtLeast(0)
            }
        }
    }

    fun handleStep(delta: Int) {
        if (studyQueue.isEmpty()) return
        isFlipped = false
        showContextClue = false
        sessionCompleted = false
        cursorIndex = (safeIndex + delta + studyQueue.size) % studyQueue.size
    }

    fun handleUndo() {
        if (!canUndo) return
        val restoredId = onUndo() ?: return
        sessionReviewed = (sessionReviewed - 1).coerceAtLeast(0)
        sessionCompleted = false
        isFlipped = false
        val idx = studyQueue.indexOfFirst { it.id == restoredId }
        cursorIndex = if (idx >= 0) idx else 0
    }

    if (activeDeckCards.isEmpty()) {
        EmptyChaptersCard(modifier = modifier)
        return
    }

    if (currentCard == null) {
        val masteredInDeck = activeDeckCards.count {
            SrsEngine.getMasteryStatus(progressMap[it.id]) == MasteryStatus.MASTERED
        }
        DeckCompleteCard(
            studyFilter = studyFilter,
            queueIsEmpty = studyQueue.isEmpty(),
            sessionCompleted = sessionCompleted,
            sessionReviewed = sessionReviewed,
            masteredInDeck = masteredInDeck,
            totalDeckSize = activeDeckCards.size,
            canUndo = canUndo,
            onReviewAgain = {
                cursorIndex = 0
                sessionCompleted = false
            },
            onBrowseAll = { onSelectStudyFilter(StudyFilter.ALL) },
            onUndo = ::handleUndo,
            modifier = modifier,
        )
        return
    }

    val totalInSession = sessionReviewed + studyQueue.size
    val progressFraction = if (studyFilter == StudyFilter.DUE || studyFilter == StudyFilter.UNSEEN) {
        if (totalInSession > 0) sessionReviewed.toFloat() / totalInSession else 0f
    } else {
        (safeIndex + 1).toFloat() / studyQueue.size
    }

    val flipRotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing),
        label = "card-flip-y",
    )

    val cardProgress = progressMap[currentCard.id]
    val intervalPreviews = remember(cardProgress) { SrsEngine.getIntervalPreviews(cardProgress) }
    val isStarred = currentCard.id in starredIds
    val mastery = SrsEngine.getMasteryStatus(cardProgress)
    val swipeThresholdPx = with(density) { 86.dp.toPx() }
    val badgeMaxPx = with(density) { 104.dp.toPx() }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cardMinHeight: Dp = when {
            maxHeight < 500.dp -> 260.dp
            maxWidth < 360.dp -> 340.dp
            maxWidth >= 600.dp -> 430.dp
            else -> 390.dp
        }
        val frontWordSize: TextUnit = when {
            maxHeight < 500.dp || maxWidth < 360.dp -> 34.sp
            maxWidth >= 600.dp -> 50.sp
            else -> 42.sp
        }
        val backReadingSize: TextUnit = when {
            maxWidth < 360.dp -> 24.sp
            maxWidth >= 600.dp -> 32.sp
            else -> 28.sp
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (maxWidth < 360.dp) 12.dp else 16.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Card ${safeIndex + 1} / ${studyQueue.size}",
                        fontFamily = MonoFontFamily,
                        fontSize = 12.sp,
                        color = colors.muted,
                    )
                    Text(
                        text = "$sessionReviewed reviewed",
                        fontFamily = MonoFontFamily,
                        fontSize = 12.sp,
                        color = colors.ok,
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SmallControlChip(
                        label = if (autoListenActive) "Listening" else "Listen",
                        icon = Icons.Rounded.Headphones,
                        active = autoListenActive,
                        onClick = {
                            val next = !autoListenActive
                            autoListenActive = next
                            if (!next) onStopSpeech()
                        },
                    )
                    SmallControlChip(
                        label = if (cardDirection == CardDirection.JP_TO_EN) "JP → EN" else "EN → JP",
                        icon = Icons.Rounded.SwapHoriz,
                        active = false,
                        onClick = {
                            onChangeDirection(
                                if (cardDirection == CardDirection.JP_TO_EN) {
                                    CardDirection.EN_TO_JP
                                } else {
                                    CardDirection.JP_TO_EN
                                },
                            )
                        },
                    )
                    SmallControlChip(
                        label = "Furi",
                        icon = if (furiganaVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        active = furiganaVisible,
                        onClick = onToggleFurigana,
                    )
                    SmallControlChip(
                        label = "Undo",
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        active = false,
                        enabled = canUndo,
                        onClick = ::handleUndo,
                    )
                }
            }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .padding(3.dp),
        ) {
            KanjiFontStyle.entries.forEach { style ->
                val selected = kanjiFontStyle == style
                Surface(
                    onClick = { onChangeFontStyle(style) },
                    shape = RoundedCornerShape(7.dp),
                    color = if (selected) colors.surface else colors.surface2,
                    border = if (selected) BorderStroke(1.dp, colors.line) else null,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 5.dp),
                    ) {
                        Text(
                            text = style.jpLabel,
                            fontFamily = kanjiFontFamily(style),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) colors.accent else colors.muted,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = style.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) colors.accent else colors.muted,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { progressFraction.coerceIn(0f, 1f) },
            color = colors.accent,
            trackColor = colors.line.copy(alpha = 0.7f),
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp)),
        )

        Spacer(modifier = Modifier.height(14.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            if (studyQueue.size > 1) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface2.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(top = 10.dp)
                        .height(cardMinHeight),
                ) {}
            }

            val currentDrag = dragX.value
            val rightBadgeAlpha = (currentDrag / badgeMaxPx).coerceIn(0f, 1f)
            val leftBadgeAlpha = (-currentDrag / badgeMaxPx).coerceIn(0f, 1f)
            val swipeTilt = ((currentDrag / badgeMaxPx) * 6f).coerceIn(-6f, 6f)
            val swipeAlpha = (1f - (abs(currentDrag) / (badgeMaxPx * 3.4f))).coerceIn(0.72f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(currentDrag.roundToInt(), 0) }
                    .pointerInput(currentCard.id, isFlipped) {
                        val tracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                tracker.resetTracking()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                scope.launch { dragX.snapTo(dragX.value + dragAmount) }
                            },
                            onDragEnd = {
                                val vx = tracker.calculateVelocity().x
                                val dx = dragX.value
                                val triggered = abs(dx) >= swipeThresholdPx || abs(vx) >= 750f
                                if (!triggered) {
                                    scope.launch {
                                        dragX.animateTo(
                                            0f,
                                            spring(
                                                stiffness = Spring.StiffnessMediumLow,
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                            ),
                                        )
                                    }
                                } else {
                                    if (hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    scope.launch { dragX.snapTo(0f) }
                                    if (isFlipped) {
                                        handleRate(if (dx > 0f) SrsRating.GOOD else SrsRating.AGAIN)
                                    } else {
                                        handleStep(if (dx < 0f) 1 else -1)
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dragX.animateTo(
                                        0f,
                                        spring(
                                            stiffness = Spring.StiffnessMediumLow,
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                    .graphicsLayer {
                        rotationY = flipRotation
                        rotationZ = swipeTilt
                        alpha = swipeAlpha
                        cameraDistance = 14f * density.density
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::handleFlip,
                    ),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = cardMinHeight),
                ) {
                    if (flipRotation <= 90f) {
                        CardFrontContent(
                            card = currentCard,
                            mastery = mastery,
                            isStarred = isStarred,
                            cardDirection = cardDirection,
                            furiganaVisible = furiganaVisible,
                            kanjiFontStyle = kanjiFontStyle,
                            showContextClue = showContextClue,
                            cardMinHeight = cardMinHeight,
                            wordFontSize = frontWordSize,
                            onShowContextClue = { showContextClue = true },
                            onToggleStar = { onToggleStar(currentCard.id) },
                            onSpeak = { onSpeak(currentCard.word) },
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { rotationY = 180f },
                        ) {
                            CardBackContent(
                                card = currentCard,
                                cardProgress = cardProgress,
                                isStarred = isStarred,
                                kanjiFontStyle = kanjiFontStyle,
                                cardMinHeight = cardMinHeight,
                                readingFontSize = backReadingSize,
                                repository = repository,
                                onToggleStar = { onToggleStar(currentCard.id) },
                                onSpeakWord = { onSpeak(currentCard.word) },
                                onSpeakSentence = { onSpeak(currentCard.sentence) },
                                onInspectKanji = { ch -> onInspectKanji(ch, currentCard.level) },
                            )
                        }
                    }
                }
            }

            if (rightBadgeAlpha > 0.05f) {
                SwipeEdgeBadge(
                    label = if (isFlipped) "Good" else "Prev",
                    tint = if (isFlipped) colors.ok else colors.fg,
                    bg = if (isFlipped) colors.okSoft else colors.surface,
                    alpha = rightBadgeAlpha,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 18.dp, top = 18.dp),
                )
            }

            if (leftBadgeAlpha > 0.05f) {
                SwipeEdgeBadge(
                    label = if (isFlipped) "Again" else "Next",
                    tint = if (isFlipped) colors.accent else colors.fg,
                    bg = if (isFlipped) colors.accentSoft else colors.surface,
                    alpha = leftBadgeAlpha,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 18.dp, top = 18.dp),
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 20.dp),
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeStamp != null,
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 1.4f, animationSpec = tween(220)),
                    exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f),
                ) {
                    activeStamp?.let { rating ->
                        HankoRatingStamp(rating = rating, colors = colors)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (!isFlipped) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    onClick = { handleStep(-1) },
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.size(50.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous card",
                            tint = colors.fg,
                        )
                    }
                }

                Button(
                    onClick = ::handleFlip,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text(
                        text = "Reveal Answer",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                }

                Surface(
                    onClick = { handleStep(1) },
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.size(50.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next card",
                            tint = colors.fg,
                        )
                    }
                }
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SrsRating.entries.forEach { rating ->
                    val (bg, border, textColor) = when (rating) {
                        SrsRating.AGAIN -> Triple(colors.accentSoft, colors.accent.copy(alpha = 0.5f), colors.accent)
                        SrsRating.HARD -> Triple(colors.warnSoft, colors.warn.copy(alpha = 0.5f), colors.warn)
                        SrsRating.GOOD -> Triple(colors.okSoft, colors.ok.copy(alpha = 0.5f), colors.ok)
                        SrsRating.EASY -> Triple(colors.indigoSoft, colors.indigo.copy(alpha = 0.5f), colors.indigo)
                    }
                    Surface(
                        onClick = { handleRate(rating) },
                        shape = RoundedCornerShape(14.dp),
                        color = bg,
                        border = BorderStroke(1.dp, border),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Text(
                                text = rating.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                            )
                            Text(
                                text = intervalPreviews[rating] ?: "",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = textColor.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(104.dp))
    }
    }
}

@Composable
private fun CardFrontContent(
    card: VocabCard,
    mastery: MasteryStatus,
    isStarred: Boolean,
    cardDirection: CardDirection,
    furiganaVisible: Boolean,
    kanjiFontStyle: KanjiFontStyle,
    showContextClue: Boolean,
    cardMinHeight: Dp,
    wordFontSize: TextUnit,
    onShowContextClue: () -> Unit,
    onToggleStar: () -> Unit,
    onSpeak: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = cardMinHeight)
            .padding(18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.accentSoft),
                ) {
                    Text(
                        text = card.primaryKanji.ifEmpty { "漢" },
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = colors.accent,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = colors.surface2,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Text(
                        text = "${card.level.label} · Ch ${card.chapterNo}",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = colors.fg,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }

                MasteryPill(mastery = mastery)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (cardDirection == CardDirection.JP_TO_EN) {
                    IconButton(onClick = onSpeak, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Pronounce word",
                            tint = colors.muted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(onClick = onToggleStar, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (isStarred) "Unstar card" else "Star card",
                        tint = if (isStarred) colors.warn else colors.muted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 22.dp),
        ) {
            if (cardDirection == CardDirection.JP_TO_EN) {
                if (furiganaVisible) {
                    Text(
                        text = card.reading,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.accent,
                        letterSpacing = 1.sp,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = card.word,
                    fontFamily = kanjiFontFamily(kanjiFontStyle),
                    fontSize = wordFontSize,
                    lineHeight = wordFontSize * 1.2f,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (card.sentence.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    if (showContextClue) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surface2.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, colors.line),
                        ) {
                            Text(
                                text = card.sentence,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = colors.fg,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    } else {
                        Surface(
                            onClick = onShowContextClue,
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surface2.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, colors.line),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                    contentDescription = null,
                                    tint = colors.muted,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Show sentence clue",
                                    fontSize = 12.sp,
                                    color = colors.muted,
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "RECALL JAPANESE WORD",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = card.meaning,
                    fontFamily = FontFamily.Serif,
                    fontSize = 26.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (showContextClue) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.indigoSoft,
                        border = BorderStroke(1.dp, colors.indigo.copy(alpha = 0.35f)),
                    ) {
                        Text(
                            text = "Reading hint: ${card.reading}",
                            fontSize = 13.sp,
                            color = colors.indigo,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                } else {
                    Surface(
                        onClick = onShowContextClue,
                        shape = RoundedCornerShape(8.dp),
                        color = colors.surface2.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, colors.line),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = null,
                                tint = colors.muted,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Show reading clue",
                                fontSize = 12.sp,
                                color = colors.muted,
                            )
                        }
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Tap to flip · Swipe left/right",
                fontSize = 11.sp,
                color = colors.muted,
            )
            Text(
                text = card.id,
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                color = colors.muted,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardBackContent(
    card: VocabCard,
    cardProgress: CardProgress?,
    isStarred: Boolean,
    kanjiFontStyle: KanjiFontStyle,
    cardMinHeight: Dp,
    readingFontSize: TextUnit,
    repository: KanjiRepository,
    onToggleStar: () -> Unit,
    onSpeakWord: () -> Unit,
    onSpeakSentence: () -> Unit,
    onInspectKanji: (String) -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = cardMinHeight)
            .padding(18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = card.word,
                    fontFamily = kanjiFontFamily(kanjiFontStyle),
                    fontSize = (readingFontSize.value - 2f).sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.fg,
                )
                Text(
                    text = card.reading,
                    fontSize = readingFontSize,
                    lineHeight = readingFontSize * 1.2f,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent,
                    letterSpacing = 0.8.sp,
                )
                Text(
                    text = card.romaji,
                    fontFamily = MonoFontFamily,
                    fontSize = 13.sp,
                    color = colors.muted,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onSpeakWord, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Pronounce word",
                        tint = colors.muted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onToggleStar, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (isStarred) "Unstar card" else "Star card",
                        tint = if (isStarred) colors.warn else colors.muted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Text(
                text = "MEANING",
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = card.meaning,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                color = colors.fg,
            )
        }

        if (card.kanjiChars.isNotEmpty()) {
            Column(modifier = Modifier.padding(bottom = 12.dp)) {
                Text(
                    text = "KANJI BREAKDOWN (TAP FOR STROKE ORDER)",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    card.kanjiChars.forEach { ch ->
                        val entry = repository.getKanjiEntry(ch, card.level)
                        Surface(
                            onClick = { onInspectKanji(ch) },
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surface2.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, colors.line),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = ch,
                                    fontFamily = kanjiFontFamily(kanjiFontStyle),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent,
                                )
                                if (entry != null) {
                                    Text(
                                        text = entry.meaning,
                                        fontSize = 12.sp,
                                        color = colors.fg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (card.sentence.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surface2.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, colors.line),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EXAMPLE SENTENCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = buildHighlightedSentence(card.sentence, card.word, colors.accent),
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = colors.fg,
                        )
                    }
                    IconButton(onClick = onSpeakSentence, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Play example sentence",
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.surface2.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, colors.line.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No example sentence recorded for this compound.",
                    fontSize = 12.sp,
                    color = colors.muted,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Swipe left Again · right Good",
                fontSize = 11.sp,
                color = colors.muted,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = colors.ok,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = if (cardProgress != null) "${cardProgress.reps} reps" else "First review",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = colors.muted,
                )
            }
        }
    }
}

@Composable
private fun MasteryPill(mastery: MasteryStatus) {
    val colors = KanjiDojoTheme.colors
    val (label, bg, border, fg) = when (mastery) {
        MasteryStatus.MASTERED -> listOf("Mastered", colors.okSoft, colors.ok.copy(alpha = 0.35f), colors.ok)
        MasteryStatus.LEARNING -> listOf("Learning", colors.indigoSoft, colors.indigo.copy(alpha = 0.35f), colors.indigo)
        MasteryStatus.NEW -> listOf("New", colors.surface2, colors.line, colors.muted)
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg as Color,
        border = BorderStroke(1.dp, border as Color),
    ) {
        Text(
            text = label as String,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = fg as Color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun SmallControlChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = if (active) colors.indigoSoft else colors.surface,
        border = BorderStroke(1.dp, if (active) colors.indigo.copy(alpha = 0.45f) else colors.line),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = when {
                    !enabled -> colors.muted.copy(alpha = 0.4f)
                    active -> colors.indigo
                    else -> colors.muted
                },
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = when {
                    !enabled -> colors.muted.copy(alpha = 0.4f)
                    active -> colors.indigo
                    else -> colors.fg
                },
            )
        }
    }
}

@Composable
private fun SwipeEdgeBadge(
    label: String,
    tint: Color,
    bg: Color,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, tint.copy(alpha = 0.7f)),
        shadowElevation = 2.dp,
        modifier = modifier.graphicsLayer { this.alpha = alpha },
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = MonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = tint,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun HankoRatingStamp(
    rating: SrsRating,
    colors: KanjiColors,
) {
    val (bg, tint) = when (rating) {
        SrsRating.AGAIN -> colors.accentSoft to colors.accent
        SrsRating.HARD -> colors.warnSoft to colors.warn
        SrsRating.GOOD -> colors.okSoft to colors.ok
        SrsRating.EASY -> colors.indigoSoft to colors.indigo
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(2.dp, tint),
        shadowElevation = 4.dp,
        modifier = Modifier
            .size(56.dp)
            .graphicsLayer { rotationZ = -8f },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Text(
                text = rating.stampKanji,
                fontFamily = FontFamily.Serif,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = tint,
            )
            Text(
                text = rating.label.uppercase(),
                fontFamily = MonoFontFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = tint,
            )
        }
    }
}

@Composable
private fun EmptyChaptersCard(modifier: Modifier = Modifier) {
    val colors = KanjiDojoTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(28.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accentSoft),
                ) {
                    Text(
                        text = "漢",
                        fontFamily = FontFamily.Serif,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "No Chapters Selected",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.fg,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Open the Deck sheet to select chapters and begin studying.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeckCompleteCard(
    studyFilter: StudyFilter,
    queueIsEmpty: Boolean,
    sessionCompleted: Boolean,
    sessionReviewed: Int,
    masteredInDeck: Int,
    totalDeckSize: Int,
    canUndo: Boolean,
    onReviewAgain: () -> Unit,
    onBrowseAll: () -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KanjiDojoTheme.colors
    val isStarredEmpty = studyFilter == StudyFilter.STARRED && queueIsEmpty

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(28.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.accentSoft,
                    border = BorderStroke(2.dp, colors.accent),
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isStarredEmpty) "★" else "完",
                            fontFamily = FontFamily.Serif,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = when {
                        isStarredEmpty -> "No Starred Cards"
                        studyFilter == StudyFilter.DUE -> "All Due Cards Complete!"
                        else -> "Deck Session Complete!"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.fg,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isStarredEmpty) {
                        "Star tricky words while studying to build a focused review list."
                    } else {
                        "Completed $sessionReviewed review(s) this session. $masteredInDeck of $totalDeckSize cards mastered."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!queueIsEmpty && sessionCompleted) {
                        Button(
                            onClick = onReviewAgain,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Review Again")
                        }
                    }
                    if (studyFilter != StudyFilter.ALL) {
                        OutlinedButton(onClick = onBrowseAll) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Browse All ($totalDeckSize)")
                        }
                    }
                    if (canUndo) {
                        OutlinedButton(onClick = onUndo) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Undo")
                        }
                    }
                }
            }
        }
    }
}

private fun buildHighlightedSentence(
    sentence: String,
    word: String,
    accentColor: Color,
): AnnotatedString {
    val exactIdx = sentence.indexOf(word)
    if (exactIdx != -1) {
        return buildAnnotatedString {
            append(sentence.substring(0, exactIdx))
            pushStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold))
            append(word)
            pop()
            append(sentence.substring(exactIdx + word.length))
        }
    }

    val kanjiPrefix = KANJI_PREFIX_REGEX.find(word)?.value
    if (!kanjiPrefix.isNullOrEmpty()) {
        val escaped = Regex.escape(kanjiPrefix)
        val match = Regex("$escaped[ぁ-ん]*").find(sentence)
        if (match != null) {
            return buildAnnotatedString {
                append(sentence.substring(0, match.range.first))
                pushStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold))
                append(match.value)
                pop()
                append(sentence.substring(match.range.last + 1))
            }
        }
    }

    return AnnotatedString(sentence)
}
