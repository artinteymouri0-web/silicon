package dev.artin.silicon.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.artin.silicon.ui.theme.Space

/**
 * Compact time-series chart with a soft gradient fill, optional second series and
 * a glowing "now" marker. Points are evenly spaced across the available width.
 */
@Composable
fun Sparkline(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
    secondaryValues: List<Float>? = null,
    secondaryColor: Color = color.copy(alpha = 0.55f),
    maxValue: Float? = null,
    minValue: Float = 0f,
    fill: Boolean = true,
    smooth: Boolean = true,
    showGuide: Boolean = true,
) {
    val guideColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
    val progress by animateFloatAsState(
        targetValue = if (values.isEmpty()) 0f else 1f,
        animationSpec = tween(500, easing = FastOutSlowInEasing),
        label = "sparkProgress",
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        if (showGuide) {
            listOf(0.25f, 0.5f, 0.75f).forEach { f ->
                drawLine(
                    color = guideColor,
                    start = Offset(0f, h * f),
                    end = Offset(w, h * f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 6.dp.toPx())),
                )
            }
        }

        if (values.isEmpty()) {
            drawLine(
                color = color.copy(alpha = 0.35f),
                start = Offset(0f, h * 0.72f),
                end = Offset(w, h * 0.72f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            return@Canvas
        }

        val observedMax = maxOf(
            values.maxOrNull() ?: 0f,
            secondaryValues?.maxOrNull() ?: 0f,
        )
        val top = maxValue ?: ((observedMax * 1.25f).coerceAtLeast(minValue + 1f))
        val bottom = minValue
        val range = (top - bottom).coerceAtLeast(0.0001f)

        fun pointsOf(data: List<Float>): List<Offset> {
            val n = data.size
            if (n == 1) return listOf(Offset(w, yOf(data[0], bottom, range, h)))
            return data.mapIndexed { i, v ->
                Offset(w * i / (n - 1).toFloat(), yOf(v, bottom, range, h))
            }
        }

        fun buildPath(pts: List<Offset>, smoothed: Boolean): Path {
            val path = Path()
            if (pts.isEmpty()) return path
            path.moveTo(pts[0].x, pts[0].y)
            if (pts.size == 1) return path
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val cur = pts[i]
                if (smoothed) {
                    val midX = (prev.x + cur.x) / 2f
                    path.cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                } else {
                    path.lineTo(cur.x, cur.y)
                }
            }
            return path
        }

        val pts = pointsOf(values)
        val linePath = buildPath(pts, smooth)

        if (fill && pts.size > 1) {
            val fillPath = Path()
            fillPath.addPath(linePath)
            fillPath.lineTo(pts.last().x, h)
            fillPath.lineTo(pts.first().x, h)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0.0f)),
                    startY = 0f,
                    endY = h,
                ),
            )
        }

        if (secondaryValues != null && secondaryValues.isNotEmpty()) {
            val secPts = pointsOf(secondaryValues)
            drawPath(
                path = buildPath(secPts, smooth),
                color = secondaryColor,
                style = Stroke(
                    width = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())),
                ),
            )
        }

        drawPath(
            path = linePath,
            color = color,
            style = Stroke(
                width = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // Head marker — the "now" sample.
        val head = pts.last()
        drawCircle(color = color.copy(alpha = 0.20f), radius = 7.dp.toPx() * progress.coerceAtLeast(0.05f), center = head)
        drawCircle(color = color, radius = 3.2.dp.toPx(), center = head)
        drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 1.3.dp.toPx(), center = head)
    }
}

/**
 * Throughput sparkline that scrolls continuously. Whenever a new sample lands in
 * [values] the whole trace glides one slot to the left over [stepMillis] while the
 * fresh sample enters from the right edge, so live network graphs flow instead of
 * jumping once per sample. [stepMillis] should match the producer cadence
 * (250 ms for the 4 Hz network ticker).
 */
