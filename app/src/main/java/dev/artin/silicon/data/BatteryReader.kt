package dev.artin.silicon.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

internal class BatteryReader(private val context: Context) {

    fun read(): BatteryInfo {
        val intent: Intent? = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) (level * 100f / scale).toInt().coerceIn(0, 100) else 0

        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val tempC = if (tempTenths != Int.MIN_VALUE && tempTenths > -500 && tempTenths < 1500) tempTenths / 10f else null

        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val voltageV = voltageMv.coerceAtLeast(0) / 1000f

        val statusInt = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN) ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val status = when (statusInt) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }
        val charging = statusInt == BatteryManager.BATTERY_STATUS_CHARGING || statusInt == BatteryManager.BATTERY_STATUS_FULL

        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val plugType = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }

        val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN) ?: 0) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failing"
            else -> "Unknown"
        }

        val technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() } ?: "—"

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val propCurrentUa = runCatching { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) }.getOrNull()
        val extraCurrentUa = intent?.getIntExtra(BatteryManager.EXTRA_CURRENT_NOW, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val currentUa = when {
            propCurrentUa != null && propCurrentUa != Int.MIN_VALUE && propCurrentUa != 0 -> propCurrentUa
            extraCurrentUa != Int.MIN_VALUE && extraCurrentUa != 0 -> extraCurrentUa
            propCurrentUa != null && propCurrentUa != Int.MIN_VALUE -> propCurrentUa
            else -> 0
        }
        // Standard unit is µA (some OEMs report mA, which lands in the same /1000 path only if µA).
        val currentMa = currentUa / 1000f
        val powerW = voltageV * currentMa / 1000f

        val chargeCounterUah = runCatching { bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) }.getOrNull()
        val chargeCounterMah = chargeCounterUah?.takeIf { it > 0 }?.let { it / 1000 }

        return BatteryInfo(
            levelPercent = percent,
            temperatureC = tempC,
            voltageV = voltageV,
            currentMa = currentMa,
            powerW = powerW,
            status = status,
            charging = charging,
            plugType = plugType,
            health = health,
            technology = technology,
            chargeCounterMah = chargeCounterMah,
        )
    }

    private fun abs(v: Int): Int = if (v < 0) -v else v
}
