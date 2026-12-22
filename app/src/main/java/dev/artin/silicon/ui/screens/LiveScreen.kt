package dev.artin.silicon.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.artin.silicon.MonitorUiState
import dev.artin.silicon.NetworkUiState
import dev.artin.silicon.core.Fmt
import dev.artin.silicon.data.BatteryInfo
import dev.artin.silicon.data.BatteryInsights
import dev.artin.silicon.data.CoreReading
import dev.artin.silicon.data.CoreTier
import dev.artin.silicon.data.HardwareInfo
import dev.artin.silicon.data.History
import dev.artin.silicon.data.MemoryStats
import dev.artin.silicon.data.NetworkInfo
import dev.artin.silicon.data.TelemetrySnapshot
import dev.artin.silicon.data.Temperatures
import dev.artin.silicon.data.ThermalInsights
import dev.artin.silicon.ui.components.ActionButton
import dev.artin.silicon.ui.components.ButtonTone
import dev.artin.silicon.ui.components.CardHeader
import dev.artin.silicon.ui.components.IconActionButton
import dev.artin.silicon.ui.components.IconBadge
import dev.artin.silicon.ui.components.InfoRow
import dev.artin.silicon.ui.components.LegendItem
import dev.artin.silicon.ui.components.MetricGauge
import dev.artin.silicon.ui.components.Overline
import dev.artin.silicon.ui.components.Panel
import dev.artin.silicon.ui.components.Pill
import dev.artin.silicon.ui.components.ScrollingSparkline
import dev.artin.silicon.ui.components.SegmentedBar
import dev.artin.silicon.ui.components.ShimmerBox
import dev.artin.silicon.ui.components.Sparkline
import dev.artin.silicon.ui.components.StatTile
import dev.artin.silicon.ui.components.TileBox
import dev.artin.silicon.ui.components.UsageBar
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.DataText
import dev.artin.silicon.ui.theme.Metric
import dev.artin.silicon.ui.theme.MetricPalette
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.ui.theme.batteryColor
import dev.artin.silicon.ui.theme.loadColor
import dev.artin.silicon.ui.theme.tempColor
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun LiveScreen(
    state: MonitorUiState,
    networkState: State<NetworkUiState>,
    onToggleLive: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val snapshot = state.telemetry
    val history = state.history

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Space.gutter,
            end = Space.gutter,
            top = Space.xs,
            bottom = Space.dockClearance + Space.xxl + navBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        item(key = "header") {
            LiveHeader(
                state = state,
                onToggleLive = onToggleLive,
                onOpenSettings = onOpenSettings,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = Space.sm),
            )
        }
        if (snapshot == null) {
            item(key = "heroSkeleton") { HeroSkeleton() }
            item(key = "sk1") { SimpleSkeleton(196.dp) }
            item(key = "sk2") { SimpleSkeleton(168.dp) }
            item(key = "sk3") { SimpleSkeleton(140.dp) }
        } else {
            item(key = "cpu") { CpuHero(state = state, snapshot = snapshot) }
            item(key = "cores") { CoreActivityPanel(snapshot = snapshot, hardware = state.hardware) }
            item(key = "memory") { MemoryPanel(memory = snapshot.memory) }
            item(key = "thermal") {
                ThermalPanel(
                    temperatures = snapshot.temperatures,
                    insights = state.thermalInsights,
                )
            }
            item(key = "battery") {
                BatteryPanel(
                    battery = snapshot.battery,
                    insights = state.batteryInsights,
                )
            }
            item(key = "network") {
                NetworkPanel(
                    networkState = networkState,
                    fallback = snapshot.network,
                    fallbackHistory = history,
                )
            }
            item(key = "footer") { LiveFooter(snapshot) }
        }
    }
}

// ── Header ───────────────────────────────────────────────────────────────────

