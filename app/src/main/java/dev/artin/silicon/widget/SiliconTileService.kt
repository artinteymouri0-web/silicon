package dev.artin.silicon.widget

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.artin.silicon.MainActivity
import dev.artin.silicon.R
import dev.artin.silicon.data.BatteryReader
import dev.artin.silicon.data.ThermalReader
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Quick Settings tile that shows a compact live temperature, battery and (where
 * Android exposes it) CPU load summary while the shade is open and opens Silicon on tap.
 * Everything is read locally.
 */
class SiliconTileService : TileService() {

    private val handler = Handler(Looper.getMainLooper())
    private var prevTotal = 0L
    private var prevIdle = 0L
    private var listening = false

    private val tick = object : Runnable {
        override fun run() {
            refreshTile()
            if (listening) handler.postDelayed(this, 2500L)
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        listening = true
        handler.removeCallbacks(tick)
        refreshTile()
        handler.postDelayed(tick, 2500L)
    }

    override fun onStopListening() {
        listening = false
        handler.removeCallbacks(tick)
        super.onStopListening()
    }

    override fun onDestroy() {
        listening = false
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            action = WidgetUpdater.ACTION_OPEN_LIVE
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = PendingIntent.getActivity(
                    this,
                    200,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val cpu = readCpuPercent()
        val temp = runCatching { ThermalReader().read() }.getOrNull()?.let { it.peakC ?: it.cpuC }
        val battery = runCatching { BatteryReader(this).read() }.getOrNull()
        tile.state = Tile.STATE_ACTIVE
        tile.label = "Silicon"
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_silicon)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val parts = buildList {
                if (cpu != null) add("CPU $cpu%")
                if (temp != null) add(String.format(Locale.US, "%.0f°C", temp))
                if (battery != null) add("${battery.levelPercent}%${if (battery.charging) "⚡" else ""}")
            }
            tile.subtitle = parts.joinToString(" · ").ifBlank { "Tap to open live telemetry" }
        }
        tile.updateTile()
    }

    private fun readCpuPercent(): Int? {
        val line = runCatching {
            File("/proc/stat").useLines { lines -> lines.firstOrNull { it.startsWith("cpu ") } }
        }.getOrNull() ?: return null
        val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (parts.size < 4) return null
        val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
        val total = parts.sum()
        val result = if (prevTotal == 0L) {
            val busy = (total - idle).coerceAtLeast(0L)
            if (total > 0) ((busy.toDouble() / total) * 100.0).roundToInt().coerceIn(0, 100) else null
        } else {
            val dt = total - prevTotal
            val di = idle - prevIdle
            if (dt > 0L) (((dt - di).toDouble() / dt) * 100.0).roundToInt().coerceIn(0, 100) else null
        }
        prevTotal = total
        prevIdle = idle
        return result
    }
}
