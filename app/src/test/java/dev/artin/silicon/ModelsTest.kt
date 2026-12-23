package dev.artin.silicon

import dev.artin.silicon.data.BatteryInfo
import dev.artin.silicon.data.CpuReading
import dev.artin.silicon.data.History
import dev.artin.silicon.data.MemoryStats
import dev.artin.silicon.data.NetworkInfo
import dev.artin.silicon.data.StorageInfo
import dev.artin.silicon.data.TelemetrySnapshot
import dev.artin.silicon.data.Temperatures
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelsTest {

    private fun snapshot(
        cpu: Float,
        memUsed: Long,
        peak: Float?,
        rx: Float,
        tx: Float,
    ) = TelemetrySnapshot(
        timeMs = 0L,
        cpu = CpuReading(cpu, emptyList(), 0, null, true),
        memory = MemoryStats(
            totalBytes = 1_000L,
            usedBytes = memUsed,
            availableBytes = 1_000L - memUsed,
            cachedBytes = 0L,
            freeBytes = 0L,
            swapTotalBytes = 0L,
            swapUsedBytes = 0L,
        ),
        temperatures = Temperatures(peakC = peak),
        battery = BatteryInfo(),
        network = NetworkInfo(rxBytesPerSec = rx, txBytesPerSec = tx),
        storage = StorageInfo(),
        uptimeSeconds = 0L,
    )

    @Test
    fun history_accumulatesEverySeries() {
        var history = History()
        history = history.push(snapshot(cpu = 12f, memUsed = 250L, peak = 41f, rx = 100f, tx = 5f))
        history = history.push(snapshot(cpu = 64f, memUsed = 500L, peak = null, rx = 2048f, tx = 7f))

        assertEquals(listOf(12f, 64f), history.cpu)
        assertEquals(listOf(25f, 50f), history.memory)
        // Peak temperature falls back to 0 when neither peak nor battery temp is present.
        assertEquals(listOf(41f, 0f), history.temp)
        assertEquals(listOf(100f, 2048f), history.netRx)
        assertEquals(listOf(5f, 7f), history.netTx)
    }

    @Test
    fun history_dropsCpuSeriesWhenUtilisationIsUnsupported() {
        var history = History()
        history = history.push(snapshot(cpu = 42f, memUsed = 250L, peak = 41f, rx = 100f, tx = 5f))
        val hidden = snapshot(cpu = 0f, memUsed = 500L, peak = 43f, rx = 200f, tx = 6f)
            .copy(cpu = CpuReading(0f, emptyList(), 1800, null, supported = false))
        history = history.push(hidden)

        assertEquals(emptyList<Float>(), history.cpu)
        assertEquals(listOf(25f, 50f), history.memory)
    }

    @Test
    fun history_respectsCap() {
        var history = History()
        repeat(10) { i -> history = history.push(snapshot(i.toFloat(), 0L, null, 0f, 0f), cap = 4) }
        assertEquals(listOf(6f, 7f, 8f, 9f), history.cpu)
        assertEquals(4, history.memory.size)
        assertEquals(4, history.netRx.size)
    }
}