@Composable
private fun LiveHeader(
    state: MonitorUiState,
    onToggleLive: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val metrics = Metric.colors
    val hw = state.hardware
    val subtitle = if (hw != null) {
        "${hw.manufacturer} ${hw.model} · Android ${hw.androidRelease}"
    } else {
        "Reading device…"
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiveDot(active = state.live)
            Spacer(Modifier.width(Space.sm))
            Overline("Silicon · Live telemetry")
            Spacer(Modifier.weight(1f))
            Pill(
                text = if (state.live) "Live · 1s" else "Paused",
                icon = if (state.live) SiIcons.Activity else SiIcons.Pause,
                tint = if (state.live) metrics.success else metrics.warning,
            )
        }
        Spacer(Modifier.height(Space.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "System pulse",
                    style = MaterialTheme.typography.headlineLarge,
                    color = scheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(Space.sm))
            IconActionButton(
                icon = SiIcons.SlidersHorizontal,
                contentDescription = "Appearance and alerts settings",
                onClick = onOpenSettings,
                tint = scheme.onSurfaceVariant,
                container = scheme.surfaceContainerHigh.copy(alpha = 0.72f),
                borderColor = scheme.outline.copy(alpha = 0.45f),
            )
            Spacer(Modifier.width(Space.sm))
            IconActionButton(
                icon = if (state.live) SiIcons.Pause else SiIcons.Play,
                contentDescription = if (state.live) "Pause live updates" else "Resume live updates",
                onClick = onToggleLive,
                tint = if (state.live) metrics.cpu else metrics.success,
                container = if (state.live) metrics.cpu.copy(alpha = 0.12f) else metrics.success.copy(alpha = 0.12f),
                borderColor = (if (state.live) metrics.cpu else metrics.success).copy(alpha = 0.3f),
            )
        }
    }
}

@Composable
private fun LiveDot(active: Boolean) {
    val transition = rememberInfiniteTransition(label = "liveDot")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Restart),
        label = "liveDotPulse",
    )
    val color = if (active) Metric.colors.success else Metric.colors.warning
    Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        if (active) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        val s = 0.35f + pulse * 0.65f
                        scaleX = s
                        scaleY = s
                        alpha = (1f - pulse) * 0.65f
                    }
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

// ── CPU hero ─────────────────────────────────────────────────────────────────

@Composable
private fun CpuHero(
    state: MonitorUiState,
    snapshot: TelemetrySnapshot,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val cpu = snapshot.cpu
    val history = state.history
    val temp = snapshot.temperatures.cpuC ?: snapshot.temperatures.peakC
    val primary = loadColor(cpu.totalPercent)
    val bright = lerp(primary, Color.White, 0.36f)
    val cores = cpu.cores
    val avgLoad = if (history.cpu.isNotEmpty()) history.cpu.average().toFloat() else cpu.totalPercent

    Panel(contentPadding = PaddingValues(Space.lg)) {
        CardHeader(
            title = "Processor",
            trailing = {
                Pill(
                    text = if (cores.isEmpty()) "CPU" else "${cores.size} cores",
                    icon = SiIcons.Cpu,
                    tint = m.cpu,
                )
            },
        )
        Spacer(Modifier.height(Space.sm))

        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val gaugeSize = (maxWidth - 128.dp).coerceIn(172.dp, 262.dp)
            val flankWidth = ((maxWidth - gaugeSize) / 2f).coerceAtLeast(52.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlankStat(
                    modifier = Modifier.width(flankWidth),
                    icon = SiIcons.Thermometer,
                    tint = tempColor(temp),
                    value = if (temp != null) Fmt.tempShort(temp, 1) else "—",
                    label = "Temp",
                )
                MetricGauge(
                    percent = cpu.totalPercent,
                    color = primary,
                    bright = bright,
                    modifier = Modifier.size(gaugeSize),
                    strokeWidth = 11.dp,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Overline("CPU load", color = scheme.onSurfaceVariant.copy(alpha = 0.85f))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = cpu.totalPercent.roundToInt().toString(),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = if (gaugeSize < 205.dp) 38.sp else 46.sp,
                                    lineHeight = if (gaugeSize < 205.dp) 42.sp else 50.sp,
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = "%",
                                style = MaterialTheme.typography.titleLarge,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 1.dp, bottom = if (gaugeSize < 205.dp) 4.dp else 6.dp),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = cpu.loadAvg?.let { String.format(Locale.US, "load avg %.2f", it) }
                                ?: (if (cores.isNotEmpty()) "${cores.size} cores" else "—"),
                            style = DataText.tiny,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                FlankStat(
                    modifier = Modifier.width(flankWidth),
                    icon = SiIcons.Gauge,
                    tint = primary,
                    value = Fmt.gigahertzValue(cpu.avgFreqMhz),
                    label = "Avg GHz",
                )
            }
        }

        Spacer(Modifier.height(Space.md))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Overline("Utilisation · 60s window")
            Spacer(Modifier.weight(1f))
            Text(
                text = "avg ${Fmt.percent(avgLoad)}",
                style = DataText.tiny,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Space.sm))
        Sparkline(
            values = history.cpu,
            color = m.cpu,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            maxValue = 100f,
            minValue = 0f,
        )
    }
}

