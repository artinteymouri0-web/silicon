package dev.artin.silicon.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.artin.silicon.MonitorUiState
import dev.artin.silicon.StressUiState
import dev.artin.silicon.core.Fmt
import dev.artin.silicon.core.ShareExport
import dev.artin.silicon.core.SocBrand
import dev.artin.silicon.core.SocProfile
import dev.artin.silicon.data.BatteryInfo
import dev.artin.silicon.data.CoreTier
import dev.artin.silicon.data.CpuClusterSummary
import dev.artin.silicon.data.DisplayInfo
import dev.artin.silicon.data.GpuRuntime
import dev.artin.silicon.data.HardwareInfo
import dev.artin.silicon.data.MemoryStats
import dev.artin.silicon.data.StorageInfo
import dev.artin.silicon.ui.components.ActionButton
import dev.artin.silicon.ui.components.ButtonTone
import dev.artin.silicon.ui.components.ChipHero
import dev.artin.silicon.ui.components.IconBadge
import dev.artin.silicon.ui.components.InfoRow
import dev.artin.silicon.ui.components.LegendItem
import dev.artin.silicon.ui.components.Overline
import dev.artin.silicon.ui.components.DataPoint
import dev.artin.silicon.ui.components.DataStrip
import dev.artin.silicon.ui.components.SectionHeader
import dev.artin.silicon.ui.components.Panel
import dev.artin.silicon.ui.components.Pill
import dev.artin.silicon.ui.components.ShimmerBox
import dev.artin.silicon.ui.components.StressLabDialog
import dev.artin.silicon.ui.components.UsageBar
import dev.artin.silicon.ui.components.chipPalette
import dev.artin.silicon.ui.icons.SiIcons
import dev.artin.silicon.ui.theme.DataText
import dev.artin.silicon.ui.theme.Metric
import dev.artin.silicon.ui.theme.Space
import dev.artin.silicon.ui.theme.isDarkUi
import dev.artin.silicon.ui.theme.loadColor
import dev.artin.silicon.ui.theme.tempColor
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HardwareScreen(
    state: MonitorUiState,
    onReplayTour: () -> Unit,
    modifier: Modifier = Modifier,
    stress: StressUiState = StressUiState(),
    onStartStress: (Int) -> Unit = {},
    onStopStress: () -> Unit = {},
    onResetStress: (Int) -> Unit = {},
    onOpenWidgetPreview: () -> Unit = {},
    onMessage: (String) -> Unit = {},
) {
    val hw = state.hardware
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    var showStressLab by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = Space.xs,
            bottom = Space.dockClearance + Space.xxl + navBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        item(key = "header") {
            HardwareHeader(
                hardware = hw,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = Space.gutter)
                    .padding(top = Space.sm),
            )
        }
        if (hw == null) {
            item(key = "heroSkeleton") {
                Panel(
                    modifier = Modifier
                        .padding(horizontal = Space.gutter)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(Space.lg),
                ) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        shape = RoundedCornerShape(22.dp),
                    )
                    Spacer(Modifier.height(Space.md))
                    ShimmerBox(Modifier.fillMaxWidth(0.55f).height(18.dp))
                }
            }
            item(key = "specSkeleton") {
                Panel(
                    modifier = Modifier
                        .padding(horizontal = Space.gutter)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(Space.lg),
                ) {
                    ShimmerBox(Modifier.fillMaxWidth(0.35f).height(13.dp))
                    Spacer(Modifier.height(Space.md))
                    ShimmerBox(Modifier.fillMaxWidth().height(120.dp))
                }
            }
        } else {
            item(key = "chip") {
                ChipHeroCard(
                    hardware = hw,
                    cpuLoad = state.telemetry?.cpu?.totalPercent ?: 0f,
                    peakTemp = state.telemetry?.temperatures?.peakC
                        ?: state.telemetry?.battery?.temperatureC,
                    throttled = state.thermalInsights.throttled,
                    modifier = Modifier.padding(horizontal = Space.gutter),
                )
            }
            item(key = "quick") {
                QuickStatsRow(
                    hardware = hw,
                    modifier = Modifier.padding(horizontal = Space.gutter),
                )
            }
            item(key = "lab") {
                StabilityLabCard(
                    stress = stress,
                    onOpen = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showStressLab = true
                    },
                    modifier = Modifier.padding(horizontal = Space.gutter),
                )
            }
            item(key = "cpu") {
                ProcessorCard(hardware = hw, modifier = Modifier.padding(horizontal = Space.gutter))
            }
            item(key = "gpu") {
                GraphicsCard(
                    hardware = hw,
                    gpuRuntime = state.telemetry?.gpu,
                    modifier = Modifier.padding(horizontal = Space.gutter),
                )
            }
            item(key = "mem") {
                MemoryStorageCard(
                    hardware = hw,
                    memory = state.telemetry?.memory,
                    storage = state.telemetry?.storage,
                    modifier = Modifier.padding(horizontal = Space.gutter),
                )
            }
            item(key = "display") {
                DisplayCard(display = hw.display, modifier = Modifier.padding(horizontal = Space.gutter))
            }
            item(key = "software") {
                SoftwareCard(hardware = hw, modifier = Modifier.padding(horizontal = Space.gutter))
            }
            item(key = "battery") {
                BatterySpecCard(
                    battery = state.telemetry?.battery,
                    modifier = Modifier.padding(horizontal = Space.gutter),
                )
            }
            item(key = "share") {
                ShareExportCard(
                    onShareCard = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val result = ShareExport.shareSpecCard(context, hw, state.telemetry)
                        onMessage(result.message)
                    },
                    onWidget = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenWidgetPreview()
                    },
                    onReport = { json ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val content = if (json) {
                            ShareExport.buildReportJson(hw, state.telemetry, stress.result)
                        } else {
                            ShareExport.buildReportText(hw, state.telemetry, stress.result)
                        }
                        val result = ShareExport.shareReport(
                            context = context,
                            content = content,
                            fileName = if (json) "silicon-report.json" else "silicon-report.txt",
                            mime = if (json) "application/json" else "text/plain",
                            chooserTitle = "Share Silicon report",
                        )
                        onMessage(result.message)
                    },
                    modifier = Modifier.padding(horizontal = Space.gutter),
                )
            }
            item(key = "footnote") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.xl, vertical = Space.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Specifications are read from Android system APIs, sysfs and /proc on this device. Anything the kernel or OEM hides is shown as — rather than guessed.",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(Space.md))
                    ActionButton(
                        text = "Replay the tour",
                        icon = SiIcons.Sparkles,
                        tone = ButtonTone.GHOST,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onReplayTour()
                        },
                    )
                }
            }
        }
    }

    if (showStressLab) {
        StressLabDialog(
            state = stress,
            onStart = onStartStress,
            onStop = onStopStress,
            onReset = onResetStress,
            onDismiss = { showStressLab = false },
        )
    }

}

