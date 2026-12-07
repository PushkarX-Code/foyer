package app.foyer.launcher.data

import android.content.Context
import androidx.core.content.edit
import app.foyer.launcher.perf.Tier

class Prefs(private val context: Context) {
    private val sp = context.getSharedPreferences("foyer", Context.MODE_PRIVATE)

    /* ---------- Profiles ---------- */

    /** The person using the TV now. Settings marked per profile below are kept separately for each. */
    var profileId: String
        get() = sp.getString("profile", Profiles.MAIN) ?: Profiles.MAIN
        set(value) { sp.edit { putString("profile", value) }; ps = profileFile(value) }

    /** Per-profile settings. The main profile keeps the original file, so nothing is lost on update. */
    private var ps = profileFile(profileId)

    private fun profileFile(id: String) =
        if (id == Profiles.MAIN) sp else context.getSharedPreferences("foyer_p_$id", Context.MODE_PRIVATE)

    fun deleteProfileData(id: String) {
        if (id == Profiles.MAIN) return
        runCatching { context.getSharedPreferences("foyer_p_$id", Context.MODE_PRIVATE).edit { clear() } }
        runCatching { context.deleteSharedPreferences("foyer_p_$id") }
    }

    /** The ready-made Kids profile has been added once (it isn't re-added if deleted). */
    var kidsSeeded: Boolean
        get() = sp.getBoolean("kids_seeded", false)
        set(value) = sp.edit { putBoolean("kids_seeded", value) }

    /** "auto" (the TV's language), "en" or "hi". */
    var language: String
        get() = sp.getString("language", "auto") ?: "auto"
        set(value) = sp.edit { putString("language", value) }

    /** Remote button shortcuts, as JSON (see RemoteKeys). For the whole TV, not per profile. */
    var keyMap: String
        get() = sp.getString("key_map", "{}") ?: "{}"
        set(value) = sp.edit { putString("key_map", value) }

    /** Names and tiles people gave their apps, per profile, as JSON. */
    var appNames: String
        get() = ps.getString("app_names", "{}") ?: "{}"
        set(value) = ps.edit { putString("app_names", value) }

    var appTiles: String
        get() = ps.getString("app_tiles", "{}") ?: "{}"
        set(value) = ps.edit { putString("app_tiles", value) }

    /** Froyer was quit: the TV's own home screen stays until Froyer is opened again. */
    var quit: Boolean
        get() = sp.getBoolean("quit", false)
        set(value) = sp.edit { putBoolean("quit", value) }

    var sounds: Boolean
        get() = sp.getBoolean("sounds", true)
        set(value) = sp.edit { putBoolean("sounds", value) }

    var vibration: Boolean
        get() = sp.getBoolean("vibration", true)
        set(value) = sp.edit { putBoolean("vibration", value) }

    /** Fewer animations and still backgrounds. */
    var reduceMotion: Boolean
        get() = sp.getBoolean("reduce_motion", false)
        set(value) = sp.edit { putBoolean("reduce_motion", value) }

    var profiles: String
        get() = sp.getString("profiles", "[]") ?: "[]"
        set(value) = sp.edit { putString("profiles", value) }

    /** Parent PIN, salted and hashed; blank when none is set. */
    var pinHash: String
        get() = sp.getString("pin_hash", "") ?: ""
        set(value) = sp.edit { putString("pin_hash", value) }

    val pinSalt: String
        get() = sp.getString("pin_salt", null) ?: java.util.UUID.randomUUID().toString().also { v -> sp.edit { putString("pin_salt", v) } }

    /** A Kids profile ran out of time; only the parent PIN clears it. */
    var kidsLocked: Boolean
        get() = sp.getBoolean("kids_locked", false)
        set(value) = sp.edit { putBoolean("kids_locked", value) }

    /** Extra time a parent gave with the PIN lasts until this moment. */
    var kidsGrantUntil: Long
        get() = sp.getLong("kids_grant_until", 0L)
        set(value) = sp.edit { putLong("kids_grant_until", value) }

    /** Kids watching time today, per profile: the day (yyyymmdd) and minutes. */
    var usedDay: Int
        get() = ps.getInt("used_day", 0)
        set(value) = ps.edit { putInt("used_day", value) }

    var usedMinutes: Int
        get() = ps.getInt("used_minutes", 0)
        set(value) = ps.edit { putInt("used_minutes", value) }

    /** null means Auto. */
    var tierOverride: Tier?
        get() = sp.getString("tier", null)?.let { name -> Tier.entries.firstOrNull { it.name == name } }
        set(value) = sp.edit { putString("tier", value?.name) }

    /** The user's saved titles, newest first, as TMDB JSON. Never leaves the TV. */
    var myList: String
        get() = ps.getString("my_list", "[]") ?: "[]"
        set(value) = ps.edit { putString("my_list", value) }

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
        get() = ps.getStringSet("hidden_apps", emptySet()).orEmpty()
        set(value) = ps.edit { putStringSet("hidden_apps", value) }

    var showTitlesOnHome: Boolean
        get() = ps.getBoolean("home_titles", true)
        set(value) = ps.edit { putBoolean("home_titles", value) }

    var showAppsOnHome: Boolean
        get() = ps.getBoolean("home_apps", true)
        set(value) = ps.edit { putBoolean("home_apps", value) }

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
        get() = ps.getString("app_order", "").orEmpty().split(',').filter { it.isNotBlank() }
        set(value) = ps.edit { putString("app_order", value.joinToString(",")) }

    /** Rows the user made, as JSON (see Arrange). */
    var appRows: String
        get() = ps.getString("app_rows", "[]") ?: "[]"
        set(value) = ps.edit { putString("app_rows", value) }

    /** When each app was last opened from Froyer, as JSON. Never leaves the TV. */
    var launches: String
        get() = ps.getString("launches", "{}") ?: "{}"
        set(value) = ps.edit { putString("launches", value) }

    var showInputsOnHome: Boolean
        get() = ps.getBoolean("home_inputs", true)
        set(value) = ps.edit { putBoolean("home_inputs", value) }

    var showRecentOnHome: Boolean
        get() = ps.getBoolean("home_recent", true)
        set(value) = ps.edit { putBoolean("home_recent", value) }

    var showGamesOnHome: Boolean
        get() = ps.getBoolean("home_games", true)
        set(value) = ps.edit { putBoolean("home_games", value) }

    /** Focusing a streaming app shows that service's titles in the big preview. */
    var topShelf: Boolean
        get() = ps.getBoolean("top_shelf", true)
        set(value) = ps.edit { putBoolean("top_shelf", value) }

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
        get() = ps.getBoolean("compact", false)
        set(value) = ps.edit { putBoolean("compact", value) }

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
        get() = ps.getString("watched", "[]") ?: "[]"
        set(value) = ps.edit { putString("watched", value) }

    /** Show only films and series on services installed on this TV. */
    var onlyMine: Boolean
        get() = ps.getBoolean("only_mine", true)
        set(value) = ps.edit { putBoolean("only_mine", value) }

    /** Live channels saved as favourites, by stream address. */
    var liveFavourites: Set<String>
        get() = ps.getStringSet("live_favourites", emptySet()).orEmpty()
        set(value) = ps.edit { putStringSet("live_favourites", value) }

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
