package app.foyer.launcher.system

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet4Address

/** Live details for TV info: memory in use, network and uptime. */
object TvInfo {

    fun live(context: Context): List<Detail> {
        val am = context.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        fun gb(b: Long) = "%.1f GB".format(b / 1_073_741_824.0)
        val up = SystemClock.elapsedRealtime() / 60_000
        return listOfNotNull(
            Detail("Memory free now", "${gb(mem.availMem)} of ${gb(mem.totalMem)}"),
            if (Build.VERSION.SDK_INT >= 31) Detail("Chip", "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}".trim()) else Detail("Chip", Build.HARDWARE),
            Detail("On for", if (up >= 1440) "${up / 1440} d ${up % 1440 / 60} h" else "${up / 60} h ${up % 60} min"),
        )
    }

    fun network(context: Context): List<Detail> {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
        val net = cm.activeNetwork ?: return listOf(Detail("Connection", "Not connected"))
        val caps = cm.getNetworkCapabilities(net)
        val link = cm.getLinkProperties(net)
        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val out = ArrayList<Detail>()
        out += Detail("Connection", when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            wifi -> "Wi-Fi"
            else -> "Connected"
        })
        if (wifi) {
            @Suppress("DEPRECATION")
            val info = runCatching { context.applicationContext.getSystemService(WifiManager::class.java).connectionInfo }.getOrNull()
            if (info != null && info.rssi > -127) {
                out += Detail("Signal", "${signalWords(info.rssi)} (${info.rssi} dBm)")
                if (info.linkSpeed > 0) out += Detail("Link speed", "${info.linkSpeed} Mbps")
                out += Detail("Band", if (info.frequency >= 4900) "5 GHz" else "2.4 GHz")
            }
        }
        link?.linkAddresses?.firstOrNull { it.address is Inet4Address }?.let { out += Detail("IP address", it.address.hostAddress ?: "") }
        if (Build.VERSION.SDK_INT >= 28 && link != null) {
            out += Detail("Private DNS", if (link.isPrivateDnsActive) link.privateDnsServerName ?: "On" else "Off")
        }
        return out
    }

    fun signalWords(rssi: Int) = when {
        rssi >= -55 -> "Excellent"
        rssi >= -67 -> "Good"
        rssi >= -75 -> "Fair"
        else -> "Weak"
    }
}

/** A download and latency test against Cloudflare's public speed test servers. */
object SpeedTest {

    data class Result(val mbps: Double, val pingMs: Int)

    private const val BASE = "https://speed.cloudflare.com/__down?bytes="

    /** Median time for a tiny request, after one to warm the connection. */
    suspend fun ping(http: OkHttpClient): Int = withContext(Dispatchers.IO) {
        val times = (0 until 6).map {
            val t = System.nanoTime()
            http.newCall(Request.Builder().url(BASE + "0").build()).execute().use { it.body?.bytes() }
            (System.nanoTime() - t) / 1_000_000
        }.drop(1).sorted()
        times[times.size / 2].toInt()
    }

    /** Downloads for up to [seconds], reporting Mbps as it goes; returns the final figure. */
    suspend fun download(http: OkHttpClient, seconds: Int = 8, progress: (Double) -> Unit): Double = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        val deadline = start + seconds * 1_000_000_000L
        var bytes = 0L
        val buf = ByteArray(64 * 1024)
        var lastReport = start
        while (System.nanoTime() < deadline) {
            http.newCall(Request.Builder().url(BASE + 25_000_000).build()).execute().use { res ->
                val input = res.body?.byteStream() ?: return@use
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    bytes += n
                    val now = System.nanoTime()
                    if (now - lastReport > 250_000_000) { progress(mbps(bytes, now - start)); lastReport = now }
                    if (now > deadline) break
                }
            }
        }
        mbps(bytes, System.nanoTime() - start)
    }

    fun mbps(bytes: Long, nanos: Long): Double = if (nanos <= 0) 0.0 else bytes * 8.0 / (nanos / 1e9) / 1_000_000

    /** What the speed is enough for, in streaming terms. */
    fun verdict(mbps: Double) = when {
        mbps >= 25 -> "Enough for 4K HDR"
        mbps >= 15 -> "Enough for 4K"
        mbps >= 5 -> "Enough for HD"
        mbps >= 3 -> "Enough for SD"
        else -> "Too slow for smooth streaming"
    }
}
