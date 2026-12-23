package dev.artin.silicon.core

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/** Live battery-optimization state read straight from Android, never guessed. */
data class BatteryPowerStatus(
    val ignoringOptimizations: Boolean?,
    val backgroundRestricted: Boolean?,
) {
    val unrestricted: Boolean?
        get() = when {
            ignoringOptimizations == true && backgroundRestricted == false -> true
            ignoringOptimizations == false || backgroundRestricted == true -> false
            ignoringOptimizations == true && backgroundRestricted == null -> true
            else -> null
        }

    val title: String
        get() = when {
            backgroundRestricted == true -> "Background activity restricted"
            ignoringOptimizations == true -> "No restrictions"
            ignoringOptimizations == false -> "Battery optimized"
            else -> "Status unavailable"
        }

    val detail: String
        get() = when {
            backgroundRestricted == true ->
                "Android is blocking Silicon from running in the background. Allow background activity and choose No restrictions."
            ignoringOptimizations == true && backgroundRestricted == false ->
                "Android battery optimization is off and background activity is allowed."
            ignoringOptimizations == true ->
                "Android battery optimization is off. Background activity status is not reported on this version."
            ignoringOptimizations == false ->
                "Android may pause background monitoring, widget updates and thermal alerts while Silicon is idle."
            else ->
                "Android did not report battery optimization state on this device."
        }
}

data class BatterySettingsRoute(
    val label: String,
    val description: String,
)

data class BatterySettingsLaunch(
    val launched: Boolean,
    val route: BatterySettingsRoute?,
    val message: String,
)

/**
 * Opens the closest possible battery page for this OEM so the only choice left is
 * selecting "No restrictions" for Silicon. Every explicit OEM route is resolved
 * before launch and falls back through standard Android settings pages.
 */
object BatteryPowerCenter {

    private data class Candidate(
        val intent: Intent,
        val route: BatterySettingsRoute,
    )

