package app.foyer.launcher.data

import org.json.JSONArray
import org.json.JSONObject

/** A row of apps the user made, such as "Kids" or "Music". */
data class AppRow(val name: String, val pkgs: List<String>)

/** App order, custom rows and recently used apps. Pure functions, so they are tested without a TV. */
object Arrange {

    /** [apps] in the user's saved order; apps not placed yet keep their default position after them. */
    fun <T> order(apps: List<T>, saved: List<String>, pkg: (T) -> String): List<T> {
        val byPkg = apps.associateBy(pkg)
        val placed = saved.distinct().mapNotNull { byPkg[it] }
        val seen = placed.map(pkg).toSet()
        return placed + apps.filter { pkg(it) !in seen }
    }

    /** Moves [pkg] by [delta] places, stopping at either end. */
    fun move(order: List<String>, pkg: String, delta: Int): List<String> {
        val from = order.indexOf(pkg)
        if (from < 0) return order
        val to = (from + delta).coerceIn(0, order.lastIndex)
        if (to == from) return order
        return order.toMutableList().apply { removeAt(from); add(to, pkg) }
    }

    fun toFront(order: List<String>, pkg: String): List<String> = listOf(pkg) + order.filter { it != pkg }

    /** Adds or removes [pkg] in the row called [name]; a row left empty is deleted. */
    fun toggleInRow(rows: List<AppRow>, name: String, pkg: String): List<AppRow> {
        val existing = rows.firstOrNull { it.name == name }
            ?: return rows + AppRow(name, listOf(pkg))
        val pkgs = if (pkg in existing.pkgs) existing.pkgs - pkg else existing.pkgs + pkg
        return if (pkgs.isEmpty()) rows.filter { it.name != name }
        else rows.map { if (it.name == name) it.copy(pkgs = pkgs) else it }
    }

    fun rowsToJson(rows: List<AppRow>): String = JSONArray().apply {
        rows.forEach { r -> put(JSONObject().put("name", r.name).put("pkgs", JSONArray(r.pkgs))) }
    }.toString()

    fun rowsFromJson(json: String): List<AppRow> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val p = o.getJSONArray("pkgs")
            AppRow(o.getString("name"), (0 until p.length()).map { p.getString(it) })
        }.filter { it.name.isNotBlank() && it.pkgs.isNotEmpty() }
    }.getOrDefault(emptyList())

    /** Records that [pkg] was opened at [now]; keeps the 20 most recent. */
    fun recordLaunch(json: String, pkg: String, now: Long): String {
        val map = launchesFromJson(json).toMutableMap()
        map[pkg] = now
        val kept = map.entries.sortedByDescending { it.value }.take(20)
        return JSONObject().apply { kept.forEach { put(it.key, it.value) } }.toString()
    }

    fun launchesFromJson(json: String): Map<String, Long> = runCatching {
        val o = JSONObject(json)
        o.keys().asSequence().associateWith { o.getLong(it) }
    }.getOrDefault(emptyMap())

    /**
     * Recently used apps, newest first: apps opened from Froyer, plus the TV's own app history
     * when Froyer may read it. Only apps in [visible] are returned.
     */
    fun <T> recents(launches: Map<String, Long>, usage: Map<String, Long>, visible: List<T>, pkg: (T) -> String, limit: Int = 8): List<T> {
        val last = HashMap<String, Long>(launches)
        usage.forEach { (p, t) -> if (t > (last[p] ?: 0L)) last[p] = t }
        val byPkg = visible.associateBy(pkg)
        return last.entries.filter { it.value > 0 }.sortedByDescending { it.value }
            .mapNotNull { byPkg[it.key] }.take(limit)
    }
}
