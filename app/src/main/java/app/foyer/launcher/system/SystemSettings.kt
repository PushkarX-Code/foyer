package app.foyer.launcher.system

import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.provider.Settings

/** A screen of the TV's own Settings app that Froyer links to. */
data class SystemLink(val title: String, val subtitle: String, val intent: Intent)

/** An HDMI or other external input the TV can switch to. */
data class TvInput(val id: String, val label: String)

/**
 * The TV's own settings screens, grouped the way smart-TV settings are. Picture, sound, Wi-Fi
 * and the rest stay in the TV's Settings app (only it is allowed to change them); Froyer opens
 * the right page. Links this TV doesn't have are left out.
 */
object SystemSettings {

    private fun s(title: String, subtitle: String, action: String) = SystemLink(title, subtitle, Intent(action))

    val network = listOf(
        s("Wi-Fi", "Networks and connection", Settings.ACTION_WIFI_SETTINGS),
        s("Network and internet", "Ethernet, proxy and IP settings", Settings.ACTION_WIRELESS_SETTINGS),
    )
    val accounts = listOf(
        s("Accounts and sign-in", "Google and other accounts on this TV", Settings.ACTION_SYNC_SETTINGS),
    )
    val display = listOf(
        s("Display and picture", "Resolution, picture mode and brightness", Settings.ACTION_DISPLAY_SETTINGS),
        s("Sound", "Sound mode, speakers and audio output", Settings.ACTION_SOUND_SETTINGS),
        s("Screensaver", "Ambient mode and when the screen turns off", Settings.ACTION_DREAM_SETTINGS),
        s("Captions", "Subtitle style and language", Settings.ACTION_CAPTIONING_SETTINGS),
    )
    val remotes = listOf(
        s("Remotes and accessories", "Pair a remote, game controller or headphones", Settings.ACTION_BLUETOOTH_SETTINGS),
    )
    val system = listOf(
        s("Date and time", "Time zone and 12 or 24 hour clock", Settings.ACTION_DATE_SETTINGS),
        s("Language", "Language of menus on this TV", Settings.ACTION_LOCALE_SETTINGS),
        s("Keyboard", "On-screen keyboard and input", Settings.ACTION_INPUT_METHOD_SETTINGS),
        s("Storage", "Free up space on this TV", Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        s("Apps", "Permissions, storage and uninstalling", Settings.ACTION_APPLICATION_SETTINGS),
        s("Privacy", "Location, usage and diagnostics", Settings.ACTION_PRIVACY_SETTINGS),
        s("Security", "Unknown sources and restrictions", Settings.ACTION_SECURITY_SETTINGS),
        s("Accessibility", "Text, contrast and Froyer's Home button service", Settings.ACTION_ACCESSIBILITY_SETTINGS),
        s("Developer options", "Debugging and advanced options", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
        s("About this TV", "Model, Android version, restart and reset", Settings.ACTION_DEVICE_INFO_SETTINGS),
        s("All TV settings", "Everything in the TV's Settings app", Settings.ACTION_SETTINGS),
    )

    /** Where this TV keeps its cast name and Chromecast built-in settings. */
    val cast = listOf(
        s("Cast", "Chromecast built-in and the name phones see", "android.settings.CAST_SETTINGS"),
        s("Device name", "The name phones see when casting", Settings.ACTION_DEVICE_INFO_SETTINGS),
    )

    /** The name phones see for this TV when casting. */
    fun castName(context: Context): String =
        runCatching { Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: android.os.Build.MODEL

    enum class Net { WIFI, ETHERNET, OFFLINE }

    fun network(context: Context): Net {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return Net.OFFLINE
        val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull() ?: return Net.OFFLINE
        return when {
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> Net.ETHERNET
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> Net.WIFI
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) -> Net.WIFI
            else -> Net.OFFLINE
        }
    }

    /** Only the links this TV can open. */
    fun available(context: Context, links: List<SystemLink>) =
        links.filter { it.intent.resolveActivity(context.packageManager) != null }

    fun open(context: Context, link: SystemLink) = HomeSetup.startFirst(context, Intent(link.intent))

    /** Every HDMI, composite and other input, by the names the TV gives them (for Settings). */
    fun inputs(context: Context): List<TvInput> = passthrough(context).map { it.first }

    /**
     * Only inputs with something plugged in (for Home and Quick settings). TVs that don't report
     * connections say every input is disconnected; then all of them are shown, as before.
     */
    fun connectedInputs(context: Context): List<TvInput> {
        val all = passthrough(context)
        return pickConnected(all)
    }

    internal fun pickConnected(all: List<Pair<TvInput, Int>>): List<TvInput> {
        val connected = all.filter { it.second != TvInputManager.INPUT_STATE_DISCONNECTED }
        return (if (connected.isEmpty()) all else connected).map { it.first }
    }

    private fun passthrough(context: Context): List<Pair<TvInput, Int>> {
        val tim = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager ?: return emptyList()
        return runCatching {
            tim.tvInputList.filter { it.isPassthroughInput && it.type != TvInputInfo.TYPE_TUNER && !it.isHidden(context) }
                .map { TvInput(it.id, it.loadLabel(context).toString()) to runCatching { tim.getInputState(it.id) }.getOrDefault(TvInputManager.INPUT_STATE_CONNECTED) }
        }.getOrDefault(emptyList())
    }

    /** Calls [onChange] when a device is plugged into or out of an input. Returns a function that stops it. */
    fun watchInputs(context: Context, onChange: () -> Unit): () -> Unit {
        val tim = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager ?: return {}
        val cb = object : TvInputManager.TvInputCallback() {
            override fun onInputStateChanged(inputId: String, state: Int) = onChange()
            override fun onInputAdded(inputId: String) = onChange()
            override fun onInputRemoved(inputId: String) = onChange()
        }
        return runCatching {
            tim.registerCallback(cb, android.os.Handler(android.os.Looper.getMainLooper()))
            val stop: () -> Unit = { runCatching { tim.unregisterCallback(cb) } }
            stop
        }.getOrDefault {}
    }

    /** Switches the TV to an input through its own Live TV app. */
    fun openInput(context: Context, input: TvInput) = HomeSetup.startFirst(
        context,
        Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(input.id)),
    )
}
