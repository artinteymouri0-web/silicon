package dev.artin.silicon.data

import android.app.ActivityManager
import android.content.Context
import java.io.File

internal class MemoryReader(private val context: Context) {

    fun read(): MemoryStats {
        val map = runCatching { parseMeminfo(File("/proc/meminfo").readText()) }.getOrNull()
        if (map != null && map.containsKey("MemTotal")) {
            val totalKb = map["MemTotal"] ?: 0L
            val freeKb = map["MemFree"] ?: 0L
            val buffersKb = map["Buffers"] ?: 0L
            val cachedKb = map["Cached"] ?: 0L
            val reclaimableKb = map["SReclaimable"] ?: 0L
            val availableKb = map["MemAvailable"] ?: (freeKb + buffersKb + cachedKb + reclaimableKb)
            val usedKb = (totalKb - availableKb).coerceAtLeast(0L)
            val cacheTotalKb = (cachedKb + buffersKb + reclaimableKb).coerceAtLeast(0L)
            val actuallyFreeKb = (availableKb - cacheTotalKb).coerceAtLeast(0L)
            val swapTotalKb = map["SwapTotal"] ?: 0L
            val swapFreeKb = map["SwapFree"] ?: 0L
            return MemoryStats(
                totalBytes = totalKb * 1024L,
                usedBytes = usedKb * 1024L,
                availableBytes = availableKb * 1024L,
                cachedBytes = cacheTotalKb * 1024L,
                freeBytes = actuallyFreeKb * 1024L,
                swapTotalBytes = swapTotalKb * 1024L,
                swapUsedBytes = (swapTotalKb - swapFreeKb).coerceAtLeast(0L) * 1024L,
            )
        }
        // Fallback to ActivityManager when /proc/meminfo is not readable.
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val total = info.totalMem.coerceAtLeast(0L)
        val avail = info.availMem.coerceAtLeast(0L)
        return MemoryStats(
            totalBytes = total,
            usedBytes = (total - avail).coerceAtLeast(0L),
            availableBytes = avail,
            cachedBytes = 0L,
            freeBytes = avail,
            swapTotalBytes = 0L,
            swapUsedBytes = 0L,
        )
    }

    companion object {
        /** Parses "Key:   1234 kB" lines into key -> kB. Unit-testable. */
        fun parseMeminfo(text: String): Map<String, Long> {
            val out = HashMap<String, Long>()
            for (line in text.lineSequence()) {
                val idx = line.indexOf(':')
                if (idx <= 0) continue
                val key = line.substring(0, idx).trim()
                val value = line.substring(idx + 1).trim().substringBefore(' ').toLongOrNull() ?: continue
                out[key] = value
            }
            return out
        }
    }
}
