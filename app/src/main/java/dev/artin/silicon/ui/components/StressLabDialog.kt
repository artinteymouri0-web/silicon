package dev.artin.silicon.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.artin.silicon.StressUiState
import dev.artin.silicon.core.Fmt
import dev.artin.silicon.data.StressPoint
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.DataText
import dev.artin.silicon.ui.theme.Metric
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.ui.theme.SpaceGrotesk
import dev.artin.silicon.ui.theme.isDarkUi
import kotlin.math.max
import kotlin.math.roundToInt

private val durationChoices = listOf(
    30 to "30s",
    60 to "1 min",
    120 to "2 min",
    180 to "3 min",
)

/**
 * Stability lab: saturates every core for 30 seconds to 3 minutes while charting
 * real load, clocks and thermals, then scores how much of the peak clock held up.
 */
@Composable
fun StressLabDialog(
    state: StressUiState,
    onStart: (Int) -> Unit,
    onStop: () -> Unit,
    onReset: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val haptics = LocalHapticFeedback.current
    var selectedDuration by remember { mutableStateOf(state.durationSec.coerceIn(30, 180)) }
    val current = state.points.lastOrNull()
    val elapsed = current?.tSec ?: 0f
    val remaining = (state.durationSec - elapsed).coerceAtLeast(0f).roundToInt()

    Dialog(
        onDismissRequest = { if (!state.running) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Panel(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentPadding = PaddingValues(Space.lg),
            ) {
                // Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(icon = SiIcons.FlaskConical, tint = m.thermal, size = 42.dp, iconSize = 20.dp)
                    Spacer(Modifier.width(Space.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Overline("Stability lab", color = m.thermal)
                        Text(
                            text = "Stress test",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = scheme.onSurface,
                        )
                    }
                    IconActionButton(
                        icon = SiIcons.X,
                        contentDescription = "Close stress test",
                        onClick = { if (!state.running) onDismiss() },
                        size = 40.dp,
                        iconSize = 16.dp,
                        tint = if (state.running) scheme.onSurfaceVariant.copy(alpha = 0.35f) else scheme.onSurfaceVariant,
                        enabled = !state.running,
                    )
                }
                Spacer(Modifier.height(Space.sm))
                Text(
                    text = "Every online core is driven at full tilt while Silicon samples load, clocks and temperature twice a second. The score shows how much of the peak clock the chip can sustain before thermal limits step in.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.md))

                // Warning / running status
                val warnTint = if (state.running) m.thermal else m.warning
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(warnTint.copy(alpha = 0.08f))
                        .border(1.dp, warnTint.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                        .padding(horizontal = Space.md, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (state.running) SiIcons.Flame else SiIcons.TriangleAlert,
                        contentDescription = null,
                        tint = warnTint,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(Space.sm))
                    Text(
                        text = if (state.running) {
                            "Running · ${remaining}s left · phone will warm up"
                        } else {
                            "This heats the phone and may throttle it. Keep it ventilated and stop any time."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(Space.md))

                // Duration chips
                if (!state.running) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        durationChoices.forEach { (seconds, label) ->
                            val selected = seconds == selectedDuration
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.7f))
                                    .border(
                                        1.dp,
                                        if (selected) Color.Transparent else scheme.outline.copy(alpha = 0.5f),
                                        RoundedCornerShape(50),
                                    )
                                    .clickable(role = Role.RadioButton) {
                                        selectedDuration = seconds
                                        if (!state.running) onReset(seconds)
                                    }
                                    .padding(horizontal = 18.dp, vertical = 11.dp),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                    ),
                                    color = if (selected) scheme.onPrimary else scheme.onSurface,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(Space.md))
                }

                // Progress
                if (state.running) {
                    val progress = (elapsed / state.durationSec.coerceAtLeast(1)).coerceIn(0f, 1f)
                    UsageBar(fraction = progress, color = m.thermal, height = 8.dp)
                    Spacer(Modifier.height(Space.md))
                }

                // Live samples + charts
                if (state.points.isNotEmpty()) {
                    val loadValues = state.points.map { it.loadPercent }
                    val freqValues = state.points.map { it.avgFreqMhz.toFloat().takeIf { f -> f > 0f } }
                    val tempValues = state.points.map { it.tempC }
                    val maxFreqObserved = max(
                        state.points.maxOfOrNull { it.maxFreqMhz } ?: 0,
                        state.points.maxOfOrNull { it.avgFreqMhz } ?: 0,
                        1,
                    ).toFloat()
                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        StressChart(
                            title = "CPU load",
                            trailing = current?.let { Fmt.percent(it.loadPercent, 0) } ?: "—",
                            values = loadValues,
                            tint = m.cpu,
                            yMin = 0f,
                            yMax = 100f,
                        )
                        StressChart(
                            title = "Average clock",
                            trailing = current?.let { Fmt.freqLabel(it.avgFreqMhz) } ?: "—",
                            values = freqValues,
                            tint = m.gpu,
                            yMin = 0f,
                            yMax = maxFreqObserved,
                        )
                        StressChart(
                            title = "Peak temperature",
                            trailing = current?.tempC?.let { Fmt.tempC(it, 1) } ?: "—",
                            values = tempValues,
                            tint = m.thermal,
                            yMin = 30f,
                            yMax = 80f,
                        )
                    }
                    Spacer(Modifier.height(Space.md))
                }

                // Result
                val result = state.result
                if (result != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.65f))
                            .border(1.dp, scheme.outline.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                            .padding(Space.md),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Overline("Sustained score", color = m.thermal)
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = result.sustainedPercent.toString(),
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = SpaceGrotesk,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 46.sp,
                                            lineHeight = 48.sp,
                                        ),
                                        color = scheme.onSurface,
                                    )
                                    Text(
                                        text = "%",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = scheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                                    )
                                }
                                Text(
                                    text = result.verdict,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = m.thermal,
                                )
                            }
                            IconBadge(
                                icon = when {
                                    result.sustainedPercent >= 76 -> SiIcons.ShieldCheck
                                    result.sustainedPercent >= 62 -> SiIcons.Gauge
                                    else -> SiIcons.Flame
                                },
                                tint = when {
                                    result.sustainedPercent >= 76 -> m.success
                                    result.sustainedPercent >= 62 -> m.warning
                                    else -> m.danger
                                },
                                size = 46.dp,
                                iconSize = 22.dp,
                            )
                        }
                        Spacer(Modifier.height(Space.sm))
                        Text(
                            text = result.detail,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(Space.md))
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            StatTile(
                                label = "Peak clock",
                                value = Fmt.freqLabel(result.peakFreqMhz),
                                icon = SiIcons.Zap,
                                tint = m.cpu,
                                modifier = Modifier.weight(1f),
                            )
                            StatTile(
                                label = "Sustained",
                                value = Fmt.freqLabel(result.sustainedFreqMhz),
                                icon = SiIcons.Gauge,
                                tint = m.gpu,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(Space.sm))
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            StatTile(
                                label = "Avg load",
                                value = Fmt.percent(result.avgLoadPercent, 1),
                                icon = SiIcons.Cpu,
                                tint = m.cpu,
                                modifier = Modifier.weight(1f),
                            )
                            StatTile(
                                label = "Peak temp",
                                value = result.peakTempC?.let { Fmt.trimFloat(it, 1) } ?: "—",
                                unit = if (result.peakTempC != null) "°C" else null,
                                icon = SiIcons.Thermometer,
                                tint = m.thermal,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        result.tempRiseC?.let { rise ->
                            Spacer(Modifier.height(Space.sm))
                            Text(
                                text = "Temperature rose ${String.format(java.util.Locale.US, "%.1f°C", rise)} over ${result.durationSec}s · ${result.samples.size} samples",
                                style = DataText.tiny,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(Space.md))
                }

                if (state.error != null) {
                    Spacer(Modifier.height(Space.sm))
                    Text(
                        text = state.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error,
                    )
                    Spacer(Modifier.height(Space.sm))
                }

                // Actions
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    if (state.running) {
                        ActionButton(
                            text = "Stop test",
                            icon = SiIcons.CircleStop,
                            tone = ButtonTone.DANGER,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStop()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        ActionButton(
                            text = if (result != null) "Run again" else "Start test",
                            icon = SiIcons.Play,
                            tone = ButtonTone.PRIMARY,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStart(selectedDuration)
                            },
                            modifier = Modifier.weight(1.3f),
                        )
                        ActionButton(
                            text = "Close",
                            tone = ButtonTone.TONAL,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(Space.sm))
                Text(
                    text = "Clocks are averaged across online cores and sampled from cpufreq sysfs. Some kernels hide thermal zones or frequency scaling — rows fill in only with real readings.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun StressChart(
    title: String,
    trailing: String,
    values: List<Float?>,
    tint: Color,
    yMin: Float,
    yMax: Float,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = isDarkUi()
    val present = values.filterNotNull()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.5f))
            .border(1.dp, scheme.outline.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(horizontal = Space.md, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = trailing,
                style = DataText.tiny.copy(fontWeight = FontWeight.SemiBold),
                color = tint,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .semantics {
                    contentDescription = "$title chart, ${present.size} samples, latest $trailing"
                },
        ) {
            if (present.size < 2) {
                Text(
                    text = if (values.isEmpty()) "Waiting for samples…" else "Collecting samples…",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val grid = Color.White.copy(alpha = if (dark) 0.07f else 0.08f)
                    if (!dark) {
                        // On light cards use the outline colour instead of white.
                    }
                    val gridColor = if (dark) grid else scheme.outline.copy(alpha = 0.22f)
                    for (i in 0..2) {
                        val y = h * i / 2f
                        drawLine(color = gridColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1.dp.toPx())
                    }
                    val range = (yMax - yMin).coerceAtLeast(1f)
                    fun pointAt(index: Int, value: Float): Offset {
                        val x = if (values.size <= 1) w else w * index / (values.size - 1).toFloat()
                        val norm = ((value - yMin) / range).coerceIn(0f, 1f)
                        return Offset(x, h - norm * h)
                    }
                    val line = Path()
                    val fill = Path()
                    var started = false
                    var firstX = 0f
                    var lastX = 0f
                    var lastY = h
                    values.forEachIndexed { index, raw ->
                        val v = raw ?: return@forEachIndexed
                        val p = pointAt(index, v)
                        if (!started) {
                            started = true
                            firstX = p.x
                            line.moveTo(p.x, p.y)
                            fill.moveTo(p.x, h)
                            fill.lineTo(p.x, p.y)
                        } else {
                            line.lineTo(p.x, p.y)
                            fill.lineTo(p.x, p.y)
                        }
                        lastX = p.x
                        lastY = p.y
                    }
                    if (started) {
                        fill.lineTo(lastX, h)
                        fill.close()
                        drawPath(
                            path = fill,
                            brush = Brush.verticalGradient(
                                colors = listOf(tint.copy(alpha = 0.28f), tint.copy(alpha = 0.0f)),
                                startY = 0f,
                                endY = h,
                            ),
                        )
                        drawPath(
                            path = line,
                            color = tint,
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        drawCircle(color = tint, radius = 3.dp.toPx(), center = Offset(lastX, lastY))
                    }
                }
            }
        }
    }
}
