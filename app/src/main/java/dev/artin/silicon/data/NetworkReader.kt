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

    // Link facts (transport, Wi-Fi generation, link speed) change rarely and cost a
    // few binder round-trips, so they are refreshed at most every few seconds while
    // the byte counters are sampled at the caller's cadence.
    private var linkCachedAt = 0L
    private var cachedLink: LinkInfo? = null

    private data class LinkInfo(
        val transport: String,
        val linkSpeedMbps: Int?,
        val wifiStandard: String?,
        val wifiBand: String?,
        val wifiRssiDbm: Int? = null,
        val wifiSignalLabel: String? = null,
        val ipAddress: String? = null,
    )

    fun read(): NetworkInfo {
        val now = SystemClock.elapsedRealtime()
        val totalRx = TrafficStats.getTotalRxBytes().let { if (it < 0) 0L else it }
        val totalTx = TrafficStats.getTotalTxBytes().let { if (it < 0) 0L else it }

        var rxRate = 0f
        var txRate = 0f
        if (prevRx >= 0 && prevTime > 0) {
            val dt = (now - prevTime) / 1000f
            // Gaps longer than a few seconds mean sampling was paused; skip that delta
            // instead of smearing the whole pause into one spike.
            if (dt in 0.02f..3.5f) {
                val dRx = totalRx - prevRx
                val dTx = totalTx - prevTx
                if (dRx >= 0) rxRate = dRx / dt
                if (dTx >= 0) txRate = dTx / dt
            }
        }
        prevRx = totalRx
        prevTx = totalTx
        prevTime = now

        val link = if (cachedLink == null || now - linkCachedAt >= LINK_CACHE_MS) {
            readLink().also {
                cachedLink = it
                linkCachedAt = now
            }
        } else cachedLink!!

        return NetworkInfo(
            transport = link.transport,
            linkSpeedMbps = link.linkSpeedMbps,
            wifiStandard = link.wifiStandard,
            wifiBand = link.wifiBand,
            rxBytesPerSec = rxRate,
            txBytesPerSec = txRate,
            totalRxBytes = totalRx,
            totalTxBytes = totalTx,
            wifiRssiDbm = link.wifiRssiDbm,
            wifiSignalLabel = link.wifiSignalLabel,
            ipAddress = link.ipAddress,
        )
    }

    private fun readLink(): LinkInfo {
        var transport = "Offline"
        var linkSpeed: Int? = null
        var wifiStandard: String? = null
        var wifiBand: String? = null
        var wifiRssiDbm: Int? = null
        var wifiSignalLabel: String? = null
        var ipAddress: String? = null

        val caps = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        }.getOrNull()
        if (caps != null) {
            transport = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Connected"
            }
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                readWifi().let { wifi ->
                    linkSpeed = wifi.linkSpeed
                    wifiStandard = wifi.standard
                    wifiBand = wifi.band
                    wifiRssiDbm = wifi.rssiDbm
                    wifiSignalLabel = wifi.rssiDbm?.let { signalLabel(it) }
                    ipAddress = wifi.ipAddress
                }
            }
        }
        return LinkInfo(transport, linkSpeed, wifiStandard, wifiBand, wifiRssiDbm, wifiSignalLabel, ipAddress)
    }

    private fun signalLabel(rssi: Int): String = when {
        rssi >= -50 -> "Excellent"
        rssi >= -60 -> "Good"
        rssi >= -70 -> "Fair"
        else -> "Weak"
    }

    private companion object {
        const val LINK_CACHE_MS = 3000L
    }

    private data class WifiFacts(
        val linkSpeed: Int?,
        val standard: String?,
        val band: String?,
        val rssiDbm: Int?,
        val ipAddress: String?,
    )

    @Suppress("DEPRECATION")
    private fun readWifi(): WifiFacts {
        val empty = WifiFacts(null, null, null, null, null)
        return runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return empty
            val info: WifiInfo = wm.connectionInfo ?: return empty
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
            val rssi = info.rssi.takeIf { it in -120..0 && it != -127 }
            val ip = info.ipAddress.takeIf { it != 0 }?.let { addr ->
                "${addr and 0xff}.${(addr shr 8) and 0xff}.${(addr shr 16) and 0xff}.${(addr shr 24) and 0xff}"
            }
            WifiFacts(speed, standard, band, rssi, ip)
        }.getOrElse { empty }
    }

    @Suppress("unused")
    private fun formatMbps(mbps: Int): String = String.format(Locale.US, "%d Mbps", mbps)
}
