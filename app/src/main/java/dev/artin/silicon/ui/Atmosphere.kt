package dev.artin.silicon.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.artin.silicon.ui.theme.Copper
import dev.artin.silicon.ui.theme.Ion
import dev.artin.silicon.ui.theme.Metric

/**
 * Ambient background: slow-breathing colour glows, a faint dot lattice and a pair
 * of circuit traces. Sits behind every tab and stays quiet enough to never fight
 * the data on top of it.
 */
@Composable
fun Atmosphere(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val scheme = MaterialTheme.colorScheme
    val metrics = Metric.colors
    val transition = rememberInfiniteTransition(label = "atmosphere")
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )

    Box(modifier = modifier.fillMaxSize().background(scheme.background)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Colour glows.
            val copperAlpha = if (dark) 0.17f + 0.05f * breath else 0.15f + 0.04f * breath
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Copper.copy(alpha = copperAlpha), Color.Transparent),
                    center = Offset(w * 0.94f, h * 0.02f),
                    radius = w * 1.05f,
                ),
                size = size,
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Ion.copy(alpha = if (dark) 0.085f else 0.06f), Color.Transparent),
                    center = Offset(w * 0.02f, h * 0.44f),
                    radius = w * 0.95f,
                ),
                size = size,
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(metrics.ram.copy(alpha = if (dark) 0.075f else 0.05f), Color.Transparent),
                    center = Offset(w * 0.6f, h * 1.02f),
                    radius = w * 1.05f,
                ),
                size = size,
            )

            // Dot lattice.
            val step = 27.dp.toPx()
            val dotColor = scheme.onSurface.copy(alpha = if (dark) 0.055f else 0.04f)
            val dotRadius = 1.05.dp.toPx()
            var y = step / 2f
            while (y < h) {
                var x = step / 2f
                while (x < w) {
                    drawCircle(color = dotColor, radius = dotRadius, center = Offset(x, y))
                    x += step
                }
                y += step
            }

            // Circuit traces in opposite corners.
            val unit = 15.dp.toPx()
            val trace = Copper.copy(alpha = if (dark) 0.16f else 0.14f)
            val stroke = 1.1.dp.toPx()
            drawCircuit(
                start = Offset(-unit, h * 0.86f),
                dirX = 1f,
                dirY = 1f,
                unit = unit,
                color = trace,
                stroke = stroke,
            )
            drawCircuit(
                start = Offset(w + unit, h * 0.80f),
                dirX = -1f,
                dirY = -1f,
                unit = unit,
                color = Ion.copy(alpha = if (dark) 0.14f else 0.12f),
                stroke = stroke,
            )
        }
        content()
    }
}

private fun DrawScope.drawCircuit(
    start: Offset,
    dirX: Float,
    dirY: Float,
    unit: Float,
    color: Color,
    stroke: Float,
) {
    val x = start.x
    val y = start.y
    val path = Path().apply {
        moveTo(x, y)
        lineTo(x + dirX * unit * 4f, y)
        lineTo(x + dirX * unit * 5.5f, y + dirY * unit * 1.5f)
        lineTo(x + dirX * unit * 8.5f, y + dirY * unit * 1.5f)
        lineTo(x + dirX * unit * 10f, y + dirY * unit * 3f)
        lineTo(x + dirX * unit * 15f, y + dirY * unit * 3f)
        lineTo(x + dirX * unit * 16.5f, y + dirY * unit * 4.5f)
        lineTo(x + dirX * unit * 20f, y + dirY * unit * 4.5f)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawCircle(color = color, radius = 2.2.dp.toPx(), center = Offset(x + dirX * unit * 20f, y + dirY * unit * 4.5f))
    drawCircle(color = color.copy(alpha = color.alpha * 0.5f), radius = 4.5.dp.toPx(), center = Offset(x + dirX * unit * 20f, y + dirY * unit * 4.5f))
}
