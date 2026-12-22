package com.kanjidojo.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kanjidojo.app.data.JlptLevel
import com.kanjidojo.app.data.KanjiFontStyle
import com.kanjidojo.app.data.KanjiRepository
import com.kanjidojo.app.data.StrokeSegment
import com.kanjidojo.app.ui.theme.KanjiDojoTheme
import com.kanjidojo.app.ui.theme.MonoFontFamily
import com.kanjidojo.app.ui.theme.kanjiFontFamily
import kotlinx.coroutines.delay

private val SVG_TOKEN_REGEX = Regex("[a-zA-Z]|[-+]?(?:\\d*\\.\\d+|\\d+\\.?)(?:[eE][-+]?\\d+)?")

fun parseSvgPathToComposePath(d: String, scale: Float = 1f): Path {
    val path = Path()
    val tokens = SVG_TOKEN_REGEX.findAll(d).map { it.value }.toList()
    if (tokens.isEmpty()) return path

    var index = 0
    var cmd = ' '
    var curX = 0f
    var curY = 0f
    var startX = 0f
    var startY = 0f
    var lastCtrlX = 0f
    var lastCtrlY = 0f
    var prevCmd = ' '

    fun hasNumber(): Boolean =
        index < tokens.size && tokens[index].length > 0 && !tokens[index][0].isLetter()

    fun nextFloat(): Float {
        val v = tokens[index].toFloatOrNull() ?: 0f
        index += 1
        return v * scale
    }

    while (index < tokens.size) {
        val token = tokens[index]
        if (token.length == 1 && token[0].isLetter()) {
            cmd = token[0]
            index += 1
        } else if (cmd == ' ') {
            index += 1
            continue
        }

        when (cmd) {
            'M', 'm' -> {
                var first = true
                while (hasNumber()) {
                    val x = nextFloat()
                    val y = nextFloat()
                    if (cmd == 'm') {
                        curX += x
                        curY += y
                    } else {
                        curX = x
                        curY = y
                    }
                    if (first) {
                        path.moveTo(curX, curY)
                        startX = curX
                        startY = curY
                        first = false
                    } else {
                        path.lineTo(curX, curY)
                    }
                    prevCmd = if (cmd == 'm') 'l' else 'L'
                }
            }
            'L', 'l' -> {
                while (hasNumber()) {
                    val x = nextFloat()
                    val y = nextFloat()
                    if (cmd == 'l') {
                        curX += x
                        curY += y
                    } else {
                        curX = x
                        curY = y
                    }
                    path.lineTo(curX, curY)
                    prevCmd = cmd
                }
            }
            'H', 'h' -> {
                while (hasNumber()) {
                    val x = nextFloat()
                    curX = if (cmd == 'h') curX + x else x
                    path.lineTo(curX, curY)
                    prevCmd = cmd
                }
            }
            'V', 'v' -> {
                while (hasNumber()) {
                    val y = nextFloat()
                    curY = if (cmd == 'v') curY + y else y
                    path.lineTo(curX, curY)
                    prevCmd = cmd
                }
            }
            'C', 'c' -> {
                while (hasNumber()) {
                    val x1 = nextFloat()
                    val y1 = nextFloat()
                    val x2 = nextFloat()
                    val y2 = nextFloat()
                    val x = nextFloat()
                    val y = nextFloat()
                    val ax1 = if (cmd == 'c') curX + x1 else x1
                    val ay1 = if (cmd == 'c') curY + y1 else y1
                    val ax2 = if (cmd == 'c') curX + x2 else x2
                    val ay2 = if (cmd == 'c') curY + y2 else y2
                    val ax = if (cmd == 'c') curX + x else x
                    val ay = if (cmd == 'c') curY + y else y
                    path.cubicTo(ax1, ay1, ax2, ay2, ax, ay)
                    lastCtrlX = ax2
                    lastCtrlY = ay2
                    curX = ax
                    curY = ay
                    prevCmd = cmd
                }
            }
            'S', 's' -> {
                while (hasNumber()) {
                    val x2 = nextFloat()
                    val y2 = nextFloat()
                    val x = nextFloat()
                    val y = nextFloat()
                    val ax1 = if (prevCmd in charArrayOf('C', 'c', 'S', 's')) 2f * curX - lastCtrlX else curX
                    val ay1 = if (prevCmd in charArrayOf('C', 'c', 'S', 's')) 2f * curY - lastCtrlY else curY
                    val ax2 = if (cmd == 's') curX + x2 else x2
                    val ay2 = if (cmd == 's') curY + y2 else y2
                    val ax = if (cmd == 's') curX + x else x
                    val ay = if (cmd == 's') curY + y else y
                    path.cubicTo(ax1, ay1, ax2, ay2, ax, ay)
                    lastCtrlX = ax2
                    lastCtrlY = ay2
                    curX = ax
                    curY = ay
                    prevCmd = cmd
                }
            }
            'Q', 'q' -> {
                while (hasNumber()) {
                    val x1 = nextFloat()
                    val y1 = nextFloat()
                    val x = nextFloat()
                    val y = nextFloat()
                    val ax1 = if (cmd == 'q') curX + x1 else x1
                    val ay1 = if (cmd == 'q') curY + y1 else y1
                    val ax = if (cmd == 'q') curX + x else x
                    val ay = if (cmd == 'q') curY + y else y
                    path.quadraticTo(ax1, ay1, ax, ay)
                    lastCtrlX = ax1
                    lastCtrlY = ay1
                    curX = ax
                    curY = ay
                    prevCmd = cmd
                }
            }
            'T', 't' -> {
                while (hasNumber()) {
                    val x = nextFloat()
                    val y = nextFloat()
                    val ax1 = if (prevCmd in charArrayOf('Q', 'q', 'T', 't')) 2f * curX - lastCtrlX else curX
                    val ay1 = if (prevCmd in charArrayOf('Q', 'q', 'T', 't')) 2f * curY - lastCtrlY else curY
                    val ax = if (cmd == 't') curX + x else x
                    val ay = if (cmd == 't') curY + y else y
                    path.quadraticTo(ax1, ay1, ax, ay)
                    lastCtrlX = ax1
                    lastCtrlY = ay1
                    curX = ax
                    curY = ay
                    prevCmd = cmd
                }
            }
            'Z', 'z' -> {
                path.close()
                curX = startX
                curY = startY
                prevCmd = cmd
            }
            else -> {
                if (hasNumber()) index += 1
            }
        }
    }
    return path
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KanjiStrokeDialog(
    kanji: String,
    repository: KanjiRepository,
    preferredLevel: JlptLevel? = null,
    fontStyle: KanjiFontStyle = KanjiFontStyle.SERIF,
    onSelectKanji: (String) -> Unit = {},
    onSpeak: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    val entry = remember(kanji, preferredLevel) { repository.getKanjiEntry(kanji, preferredLevel) }
    val strokes = remember(kanji) { repository.getStrokesForKanji(kanji) }
    val relatedVocab = remember(kanji) { repository.getVocabForKanji(kanji) }
    val totalStrokes = strokes.size

    var revealedCount by remember(kanji) { mutableIntStateOf(if (totalStrokes > 0) 1 else 0) }
    var animatingIndex by remember(kanji) { mutableStateOf(if (totalStrokes > 0) 0 else null) }
    var isPlaying by remember(kanji) { mutableStateOf(totalStrokes > 0) }
    var showNumbers by remember { mutableStateOf(true) }
    var animNonce by remember(kanji) { mutableIntStateOf(0) }

    val activeProgress = remember(kanji) { Animatable(0f) }

    LaunchedEffect(kanji, animatingIndex, animNonce) {
        if (animatingIndex != null) {
            activeProgress.snapTo(0f)
            activeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            )
        }
    }

    LaunchedEffect(kanji, isPlaying, revealedCount, totalStrokes) {
        if (!isPlaying || totalStrokes == 0) return@LaunchedEffect
        delay(620L)
        if (revealedCount < totalStrokes) {
            val nextIdx = revealedCount
            revealedCount = nextIdx + 1
            animatingIndex = nextIdx
            animNonce += 1
        } else {
            isPlaying = false
            animatingIndex = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 660.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.accentSoft)
                                .padding(2.dp),
                        ) {
                            Text(
                                text = kanji,
                                fontFamily = kanjiFontFamily(fontStyle),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.accent,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry?.meaning ?: "Kanji $kanji",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (entry != null) {
                                    "${entry.level.label} · Ch ${entry.chapterNo} (${entry.chapterTitle} · ${entry.chapterTitleEn})"
                                } else {
                                    "Stroke order & vocabulary"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 12.sp,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close kanji inspector",
                            tint = colors.muted,
                        )
                    }
                }

                HorizontalDivider(color = colors.line)

                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface2.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, colors.line),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.line),
                                modifier = Modifier.size(188.dp),
                            ) {
                                if (totalStrokes > 0) {
                                    StrokeGridCanvas(
                                        strokes = strokes,
                                        revealedCount = revealedCount,
                                        animatingIndex = animatingIndex,
                                        activeProgress = activeProgress.value,
                                        showNumbers = showNumbers,
                                        lineColor = colors.line,
                                        fgColor = colors.fg,
                                        accentColor = colors.accent,
                                        indigoColor = colors.indigo,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp),
                                    )
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = kanji,
                                                fontFamily = kanjiFontFamily(fontStyle),
                                                fontSize = 68.sp,
                                                color = colors.fg,
                                            )
                                            Text(
                                                text = "Stroke path unavailable",
                                                fontSize = 11.sp,
                                                color = colors.muted,
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Surface(
                                    onClick = {
                                        if (totalStrokes == 0) return@Surface
                                        if (isPlaying) {
                                            isPlaying = false
                                        } else if (revealedCount >= totalStrokes || revealedCount == 0) {
                                            revealedCount = 1
                                            animatingIndex = 0
                                            animNonce += 1
                                            isPlaying = true
                                        } else {
                                            animatingIndex = revealedCount - 1
                                            animNonce += 1
                                            isPlaying = true
                                        }
                                    },
                                    enabled = totalStrokes > 0,
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.accentSoft,
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.6f)),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isPlaying) "Pause" else "Play",
                                            color = colors.accent,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                        )
                                    }
                                }

                                StrokeStepButton(
                                    icon = Icons.Rounded.ChevronLeft,
                                    contentDescription = "Previous stroke",
                                    enabled = totalStrokes > 0 && revealedCount > 0,
                                    onClick = {
                                        isPlaying = false
                                        animatingIndex = null
                                        revealedCount = (revealedCount - 1).coerceAtLeast(0)
                                    },
                                )

                                StrokeStepButton(
                                    icon = Icons.Rounded.ChevronRight,
                                    contentDescription = "Next stroke",
                                    enabled = totalStrokes > 0 && revealedCount < totalStrokes,
                                    onClick = {
                                        isPlaying = false
                                        if (revealedCount < totalStrokes) {
                                            val nextIdx = revealedCount
                                            revealedCount = nextIdx + 1
                                            animatingIndex = nextIdx
                                            animNonce += 1
                                        }
                                    },
                                )

                                StrokeStepButton(
                                    icon = Icons.Rounded.Replay,
                                    contentDescription = "Reset strokes",
                                    enabled = totalStrokes > 0,
                                    onClick = {
                                        isPlaying = false
                                        animatingIndex = null
                                        revealedCount = 0
                                        animNonce += 1
                                    },
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = if (totalStrokes > 0) "Stroke $revealedCount / $totalStrokes" else "No stroke data",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    color = colors.muted,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { showNumbers = !showNumbers },
                                ) {
                                    Checkbox(
                                        checked = showNumbers,
                                        onCheckedChange = { showNumbers = it },
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Text(
                                        text = "Numbers",
                                        fontSize = 12.sp,
                                        color = colors.muted,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ReadingCard(
                            title = "KUN'YOMI",
                            readings = entry?.kun.orEmpty(),
                            isAccentIndigo = false,
                            modifier = Modifier.weight(1f),
                        )
                        ReadingCard(
                            title = "ON'YOMI",
                            readings = entry?.on.orEmpty(),
                            isAccentIndigo = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "VOCABULARY WITH $kanji",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.muted,
                            )
                            Text(
                                text = "${relatedVocab.size} words",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = colors.muted,
                            )
                        }

                        if (relatedVocab.isEmpty()) {
                            Text(
                                text = "No vocabulary cards found for this kanji.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                            )
                        } else {
                            relatedVocab.take(15).forEach { card ->
                                Surface(
                                    onClick = {
                                        val other = card.kanjiChars.firstOrNull { it != kanji }
                                        if (other != null) {
                                            onSelectKanji(other)
                                        } else {
                                            onSpeak(card.word)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.surface2.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, colors.line),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.Center,
                                            ) {
                                                Text(
                                                    text = card.word,
                                                    fontFamily = kanjiFontFamily(fontStyle),
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.fg,
                                                )
                                                Text(
                                                    text = card.reading,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.accent,
                                                )
                                                Text(
                                                    text = card.romaji,
                                                    fontFamily = MonoFontFamily,
                                                    fontSize = 11.sp,
                                                    color = colors.muted,
                                                )
                                            }
                                            Text(
                                                text = card.meaning,
                                                fontSize = 12.sp,
                                                color = colors.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        IconButton(
                                            onClick = { onSpeak(card.word) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = "Pronounce ${card.word}",
                                                tint = colors.muted,
                                                modifier = Modifier.size(18.dp),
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

@Composable
private fun StrokeGridCanvas(
    strokes: List<StrokeSegment>,
    revealedCount: Int,
    animatingIndex: Int?,
    activeProgress: Float,
    showNumbers: Boolean,
    lineColor: androidx.compose.ui.graphics.Color,
    fgColor: androidx.compose.ui.graphics.Color,
    accentColor: androidx.compose.ui.graphics.Color,
    indigoColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier) {
        val scale = size.minDimension / 109f
        val guideStroke = 1.dp.toPx()
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

        drawLine(
            color = lineColor,
            start = Offset(54.5f * scale, 0f),
            end = Offset(54.5f * scale, 109f * scale),
            strokeWidth = guideStroke,
            pathEffect = dashEffect,
        )
        drawLine(
            color = lineColor,
            start = Offset(0f, 54.5f * scale),
            end = Offset(109f * scale, 54.5f * scale),
            strokeWidth = guideStroke,
            pathEffect = dashEffect,
        )

        val strokeStyle = Stroke(
            width = 4.5f * scale,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        val scaledPaths = strokes.map { segment ->
            parseSvgPathToComposePath(segment.path, scale)
        }

        scaledPaths.forEach { guidePath ->
            drawPath(
                path = guidePath,
                color = lineColor.copy(alpha = 0.6f),
                style = Stroke(width = 4.0f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        val count = revealedCount.coerceIn(0, strokes.size)
        for (idx in 0 until count) {
            val strokePath = scaledPaths[idx]
            val segment = strokes[idx]
            val isActive = idx == animatingIndex

            if (isActive) {
                val measure = PathMeasure().apply { setPath(strokePath, false) }
                val partial = Path()
                measure.getSegment(0f, measure.length * activeProgress, partial, startWithMoveTo = true)
                drawPath(path = partial, color = accentColor, style = strokeStyle)
                drawCircle(
                    color = accentColor,
                    radius = 3.2f * scale,
                    center = Offset(segment.startX * scale, segment.startY * scale),
                )
            } else {
                drawPath(path = strokePath, color = fgColor, style = strokeStyle)
            }

            if (showNumbers) {
                val numLayout = textMeasurer.measure(
                    text = (idx + 1).toString(),
                    style = TextStyle(
                        color = if (isActive) accentColor else indigoColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                val nx = (segment.startX * scale - 2f * scale).coerceIn(2f, size.width - numLayout.size.width - 2f)
                val ny = (segment.startY * scale - 4f * scale).coerceIn(2f, size.height - numLayout.size.height - 2f)
                drawText(textLayoutResult = numLayout, topLeft = Offset(nx, ny))
            }
        }
    }
}

@Composable
private fun StrokeStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = KanjiDojoTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
        modifier = Modifier.size(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) colors.fg else colors.muted.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingCard(
    title: String,
    readings: List<String>,
    isAccentIndigo: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = KanjiDojoTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surface2.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, colors.line),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (readings.isEmpty()) {
                Text(text = "—", fontSize = 12.sp, color = colors.muted)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    readings.forEach { reading ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isAccentIndigo) colors.indigoSoft else colors.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isAccentIndigo) colors.indigo.copy(alpha = 0.35f) else colors.line,
                            ),
                        ) {
                            Text(
                                text = reading,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isAccentIndigo) colors.indigo else colors.fg,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
