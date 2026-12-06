package app.foyer.launcher.browser

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/**
 * Ad and tracker servers the browser refuses to load from. A small built-in list works at once;
 * Peter Lowe's list (pgl.yoyo.org, a few thousand servers) is downloaded weekly on top of it.
 */
class Blocklist(private val cache: File) {

    @Volatile private var hosts: Set<String> = SEED

    val size: Int get() = hosts.size

    /** Blocked if the host or any parent domain is listed (ads.example.com matches example.com). */
    fun blocks(host: String?): Boolean {
        var h = host?.lowercase()?.trimEnd('.') ?: return false
        val set = hosts
        while (true) {
            if (h in set) return true
            val dot = h.indexOf('.')
            if (dot < 0 || h.indexOf('.', dot + 1) < 0) return false
            h = h.substring(dot + 1)
        }
    }

    suspend fun load(http: OkHttpClient) = withContext(Dispatchers.IO) {
        val fresh = cache.exists() && System.currentTimeMillis() - cache.lastModified() < 7 * 24 * 3600_000L
        val text = if (fresh) cache.readText() else runCatching {
            http.newCall(Request.Builder().url(LIST_URL).build()).execute().use { r ->
                check(r.isSuccessful); r.body!!.string()
            }.also { cache.writeText(it) }
        }.getOrNull() ?: cache.takeIf { it.exists() }?.readText()
        if (text != null) hosts = SEED + parse(text)
    }

    companion object {
        private const val LIST_URL = "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=nohtml&showintro=0&mimetype=plaintext"

        fun parse(text: String): Set<String> = text.lineSequence()
            .map { it.substringBefore('#').trim().lowercase() }
            .filter { it.isNotEmpty() && ' ' !in it && '.' in it }
            .toSet()

        val SEED = setOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com", "google-analytics.com", "googletagmanager.com",
            "adservice.google.com", "pagead2.googlesyndication.com", "adnxs.com", "criteo.com", "criteo.net", "taboola.com",
            "outbrain.com", "scorecardresearch.com", "quantserve.com", "amazon-adsystem.com", "adsrvr.org", "pubmatic.com",
            "rubiconproject.com", "openx.net", "casalemedia.com", "moatads.com", "hotjar.com", "mixpanel.com", "branch.io",
            "app-measurement.com", "facebook.net", "ads.yahoo.com", "media.net", "zedo.com", "popads.net", "propellerads.com",
            "adcolony.com", "applovin.com", "unityads.unity3d.com", "inmobi.com", "mopub.com", "chartbeat.com", "newrelic.com",
            "tracking.miui.com", "data.mistat.xiaomi.com", "sdkconfig.ad.xiaomi.com", "api.ad.xiaomi.com", "globalapi.ad.xiaomi.com",
        )
    }
}