@Composable
private fun HardwareHeader(
    hardware: HardwareInfo?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        Overline("Hardware")
        Spacer(Modifier.height(2.dp))
        Text(
            text = "The silicon inside",
            style = MaterialTheme.typography.headlineLarge,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (hardware != null) {
                "${hardware.manufacturer} ${hardware.model} · ${hardware.device}"
            } else {
                "Reading system information…"
            },
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ── Chip hero ────────────────────────────────────────────────────────────────

@Composable
private fun ChipHeroCard(
    hardware: HardwareInfo,
    cpuLoad: Float,
    peakTemp: Float?,
    throttled: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val dark = isDarkUi()
    val soc = hardware.soc
    val palette = chipPalette(soc.brand)
    val load = cpuLoad.coerceIn(0f, 100f)

    Panel(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = Space.sm, bottom = Space.lg, start = Space.sm, end = Space.sm),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(250.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                palette.glow.copy(alpha = if (dark) 0.14f else 0.09f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            ChipHero(
                soc = soc,
                loadPercent = load,
                tempC = peakTemp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        DataStrip(
            modifier = Modifier.padding(horizontal = Space.md),
            points = listOf(
                DataPoint(
                    label = "CPU load",
                    value = "${load.roundToInt()}",
                    unit = "%",
                    valueColor = loadColor(load),
                ),
                DataPoint(
                    label = "Thermal",
                    value = peakTemp?.let { Fmt.tempC(it, 1) } ?: "—",
                    valueColor = peakTemp?.let { tempColor(it) } ?: scheme.onSurfaceVariant,
                ),
                DataPoint(
                    label = "State",
                    value = if (throttled) "Throttled" else "Nominal",
                    valueColor = if (throttled) m.danger else m.success,
                ),
            ),
        )
        Spacer(Modifier.height(Space.md))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = soc.marketingName,
                style = MaterialTheme.typography.headlineMedium,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Space.xs))
            val meta = buildList {
                soc.nodeNm?.let { add("$it nm") }
                soc.year?.let { add(it.toString()) }
                add(soc.socModel)
            }.joinToString("  ·  ")
            Text(
                text = "${soc.vendor}  ·  $meta",
                style = DataText.tiny,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Space.md))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = SiIcons.Move3d,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Drag to tilt · glow tracks live load and heat",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (!soc.known) {
                Spacer(Modifier.height(Space.sm))
                Text(
                    text = "Not in Silicon's curated SoC database yet — raw identifiers are shown above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}


@Composable
private fun StabilityLabCard(
    stress: StressUiState,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val result = stress.result
    Panel(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Space.lg),
    ) {
        SectionHeader(
            title = "Stability lab",
            meta = when {
                stress.running -> "Running · ${stress.points.size} samples"
                result != null -> "Last score ${result.sustainedPercent}%"
                else -> "Idle"
            },
            metaColor = if (stress.running) Metric.colors.danger else scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            text = if (result != null) {
                "${result.verdict} · ${result.sustainedPercent}% sustained clock"
            } else {
                "Saturate every core and watch clocks, heat and throttling."
            },
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.md))
        ActionButton(
            text = if (result != null || stress.running) "Open stability lab" else "Open stress test",
            icon = SiIcons.FlaskConical,
            tone = ButtonTone.TONAL,
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ShareExportCard(
    onShareCard: () -> Unit,
    onWidget: () -> Unit,
    onReport: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Panel(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Space.lg),
    ) {
        SectionHeader(title = "Share & export")
        Spacer(Modifier.height(Space.xs))
        Text(
            text = "A rendered spec card, plain-text or JSON report, and the medium home widget.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.md))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            ActionButton(
                text = "Spec card",
                icon = SiIcons.Share2,
                tone = ButtonTone.TONAL,
                onClick = onShareCard,
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                text = "Widget preview",
                icon = SiIcons.LayoutGrid,
                tone = ButtonTone.TONAL,
                onClick = onWidget,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(Space.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            ActionButton(
                text = "Text report",
                icon = SiIcons.Terminal,
                tone = ButtonTone.GHOST,
                onClick = { onReport(false) },
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                text = "JSON report",
                icon = SiIcons.Hash,
                tone = ButtonTone.GHOST,
                onClick = { onReport(true) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QuickStatsRow(
    hardware: HardwareInfo,
    modifier: Modifier = Modifier,
) {
    val (ramValue, ramUnit) = splitBytes(hardware.ramTotalBytes)
    val (storeValue, storeUnit) = splitBytes(hardware.storageTotalBytes)
    Panel(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = Space.lg, vertical = Space.md),
    ) {
        DataStrip(
            points = listOf(
                DataPoint("CPU cores", hardware.cpuCoreCount.toString()),
                DataPoint("Memory", ramValue, unit = ramUnit.ifBlank { null }),
                DataPoint("Storage", storeValue, unit = storeUnit.ifBlank { null }),
            ),
        )
    }
}

// ── Spec cards ───────────────────────────────────────────────────────────────

@Composable
private fun SpecCard(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Panel(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(Space.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(Space.sm))
                trailing()
            }
        }
        Spacer(Modifier.height(Space.md))
        content()
    }
}

@Composable
private fun ProcessorCard(
    hardware: HardwareInfo,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val soc = hardware.soc

    SpecCard(
        title = "Processor",
        subtitle = soc.marketingName,
        modifier = modifier,
        trailing = {
            Text(
                text = "${hardware.cpuCoreCount} cores",
                style = DataText.tiny,
                color = scheme.onSurfaceVariant,
            )
        },
    ) {
        InfoRow("Vendor", soc.vendor)
        InfoRow("Model", soc.socModel)
        InfoRow("Process node", soc.nodeNm?.let { "$it nm" } ?: "Not disclosed")
        if (soc.year != null) InfoRow("Launch year", soc.year.toString())
        InfoRow("Architecture", hardware.abis.joinToString(", ").ifBlank { "—" })
        if (hardware.cpuFeatures.isNotEmpty()) {
            InfoRow(
                label = "ISA extensions",
                value = hardware.cpuFeatures.joinToString(" · ") { it.uppercase(Locale.US) },
            )
        }
        hardware.cpuImplementer?.let { InfoRow("CPU implementer", it) }
        InfoRow("Governors", hardware.governors.joinToString(", ").ifBlank { "—" })

        Spacer(Modifier.height(Space.sm))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Overline("CPU clusters")
            Spacer(Modifier.weight(1f))
            Text(
                text = "max clock",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp),
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Space.sm))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            hardware.clusters.forEach { cluster ->
                ClusterRow(cluster = cluster)
            }
        }
    }
}

@Composable
private fun tierTint(tier: CoreTier): Color = when (tier) {
    CoreTier.PRIME -> Metric.colors.cpu
    CoreTier.PERFORMANCE -> Metric.colors.thermal
    CoreTier.EFFICIENCY -> Metric.colors.storage
    CoreTier.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun ClusterRow(cluster: CpuClusterSummary) {
    val scheme = MaterialTheme.colorScheme
    val tint = tierTint(cluster.tier)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
            Spacer(Modifier.width(Space.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cluster.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = if (cluster.coreIndices.isEmpty()) "—" else cluster.coreIndices.joinToString(" · ") { "c$it" },
                    style = DataText.tiny,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = if (cluster.maxFreqMhz > 0) Fmt.freqLabel(cluster.maxFreqMhz) else "—",
                style = DataText.small,
                color = tint,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(scheme.outlineVariant.copy(alpha = 0.45f)),
        )
    }
}

@Composable
private fun GraphicsCard(
    hardware: HardwareInfo,
    gpuRuntime: GpuRuntime?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val gpuName = hardware.soc.gpuName ?: hardware.gpu.renderer ?: "Graphics processor"

    SpecCard(
        title = "Graphics",
        subtitle = gpuName,
        modifier = modifier,
    ) {
        DataStrip(
            points = listOf(
                DataPoint(
                    label = "Clock",
                    value = gpuRuntime?.freqMhz?.let { Fmt.gigahertzValue(it) } ?: "—",
                    unit = if ((gpuRuntime?.freqMhz ?: 0) > 0) "GHz" else null,
                    valueColor = m.gpu,
                ),
                DataPoint(
                    label = "Load",
                    value = gpuRuntime?.loadPercent?.let { it.roundToInt().toString() } ?: "—",
                    unit = if (gpuRuntime?.loadPercent != null) "%" else null,
                ),
                DataPoint(
                    label = "Max clock",
                    value = gpuRuntime?.maxFreqMhz?.let { Fmt.gigahertzValue(it) } ?: "—",
                    unit = if ((gpuRuntime?.maxFreqMhz ?: 0) > 0) "GHz" else null,
                ),
            ),
        )
        Spacer(Modifier.height(Space.sm))
        InfoRow("GPU", hardware.soc.gpuName ?: "Not identified")
        InfoRow(
            label = "OpenGL renderer",
            value = hardware.gpu.renderer?.takeIf { it.isNotBlank() } ?: "Not readable",
        )
        InfoRow(
            label = "GL vendor",
            value = hardware.gpu.vendor?.takeIf { it.isNotBlank() } ?: "Not readable",
        )
        InfoRow(
            label = "OpenGL ES",
            value = hardware.gpu.glVersion?.takeIf { it.isNotBlank() } ?: "Not readable",
        )
        if (gpuRuntime?.freqMhz == null) {
            Spacer(Modifier.height(Space.sm))
            Text(
                text = "Live GPU clocks appear when the kernel exposes KGSL or devfreq nodes readable by Silicon.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun MemoryStorageCard(
    hardware: HardwareInfo,
    memory: MemoryStats?,
    storage: StorageInfo?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val m = Metric.colors
    val (ramValue, ramUnit) = splitBytes(memory?.totalBytes ?: hardware.ramTotalBytes)
    val (storeValue, storeUnit) = splitBytes(storage?.totalBytes ?: hardware.storageTotalBytes)
    val total = storage?.totalBytes ?: hardware.storageTotalBytes
    val free = storage?.freeBytes ?: 0L
    val used = (total - free).coerceAtLeast(0L)
    val fraction = if (total > 0L) used.toFloat() / total.toFloat() else 0f
    val (availValue, availUnit) = memory?.let { splitBytes(it.availableBytes) } ?: ("—" to "")

    SpecCard(
        title = "Memory & storage",
        subtitle = if (hardware.is64Bit) "64-bit platform" else "32-bit platform",
        modifier = modifier,
    ) {
        DataStrip(
            points = listOf(
                DataPoint("RAM", ramValue, unit = ramUnit.ifBlank { null }),
                DataPoint("Storage", storeValue, unit = storeUnit.ifBlank { null }),
                DataPoint("Available", availValue, unit = availUnit.ifBlank { null }),
            ),
        )
        Spacer(Modifier.height(Space.md))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Overline("Internal storage")
            Spacer(Modifier.weight(1f))
            Text(
                text = if (total > 0L) "${Fmt.bytes(used)} of ${Fmt.bytes(total)}" else "Unavailable",
                style = DataText.tiny,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(Space.sm))
        UsageBar(fraction = fraction, color = m.storage, height = 6.dp)
        Spacer(Modifier.height(Space.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            LegendItem(m.storage, "Used", if (total > 0L) Fmt.bytesShort(used) else "—")
            LegendItem(scheme.onSurface.copy(alpha = 0.18f), "Free", if (total > 0L) Fmt.bytesShort(free) else "—")
        }
        Spacer(Modifier.height(Space.sm))
        InfoRow("RAM installed", Fmt.bytes(hardware.ramTotalBytes))
        InfoRow("Low-RAM device", if (hardware.lowRamDevice) "Yes" else "No")
        InfoRow(
            label = "Memory in use",
            value = memory?.let { "${Fmt.bytes(it.usedBytes)} (${Fmt.percent(it.usedPercent)})" } ?: "—",
        )
    }
}

@Composable
private fun DisplayCard(
    display: DisplayInfo,
    modifier: Modifier = Modifier,
) {
    SpecCard(
        title = "Display",
        subtitle = "${display.widthPx} × ${display.heightPx} px · ${display.densityDpi} dpi",
        modifier = modifier,
    ) {
        InfoRow("Resolution", "${display.widthPx} × ${display.heightPx} px")
        InfoRow("Refresh rate", refreshLabel(display))
        InfoRow("Density", "${display.densityDpi} dpi")
        InfoRow(
            label = "Diagonal (approx.)",
            value = display.physicalInches?.let { String.format(Locale.US, "%.2f in", it) } ?: "—",
        )
        InfoRow(
            label = "HDR",
            value = display.hdrTypes.joinToString(", ").ifBlank { "Not reported" },
        )
        InfoRow(
            label = "Peak luminance",
            value = display.maxLuminanceNits?.let { "${Fmt.trimFloat(it, 0)} nits" } ?: "Not reported",
        )
    }
}

private fun refreshLabel(display: DisplayInfo): String {
    val current = display.refreshRateHz
    val max = display.maxRefreshRateHz
    return when {
        current == null && max == null -> "—"
        current != null && max != null && max > current + 0.5f ->
            "${Fmt.trimFloat(current, 0)} Hz · up to ${Fmt.trimFloat(max, 0)} Hz"
        current != null -> "${Fmt.trimFloat(current, 0)} Hz"
        else -> "up to ${Fmt.trimFloat(max ?: 0f, 0)} Hz"
    }
}

@Composable
private fun SoftwareCard(
    hardware: HardwareInfo,
    modifier: Modifier = Modifier,
) {
    val platform = listOf(hardware.board, hardware.hardware)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" · ")
    SpecCard(
        title = "Software",
        subtitle = "Android ${hardware.androidRelease} · API ${hardware.sdkInt}",
        modifier = modifier,
    ) {
        InfoRow("Android", "${hardware.androidRelease} · API ${hardware.sdkInt}")
        InfoRow("Build", hardware.buildId.ifBlank { "—" })
        InfoRow("Security patch", hardware.securityPatch.ifBlank { "—" })
        InfoRow("Kernel", hardware.kernelVersion)
        InfoRow("ABIs", hardware.abis.joinToString(", ").ifBlank { "—" })
        InfoRow("Platform", platform.ifBlank { "—" })
        InfoRow("Device", "${hardware.manufacturer} ${hardware.model} (${hardware.device})")
        InfoRow("Fingerprint", hardware.buildFingerprint.ifBlank { "—" })
    }
}

@Composable
private fun BatterySpecCard(
    battery: BatteryInfo?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    SpecCard(
        title = "Battery & power",
        subtitle = battery?.let { "${it.technology} · ${it.health}" } ?: "Waiting for battery telemetry",
        modifier = modifier,
    ) {
        if (battery == null) {
            Text(
                text = "Battery details will appear with the first live reading.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        } else {
            InfoRow("Charge", "${battery.levelPercent}% · ${battery.status}")
            InfoRow("Technology", battery.technology)
            InfoRow("Health", battery.health)
            InfoRow("Temperature", Fmt.tempC(battery.temperatureC, 1))
            InfoRow("Voltage", Fmt.volts(battery.voltageV))
            InfoRow("Power", Fmt.watts(battery.powerW))
            InfoRow(
                label = "Charge counter",
                value = battery.chargeCounterMah?.let { "$it mAh" } ?: "—",
            )
            InfoRow("Plug", battery.plugType)
        }
    }
}

/** "7.3 GB" → ("7.3", "GB"). Falls back gracefully for em-dash values. */
private fun splitBytes(bytes: Long): Pair<String, String> {
    if (bytes <= 0L) return "—" to ""
    val text = Fmt.bytesShort(bytes)
    val idx = text.lastIndexOf(' ')
    return if (idx <= 0) text to "" else text.substring(0, idx) to text.substring(idx + 1)
}
