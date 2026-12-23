package dev.artin.silicon.core

import java.util.Locale

/** OEM battery-control families Silicon knows how to route and explain. */
enum class BatteryOem(val label: String) {
    XIAOMI("Xiaomi / HyperOS"),
    SAMSUNG("Samsung One UI"),
    OPPO("OPPO / ColorOS"),
    ONE_PLUS("OnePlus / OxygenOS"),
    REALME("realme UI"),
    VIVO("vivo / iQOO"),
    HUAWEI("Huawei EMUI"),
    HONOR("Honor MagicOS"),
    MEIZU("Meizu Flyme"),
    ASUS("ASUS"),
    LENOVO("Lenovo / Motorola"),
    SONY("Sony"),
    STOCK("Android"),
}

data class BatteryGuideProfile(
    val oem: BatteryOem,
    val title: String,
    val steps: List<String>,
    val optionNames: List<String>,
)

object BatteryGuideProfiles {

    fun detectOem(
        manufacturer: String?,
        brand: String?,
        installedPackages: Set<String>,
    ): BatteryOem {
        val identity = "${manufacturer.orEmpty()} ${brand.orEmpty()}".lowercase(Locale.ROOT)
        fun has(pkg: String) = pkg in installedPackages
        return when {
            identity.contains("xiaomi") || identity.contains("redmi") || identity.contains("poco") ||
                has("com.miui.securitycenter") -> BatteryOem.XIAOMI
            identity.contains("samsung") || has("com.samsung.android.lool") -> BatteryOem.SAMSUNG
            identity.contains("realme") -> BatteryOem.REALME
            identity.contains("oneplus") -> BatteryOem.ONE_PLUS
            identity.contains("oppo") || identity.contains("heytap") ||
                has("com.oplus.battery") || has("com.coloros.safecenter") || has("com.oplus.safecenter") -> BatteryOem.OPPO
            identity.contains("vivo") || identity.contains("iqoo") || has("com.iqoo.secure") -> BatteryOem.VIVO
            identity.contains("honor") || has("com.hihonor.systemmanager") -> BatteryOem.HONOR
            identity.contains("huawei") || has("com.huawei.systemmanager") -> BatteryOem.HUAWEI
            identity.contains("meizu") -> BatteryOem.MEIZU
            identity.contains("asus") -> BatteryOem.ASUS
            identity.contains("lenovo") || identity.contains("motorola") || identity.contains("moto") -> BatteryOem.LENOVO
            identity.contains("sony") -> BatteryOem.SONY
            else -> BatteryOem.STOCK
        }
    }

    fun forOem(oem: BatteryOem): BatteryGuideProfile {
        val steps: List<String>
        val title: String
        when (oem) {
            BatteryOem.XIAOMI -> {
                title = "Xiaomi / Redmi / POCO battery settings"
                steps = listOf(
                    "Power section → Battery → Power saving / Battery saver",
                    "Find Silicon and choose No restrictions",
                    "If your build opens Manage apps instead: Silicon → Battery saver → No restrictions",
                )
            }
            BatteryOem.SAMSUNG -> {
                title = "Samsung One UI battery settings"
                steps = listOf(
                    "Power section → Battery → Background usage limits",
                    "Remove Silicon from Sleeping apps and add it to Never sleeping apps",
                    "Or open Apps → Silicon → Battery → Unrestricted",
                )
            }
            BatteryOem.OPPO, BatteryOem.ONE_PLUS, BatteryOem.REALME -> {
                title = "${oem.label} battery settings"
                steps = listOf(
                    "Power section → Battery → Battery optimization / More settings",
                    "Find Silicon and select Don't optimize / No restrictions",
                    "Also allow background activity for Silicon in Apps → Battery usage if shown",
                )
            }
            BatteryOem.VIVO -> {
                title = "vivo / iQOO battery settings"
                steps = listOf(
                    "Power section → Battery → Background power consumption management",
                    "Find Silicon and choose Allow background activity / No restrictions",
                    "Or open Apps → Silicon → Battery → No restrictions",
                )
            }
            BatteryOem.HUAWEI, BatteryOem.HONOR -> {
                title = "${oem.label} battery settings"
                steps = listOf(
                    "Power section → Battery → App launch",
                    "Change Silicon from Automatic to Manage manually",
                    "Enable all switches, then keep battery optimization at No restrictions",
                )
            }
            BatteryOem.MEIZU -> {
                title = "Meizu Flyme battery settings"
                steps = listOf(
                    "Power section → Battery → Background management",
                    "Find Silicon and choose No restrictions / Allow background",
                )
            }
            BatteryOem.ASUS, BatteryOem.LENOVO, BatteryOem.SONY -> {
                title = "${oem.label} battery settings"
                steps = listOf(
                    "Power section → Battery → Battery optimization",
                    "Find Silicon and choose No restrictions / Don't optimize",
                )
            }
            BatteryOem.STOCK -> {
                title = "Android battery settings"
                steps = listOf(
                    "Power section → Apps → Silicon → Battery",
                    "Choose Unrestricted (called No restrictions on many builds)",
                )
            }
        }
        return BatteryGuideProfile(
            oem = oem,
            title = title,
            steps = steps,
            optionNames = listOf("No restrictions", "Unrestricted", "Don't optimize", "Allow background activity"),
        )
    }
}
