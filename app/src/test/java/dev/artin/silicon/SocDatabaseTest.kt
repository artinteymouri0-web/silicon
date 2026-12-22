package dev.artin.silicon

import dev.artin.silicon.core.SocBrand
import dev.artin.silicon.core.SocDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SocDatabaseTest {

    @Test
    fun resolve_knownSnapdragon() {
        val soc = SocDatabase.resolve("SM7675", "pineapple", "pineapple", "Adreno (TM) 732")
        assertTrue(soc.known)
        assertEquals("Snapdragon 7+ Gen 3", soc.marketingName)
        assertEquals("SNAPDRAGON", soc.dieBrand)
        assertEquals("7+ Gen 3", soc.dieModel)
        assertEquals("Qualcomm", soc.vendor)
        assertEquals("Adreno 732", soc.gpuName)
        assertEquals(4, soc.nodeNm)
        assertEquals(2024, soc.year)
        assertEquals(SocBrand.SNAPDRAGON, soc.brand)
        assertEquals("SM7675", soc.socModel)
    }

    @Test
    fun resolve_prefersLongestIdentifier() {
        val ac = SocDatabase.resolve("SM8250-AC", "", "", null)
        assertTrue(ac.known)
        assertEquals("Snapdragon 870", ac.marketingName)
        assertEquals("SM8250-AC", ac.socModel)

        val base = SocDatabase.resolve("SM8250", "", "", null)
        assertTrue(base.known)
        assertEquals("Snapdragon 865", base.marketingName)
    }

    @Test
    fun resolve_fallsBackToHardwareWhenSocModelMissing() {
        val soc = SocDatabase.resolve("", "SM8550", "", null)
        assertTrue(soc.known)
        assertEquals("Snapdragon 8 Gen 2", soc.marketingName)
        assertEquals("Adreno 740", soc.gpuName)
    }

    @Test
    fun resolve_isCaseInsensitiveAndTrims() {
        val soc = SocDatabase.resolve("  sm8750  ", "", "", null)
        assertTrue(soc.known)
        assertEquals("Snapdragon 8 Elite", soc.marketingName)
        assertEquals(3, soc.nodeNm)
    }

    @Test
    fun resolve_unknownPlatformKeepsRawIdentifiers() {
        val soc = SocDatabase.resolve("", "", "pineapple", "Adreno (TM) 732")
        assertFalse(soc.known)
        assertEquals("pineapple", soc.marketingName)
        assertEquals("Qualcomm", soc.vendor)
        assertEquals(SocBrand.SNAPDRAGON, soc.brand)
        assertEquals("Adreno 732", soc.gpuName)
        assertNull(soc.nodeNm)
        // No ro.soc.model was supplied, so the id stays empty rather than being invented.
        assertEquals("—", soc.socModel)
    }

    @Test
    fun resolve_completelyUnknownPlatform() {
        val soc = SocDatabase.resolve("", "", "", null)
        assertFalse(soc.known)
        assertEquals("Unknown SoC", soc.marketingName)
        assertEquals("Unknown vendor", soc.vendor)
        assertEquals(SocBrand.GENERIC, soc.brand)
        assertEquals("—", soc.socModel)
    }

    @Test
    fun resolve_otherBrands() {
        val exynos = SocDatabase.resolve("S5E9945", "s5e9945", "erd9945", null)
        assertTrue(exynos.known)
        assertEquals("Exynos 2400", exynos.marketingName)
        assertEquals(SocBrand.EXYNOS, exynos.brand)
        assertEquals("Xclipse 940", exynos.gpuName)

        val tensor = SocDatabase.resolve("zuma", "zuma", "zuma", null)
        assertTrue(tensor.known)
        assertEquals("Tensor G3", tensor.marketingName)
        assertEquals(SocBrand.TENSOR, tensor.brand)

        val dimensity = SocDatabase.resolve("MT6989", "", "", null)
        assertTrue(dimensity.known)
        assertEquals("Dimensity 9300", dimensity.marketingName)
        assertEquals("Immortalis-G720 MC12", dimensity.gpuName)
    }

    @Test
    fun gpuFromRenderer_extractsKnownFamilies() {
        assertEquals("Adreno 732", SocDatabase.gpuFromRenderer("Adreno (TM) 732"))
        assertEquals("Adreno 830", SocDatabase.gpuFromRenderer("Qualcomm Adreno 830"))
        assertEquals("Mali-G715 MP7", SocDatabase.gpuFromRenderer("Mali-G715 MP7"))
        assertEquals("Immortalis-G925 MC12", SocDatabase.gpuFromRenderer("Immortalis-G925 MC12"))
        assertEquals("Xclipse 920", SocDatabase.gpuFromRenderer("xclipse 920"))
        assertEquals("Maleoon 910", SocDatabase.gpuFromRenderer("Maleoon 910"))
        assertNull(SocDatabase.gpuFromRenderer("PowerVR Rogue GE8320"))
        assertNull(SocDatabase.gpuFromRenderer(""))
        assertNull(SocDatabase.gpuFromRenderer(null))
    }
}
