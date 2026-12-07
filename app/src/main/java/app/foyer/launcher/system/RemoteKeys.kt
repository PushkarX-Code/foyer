package app.foyer.launcher.system

import android.view.KeyEvent
import org.json.JSONObject

/** What a remapped remote button does. */
sealed interface KeyAction {
    data class OpenApp(val pkg: String) : KeyAction
    data object Home : KeyAction
    data object Live : KeyAction
    data object Quick : KeyAction
    data object ScreenOff : KeyAction
    /** Swallow the button so it does nothing. */
    data object Nothing : KeyAction

    fun code(): String = when (this) {
        is OpenApp -> "app:$pkg"; Home -> "home"; Live -> "live"; Quick -> "quick"; ScreenOff -> "off"; Nothing -> "none"
    }

    companion object {
        fun parse(s: String): KeyAction? = when {
            s.startsWith("app:") -> OpenApp(s.removePrefix("app:"))
            s == "home" -> Home; s == "live" -> Live; s == "quick" -> Quick; s == "off" -> ScreenOff; s == "none" -> Nothing
            else -> null
        }
    }
}

/**
 * Remote button shortcuts. Buttons needed to get around or out (arrows, OK, Back, Home, power,
 * volume) can never be remapped, so a bad mapping can't lock anyone out.
 */
object RemoteKeys {
    val protected = setOf(
        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_TV_POWER, KeyEvent.KEYCODE_SLEEP,
        KeyEvent.KEYCODE_WAKEUP, KeyEvent.KEYCODE_SOFT_SLEEP, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
    )

    fun canMap(code: Int) = code !in protected && code != KeyEvent.KEYCODE_UNKNOWN

    fun parse(json: String): Map<Int, KeyAction> = runCatching {
        val o = JSONObject(json)
        o.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.let { c -> KeyAction.parse(o.getString(k))?.let { c to it } } }
            .filter { canMap(it.first) }.toMap()
    }.getOrDefault(emptyMap())

    fun toJson(map: Map<Int, KeyAction>): String = JSONObject().apply { map.forEach { (k, v) -> put(k.toString(), v.code()) } }.toString()

    /** "KEYCODE_PROG_RED" becomes "Prog red"; unnamed codes become "Button 1234". */
    fun name(code: Int): String {
        val raw = KeyEvent.keyCodeToString(code)
        if (!raw.startsWith("KEYCODE_") || raw.removePrefix("KEYCODE_").all { it.isDigit() }) return "Button $code"
        return raw.removePrefix("KEYCODE_").lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

    /** While Settings is listening for a button, the next one pressed is handed here. */
    @Volatile var capture: ((Int) -> Unit)? = null
}
