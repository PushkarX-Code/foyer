package app.foyer.launcher.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Saves everything a person set up (profiles, PIN, My List, app order and rows, every setting)
 * to one file, and puts it back on this or another TV. Things that only make sense on the TV
 * they came from (Pro mode, clean-up, debugging trust, today's Kids time) are left out.
 */
object Backup {
    const val FOLDER = "Froyer"
    private const val PREFIX = "froyer-backup-"

    /** Keys tied to one TV, never copied. */
    val skip = setOf(
        "tier", "adb_trusted", "last_update_check", "last_boot", "pro_disabled", "cleaned",
        "kids_locked", "kids_grant_until", "used_day", "used_minutes", "onboarded",
    )

    /** The settings files Froyer keeps: the main one and one per extra profile. */
    fun fileNames(prefs: Prefs): List<String> =
        listOf("foyer") + Profiles.fromJson(prefs.profiles).filter { it.id != Profiles.MAIN }.map { "foyer_p_${it.id}" }

    fun export(files: Map<String, Map<String, *>>, madeAt: Long): JSONObject {
        val out = JSONObject()
        files.forEach { (name, values) ->
            val o = JSONObject()
            values.forEach { (k, v) ->
                if (k in skip || v == null) return@forEach
                o.put(k, when (v) {
                    is Boolean -> JSONObject().put("b", v)
                    is Int -> JSONObject().put("i", v)
                    is Long -> JSONObject().put("l", v)
                    is Float -> JSONObject().put("f", v.toDouble())
                    is String -> JSONObject().put("s", v)
                    is Set<*> -> JSONObject().put("set", JSONArray(v.map { it.toString() }))
                    else -> return@forEach
                })
            }
            out.put(name, o)
        }
        return JSONObject().put("app", "froyer").put("version", 1).put("made", madeAt).put("files", out)
    }

    /** Reads a backup back into (file name to key/value) pairs, or null when it isn't one. */
    fun parse(text: String): Map<String, Map<String, Any>>? = runCatching {
        val root = JSONObject(text)
        if (root.optString("app") != "froyer") return null
        val files = root.getJSONObject("files")
        files.keys().asSequence().filter { it == "foyer" || it.startsWith("foyer_p_") }.associateWith { name ->
            val o = files.getJSONObject(name)
            o.keys().asSequence().filter { it !in skip }.mapNotNull { k ->
                val v = o.getJSONObject(k)
                val value: Any? = when {
                    v.has("b") -> v.getBoolean("b")
                    v.has("i") -> v.getInt("i")
                    v.has("l") -> v.getLong("l")
                    v.has("f") -> v.getDouble("f").toFloat()
                    v.has("s") -> v.getString("s")
                    v.has("set") -> v.getJSONArray("set").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                    else -> null
                }
                value?.let { k to it }
            }.toMap()
        }
    }.getOrNull()

    /** Where backups go: the first USB drive if one is plugged in, otherwise the TV's Download folder. */
    fun folder(context: Context): File {
        val usb = Files.volumes(context).firstOrNull { it.removable }?.root
        val base = usb ?: android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
        return File(base, FOLDER)
    }

    /** The newest backup on any drive, USB first. */
    fun latest(context: Context): File? {
        val dirs = Files.volumes(context).sortedByDescending { it.removable }.map { File(it.root, FOLDER) } +
            File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), FOLDER)
        return dirs.distinct().flatMap { d -> d.listFiles { f -> f.name.startsWith(PREFIX) && f.name.endsWith(".json") }?.toList().orEmpty() }
            .maxByOrNull { it.lastModified() }
    }

    fun save(context: Context, prefs: Prefs, now: Long = System.currentTimeMillis()): File {
        val files = fileNames(prefs).associateWith { context.getSharedPreferences(it, Context.MODE_PRIVATE).all }
        val dir = folder(context).apply { mkdirs() }
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.US).format(java.util.Date(now))
        return File(dir, "$PREFIX$stamp.json").apply { writeText(export(files, now).toString(2)) }
    }

    /** Replaces this TV's settings with the backup's. Returns false when the file isn't a Froyer backup. */
    fun restore(context: Context, file: File): Boolean {
        val data = parse(file.readText()) ?: return false
        data.forEach { (name, values) ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit(commit = true) {
                // Keep this TV's own keys, replace the rest.
                val keep = context.getSharedPreferences(name, Context.MODE_PRIVATE).all.filterKeys { it in skip }
                clear()
                keep.forEach { (k, v) -> put(k, v) }
                values.forEach { (k, v) -> put(k, v) }
            }
        }
        return true
    }

    private fun SharedPreferences.Editor.put(k: String, v: Any?) {
        when (v) {
            is Boolean -> putBoolean(k, v)
            is Int -> putInt(k, v)
            is Long -> putLong(k, v)
            is Float -> putFloat(k, v)
            is String -> putString(k, v)
            is Set<*> -> putStringSet(k, v.map { it.toString() }.toSet())
        }
    }
}
