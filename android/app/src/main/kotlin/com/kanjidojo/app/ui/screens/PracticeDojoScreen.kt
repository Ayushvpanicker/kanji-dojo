package com.kanjidojo.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanjidojo.app.data.DojoSubTab
import com.kanjidojo.app.data.JlptLevel
import com.kanjidojo.app.data.KanjiFontStyle
import com.kanjidojo.app.data.KanjiRepository
import com.kanjidojo.app.data.MascotMessage
import com.kanjidojo.app.data.MascotMood
import com.kanjidojo.app.data.ReadingPassage
import com.kanjidojo.app.data.SimilarGroup
import com.kanjidojo.app.data.StrokeSegment
import com.kanjidojo.app.data.VocabCard
import com.kanjidojo.app.ui.components.parseSvgPathToComposePath
import com.kanjidojo.app.ui.theme.KanjiDojoTheme
import com.kanjidojo.app.ui.theme.MonoFontFamily
import com.kanjidojo.app.ui.theme.kanjiFontFamily
import kotlin.math.hypot

@Composable
fun PracticeDojoScreen(
    activeDeckCards: List<VocabCard>,
    repository: KanjiRepository,
    kanjiFontStyle: KanjiFontStyle = KanjiFontStyle.SERIF,
    hapticsEnabled: Boolean = true,
    onInspectKanji: (String, JlptLevel?) -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit = {},
    onEarnXp: (Int) -> Unit = {},
    onMoodChange: (MascotMood, MascotMessage) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val colors = KanjiDojoTheme.colors
    var activeTab by remember { mutableStateOf(DojoSubTab.DRAW) }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .padding(4.dp),
            ) {
                DojoSubTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val icon = when (tab) {
                        DojoSubTab.DRAW -> Icons.Rounded.Brush
                        DojoSubTab.TWINS -> Icons.Rounded.CompareArrows
                        DojoSubTab.READ -> Icons.AutoMirrored.Rounded.MenuBook
                    }
                    Surface(
                        onClick = {
                            if (activeTab == DojoSubTab.READ && tab != DojoSubTab.READ) {
                                onStopSpeech()
                            }
                            activeTab = tab
                        },
                        shape = RoundedCornerShape(9.dp),
                        color = if (selected) colors.surface else colors.surface2,
                        border = if (selected) BorderStroke(1.dp, colors.line) else null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) colors.accent else colors.muted,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tab.label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.accent else colors.muted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (activeTab) {
                DojoSubTab.DRAW -> DrawPracticeSection(
                    activeDeckCards = activeDeckCards,
                    repository = repository,
                    kanjiFontStyle = kanjiFontStyle,
                    hapticsEnabled = hapticsEnabled,
                    onInspectKanji = onInspectKanji,
                    onEarnXp = onEarnXp,
                    onMoodChange = onMoodChange,
                )
                DojoSubTab.TWINS -> TwinsTrainerSection(
                    repository = repository,
                    kanjiFontStyle = kanjiFontStyle,
                    hapticsEnabled = hapticsEnabled,
                    onInspectKanji = onInspectKanji,
                    onEarnXp = onEarnXp,
                    onMoodChange = onMoodChange,
                )
                DojoSubTab.READ -> ReadingPassagesSection(
                    repository = repository,
                    kanjiFontStyle = kanjiFontStyle,
                    onInspectKanji = onInspectKanji,
                    onSpeak = onSpeak,
                    onStopSpeech = onStopSpeech,
                )
            }

            Spacer(modifier = Modifier.height(104.dp))
        }
    }
}

