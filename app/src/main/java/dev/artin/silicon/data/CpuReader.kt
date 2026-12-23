package dev.artin.silicon.data

import java.io.File

/**
 * Reads CPU utilisation from /proc/stat, frequencies from cpufreq sysfs and
 * computes deltas between consecutive calls. One instance per repository:
 * the deltas are stateful.
 */
internal class CpuReader {

    private val coreCount: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    private var prevTotal = 0L
    private var prevIdle = 0L
    private val prevCore = HashMap<Int, Pair<Long, Long>>() // index -> (idle, total)

    private val maxFreqKhz = IntArray(coreCount) { i -> readInt("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq") }
    private val minFreqKhz = IntArray(coreCount) { i -> readInt("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_min_freq") }

    private val tierByCore: Array<CoreTier> = run {
        val groups = maxFreqKhz.filter { it > 0 }.distinct().sortedDescending()
        Array(coreCount) { i ->
            val f = maxFreqKhz[i]
            when {
                f <= 0 || groups.isEmpty() -> CoreTier.UNKNOWN
                groups.size == 1 -> CoreTier.PERFORMANCE
                groups.size == 2 -> if (f == groups.first()) CoreTier.PERFORMANCE else CoreTier.EFFICIENCY
                else -> when (f) {
                    groups.first() -> CoreTier.PRIME
                    groups.last() -> CoreTier.EFFICIENCY
                    else -> CoreTier.PERFORMANCE
                }
            }
        }
    }

    fun read(): CpuReading {
        // /proc/stat is hidden from third-party apps on modern Android, so treat
        // utilisation as optional and still collect every readable clock. Returning
        // early here used to hide valid core frequencies behind the 0% gauge.
        val stats = readProcStat()
        val loadSupported = stats != null

        var totalPercent = 0f
        if (stats != null) {
            val (total, idle) = stats.total
            totalPercent = if (prevTotal == 0L) {
                sinceBootPercent(idle, total)
            } else {
                deltaPercent(prevIdle, prevTotal, idle, total)
            }.coerceIn(0f, 100f)
            prevTotal = total
            prevIdle = idle
        }

        val cores = ArrayList<CoreReading>(coreCount)
        for (i in 0 until coreCount) {
            val stat = stats?.cores?.get(i)
            val usage = if (stat == null) 0f else {
                val totalTicks = stat.first
                val idleTicks = stat.second
                val prev = prevCore[i]
                if (prev == null) sinceBootPercent(idleTicks, totalTicks)
                else deltaPercent(prev.first, prev.second, idleTicks, totalTicks)
            }.coerceIn(0f, 100f)
            // Store as (idle, total) so the next delta reads the same order.
            if (stat != null) prevCore[i] = stat.second to stat.first

            val online = isOnline(i)
            val curKhz = if (online) {
                readInt("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq").let {
                    if (it > 0) it else readInt("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_cur_freq")
                }
            } else 0

            val curMhz = khzToMhz(curKhz)
            val maxMhz = khzToMhz(if (maxFreqKhz[i] > 0) maxFreqKhz[i] else curKhz)
            val minMhz = khzToMhz(minFreqKhz[i])
            val governor = runCatching {
                File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_governor").readText().trim()
            }.getOrNull()?.takeIf { it.isNotBlank() }

            cores += CoreReading(
                index = i,
                usagePercent = usage,
                freqMhz = curMhz,
                minFreqMhz = minMhz,
                maxFreqMhz = maxMhz,
                online = online,
                tier = tierByCore[i],
                governor = governor,
            )
        }

        val activeFreqs = cores.filter { it.online && it.freqMhz > 0 }.map { it.freqMhz }
        val avgFreq = if (activeFreqs.isEmpty()) 0 else activeFreqs.average().toInt()

        return CpuReading(
            totalPercent = totalPercent,
            cores = cores,
            avgFreqMhz = avgFreq,
            loadAvg = if (loadSupported) readLoadAvg() else null,
            supported = loadSupported,
        )
    }

    private fun sinceBootPercent(idle: Long, total: Long): Float =
        if (total <= 0) 0f else ((total - idle).toFloat() / total * 100f).coerceIn(0f, 100f)

    private fun deltaPercent(prevIdle: Long, prevTotal: Long, idle: Long, total: Long): Float {
        val dTotal = total - prevTotal
        val dIdle = idle - prevIdle
        if (dTotal <= 0) return 0f
        return ((dTotal - dIdle).toFloat() / dTotal * 100f).coerceIn(0f, 100f)
    }

    private data class ProcStat(val total: Pair<Long, Long>, val cores: Map<Int, Pair<Long, Long>>) // (total, idle)

    private fun readProcStat(): ProcStat? {
        val text = runCatching { File("/proc/stat").readText() }.getOrNull() ?: return null
        var totalPair: Pair<Long, Long>? = null
        val cores = HashMap<Int, Pair<Long, Long>>()
        for (line in text.lineSequence()) {
            if (!line.startsWith("cpu")) continue
            val idx = line.indexOf(' ')
            if (idx <= 0) continue
            val label = line.substring(0, idx)
            val parts = line.substring(idx + 1).trim().split(Regex("\\s+"))
            if (parts.size < 4) continue
            val nums = LongArray(8)
            for (i in 0 until minOf(8, parts.size)) nums[i] = parts[i].toLongOrNull() ?: 0L
            // user nice system idle iowait irq softirq steal [guest guest_nice]
            val idleAll = nums[3] + nums[4]
            val totalAll = nums[0] + nums[1] + nums[2] + nums[3] + nums[4] + nums[5] + nums[6] + nums[7]
            if (label == "cpu") {
                totalPair = totalAll to idleAll
            } else {
                val coreIdx = label.substring(3).toIntOrNull() ?: continue
                cores[coreIdx] = totalAll to idleAll
            }
        }
        val total = totalPair ?: return null
        return ProcStat(total, cores)
    }

    private fun isOnline(index: Int): Boolean {
        val f = File("/sys/devices/system/cpu/cpu$index/online")
        if (!f.exists()) return true
        return readInt(f.path, fallback = 1) != 0
    }

    private fun readLoadAvg(): Float? = runCatching {
        File("/proc/loadavg").readText().trim().split(' ').firstOrNull()?.toFloatOrNull()
    }.getOrNull()

    private fun readInt(path: String, fallback: Int = 0): Int =
        runCatching { File(path).readText().trim().toInt() }.getOrDefault(fallback)

    private fun khzToMhz(khz: Int): Int = if (khz <= 0) 0 else (khz + 500) / 1000
}