@Composable
private fun FlankStat(
    icon: ImageVector,
    tint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon = icon, tint = tint, size = 34.dp, iconSize = 16.dp)
        Spacer(Modifier.height(7.dp))
        Text(
            text = value,
            style = DataText.small.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

// ── Cores ────────────────────────────────────────────────────────────────────

@Composable
private fun CoreActivityPanel(
    snapshot: TelemetrySnapshot,
    hardware: HardwareInfo?,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val cores = snapshot.cpu.cores
    val topFreq = (cores.maxOfOrNull { it.maxFreqMhz } ?: 0).let { cur ->
        if (cur > 0) cur else hardware?.clusters?.maxOfOrNull { it.maxFreqMhz } ?: 0
    }
    var selectedCore by remember { mutableStateOf<CoreReading?>(null) }

    Panel(contentPadding = PaddingValues(Space.lg)) {
        CardHeader(
            title = "Core activity",
            trailing = {
                Text(
                    text = if (topFreq > 0) "up to ${Fmt.freqLabel(topFreq)}" else "${cores.size} cores",
                    style = DataText.tiny,
                    color = scheme.onSurfaceVariant,
                )
            },
        )
        Spacer(Modifier.height(Space.md))
        if (cores.isEmpty()) {
            Text(
                text = "Core statistics aren't exposed on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        } else {
            val groups = listOf(
                Triple(CoreTier.PRIME, "Prime", m.cpu),
                Triple(CoreTier.PERFORMANCE, "Performance", m.thermal),
                Triple(CoreTier.EFFICIENCY, "Efficiency", m.storage),
                Triple(CoreTier.UNKNOWN, "Cores", scheme.onSurfaceVariant),
            ).mapNotNull { (tier, label, tint) ->
                val members = cores.filter { it.tier == tier }
                if (members.isEmpty()) null else ClusterGroup(label, tint, members)
            }
            Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                groups.forEach { group ->
                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(group.tint),
                            )
                            Spacer(Modifier.width(6.dp))
                            Overline(group.label, color = group.tint)
                            Spacer(Modifier.weight(1f))
                            val maxFreq = group.members.maxOfOrNull { it.maxFreqMhz } ?: 0
                            Text(
                                text = "${group.members.size} core${if (group.members.size > 1) "s" else ""}" +
                                    if (maxFreq > 0) " · ${Fmt.freqLabel(maxFreq)}" else "",
                                style = DataText.tiny,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        group.members.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                row.forEach { core ->
                                    CoreTile(
                                        core = core,
                                        selected = selectedCore?.index == core.index,
                                        onClick = { selectedCore = core },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(Space.sm))
            Text(
                text = "Tap a core to inspect its clock range and governor.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }
    }

    selectedCore?.let { core ->
        CoreDetailDialog(core = core, onDismiss = { selectedCore = null })
    }
}

private data class ClusterGroup(
    val label: String,
    val tint: Color,
    val members: List<CoreReading>,
)

@Composable
private fun CoreTile(
    core: CoreReading,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val tierColor = when (core.tier) {
        CoreTier.PRIME -> m.cpu
        CoreTier.PERFORMANCE -> m.thermal
        CoreTier.EFFICIENCY -> m.storage
        CoreTier.UNKNOWN -> scheme.onSurfaceVariant
    }
    val offline = !core.online
    val usageColor = if (offline) scheme.onSurfaceVariant.copy(alpha = 0.6f) else loadColor(core.usagePercent)
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(scheme.surfaceContainerHigh.copy(alpha = if (selected) 0.9f else 0.62f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) tierColor.copy(alpha = 0.75f) else scheme.outlineVariant.copy(alpha = 0.9f),
                shape = shape,
            )
            .semantics { role = Role.Button }
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (offline) scheme.onSurfaceVariant.copy(alpha = 0.4f) else tierColor),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "c${core.index}",
                style = DataText.tiny,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (offline) "off" else "${core.usagePercent.roundToInt()}%",
                style = DataText.tiny.copy(fontWeight = FontWeight.SemiBold),
                color = usageColor,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(7.dp))
        UsageBar(
            fraction = if (offline) 0f else core.usagePercent / 100f,
            color = usageColor,
            height = 5.dp,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = if (offline) "—" else "${Fmt.freqShort(core.freqMhz)}Hz",
            style = DataText.tiny.copy(fontSize = 10.5.sp),
            color = scheme.onSurface.copy(alpha = 0.82f),
            maxLines = 1,
        )
    }
}

@Composable
private fun CoreDetailDialog(
    core: CoreReading,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val tierLabel = when (core.tier) {
        CoreTier.PRIME -> "Prime core"
        CoreTier.PERFORMANCE -> "Performance core"
        CoreTier.EFFICIENCY -> "Efficiency core"
        CoreTier.UNKNOWN -> "CPU core"
    }
    val tint = when (core.tier) {
        CoreTier.PRIME -> m.cpu
        CoreTier.PERFORMANCE -> m.thermal
        CoreTier.EFFICIENCY -> m.storage
        CoreTier.UNKNOWN -> scheme.onSurfaceVariant
    }
    val span = (core.maxFreqMhz - core.minFreqMhz).coerceAtLeast(1)
    val position = ((core.freqMhz - core.minFreqMhz).toFloat() / span).coerceIn(0f, 1f)
    Dialog(onDismissRequest = onDismiss) {
        Panel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(Space.lg),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon = SiIcons.Cpu, tint = tint, size = 40.dp, iconSize = 19.dp)
                Spacer(Modifier.width(Space.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Core ${core.index}",
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                    )
                    Overline(tierLabel, color = tint)
                }
                IconActionButton(
                    icon = SiIcons.X,
                    contentDescription = "Close core details",
                    onClick = onDismiss,
                    size = 40.dp,
                    iconSize = 16.dp,
                    tint = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Space.md))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (core.online) Fmt.freqLabel(core.freqMhz) else "Offline",
                    style = DataText.large,
                    color = if (core.online) scheme.onSurface else scheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Pill(
                    text = if (core.online) "${core.usagePercent.roundToInt()}% load" else "Core offline",
                    tint = if (core.online) loadColor(core.usagePercent) else scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Space.sm))
            UsageBar(
                fraction = if (core.online) core.usagePercent / 100f else 0f,
                color = if (core.online) loadColor(core.usagePercent) else scheme.onSurfaceVariant,
                height = 8.dp,
            )
            Spacer(Modifier.height(Space.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Min", style = DataText.tiny, color = scheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("Current", style = DataText.tiny, color = scheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("Max", style = DataText.tiny, color = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(3.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(Fmt.freqLabel(core.minFreqMhz), style = DataText.small, color = scheme.onSurface)
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.25f + 0.75f * position)),
                )
                Spacer(Modifier.weight(1f))
                Text(Fmt.freqLabel(core.maxFreqMhz), style = DataText.small, color = scheme.onSurface)
            }
            Spacer(Modifier.height(Space.md))
            InfoRow("Current clock", if (core.freqMhz > 0) Fmt.freqLabel(core.freqMhz) else "—")
            InfoRow("Clock range", "${Fmt.freqLabel(core.minFreqMhz)} – ${Fmt.freqLabel(core.maxFreqMhz)}")
            InfoRow("Governor", core.governor ?: "Not readable")
            InfoRow("State", if (core.online) "Online" else "Offline")
            Spacer(Modifier.height(Space.md))
            ActionButton(
                text = "Done",
                onClick = onDismiss,
                tone = ButtonTone.TONAL,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ── Memory ───────────────────────────────────────────────────────────────────

@Composable
private fun MemoryPanel(memory: MemoryStats) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val freeColor = scheme.onSurface.copy(alpha = 0.16f)

    Panel(contentPadding = PaddingValues(Space.lg)) {
        CardHeader(
            title = "Memory",
            trailing = {
                Pill(
                    text = "${Fmt.percent(memory.usedPercent)} used",
                    tint = m.ram,
                )
            },
        )
        Spacer(Modifier.height(Space.sm))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = Fmt.bytesShort(memory.usedBytes),
                style = MaterialTheme.typography.displaySmall,
                color = scheme.onSurface,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "of ${Fmt.bytes(memory.totalBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 5.dp),
            )
        }
        Spacer(Modifier.height(Space.md))
        SegmentedBar(
            segments = listOf(
                memory.usedPercent to m.ram,
                memory.cachedPercent to m.ramSoft,
                memory.freePercent to freeColor,
            ),
            height = 14.dp,
        )
        Spacer(Modifier.height(Space.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            LegendItem(m.ram, "Used", Fmt.bytesShort(memory.usedBytes))
            LegendItem(m.ramSoft, "Cached", Fmt.bytesShort(memory.cachedBytes))
            LegendItem(freeColor, "Free", Fmt.bytesShort(memory.freeBytes))
        }
        Spacer(Modifier.height(Space.md))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            StatTile(
                label = "Available",
                value = Fmt.bytesShort(memory.availableBytes),
                icon = SiIcons.CircleCheck,
                tint = m.ram,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Swap used",
                value = if (memory.swapTotalBytes > 0) Fmt.bytesShort(memory.swapUsedBytes) else "—",
                icon = SiIcons.Layers,
                tint = m.ramSoft,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// ── Thermals ─────────────────────────────────────────────────────────────────

@Composable
private fun ThermalPanel(
    temperatures: Temperatures,
    insights: ThermalInsights,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val peak = temperatures.peakC ?: insights.peakC
    val tiles = listOf(
        ThermalSensor("CPU", SiIcons.Cpu, temperatures.cpuC),
        ThermalSensor("GPU", SiIcons.Zap, temperatures.gpuC),
        ThermalSensor("Battery", SiIcons.Thermometer, temperatures.batteryC),
        ThermalSensor("Skin", SiIcons.Flame, temperatures.skinC),
    )

    Panel(contentPadding = PaddingValues(Space.lg)) {
        CardHeader(
            title = "Thermal",
            trailing = {
                Pill(
                    text = if (peak != null) "Peak ${Fmt.tempC(peak, 1)}" else "No sensors",
                    icon = SiIcons.Flame,
                    tint = tempColor(peak),
                )
            },
        )
        if (peak != null) {
            Spacer(Modifier.height(Space.md))
            val statusTint = if (insights.throttled) {
                m.danger
            } else {
                when (insights.level) {
                    "Critical", "Hot" -> m.danger
                    "Warm" -> m.warning
                    else -> m.success
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(statusTint.copy(alpha = 0.09f))
                    .border(1.dp, statusTint.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
                    .padding(horizontal = Space.md, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (insights.throttled) SiIcons.TriangleAlert else SiIcons.Thermometer,
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(Space.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (insights.throttled) "Thermal throttling likely" else "Thermal state · ${insights.level}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                    )
                    val ratio = insights.freqCapRatio
                    Text(
                        text = if (insights.throttled && ratio != null) {
                            "Top core at ${(ratio * 100f).roundToInt()}% of peak clock under load"
                        } else {
                            "No frequency capping detected"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(Space.md))
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    row.forEach { sensor -> ThermalTile(sensor = sensor, modifier = Modifier.weight(1f)) }
                }
            }
        }
        if (tiles.any { it.tempC == null }) {
            Spacer(Modifier.height(Space.sm))
            Text(
                text = "A dash means the kernel does not expose that sensor to apps.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }
        if (temperatures.zones.size > 4) {
            Spacer(Modifier.height(Space.md))
            Overline("All exposed zones")
            Spacer(Modifier.height(Space.sm))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                temperatures.zones.forEach { zone ->
                    val tint = tempColor(zone.tempC)
                    Pill(
                        text = "${cleanZoneName(zone.type)} · ${Fmt.tempShort(zone.tempC, 0)}",
                        tint = tint,
                        container = tint.copy(alpha = 0.11f),
                        borderColor = tint.copy(alpha = 0.2f),
                    )
                }
            }
        }
    }
}

private data class ThermalSensor(val label: String, val icon: ImageVector, val tempC: Float?)

@Composable
private fun ThermalTile(
    sensor: ThermalSensor,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tint = tempColor(sensor.tempC)
    TileBox(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = sensor.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = sensor.label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    letterSpacing = 1.1.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = Fmt.tempC(sensor.tempC, 1),
            style = DataText.medium,
            color = if (sensor.tempC != null) scheme.onSurface else scheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(8.dp))
        UsageBar(
            fraction = ((sensor.tempC ?: 0f) / 72f).coerceIn(0f, 1f),
            color = tint,
            height = 4.dp,
        )
    }
}

private fun cleanZoneName(type: String): String {
    val cleaned = type
        .removePrefix("thermal_zone")
        .trim()
        .take(16)
    return if (cleaned.isBlank()) "zone" else cleaned
}

// ── Battery ──────────────────────────────────────────────────────────────────

@Composable
private fun BatteryPanel(
    battery: BatteryInfo,
    insights: BatteryInsights,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val levelColor = if (battery.charging) m.success else batteryColor(battery.levelPercent)
    val temp = battery.temperatureC

    Panel(contentPadding = PaddingValues(Space.lg)) {
        CardHeader(
            title = "Battery",
            trailing = {
                Pill(
                    text = battery.status,
                    icon = if (battery.charging) SiIcons.Zap else SiIcons.BatteryMedium,
                    tint = if (battery.charging) m.success else m.battery,
                )
            },
        )
        Spacer(Modifier.height(Space.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = battery.levelPercent.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp, lineHeight = 56.sp),
                    color = levelColor,
                    maxLines = 1,
                )
                Text(
                    text = "%",
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Fmt.watts(battery.powerW),
                    style = DataText.medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (battery.charging) "Charging · ${battery.plugType}" else "On battery",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(Space.sm))
        UsageBar(
            fraction = battery.levelPercent / 100f,
            color = levelColor,
            height = 8.dp,
        )
        Spacer(Modifier.height(Space.md))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            StatTile(
                label = "Power draw",
                value = signedCompact(battery.powerW, 2),
                unit = "W",
                icon = SiIcons.Zap,
                tint = m.battery,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = "Temperature",
                value = if (temp != null) Fmt.trimFloat(temp, 1) else "—",
                unit = if (temp != null) "°C" else null,
                icon = SiIcons.Thermometer,
                tint = tempColor(temp),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(Space.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            StatTile(
                label = if (battery.charging) "Charge rate" else "Drain rate",
                value = Fmt.percentPerHour(insights.percentPerHour),
                icon = SiIcons.Activity,
                tint = m.battery,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = if (battery.charging) "Time to full" else "Time left",
                value = Fmt.durationMinutes(
                    if (battery.charging) insights.minutesToFull else insights.minutesRemaining,
                ),
                icon = SiIcons.Clock,
                tint = m.success,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(Space.md))
        Row(modifier = Modifier.fillMaxWidth()) {
            MiniStat(Modifier.weight(1f), "Current", Fmt.milliamps(battery.currentMa))
            MiniStat(Modifier.weight(1f), "Voltage", Fmt.volts(battery.voltageV))
            MiniStat(Modifier.weight(1f), "Chemistry", battery.technology, maxLines = 1)
        }
        Spacer(Modifier.height(Space.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Health · ${battery.health}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            val counter = battery.chargeCounterMah
            Text(
                text = if (counter != null) "Charge counter · $counter mAh" else battery.plugType,
                style = DataText.tiny,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

private fun signedCompact(value: Float, decimals: Int): String {
    val sign = if (value > 0f) "+" else if (value < 0f) "−" else ""
    return sign + String.format(Locale.US, "%.${decimals}f", abs(value))
}

@Composable
private fun MiniStat(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    maxLines: Int = 1,
) {
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                letterSpacing = 1.1.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = DataText.small,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ── Network ──────────────────────────────────────────────────────────────────

@Composable
private fun NetworkPanel(
    networkState: State<NetworkUiState>,
    fallback: NetworkInfo,
    fallbackHistory: History,
) {
    // Reading the fast state here (rather than in LiveScreen) keeps 4 Hz updates from
    // recomposing the whole Live tab; only this panel follows the high-rate samples.
    val fast = networkState.value
    val network = fast.info ?: fallback
    val rxHistory = fast.rxHistory.ifEmpty { fallbackHistory.netRx }
    val txHistory = fast.txHistory.ifEmpty { fallbackHistory.netTx }
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val transportIcon = when (network.transport) {
        "Wi-Fi" -> SiIcons.Wifi
        "Cellular" -> SiIcons.Activity
        "Ethernet" -> SiIcons.Terminal
        "Offline" -> SiIcons.CircleAlert
        else -> SiIcons.Wifi
    }

    Panel(contentPadding = PaddingValues(Space.lg)) {
        CardHeader(
            title = "Network",
            trailing = {
                Pill(
                    text = network.transport,
                    icon = transportIcon,
                    tint = if (network.transport == "Offline") scheme.onSurfaceVariant else m.netDown,
                )
            },
        )
        Spacer(Modifier.height(Space.md))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
            RateBlock(
                modifier = Modifier.weight(1f),
                label = "Download",
                icon = SiIcons.ArrowDown,
                tint = m.netDown,
                bytesPerSec = network.rxBytesPerSec,
                values = rxHistory,
            )
            RateBlock(
                modifier = Modifier.weight(1f),
                label = "Upload",
                icon = SiIcons.ArrowUp,
                tint = m.netUp,
                bytesPerSec = network.txBytesPerSec,
                values = txHistory,
            )
        }
        val details = buildList {
            network.wifiStandard?.let { add(it) }
            network.wifiBand?.let { add(it) }
            network.linkSpeedMbps?.let { add("$it Mbps link") }
            network.wifiRssiDbm?.let { rssi ->
                add("$rssi dBm · ${network.wifiSignalLabel ?: "signal"}")
            }
        }
        if (details.isNotEmpty()) {
            Spacer(Modifier.height(Space.md))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                details.forEach { detail ->
                    Pill(
                        text = detail,
                        tint = m.netDown,
                        container = m.netDown.copy(alpha = 0.10f),
                    )
                }
            }
        }
        if (network.ipAddress != null) {
            Spacer(Modifier.height(Space.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Wi-Fi IP",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = network.ipAddress,
                    style = DataText.tiny,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(Space.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Since boot",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "↓ ${Fmt.bytes(network.totalRxBytes)}   ↑ ${Fmt.bytes(network.totalTxBytes)}",
                style = DataText.tiny,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RateBlock(
    label: String,
    icon: ImageVector,
    tint: Color,
    bytesPerSec: Float,
    values: List<Float>,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    // Samples arrive every 250 ms; ease the readout across the same span so the
    // number rolls continuously instead of snapping once per sample.
    val animatedRate by animateFloatAsState(
        targetValue = bytesPerSec.coerceAtLeast(0f),
        animationSpec = tween(durationMillis = 250, easing = LinearEasing),
        label = "rateValue",
    )
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon = icon, tint = tint, size = 30.dp, iconSize = 15.dp)
            Spacer(Modifier.width(7.dp))
            Overline(label)
        }
        Spacer(Modifier.height(Space.sm))
        Text(
            text = Fmt.rate(animatedRate),
            style = DataText.medium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(Space.sm))
        ScrollingSparkline(
            values = values,
            color = tint,
            window = 64,
            stepMillis = 250,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp),
        )
    }
}

// ── Footer & skeletons ───────────────────────────────────────────────────────

@Composable
private fun LiveFooter(snapshot: TelemetrySnapshot) {
    Text(
        text = "Updated ${Fmt.clock(snapshot.timeMs)} · uptime ${Fmt.uptime(snapshot.uptimeSeconds)}",
        style = DataText.tiny,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Space.xs),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
private fun HeroSkeleton() {
    Panel(contentPadding = PaddingValues(Space.lg)) {
        ShimmerBox(Modifier.fillMaxWidth(0.35f).height(11.dp))
        Spacer(Modifier.height(Space.lg))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(218.dp),
            contentAlignment = Alignment.Center,
        ) {
            ShimmerBox(Modifier.size(188.dp), RoundedCornerShape(50))
        }
        Spacer(Modifier.height(Space.md))
        ShimmerBox(Modifier.fillMaxWidth().height(52.dp))
    }
}

@Composable
private fun SimpleSkeleton(height: Dp) {
    Panel(contentPadding = PaddingValues(Space.lg)) {
        ShimmerBox(Modifier.fillMaxWidth(0.32f).height(11.dp))
        Spacer(Modifier.height(Space.md))
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(height - 64.dp),
        )
    }
}
