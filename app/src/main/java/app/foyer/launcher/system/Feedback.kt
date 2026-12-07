package app.foyer.launcher.system

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.view.InputDevice
import android.view.KeyEvent
import app.foyer.launcher.R

/** Froyer's interface sounds, made for it with ElevenLabs sound effects. */
enum class Sound(val res: Int, val volume: Float) {
    MOVE(R.raw.sfx_move, 0.45f),
    SELECT(R.raw.sfx_select, 0.6f),
    BACK(R.raw.sfx_back, 0.55f),
    OPEN(R.raw.sfx_open, 0.5f),
    WELCOME(R.raw.sfx_welcome, 0.75f),
    PROFILE(R.raw.sfx_profile, 0.7f),
    ERROR(R.raw.sfx_error, 0.6f),
    TIMES_UP(R.raw.sfx_timesup, 0.7f),
}

/**
 * Sound and touch for every press, like a games console: a soft tick as focus moves, a chime
 * on select, a falling tone on Back. TV remotes have no vibration motor, so vibration comes
 * from a connected game controller when it has one.
 */
object Feedback {
    var sounds = true
    var vibration = true
    private var pool: SoundPool? = null
    private val ids = HashMap<Sound, Int>()
    private val ready = HashSet<Int>()
    private var lastMove = 0L

    fun init(context: Context, sounds: Boolean, vibration: Boolean) {
        this.sounds = sounds
        this.vibration = vibration
        if (pool != null) return
        runCatching {
            val p = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            ).build()
            p.setOnLoadCompleteListener { _, id, status -> if (status == 0) ready += id }
            Sound.entries.forEach { s -> ids[s] = p.load(context, s.res, 1) }
            pool = p
        }
    }

    fun play(s: Sound) {
        if (!sounds) return
        val id = ids[s] ?: return
        if (id !in ready) return
        runCatching { pool?.play(id, s.volume, s.volume, 1, 0, 1f) }
    }

    /** Called for every key the user presses on Froyer's screens. */
    fun key(e: KeyEvent) {
        if (e.action != KeyEvent.ACTION_DOWN) return
        when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                val now = SystemClock.uptimeMillis()
                if (now - lastMove < 55) return
                lastMove = now
                play(Sound.MOVE); buzz(e.device, 12, 40)
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A -> {
                if (e.repeatCount == 0) { play(Sound.SELECT); buzz(e.device, 28, 120) }
            }
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B -> if (e.repeatCount == 0) { play(Sound.BACK); buzz(e.device, 18, 70) }
        }
    }

    /** A short pulse on the controller that sent the key, if it can vibrate. */
    @Suppress("DEPRECATION")
    fun buzz(device: InputDevice?, ms: Long, amplitude: Int) {
        if (!vibration || device == null) return
        runCatching {
            val v = if (Build.VERSION.SDK_INT >= 31) device.vibratorManager.defaultVibrator else device.vibrator
            if (!v.hasVibrator()) return
            val a = if (v.hasAmplitudeControl()) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
            v.vibrate(VibrationEffect.createOneShot(ms, a))
        }
    }
}
