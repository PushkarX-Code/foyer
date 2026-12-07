package app.foyer.launcher.live

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/** One live channel from an M3U playlist. */
data class Channel(
    val name: String,
    val url: String,
    val logo: String?,
    val group: String,
    val userAgent: String? = null,
    val referrer: String? = null,
)

/**
 * Free live channels: iptv-org's public list for the TV's country (streams that broadcasters make
 * freely available), plus any playlist link the user adds. Cached for half a day.
 */
object LiveTv {

    /** The list the player steps through with channel up and down. */
    @Volatile var playing: List<Channel> = emptyList()

    fun countryPlaylist(region: String) = "https://iptv-org.github.io/iptv/countries/${region.lowercase()}.m3u"

    suspend fun load(http: OkHttpClient, url: String, cacheDir: File): List<Channel> = withContext(Dispatchers.IO) {
        val cache = File(cacheDir, "live_${url.hashCode()}.m3u")
        val fresh = cache.exists() && System.currentTimeMillis() - cache.lastModified() < 12 * 3600_000L
        val text = if (fresh) cache.readText() else runCatching {
            http.newCall(Request.Builder().url(url).build()).execute().use { r -> check(r.isSuccessful); r.body!!.string() }
                .also { cache.writeText(it) }
        }.getOrNull() ?: cache.takeIf { it.exists() }?.readText() ?: return@withContext emptyList()
        parse(text)
    }

    /** Reads an extended M3U playlist: #EXTINF attributes, #EXTVLCOPT headers, then the stream URL. */
    fun parse(text: String): List<Channel> {
        val out = ArrayList<Channel>()
        var info: String? = null
        var ua: String? = null
        var ref: String? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> { info = line; ua = null; ref = null }
                line.startsWith("#EXTVLCOPT:http-user-agent=", ignoreCase = true) -> ua = line.substringAfter('=')
                line.startsWith("#EXTVLCOPT:http-referrer=", ignoreCase = true) -> ref = line.substringAfter('=')
                line.isEmpty() || line.startsWith("#") -> Unit
                else -> {
                    val i = info ?: continue
                    val name = i.substringAfterLast("\",").ifBlank { i.substringAfterLast(',') }.trim()
                        .replace(Regex("\\s*\\((\\d{3,4}p|Geo-blocked|Not 24/7)\\)", RegexOption.IGNORE_CASE), "").trim()
                    out += Channel(
                        name = name.ifBlank { "Channel" },
                        url = line,
                        logo = attr(i, "tvg-logo")?.takeIf { it.startsWith("http") },
                        group = attr(i, "group-title")?.split(';')?.firstOrNull()?.ifBlank { null } ?: "Other",
                        userAgent = ua ?: attr(i, "http-user-agent"),
                        referrer = ref ?: attr(i, "http-referrer"),
                    )
                    info = null
                }
            }
        }
        return out.distinctBy { it.url }
    }

    private fun attr(line: String, key: String): String? =
        Regex("""$key="([^"]*)"""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)?.trim()?.ifBlank { null }

    /** Channels grouped for the Live tab: favourites first, then the biggest groups. */
    fun rows(channels: List<Channel>, favourites: Set<String>, maxRows: Int = 8): List<Pair<String, List<Channel>>> {
        val favs = channels.filter { it.url in favourites }
        val groups = channels.groupBy { it.group }.entries.sortedByDescending { it.value.size }.take(maxRows)
            .map { it.key to it.value.take(40) }
        return listOfNotNull(favs.takeIf { it.isNotEmpty() }?.let { "Favourites" to it }) + groups
    }
}
