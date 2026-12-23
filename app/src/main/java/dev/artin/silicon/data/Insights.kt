package dev.artin.silicon.data

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Battery drain/charge estimate. Prefers measured level deltas over time and falls
 * back to the fuel-gauge current when a trend isn't available yet (for example
 * immediately after launch).
 */
data class BatteryInsights(
    val percentPerHour: Float? = null,
    val minutesRemaining: Int? = null,
    val minutesToFull: Int? = null,
    val estimated: Boolean = false,
)

internal class BatteryRateTracker {
    private data class Sample(val timeMs: Long, val level: Int, val charging: Boolean)

    private val samples = ArrayDeque<Sample>()
    private var lastRate: Float? = null
    private var lastRateAtMs: Long = 0L

    fun observe(battery: BatteryInfo, timeMs: Long = System.currentTimeMillis()): BatteryInsights {
        val last = samples.lastOrNull()
        if (last == null || last.level != battery.levelPercent || last.charging != battery.charging) {
            samples.addLast(Sample(timeMs, battery.levelPercent, battery.charging))
            while (samples.size > 2 && (timeMs - samples.first().timeMs > 20 * 60_000L || samples.size > 240)) {
                samples.removeFirst()
            }
        }
        val first = samples.firstOrNull()

        // 1. Measured trend over at least 20 seconds.
        var measured: Float? = null
        if (first != null) {
            val dtHours = (timeMs - first.timeMs) / 3_600_000f
            val dLevel = (battery.levelPercent - first.level).toFloat()
            if (dtHours >= 20f / 3600f && (abs(dLevel) >= 1f || dtHours >= 10f / 60f)) {
                measured = (dLevel / dtHours).takeIf { abs(it) >= 0.15f }
            }
        }

        // 2. Fuel-gauge fallback: current (mA) relative to remaining charge counter (mAh).
        var fallback: Float? = null
        val counter = battery.chargeCounterMah
        if (counter != null && counter > 0 && abs(battery.currentMa) >= 25f) {
            val magnitude = abs(battery.currentMa)
            fallback = (if (battery.charging) magnitude else -magnitude) / counter * 100f
        }

        val rate = measured ?: fallback
        if (rate != null) {
            lastRate = rate
            lastRateAtMs = timeMs
        }
        // Keep the most recent estimate alive briefly so the UI doesn't flicker.
        val stableRate = rate ?: run {
            fallback
        }

        val minutesRemaining = if (!battery.charging && stableRate != null && stableRate < -0.2f) {
            ((battery.levelPercent / -stableRate) * 60f).roundToInt().coerceIn(1, 7 * 24 * 60)
        } else null
        val minutesToFull = if (battery.charging && stableRate != null && stableRate > 0.2f) {
            (((100 - battery.levelPercent) / stableRate) * 60f).roundToInt().coerceIn(1, 48 * 60)
        } else null

        return BatteryInsights(
            percentPerHour = stableRate,
            minutesRemaining = minutesRemaining,
            minutesToFull = minutesToFull,
            estimated = measured == null && fallback != null,
        )
    }
}

/** Derived thermal state shown next to the live sensors. */
data class ThermalInsights(
    val throttled: Boolean = false,
    val freqCapRatio: Float? = null,
    val level: String = "Cool",
    val peakC: Float? = null,
) {
    val levelLabel: String get() = level
}

internal fun computeThermalInsights(cpu: CpuReading, temperatures: Temperatures): ThermalInsights {
    val peak = temperatures.peakC
        ?: temperatures.cpuC
        ?: listOfNotNull(temperatures.gpuC, temperatures.batteryC, temperatures.skinC).maxOrNull()

    val active = cpu.cores.filter { it.online && it.maxFreqMhz > 0 && it.freqMhz > 0 }
    val topCore = active.maxByOrNull { it.maxFreqMhz }
    val ratio = topCore?.let {
        (it.freqMhz.toFloat() / it.maxFreqMhz.toFloat()).coerceIn(0f, 1f)
    }
    // When /proc/stat is hidden the load reading is unknown, not zero; a low clock
    // ratio at a warm temperature is still meaningful evidence of capping.
    val loadHighOrUnknown = !cpu.supported || cpu.totalPercent >= 15f
    val throttled = ratio != null && peak != null &&
        ratio < 0.86f && peak >= 42f && loadHighOrUnknown
    val level = when {
        peak == null -> "Unknown"
        peak >= 55f -> "Critical"
        peak >= 48f -> "Hot"
        peak >= 42f -> "Warm"
        else -> "Cool"
    }
    return ThermalInsights(
        throttled = throttled,
        freqCapRatio = ratio,
        level = level,
        peakC = peak,
    )
}

/** Human-friendly Wi-Fi RSSI label used by the network panel and widget. */
fun wifiRssiLabel(rssiDbm: Int?): String? = when {
    rssiDbm == null -> null
    rssiDbm >= -50 -> "Excellent"
    rssiDbm >= -60 -> "Good"
    rssiDbm >= -70 -> "Fair"
    else -> "Weak"
}
