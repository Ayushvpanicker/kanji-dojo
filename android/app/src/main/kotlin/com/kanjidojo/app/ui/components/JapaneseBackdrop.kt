package com.kanjidojo.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.kanjidojo.app.ui.theme.KanjiDojoTheme
import kotlin.math.PI
import kotlin.math.sin

private data class ParticleSpec(
    val xFraction: Float,
    val phaseOffset: Float,
    val speedScale: Float,
    val sizeDp: Float,
    val driftDp: Float,
)

private val PARTICLES = listOf(
    ParticleSpec(0.10f, 0.05f, 1.00f, 9f, 16f),
    ParticleSpec(0.24f, 0.38f, 0.86f, 7f, 12f),
    ParticleSpec(0.41f, 0.72f, 1.12f, 10f, 18f),
    ParticleSpec(0.58f, 0.19f, 0.92f, 8f, 14f),
    ParticleSpec(0.76f, 0.54f, 1.06f, 9f, 15f),
    ParticleSpec(0.90f, 0.85f, 0.95f, 7f, 12f),
)

@Composable
fun JapaneseBackdrop(
    isDark: Boolean = KanjiDojoTheme.colors.isDark,
    modifier: Modifier = Modifier,
) {
    val colors = KanjiDojoTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "backdrop-particles")
    val masterPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "particle-phase",
    )

    val waveColor = if (isDark) {
        colors.line.copy(alpha = 0.22f)
    } else {
        colors.line.copy(alpha = 0.38f)
    }
    val ensoColor = colors.accent.copy(alpha = if (isDark) 0.09f else 0.07f)
    val particleColor = if (isDark) Color(0xFFE88A5F) else Color(0xFFE8959B)

    Canvas(modifier = modifier.fillMaxSize()) {
        val waveRadius = 36.dp.toPx()
        val waveStepX = waveRadius * 2f
        val waveStepY = waveRadius * 0.55f
        val waveStroke = 1.dp.toPx()

        val rows = (size.height / waveStepY).toInt() + 2
        val cols = (size.width / waveStepX).toInt() + 2
        for (row in 0..rows) {
            val offsetX = if (row % 2 == 1) waveRadius else 0f
            val cy = row * waveStepY
            for (col in -1..cols) {
                val cx = col * waveStepX + offsetX
                for (ring in 1..3) {
                    val r = waveRadius * (ring / 3f)
                    drawArc(
                        color = waveColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = waveStroke),
                    )
                }
            }
        }

        val ensoRadius = size.minDimension * 0.34f
        val ensoCenter = Offset(size.width * 0.82f, size.height * 0.24f)
        drawArc(
            color = ensoColor,
            startAngle = -35f,
            sweepAngle = 315f,
            useCenter = false,
            topLeft = Offset(ensoCenter.x - ensoRadius, ensoCenter.y - ensoRadius),
            size = Size(ensoRadius * 2f, ensoRadius * 2f),
            style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round),
        )

        for (spec in PARTICLES) {
            val t = ((masterPhase * spec.speedScale) + spec.phaseOffset) % 1f
            val y = if (isDark) {
                size.height * (1.06f - t * 1.14f)
            } else {
                size.height * (-0.06f + t * 1.14f)
            }
            val sway = sin(t * 2.0 * PI).toFloat() * spec.driftDp.dp.toPx()
            val x = size.width * spec.xFraction + sway
            val alpha = when {
                t < 0.15f -> t / 0.15f
                t > 0.85f -> (1f - t) / 0.15f
                else -> 1f
            } * if (isDark) 0.55f else 0.45f

            val pSize = spec.sizeDp.dp.toPx()
            if (isDark) {
                drawCircle(
                    color = particleColor.copy(alpha = alpha * 0.35f),
                    radius = pSize * 1.35f,
                    center = Offset(x, y),
                )
                drawCircle(
                    color = particleColor.copy(alpha = alpha),
                    radius = pSize * 0.52f,
                    center = Offset(x, y),
                )
            } else {
                rotate(degrees = t * 320f, pivot = Offset(x, y)) {
                    val petal = Path().apply {
                        moveTo(x, y - pSize * 0.7f)
                        cubicTo(
                            x + pSize * 0.75f,
                            y - pSize * 0.2f,
                            x + pSize * 0.55f,
                            y + pSize * 0.7f,
                            x,
                            y + pSize * 0.65f,
                        )
                        cubicTo(
                            x - pSize * 0.55f,
                            y + pSize * 0.7f,
                            x - pSize * 0.75f,
                            y - pSize * 0.2f,
                            x,
                            y - pSize * 0.7f,
                        )
                        close()
                    }
                    drawPath(petal, color = particleColor.copy(alpha = alpha))
                }
            }
        }
    }
}
