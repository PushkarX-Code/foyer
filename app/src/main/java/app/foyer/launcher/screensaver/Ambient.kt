package app.foyer.launcher.screensaver

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import app.foyer.launcher.FoyerApp
import app.foyer.launcher.data.TmdbImages
import app.foyer.launcher.perf.Tier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

/** What the screensaver shows. */
enum class AmbientStyle(val label: String) {
    NATURE("Nature"), SPACE("Space"), FILMS("Films and series"), PHOTOS("Your photos"), CLOCK("Clock only");

    companion object {
        fun parse(s: String?) = entries.firstOrNull { it.name == s } ?: NATURE
    }
}

/** One picture: [model] is a URL or a content URI; [credit] is shown in the corner when the licence asks for it. */
data class Slide(val model: Any, val title: String, val credit: String)

/** Current weather, already in words. */
data class Weather(val temperature: Int, val condition: String, val place: String)

/**
 * Pictures and weather for the screensaver. Nature and space come from Wikimedia Commons'
 * featured pictures (free licences, credited on screen); films from the artwork Froyer already
 * has; your photos from the TV's storage and USB drives; weather from Open-Meteo (no account).
 */
object Ambient {

    private const val DAY = 24 * 3600_000L

    suspend fun slides(app: FoyerApp, style: AmbientStyle): List<Slide> = when (style) {
        AmbientStyle.NATURE -> commons(app, "Featured_pictures_of_landscapes")
        AmbientStyle.SPACE -> commons(app, "Featured_pictures_of_astronomy")
        AmbientStyle.FILMS -> films(app)
        AmbientStyle.PHOTOS -> photos(app)
        AmbientStyle.CLOCK -> emptyList()
    }.shuffled()

    /** A picture for the settings preview, from what's already downloaded (never waits on the network). */
    suspend fun preview(app: FoyerApp, style: AmbientStyle): Any? = withContext(Dispatchers.IO) {
        when (style) {
            AmbientStyle.NATURE, AmbientStyle.SPACE -> {
                val cat = if (style == AmbientStyle.NATURE) "Featured_pictures_of_landscapes" else "Featured_pictures_of_astronomy"
                app.cacheDir.listFiles()?.firstOrNull { it.name.startsWith("ambient_$cat") }
                    ?.let { parseCommons(it.readText()).firstOrNull()?.model }
                    ?: commons(app, cat).firstOrNull()?.model
            }
            AmbientStyle.FILMS -> app.tmdb.cached().firstOrNull()?.let { TmdbImages.url(it.backdrop, "w780") }
            AmbientStyle.PHOTOS -> photos(app).firstOrNull()?.model
            AmbientStyle.CLOCK -> null
        }
    }

