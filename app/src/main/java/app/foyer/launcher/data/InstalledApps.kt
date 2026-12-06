package app.foyer.launcher.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import android.os.storage.StorageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** An app the user installed, with its size when the TV lets Froyer read it. */
class InstalledApp(val pkg: String, val label: String, val icon: ImageBitmap, val bytes: Long?, val lastUsed: Long?)

object InstalledApps {

    /** Apps the user installed (not the TV's own), biggest first when sizes are known. Run off the main thread. */
    fun load(context: Context, lastUsed: Map<String, Long>): List<InstalledApp> {
        val pm = context.packageManager
        val stats = context.getSystemService(StorageStatsManager::class.java)
        return pm.getInstalledApplications(0)
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName != context.packageName }
            .map { ai ->
                val size = runCatching {
                    val s = stats.queryStatsForPackage(StorageManager.UUID_DEFAULT, ai.packageName, Process.myUserHandle())
                    s.appBytes + s.dataBytes + s.cacheBytes
                }.getOrNull()
                InstalledApp(
                    ai.packageName, ai.loadLabel(pm).toString(),
                    ai.loadIcon(pm).toBitmap(64, 64).asImageBitmap(), size, lastUsed[ai.packageName],
                )
            }
            .sortedWith(compareByDescending<InstalledApp> { it.bytes ?: -1 }.thenBy { it.label.lowercase() })
    }

    @Suppress("unused")
    private fun isUpdatedSystem(ai: ApplicationInfo) = ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0

    fun exists(pm: PackageManager, pkg: String) = runCatching { pm.getApplicationInfo(pkg, 0); true }.getOrDefault(false)
}
