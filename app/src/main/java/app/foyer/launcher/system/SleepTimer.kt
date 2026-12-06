package app.foyer.launcher.system

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import app.foyer.launcher.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Turns the TV off after a set time, whatever app is on screen. The Home button service puts
 * the TV to sleep the way the power button does; without it, Pro mode's debugging key sends
 * the remote's sleep key. Froyer stays running in the background through either one.
 */
object SleepTimer {

    val choices = listOf(15, 30, 45, 60, 90, 120)

    private val _endsAt = MutableStateFlow(0L)
    /** Wall-clock time the TV turns off, or 0 when the timer is off. */
    val endsAt: StateFlow<Long> = _endsAt

    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private var app: Context? = null

    private val warn = Runnable {
        app?.let { Toast.makeText(it, "The TV turns off in 1 minute. Open Quick settings in Froyer to keep watching.", Toast.LENGTH_LONG).show() }
    }
    private val fire = Runnable {
        val ctx = app ?: return@Runnable
        _endsAt.value = 0L
        Prefs(ctx).sleepAt = 0L
        sleepNow(ctx)
    }

    /** Re-arms a timer that was running when Froyer's process restarted. */
    fun init(context: Context, prefs: Prefs) {
        app = context.applicationContext
        val at = prefs.sleepAt
        if (at > System.currentTimeMillis() + 5_000) arm(at) else if (at != 0L) prefs.sleepAt = 0L
    }

    /** Starts a timer of [minutes], or turns it off for 0. */
    fun set(context: Context, prefs: Prefs, minutes: Int) {
        app = context.applicationContext
        handler.removeCallbacks(warn)
        handler.removeCallbacks(fire)
        if (minutes <= 0) {
            prefs.sleepAt = 0L
            _endsAt.value = 0L
            return
        }
        val at = System.currentTimeMillis() + minutes * 60_000L
        prefs.sleepAt = at
        arm(at)
    }

    private fun arm(at: Long) {
        _endsAt.value = at
        val left = at - System.currentTimeMillis()
        if (left > 70_000) handler.postDelayed(warn, left - 60_000)
        handler.postDelayed(fire, left.coerceAtLeast(0))
    }

    /**
     * The next choice when the timer button is pressed: off, 15, 30 … 120, then off again. A
     * running timer counts as the choice it started from (14 minutes left is still "15").
     */
    fun next(minutesLeft: Int?): Int {
        if (minutesLeft == null) return choices.first()
        val current = choices.indexOfFirst { it >= minutesLeft }
        return if (current < 0) 0 else choices.getOrElse(current + 1) { 0 }
    }

    /** Whether this TV lets Froyer turn it off. */
    fun available(context: Context, prefs: Prefs): Boolean =
        HomeRedirectService.running || prefs.adbTrusted

    fun sleepNow(context: Context) {
        if (HomeRedirectService.sleep()) return
        val prefs = Prefs(context)
        if (prefs.adbTrusted) CoroutineScope(Dispatchers.IO).launch { ProMode.sleep(context) }
    }
}
