package app.foyer.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.compose.runtime.CompositionLocalProvider
import app.foyer.launcher.ui.LocalTopNotice
import app.foyer.launcher.ui.LocalQuickPanel
import app.foyer.launcher.ui.QuickEntry
import app.foyer.launcher.ui.AppMenu
import app.foyer.launcher.ui.AppMenuActions
import app.foyer.launcher.ui.MoveHint
import app.foyer.launcher.ui.FilesContent
import app.foyer.launcher.ui.FilesActions
import app.foyer.launcher.ui.UsbPopup
import app.foyer.launcher.ui.TvInfoScreen
import app.foyer.launcher.ui.AppManagerScreen
import app.foyer.launcher.data.Volume
import app.foyer.launcher.data.Entry
import app.foyer.launcher.ui.QuickSettings
import app.foyer.launcher.system.Startup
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
import app.foyer.launcher.ui.TestPatternsScreen
import app.foyer.launcher.system.Feedback
import app.foyer.launcher.ui.WindowMotion
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import app.foyer.launcher.system.HomeSetup
import app.foyer.launcher.ui.Motion
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import app.foyer.launcher.system.Sound
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.layout.fillMaxSize
import app.foyer.launcher.ui.KidsHome
import app.foyer.launcher.ui.LocalProfileChip
import app.foyer.launcher.ui.PinPad
import app.foyer.launcher.ui.ProfileChip
import app.foyer.launcher.ui.ProfileEditor
import app.foyer.launcher.ui.ProfilePicker
import app.foyer.launcher.ui.TimesUpScreen
import app.foyer.launcher.data.Builtins
import app.foyer.launcher.data.KidsLock
import app.foyer.launcher.ui.AllTabs
import app.foyer.launcher.ui.AppsOnlyTabs
import app.foyer.launcher.live.LiveContent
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

    /** USB drives plugged in or out while Froyer is on screen. */
    private val usbChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val path = intent.data?.path ?: return
            if (intent.action == Intent.ACTION_MEDIA_MOUNTED) vm.onUsbMounted(java.io.File(path)) else vm.onUsbRemoved()
        }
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

        // A home screen never closes on Back. Back closes a panel, ends a move, or returns to Home.
        onBackPressedDispatcher.addCallback(this) {
            when {
                vm.pinPrompt != null -> vm.cancelPin()
                vm.editing != null -> vm.cancelEdit()
                vm.showOnboarding -> Unit
                vm.isKids && vm.kidsLock != KidsLock.NONE && !vm.pickerOpen -> Unit
                vm.pickerOpen -> vm.closePicker()
                vm.isKids -> Unit
                vm.quickOpen -> vm.closeQuick()
                vm.usbMounted != null -> vm.dismissUsb()
                vm.menuApp != null -> vm.closeAppMenu()
                vm.movingPkg != null -> vm.endMove()
                vm.screen == Screen.PATTERNS -> vm.screen = Screen.TVINFO
                vm.screen != Screen.HOME -> vm.screen = Screen.HOME
            }
        }
        if (intent?.hasCategory(Intent.CATEGORY_HOME) == true) openStartTarget()
        handleShortcut(intent)

        setContent {
            val profile = app.profile ?: return@setContent
            val loader = app.imageLoader ?: return@setContent
            val notice = when {
                vm.updateState == UpdateState.AVAILABLE -> TopNotice("Update ready") { vm.openSettings(SettingsSection.UPDATES) }
                else -> null
            }
            val base = androidx.compose.ui.platform.LocalDensity.current
            val density = if (vm.compact) androidx.compose.ui.unit.Density(base.density * 0.85f, base.fontScale) else base
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides density) {
            // Every press gets its sound and, on a game controller, a pulse.
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().onPreviewKeyEvent { Feedback.key(it.nativeKeyEvent); false }) {
            // Froyer opens and closes as one card, like an app on an iPhone.
            WindowMotion(openTick, homeTick, vm.quitting, ::finishQuit) {
            FroyerTheme {
                if (vm.showOnboarding) {
                    if (vm.editing != null) Editor() else OnboardingScreen(vm)
                    Pin()
                    return@FroyerTheme
                }
                when {
                    vm.editing != null -> Editor()
                    vm.isKids && vm.kidsLock != KidsLock.NONE && !vm.pickerOpen ->
                        TimesUpScreen(vm.current, vm.kidsLock, vm::grantTime) { vm.openPicker(forced = true) }
                    vm.pickerOpen -> ProfilePicker(vm.profiles, vm.current, vm.managing, vm::chooseProfile, vm::addProfile, vm::toggleManage)
                    vm.isKids -> KidsHome(vm.current, vm.apps, vm.kidsRows, vm.kidsLeft, profile, loader, vm::launchApp, vm::openKidsTitle) { vm.openPicker() }
                    else -> Main(profile, loader, notice)
                }
                Pin()
            }
            }
            }
            }
        }
    }

    private fun screenMotion(from: Screen, to: Screen): androidx.compose.animation.ContentTransform {
        if (Motion.reduced) return androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
        val deep = setOf(Screen.SETTINGS, Screen.FILES, Screen.TVINFO, Screen.APPMANAGER, Screen.SEARCH)
        return when {
            to in deep -> (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 300f)) { it / 6 } + fadeIn(androidx.compose.animation.core.tween(260))) togetherWith fadeOut(androidx.compose.animation.core.tween(140))
            from in deep -> (fadeIn(androidx.compose.animation.core.tween(260, 60)) + scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 320f), 0.95f)) togetherWith
                (androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(260)) { it / 8 } + fadeOut(androidx.compose.animation.core.tween(200)))
            else -> (fadeIn(androidx.compose.animation.core.tween(260, 60)) + scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 320f), 0.96f)) togetherWith fadeOut(androidx.compose.animation.core.tween(140))
        }
    }

    /** The parent PIN pad, drawn last so it sits over everything, setup included. */
    @androidx.compose.runtime.Composable
    private fun Pin() {
        val prompt = vm.pinPrompt ?: return
        androidx.compose.runtime.key(prompt) { PinPad(prompt.create, vm::submitPin, vm::cancelPin) }
    }

    @androidx.compose.runtime.Composable
    private fun Editor() {
        val p = vm.editing ?: return
        ProfileEditor(p, vm.editingIsNew, vm.allApps.filter { !Builtins.isBuiltin(it.pkg) }, vm::saveProfile, { vm.deleteProfile(p) }, vm::cancelEdit)
    }

    @androidx.compose.runtime.Composable
    private fun Main(profile: app.foyer.launcher.perf.DeviceProfile, loader: coil3.ImageLoader, notice: TopNotice?) {
                CompositionLocalProvider(
                    LocalProfileChip provides ProfileChip(vm.current) { vm.openPicker() },
                    LocalTopNotice provides notice,
                    LocalQuickPanel provides QuickEntry({ vm.quickOpen = true }, vm.quickClosed),
                ) {
                // Tabs cross-fade; Settings and the tools slide in from the right, like a console.
                androidx.compose.animation.AnimatedContent(vm.screen, transitionSpec = { screenMotion(initialState, targetState) }, label = "screen") { screen ->
                when (screen) {
                    Screen.HOME -> HomeScreen(vm, profile, loader)
                    Screen.MOVIES -> BrowseScreen(vm, "movie", profile, loader)
                    Screen.SHOWS -> BrowseScreen(vm, "tv", profile, loader)
                    Screen.APPS -> AppsScreen(vm, profile)
                    Screen.LIBRARY -> LibraryScreen(vm, profile, loader)
                    Screen.SETTINGS -> SettingsScreen(vm, profile)
                    Screen.SEARCH -> SearchScreen(vm, profile, loader)
                    Screen.FILES -> FilesContent(vm.files, object : FilesActions {
                        override fun back() { vm.screen = Screen.HOME }
                        override fun allowAccess() = vm.allowFileAccess()
                        override fun openVolume(v: Volume) = vm.openVolume(v)
                        override fun openEntry(e: Entry) = vm.openEntry(e)
                        override fun up() = vm.filesUp()
                        override fun delete(e: Entry) = vm.deleteEntry(e)
                    }, loader)
                    Screen.TVINFO -> TvInfoScreen(vm)
                    Screen.APPMANAGER -> AppManagerScreen(vm)
                    Screen.PATTERNS -> TestPatternsScreen { vm.screen = Screen.TVINFO }
                    Screen.LIVE -> {
                        androidx.compose.runtime.LaunchedEffect(Unit) { vm.loadLive() }
                        LiveContent(vm.liveRows, vm.liveState, profile, loader, { vm.screen = it }, { vm.openSearch(voice = false) },
                            vm::playChannel, if (vm.hasArtwork) AllTabs else AppsOnlyTabs)
                    }
                }
                }
                androidx.compose.runtime.LaunchedEffect(vm.quickOpen, vm.menuApp != null, vm.usbMounted != null) {
                    if (vm.quickOpen || vm.menuApp != null || vm.usbMounted != null) Feedback.play(Sound.OPEN)
                }
                vm.usbMounted?.let { v -> UsbPopup(v, { vm.openFiles(v.root) }, vm::dismissUsb) }
                vm.menuApp?.let { app ->
                    AppMenu(app, vm.menuAnchor, vm.appRows, vm.menuCanMove, object : AppMenuActions {
                        override fun open() = vm.openMenuApp()
                        override fun move() = vm.startMove()
                        override fun toggleRow(name: String) = vm.toggleInRow(name)
                        override fun hide() = vm.hideMenuApp()
                        override fun info() = vm.menuAppInfo()
                        override fun uninstall() = vm.uninstallMenuApp()
                        override fun rename(name: String) = vm.renameMenuApp(name)
                        override fun tile(colour: Int?) = vm.setMenuAppTile(colour)
                    })
                }
                if (vm.movingPkg != null) MoveHint()
                if (vm.quickOpen) QuickSettings(vm)
                }
    }

    /** A remote button shortcut asked for Home, Live or Quick settings. */
    private fun handleShortcut(intent: Intent?) {
        val a = intent?.getStringExtra(ACTION) ?: return
        intent.removeExtra(ACTION)
        if (safe || vm.showOnboarding || vm.isKids || vm.pickerOpen) return
        vm.closeAppMenu()
        when (a) {
            "home" -> { vm.closeQuick(); vm.screen = Screen.HOME }
            "live" -> { vm.closeQuick(); vm.screen = Screen.LIVE }
            "quick" -> vm.quickOpen = true
        }
    }

    companion object {
        const val ACTION = "froyer.action"
    }

    /** Bumped to play the open animation, and the quicker Home settle. */
    private var openTick by androidx.compose.runtime.mutableIntStateOf(0)
    private var homeTick by androidx.compose.runtime.mutableIntStateOf(0)
    /** Another app was in front since Froyer was last on screen. */
    private var away = false

    /** The close animation has played: hand the screen to the TV's own home until Froyer is opened again. */
    private fun finishQuit() {
        vm.quitting = false
        val home = HomeSetup.replaceable(HomeSetup.otherHomes(this)).firstOrNull { !HomeSetup.isFallback(it) }
        val ok = home != null && runCatching {
            app.prefs.quit = true
            startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClassName(home.pkg, home.cls)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                android.app.ActivityOptions.makeCustomAnimation(this, android.R.anim.fade_in, android.R.anim.fade_out).toBundle(),
            )
            true
        }.getOrDefault(false)
        if (!ok) {
            // Nothing to hand over to: stay, and come back into view.
            app.prefs.quit = false
            Feedback.play(Sound.ERROR)
            openTick++
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!safe && away && intent.hasCategory(Intent.CATEGORY_HOME)) homeTick++
        if (!safe && (intent.hasCategory(Intent.CATEGORY_LAUNCHER) || intent.hasCategory(Intent.CATEGORY_LEANBACK_LAUNCHER))) openTick++
        handleShortcut(intent)
        if (!safe && intent.hasCategory(Intent.CATEGORY_HOME)) {
            vm.closeQuick()
            vm.closeAppMenu()
            vm.endMove()
            vm.onHomePressed()
            openStartTarget()
        }
    }

    /** First Home after the TV starts or wakes: open the chosen app or input instead, once. */
    private fun openStartTarget() {
        if (safe || vm.showOnboarding || vm.pickerForced || vm.isKids) return
        if (Startup.shouldOpen(app.prefs)) Startup.open(this, vm.startTarget)
    }

    /** The remote's mic or search button: open Froyer search, already listening. */
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (!safe && keyCode == android.view.KeyEvent.KEYCODE_SEARCH) {
            vm.openSearch(voice = true)
            return true
        }
        // The remote's menu (or settings, where the TV passes it on) key toggles Quick settings.
        if (!safe && !vm.showOnboarding && keyCode == android.view.KeyEvent.KEYCODE_MENU) {
            if (vm.quickOpen) vm.closeQuick() else { vm.closeAppMenu(); vm.quickOpen = true }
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
        // Coming back after Quit: Froyer is the home screen again, and opens like an app.
        if (app.prefs.quit) { app.prefs.quit = false; openTick++ }
        // Apps may have been installed or removed while Froyer was in the background.
        vm.refreshApps()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packageChanges, filter, ContextCompat.RECEIVER_EXPORTED)
        val media = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addDataScheme("file")
        }
        ContextCompat.registerReceiver(this, usbChanges, media, ContextCompat.RECEIVER_EXPORTED)
        if (vm.screen == Screen.FILES) vm.refreshFiles()
        vm.refreshApps()
        vm.refreshWatchNext()
    }

    override fun onResume() {
        super.onResume()
        away = false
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
        away = true
        if (!safe) { unregisterReceiver(packageChanges); unregisterReceiver(usbChanges) }
        super.onStop()
    }
}