    /** Featured pictures in one Commons category, landscape-shaped, cached for a day. */
    private suspend fun commons(app: FoyerApp, category: String): List<Slide> = withContext(Dispatchers.IO) {
        val width = if (app.profile?.tier == Tier.LITE || (app.profile?.panelWidth ?: 1920) <= 1366) 1366 else 1920
        val cache = File(app.cacheDir, "ambient_${category}_$width.json")
        val json = if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < DAY) {
            cache.readText()
        } else {
            val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=categorymembers" +
                "&gcmtitle=Category:$category&gcmtype=file&gcmlimit=100&gcmsort=timestamp&gcmdir=desc" +
                "&prop=imageinfo&iiprop=url|extmetadata|size&iiurlwidth=$width" +
                "&iiextmetadatafilter=Artist|LicenseShortName|ObjectName&format=json&formatversion=2"
            runCatching { get(app.http, url).also { cache.writeText(it) } }.getOrNull()
                ?: cache.takeIf { it.exists() }?.readText() ?: return@withContext emptyList()
        }
        parseCommons(json)
    }

    /** Commons API JSON → slides. Panoramas and portrait pictures are skipped: they'd be cropped badly. */
    fun parseCommons(json: String): List<Slide> = runCatching {
        val pages = JSONObject(json).getJSONObject("query").getJSONArray("pages")
        (0 until pages.length()).mapNotNull { i ->
            val info = pages.getJSONObject(i).optJSONArray("imageinfo")?.optJSONObject(0) ?: return@mapNotNull null
            val w = info.optInt("width"); val h = info.optInt("height")
            if (h == 0 || w.toFloat() / h !in 1.3f..2.1f) return@mapNotNull null
            val url = info.optString("thumburl").ifBlank { return@mapNotNull null }
            val meta = info.optJSONObject("extmetadata")
            fun m(key: String) = stripHtml(meta?.optJSONObject(key)?.optString("value").orEmpty())
            val title = m("ObjectName").replace(Regex("^\\d{6,8}[ _-]*"), "").trim()
            val credit = listOf(m("Artist"), m("LicenseShortName")).filter { it.isNotBlank() }.joinToString(", ")
            Slide(url, title, if (credit.isBlank()) "Wikimedia Commons" else "Photo: $credit")
        }
    }.getOrDefault(emptyList())

    fun stripHtml(s: String) = s.replace(Regex("<[^>]*>"), "").replace("&amp;", "&").replace("&nbsp;", " ").replace(Regex("\\s+"), " ").trim()

    private suspend fun films(app: FoyerApp): List<Slide> = withContext(Dispatchers.IO) {
        val size = app.profile?.heroImageSize ?: "w1280"
        val titles = app.tmdb.cached() + listOf("movie", "tv").flatMap { type ->
            runCatching {
                val arr = JSONArray(File(app.cacheDir, "browse_$type.json").readText())
                (0 until arr.length()).flatMap { app.tmdb.parse(arr.getJSONObject(it).getJSONArray("items")) }
            }.getOrDefault(emptyList())
        }
        titles.distinctBy { it.backdrop }.map { Slide(TmdbImages.url(it.backdrop, size), it.name, "") }
    }

    fun photosAllowed(context: Context): Boolean = context.checkSelfPermission(photosPermission) == PackageManager.PERMISSION_GRANTED

    val photosPermission: String
        get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

    /** Landscape photos on the TV and any connected USB drive, newest first. */
    private suspend fun photos(context: Context): List<Slide> = withContext(Dispatchers.IO) {
        if (!photosAllowed(context)) return@withContext emptyList()
        val out = ArrayList<Slide>()
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val cols = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.WIDTH, MediaStore.Images.Media.HEIGHT)
        runCatching {
            context.contentResolver.query(uri, cols, null, null, "${MediaStore.Images.Media.DATE_ADDED} DESC")?.use { c ->
                while (c.moveToNext() && out.size < 300) {
                    val w = c.getInt(1); val h = c.getInt(2)
                    if (w in 1 until h) continue // portrait
                    out += Slide(ContentUris.withAppendedId(uri, c.getLong(0)), "", "")
                }
            }
        }
        out
    }

    /** Weather for [city] (looked up once, then cached), or null without a city or connection. */
    suspend fun weather(app: FoyerApp, city: String): Weather? = withContext(Dispatchers.IO) {
        if (city.isBlank()) return@withContext null
        runCatching {
            val prefs = app.prefs
            if (prefs.weatherPlaceFor != city) {
                val q = URLEncoder.encode(city.trim(), "UTF-8")
                val r = JSONObject(get(app.http, "https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=en"))
                    .getJSONArray("results").getJSONObject(0)
                prefs.weatherPlace = "${r.getDouble("latitude")},${r.getDouble("longitude")},${r.getString("name")}"
                prefs.weatherPlaceFor = city
            }
            val (lat, lon, name) = prefs.weatherPlace.split(',', limit = 3)
            val cur = JSONObject(get(app.http, "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code"))
                .getJSONObject("current")
            Weather(Math.round(cur.getDouble("temperature_2m")).toInt(), condition(cur.getInt("weather_code")), name)
        }.getOrNull()
    }

    /** WMO weather codes as Open-Meteo reports them, in plain words. */
    fun condition(code: Int): String = when (code) {
        0 -> "Clear"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        in 51..57 -> "Drizzle"
        in 61..67 -> "Rain"
        in 71..77 -> "Snow"
        in 80..82 -> "Showers"
        85, 86 -> "Snow showers"
        in 95..99 -> "Thunderstorm"
        else -> ""
    }

    private fun get(http: OkHttpClient, url: String): String =
        http.newCall(Request.Builder().url(url).build()).execute().use { r ->
            check(r.isSuccessful) { "HTTP ${r.code}" }
            r.body!!.string()
        }
}
