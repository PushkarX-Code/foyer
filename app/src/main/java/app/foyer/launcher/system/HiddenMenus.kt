package app.foyer.launcher.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** A factory, engineering or test screen on this TV that apps are allowed to open. */
data class HiddenMenu(val title: String, val pkg: String, val cls: String)

/**
 * Looks through the TV's own apps for factory, engineering and test screens that are open to
 * other apps. Only screens this TV really has, and lets Froyer start, are listed.
 */
object HiddenMenus {
    private val words = listOf("factory", "engineer", "hidden", "testing", "servicemenu", "service_menu", "diag", "burnin", "burn_in", "aging", "fmenu", "debugmenu", "pqtool", "calibrat")

    internal fun looksHidden(cls: String): Boolean {
        val c = cls.lowercase()
        return words.any { it in c }
    }

    @Suppress("DEPRECATION")
    fun scan(context: Context): List<HiddenMenu> {
        val pm = context.packageManager
        val out = ArrayList<HiddenMenu>()
        val pkgs = runCatching { pm.getInstalledPackages(0) }.getOrDefault(emptyList())
        for (p in pkgs) {
            if (p.packageName == context.packageName) continue
            val acts = runCatching { pm.getPackageInfo(p.packageName, PackageManager.GET_ACTIVITIES).activities }.getOrNull() ?: continue
            for (a in acts) {
                if (!a.exported || !a.enabled || a.permission != null) continue
                if (!looksHidden(a.name)) continue
                val label = runCatching { a.loadLabel(pm).toString() }.getOrDefault("").takeIf { it.isNotBlank() && it != p.packageName }
                    ?: a.name.substringAfterLast('.').replace(Regex("([a-z])([A-Z])"), "$1 $2")
                out += HiddenMenu(label, p.packageName, a.name)
                if (out.size >= 40) return out
            }
        }
        return out.distinctBy { it.pkg + it.cls }.sortedBy { it.title.lowercase() }
    }

    fun open(context: Context, m: HiddenMenu): Boolean = runCatching {
        context.startActivity(Intent().setComponent(ComponentName(m.pkg, m.cls)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}
