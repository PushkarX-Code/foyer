package app.foyer.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.compose.runtime.CompositionLocalProvider
import app.foyer.launcher.ui.LocalTopNotice
import app.foyer.launcher.ui.OnboardingScreen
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as FoyerApp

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
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) vm.onHomePressed()
    }

    override fun onStart() {
        super.onStart()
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
        // The user may be back from turning on the Home button service or debugging.
        vm.refreshSetup()
    }

    override fun onStop() {
        unregisterReceiver(packageChanges)
        super.onStop()
    }
}