@Composable
fun ScrollingSparkline(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
    window: Int = 64,
    stepMillis: Int = 250,
    fill: Boolean = true,
) {
    val target = remember(values, window) { values.takeLast(window).toList() }
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val shift = remember { Animatable(1f) }

    LaunchedEffect(target) {
        if (target == to) return@LaunchedEffect
        from = to
        to = target
        shift.snapTo(0f)
        shift.animateTo(1f, tween(durationMillis = stepMillis, easing = LinearEasing))
    }

    // Auto-scale over the data currently on screen; animate so a new peak zooms smoothly.
    val scaleTarget = remember(to, from) {
        val peak = maxOf(to.maxOrNull() ?: 0f, from.maxOrNull() ?: 0f)
        (peak * 1.25f).coerceAtLeast(1f)
    }
    val scale by animateFloatAsState(
        targetValue = scaleTarget,
        animationSpec = tween(durationMillis = 280, easing = LinearEasing),
        label = "sparkScale",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val padX = 5.dp.toPx()
        val padTop = 5.dp.toPx()
        val padBottom = 3.dp.toPx()
        val plotW = (w - padX * 2f).coerceAtLeast(1f)
        val plotH = (h - padTop - padBottom).coerceAtLeast(1f)
        val bottom = padTop + plotH
        fun yAt(v: Float): Float = padTop + (1f - (v / scale).coerceIn(0f, 1f)) * plotH

        if (to.isEmpty()) {
            drawLine(
                color = color.copy(alpha = 0.30f),
                start = Offset(padX, bottom),
                end = Offset(w - padX, bottom),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            return@Canvas
        }

        // Slide only when the window is full and exactly one new sample was appended.
        val p = shift.value
        val slide = to.size == window && from.size == window && from.drop(1) == to.dropLast(1)
        val pts: List<Offset> = if (slide) {
            val step = plotW / (window - 1).toFloat()
            val n = window + 1
            ArrayList<Offset>(n).apply {
                for (k in 0 until n) {
                    val v = if (k < window) from[k] else to.last()
                    add(Offset(padX + (k - p) * step, yAt(v)))
                }
            }
        } else if (to.size == 1) {
            listOf(Offset(padX + plotW, yAt(to[0])))
        } else {
            to.mapIndexed { i, v -> Offset(padX + plotW * i / (to.size - 1).toFloat(), yAt(v)) }
        }

        val line = Path()
        line.moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) line.lineTo(pts[i].x, pts[i].y)

        if (fill && pts.size > 1) {
            val fillPath = Path()
            fillPath.addPath(line)
            fillPath.lineTo(pts.last().x, bottom)
            fillPath.lineTo(pts.first().x, bottom)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.32f), color.copy(alpha = 0f)),
                    startY = padTop,
                    endY = h,
                ),
            )
        }

        // Soft glow under a crisp stroke.
        drawPath(
            path = line,
            color = color.copy(alpha = 0.16f),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
            path = line,
            color = color,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Head marker — the newest sample, sliding in from the right edge.
        val head = pts.last()
        drawCircle(color = color.copy(alpha = 0.20f), radius = 7.dp.toPx(), center = head)
        drawCircle(color = color, radius = 3.2.dp.toPx(), center = head)
        drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 1.3.dp.toPx(), center = head)
    }
}

private fun DrawScope.yOf(value: Float, bottom: Float, range: Float, h: Float): Float {
    val pad = 4.dp.toPx()
    val usable = (h - pad * 2f).coerceAtLeast(1f)
    val norm = ((value - bottom) / range).coerceIn(0f, 1f)
    return pad + (1f - norm) * usable
}

/** Thin rounded progress bar. */
@Composable
fun UsageBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "usageBar",
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val r = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = trackColor, cornerRadius = r)
        if (animated > 0.004f) {
            val w = (size.width * animated).coerceAtLeast(size.height)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(color.copy(alpha = 0.62f), color),
                    startX = 0f,
                    endX = w,
                ),
                size = Size(w.coerceAtMost(size.width), size.height),
                cornerRadius = r,
            )
        }
    }
}

/** Multi-segment bar with hairline gaps (used for memory: used / cached / free). */
@Composable
fun SegmentedBar(
    segments: List<Pair<Float, Color>>,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    gap: Dp = 2.5.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
) {
    val animated by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(850, easing = FastOutSlowInEasing),
        label = "segmentedBar",
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val r = CornerRadius(h / 2f, h / 2f)
        drawRoundRect(color = trackColor, cornerRadius = r)

        val total = segments.sumOf { it.first.toDouble() }.toFloat()
        if (total <= 0f) return@Canvas

        val clip = Path().apply {
            addRoundRect(RoundRect(Rect(0f, 0f, w, h), r))
        }
        clipPath(clip) {
            val g = gap.toPx()
            var x = 0f
            for ((index, seg) in segments.withIndex()) {
                val frac = seg.first / total
                val segWidth = w * frac * animated
                if (index == segments.lastIndex) {
                    drawRect(color = seg.second, topLeft = Offset(x, 0f), size = Size(segWidth, h))
                } else if (segWidth > g) {
                    drawRect(
                        color = seg.second,
                        topLeft = Offset(x, 0f),
                        size = Size(segWidth - g, h),
                    )
                }
                x += segWidth
            }
        }
    }
}

/** Tiny vertical bar histogram used as a decorative activity strip. */
@Composable
fun MiniBars(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
    maxValue: Float = 100f,
) {
    Canvas(modifier = modifier) {
        val n = values.size
        if (n == 0) return@Canvas
        val gap = 2.dp.toPx()
        val barW = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
        values.forEachIndexed { i, v ->
            val frac = (v / maxValue).coerceIn(0.06f, 1f)
            val barH = size.height * frac
            val x = i * (barW + gap)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(color, color.copy(alpha = 0.35f)),
                    startY = size.height - barH,
                    endY = size.height,
                ),
                topLeft = Offset(x, size.height - barH),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

/** Fixed-height spacer helper for lazy lists. */
val SparkGap: Dp = Space.md
