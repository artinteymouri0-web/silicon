package dev.artin.silicon.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Human-friendly formatting for hardware numbers. All output is locale-stable (US). */
object Fmt {

    fun bytes(value: Long, decimals: Int = 1): String {
        if (value < 0) return "—"
        val v = value.toDouble()
        return when {
            v >= 1024.0 * 1024 * 1024 * 1024 -> String.format(Locale.US, "%.${decimals}f TB", v / (1024.0 * 1024 * 1024 * 1024))
            v >= 1024.0 * 1024 * 1024 -> String.format(Locale.US, "%.${decimals}f GB", v / (1024.0 * 1024 * 1024))
            v >= 1024.0 * 1024 -> String.format(Locale.US, "%.${decimals}f MB", v / (1024.0 * 1024))
            v >= 1024.0 -> String.format(Locale.US, "%.0f KB", v / 1024.0)
            else -> "${value} B"
        }
    }

    fun bytesFromKb(kb: Long, decimals: Int = 1): String = bytes(kb * 1024L, decimals)

    fun bytesShort(value: Long): String {
        if (value < 0) return "—"
        val v = value.toDouble()
        return when {
            v >= 1024.0 * 1024 * 1024 -> String.format(Locale.US, "%.1f GB", v / (1024.0 * 1024 * 1024))
            v >= 1024.0 * 1024 -> String.format(Locale.US, "%.0f MB", v / (1024.0 * 1024))
            v >= 1024.0 -> String.format(Locale.US, "%.0f KB", v / 1024.0)
            else -> "${value} B"
        }
    }

    /** Network throughput: bytes per second. */
    fun rate(bytesPerSec: Float): String {
        val v = bytesPerSec.coerceAtLeast(0f).toDouble()
        return when {
            v >= 1024.0 * 1024 * 1024 -> String.format(Locale.US, "%.1f GB/s", v / (1024.0 * 1024 * 1024))
            v >= 1024.0 * 1024 -> String.format(Locale.US, "%.1f MB/s", v / (1024.0 * 1024))
            v >= 1024.0 -> String.format(Locale.US, "%.0f KB/s", v / 1024.0)
            else -> "${v.roundToInt()} B/s"
        }
    }

    fun rateCompact(bytesPerSec: Float): String {
        val v = bytesPerSec.coerceAtLeast(0f).toDouble()
        return when {
            v >= 1024.0 * 1024 * 1024 -> String.format(Locale.US, "%.1fG", v / (1024.0 * 1024 * 1024))
            v >= 1024.0 * 1024 -> String.format(Locale.US, "%.1fM", v / (1024.0 * 1024))
            v >= 1024.0 -> String.format(Locale.US, "%.0fK", v / 1024.0)
            else -> "${v.roundToInt()}B"
        }
    }

    fun mhzToGhz(khz: Int): Int = if (khz <= 0) 0 else (khz + 500) / 1000

    fun freqLabel(mhz: Int): String = when {
        mhz <= 0 -> "—"
        mhz >= 1000 -> String.format(Locale.US, "%.2f GHz", mhz / 1000f)
        else -> "$mhz MHz"
    }

    fun freqShort(mhz: Int): String = when {
        mhz <= 0 -> "—"
        mhz >= 1000 -> String.format(Locale.US, "%.2fG", mhz / 1000f)
        else -> "${mhz}M"
    }

    fun hzToMhz(hz: Long): Int = if (hz <= 0) 0 else (hz / 1_000_000L).toInt()

    fun percent(value: Float, decimals: Int = 0): String {
        if (value.isNaN()) return "—"
        return String.format(Locale.US, "%.${decimals}f%%", value.coerceIn(0f, 100f))
    }

    fun tempC(celsius: Float?, decimals: Int = 1): String =
        if (celsius == null || celsius.isNaN()) "—" else String.format(Locale.US, "%.${decimals}f°C", celsius)

    fun tempShort(celsius: Float?, decimals: Int = 1): String =
        if (celsius == null || celsius.isNaN()) "—" else String.format(Locale.US, "%.${decimals}f°", celsius)

    fun volts(v: Float): String = String.format(Locale.US, "%.2f V", v)

    fun milliamps(ma: Float): String {
        val sign = if (ma > 0) "+" else if (ma < 0) "−" else ""
        return "$sign${abs(ma).roundToInt()} mA"
    }

    fun watts(w: Float): String {
        val sign = if (w > 0) "+" else if (w < 0) "−" else ""
        return String.format(Locale.US, "%s%.1f W", sign, abs(w))
    }

    fun signedInt(v: Int): String = if (v > 0) "+$v" else v.toString()

    /** "3d 04h 21m", "04h 21m", "21m 09s", "42s" */
    fun uptime(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0)
        val d = s / 86_400
        val h = (s % 86_400) / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return when {
            d > 0 -> String.format(Locale.US, "%dd %02dh %02dm", d, h, m)
            h > 0 -> String.format(Locale.US, "%dh %02dm", h, m)
            m > 0 -> String.format(Locale.US, "%dm %02ds", m, sec)
            else -> "${sec}s"
        }
    }

    fun clock(epochMs: Long): String =
        java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(java.util.Date(epochMs))

    fun timeAgo(seconds: Long): String = when {
        seconds < 2 -> "just now"
        seconds < 60 -> "${seconds}s ago"
        seconds < 3600 -> "${seconds / 60}m ago"
        else -> "${seconds / 3600}h ago"
    }

    fun gigahertzValue(mhz: Int): String = if (mhz <= 0) "—" else String.format(Locale.US, "%.2f", mhz / 1000f)

    fun trimFloat(value: Float, decimals: Int = 1): String =
        String.format(Locale.US, "%.${decimals}f", value)

    /** "1h 24m", "48m", "2d 3h". */
    fun durationMinutes(minutes: Int?): String {
        if (minutes == null || minutes <= 0) return "—"
        val total = minutes.coerceAtMost(7 * 24 * 60)
        val d = total / (24 * 60)
        val h = (total % (24 * 60)) / 60
        val m = total % 60
        return when {
            d > 0 -> "${d}d ${h}h"
            h > 0 -> "${h}h ${if (m > 0) "${m}m" else ""}".trim()
            else -> "${m}m"
        }
    }

    /** Battery rate of change, e.g. "−12.4%/h" or "+38.0%/h". */
    fun percentPerHour(value: Float?): String {
        if (value == null || value.isNaN()) return "—"
        val sign = if (value > 0f) "+" else if (value < 0f) "−" else ""
        return String.format(Locale.US, "%s%.1f%%/h", sign, abs(value))
    }

    /** CPU time in compact form: "12.4 h", "42m 10s". */
    fun cpuTime(ms: Long): String {
        if (ms <= 0L) return "—"
        val totalSec = ms / 1000L
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return when {
            h > 0 -> String.format(Locale.US, "%.1f h", ms / 3_600_000.0)
            m > 0 -> String.format(Locale.US, "%dm %02ds", m, s)
            else -> String.format(Locale.US, "%.1f s", ms / 1000.0)
        }
    }
}