@Composable
private fun DrawPracticeSection(
    activeDeckCards: List<VocabCard>,
    repository: KanjiRepository,
    kanjiFontStyle: KanjiFontStyle,
    hapticsEnabled: Boolean,
    onInspectKanji: (String, JlptLevel?) -> Unit,
    onEarnXp: (Int) -> Unit,
    onMoodChange: (MascotMood, MascotMessage) -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    val haptics = LocalHapticFeedback.current

    val practiceKanjiList = remember(activeDeckCards, repository) {
        val fromDeck = LinkedHashSet<String>()
        for (card in activeDeckCards) {
            for (ch in card.kanjiChars) {
                if (repository.getStrokesForKanji(ch).isNotEmpty()) {
                    fromDeck.add(ch)
                }
            }
        }
        if (fromDeck.isNotEmpty()) {
            fromDeck.take(36)
        } else {
            repository.strokes.keys.take(36)
        }
    }

    if (practiceKanjiList.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "No drawable kanji strokes found for the current selection.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                modifier = Modifier.padding(20.dp),
            )
        }
        return
    }

    var selectedIndex by remember(practiceKanjiList) { mutableIntStateOf(0) }
    val selectedKanji = practiceKanjiList[selectedIndex.coerceIn(0, practiceKanjiList.lastIndex)]
    val entry = remember(selectedKanji, repository) { repository.getKanjiEntry(selectedKanji) }
    val strokes = remember(selectedKanji, repository) { repository.getStrokesForKanji(selectedKanji) }

    val completedStrokes = remember(selectedKanji) { mutableStateListOf<List<Offset>>() }
    var activeStrokePoints by remember(selectedKanji) { mutableStateOf<List<Offset>>(emptyList()) }
    var showHint by remember { mutableStateOf(true) }
    var feedbackText by remember(selectedKanji) { mutableStateOf("Trace stroke 1 starting at the dot") }
    var feedbackError by remember(selectedKanji) { mutableStateOf(false) }
    var completedCelebrated by remember(selectedKanji) { mutableStateOf(false) }
    var animateModelNonce by remember(selectedKanji) { mutableIntStateOf(0) }
    val modelAnimProgress = remember(selectedKanji) { Animatable(0f) }

    val expectedIdx = completedStrokes.size
    val isComplete = strokes.isNotEmpty() && expectedIdx >= strokes.size

    LaunchedEffect(animateModelNonce) {
        if (animateModelNonce > 0 && expectedIdx < strokes.size) {
            modelAnimProgress.snapTo(0f)
            modelAnimProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
            )
        }
    }

    LaunchedEffect(isComplete) {
        if (isComplete && !completedCelebrated) {
            completedCelebrated = true
            onEarnXp(15)
            onMoodChange(
                MascotMood.CELEBRATE,
                MascotMessage("達筆！すごい！", "Clean brushwork on $selectedKanji (+15 XP)!"),
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp),
        ) {
            items(practiceKanjiList.indices.toList()) { idx ->
                val ch = practiceKanjiList[idx]
                val selected = idx == selectedIndex
                Surface(
                    onClick = { selectedIndex = idx },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) colors.accentSoft else colors.surface,
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.line),
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = ch,
                            fontFamily = kanjiFontFamily(kanjiFontStyle),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) colors.accent else colors.fg,
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            shadowElevation = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry?.meaning ?: "Kanji $selectedKanji",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Stroke ${completedStrokes.size.coerceAtMost(strokes.size)} / ${strokes.size}",
                            style = TextStyle(
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum",
                                color = colors.muted,
                            ),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = { showHint = !showHint },
                            shape = RoundedCornerShape(8.dp),
                            color = if (showHint) colors.indigoSoft else colors.surface2,
                            border = BorderStroke(1.dp, if (showHint) colors.indigo else colors.line),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = if (showHint) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = "Toggle guide strokes",
                                    tint = if (showHint) colors.indigo else colors.muted,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Hint",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (showHint) colors.indigo else colors.muted,
                                )
                            }
                        }

                        Surface(
                            onClick = { onInspectKanji(selectedKanji, entry?.level) },
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surface2,
                            border = BorderStroke(1.dp, colors.line),
                        ) {
                            Text(
                                text = "Inspect",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.fg,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .aspectRatio(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface2.copy(alpha = 0.45f),
                        border = BorderStroke(1.5.dp, colors.line),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(selectedKanji, expectedIdx, strokes.size) {
                                    if (expectedIdx >= strokes.size) return@pointerInput
                                    val boardPx = size.width.toFloat().coerceAtLeast(1f)
                                    val toNormalized = 109f / boardPx

                                    detectDragGestures(
                                        onDragStart = { startOffset ->
                                            val pt = Offset(
                                                startOffset.x * toNormalized,
                                                startOffset.y * toNormalized,
                                            )
                                            activeStrokePoints = listOf(pt)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val pt = Offset(
                                                (change.position.x * toNormalized).coerceIn(0f, 109f),
                                                (change.position.y * toNormalized).coerceIn(0f, 109f),
                                            )
                                            activeStrokePoints = activeStrokePoints + pt
                                        },
                                        onDragEnd = {
                                            val target = strokes.getOrNull(expectedIdx)
                                            val drawn = activeStrokePoints
                                            activeStrokePoints = emptyList()
                                            if (target != null && drawn.size >= 2) {
                                                if (matchesStroke(drawn, target)) {
                                                    completedStrokes.add(drawn)
                                                    if (hapticsEnabled) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    feedbackError = false
                                                    feedbackText = if (completedStrokes.size >= strokes.size) {
                                                        "Matched! Kanji complete (+15 XP)"
                                                    } else {
                                                        "Matched! Trace stroke ${completedStrokes.size + 1}"
                                                    }
                                                } else {
                                                    if (hapticsEnabled) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    }
                                                    feedbackError = true
                                                    feedbackText = "Try starting at the dot and following the direction"
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            activeStrokePoints = emptyList()
                                        },
                                    )
                                },
                        ) {
                            val scale = size.minDimension / 109f
                            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                            drawLine(
                                color = colors.line,
                                start = Offset(54.5f * scale, 0f),
                                end = Offset(54.5f * scale, 109f * scale),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = dash,
                            )
                            drawLine(
                                color = colors.line,
                                start = Offset(0f, 54.5f * scale),
                                end = Offset(109f * scale, 54.5f * scale),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = dash,
                            )

                            if (showHint) {
                                strokes.forEachIndexed { idx, seg ->
                                    val guidePath = parseSvgPathToComposePath(seg.path, scale)
                                    val isNext = idx == expectedIdx
                                    drawPath(
                                        path = guidePath,
                                        color = if (isNext) {
                                            colors.accent.copy(alpha = 0.28f)
                                        } else {
                                            colors.line.copy(alpha = 0.65f)
                                        },
                                        style = Stroke(
                                            width = 5f * scale,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round,
                                        ),
                                    )
                                }
                            }

                            if (animateModelNonce > 0 && expectedIdx < strokes.size) {
                                val seg = strokes[expectedIdx]
                                val full = parseSvgPathToComposePath(seg.path, scale)
                                val measure = PathMeasure().apply { setPath(full, false) }
                                val partial = Path()
                                measure.getSegment(
                                    0f,
                                    measure.length * modelAnimProgress.value,
                                    partial,
                                    startWithMoveTo = true,
                                )
                                drawPath(
                                    path = partial,
                                    color = colors.indigo,
                                    style = Stroke(
                                        width = 5f * scale,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                                )
                            }

                            val strokeStyle = Stroke(
                                width = 5.5f * scale,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            )
                            completedStrokes.forEach { pts ->
                                drawStrokePoints(pts, scale, colors.fg, strokeStyle)
                            }
                            if (activeStrokePoints.size >= 2) {
                                drawStrokePoints(activeStrokePoints, scale, colors.accent, strokeStyle)
                            }

                            if (expectedIdx < strokes.size) {
                                val nextSeg = strokes[expectedIdx]
                                drawCircle(
                                    color = colors.accent.copy(alpha = 0.25f),
                                    radius = 6.5f * scale,
                                    center = Offset(nextSeg.startX * scale, nextSeg.startY * scale),
                                )
                                drawCircle(
                                    color = colors.accent,
                                    radius = 3.4f * scale,
                                    center = Offset(nextSeg.startX * scale, nextSeg.startY * scale),
                                )
                            }
                        }
                    }

                    if (isComplete) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.okSoft,
                            border = BorderStroke(2.dp, colors.ok),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(50.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = "優",
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ok,
                                )
                                Text(
                                    text = "DONE",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ok,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = feedbackText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = when {
                        isComplete -> colors.ok
                        feedbackError -> colors.accent
                        else -> colors.muted
                    },
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (completedStrokes.isNotEmpty()) {
                                completedStrokes.removeAt(completedStrokes.lastIndex)
                                feedbackError = false
                                feedbackText = "Trace stroke ${completedStrokes.size + 1}"
                            }
                        },
                        enabled = completedStrokes.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Undo", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            completedStrokes.clear()
                            completedCelebrated = false
                            feedbackError = false
                            feedbackText = "Trace stroke 1 starting at the dot"
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { animateModelNonce += 1 },
                        enabled = !isComplete,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Animate", fontSize = 12.sp)
                    }
                }

                if (isComplete) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = {
                                completedStrokes.clear()
                                completedCelebrated = false
                                feedbackError = false
                                feedbackText = "Trace stroke 1 starting at the dot"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 46.dp),
                        ) {
                            Text("Practice Again")
                        }
                        Button(
                            onClick = {
                                selectedIndex = (selectedIndex + 1) % practiceKanjiList.size
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 46.dp),
                        ) {
                            Text("Next Kanji")
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStrokePoints(
    points: List<Offset>,
    scale: Float,
    color: Color,
    style: Stroke,
) {
    if (points.size < 2) return
    val path = Path().apply {
        moveTo(points.first().x * scale, points.first().y * scale)
        for (i in 1 until points.size) {
            lineTo(points[i].x * scale, points[i].y * scale)
        }
    }
    drawPath(path = path, color = color, style = style)
}

private fun matchesStroke(drawn: List<Offset>, expected: StrokeSegment): Boolean {
    val start = drawn.first()
    val end = drawn.last()

    val startDist = hypot(start.x - expected.startX, start.y - expected.startY)
    val endDist = hypot(end.x - expected.endX, end.y - expected.endY)
    val expectedLen = hypot(expected.endX - expected.startX, expected.endY - expected.startY)

    if (expectedLen < 16f) {
        return startDist <= 28f && endDist <= 32f
    }
    if (startDist > 28f || endDist > 34f) {
        return false
    }
    val dxExpected = expected.endX - expected.startX
    val dyExpected = expected.endY - expected.startY
    val dxDrawn = end.x - start.x
    val dyDrawn = end.y - start.y
    val drawnLen = hypot(dxDrawn, dyDrawn).coerceAtLeast(1f)
    val dot = (dxExpected / expectedLen) * (dxDrawn / drawnLen) +
        (dyExpected / expectedLen) * (dyDrawn / drawnLen)
    return dot >= -0.15f
}

private data class TwinQuizQuestion(
    val group: SimilarGroup,
    val targetKanji: String,
    val targetMeaning: String,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TwinsTrainerSection(
    repository: KanjiRepository,
    kanjiFontStyle: KanjiFontStyle,
    hapticsEnabled: Boolean,
    onInspectKanji: (String, JlptLevel?) -> Unit,
    onEarnXp: (Int) -> Unit,
    onMoodChange: (MascotMood, MascotMessage) -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    val haptics = LocalHapticFeedback.current
    val groups = remember(repository) {
        repository.similarGroups.ifEmpty { KanjiRepository.previewSimilarGroups }
    }

    var quizMode by remember { mutableStateOf(false) }
    var quizIndex by remember { mutableIntStateOf(0) }
    var selectedAnswer by remember(quizIndex) { mutableStateOf<String?>(null) }
    var streak by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var totalAnswered by remember { mutableIntStateOf(0) }

    val quizQuestions = remember(groups, repository) {
        buildTwinQuizQuestions(groups, repository)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            listOf(false to "Study Guide (${groups.size})", true to "Spot Quiz").forEach { (isQuiz, label) ->
                val active = quizMode == isQuiz
                Surface(
                    onClick = { quizMode = isQuiz },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) colors.accentSoft else colors.surface,
                    border = BorderStroke(1.dp, if (active) colors.accent else colors.line),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) colors.accent else colors.fg,
                        )
                    }
                }
            }
        }

        if (!quizMode) {
            groups.forEach { group ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            group.kanji.forEach { ch ->
                                val entry = repository.getKanjiEntry(ch)
                                Surface(
                                    onClick = { onInspectKanji(ch, entry?.level) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.surface2,
                                    border = BorderStroke(1.dp, colors.line),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = ch,
                                            fontFamily = kanjiFontFamily(kanjiFontStyle),
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.accent,
                                        )
                                        if (entry != null) {
                                            Text(
                                                text = entry.meaning,
                                                fontSize = 10.sp,
                                                color = colors.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 88.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = group.meanings,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.fg,
                        )
                        if (group.diff.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = group.diff,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = colors.indigo,
                            )
                        }
                    }
                }
            }
        } else if (quizQuestions.isNotEmpty()) {
            val question = quizQuestions[quizIndex % quizQuestions.size]
            val accuracy = if (totalAnswered > 0) (correctCount * 100) / totalAnswered else 100

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Streak: $streak",
                    fontFamily = MonoFontFamily,
                    fontSize = 12.sp,
                    color = colors.accent,
                )
                Text(
                    text = "Accuracy: $accuracy% ($correctCount/$totalAnswered)",
                    fontFamily = MonoFontFamily,
                    fontSize = 12.sp,
                    color = colors.muted,
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(18.dp),
                ) {
                    Text(
                        text = "WHICH LOOK-ALIKE MEANS:",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = question.targetMeaning,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.fg,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        question.group.kanji.forEach { choice ->
                            val isSelected = selectedAnswer == choice
                            val isCorrect = choice == question.targetKanji
                            val revealed = selectedAnswer != null

                            val (bg, border, fg) = when {
                                revealed && isCorrect -> Triple(colors.okSoft, colors.ok, colors.ok)
                                revealed && isSelected && !isCorrect -> Triple(colors.accentSoft, colors.accent, colors.accent)
                                else -> Triple(colors.surface2, colors.line, colors.fg)
                            }

                            Surface(
                                onClick = {
                                    if (selectedAnswer != null) return@Surface
                                    selectedAnswer = choice
                                    totalAnswered += 1
                                    if (choice == question.targetKanji) {
                                        correctCount += 1
                                        streak += 1
                                        if (hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onEarnXp(8)
                                        onMoodChange(
                                            MascotMood.HAPPY,
                                            MascotMessage("鋭い目！", "Sharp eyes on $choice (+8 XP)!"),
                                        )
                                    } else {
                                        streak = 0
                                        if (hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        onMoodChange(
                                            MascotMood.ENCOURAGE,
                                            MascotMessage("惜しい！よく見よう", "Check the visual diff below!"),
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = bg,
                                border = BorderStroke(1.5.dp, border),
                                modifier = Modifier.size(82.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = choice,
                                        fontFamily = kanjiFontFamily(kanjiFontStyle),
                                        fontSize = 36.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = fg,
                                    )
                                }
                            }
                        }
                    }

                    if (selectedAnswer != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surface2,
                            border = BorderStroke(1.dp, colors.line),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = question.group.meanings,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.fg,
                                )
                                if (question.group.diff.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = question.group.diff,
                                        fontSize = 12.sp,
                                        color = colors.indigo,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedButton(
                                onClick = { onInspectKanji(question.targetKanji, null) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp),
                            ) {
                                Text("Inspect ${question.targetKanji}")
                            }
                            Button(
                                onClick = {
                                    quizIndex = (quizIndex + 1) % quizQuestions.size
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp),
                            ) {
                                Text("Next Twin")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildTwinQuizQuestions(
    groups: List<SimilarGroup>,
    repository: KanjiRepository,
): List<TwinQuizQuestion> {
    val questions = ArrayList<TwinQuizQuestion>()
    for (group in groups) {
        val splitMeanings = group.meanings
            .split("/", "・", "|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        group.kanji.forEachIndexed { idx, ch ->
            val entryMeaning = repository.getKanjiEntry(ch)?.meaning
            val fallbackMeaning = splitMeanings.getOrNull(idx) ?: group.meanings
            val targetMeaning = entryMeaning?.takeIf { it.isNotEmpty() } ?: fallbackMeaning
            questions.add(
                TwinQuizQuestion(
                    group = group,
                    targetKanji = ch,
                    targetMeaning = targetMeaning,
                ),
            )
        }
    }
    return questions
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingPassagesSection(
    repository: KanjiRepository,
    kanjiFontStyle: KanjiFontStyle,
    onInspectKanji: (String, JlptLevel?) -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    val passages = remember(repository) {
        repository.readingPassages.ifEmpty { KanjiRepository.previewPassages }
    }

    if (passages.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "No reading passages available.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                modifier = Modifier.padding(20.dp),
            )
        }
        return
    }

    var selectedIdx by remember { mutableIntStateOf(0) }
    var showTranslation by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }

    val passage: ReadingPassage = passages[selectedIdx.coerceIn(0, passages.lastIndex)]

    DisposableEffect(Unit) {
        onDispose {
            onStopSpeech()
        }
    }

    LaunchedEffect(selectedIdx) {
        isListening = false
        onStopSpeech()
    }

    val passageKanjiTokens = remember(passage, repository) {
        val tokens = LinkedHashSet<String>(passage.kanji)
        for (ch in passage.japanese) {
            val s = ch.toString()
            if (repository.getKanjiEntry(s) != null) {
                tokens.add(s)
            }
        }
        tokens.toList()
    }

    val annotatedPassage = remember(passage, repository, colors.accent) {
        buildAnnotatedString {
            for (ch in passage.japanese) {
                val s = ch.toString()
                val entry = repository.getKanjiEntry(s)
                if (entry != null) {
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "kanji_$s",
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = colors.accent,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ),
                            linkInteractionListener = {
                                onInspectKanji(s, entry.level)
                            },
                        ),
                    ) {
                        append(s)
                    }
                } else {
                    append(s)
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp),
        ) {
            items(passages.indices.toList()) { idx ->
                val p = passages[idx]
                val selected = idx == selectedIdx
                Surface(
                    onClick = { selectedIdx = idx },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) colors.accentSoft else colors.surface,
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.line),
                    modifier = Modifier.heightIn(min = 42.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Ch ${p.chapterNo}",
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) colors.accent else colors.fg,
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            shadowElevation = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "CHAPTER ${passage.chapterNo} PASSAGE",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = {
                                if (isListening) {
                                    isListening = false
                                    onStopSpeech()
                                } else {
                                    isListening = true
                                    onSpeak(passage.japanese)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isListening) colors.accentSoft else colors.surface2,
                            border = BorderStroke(1.dp, if (isListening) colors.accent else colors.line),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Icon(
                                    imageVector = if (isListening) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = if (isListening) "Stop reading" else "Listen to passage",
                                    tint = if (isListening) colors.accent else colors.fg,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isListening) "Stop" else "Listen",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isListening) colors.accent else colors.fg,
                                )
                            }
                        }

                        Surface(
                            onClick = { showTranslation = !showTranslation },
                            shape = RoundedCornerShape(10.dp),
                            color = if (showTranslation) colors.indigoSoft else colors.surface2,
                            border = BorderStroke(1.dp, if (showTranslation) colors.indigo else colors.line),
                        ) {
                            Text(
                                text = if (showTranslation) "Hide EN" else "Translate",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (showTranslation) colors.indigo else colors.fg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = annotatedPassage,
                    style = TextStyle(
                        fontFamily = kanjiFontFamily(kanjiFontStyle),
                        fontSize = 19.sp,
                        lineHeight = 32.sp,
                        color = colors.fg,
                    ),
                )

                if (showTranslation && passage.english.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface2.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, colors.line),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "ENGLISH TRANSLATION",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.muted,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = passage.english,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = colors.fg,
                            )
                        }
                    }
                }

                if (passageKanjiTokens.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "KANJI IN THIS PASSAGE (TAP FOR STROKE ORDER)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        passageKanjiTokens.forEach { ch ->
                            val entry = repository.getKanjiEntry(ch)
                            Surface(
                                onClick = { onInspectKanji(ch, entry?.level) },
                                shape = RoundedCornerShape(10.dp),
                                color = colors.surface2,
                                border = BorderStroke(1.dp, colors.line),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = ch,
                                        fontFamily = kanjiFontFamily(kanjiFontStyle),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accent,
                                    )
                                    if (entry != null) {
                                        Text(
                                            text = entry.meaning,
                                            fontSize = 11.sp,
                                            color = colors.fg,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 120.dp),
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
