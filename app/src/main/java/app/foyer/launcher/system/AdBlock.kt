package app.foyer.launcher.system

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build

/**
 * TV-wide blocking through Android's Private DNS: every app's lookups go to a filtering DNS
 * service, so ad and tracker servers simply don't resolve. It can't touch ads that come in the
 * same stream as the video (YouTube, Prime Video).
 */
object AdBlock {

    enum class Level(val label: String, val host: String?, val about: String) {
        OFF("Off", null, "The TV's normal DNS"),
        ADS("Ads and trackers", "dns.adguard-dns.com", "AdGuard DNS: blocks ad and tracking servers"),
        FAMILY("Ads, trackers and adult sites", "family.adguard-dns.com", "AdGuard Family: also blocks adult content and turns on safe search"),
        SECURITY("Harmful sites only", "security.cloudflare-dns.com", "Cloudflare: blocks malware and phishing, keeps ads"),
    }

    /** The filtering DNS this TV is using now, from the active connection. */
    fun current(context: Context): Level {
        if (Build.VERSION.SDK_INT < 28) return Level.OFF
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return Level.OFF
        val link = cm.getLinkProperties(cm.activeNetwork) ?: return Level.OFF
        val host = if (link.isPrivateDnsActive) link.privateDnsServerName else null
        return Level.entries.firstOrNull { it.host != null && it.host == host } ?: Level.OFF
    }

    /** The shell commands that switch to [level]. */
    fun commands(level: Level): List<String> = if (level.host == null) {
        listOf("settings put global private_dns_mode opportunistic", "settings delete global private_dns_specifier")
    } else {
        listOf("settings put global private_dns_specifier ${level.host}", "settings put global private_dns_mode hostname")
    }
}
