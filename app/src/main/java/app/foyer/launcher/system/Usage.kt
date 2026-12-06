package app.foyer.launcher.system

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings

/** The TV's own record of which apps were used, read only when the user allows it. */
object Usage {

    fun granted(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** When each app was last on screen in the past week. Empty without permission. */
    fun lastUsed(context: Context): Map<String, Long> {
        if (!granted(context)) return emptyMap()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
        val now = System.currentTimeMillis()
        return runCatching {
            usm.queryAndAggregateUsageStats(now - 7 * 24 * 3600_000L, now)
                .filterValues { it.totalTimeInForeground > 5_000 }
                .mapValues { it.value.lastTimeUsed }
        }.getOrDefault(emptyMap())
    }

    private val settings = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    /** Many TVs hide this settings page; Pro mode can grant it instead. */
    fun canOpenSettings(context: Context) = settings.resolveActivity(context.packageManager) != null

    fun openSettings(context: Context) = HomeSetup.startFirst(context, Intent(settings))
}
