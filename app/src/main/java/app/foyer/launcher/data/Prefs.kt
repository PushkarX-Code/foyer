package app.foyer.launcher.data

import android.content.Context
import androidx.core.content.edit
import app.foyer.launcher.perf.Tier

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("foyer", Context.MODE_PRIVATE)

    /** null means Auto. */
    var tierOverride: Tier?
        get() = sp.getString("tier", null)?.let { name -> Tier.entries.firstOrNull { it.name == name } }
        set(value) = sp.edit { putString("tier", value?.name) }

    /** The user's saved titles, newest first, as TMDB JSON. Never leaves the TV. */
    var myList: String
        get() = sp.getString("my_list", "[]") ?: "[]"
        set(value) = sp.edit { putString("my_list", value) }

    /** First-run setup has been completed or skipped. */
    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(value) = sp.edit { putBoolean("onboarded", value) }

    /** Home-button redirect is allowed to act (the accessibility service checks this). */
    var redirectEnabled: Boolean
        get() = sp.getBoolean("redirect", true)
        set(value) = sp.edit { putBoolean("redirect", value) }

    /** Packages Pro mode switched off, so Restore can switch exactly those back on. */
    var proDisabled: Set<String>
        get() = sp.getStringSet("pro_disabled", emptySet()).orEmpty()
        set(value) = sp.edit { putStringSet("pro_disabled", value) }

    var hiddenApps: Set<String>
        get() = sp.getStringSet("hidden_apps", emptySet()).orEmpty()
        set(value) = sp.edit { putStringSet("hidden_apps", value) }

    var showTitlesOnHome: Boolean
        get() = sp.getBoolean("home_titles", true)
        set(value) = sp.edit { putBoolean("home_titles", value) }

    var showAppsOnHome: Boolean
        get() = sp.getBoolean("home_apps", true)
        set(value) = sp.edit { putBoolean("home_apps", value) }

    /** Two-letter country for streaming availability; null follows the TV's language setting. */
    var regionOverride: String?
        get() = sp.getString("region", null)
        set(value) = sp.edit { putString("region", value) }

    var autoUpdateCheck: Boolean
        get() = sp.getBoolean("auto_update", true)
        set(value) = sp.edit { putBoolean("auto_update", value) }

    var lastUpdateCheck: Long
        get() = sp.getLong("last_update_check", 0L)
        set(value) = sp.edit { putLong("last_update_check", value) }

    /** Package order chosen with Move, first to last. Apps not listed follow in the default order. */
    var appOrder: List<String>
        get() = sp.getString("app_order", "").orEmpty().split(',').filter { it.isNotBlank() }
        set(value) = sp.edit { putString("app_order", value.joinToString(",")) }

    /** Rows the user made, as JSON (see Arrange). */
    var appRows: String
        get() = sp.getString("app_rows", "[]") ?: "[]"
        set(value) = sp.edit { putString("app_rows", value) }

    /** When each app was last opened from Froyer, as JSON. Never leaves the TV. */
    var launches: String
        get() = sp.getString("launches", "{}") ?: "{}"
        set(value) = sp.edit { putString("launches", value) }

    var showInputsOnHome: Boolean
        get() = sp.getBoolean("home_inputs", true)
        set(value) = sp.edit { putBoolean("home_inputs", value) }

    var showRecentOnHome: Boolean
        get() = sp.getBoolean("home_recent", true)
        set(value) = sp.edit { putBoolean("home_recent", value) }

    var showGamesOnHome: Boolean
        get() = sp.getBoolean("home_games", true)
        set(value) = sp.edit { putBoolean("home_games", value) }

    /** Focusing a streaming app shows that service's titles in the big preview. */
    var topShelf: Boolean
        get() = sp.getBoolean("top_shelf", true)
        set(value) = sp.edit { putBoolean("top_shelf", value) }

    /** What opens when the TV turns on (see StartTarget). */
    var startup: String
        get() = sp.getString("startup", "home") ?: "home"
        set(value) = sp.edit { putString("startup", value) }

    /** Wall-clock time of the boot Froyer last handled. */
    var lastBoot: Long
        get() = sp.getLong("last_boot", 0L)
        set(value) = sp.edit { putLong("last_boot", value) }

    /** When the sleep timer turns the TV off (wall clock), or 0. */
    var sleepAt: Long
        get() = sp.getLong("sleep_at", 0L)
        set(value) = sp.edit { putLong("sleep_at", value) }

    /** The TV has allowed Froyer's debugging key before, so using it shows no prompt. */
    /** Draws everything at 85% so more fits on screen. */
    var compact: Boolean
        get() = sp.getBoolean("compact", false)
        set(value) = sp.edit { putBoolean("compact", value) }

    var adbTrusted: Boolean
        get() = sp.getBoolean("adb_trusted", false)
        set(value) = sp.edit { putBoolean("adb_trusted", value) }

    /** Packages the clean-up switched off, so they can all be switched back on. */
    var cleaned: Set<String>
        get() = sp.getStringSet("cleaned", emptySet()).orEmpty()
        set(value) = sp.edit { putStringSet("cleaned", value) }

    /** Smaller artwork and no preloading, for metered or slow connections. */
    var dataSaver: Boolean
        get() = sp.getBoolean("data_saver", false)
        set(value) = sp.edit { putBoolean("data_saver", value) }

    /** Titles opened from Froyer, newest first, as TMDB JSON: the seeds for For you. Never leaves the TV. */
    var watched: String
        get() = sp.getString("watched", "[]") ?: "[]"
        set(value) = sp.edit { putString("watched", value) }

    /** Show only films and series on services installed on this TV. */
    var onlyMine: Boolean
        get() = sp.getBoolean("only_mine", true)
        set(value) = sp.edit { putBoolean("only_mine", value) }

    /** Live channels saved as favourites, by stream address. */
    var liveFavourites: Set<String>
        get() = sp.getStringSet("live_favourites", emptySet()).orEmpty()
        set(value) = sp.edit { putStringSet("live_favourites", value) }

    /** The user's own playlist link for Live, or blank. */
    var playlistUrl: String
        get() = sp.getString("playlist_url", "") ?: ""
        set(value) = sp.edit { putString("playlist_url", value) }

    var ambientStyle: String
        get() = sp.getString("ambient_style", "NATURE") ?: "NATURE"
        set(value) = sp.edit { putString("ambient_style", value) }

    var ambientClock: Boolean
        get() = sp.getBoolean("ambient_clock", true)
        set(value) = sp.edit { putBoolean("ambient_clock", value) }

    var ambientWeather: Boolean
        get() = sp.getBoolean("ambient_weather", true)
        set(value) = sp.edit { putBoolean("ambient_weather", value) }

    /** Seconds each picture stays on screen. */
    var ambientSeconds: Int
        get() = sp.getInt("ambient_seconds", 30)
        set(value) = sp.edit { putInt("ambient_seconds", value) }

    /** City for the weather, as the user typed it. */
    var weatherCity: String
        get() = sp.getString("weather_city", "") ?: ""
        set(value) = sp.edit { putString("weather_city", value) }

    /** "lat,lon,name" found for [weatherPlaceFor]. */
    var weatherPlace: String
        get() = sp.getString("weather_place", "") ?: ""
        set(value) = sp.edit { putString("weather_place", value) }

    var weatherPlaceFor: String
        get() = sp.getString("weather_place_for", "") ?: ""
        set(value) = sp.edit { putString("weather_place_for", value) }

    /** Sites opened in the browser outside private mode, newest first. Never leaves the TV. */
    var browserRecent: List<String>
        get() = sp.getString("browser_recent", "").orEmpty().split('\n').filter { it.isNotBlank() }
        set(value) = sp.edit { putString("browser_recent", value.joinToString("\n")) }
}
