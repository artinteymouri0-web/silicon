package dev.artin.silicon.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import dev.artin.silicon.MainActivity
import dev.artin.silicon.R
import dev.artin.silicon.core.Fmt
import dev.artin.silicon.data.BatteryReader
import dev.artin.silicon.data.CpuReader
import dev.artin.silicon.data.MemoryReader
import dev.artin.silicon.data.ThermalReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Everything the compact home-screen widget needs, sampled on-device. */
data class WidgetData(
    val title: String,
    /** Null when /proc/stat is hidden so the widget shows — instead of a fake 0%. */
    val cpuPercent: Int?,
    val tempC: Float?,
    val batteryPercent: Int,
    val charging: Boolean,
    val memoryPercent: Int,
    val topFreqMhz: Int,
    val updatedAtMs: Long,
)

/**
 * Medium 4×2 home-screen widget. Rendering is done with RemoteViews so it needs
 * no extra dependencies and stays completely offline. A tiny sampler reuses the
 * same /proc and sysfs readers as the app, while the app also pushes fresh data
 * whenever it is open.
 */
object WidgetUpdater {

    const val ACTION_OPEN_LIVE = "dev.artin.silicon.action.OPEN_LIVE"
    private const val WIDGET_PREFS = "silicon_widget"
    private const val KEY_SOC_NAME = "soc_name"

    private val cpuReader = CpuReader()