    fun status(context: Context): BatteryPowerStatus {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoring = runCatching { power?.isIgnoringBatteryOptimizations(context.packageName) }.getOrNull()
        val restricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val activity = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            runCatching { activity?.isBackgroundRestricted }.getOrNull()
        } else {
            null
        }
        return BatteryPowerStatus(ignoringOptimizations = ignoring, backgroundRestricted = restricted)
    }

    fun profile(context: Context): BatteryGuideProfile {
        val packages = runCatching {
            context.packageManager.getInstalledPackages(0).map { it.packageName }.toSet()
        }.getOrDefault(emptySet())
        val oem = BatteryGuideProfiles.detectOem(
            manufacturer = Build.MANUFACTURER,
            brand = Build.BRAND,
            installedPackages = packages,
        )
        return BatteryGuideProfiles.forOem(oem)
    }

    fun recommendedRoute(context: Context): BatterySettingsRoute? {
        val profile = profile(context)
        return candidates(context, profile.oem).firstOrNull { isResolvable(context, it.intent) }?.route
    }

    fun open(context: Context): BatterySettingsLaunch {
        val profile = profile(context)
        val candidates = candidates(context, profile.oem)
        for (candidate in candidates) {
            if (!isResolvable(context, candidate.intent)) continue
            val launch = Intent(candidate.intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val started = runCatching { context.startActivity(launch) }.isSuccess
            if (started) {
                return BatterySettingsLaunch(
                    launched = true,
                    route = candidate.route,
                    message = "Opened ${candidate.route.label}. Choose No restrictions for Silicon, then return here.",
                )
            }
        }
        return BatterySettingsLaunch(
            launched = false,
            route = null,
            message = "Could not open a battery page automatically. Open Settings → Apps → Silicon → Battery and choose No restrictions.",
        )
    }

    private fun isResolvable(context: Context, intent: Intent): Boolean {
        val pm = context.packageManager
        return runCatching {
            if (intent.component != null) {
                @Suppress("DEPRECATION")
                pm.getActivityInfo(intent.component!!, 0)
                true
            } else {
                intent.resolveActivity(pm) != null
            }
        }.getOrDefault(false)
    }

    private fun candidates(context: Context, oem: BatteryOem): List<Candidate> {
        val pkg = context.packageName
        val label = runCatching {
            context.applicationInfo.loadLabel(context.packageManager).toString()
        }.getOrDefault("Silicon")
        val packageUri = Uri.fromParts("package", pkg, null)
        val list = mutableListOf<Candidate>()

        fun explicit(
            packageName: String,
            className: String,
            routeLabel: String,
            description: String,
            extras: (Intent.() -> Unit)? = null,
        ) {
            val intent = Intent().apply {
                component = ComponentName(packageName, className)
                if (extras != null) extras.invoke(this)
            }
            list += Candidate(intent, BatterySettingsRoute(routeLabel, description))
        }

        fun standardBattery(routeLabel: String = "App battery settings") {
            list += Candidate(
                Intent("android.settings.APP_BATTERY_SETTINGS").setData(packageUri),
                BatterySettingsRoute(routeLabel, "Silicon's battery page — choose No restrictions / Unrestricted."),
            )
        }

        fun batteryOptimizationList() {
            list += Candidate(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                BatterySettingsRoute("Battery optimization list", "Find Silicon and choose Don't optimize / No restrictions."),
            )
        }

        fun appDetails() {
            list += Candidate(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(packageUri),
                BatterySettingsRoute("App info → Battery", "Open Battery on Silicon's app info page and choose Unrestricted / No restrictions."),
            )
        }

        when (oem) {
            BatteryOem.XIAOMI -> {
                explicit(
                    "com.miui.securitycenter",
                    "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
                    "MIUI / HyperOS battery saver",
                    "Silicon's battery saver page — choose No restrictions.",
                ) {
                    putExtra("package_name", pkg)
                    putExtra("package_label", label)
                }
                explicit(
                    "com.miui.securitycenter",
                    "com.miui.powerkeeper.ui.HiddenAppsContainerManagementActivity",
                    "MIUI / HyperOS battery settings",
                    "Find Silicon and choose No restrictions.",
                )
                list += Candidate(
                    Intent("miui.intent.action.APP_PERM_EDITOR")
                        .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                        .putExtra("extra_pkgname", pkg),
                    BatterySettingsRoute("MIUI app permissions", "Open Battery saver for Silicon and choose No restrictions."),
                )
            }
            BatteryOem.SAMSUNG -> {
                explicit(
                    "com.samsung.android.lool",
                    "com.samsung.android.sm.battery.ui.BatteryActivity",
                    "Samsung Device Care battery",
                    "Open Battery → Background usage limits for Silicon.",
                )
                explicit(
                    "com.samsung.android.lool",
                    "com.samsung.android.sm.ui.battery.BatteryActivity",
                    "Samsung battery settings",
                    "Open Battery → Background usage limits for Silicon.",
                )
                explicit(
                    "com.samsung.android.lool",
                    "com.samsung.android.sm.battery.ui.BatteryUsageActivity",
                    "Samsung battery usage",
                    "Find Silicon and allow unrestricted background use.",
                )
            }
            BatteryOem.OPPO, BatteryOem.ONE_PLUS, BatteryOem.REALME -> {
                explicit(
                    "com.oplus.battery",
                    "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity",
                    "${oem.label} power settings",
                    "Open Battery optimization for Silicon and choose Don't optimize / No restrictions.",
                )
                explicit(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                    "ColorOS startup manager",
                    "Allow Silicon to start and run in the background.",
                )
                explicit(
                    "com.oplus.safecenter",
                    "com.oplus.safecenter.permission.startup.StartupAppListActivity",
                    "OxygenOS startup manager",
                    "Allow Silicon to start and run in the background.",
                )
            }
            BatteryOem.VIVO -> {
                explicit(
                    "com.iqoo.secure",
                    "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                    "vivo background power management",
                    "Allow Silicon background activity / No restrictions.",
                )
                explicit(
                    "com.iqoo.secure",
                    "com.iqoo.secure.safeguard.PurviewTabActivity",
                    "vivo power manager",
                    "Allow Silicon background activity / No restrictions.",
                )
                explicit(
                    "com.iqoo.secure",
                    "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
                    "vivo background startup manager",
                    "Allow Silicon to run in the background.",
                )
            }
            BatteryOem.HUAWEI, BatteryOem.HONOR -> {
                if (oem == BatteryOem.HONOR) {
                    explicit(
                        "com.hihonor.systemmanager",
                        "com.hihonor.systemmanager.optimize.process.ProtectActivity",
                        "MagicOS app launch",
                        "Set Silicon to Manage manually / No restrictions.",
                    )
                    explicit(
                        "com.hihonor.systemmanager",
                        "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                        "MagicOS startup manager",
                        "Allow Silicon to launch and run in the background.",
                    )
                }
                explicit(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.optimize.process.ProtectActivity",
                    "EMUI app launch",
                    "Set Silicon to Manage manually / No restrictions.",
                )
                explicit(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                    "EMUI startup manager",
                    "Allow Silicon to launch and run in the background.",
                )
                explicit(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.power.ui.HwPowerManagerActivity",
                    "EMUI power manager",
                    "Choose No restrictions for Silicon.",
                )
            }
            BatteryOem.MEIZU -> {
                explicit(
                    "com.meizu.safe",
                    "com.meizu.safe.permission.SmartBGActivity",
                    "Flyme background management",
                    "Choose No restrictions for Silicon.",
                )
            }
            else -> Unit
        }

        standardBattery()
        batteryOptimizationList()
        appDetails()
        return list
    }
}
