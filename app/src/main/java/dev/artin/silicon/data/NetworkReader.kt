package dev.artin.silicon.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import java.util.Locale

internal class NetworkReader(private val context: Context) {

    private var prevRx = -1L
    private var prevTx = -1L
    private var prevTime = 0L

    fun read(): NetworkInfo {
        val now = SystemClock.elapsedRealtime()
        val totalRx = TrafficStats.getTotalRxBytes().let { if (it < 0) 0L else it }
        val totalTx = TrafficStats.getTotalTxBytes().let { if (it < 0) 0L else it }

        var rxRate = 0f
        var txRate = 0f
        if (prevRx >= 0 && prevTime > 0) {
            val dt = (now - prevTime) / 1000f
            if (dt > 0.05f) {
                val dRx = totalRx - prevRx
                val dTx = totalTx - prevTx
                if (dRx >= 0) rxRate = dRx / dt
                if (dTx >= 0) txRate = dTx / dt
            }
        }
        prevRx = totalRx
        prevTx = totalTx
        prevTime = now

        var transport = "Offline"
        var linkSpeed: Int? = null
        var wifiStandard: String? = null
        var wifiBand: String? = null

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.let { c -> c.activeNetwork?.let { c.getNetworkCapabilities(it) } }
        if (caps != null) {
            transport = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Connected"
            }
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                readWifi().let { (speed, standard, band) ->
                    linkSpeed = speed
                    wifiStandard = standard
                    wifiBand = band
                }
            }
        }

        return NetworkInfo(
            transport = transport,
            linkSpeedMbps = linkSpeed,
            wifiStandard = wifiStandard,
            wifiBand = wifiBand,
            rxBytesPerSec = rxRate,
            txBytesPerSec = txRate,
            totalRxBytes = totalRx,
            totalTxBytes = totalTx,
        )
    }

    @Suppress("DEPRECATION")
    private fun readWifi(): Triple<Int?, String?, String?> {
        return runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return Triple(null, null, null)
            val info: WifiInfo = wm.connectionInfo ?: return Triple(null, null, null)
            val speed = info.linkSpeed.takeIf { it > 0 }
            val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                when (info.wifiStandard) {
                    ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7"
                    ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6"
                    ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5"
                    ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4"
                    ScanResult.WIFI_STANDARD_LEGACY -> "Wi-Fi"
                    else -> null
                }
            } else null
            val band = info.frequency.takeIf { it > 0 }?.let { f ->
                when {
                    f >= 5925 -> "6 GHz"
                    f >= 4900 -> "5 GHz"
                    f >= 2400 -> "2.4 GHz"
                    else -> null
                }
            }
            Triple(speed, standard, band)
        }.getOrElse { Triple(null, null, null) }
    }

    @Suppress("unused")
    private fun formatMbps(mbps: Int): String = String.format(Locale.US, "%d Mbps", mbps)
}
