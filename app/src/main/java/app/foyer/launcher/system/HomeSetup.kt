package app.foyer.launcher.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

/** A home-screen activity another app provides. [target] is the real class behind an alias. */
data class HomeActivity(val pkg: String, val cls: String, val target: String?)

enum class HomeMode {
    /** Android opens Froyer for Home by itself (chosen in settings or set by Pro mode). */
    DEFAULT,
    /** Another home screen is the default, but the redirect service sends Home to Froyer. */
    REDIRECT,
    /** Neither: pressing Home opens the TV's own home screen. */
    NONE,
}

object HomeSetup {

    private fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    fun isDefault(context: Context): Boolean =
        context.packageManager.resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == context.packageName

    fun redirectServiceOn(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(context, HomeRedirectService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    fun mode(context: Context): HomeMode = when {
        isDefault(context) -> HomeMode.DEFAULT
        redirectServiceOn(context) -> HomeMode.REDIRECT
        else -> HomeMode.NONE
    }

    /** Every enabled home activity on the TV except Froyer's own. */
    fun otherHomes(context: Context): List<HomeActivity> =
        context.packageManager.queryIntentActivities(homeIntent(), 0).map {
            HomeActivity(it.activityInfo.packageName, it.activityInfo.name, it.activityInfo.targetActivity)
        }.filter { it.pkg != context.packageName }

    /**
     * Home screens Froyer may stand in for. The Settings app's emergency home and the setup
     * wizard are never touched: they are what the TV falls back to if anything goes wrong.
     */
    fun replaceable(homes: List<HomeActivity>): List<HomeActivity> = homes.filterNot { h ->
        val p = h.pkg.lowercase(); val c = h.cls.lowercase()
        "settings" in p || "fallback" in c || "setup" in p || "setupwraith" in p || p == "android"
    }

    /** The Settings app's emergency home: lowest priority, only shown when nothing else is. */
    fun isFallback(h: HomeActivity): Boolean = "fallback" in h.cls.lowercase()

    /**
     * Home screens that would take over Home if the replaceable ones were switched off, other
     * than the emergency fallback. On Google TV with Android 14 the setup wizard's recovery
     * screen is one: with the Google TV home switched off, Home lands on it and the TV restarts
     * every minute (seen on Xiaomi A 32, MiTV-AXFU0). Pro mode never switches anything off while
     * any of these exist.
     */
    fun blockers(homes: List<HomeActivity>): List<HomeActivity> {
        val replaceable = replaceable(homes).toSet()
        return homes.filter { it !in replaceable && !isFallback(it) }
    }

    /** True when a window event belongs to one of [homes]' home activities. */
    fun isHomeWindow(homes: List<HomeActivity>, pkg: String, cls: String?): Boolean =
        cls != null && homes.any { it.pkg == pkg && (it.cls == cls || it.target == cls) }

    /** Opens the screen where the user turns on Froyer's Home-button service. */
    fun openAccessibilitySettings(context: Context): Boolean = startFirst(
        context,
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun startFirst(context: Context, vararg intents: Intent): Boolean {
        for (i in intents) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (i.resolveActivity(context.packageManager) != null) {
                try { context.startActivity(i); return true } catch (_: Exception) { }
            }
        }
        return false
    }
}
