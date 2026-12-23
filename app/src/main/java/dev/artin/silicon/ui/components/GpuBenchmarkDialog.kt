package dev.artin.silicon.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.artin.silicon.GpuBenchmarkUiState
import dev.artin.silicon.data.GpuBenchmarkMath
import dev.artin.silicon.data.GpuCrashEstimate
import dev.artin.silicon.data.GpuTierResult
import dev.artin.silicon.data.vertexLabel
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.DataText
import dev.artin.silicon.ui.theme.Metric
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.ui.theme.SpaceGrotesk
import java.util.Locale

/**
 * GPU vertex benchmark dialog: streams live FPS while rendering growing meshes,
 * then shows the measured tiers alongside the conservative crash-threshold
 * estimate and the dangerous tiers Silicon deliberately skipped.
 */
@Composable
fun GpuBenchmarkDialog(
    state: GpuBenchmarkUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val haptics = LocalHapticFeedback.current
    val measured = state.results.filter { !it.skipped && it.fps != null }
    val peakFps = measured.maxOfOrNull { it.fps ?: 0f } ?: 0f
    val safeCeiling = measured.maxOfOrNull { it.vertices }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Overline("GPU benchmark", color = m.gpu)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Vertex render test",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = scheme.onSurface,
                        )
                    }
                    IconActionButton(
                        icon = SiIcons.X,
                        contentDescription = "Close GPU benchmark",
                        onClick = { if (!state.running) onDismiss() },
                        size = 40.dp,
                        iconSize = 16.dp,
                        tint = if (state.running) scheme.onSurfaceVariant.copy(alpha = 0.35f) else scheme.onSurfaceVariant,
                        enabled = !state.running,
                    )
                }
                Spacer(Modifier.height(Space.sm))
                Text(
                    text = "Silicon uploads a rotating mesh to the GPU and measures delivered frames with glFinish across increasing vertex counts. After four quick probes it estimates the likely crash threshold from frame-time scaling and device memory, then skips that tier instead of risking a driver reset.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Space.md))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(if (state.running) m.gpu else m.warning, RoundedCornerShape(2.dp)),
                    )
                    Spacer(Modifier.width(Space.sm))
                    Text(
                        text = if (state.running) {
                            "Rendering on GPU · ${state.phase}"
                        } else {
                            "This pushes the GPU and warms the phone. Tiers predicted to crash are listed as skipped and never submitted."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(Space.md))

                if (state.running) {
                    UsageBar(
                        fraction = (state.progress ?: 0f).coerceIn(0f, 1f),
                        color = m.gpu,
                        height = 8.dp,
                    )
                    Spacer(Modifier.height(Space.md))
                    TileBox(modifier = Modifier.fillMaxWidth(), tint = m.gpu) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Column(modifier = Modifier.weight(1f)) {
                                Overline("Live render")
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (state.currentVertices > 0) {
                                        "${vertexLabel(state.currentVertices)} vertices"
                                    } else {
                                        "Preparing…"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = SpaceGrotesk,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = state.phase,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            Spacer(Modifier.width(Space.sm))
                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = state.currentFps?.let { formatFps(it) } ?: "—",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = SpaceGrotesk,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 32.sp,
                                            lineHeight = 34.sp,
                                        ),
                                        color = m.gpu,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = " FPS",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(Space.md))
                }

                state.estimate?.let { estimate ->
                    EstimateCard(
                        estimate = estimate,
                        safeCeiling = safeCeiling,
                        skippedCount = state.skippedVertices.size,
                    )
                    Spacer(Modifier.height(Space.md))
                }

                if (state.results.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Overline("Tier results")
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${measured.size} measured · ${state.skippedVertices.size} skipped",
                            style = DataText.tiny,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(Space.sm))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.75f), RoundedCornerShape(14.dp)),
                    ) {
                        state.results.forEachIndexed { index, item ->
                            GpuResultRow(
                                item = item,
                                peakFps = peakFps,
                                showDivider = index < state.results.lastIndex,
                            )
                        }
                    }
                    Spacer(Modifier.height(Space.md))
                }

                state.renderer?.takeIf { it.isNotBlank() }?.let { renderer ->
                    Text(
                        text = "Renderer · $renderer",
                        style = DataText.tiny,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.xs))
                }

                state.notes.forEach { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                        color = m.warning,
                    )
                    Spacer(Modifier.height(Space.xs))
                }

                state.error?.let { error ->
                    Spacer(Modifier.height(Space.sm))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                        color = scheme.error,
                    )
                    Spacer(Modifier.height(Space.sm))
                }

                if (!state.running && state.results.isEmpty() && state.estimate == null && state.error == null) {
                    TileBox(modifier = Modifier.fillMaxWidth()) {
                        Overline("Planned ladder")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = GpuBenchmarkMath.LADDER.joinToString(" · ") { vertexLabel(it) },
                            style = DataText.small,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "The first ${GpuBenchmarkMath.PROBE_COUNT} tiers are cheap probes. Later tiers run only when they stay below the estimated crash ceiling.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(Space.md))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    if (state.running) {
                        ActionButton(
                            text = "Stop benchmark",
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
                            text = if (state.finished || state.results.isNotEmpty()) "Run again" else "Run benchmark",
                            icon = SiIcons.Play,
                            tone = ButtonTone.PRIMARY,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStart()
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
                    text = "FPS is measured off-screen at 512×512 with glFinish so queued frames are not counted as delivered; geometry creation and upload are excluded. The crash estimate is a conservative extrapolation, not a guarantee of where a driver would fail.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun EstimateCard(
    estimate: GpuCrashEstimate,
    safeCeiling: Int?,
    skippedCount: Int,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.34f))
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            .padding(Space.md),
    ) {
        Overline("Estimated crash threshold")
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "~${vertexLabel(estimate.estimatedVertices)}",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                ),
                color = m.warning,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "vertices",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        val cause = when (estimate.limitingFactor) {
            "frame time" -> "Projected frame time approaches the 750 ms safety ceiling."
            "frame time and memory" -> "Projected frame time and vertex memory both reach the safety limit together."
            else -> "Vertex buffers would exceed the safe memory budget."
        }
        Text(
            text = "$cause Estimated from the initial probe frame times and the phone's available memory. Silicon stopped below this range and skipped $skippedCount tier${if (skippedCount == 1) "" else "s"} instead of submitting them to the GPU.",
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.sm))
        DataStrip(
            points = listOf(
                DataPoint("Safe ceiling", safeCeiling?.let { vertexLabel(it) } ?: "—"),
                DataPoint("Skipped tiers", skippedCount.toString()),
                DataPoint(
                    "Limit source",
                    when (estimate.limitingFactor) {
                        "frame time" -> "Frame"
                        "frame time and memory" -> "Both"
                        else -> "Memory"
                    },
                ),
            ),
        )
    }
}

