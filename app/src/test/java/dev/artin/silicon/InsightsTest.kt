package dev.artin.silicon

import dev.artin.silicon.core.Fmt
import dev.artin.silicon.data.BatteryInfo
import dev.artin.silicon.data.BatteryRateTracker
import dev.artin.silicon.data.CoreReading
import dev.artin.silicon.data.CoreTier
import dev.artin.silicon.data.CpuReading
import dev.artin.silicon.data.Temperatures
import dev.artin.silicon.data.computeThermalInsights
import dev.artin.silicon.data.wifiRssiLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsTest {

    @Test
    fun batteryTracker_measuresDrainTrendOverTime() {
        val tracker = BatteryRateTracker()
        val start = 1_000_000L
        tracker.observe(BatteryInfo(levelPercent = 80), start)
        val insight = tracker.observe(BatteryInfo(levelPercent = 77), start + 30 * 60_000L)

        assertFalse(insight.estimated)
        assertEquals(-6f, insight.percentPerHour!!, 0.01f)
        assertEquals(770, insight.minutesRemaining)
        assertEquals(null, insight.minutesToFull)
    }

    @Test
    fun batteryTracker_fallsBackToFuelGaugeWhileCharging() {
        val tracker = BatteryRateTracker()
        val battery = BatteryInfo(
            levelPercent = 80,
            currentMa = 500f,
            charging = true,
            chargeCounterMah = 2000,
        )
        val insight = tracker.observe(battery, 2_000_000L)

        assertTrue(insight.estimated)
        assertEquals(25f, insight.percentPerHour!!, 0.01f)
        assertEquals(48, insight.minutesToFull)
        assertEquals(null, insight.minutesRemaining)
    }

    @Test
    fun thermalInsights_flagThrottlingOnHotLoadedCores() {
        val cpu = CpuReading(
            totalPercent = 42f,
            cores = listOf(
                CoreReading(
                    index = 0,
                    usagePercent = 91f,
                    freqMhz = 2100,
                    minFreqMhz = 500,
                    maxFreqMhz = 3200,
                    online = true,
                    tier = CoreTier.PRIME,
                ),
                CoreReading(
                    index = 1,
                    usagePercent = 70f,
                    freqMhz = 1800,
                    minFreqMhz = 500,
                    maxFreqMhz = 2600,
                    online = true,
                    tier = CoreTier.PERFORMANCE,
                ),
            ),
            avgFreqMhz = 1950,
            loadAvg = 4.2f,
            supported = true,
        )
        val steady = computeThermalInsights(cpu, Temperatures(peakC = 50f))
        assertTrue(steady.throttled)
        assertEquals("Hot", steady.level)
        assertEquals(2100f / 3200f, steady.freqCapRatio!!, 0.001f)

        val cool = computeThermalInsights(cpu, Temperatures(peakC = 38f))
        assertFalse(cool.throttled)
        assertEquals("Cool", cool.level)
    }

    @Test
    fun thermalInsights_canFlagThrottlingWithoutLoadSupport() {
        val cpu = CpuReading(
            totalPercent = 0f,
            cores = listOf(
                CoreReading(
                    index = 0,
                    usagePercent = 0f,
                    freqMhz = 1800,
                    minFreqMhz = 500,
                    maxFreqMhz = 3200,
                    online = true,
                    tier = CoreTier.PRIME,
                ),
            ),
            avgFreqMhz = 1800,
            loadAvg = null,
            supported = false,
        )
        val insights = computeThermalInsights(cpu, Temperatures(peakC = 50f))
        assertTrue(insights.throttled)
        assertEquals(1800f / 3200f, insights.freqCapRatio!!, 0.001f)
    }

    @Test
    fun wifiRssiLabel_mapsSignalStrength() {
        assertEquals("Excellent", wifiRssiLabel(-42))
        assertEquals("Good", wifiRssiLabel(-55))
        assertEquals("Fair", wifiRssiLabel(-68))
        assertEquals("Weak", wifiRssiLabel(-82))
        assertEquals(null, wifiRssiLabel(null))
    }

    @Test
    fun formatter_handlesInsightAndProcessValues() {
        assertEquals("1h 24m", Fmt.durationMinutes(84))
        assertEquals("—", Fmt.durationMinutes(null))
        assertEquals("+4.2%/h", Fmt.percentPerHour(4.2f))
        assertEquals("−3.5%/h", Fmt.percentPerHour(-3.5f))
        assertEquals("—", Fmt.percentPerHour(null))
        assertEquals("12m 30s", Fmt.cpuTime(750_000L))
        assertEquals("—", Fmt.cpuTime(0L))
    }
}
