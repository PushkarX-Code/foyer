package app.foyer.launcher.system

import android.content.Context
import android.os.SystemClock
import app.foyer.launcher.data.Apps
import app.foyer.launcher.data.Prefs

/** What the TV shows when it turns on. */
sealed interface StartTarget {
    data object Home : StartTarget
    data class App(val pkg: String) : StartTarget
    data class Input(val id: String) : StartTarget

    fun encode(): String = when (this) {
        Home -> "home"
        is App -> "app:$pkg"
        is Input -> "input:$id"
    }

    companion object {
        fun parse(s: String?): StartTarget = when {
            s == null -> Home
            s.startsWith("app:") && s.length > 4 -> App(s.removePrefix("app:"))
            s.startsWith("input:") && s.length > 6 -> Input(s.removePrefix("input:"))
            else -> Home
        }
    }
}

/**
 * Opens the chosen app or input when the TV starts or wakes from standby. It acts once per
 * start: at the first Home after a boot, or when Home appears within a few seconds of the
 * screen turning on.
 */
object Startup {

    /** When the screen last turned on (elapsed realtime), or 0 once handled. */
    @Volatile var screenOnAt = 0L

    /** True the first time it is asked after each boot. [bootedAt] is wall-clock boot time. */
    fun firstSinceBoot(prefs: Prefs, bootedAt: Long = System.currentTimeMillis() - SystemClock.elapsedRealtime()): Boolean {
        if (kotlin.math.abs(bootedAt - prefs.lastBoot) < 60_000) return false
        prefs.lastBoot = bootedAt
        return true
    }

    /** Home just appeared: should the start-up target open now? */
    fun shouldOpen(prefs: Prefs): Boolean {
        val boot = firstSinceBoot(prefs)
        val woke = screenOnAt != 0L && SystemClock.elapsedRealtime() - screenOnAt < 12_000
        screenOnAt = 0L
        return boot || woke
    }

    /** Opens [target]; returns false when there is nothing to open (Froyer Home). */
    fun open(context: Context, target: StartTarget): Boolean = when (target) {
        StartTarget.Home -> false
        is StartTarget.App -> Apps.launch(context, target.pkg)
        is StartTarget.Input -> SystemSettings.inputs(context).firstOrNull { it.id == target.id }
            ?.let { SystemSettings.openInput(context, it) } ?: false
    }
}