@Composable
private fun GpuResultRow(
    item: GpuTierResult,
    peakFps: Float,
    showDivider: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val failed = !item.skipped && item.fps == null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.md, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.width(62.dp)) {
            Text(
                text = vertexLabel(item.vertices),
                style = DataText.small.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = "vertices",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(Space.sm))
        Column(modifier = Modifier.weight(1f)) {
            if (item.skipped || failed) {
                Text(
                    text = if (item.skipped) "Skipped" else "Failed",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                    color = if (item.skipped) m.warning else m.danger,
                )
                item.note?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                val fps = item.fps ?: 0f
                val fraction = if (peakFps > 0f) (fps / peakFps).coerceIn(0.03f, 1f) else 0.03f
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(scheme.outlineVariant.copy(alpha = 0.4f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(m.gpu),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${formatFps(fps)} FPS",
                        style = DataText.small.copy(fontWeight = FontWeight.SemiBold),
                        color = m.gpu,
                        maxLines = 1,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = item.frameTimeMs?.let { "${formatMs(it)} ms" } ?: "—",
                        style = DataText.tiny,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                item.note?.let { note ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
                        color = m.warning,
                    )
                }
            }
        }
    }
    if (showDivider) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.md)
                .height(1.dp)
                .background(scheme.outlineVariant.copy(alpha = 0.45f)),
        )
    }
}

private fun formatFps(fps: Float): String =
    if (fps >= 100f) String.format(Locale.US, "%.0f", fps)
    else String.format(Locale.US, "%.1f", fps)

private fun formatMs(ms: Float): String =
    if (ms >= 100f) String.format(Locale.US, "%.0f", ms)
    else String.format(Locale.US, "%.1f", ms)
