package dev.artin.silicon.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Signature 270° arc gauge. The arc opens at the bottom, leaving a natural pocket
 * for supporting readouts under the centre value. The progress arc animates to the
 * new value every tick with a glowing head marker.
 */
@Composable
fun MetricGauge(
    percent: Float,
    color: Color,
    bright: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val animated by animateFloatAsState(
        targetValue = percent.coerceIn(0f, 100f) / 100f,
        animationSpec = tween(880, easing = FastOutSlowInEasing),
        label = "gaugeSweep",
    )
    val track = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.8f)
    val tick = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f + 15.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            if (arcSize.width <= 0f || arcSize.height <= 0f) return@Canvas
            val topLeft = Offset(inset, inset)
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = arcSize.width / 2f
            val start = 135f
            val full = 270f

            // Tick ring around the track.
            for (i in 0..44) {
                val a = Math.toRadians((start + full * i / 44f).toDouble())
                val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                val major = i % 4 == 0
                val outer = c + dir * (r + stroke / 2f + 9.dp.toPx())
                val inner = outer - dir * (if (major) 6.dp.toPx() else 3.dp.toPx())
                drawLine(
                    color = tick.copy(alpha = if (major) 0.55f else 0.30f),
                    start = inner,
                    end = outer,
                    strokeWidth = if (major) 1.6.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Track.
            drawArc(
                color = track,
                startAngle = start,
                sweepAngle = full,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )

            if (animated > 0.005f) {
                val sweep = full * animated
                val brush = Brush.sweepGradient(
                    colors = listOf(color, bright, color, bright, color),
                    center = c,
                )
                // Soft outer glow.
                drawArc(
                    brush = brush,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    alpha = 0.20f,
                    style = Stroke(width = stroke * 2.2f, cap = StrokeCap.Round),
                )
                // Crisp progress arc.
                drawArc(
                    brush = brush,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                // Head spark.
                val endRad = Math.toRadians((start + sweep).toDouble())
                val head = Offset(
                    c.x + cos(endRad).toFloat() * r,
                    c.y + sin(endRad).toFloat() * r,
                )
                drawCircle(color = bright.copy(alpha = 0.25f), radius = stroke * 1.2f, center = head)
                drawCircle(color = bright, radius = stroke * 0.38f, center = head)
            }
        }
        content()
    }
}
