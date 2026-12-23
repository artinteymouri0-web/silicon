package dev.artin.silicon.data

import dev.artin.silicon.core.SocProfile

enum class CoreTier(val label: String) { PRIME("Prime"), PERFORMANCE("Performance"), EFFICIENCY("Efficiency"), UNKNOWN("Core") }

data class CoreReading(
    val index: Int,
    val usagePercent: Float,
    val freqMhz: Int,
    val minFreqMhz: Int,
    val maxFreqMhz: Int,
    val online: Boolean,
    val tier: CoreTier,
    val governor: String? = null,
)

data class CpuReading(
    val totalPercent: Float,
    val cores: List<CoreReading>,
    val avgFreqMhz: Int,
    val loadAvg: Float?,
    val supported: Boolean,
)

data class MemoryStats(
    val totalBytes: Long,
    val usedBytes: Long,
    val availableBytes: Long,
    val cachedBytes: Long,
    val freeBytes: Long,
    val swapTotalBytes: Long,
    val swapUsedBytes: Long,
) {
    val usedPercent: Float
        get() = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes * 100f).coerceIn(0f, 100f) else 0f

    val cachedPercent: Float
        get() = if (totalBytes > 0) (cachedBytes.toFloat() / totalBytes * 100f).coerceIn(0f, 100f) else 0f

    val freePercent: Float
        get() = (100f - usedPercent - cachedPercent).coerceAtLeast(0f)
}

enum class ThermalCategory(val label: String) { CPU("CPU"), GPU("GPU"), SKIN("Skin"), BATTERY("Battery"), CHARGER("Charger"), OTHER("Other") }

data class ThermalReading(
    val name: String,
    val type: String,
    val tempC: Float,
    val category: ThermalCategory,
)

data class Temperatures(
    val zones: List<ThermalReading> = emptyList(),
    val cpuC: Float? = null,
    val gpuC: Float? = null,
    val batteryC: Float? = null,
    val skinC: Float? = null,
    val peakC: Float? = null,
) {
    val hasAny: Boolean get() = zones.isNotEmpty()
}

data class BatteryInfo(
    val levelPercent: Int = 0,
    val temperatureC: Float? = null,
    val voltageV: Float = 0f,
    val currentMa: Float = 0f,
    val powerW: Float = 0f,
    val status: String = "Unknown",
    val charging: Boolean = false,
    val plugType: String = "Battery",
    val health: String = "Unknown",
    val technology: String = "—",
    val chargeCounterMah: Int? = null,
)

data class NetworkInfo(
    val transport: String = "Offline",
    val linkSpeedMbps: Int? = null,
    val wifiStandard: String? = null,
    val wifiBand: String? = null,
    val rxBytesPerSec: Float = 0f,
    val txBytesPerSec: Float = 0f,
    val totalRxBytes: Long = 0,
    val totalTxBytes: Long = 0,
    val wifiRssiDbm: Int? = null,
    val wifiSignalLabel: String? = null,
    val ipAddress: String? = null,
)

data class GpuRuntime(
    val freqMhz: Int? = null,
    val maxFreqMhz: Int? = null,
    val loadPercent: Float? = null,
)

data class StorageInfo(
    val totalBytes: Long = 0,
    val freeBytes: Long = 0,
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0)
    val usedPercent: Float get() = if (totalBytes > 0) usedBytes.toFloat() / totalBytes * 100f else 0f
}

data class TelemetrySnapshot(
    val timeMs: Long,
    val cpu: CpuReading,
    val memory: MemoryStats,
    val temperatures: Temperatures,
    val battery: BatteryInfo,
    val network: NetworkInfo,
    val gpu: GpuRuntime,
    val storage: StorageInfo,
    val uptimeSeconds: Long,
)

data class History(
    val cpu: List<Float> = emptyList(),
    val memory: List<Float> = emptyList(),
    val temp: List<Float> = emptyList(),
    val netRx: List<Float> = emptyList(),
    val netTx: List<Float> = emptyList(),
) {
    fun push(snapshot: TelemetrySnapshot, cap: Int = 72): History = History(
        cpu = (cpu + snapshot.cpu.totalPercent).takeLast(cap),
        memory = (memory + snapshot.memory.usedPercent).takeLast(cap),
        temp = (temp + (snapshot.temperatures.peakC ?: snapshot.battery.temperatureC ?: 0f)).takeLast(cap),
        netRx = (netRx + snapshot.network.rxBytesPerSec).takeLast(cap),
        netTx = (netTx + snapshot.network.txBytesPerSec).takeLast(cap),
    )
}

// ── Static hardware ─────────────────────────────────────────────────────────

data class CpuClusterSummary(
    val label: String,
    val tier: CoreTier,
    val coreIndices: List<Int>,
    val maxFreqMhz: Int,
)

data class GpuStaticInfo(
    val renderer: String? = null,
    val vendor: String? = null,
    val glVersion: String? = null,
    val modelName: String? = null,
)

data class DisplayInfo(
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val densityDpi: Int = 0,
    val physicalInches: Float? = null,
    val refreshRateHz: Float? = null,
    val maxRefreshRateHz: Float? = null,
    val hdrTypes: List<String> = emptyList(),
    val maxLuminanceNits: Float? = null,
)

data class HardwareInfo(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val device: String,
    val board: String,
    val hardware: String,
    val socModel: String,
    val socManufacturer: String,
    val soc: SocProfile,
    val androidRelease: String,
    val sdkInt: Int,
    val buildId: String,
    val securityPatch: String,
    val kernelVersion: String,
    val abis: List<String>,
    val is64Bit: Boolean,
    val lowRamDevice: Boolean,
    val cpuCoreCount: Int,
    val clusters: List<CpuClusterSummary>,
    val governors: List<String>,
    val cpuFeatures: List<String>,
    val cpuImplementer: String?,
    val gpu: GpuStaticInfo,
    val display: DisplayInfo,
    val ramTotalBytes: Long,
    val storageTotalBytes: Long,
    val buildFingerprint: String,
)
