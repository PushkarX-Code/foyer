package app.foyer.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.compose.runtime.CompositionLocalProvider
import app.foyer.launcher.ui.LocalTopNotice
import app.foyer.launcher.ui.OnboardingScreen
import app.foyer.launcher.ui.SafeModeScreen
import app.foyer.launcher.ui.SearchScreen
import app.foyer.launcher.ui.SettingsSection
import app.foyer.launcher.ui.TopNotice
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import app.foyer.launcher.ui.AppsScreen
import app.foyer.launcher.ui.BrowseScreen
import app.foyer.launcher.ui.FroyerTheme
import app.foyer.launcher.ui.LibraryScreen
import app.foyer.launcher.ui.HomeScreen
import app.foyer.launcher.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private val vm: HomeViewModel by viewModels()

    private val packageChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = vm.refreshApps()
    }

    private lateinit var app: FoyerApp
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val markStable = Runnable { app.crashGuard.markStable() }
    /** Safe mode: the view model and everything it loads are never touched. */
    private var safe = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as FoyerApp
        safe = app.crashGuard.safeMode
        if (safe) {
            onBackPressedDispatcher.addCallback(this) { }
            setContent {
                FroyerTheme {
                    SafeModeScreen(onTryAgain = {
                        app.crashGuard.leaveSafeMode()
                        recreate()
                    })
                }
            }
            return
        }

        // A home screen never closes on Back; Back returns to Home from other screens.
        onBackPressedDispatcher.addCallback(this) {
            if (!vm.showOnboarding && vm.screen != Screen.HOME) vm.screen = Screen.HOME
        }

        setContent {
            val profile = app.profile ?: return@setContent
            val loader = app.imageLoader ?: return@setContent
            val notice = when {
                vm.updateState == UpdateState.AVAILABLE -> TopNotice("Update ready") { vm.openSettings(SettingsSection.UPDATES) }
                else -> null
            }
            FroyerTheme {
                if (vm.showOnboarding) {
                    OnboardingScreen(vm)
                    return@FroyerTheme
                }
                CompositionLocalProvider(LocalTopNotice provides notice) {
                when (vm.screen) {
                    Screen.HOME -> HomeScreen(vm, profile, loader)
                    Screen.MOVIES -> BrowseScreen(vm, "movie", profile, loader)
                    Screen.SHOWS -> BrowseScreen(vm, "tv", profile, loader)
                    Screen.APPS -> AppsScreen(vm, profile)
                    Screen.LIBRARY -> LibraryScreen(vm, profile, loader)
                    Screen.SETTINGS -> SettingsScreen(vm, profile)
                    Screen.SEARCH -> SearchScreen(vm, profile, loader)
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!safe && intent.hasCategory(Intent.CATEGORY_HOME)) vm.onHomePressed()
    }

    /** The remote's mic or search button: open Froyer search, already listening. */
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (!safe && keyCode == android.view.KeyEvent.KEYCODE_SEARCH) {
            vm.openSearch(voice = true)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onSearchRequested(): Boolean {
        if (safe) return false
        vm.openSearch(voice = true)
        return true
    }

    override fun onStart() {
        super.onStart()
        if (safe) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packageChanges, filter, ContextCompat.RECEIVER_EXPORTED)
        vm.refreshApps()
        vm.refreshWatchNext()
    }

    override fun onResume() {
        super.onResume()
        if (safe) return
        // The user may be back from turning on the Home button service or debugging.
        vm.refreshSetup()
        // Three trouble-free minutes on screen clears earlier crash records.
        handler.postDelayed(markStable, 3 * 60_000L)
    }

    override fun onPause() {
        handler.removeCallbacks(markStable)
        super.onPause()
    }

    override fun onStop() {
        if (!safe) unregisterReceiver(packageChanges)
        super.onStop()
    }
}
