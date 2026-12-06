package app.foyer.launcher.system

import android.content.Context
import android.content.SharedPreferences
import app.foyer.launcher.BuildConfig

/**
 * Keeps the TV usable if Froyer starts crashing. Every crash is written down before the
 * process dies; two crashes within a minute put Froyer in safe mode, which stops it taking
 * over Home (the TV's own home screen stays) and shows a minimal screen when Froyer is opened.
 * A new version clears safe mode, and so does a few minutes of running without trouble.
 */
class CrashGuard(context: Context) {

    private val sp: SharedPreferences = context.getSharedPreferences("crash_guard", Context.MODE_PRIVATE)

    val safeMode: Boolean get() = sp.getBoolean(KEY_SAFE, false)

    /** Short description of the last crash for the compatibility report, e.g. "IllegalStateException at HomeViewModel". */
    val lastCrash: String? get() = sp.getString(KEY_LAST, null)

    /** Installs the handler and decides on safe mode. Call first thing in Application.onCreate. */
    fun install(now: Long = System.currentTimeMillis()) {
        // A newer build is a fresh start: the crash it would fix shouldn't keep Froyer benched.
        if (sp.getInt(KEY_VERSION, -1) != BuildConfig.VERSION_CODE) {
            sp.edit().clear().putInt(KEY_VERSION, BuildConfig.VERSION_CODE).commit()
        }
        if (!safeMode && shouldEnterSafeMode(crashTimes(), now)) sp.edit().putBoolean(KEY_SAFE, true).commit()

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { record(error, System.currentTimeMillis()) }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Froyer has been running without trouble long enough to forget earlier crashes. */
    fun markStable() {
        if (!safeMode) sp.edit().remove(KEY_TIMES).apply()
    }

    /** The user chose "Try again" on the safe-mode screen. */
    fun leaveSafeMode() {
        sp.edit().putBoolean(KEY_SAFE, false).remove(KEY_TIMES).commit()
    }

    private fun record(error: Throwable, now: Long) {
        val times = (crashTimes() + now).takeLast(5)
        // commit(), not apply(): the process is about to die.
        sp.edit()
            .putString(KEY_TIMES, times.joinToString(","))
            .putString(KEY_LAST, describe(error))
            .commit()
    }

    private fun crashTimes(): List<Long> =
        sp.getString(KEY_TIMES, null)?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty()

    companion object {
        private const val KEY_SAFE = "safe_mode"
        private const val KEY_TIMES = "crash_times"
        private const val KEY_LAST = "last_crash"
        private const val KEY_VERSION = "version"

        /** Two crashes within a minute of each other, the latest in the last ten minutes. */
        fun shouldEnterSafeMode(times: List<Long>, now: Long): Boolean {
            val recent = times.filter { now - it < 10 * 60_000 }.sorted()
            return recent.zipWithNext().any { (a, b) -> b - a < 60_000 }
        }

        /** Exception type and the first Froyer frame; no messages, which can hold personal data. */
        fun describe(error: Throwable): String {
            val root = generateSequence(error) { it.cause }.last()
            val frame = root.stackTrace.firstOrNull { it.className.startsWith("app.foyer") }
                ?: root.stackTrace.firstOrNull()
            val where = frame?.let { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" } ?: "unknown"
            return "${root.javaClass.simpleName} at $where"
        }
    }
}
