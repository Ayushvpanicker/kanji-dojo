package com.kanjidojo.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kanjidojo.app.data.MascotMessage
import com.kanjidojo.app.data.MascotMood
import com.kanjidojo.app.ui.theme.KanjiDojoTheme

private val DefaultMoodMessages: Map<MascotMood, MascotMessage> = mapOf(
    MascotMood.IDLE to MascotMessage("今日も一歩ずつ！", "One kanji at a time!"),
    MascotMood.THINKING to MascotMessage("うーん、何かな？", "Can you recall it?"),
    MascotMood.HAPPY to MascotMessage("すごい！いい調子！", "Great job, keep going!"),
    MascotMood.ENCOURAGE to MascotMessage("大丈夫、ファイト！", "You got this, keep trying!"),
    MascotMood.CELEBRATE to MascotMessage("やったー！完璧！", "Amazing mastery!"),
)

@Composable
fun ChibiSensei(
    mood: MascotMood,
    message: MascotMessage? = null,
    onPat: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = KanjiDojoTheme.colors
    var minimized by rememberSaveable { mutableStateOf(false) }
    val activeMessage = message ?: DefaultMoodMessages.getValue(mood)

    if (minimized) {
        Surface(
            onClick = { minimized = false },
            shape = CircleShape,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            shadowElevation = 4.dp,
            modifier = modifier,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(colors.accentSoft),
                ) {
                    Text(
                        text = "狐",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "コン先生",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.fg,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Expand Kon-sensei",
                    tint = colors.muted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        return
    }

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = 16.dp,
                bottomEnd = 4.dp,
            ),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line),
            shadowElevation = 4.dp,
            modifier = Modifier
                .padding(bottom = 10.dp)
                .widthIn(max = 205.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            ) {
                AnimatedContent(
                    targetState = activeMessage,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "sensei-bubble",
                    modifier = Modifier.weight(1f),
                ) { msg ->
                    Column {
                        Text(
                            text = msg.jp,
                            color = colors.fg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = msg.en,
                            color = colors.muted,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = { minimized = true },
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize Kon-sensei",
                        tint = colors.muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(78.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onPat)
                .semantics { contentDescription = "Pat Kon-sensei for a study tip" },
        ) {
            KitsuneCanvas(
                mood = mood,
                isDark = colors.isDark,
                accentColor = colors.accent,
                haoriColor = colors.indigo,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun KitsuneCanvas(
    mood: MascotMood,
    isDark: Boolean,
    accentColor: Color,
    haoriColor: Color,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "kitsune-anim")
    val breath by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "kitsune-breath",
    )
    val tailCycle by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mood == MascotMood.HAPPY || mood == MascotMood.CELEBRATE) 480 else 1400,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "kitsune-tail",
    )
    val blinkCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "kitsune-blink",
    )

    val headTilt by animateFloatAsState(
        targetValue = when (mood) {
            MascotMood.THINKING -> -7f
            MascotMood.HAPPY -> -2f
            MascotMood.ENCOURAGE -> 4f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 260),
        label = "kitsune-tilt",
    )

    val textMeasurer = rememberTextMeasurer()

    val furMain = if (isDark) Color(0xFFE69B56) else Color(0xFFE88B3D)
    val furCream = if (isDark) Color(0xFFF6EBD8) else Color(0xFFFFF9EF)
    val earInner = if (isDark) Color(0xFFE8735F) else Color(0xFFF29E95)
    val inkColor = if (isDark) Color(0xFF241B15) else Color(0xFF2B211A)

    Canvas(modifier = modifier) {
        val sx = size.width / 120f
        val sy = size.height / 120f
        val strokeW = 2.2f * sx

        val hopOffset = when (mood) {
            MascotMood.CELEBRATE -> -7f * breath * sy
            MascotMood.HAPPY -> -4.5f * breath * sy
            else -> -1.8f * breath * sy
        }

        drawOval(
            color = inkColor.copy(alpha = 0.14f),
            topLeft = Offset(32f * sx, 106f * sy),
            size = Size(56f * sx, 10f * sy),
        )

        val tailAngle = tailCycle * if (mood == MascotMood.HAPPY || mood == MascotMood.CELEBRATE) 14f else 7f
        rotate(degrees = tailAngle, pivot = Offset(76f * sx, 92f * sy)) {
            val tailPath = Path().apply {
                moveTo(74f * sx, 93f * sy)
                cubicTo(95f * sx, 90f * sy, 109f * sx, 75f * sy, 103f * sx, 60f * sy)
                cubicTo(99f * sx, 50f * sy, 86f * sx, 54f * sy, 84f * sx, 66f * sy)
                cubicTo(82f * sx, 76f * sy, 74f * sx, 84f * sy, 70f * sx, 89f * sy)
                close()
            }
            drawPath(tailPath, color = furMain)
            drawPath(tailPath, color = inkColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))

            val tipPath = Path().apply {
                moveTo(96f * sx, 57f * sy)
                cubicTo(101f * sx, 56f * sy, 105f * sx, 61f * sy, 102f * sx, 68f * sy)
                cubicTo(98f * sx, 70f * sy, 93f * sx, 67f * sy, 91f * sx, 63f * sy)
                close()
            }
            drawPath(tipPath, color = furCream)
        }

        val bodyPath = Path().apply {
            moveTo(39f * sx, 77f * sy)
            cubicTo(37f * sx, 93f * sy, 38f * sx, 106f * sy, 44f * sx, 108f * sy)
            lineTo(76f * sx, 108f * sy)
            cubicTo(82f * sx, 106f * sy, 83f * sx, 93f * sy, 81f * sx, 77f * sy)
            close()
        }
        drawPath(bodyPath, color = haoriColor)
        drawPath(bodyPath, color = inkColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))

        val collarPath = Path().apply {
            moveTo(49f * sx, 77f * sy)
            lineTo(60f * sx, 92f * sy)
            lineTo(71f * sx, 77f * sy)
            close()
        }
        drawPath(collarPath, color = furCream)
        drawPath(collarPath, color = inkColor, style = Stroke(width = 1.8f * sx, join = StrokeJoin.Round))

        drawRoundRect(
            color = accentColor,
            topLeft = Offset(64f * sx, 88f * sy),
            size = Size(12f * sx, 12f * sy),
            cornerRadius = CornerRadius(2.5f * sx, 2.5f * sy),
        )
        val badgeLayout = textMeasurer.measure(
            text = "漢",
            style = TextStyle(
                color = Color(0xFFFFFDF8),
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
            ),
        )
        drawText(
            textLayoutResult = badgeLayout,
            topLeft = Offset(
                70f * sx - badgeLayout.size.width / 2f,
                94f * sy - badgeLayout.size.height / 2f,
            ),
        )

        drawOval(
            color = furCream,
            topLeft = Offset(35.5f * sx, 86.5f * sy),
            size = Size(11f * sx, 9f * sy),
        )
        drawOval(
            color = inkColor,
            topLeft = Offset(35.5f * sx, 86.5f * sy),
            size = Size(11f * sx, 9f * sy),
            style = Stroke(width = 1.8f * sx),
        )
        drawOval(
            color = furCream,
            topLeft = Offset(73.5f * sx, 86.5f * sy),
            size = Size(11f * sx, 9f * sy),
        )
        drawOval(
            color = inkColor,
            topLeft = Offset(73.5f * sx, 86.5f * sy),
            size = Size(11f * sx, 9f * sy),
            style = Stroke(width = 1.8f * sx),
        )

        translate(top = hopOffset) {
            rotate(degrees = headTilt, pivot = Offset(60f * sx, 62f * sy)) {
                val leftEar = Path().apply {
                    moveTo(27f * sx, 44f * sy)
                    lineTo(24f * sx, 14f * sy)
                    lineTo(49f * sx, 29f * sy)
                    close()
                }
                drawPath(leftEar, color = furMain)
                drawPath(leftEar, color = inkColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))
                val leftEarInner = Path().apply {
                    moveTo(30f * sx, 39f * sy)
                    lineTo(28f * sx, 20f * sy)
                    lineTo(44f * sx, 30f * sy)
                    close()
                }
                drawPath(leftEarInner, color = earInner)

                val rightEar = Path().apply {
                    moveTo(93f * sx, 44f * sy)
                    lineTo(96f * sx, 14f * sy)
                    lineTo(71f * sx, 29f * sy)
                    close()
                }
                drawPath(rightEar, color = furMain)
                drawPath(rightEar, color = inkColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))
                val rightEarInner = Path().apply {
                    moveTo(90f * sx, 39f * sy)
                    lineTo(92f * sx, 20f * sy)
                    lineTo(76f * sx, 30f * sy)
                    close()
                }
                drawPath(rightEarInner, color = earInner)

                val headPath = Path().apply {
                    moveTo(26f * sx, 56f * sy)
                    cubicTo(26f * sx, 35f * sy, 42f * sx, 27f * sy, 60f * sx, 27f * sy)
                    cubicTo(78f * sx, 27f * sy, 94f * sx, 35f * sy, 94f * sx, 56f * sy)
                    cubicTo(94f * sx, 72f * sy, 80f * sx, 82f * sy, 60f * sx, 82f * sy)
                    cubicTo(40f * sx, 82f * sy, 26f * sx, 72f * sy, 26f * sx, 56f * sy)
                    close()
                }
                drawPath(headPath, color = furMain)

                val muzzlePath = Path().apply {
                    moveTo(28f * sx, 59f * sy)
                    cubicTo(33f * sx, 55f * sy, 43f * sx, 58f * sy, 51f * sx, 63f * sy)
                    cubicTo(55f * sx, 66f * sy, 65f * sx, 66f * sy, 69f * sx, 63f * sy)
                    cubicTo(77f * sx, 58f * sy, 87f * sx, 55f * sy, 92f * sx, 59f * sy)
                    cubicTo(91f * sx, 73f * sy, 78f * sx, 81f * sy, 60f * sx, 81f * sy)
                    cubicTo(42f * sx, 81f * sy, 29f * sx, 73f * sy, 28f * sx, 59f * sy)
                    close()
                }
                drawPath(muzzlePath, color = furCream)
                drawPath(headPath, color = inkColor, style = Stroke(width = strokeW))

                val headband = Path().apply {
                    moveTo(32f * sx, 42f * sy)
                    cubicTo(44f * sx, 37f * sy, 76f * sx, 37f * sy, 88f * sx, 42f * sy)
                    lineTo(89f * sx, 48f * sy)
                    cubicTo(76f * sx, 43f * sy, 44f * sx, 43f * sy, 31f * sx, 48f * sy)
                    close()
                }
                drawPath(headband, color = accentColor)
                drawPath(headband, color = inkColor, style = Stroke(width = 1.6f * sx, join = StrokeJoin.Round))

                val knotTop = Path().apply {
                    moveTo(88f * sx, 44f * sy)
                    lineTo(99f * sx, 40f * sy)
                    lineTo(96f * sx, 47f * sy)
                    close()
                }
                drawPath(knotTop, color = accentColor)
                drawPath(knotTop, color = inkColor, style = Stroke(width = 1.4f * sx, join = StrokeJoin.Round))

                val blushAlpha = if (mood == MascotMood.HAPPY || mood == MascotMood.CELEBRATE) 0.85f else 0.45f
                drawOval(
                    color = earInner.copy(alpha = blushAlpha),
                    topLeft = Offset(33.5f * sx, 61f * sy),
                    size = Size(11f * sx, 6f * sy),
                )
                drawOval(
                    color = earInner.copy(alpha = blushAlpha),
                    topLeft = Offset(75.5f * sx, 61f * sy),
                    size = Size(11f * sx, 6f * sy),
                )

                val isBlinking = blinkCycle > 0.93f
                when {
                    mood == MascotMood.HAPPY || mood == MascotMood.CELEBRATE -> {
                        val eyeStroke = Stroke(width = 2.5f * sx, cap = StrokeCap.Round)
                        drawPath(
                            Path().apply {
                                moveTo(40f * sx, 57f * sy)
                                quadraticTo(45f * sx, 51f * sy, 50f * sx, 57f * sy)
                            },
                            color = inkColor,
                            style = eyeStroke,
                        )
                        drawPath(
                            Path().apply {
                                moveTo(70f * sx, 57f * sy)
                                quadraticTo(75f * sx, 51f * sy, 80f * sx, 57f * sy)
                            },
                            color = inkColor,
                            style = eyeStroke,
                        )
                    }
                    mood == MascotMood.ENCOURAGE || isBlinking -> {
                        val eyeStroke = Stroke(width = 2.3f * sx, cap = StrokeCap.Round)
                        drawLine(inkColor, Offset(40f * sx, 56f * sy), Offset(50f * sx, 56f * sy), strokeWidth = eyeStroke.width, cap = StrokeCap.Round)
                        drawLine(inkColor, Offset(70f * sx, 56f * sy), Offset(80f * sx, 56f * sy), strokeWidth = eyeStroke.width, cap = StrokeCap.Round)
                    }
                    else -> {
                        val gazeShift = if (mood == MascotMood.THINKING) 1.2f * sx else 0f
                        drawCircle(inkColor, radius = 4.2f * sx, center = Offset(45f * sx + gazeShift, 56f * sy))
                        drawCircle(inkColor, radius = 4.2f * sx, center = Offset(75f * sx + gazeShift, 56f * sy))
                        drawCircle(Color.White, radius = 1.5f * sx, center = Offset(46.4f * sx + gazeShift, 54.4f * sy))
                        drawCircle(Color.White, radius = 1.5f * sx, center = Offset(76.4f * sx + gazeShift, 54.4f * sy))
                    }
                }

                drawOval(
                    color = inkColor,
                    topLeft = Offset(57.2f * sx, 61f * sy),
                    size = Size(5.6f * sx, 4f * sy),
                )

                if (mood == MascotMood.THINKING) {
                    drawCircle(inkColor, radius = 1.8f * sx, center = Offset(60f * sx, 69f * sy))
                } else {
                    val mouthDepth = if (mood == MascotMood.HAPPY || mood == MascotMood.CELEBRATE) 72f else 70f
                    drawPath(
                        Path().apply {
                            moveTo(54.5f * sx, 67f * sy)
                            quadraticTo(57.2f * sx, mouthDepth * sy, 60f * sx, 67f * sy)
                            quadraticTo(62.8f * sx, mouthDepth * sy, 65.5f * sx, 67f * sy)
                        },
                        color = inkColor,
                        style = Stroke(width = 2f * sx, cap = StrokeCap.Round),
                    )
                }

                if (mood == MascotMood.ENCOURAGE) {
                    val dropPath = Path().apply {
                        moveTo(89f * sx, 48f * sy)
                        cubicTo(92f * sx, 52f * sy, 93f * sx, 56f * sy, 89f * sx, 58f * sy)
                        cubicTo(85f * sx, 56f * sy, 86f * sx, 52f * sy, 89f * sx, 48f * sy)
                        close()
                    }
                    drawPath(dropPath, color = Color(0xFF55ADC6))
                    drawPath(dropPath, color = inkColor, style = Stroke(width = 1.2f * sx))
                }
            }
        }

        if (mood == MascotMood.CELEBRATE || mood == MascotMood.HAPPY) {
            val sparkleAlpha = 0.45f + 0.55f * breath
            val sparkleY = (26f - breath * 6f) * sy
            val star = Path().apply {
                moveTo(18f * sx, sparkleY - 5f * sy)
                lineTo(20f * sx, sparkleY)
                lineTo(25f * sx, sparkleY + 2f * sy)
                lineTo(20f * sx, sparkleY + 4f * sy)
                lineTo(18f * sx, sparkleY + 9f * sy)
                lineTo(16f * sx, sparkleY + 4f * sy)
                lineTo(11f * sx, sparkleY + 2f * sy)
                lineTo(16f * sx, sparkleY)
                close()
            }
            drawPath(star, color = accentColor.copy(alpha = sparkleAlpha))
        }
    }
}
