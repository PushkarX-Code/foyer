package app.foyer.launcher.data

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * A person who uses this TV. Each one keeps their own My List, For you, recent apps, app order
 * and Home rows. A Kids profile sees only the apps a parent chose and kid-safe titles.
 */
data class Profile(
    val id: String,
    val name: String,
    /** Index into [Profiles.colours]. */
    val colour: Int = 0,
    /** Which face the avatar shows: 0 until [Profiles.FACES], or [Profiles.KIDS_FACE]. */
    val face: Int = 0,
    val kids: Boolean = false,
    /** Kids only: the apps this profile may open. */
    val apps: Set<String> = emptySet(),
    /** Kids only: minutes a day, 0 for no limit. */
    val limitMinutes: Int = 0,
    /** Kids only: minute of the day the TV locks until 6 am, or -1 for none. */
    val bedtime: Int = -1,
)

/** Why a Kids profile can't watch right now. */
enum class KidsLock { NONE, LIMIT, BEDTIME }

object Profiles {
    const val MAIN = "main"
    const val MAX = 5
    const val FACES = 12
    /** The KIDS wordmark instead of a face. */
    const val KIDS_FACE = 99
    /** Bedtime lasts until this minute of the day (6 am). */
    private const val MORNING = 6 * 60

    /** Colour fields for avatars, in the same style as the tool tiles: two blobs on a dark base. */
    val colours = listOf(
        Triple(0xFF3A7BFF, 0xFF00C2FF, 0xFF0B1E4A),
        Triple(0xFFFF4FA3, 0xFFFFB13B, 0xFF331126),
        Triple(0xFF00D4A0, 0xFF3A7BFF, 0xFF062A33),
        Triple(0xFFFF7A59, 0xFFB15CFF, 0xFF231233),
        Triple(0xFFFFC83D, 0xFFFF6B3D, 0xFF2E1A08),
        Triple(0xFF8B5CFF, 0xFF4FD1FF, 0xFF16123A),
        Triple(0xFF4ADE80, 0xFFFACC15, 0xFF0F2A14),
        Triple(0xFFEF4444, 0xFFF97316, 0xFF2A0C0C),
    )

    val limits = listOf(0, 30, 60, 90, 120, 180)
    val bedtimes = listOf(-1, 19 * 60 + 30, 20 * 60, 20 * 60 + 30, 21 * 60, 21 * 60 + 30, 22 * 60)

    fun default(name: String = "Me") = Profile(MAIN, name, 0)

    /** Kid-safe apps a new Kids profile may open from the start (YouTube Kids, on TV and phone builds). */
    val kidApps = listOf("com.google.android.youtube.tvkids", "com.google.android.apps.youtube.kids")

    /** The Kids profile every TV starts with: KIDS avatar, kid-safe apps only, kid-rated titles. */
    fun defaultKids(installed: (String) -> Boolean) =
        Profile("kids", "Kids", colour = 1, face = KIDS_FACE, kids = true, apps = kidApps.filter(installed).toSet())

    /** "Who's watching?" appears on start and wake only when there's a choice to make. */
    fun asksOnWake(list: List<Profile>, current: Profile) = list.count { !it.kids } >= 2 || current.kids

    fun fromJson(text: String?): List<Profile> {
        val arr = runCatching { JSONArray(text ?: "[]") }.getOrDefault(JSONArray())
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val apps = o.optJSONArray("apps")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }.orEmpty()
            Profile(
                o.optString("id").ifBlank { return@mapNotNull null }, o.optString("name", "Me"), o.optInt("colour"),
                o.optInt("face", o.optInt("colour") % FACES), o.optBoolean("kids"), apps, o.optInt("limit"), o.optInt("bedtime", -1),
            )
        }.distinctBy { it.id }
        // There is always a main profile, and it is never a Kids one: it owns Settings.
        val main = list.firstOrNull { it.id == MAIN }?.copy(kids = false) ?: default()
        return listOf(main) + list.filter { it.id != MAIN }
    }

    fun toJson(list: List<Profile>): String = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().put("id", p.id).put("name", p.name).put("colour", p.colour).put("face", p.face).put("kids", p.kids)
                .put("apps", JSONArray(p.apps.sorted())).put("limit", p.limitMinutes).put("bedtime", p.bedtime))
        }
    }.toString()

    fun newId(existing: List<Profile>): String {
        var n = existing.size
        while (existing.any { it.id == "p$n" }) n++
        return "p$n"
    }

    /** The next colour no one is using yet. */
    fun nextColour(existing: List<Profile>): Int =
        colours.indices.firstOrNull { c -> existing.none { it.colour == c } } ?: (existing.size % colours.size)

    fun nextFace(existing: List<Profile>): Int =
        (0 until FACES).firstOrNull { f -> existing.none { it.face == f } } ?: (existing.size % FACES)

    fun hashPin(pin: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray()).joinToString("") { "%02x".format(it) }

    fun lock(p: Profile, usedMinutes: Int, minuteOfDay: Int): KidsLock {
        if (!p.kids) return KidsLock.NONE
        if (p.bedtime >= 0 && (minuteOfDay >= p.bedtime || minuteOfDay < MORNING)) return KidsLock.BEDTIME
        if (p.limitMinutes > 0 && usedMinutes >= p.limitMinutes) return KidsLock.LIMIT
        return KidsLock.NONE
    }

    /** Minutes left today, or null when there's no limit. */
    fun minutesLeft(p: Profile, usedMinutes: Int): Int? =
        if (!p.kids || p.limitMinutes <= 0) null else (p.limitMinutes - usedMinutes).coerceAtLeast(0)

    fun limitLabel(min: Int) = when {
        min <= 0 -> "No limit"
        min % 60 == 0 -> "${min / 60} h"
        min > 60 -> "${min / 60} h ${min % 60} min"
        else -> "$min min"
    }

    fun timeLabel(minuteOfDay: Int): String {
        if (minuteOfDay < 0) return "Off"
        val h = minuteOfDay / 60
        val m = minuteOfDay % 60
        return "${if (h % 12 == 0) 12 else h % 12}:${"%02d".format(m)} ${if (h < 12) "AM" else "PM"}"
    }
}
