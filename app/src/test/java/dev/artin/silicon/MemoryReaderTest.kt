package dev.artin.silicon.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MemoryReaderTest {

    private val sample = """
        MemTotal:        7634920 kB
        MemFree:          142208 kB
        MemAvailable:    3812904 kB
        Buffers:           41204 kB
        Cached:          2492116 kB
        SwapCached:        12044 kB
        SwapTotal:       4194300 kB
        SwapFree:        3988112 kB
        SReclaimable:     185120 kB
    """.trimIndent()

    @Test
    fun parseMeminfo_readsKbValues() {
        val map = MemoryReader.parseMeminfo(sample)
        assertEquals(7_634_920L, map["MemTotal"])
        assertEquals(142_208L, map["MemFree"])
        assertEquals(4_194_300L, map["SwapTotal"])
        assertEquals(185_120L, map["SReclaimable"])
        assertEquals(9, map.size)
    }

    @Test
    fun parseMeminfo_ignoresMalformedLines() {
        val text = """
            MemTotal:       2048 kB
            Garbage line without colon
            Broken: not-a-number kB
            NoValue:
            : leading colon
        """.trimIndent()
        val map = MemoryReader.parseMeminfo(text)
        assertEquals(1, map.size)
        assertEquals(2048L, map["MemTotal"])
    }

    @Test
    fun parseMeminfo_emptyInput() {
        assertEquals(0, MemoryReader.parseMeminfo("").size)
    }

    @Test
    fun memoryStats_derivesPercentages() {
        val stats = MemoryStats(
            totalBytes = 8_000L * 1024 * 1024,
            usedBytes = 4_000L * 1024 * 1024,
            availableBytes = 4_000L * 1024 * 1024,
            cachedBytes = 2_000L * 1024 * 1024,
            freeBytes = 2_000L * 1024 * 1024,
            swapTotalBytes = 0L,
            swapUsedBytes = 0L,
        )
        assertEquals(50f, stats.usedPercent, 0.001f)
        assertEquals(25f, stats.cachedPercent, 0.001f)
        assertEquals(25f, stats.freePercent, 0.001f)
    }

    @Test
    fun storageInfo_computesUsage() {
        val info = StorageInfo(totalBytes = 1000L, freeBytes = 250L)
        assertEquals(750L, info.usedBytes)
        assertEquals(75f, info.usedPercent, 0.001f)
        // Never negative if free space exceeds total (over-provisioned partitions).
        assertEquals(0L, StorageInfo(totalBytes = 100L, freeBytes = 200L).usedBytes)
        assertEquals(0f, StorageInfo(totalBytes = 0L, freeBytes = 0L).usedPercent, 0.001f)
    }

    @Test
    fun gpuRuntime_defaultsAreUnknown() {
        val runtime = GpuRuntime()
        assertNull(runtime.freqMhz)
        assertNull(runtime.maxFreqMhz)
        assertNull(runtime.loadPercent)
    }
}
