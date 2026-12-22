package dev.artin.silicon.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalReaderTest {

    @Test
    fun normalize_milliCelsius() {
        assertEquals(45_000f, ThermalReader.normalize(45_000f)!!, 0.001f)
        assertEquals(36.5f, ThermalReader.normalize(36_500f)!!, 0.001f)
    }

    @Test
    fun normalize_deciCelsius() {
        assertEquals(45f, ThermalReader.normalize(450f)!!, 0.001f)
        assertEquals(36.5f, ThermalReader.normalize(365f)!!, 0.001f)
    }

    @Test
    fun normalize_plainCelsius() {
        assertEquals(45f, ThermalReader.normalize(45f)!!, 0.001f)
        assertEquals(1f, ThermalReader.normalize(1f)!!, 0.001f)
        assertEquals(150f, ThermalReader.normalize(150f)!!, 0.001f)
    }

    @Test
    fun normalize_rejectsInvalidReadings() {
        assertNull(ThermalReader.normalize(0f))
        assertNull(ThermalReader.normalize(-5f))
        assertNull(ThermalReader.normalize(Float.NaN))
        assertNull(ThermalReader.normalize(200_000f))
        assertNull(ThermalReader.normalize(Float.POSITIVE_INFINITY))
        // 151 deci°C is still plausible (15.1 °C), while 999 µ°C/m°C overflows sanity range.
        assertEquals(15.1f, ThermalReader.normalize(151f)!!, 0.001f)
        assertNull(ThermalReader.normalize(999_000f))
    }

    @Test
    fun categorize_recognisesCommonZoneNames() {
        assertEquals(ThermalCategory.CPU, ThermalReader.categorize("cpu-0-0"))
        assertEquals(ThermalCategory.CPU, ThermalReader.categorize("cpuss-0"))
        assertEquals(ThermalCategory.CPU, ThermalReader.categorize("soc_thermal"))
        assertEquals(ThermalCategory.CPU, ThermalReader.categorize("TSENS"))
        assertEquals(ThermalCategory.GPU, ThermalReader.categorize("gpu-thermal"))
        assertEquals(ThermalCategory.GPU, ThermalReader.categorize("gpuss-0"))
        assertEquals(ThermalCategory.GPU, ThermalReader.categorize("kgsl-3d0"))
        assertEquals(ThermalCategory.GPU, ThermalReader.categorize("mali"))
        assertEquals(ThermalCategory.BATTERY, ThermalReader.categorize("battery"))
        assertEquals(ThermalCategory.BATTERY, ThermalReader.categorize("bms"))
        assertEquals(ThermalCategory.SKIN, ThermalReader.categorize("skin-therm"))
        assertEquals(ThermalCategory.SKIN, ThermalReader.categorize("quiet_therm"))
        assertEquals(ThermalCategory.CHARGER, ThermalReader.categorize("usb-charger"))
        assertEquals(ThermalCategory.CHARGER, ThermalReader.categorize("ibat"))
        assertEquals(ThermalCategory.OTHER, ThermalReader.categorize("pm8350_tz"))
    }

    @Test
    fun temperatures_defaultsAreEmpty() {
        val temps = Temperatures()
        assertFalse(temps.hasAny)
        assertNull(temps.cpuC)
        assertNull(temps.peakC)
        assertTrue(temps.zones.isEmpty())
    }
}
