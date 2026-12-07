package app.foyer.launcher.system

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import app.foyer.launcher.MainActivity
import app.foyer.launcher.data.KidsLock
import app.foyer.launcher.data.Prefs
import app.foyer.launcher.data.Profiles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Calendar

/**
 * Counts a Kids profile's watching time while the screen is on, and locks the TV at the daily
 * limit or at bedtime by bringing Froyer's "Time's up" screen to the front.
 */
object KidsClock {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private lateinit var context: Context

    private val _lock = MutableStateFlow(KidsLock.NONE)
    val lock: StateFlow<KidsLock> = _lock
    /** Minutes left today for the current Kids profile, or null. */
    private val _left = MutableStateFlow<Int?>(null)
    val left: StateFlow<Int?> = _left

    private val tick = object : Runnable {
        override fun run() {
            step(countMinute = true)
            handler.postDelayed(this, 60_000)
        }
    }

    /** The screen went off: "Who's watching?" is asked again on wake. */
    val slept = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun init(context: Context, prefs: Prefs) {
        this.context = context.applicationContext
        this.prefs = prefs
        androidx.core.content.ContextCompat.registerReceiver(this.context, object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { slept.tryEmit(Unit) }
        }, android.content.IntentFilter(Intent.ACTION_SCREEN_OFF), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        handler.removeCallbacks(tick)
        step(countMinute = false)
        handler.postDelayed(tick, 60_000)
    }

    /** Re-check now, for example after switching profile or changing a limit. */
    fun refresh() { if (::prefs.isInitialized) step(countMinute = false) }

    private fun today(c: Calendar) = c.get(Calendar.YEAR) * 10_000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)

    private fun step(countMinute: Boolean) {
        val p = Profiles.fromJson(prefs.profiles).firstOrNull { it.id == prefs.profileId }
        if (p == null || !p.kids) {
            _lock.value = KidsLock.NONE; _left.value = null
            if (prefs.kidsLocked) prefs.kidsLocked = false
            return
        }
        val now = Calendar.getInstance()
        if (prefs.usedDay != today(now)) { prefs.usedDay = today(now); prefs.usedMinutes = 0 }
        val awake = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive ?: true
        if (countMinute && awake && !prefs.kidsLocked) prefs.usedMinutes = prefs.usedMinutes + 1
        val granted = System.currentTimeMillis() < prefs.kidsGrantUntil
        val l = if (granted) KidsLock.NONE else Profiles.lock(p, prefs.usedMinutes, now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE))
        _left.value = Profiles.minutesLeft(p, prefs.usedMinutes)
        val wasLocked = prefs.kidsLocked
        if (l != KidsLock.NONE) prefs.kidsLocked = true
        _lock.value = if (prefs.kidsLocked) (if (l == KidsLock.NONE) KidsLock.LIMIT else l) else KidsLock.NONE
        if (prefs.kidsLocked && !wasLocked && awake) bringToFront()
    }

    /** A parent's PIN gives [minutes] more, whether the limit or bedtime locked the TV. */
    fun grant(minutes: Int) {
        prefs.kidsGrantUntil = System.currentTimeMillis() + minutes * 60_000L
        prefs.kidsLocked = false
        _lock.value = KidsLock.NONE
    }

    fun unlock() { prefs.kidsLocked = false; _lock.value = KidsLock.NONE }

    private fun bringToFront() {
        runCatching {
            context.startActivity(Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        }
    }
}