    fun storeSocName(context: Context, name: String) {
        if (name.isBlank()) return
        context.applicationContext
            .getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SOC_NAME, name)
            .apply()
    }

    fun updateAll(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(app, SiliconWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val data = sample(app)
        val dark = isDarkTheme(app)
        val views = buildViews(app, data, dark)
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private fun sample(context: Context): WidgetData {
        val cpu = runCatching { cpuReader.read() }.getOrNull()
        val battery = runCatching { BatteryReader(context).read() }.getOrNull()
        val memory = runCatching { MemoryReader(context).read() }.getOrNull()
        val temps = runCatching { ThermalReader().read() }.getOrNull()
        val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        val storedSoc = prefs.getString(KEY_SOC_NAME, null)?.takeIf { it.isNotBlank() }
        val fallbackTitle = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            .joinToString(" ")
            .replaceFirstChar { it.uppercase() }
            .ifBlank { "Silicon" }
        val freq = cpu?.cores?.filter { it.online && it.freqMhz > 0 }?.maxOfOrNull { it.freqMhz }
            ?: cpu?.avgFreqMhz ?: 0
        val temp = temps?.peakC ?: temps?.cpuC ?: battery?.temperatureC
        return WidgetData(
            title = storedSoc ?: fallbackTitle,
            cpuPercent = cpu?.takeIf { it.supported }?.totalPercent?.coerceIn(0f, 100f)?.toInt(),
            tempC = temp,
            batteryPercent = battery?.levelPercent ?: 0,
            charging = battery?.charging == true,
            memoryPercent = (memory?.usedPercent ?: 0f).coerceIn(0f, 100f).toInt(),
            topFreqMhz = freq,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    private fun isDarkTheme(context: Context): Boolean {
        val mode = context.getSharedPreferences("silicon_prefs", Context.MODE_PRIVATE)
            .getString("theme_mode", "system")
        return when (mode) {
            "dark" -> true
            "light" -> false
            else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
    }

    private fun buildViews(context: Context, data: WidgetData, dark: Boolean): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_silicon)
        val onWidget = if (dark) 0xFFF1F4F8.toInt() else 0xFF0D1218.toInt()
        val secondary = if (dark) 0xFF8E9DB2.toInt() else 0xFF5C6878.toInt()
        val accent = if (dark) 0xFFFF9A62.toInt() else 0xFFC24E17.toInt()
        val batteryTint = if (dark) 0xFF6FE0A6.toInt() else 0xFF1E8556.toInt()

        views.setInt(R.id.widget_root, "setBackgroundResource", if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light)
        views.setInt(R.id.widget_refresh, "setBackgroundResource", if (dark) R.drawable.widget_refresh_bg else R.drawable.widget_refresh_bg_light)
        views.setInt(R.id.widget_refresh, "setColorFilter", if (dark) 0xFFB7C4D6.toInt() else 0xFF4F5B6C.toInt())

        views.setTextViewText(R.id.widget_title, data.title)
        views.setTextColor(R.id.widget_title, onWidget)
        views.setTextColor(R.id.widget_subtitle, secondary)
        val cpuNow = data.cpuPercent
        views.setTextViewText(R.id.widget_cpu_value, cpuNow?.let { "$it%" } ?: "—")
        views.setTextColor(R.id.widget_cpu_value, if (cpuNow != null) onWidget else secondary)
        views.setTextViewText(R.id.widget_temp_value, data.tempC?.let { String.format(Locale.US, "%.0f°", it) } ?: "—")
        views.setTextColor(R.id.widget_temp_value, accent)
        views.setTextViewText(R.id.widget_battery_value, "${data.batteryPercent}%")
        views.setTextColor(R.id.widget_battery_value, if (data.charging) accent else batteryTint)
        views.setTextViewText(R.id.widget_battery_label, if (data.charging) "CHARGING" else "BATTERY")
        views.setTextColor(R.id.widget_battery_label, secondary)
        if (cpuNow != null) {
            views.setViewVisibility(R.id.widget_progress, View.VISIBLE)
            views.setProgressBar(R.id.widget_progress, 100, cpuNow, false)
        } else {
            views.setViewVisibility(R.id.widget_progress, View.GONE)
        }
        val freq = if (data.topFreqMhz > 0) "${String.format(Locale.US, "%.1f", data.topFreqMhz / 1000f)} GHz" else "— GHz"
        views.setTextViewText(R.id.widget_footer, "RAM ${data.memoryPercent}% · $freq")
        views.setTextColor(R.id.widget_footer, secondary)
        val age = System.currentTimeMillis() - data.updatedAtMs
        val stamp = if (age < 60_000L) "now" else SimpleDateFormat("HH:mm", Locale.US).format(Date(data.updatedAtMs))
        views.setTextViewText(R.id.widget_updated, stamp)
        views.setTextColor(R.id.widget_updated, secondary)

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_LIVE
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        views.setOnClickPendingIntent(
            R.id.widget_root,
            PendingIntent.getActivity(context, 100, openIntent, flags),
        )
        val refreshIntent = Intent(context, SiliconWidgetProvider::class.java).apply {
            action = SiliconWidgetProvider.ACTION_REFRESH
        }
        views.setOnClickPendingIntent(
            R.id.widget_refresh,
            PendingIntent.getBroadcast(context, 101, refreshIntent, flags),
        )
        return views
    }
}

class SiliconWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refreshAsync(context)
        schedulePeriodic(context)
    }

    override fun onEnabled(context: Context) {
        refreshAsync(context)
        schedulePeriodic(context)
    }

    override fun onDisabled(context: Context) {
        cancelPeriodic(context)
        super.onDisabled(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            refreshAsync(context)
        }
    }

    private fun schedulePeriodic(context: Context) {
        runCatching {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + PERIOD_MS,
                PERIOD_MS,
                refreshPendingIntent(context),
            )
        }
    }

    private fun cancelPeriodic(context: Context) {
        runCatching {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.cancel(refreshPendingIntent(context))
        }
    }

    private fun refreshPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, SiliconWidgetProvider::class.java).apply {
            action = ACTION_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            102,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun refreshAsync(context: Context) {
        val appContext = context.applicationContext
        val pending = goAsync()
        Thread {
            runCatching { WidgetUpdater.updateAll(appContext) }
            runCatching { pending.finish() }
        }.apply {
            name = "silicon-widget-refresh"
            isDaemon = true
            start()
        }
    }

    companion object {
        const val ACTION_REFRESH = "dev.artin.silicon.action.WIDGET_REFRESH"
        private const val PERIOD_MS = 15 * 60 * 1000L
    }
}
