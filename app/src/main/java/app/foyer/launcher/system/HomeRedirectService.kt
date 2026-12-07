package app.foyer.launcher.system

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import app.foyer.launcher.MainActivity
import app.foyer.launcher.data.Prefs
import app.foyer.launcher.data.Profiles
import java.io.File

/**
 * Sends the Home button and start-up to Froyer on TVs where another home screen is the
 * default and can't be changed in settings (Google TV). It only reads which app just came to
 * the front, never screen contents, and acts only when that app is the TV's own home screen.
 */
class HomeRedirectService : AccessibilityService() {

    private lateinit var prefs: Prefs
    private var homes: List<HomeActivity> = emptyList()
    private var homesReadAt = 0L
    private var lastRedirect = 0L
    /** The remote safety list switched the redirect off for this TV. */
    private var blockedByRules = false

    override fun onServiceConnected() {
        prefs = Prefs(this)
        refreshHomes()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun refreshHomes() {
        homes = HomeSetup.replaceable(HomeSetup.otherHomes(this))
        blockedByRules = SafetyRules.disabled(SafetyRules.cached(File(filesDir, "safety.json")), DeviceInfo.current())
            .containsKey("redirect")
        homesReadAt = SystemClock.elapsedRealtime()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || !::prefs.isInitialized) return
        if (prefs.profileId != Profiles.MAIN && kidsGuard(pkg)) return
        if (!prefs.redirectEnabled || prefs.quit) return
        // Safe mode: Froyer has been crashing, so the TV's own home screen stays.
        if (CrashGuard(this).safeMode) return

        // Home apps can be installed, updated or switched off while the service runs.
        if (SystemClock.elapsedRealtime() - homesReadAt > 60_000) refreshHomes()
        if (blockedByRules) return
        if (!HomeSetup.isHomeWindow(homes, pkg, event.className?.toString())) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastRedirect < 1_500) return
        lastRedirect = now
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            )
        } catch (_: Exception) {
            // Never let a failed launch take the TV's home screen down with it.
        }
    }

    /**
     * Kids profile: an app the parent didn't allow (or any app once time is up) is sent back to
     * Froyer. System screens such as the keyboard and screensaver are left alone.
     */
    private fun kidsGuard(pkg: String): Boolean {
        val p = Profiles.fromJson(prefs.profiles).firstOrNull { it.id == prefs.profileId } ?: return false
        if (!p.kids || CrashGuard(this).safeMode) return false
        if (!prefs.kidsLocked && pkg in p.apps) return false
        if (pkg in systemPackages || "dream" in pkg || pkg.endsWith(".backdrop") || pkg in keyboards()) return false
        if (homes.any { it.pkg == pkg }) return false
        val now = SystemClock.elapsedRealtime()
        if (now - lastRedirect < 1_500) return true
        lastRedirect = now
        try {
            startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        } catch (_: Exception) {
        }
        return true
    }

    private val systemPackages = setOf(
        "android", "com.android.systemui", "com.android.permissioncontroller", "com.google.android.permissioncontroller",
    )

    private fun keyboards(): Set<String> = runCatching {
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
            .enabledInputMethodList.map { it.packageName }.toSet()
    }.getOrDefault(emptySet())

    /**
     * Remote button shortcuts: a mapped button does what it was given instead of its usual job.
     * Buttons for getting around (arrows, OK, Back, Home, power, volume) are never touched.
     */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (!RemoteKeys.canMap(code) || !::prefs.isInitialized) return false
        if (RemoteKeys.capture == null && keyMap().isEmpty()) return false
        RemoteKeys.capture?.let { cb ->
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                RemoteKeys.capture = null
                android.os.Handler(mainLooper).post { cb(code) }
            }
            return true
        }
        if (CrashGuard(this).safeMode) return false
        val action = keyMap()[code] ?: return false
        if (event.action == KeyEvent.ACTION_UP && event.repeatCount == 0) perform(action)
        return true
    }

    private var keyJson = ""
    private var keys: Map<Int, KeyAction> = emptyMap()

    /** The shortcut list, re-read only when it changed. */
    private fun keyMap(): Map<Int, KeyAction> {
        val j = prefs.keyMap
        if (j != keyJson) { keyJson = j; keys = RemoteKeys.parse(j) }
        return keys
    }

    private fun perform(a: KeyAction) {
        try {
            when (a) {
                is KeyAction.OpenApp -> packageManager.getLeanbackLaunchIntentForPackage(a.pkg)
                    ?: packageManager.getLaunchIntentForPackage(a.pkg)
                KeyAction.Home, KeyAction.Live, KeyAction.Quick ->
                    Intent(this, MainActivity::class.java).putExtra(MainActivity.ACTION, a.code())
                KeyAction.ScreenOff -> { sleep(); null }
                KeyAction.Nothing -> null
            }?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)) }
        } catch (_: Exception) {
        }
    }

    override fun onInterrupt() = Unit

    companion object {
        @Volatile private var instance: HomeRedirectService? = null

        val running: Boolean get() = instance != null

        /** Puts the TV to sleep, as the power button does (Android 9 and later). */
        fun sleep(): Boolean {
            val s = instance ?: return false
            if (android.os.Build.VERSION.SDK_INT < 28) return false
            return runCatching { s.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }.getOrDefault(false)
        }
    }
}
