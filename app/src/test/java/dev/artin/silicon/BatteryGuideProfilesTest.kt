package dev.artin.silicon

import dev.artin.silicon.core.BatteryGuideProfiles
import dev.artin.silicon.core.BatteryOem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryGuideProfilesTest {

    @Test
    fun detectsMajorOemsFromIdentityAndPackages() {
        assertEquals(BatteryOem.XIAOMI, BatteryGuideProfiles.detectOem("Xiaomi", "Redmi", emptySet()))
        assertEquals(BatteryOem.SAMSUNG, BatteryGuideProfiles.detectOem("samsung", "samsung", emptySet()))
        assertEquals(BatteryOem.ONE_PLUS, BatteryGuideProfiles.detectOem("OnePlus", "OnePlus", emptySet()))
        assertEquals(BatteryOem.REALME, BatteryGuideProfiles.detectOem("realme", "realme", emptySet()))
        assertEquals(BatteryOem.OPPO, BatteryGuideProfiles.detectOem("OPPO", "OPPO", emptySet()))
        assertEquals(BatteryOem.VIVO, BatteryGuideProfiles.detectOem("vivo", "iQOO", emptySet()))
        assertEquals(BatteryOem.HUAWEI, BatteryGuideProfiles.detectOem("HUAWEI", "HUAWEI", emptySet()))
        assertEquals(BatteryOem.HONOR, BatteryGuideProfiles.detectOem("HONOR", "HONOR", emptySet()))
        assertEquals(BatteryOem.STOCK, BatteryGuideProfiles.detectOem("Google", "google", emptySet()))
        assertEquals(
            BatteryOem.XIAOMI,
            BatteryGuideProfiles.detectOem("unknown", "unknown", setOf("com.miui.securitycenter")),
        )
    }

    @Test
    fun everyOemProfileMentionsNoRestrictionsAndPowerSteps() {
        BatteryOem.entries.forEach { oem ->
            val profile = BatteryGuideProfiles.forOem(oem)
            assertEquals(oem, profile.oem)
            assertTrue(profile.steps.isNotEmpty())
            assertTrue(profile.optionNames.contains("No restrictions"))
            val text = (profile.steps + profile.title).joinToString(" ")
            assertTrue("${oem.name} should mention No restrictions or Unrestricted: $text", text.contains("No restrictions") || text.contains("Unrestricted"))
        }
    }
}
