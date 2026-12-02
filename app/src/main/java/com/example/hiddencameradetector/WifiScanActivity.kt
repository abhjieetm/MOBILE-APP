package com.example.hiddencameradetector

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger

/**
 * Android 10+ blocks apps from reading the ARP table (`ip neigh`, /proc/net/arp),
 * so this scanner instead sweeps the local /24 subnet with short TCP connects
 * to ports that IP cameras commonly expose. No root or special permission needed.
 */
class WifiScanActivity : AppCompatActivity() {

    private lateinit var tvNetwork: TextView
    private lateinit var tvResults: TextView
    private lateinit var btnScan: Button
    private lateinit var progress: ProgressBar
    private var scanJob: Job? = null

    private data class Host(
        val ip: String,
        val openPorts: List<Int>,
        val hostname: String?,
        val label: String?
    ) {
        val cameraPorts get() = openPorts.filter { it in WifiScanActivity.CAMERA_PORTS }
        val nameHit get() = hostname?.lowercase()?.let { n -> WifiScanActivity.NAME_KEYWORDS.any { n.contains(it) } } == true
        val suspicious get() = cameraPorts.isNotEmpty() || nameHit
    }

    companion object {
        private const val TIMEOUT_MS = 350
        private const val CONCURRENCY = 48

        /** Ports strongly associated with IP cameras / NVRs. */
        val CAMERA_PORTS = mapOf(
            554 to "RTSP video",
            8554 to "RTSP video (alt)",
            8000 to "Hikvision SDK",
            37777 to "Dahua",
            34567 to "XMEye/cheap DVR",
            8899 to "ONVIF (cheap cams)",
            1935 to "RTMP stream"
        )
        /** General ports used only to tell that a device is present. */
        val PRESENCE_PORTS = listOf(80, 443, 8080, 53, 62078, 5353, 8008, 9100)

        val NAME_KEYWORDS = listOf(
            "cam", "ipc", "hik", "dahua", "dvr", "nvr", "webcam", "wyze",
            "reolink", "eufy", "tapo", "yi-", "imou", "ezviz", "arlo", "blink", "esp"
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wifi_scan)

        tvNetwork = findViewById(R.id.tvNetwork)
        tvResults = findViewById(R.id.tvResults)
        btnScan = findViewById(R.id.btnScan)
        progress = findViewById(R.id.progress)

        showNetworkInfo()
        btnScan.setOnClickListener {
            if (scanJob?.isActive == true) {
                scanJob?.cancel()
                finishUi()
                tvResults.append("\n\nScan cancelled.")
            } else startScan()
        }
    }

    private data class NetInfo(val myIp: Inet4Address, val gateway: String?)

    private fun currentWifi(): NetInfo? {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return null
        val caps = cm.getNetworkCapabilities(network) ?: return null
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return null
        val lp = cm.getLinkProperties(network) ?: return null
        val ip = lp.linkAddresses.map { it.address }.filterIsInstance<Inet4Address>()
            .firstOrNull() ?: return null
        val gw = lp.routes.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
        return NetInfo(ip, gw)
    }

    private fun showNetworkInfo() {
        val info = currentWifi()
        tvNetwork.text = if (info == null) "Not connected to Wi-Fi. Join the room's Wi-Fi first."
                         else "Your IP: ${info.myIp.hostAddress}   Router: ${info.gateway ?: "?"}"
    }

    private fun startScan() {
        val info = currentWifi()
        showNetworkInfo()
        if (info == null) {
            tvResults.text = "Connect to the Wi-Fi network you want to check, then tap Scan."
            return
        }

        val myIp = info.myIp.hostAddress!!
        val prefix = myIp.substringBeforeLast('.')
        btnScan.text = "Stop scan"
        progress.visibility = View.VISIBLE
        progress.progress = 0
        tvResults.text = "Scanning $prefix.1 – $prefix.254 …"

        scanJob = lifecycleScope.launch {
            val done = AtomicInteger(0)
            val gate = Semaphore(CONCURRENCY)

            val hosts = withContext(Dispatchers.IO) {
                (1..254).map { i ->
                    async {
                        gate.withPermit {
                            val ip = "$prefix.$i"
                            val result = probeHost(ip, myIp, info.gateway)
                            val n = done.incrementAndGet()
                            withContext(Dispatchers.Main) { progress.progress = n }
                            result
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            showResults(hosts)
            finishUi()
        }
    }

    private fun probeHost(ip: String, myIp: String, gateway: String?): Host? {
        val label = when (ip) {
            myIp -> "this phone"
            gateway -> "router"
            else -> null
        }
        val open = (CAMERA_PORTS.keys + PRESENCE_PORTS).filter { isOpen(ip, it) }
        val alive = open.isNotEmpty() || label != null || reachable(ip)
        if (!alive) return null

        val name = try {
            InetAddress.getByName(ip).canonicalHostName.takeIf { it != ip }
        } catch (_: Exception) { null }

        return Host(ip, open, name, label)
    }

    private fun isOpen(ip: String, port: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(ip, port), TIMEOUT_MS); true }
    } catch (_: Exception) { false }

    private fun reachable(ip: String): Boolean = try {
        InetAddress.getByName(ip).isReachable(TIMEOUT_MS)
    } catch (_: Exception) { false }

    private fun showResults(hosts: List<Host>) {
        val sorted = hosts.sortedBy { it.ip.substringAfterLast('.').toInt() }
        val flagged = sorted.filter { it.suspicious }
        val sb = StringBuilder()

        sb.appendLine("Found ${sorted.size} device(s).")
        sb.appendLine()
        sb.appendLine("=== ⚠️ CAMERA-LIKE DEVICES (${flagged.size}) ===")
        if (flagged.isEmpty()) {
            sb.appendLine("None found on this network.")
            sb.appendLine("(That does NOT rule out offline or hidden-network cameras.)")
        } else {
            flagged.forEach { h ->
                sb.appendLine(h.ip + (h.hostname?.let { "  ($it)" } ?: ""))
                h.cameraPorts.forEach { sb.appendLine("   • port $it: ${CAMERA_PORTS[it]}") }
                if (h.nameHit) sb.appendLine("   • hostname looks like a camera")
            }
            sb.appendLine()
            sb.appendLine("Tip: look this IP up in the router's device list to see")
            sb.appendLine("its maker. You can also open http://<ip> in a browser.")
        }

        sb.appendLine()
        sb.appendLine("=== ALL DEVICES ===")
        sorted.forEach { h ->
            val tag = h.label?.let { " [$it]" } ?: ""
            val ports = if (h.openPorts.isEmpty()) "no common ports"
                        else "ports " + h.openPorts.sorted().joinToString(",")
            sb.appendLine("${h.ip}$tag")
            sb.appendLine("   ${h.hostname ?: "unknown name"} · $ports")
        }
        tvResults.text = sb.toString()
    }

    private fun finishUi() {
        btnScan.text = "Scan again"
        progress.visibility = View.GONE
    }
}
