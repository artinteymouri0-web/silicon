package dev.artin.silicon.data

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import androidx.annotation.RequiresApi
import dev.artin.silicon.core.SocDatabase
import java.io.File
import kotlin.math.sqrt

/** Collects static hardware facts once per process. Call from an IO dispatcher. */
internal class HardwareCollector(private val context: Context) {

    @Suppress("DEPRECATION")
    fun collect(gpu: GpuReader): HardwareInfo {
        val gpuStatic = gpu.staticInfo()
        val hardware = Build.HARDWARE.orEmpty()
        val board = Build.BOARD.orEmpty()
        val socModel = readSocModel()
        val socManufacturer = readSocManufacturer()
        val soc = SocDatabase.resolve(
            socModelRaw = socModel.ifBlank { hardware },
            hardware = hardware,
            board = board,
            glRenderer = gpuStatic.renderer,
        )

        val cpuInfo = readCpuInfo()
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val clusters = buildClusters(coreCount)
        val governors = (0 until coreCount).mapNotNull { i ->
            SysFs.readText("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_governor")
        }.distinct()

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val display = readDisplay()
        val storageTotal = StorageReader.totalBytes().let { if (it > 0) it else 0L }

        return HardwareInfo(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            board = board,
            hardware = hardware,
            socModel = socModel.ifBlank { "—" },
            socManufacturer = socManufacturer.ifBlank { "—" },
            soc = soc,
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            buildId = Build.ID.orEmpty(),
            securityPatch = Build.VERSION.SECURITY_PATCH.orEmpty(),
            kernelVersion = System.getProperty("os.version").orEmpty().ifBlank { "—" },
            abis = Build.SUPPORTED_ABIS?.toList().orEmpty(),
            is64Bit = Build.SUPPORTED_64_BIT_ABIS?.isNotEmpty() == true,
            lowRamDevice = am?.isLowRamDevice == true,
            cpuCoreCount = coreCount,
            clusters = clusters,
            governors = governors,
            cpuFeatures = cpuInfo.features,
            cpuImplementer = cpuInfo.implementer,
            gpu = gpuStatic,
            display = display,
            ramTotalBytes = readRamTotal(),
            storageTotalBytes = storageTotal,
            buildFingerprint = Build.FINGERPRINT.orEmpty(),
        )
    }

