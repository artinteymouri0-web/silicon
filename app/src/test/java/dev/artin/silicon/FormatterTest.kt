package dev.artin.silicon

import dev.artin.silicon.core.Fmt
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatterTest {

    @Test
    fun bytes_formatsBinaryUnits() {
        assertEquals("0 B", Fmt.bytes(0))
        assertEquals("512 B", Fmt.bytes(512))
        assertEquals("1 KB", Fmt.bytes(1024))
        assertEquals("1.5 MB", Fmt.bytes(1_572_864))
        assertEquals("1.0 GB", Fmt.bytes(1_073_741_824))
        assertEquals("2.0 TB", Fmt.bytes(2L * 1024 * 1024 * 1024 * 1024))
        assertEquals("—", Fmt.bytes(-1))
    }

    @Test
    fun bytesShort_keepsOneDecimalForBigValues() {
        assertEquals("512 B", Fmt.bytesShort(512))
        assertEquals("2 KB", Fmt.bytesShort(2048))
        assertEquals("3 MB", Fmt.bytesShort(3L * 1024 * 1024))
        assertEquals("1.5 GB", Fmt.bytesShort(1_610_612_736))
        assertEquals("—", Fmt.bytesShort(-5))
    }

    @Test
    fun rate_formatsThroughput() {
        assertEquals("0 B/s", Fmt.rate(0f))
        assertEquals("512 B/s", Fmt.rate(512f))
        assertEquals("2 KB/s", Fmt.rate(2048f))
        assertEquals("3.0 MB/s", Fmt.rate(3f * 1024 * 1024))
        assertEquals("1.0 GB/s", Fmt.rate(1024f * 1024 * 1024))
        assertEquals("0 B/s", Fmt.rate(-10f))
    }

    @Test
    fun rateCompact_usesShortSuffixes() {
        assertEquals("512B", Fmt.rateCompact(512f))
        assertEquals("2K", Fmt.rateCompact(2048f))
        assertEquals("2.0M", Fmt.rateCompact(2f * 1024 * 1024))
    }

    @Test
    fun frequencyFormatting() {
        assertEquals("2.80 GHz", Fmt.freqLabel(2800))
        assertEquals("900 MHz", Fmt.freqLabel(900))
        assertEquals("—", Fmt.freqLabel(0))
        assertEquals("2.61G", Fmt.freqShort(2610))
        assertEquals("850M", Fmt.freqShort(850))
        assertEquals("—", Fmt.freqShort(-1))
        assertEquals("2.80", Fmt.gigahertzValue(2800))
        assertEquals("—", Fmt.gigahertzValue(0))
        assertEquals(2611, Fmt.hzToMhz(2_611_200_000L))
        assertEquals(0, Fmt.hzToMhz(-1L))
    }

    @Test
    fun percent_clampsAndHandlesNaN() {
        assertEquals("42%", Fmt.percent(42.4f))
        assertEquals("12.3%", Fmt.percent(12.34f, 1))
        assertEquals("100%", Fmt.percent(150f))
        assertEquals("0%", Fmt.percent(-4f))
        assertEquals("—", Fmt.percent(Float.NaN))
    }

    @Test
    fun temperaturesAndElectricalUnits() {
        assertEquals("36.5°C", Fmt.tempC(36.5f))
        assertEquals("—", Fmt.tempC(null))
        assertEquals("—", Fmt.tempC(Float.NaN))
        assertEquals("41°", Fmt.tempShort(41f, 0))
        assertEquals("4.20 V", Fmt.volts(4.2f))
        assertEquals("+850 mA", Fmt.milliamps(850f))
        assertEquals("−1200 mA", Fmt.milliamps(-1200f))
        assertEquals("0 mA", Fmt.milliamps(0f))
        assertEquals("+5.5 W", Fmt.watts(5.5f))
        assertEquals("−1.5 W", Fmt.watts(-1.5f))
        assertEquals("0.0 W", Fmt.watts(0f))
        assertEquals("3.14", Fmt.trimFloat(3.14159f, 2))
    }

    @Test
    fun uptime_switchesGranularity() {
        assertEquals("0s", Fmt.uptime(0))
        assertEquals("42s", Fmt.uptime(42))
        assertEquals("1m 09s", Fmt.uptime(69))
        assertEquals("1h 02m", Fmt.uptime(3720))
        assertEquals("1d 02h 05m", Fmt.uptime(86_400 + 2 * 3600 + 5 * 60))
        assertEquals("0s", Fmt.uptime(-50))
    }

    @Test
    fun timeAgo_isHumanReadable() {
        assertEquals("just now", Fmt.timeAgo(0))
        assertEquals("just now", Fmt.timeAgo(1))
        assertEquals("2s ago", Fmt.timeAgo(2))
        assertEquals("59s ago", Fmt.timeAgo(59))
        assertEquals("1m ago", Fmt.timeAgo(60))
        assertEquals("59m ago", Fmt.timeAgo(3599))
        assertEquals("1h ago", Fmt.timeAgo(3600))
    }
}
