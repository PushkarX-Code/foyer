package app.foyer.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** An installed TV app. [art] is its 16:9 TV banner, or its icon when it has none. */
class TvApp(
    val pkg: String, val label: String, val art: ImageBitmap, val isBanner: Boolean, val isGame: Boolean = false,
    /** A Froyer colour tile chosen for this app (index into the profile colours), or null for its own icon. */
    val tile: Int? = null,
)

object Apps {

    /** Installed apps that can open on a TV, streaming services first. Run off the main thread. */
    fun load(context: Context): List<TvApp> {
        val pm = context.packageManager
        val tv = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val seen = HashSet<String>()
        val out = ArrayList<TvApp>()
        for (ri in pm.queryIntentActivities(tv, 0)) {
            val pkg = ri.activityInfo.packageName
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = ri.loadLabel(pm).toString()
            val banner: Drawable? = ri.activityInfo.loadBanner(pm) ?: ri.activityInfo.applicationInfo.loadBanner(pm)
            val game = isGame(ri.activityInfo.applicationInfo)
            val app = if (banner != null) {
                TvApp(pkg, label, banner.toBitmap(320, 180, Bitmap.Config.ARGB_8888).asImageBitmap(), true, game)
            } else {
                TvApp(pkg, label, ri.loadIcon(pm).toBitmap(128, 128, Bitmap.Config.ARGB_8888).asImageBitmap(), false, game)
            }
            out += app
        }
        // Apps made for phones that were installed on the TV anyway (sideloaded) still belong here.
        val phone = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (ri in pm.queryIntentActivities(phone, 0)) {
            val pkg = ri.activityInfo.packageName
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = ri.loadLabel(pm).toString()
            out += TvApp(pkg, label, ri.loadIcon(pm).toBitmap(128, 128, Bitmap.Config.ARGB_8888).asImageBitmap(), false, isGame(ri.activityInfo.applicationInfo))
        }
        // Froyer's own tools follow the TV's apps until the user moves them.
        return out.sortedWith(compareBy<TvApp> { Services.rank(it.pkg) }.thenBy { it.label.lowercase() }) + Builtins.all
    }

    @Suppress("DEPRECATION")
    private fun isGame(ai: ApplicationInfo): Boolean =
        ai.category == ApplicationInfo.CATEGORY_GAME || ai.flags and ApplicationInfo.FLAG_IS_GAME != 0

    /** The TV's settings page for one app: storage, permissions, force stop. */
    fun openInfo(context: Context, pkg: String): Boolean =
        start(context, Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /** Asks the TV to uninstall [pkg]; the TV shows its own confirmation. */
    fun uninstall(context: Context, pkg: String): Boolean =
        start(context, Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun isInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0); true
    } catch (e: PackageManager.NameNotFoundException) { false }

    fun launch(context: Context, pkg: String): Boolean {
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg) ?: return false
        return start(context, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Opens the app's Play Store page with the Install button ready. */
    fun openStorePage(context: Context, pkg: String): Boolean =
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /** The TV's own search screen (with voice), optionally pre-filled. */
    fun openSearch(context: Context, query: String? = null): Boolean {
        val intent = Intent("android.search.action.GLOBAL_SEARCH").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (query != null) intent.putExtra("query", query)
        return start(context, intent)
    }

    fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent); true
    } catch (e: Exception) { false }
}