    private fun readSocModel(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val model = Build.SOC_MODEL
            if (!model.isNullOrBlank()) return model
        }
        return SystemProps.get("ro.soc.model") ?: SystemProps.get("ro.board.platform") ?: ""
    }

    private fun readSocManufacturer(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val maker = Build.SOC_MANUFACTURER
            if (!maker.isNullOrBlank()) return maker
        }
        return SystemProps.get("ro.soc.manufacturer") ?: ""
    }

    private fun readRamTotal(): Long {
        val kb = MemoryReader.parseMeminfo(runCatching { File("/proc/meminfo").readText() }.getOrDefault(""))["MemTotal"]
        if (kb != null && kb > 0) return kb * 1024L
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        return info.totalMem
    }

    private fun buildClusters(coreCount: Int): List<CpuClusterSummary> {
        val maxByCore = (0 until coreCount).map { i ->
            (SysFs.readLong("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq") ?: 0L).let { khz ->
                if (khz > 0) ((khz + 500) / 1000).toInt() else 0
            }
        }
        val groups = maxByCore.filter { it > 0 }.distinct().sortedDescending()
        if (groups.isEmpty()) {
            return listOf(CpuClusterSummary("Cores", CoreTier.UNKNOWN, (0 until coreCount).toList(), 0))
        }
        return groups.mapIndexed { groupIndex, freq ->
            val tier = when {
                groups.size == 1 -> CoreTier.PERFORMANCE
                groups.size == 2 -> if (groupIndex == 0) CoreTier.PERFORMANCE else CoreTier.EFFICIENCY
                groupIndex == 0 -> CoreTier.PRIME
                groupIndex == groups.lastIndex -> CoreTier.EFFICIENCY
                else -> CoreTier.PERFORMANCE
            }
            val label = when (tier) {
                CoreTier.PRIME -> "Prime"
                CoreTier.PERFORMANCE -> "Performance"
                CoreTier.EFFICIENCY -> "Efficiency"
                CoreTier.UNKNOWN -> "Cores"
            }
            CpuClusterSummary(
                label = label,
                tier = tier,
                coreIndices = maxByCore.indices.filter { maxByCore[it] == freq },
                maxFreqMhz = freq,
            )
        }
    }

    private data class CpuInfoSummary(val features: List<String>, val implementer: String?)

    private fun readCpuInfo(): CpuInfoSummary {
        val text = runCatching { File("/proc/cpuinfo").readText() }.getOrDefault("")
        var features: List<String> = emptyList()
        var implementer: String? = null
        val highlight = listOf("aes", "sha1", "sha2", "sha3", "sha512", "crc32", "sve2", "sve", "sme", "i8mm", "bf16", "fhm", "atomics", "asimddp", "asimd")
        for (line in text.lineSequence()) {
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val key = line.substring(0, idx).trim().lowercase()
            val value = line.substring(idx + 1).trim()
            if (key == "features" && features.isEmpty()) {
                val tokens = value.split(Regex("\\s+")).map { it.lowercase() }.toSet()
                features = highlight.filter { it in tokens }.take(8)
            } else if (key == "cpu implementer" && implementer == null) {
                implementer = when (value.lowercase()) {
                    "0x41" -> "ARM"
                    "0x51" -> "Qualcomm"
                    "0x53" -> "Samsung"
                    "0x48" -> "HiSilicon"
                    else -> value
                }
            }
        }
        return CpuInfoSummary(features, implementer)
    }

    private fun readDisplay(): DisplayInfo {
        val dm = context.resources.displayMetrics
        var width = dm.widthPixels
        var height = dm.heightPixels
        val dmManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dmManager?.getDisplay(Display.DEFAULT_DISPLAY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            readWindowBounds()?.let { (w, h) ->
                width = maxOf(width, w)
                height = maxOf(height, h)
            }
        }
        val mode = display?.mode
        val refresh = mode?.refreshRate
        val maxRefresh = display?.supportedModes?.maxOfOrNull { it.refreshRate }
        var hdrTypes: List<String> = emptyList()
        var luminance: Float? = null
        if (display != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val hdr = display.hdrCapabilities
            if (hdr != null) {
                hdrTypes = readHdrTypes(hdr)
                luminance = hdr.desiredMaxLuminance.takeIf { it > 0f }
            }
        }
        val density = dm.densityDpi
        val inches = if (density > 0) {
            sqrt((width.toDouble() * width + height.toDouble() * height)) / density
        } else 0.0
        return DisplayInfo(
            widthPx = width,
            heightPx = height,
            densityDpi = density,
            physicalInches = if (inches > 1.0) inches.toFloat() else null,
            refreshRateHz = refresh,
            maxRefreshRateHz = maxRefresh,
            hdrTypes = hdrTypes,
            maxLuminanceNits = luminance,
        )
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun readWindowBounds(): Pair<Int, Int>? {
        return runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
            val bounds = wm.maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        }.getOrNull()
    }

    private fun readHdrTypes(hdr: Display.HdrCapabilities): List<String> {
        val out = ArrayList<String>()
        for (type in hdr.supportedHdrTypes) {
            when (type) {
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> out += "Dolby Vision"
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> out += "HDR10"
                Display.HdrCapabilities.HDR_TYPE_HLG -> out += "HLG"
                4 -> out += "HDR10+" // HDR_TYPE_HDR10_PLUS (API 29)
            }
        }
        return out
    }
}

/** Reads Android system properties via the hidden SystemProperties class, safely. */
internal object SystemProps {
    private val clazz: Class<*>? = runCatching { Class.forName("android.os.SystemProperties") }.getOrNull()
    private val getMethod = runCatching { clazz?.getMethod("get", String::class.java, String::class.java) }.getOrNull()

    fun get(key: String): String? = runCatching {
        getMethod?.invoke(null, key, "") as? String
    }.getOrNull()?.takeIf { it.isNotBlank() }
}
