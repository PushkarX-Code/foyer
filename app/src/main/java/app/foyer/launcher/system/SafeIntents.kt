package app.foyer.launcher.system

import android.content.Context
import android.content.Intent

/**
 * Links that arrive from outside Froyer (web pages, other apps' Watch Next entries, JustWatch)
 * are turned into intents here, and never allowed to reach Froyer's own screens.
 */
object SafeIntents {

    /** An `intent:` or app link from a web page: only apps that accept browser links may open it. */
    fun fromWeb(uri: String, ownPackage: String): Intent? = runCatching {
        Intent.parseUri(uri, Intent.URI_INTENT_SCHEME).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            component = null
            selector = null
            if (`package` == ownPackage) return null
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }.getOrNull()

    /**
     * A deep link another app published for itself. It may name that app's own screen, but
     * never Froyer's, and it can't carry a hidden second intent or file permissions.
     */
    fun fromApp(uri: String, context: Context, expectedPackage: String? = null): Intent? = runCatching {
        val i = Intent.parseUri(uri, Intent.URI_INTENT_SCHEME)
        i.selector = null
        i.flags = 0
        val target = i.component?.packageName ?: i.`package`
        if (target == context.packageName) return null
        if (expectedPackage != null && target != null && target != expectedPackage) return null
        i
    }.getOrNull()
}
