package app.foyer.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** One way to watch a title: which app, how, and the link that opens it there. */
data class Offer(val service: String, val app: String, val kind: String, val deeplink: String?, val web: String?)

/**
 * Opens a film or series at its own page inside the streaming app, not just the app's home.
 * JustWatch's public GraphQL lists every offer for a title with an Android TV deep link (the same
 * links its own TV app uses); couch-tv (MIT) showed the query.
 */
object JustWatch {

    private const val URL = "https://apis.justwatch.com/graphql"
    private const val OFFER = "monetizationType deeplinkURL(platform: ANDROID_TV) standardWebURL package { clearName technicalName }"
    private val QUERY = """
        query(${'$'}country: Country!, ${'$'}language: Language!, ${'$'}first: Int!, ${'$'}filter: TitleFilter) {
          popularTitles(country: ${'$'}country, first: ${'$'}first, filter: ${'$'}filter) {
            edges { node { id objectType
              content(country: ${'$'}country, language: ${'$'}language) { title originalReleaseYear }
              offers(country: ${'$'}country, platform: ANDROID_TV) { $OFFER } } } } }
    """.trimIndent()

    private val cache = HashMap<String, List<Offer>>()

    suspend fun offers(http: OkHttpClient, title: Title, region: String): List<Offer> = withContext(Dispatchers.IO) {
        val key = "${title.type}:${title.id}:$region"
        cache[key]?.let { return@withContext it }
        val body = JSONObject()
            .put("query", QUERY)
            .put("variables", JSONObject()
                .put("country", region).put("language", "en").put("first", 5)
                .put("filter", JSONObject()
                    .put("searchQuery", title.name)
                    .put("objectTypes", JSONArray().put(if (title.type == "movie") "MOVIE" else "SHOW"))))
        val json = http.newCall(
            Request.Builder().url(URL).post(body.toString().toRequestBody("application/json".toMediaType())).build(),
        ).execute().use { r -> check(r.isSuccessful) { "JustWatch ${r.code}" }; r.body!!.string() }
        parse(json, title.name, title.year.toIntOrNull()).also { cache[key] = it }
    }

    /** The best match for [name] and [year] in a JustWatch reply, with its offers. */
    fun parse(json: String, name: String, year: Int?): List<Offer> {
        val edges = JSONObject(json).optJSONObject("data")?.optJSONObject("popularTitles")?.optJSONArray("edges") ?: return emptyList()
        val nodes = (0 until edges.length()).mapNotNull { edges.optJSONObject(it)?.optJSONObject("node") }
        fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")
        fun yearOf(n: JSONObject) = n.optJSONObject("content")?.optInt("originalReleaseYear")
        fun titleOf(n: JSONObject) = n.optJSONObject("content")?.optString("title").orEmpty()
        val node = nodes.firstOrNull { norm(titleOf(it)) == norm(name) && (year == null || kotlin.math.abs((yearOf(it) ?: 0) - year) <= 1) }
            ?: nodes.firstOrNull { norm(titleOf(it)) == norm(name) }
            ?: return emptyList()
        val offers = node.optJSONArray("offers") ?: return emptyList()
        return (0 until offers.length()).mapNotNull { i ->
            val o = offers.optJSONObject(i) ?: return@mapNotNull null
            val pkg = o.optJSONObject("package") ?: return@mapNotNull null
            Offer(
                service = pkg.optString("clearName"),
                app = pkg.optString("technicalName"),
                kind = o.optString("monetizationType"),
                deeplink = o.optString("deeplinkURL").takeIf { it.isNotBlank() && it != "null" },
                web = o.optString("standardWebURL").takeIf { it.isNotBlank() && it != "null" },
            )
        }
    }

    /**
     * An intent that opens the title inside the installed app [pkg], or null to fall back to
     * opening the app. Subscription and free offers come before rentals.
     */
    fun intentFor(context: Context, offers: List<Offer>, pkg: String): Intent? {
        val order = listOf("FLATRATE", "FREE", "ADS", "FAST", "RENT", "BUY")
        val pm = context.packageManager
        for (o in offers.sortedBy { order.indexOf(it.kind).let { i -> if (i < 0) 99 else i } }) {
            val deep = o.deeplink?.let { runCatching { Intent.parseUri(it, Intent.URI_INTENT_SCHEME) }.getOrNull() }
            if (deep != null && (deep.`package` == pkg || deep.component?.packageName == pkg)) {
                if (deep.resolveActivity(pm) != null) return deep.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val web = o.web ?: continue
            val host = Uri.parse(web).host.orEmpty()
            if (!webBelongsTo(host, pkg)) continue
            // Netflix only opens the title page (not its home) when the link says where it came from.
            val url = if ("netflix" in host && "source=" !in web) web + (if ('?' in web) "&" else "?") + "source=30" else web
            val view = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (view.resolveActivity(pm) != null) return view
        }
        return null
    }

    /** Whether a web link's site is the service whose TV app is [pkg]. */
    fun webBelongsTo(host: String, pkg: String): Boolean {
        val service = Services.all.firstOrNull { pkg in it.packages } ?: return false
        val h = host.lowercase()
        return service.match.any { m -> m.replace(" ", "").replace("+", "plus").let { it in h.replace(".", "") } } ||
            (service.label == "Prime Video" && ("primevideo" in h || "amazon" in h)) ||
            (service.label == "JioHotstar" && ("hotstar" in h || "jiocinema" in h))
    }
}
