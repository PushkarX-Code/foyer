package app.foyer.launcher.data

import android.content.Context
import android.content.pm.PackageManager

/** A group of the TV maker's background apps that can be switched off together, and back on. */
data class CleanGroup(val id: String, val title: String, val lose: String, val packages: List<String>)

/** Where a group stands on this TV: which of its apps exist, and whether they're switched off. */
data class GroupState(val group: CleanGroup, val present: List<String>, val off: Boolean)

/**
 * The clean-up list. Every package here was switched off on real Xiaomi Google TVs for days
 * without trouble (cleanyourtv's MiTV-AXFU0 list and others). Packages those owners had to keep
 * (remote pairing, HDMI inputs, Live TV, Chromecast, firmware updates, the setup service and any
 * home screen) are never listed, and [safe] refuses them again at runtime.
 */
object Debloat {

    val groups = listOf(
        CleanGroup("reports", "Usage reports", "Nothing you'd notice; only reports sent to Xiaomi and Google",
            listOf("com.miui.tv.analytics", "com.xiaomi.statistic", "com.xiaomi.mitv.detection", "com.google.android.feedback")),
        CleanGroup("promos", "PatchWall promotions", "Xiaomi's promoted channels and offers",
            listOf("com.mitv.tvhome.mitvplus", "com.mitv.tvhome.michannel", "com.mitv.tvhome.oemtab", "com.mitv.toolhouse")),
        CleanGroup("helpers", "Xiaomi background helpers", "Xiaomi's TV manager, help pages and scene modes",
            listOf("com.xiaomi.mitv.tvmanager", "com.mitv.ABUpdateStatus", "com.xiaomi.mitv.manualhelp", "com.xiaomi.floatingframe", "com.xiaomi.mitv.scenemode")),
        CleanGroup("mirroring", "Xiaomi screen mirroring", "Mirroring from phones that don't use Chromecast",
            listOf("com.xiaomi.mitv.smartshare", "com.xiaomi.wfdsinkhelperservice")),
        CleanGroup("ambient", "Google TV screensaver", "Google's Ambient mode; the built-in screensaver takes over",
            listOf("com.google.android.apps.tv.dreamx")),
    )

    /** Never switched off, whatever a list says: the TV needs these, or their owners did. */
    private val keep = setOf(
        "mitv.service", "com.mi.bluetooth", "com.mitv.setup", "com.mitv.overseaservice", "com.droidlogic.tvinput",
        "com.mitv.livetv", "com.google.android.apps.mediashell", "com.google.android.tungsten.setupwraith",
        "com.xiaomi.android.tvsetup.partnercustomizer", "com.xiaomi.mitv.updateservice", "com.mitv.upgrader",
        "com.google.android.apps.tv.launcherx", "com.mitv.tvhome", "com.mitv.tvhome.atv", "com.google.android.tvlauncher",
    )

    /** [pkg] may be switched off: not on the keep list and not a home screen. */
    fun safe(pkg: String, homes: Set<String>): Boolean = pkg !in keep && pkg !in homes

    fun state(context: Context, homes: Set<String>): List<GroupState> {
        val pm = context.packageManager
        return groups.mapNotNull { g ->
            val present = g.packages.filter { safe(it, homes) && installed(pm, it) }
            if (present.isEmpty()) return@mapNotNull null
            val off = present.all { enabledState(pm, it) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER }
            GroupState(g, present, off)
        }
    }

    private fun installed(pm: PackageManager, pkg: String) =
        runCatching { pm.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS); true }.getOrDefault(false)

    private fun enabledState(pm: PackageManager, pkg: String) =
        runCatching { pm.getApplicationEnabledSetting(pkg) }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
}
