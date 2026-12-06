package app.foyer.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.foyer.launcher.ArtworkState
import app.foyer.launcher.BuildConfig
import app.foyer.launcher.FoyerApp
import app.foyer.launcher.HomeViewModel
import app.foyer.launcher.Screen
import app.foyer.launcher.UpdateState
import app.foyer.launcher.data.Apps
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.data.WatchNextAccess
import app.foyer.launcher.perf.DeviceProfile
import app.foyer.launcher.perf.Tier
import app.foyer.launcher.system.CompatReport
import app.foyer.launcher.system.Detail
import app.foyer.launcher.system.HomeMode
import app.foyer.launcher.system.Release
import app.foyer.launcher.system.SystemLink
import app.foyer.launcher.system.SystemSettings
import app.foyer.launcher.system.TvInput
import app.foyer.launcher.system.StartTarget
import app.foyer.launcher.data.AppRow

enum class SettingsSection(val label: String) {
    HOME("Home screen"),
    STARTUP("Start-up"),
    APPS("Apps"),
    CONTENT("Movies and shows"),
    INPUTS("Inputs"),
    DISPLAY("Display and sound"),
    NETWORK("Network and accounts"),
    REMOTES("Remotes and accessories"),
    PERFORMANCE("Performance"),
    UPDATES("Updates"),
    PRIVACY("Privacy"),
    SYSTEM("System"),
    ABOUT("About Froyer"),
}

/** Everything Settings shows; built from the view model, or by hand in tests. */
data class SettingsModel(
    val profile: DeviceProfile,
    val tierOverride: Tier?,
    val homeMode: HomeMode,
    val redirectServiceOn: Boolean,
    val redirectEnabled: Boolean,
    val proDisabled: Set<String>,
    val proBusy: Boolean,
    val proMessage: String?,
    val showTitlesOnHome: Boolean,
    val showAppsOnHome: Boolean,
    val apps: List<TvApp>,
    val hiddenApps: Set<String>,
    val region: String,
    val regionOverride: String?,
    val inputs: List<TvInput>,
    val links: Map<SettingsSection, List<SystemLink>>,
    val watchNext: WatchNextAccess,
    val watchNextCount: Int,
    val artwork: ArtworkState,
    val hasArtwork: Boolean,
    val myListCount: Int,
    val version: String,
    val updateState: UpdateState,
    val release: Release?,
    val updateProgress: Float,
    val autoUpdateCheck: Boolean,
    val deviceDetails: List<Detail> = emptyList(),
    val report: String = "",
    val reportUrl: String = "",
    val safetyOff: Map<String, String> = emptyMap(),
    val showInputsOnHome: Boolean = true,
    val showRecentOnHome: Boolean = true,
    val showGamesOnHome: Boolean = true,
    val topShelf: Boolean = true,
    val startTarget: StartTarget = StartTarget.Home,
    val usageAccess: Boolean = false,
    val usageMessage: String? = null,
    val rows: List<AppRow> = emptyList(),
    val customOrder: Boolean = false,
    val compact: Boolean = false,
)

/** What Settings can do. Defaults do nothing, so tests only override what they need. */
interface SettingsActions {
    fun setTier(tier: Tier?) {}
    fun openRedirectSettings() {}
    fun setRedirectEnabled(on: Boolean) {}
    fun runProMode() {}
    fun restoreTvHome() {}
    fun reopenSetup() {}
    fun setShowTitles(on: Boolean) {}
    fun setShowApps(on: Boolean) {}
    fun setAppHidden(pkg: String, hidden: Boolean) {}
    fun openAppSettings() {}
    fun setRegion(code: String?) {}
    fun openInput(input: TvInput) {}
    fun openLink(link: SystemLink) {}
    fun checkForUpdate() {}
    fun installUpdate() {}
    fun setAutoUpdate(on: Boolean) {}
    fun clearMyList() {}
    fun clearCaches() {}
    fun navigate(screen: Screen) {}
    fun search() {}
    fun setShowInputs(on: Boolean) {}
    fun setShowRecent(on: Boolean) {}
    fun setShowGames(on: Boolean) {}
    fun setTopShelf(on: Boolean) {}
    fun setStartTarget(target: StartTarget) {}
    fun allowUsageAccess() {}
    fun deleteRow(name: String) {}
    fun resetOrder() {}
    fun setCompact(on: Boolean) {}
}

/** Countries offered for streaming availability; the TV's own setting is "Auto". */
val Regions = listOf(
    "IN" to "India", "US" to "United States", "GB" to "United Kingdom", "CA" to "Canada",
    "AU" to "Australia", "AE" to "United Arab Emirates", "SG" to "Singapore", "DE" to "Germany",
)

@Composable
fun SettingsScreen(vm: HomeViewModel, profile: DeviceProfile) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as FoyerApp
    LaunchedEffect(Unit) { vm.refreshSetup() }
    // However Settings is left (Back, a tab, the chip), the next visit starts at the top.
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.leaveSettings() } }
    val links = remember {
        mapOf(
            SettingsSection.DISPLAY to SystemSettings.available(ctx, SystemSettings.display),
            SettingsSection.NETWORK to SystemSettings.available(ctx, SystemSettings.network + SystemSettings.accounts),
            SettingsSection.REMOTES to SystemSettings.available(ctx, SystemSettings.remotes),
            SettingsSection.SYSTEM to SystemSettings.available(ctx, SystemSettings.system),
        )
    }
    val inputs = remember { SystemSettings.inputs(ctx) }
    val report = remember(vm.homeMode, vm.redirectServiceOn, vm.proMessage, vm.proDisabled, vm.safetyOff) { vm.reportText() }
    val model = SettingsModel(
        profile = profile,
        tierOverride = app.prefs.tierOverride,
        homeMode = vm.homeMode,
        redirectServiceOn = vm.redirectServiceOn,
        redirectEnabled = vm.redirectEnabled,
        proDisabled = vm.proDisabled,
        proBusy = vm.proBusy,
        proMessage = vm.proMessage,
        showTitlesOnHome = vm.showTitlesOnHome,
        showAppsOnHome = vm.showAppsOnHome,
        apps = vm.allApps,
        hiddenApps = vm.hiddenApps,
        region = vm.region(),
        regionOverride = vm.regionOverride,
        inputs = inputs,
        links = links,
        watchNext = vm.watchNext.access,
        watchNextCount = vm.watchNext.items.size,
        artwork = vm.artwork,
        hasArtwork = vm.hasArtwork,
        myListCount = vm.myList.size,
        version = BuildConfig.VERSION_NAME,
        updateState = vm.updateState,
        release = vm.release,
        updateProgress = vm.updateProgress,
        autoUpdateCheck = vm.autoUpdateCheck,
        deviceDetails = remember { vm.deviceDetails() },
        report = report,
        reportUrl = remember(report) { CompatReport.issueUrl(report, android.os.Build.MODEL) },
        safetyOff = vm.safetyOff,
        showInputsOnHome = vm.showInputsOnHome,
        showRecentOnHome = vm.showRecentOnHome,
        showGamesOnHome = vm.showGamesOnHome,
        topShelf = vm.topShelf,
        startTarget = vm.startTarget,
        usageAccess = vm.usageAccess,
        usageMessage = vm.usageMessage,
        rows = vm.appRows,
        customOrder = vm.appOrder.isNotEmpty(),
        compact = vm.compact,
    )
    val actions = remember(vm) {
        object : SettingsActions {
            override fun setTier(tier: Tier?) = app.setTier(tier)
            override fun openRedirectSettings() { vm.openRedirectSettings() }
            override fun setRedirectEnabled(on: Boolean) = vm.changeRedirectEnabled(on)
            override fun runProMode() = vm.runProMode()
            override fun restoreTvHome() = vm.restoreTvHome()
            override fun reopenSetup() = vm.reopenOnboarding()
            override fun setShowTitles(on: Boolean) = vm.changeShowTitlesOnHome(on)
            override fun setShowApps(on: Boolean) = vm.changeShowAppsOnHome(on)
            override fun setAppHidden(pkg: String, hidden: Boolean) = vm.setAppHidden(pkg, hidden)
            override fun openAppSettings() { SystemSettings.available(ctx, SystemSettings.system).firstOrNull { it.title == "Apps" }?.let { SystemSettings.open(ctx, it) } }
            override fun setRegion(code: String?) = vm.setRegion(code)
            override fun openInput(input: TvInput) { SystemSettings.openInput(ctx, input) }
            override fun openLink(link: SystemLink) { SystemSettings.open(ctx, link) }
            override fun checkForUpdate() = vm.checkForUpdate()
            override fun installUpdate() = vm.installUpdate()
            override fun setAutoUpdate(on: Boolean) = vm.changeAutoUpdateCheck(on)
            override fun clearMyList() = vm.clearMyList()
            override fun clearCaches() = vm.clearCaches()
            override fun navigate(screen: Screen) { vm.screen = screen }
            override fun search() { vm.openSearch(voice = false) }
            override fun setShowInputs(on: Boolean) = vm.changeShowInputsOnHome(on)
            override fun setShowRecent(on: Boolean) = vm.changeShowRecentOnHome(on)
            override fun setShowGames(on: Boolean) = vm.changeShowGamesOnHome(on)
            override fun setTopShelf(on: Boolean) = vm.changeTopShelf(on)
            override fun setStartTarget(target: StartTarget) = vm.changeStartTarget(target)
            override fun allowUsageAccess() = vm.allowUsageAccess()
            override fun deleteRow(name: String) = vm.deleteRow(name)
            override fun resetOrder() = vm.resetOrder()
            override fun setCompact(on: Boolean) = vm.changeCompact(on)
        }
    }
    SettingsContent(model, actions, tabs = if (vm.hasArtwork) AllTabs else AppsOnlyTabs, initialSection = vm.settingsSection)
}

@Composable
fun SettingsContent(
    model: SettingsModel,
    actions: SettingsActions,
    tabs: List<Screen> = AllTabs,
    initialSection: SettingsSection = SettingsSection.HOME,
) {
    var section by rememberSaveable(initialSection) { mutableStateOf(initialSection) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocusWhenReady() }

    Column(Modifier.fillMaxSize().background(Palette.Ink)) {
        TopBar(Screen.SETTINGS, onNavigate = actions::navigate, onSearch = actions::search, tabs = tabs)
        Row(Modifier.fillMaxSize().padding(start = 44.dp, end = 44.dp, top = 22.dp)) {
            // Sections: moving focus through the list switches the panel, as on TV settings.
            LazyColumn(Modifier.width(230.dp).fillMaxHeight()) {
                item {
                    Text("Settings", Modifier.padding(start = 16.dp, bottom = 10.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
                }
                items(SettingsSection.entries) { s ->
                    RailItem(
                        label = s.label,
                        selected = s == section,
                        onFocus = { section = s },
                        modifier = if (s == initialSection) Modifier.focusRequester(first) else Modifier,
                    )
                }
            }
            Spacer(Modifier.width(28.dp))
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                    Text(section.label, Modifier.padding(start = 16.dp, top = 2.dp, bottom = 6.dp), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    SectionBody(section, model, actions)
                }
            }
        }
    }
}

@Composable
private fun RailItem(label: String, selected: Boolean, onFocus: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onFocus,
        modifier = modifier.fillMaxWidth().height(36.dp).onFocusGained(onFocus),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent,
            contentColor = if (selected) Color.White else Palette.Dim,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
    ) {
        Box(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = androidx.compose.ui.Alignment.CenterStart) {
            Text(label, fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        }
    }
}

@Composable
private fun SectionBody(section: SettingsSection, m: SettingsModel, a: SettingsActions) {
    when (section) {
        SettingsSection.HOME -> HomeSection(m, a)
        SettingsSection.STARTUP -> StartupSection(m, a)
        SettingsSection.APPS -> AppsSection(m, a)
        SettingsSection.CONTENT -> ContentSection(m, a)
        SettingsSection.INPUTS -> InputsSection(m, a)
        SettingsSection.DISPLAY, SettingsSection.NETWORK, SettingsSection.REMOTES, SettingsSection.SYSTEM -> {
            val links = m.links[section].orEmpty()
            if (links.isEmpty()) Note("This TV doesn't offer these settings to other apps. Use the TV's own Settings.")
            links.forEach { l -> SettingRow(l.title, { a.openLink(l) }, subtitle = l.subtitle) }
            if (section == SettingsSection.DISPLAY) {
                Note("Picture and sound are changed in the TV's own settings, which only the TV is allowed to adjust.")
            }
        }
        SettingsSection.PERFORMANCE -> PerformanceSection(m, a)
        SettingsSection.UPDATES -> UpdatesSection(m, a)
        SettingsSection.PRIVACY -> PrivacySection(m, a)
        SettingsSection.ABOUT -> AboutSection(m)
    }
}

@Composable
private fun HomeSection(m: SettingsModel, a: SettingsActions) {
    val status = when (m.homeMode) {
        HomeMode.DEFAULT -> "Froyer is the TV's home screen."
        HomeMode.REDIRECT -> if (m.redirectEnabled) "Froyer opens when you press Home, through the Home button service."
        else "The Home button service is paused: Home opens the TV's own home screen."
        HomeMode.NONE -> "Not set up: pressing Home opens the TV's own home screen."
    }
    Note(status)
    SettingRow(
        "Home button service",
        a::openRedirectSettings,
        subtitle = "Opens Froyer when you press Home or turn on the TV. Turn on Froyer Home button in Accessibility.",
        value = if (m.redirectServiceOn) "On" else "Off",
    )
    if (m.redirectServiceOn) {
        ToggleRow("Send Home to Froyer", m.redirectEnabled, a::setRedirectEnabled,
            subtitle = "Turn off to use the TV's own home screen without removing the service.")
    }
    SettingRow(
        if (m.proBusy) "Pro mode: working…" else "Pro mode",
        a::runProMode,
        enabled = !m.proBusy,
        subtitle = "Makes Froyer the TV's only home screen, with no flash at start-up. Needs Developer options and USB debugging on.",
        value = if (m.homeMode == HomeMode.DEFAULT) "On" else null,
    )
    m.proMessage?.let { Note(it) }
    if (m.proDisabled.isNotEmpty()) {
        SettingRow("Restore the TV's own home screen", a::restoreTvHome, enabled = !m.proBusy,
            subtitle = "Switches back on: ${m.proDisabled.joinToString()}. Do this before uninstalling Froyer.")
    }
    SettingRow("Run setup again", a::reopenSetup, subtitle = "The three-step setup from the first start.")

    SectionLabel("Size")
    OptionRow("Standard", !m.compact, { a.setCompact(false) }, subtitle = "Sized for watching from the sofa.")
    OptionRow("Compact", m.compact, { a.setCompact(true) }, subtitle = "Everything at 85%: more apps and titles fit on screen.")

    SectionLabel("On the home screen")
    if (m.hasArtwork) {
        ToggleRow("Films and series", m.showTitlesOnHome, a::setShowTitles,
            subtitle = "The full-screen preview and the Popular to stream row. Off shows your apps as a grid.")
        if (m.showTitlesOnHome) {
            ToggleRow("Top Shelf", m.topShelf, a::setTopShelf,
                subtitle = "Moving to Netflix, Prime Video or another service shows what's popular on it in the preview.")
        }
    }
    ToggleRow("Apps row", m.showAppsOnHome, a::setShowApps, subtitle = "Your apps under the preview. Hold OK on an app to move it.")
    ToggleRow("Recently used", m.showRecentOnHome, a::setShowRecent, subtitle = "The apps you opened last. Kept on this TV only.")
    if (m.showRecentOnHome && !m.usageAccess) {
        SettingRow("Include apps opened outside Froyer", a::allowUsageAccess, enabled = !m.proBusy,
            subtitle = "Lets Froyer read the TV's own list of recently used apps. Without it, Recently used shows apps you open from Froyer.")
    }
    m.usageMessage?.let { Note(it) }
    if (m.inputs.isNotEmpty()) {
        ToggleRow("Inputs", m.showInputsOnHome, a::setShowInputs, subtitle = m.inputs.joinToString { it.label })
    }
    ToggleRow("Games", m.showGamesOnHome, a::setShowGames, subtitle = "A row of the games installed on this TV, when there are any.")
}

@Composable
private fun StartupSection(m: SettingsModel, a: SettingsActions) {
    Note("What the TV shows when it turns on or wakes from standby.")
    OptionRow("Froyer Home", m.startTarget == StartTarget.Home, { a.setStartTarget(StartTarget.Home) })
    if (m.inputs.isNotEmpty()) {
        SectionLabel("An input")
        m.inputs.forEach { i -> OptionRow(i.label, m.startTarget == StartTarget.Input(i.id), { a.setStartTarget(StartTarget.Input(i.id)) }) }
    }
    SectionLabel("An app")
    m.apps.filter { it.pkg !in m.hiddenApps }.forEach { app ->
        OptionRow(app.label, m.startTarget == StartTarget.App(app.pkg), { a.setStartTarget(StartTarget.App(app.pkg)) })
    }
    if (m.homeMode == HomeMode.NONE) {
        Note("This works once Froyer is set up as the home screen (Home screen, above).")
    }
}

@Composable
private fun AppsSection(m: SettingsModel, a: SettingsActions) {
    Note("Choose which apps appear on Home and in Apps. Hidden apps stay installed.")
    m.apps.forEach { app ->
        ToggleRow(app.label, app.pkg !in m.hiddenApps, { show -> a.setAppHidden(app.pkg, !show) })
    }
    SectionLabel("Order and rows")
    Note("Hold OK on any app on Home or in Apps to move it, add it to a row, hide it or uninstall it.")
    if (m.customOrder) SettingRow("Reset app order", a::resetOrder, subtitle = "Streaming services first, then A to Z.")
    m.rows.forEach { r ->
        SettingRow("Delete row: ${r.name}", { a.deleteRow(r.name) }, subtitle = "${r.pkgs.size} ${if (r.pkgs.size == 1) "app" else "apps"}. The apps stay installed.")
    }
    SectionLabel("Manage")
    SettingRow("Uninstall, storage and permissions", a::openAppSettings, subtitle = "Opens the TV's app settings.")
}

@Composable
private fun ContentSection(m: SettingsModel, a: SettingsActions) {
    Note("Where you live decides which streaming service has each film. Now using: ${Regions.firstOrNull { it.first == m.region }?.second ?: m.region}.")
    OptionRow("Auto", m.regionOverride == null, { a.setRegion(null) }, subtitle = "Follow the TV's language and region setting.")
    Regions.forEach { (code, name) -> OptionRow(name, m.regionOverride == code, { a.setRegion(code) }) }
    SectionLabel("Continue watching")
    Note(when (m.watchNext) {
        WatchNextAccess.AVAILABLE -> "This TV shares continue watching with Froyer (${m.watchNextCount} items)."
        WatchNextAccess.OWN_ONLY -> "This TV doesn't share other apps' continue watching with Froyer."
        WatchNextAccess.BLOCKED -> "This TV keeps continue watching for its own home screen only."
        WatchNextAccess.MISSING -> "This TV doesn't support continue watching for home screens."
    })
}

@Composable
private fun InputsSection(m: SettingsModel, a: SettingsActions) {
    if (m.inputs.isEmpty()) {
        Note("This TV doesn't list its HDMI inputs for other apps. Use the Input button on the remote.")
        return
    }
    Note("Switch to a console, set-top box or anything else plugged into the TV.")
    m.inputs.forEach { i -> SettingRow(i.label, { a.openInput(i) }) }
}

@Composable
private fun PerformanceSection(m: SettingsModel, a: SettingsActions) {
    val p = m.profile
    Note("This TV: ${"%.1f".format(p.totalRamMb / 1024f)} GB memory, ${p.panelWidth}×${p.panelHeight} screen. Recommended: ${p.detected.label}.")
    OptionRow("Auto", m.tierOverride == null, { a.setTier(null) }, subtitle = "Pick the right mode for this TV (${p.detected.label}).")
    OptionRow("Lite", m.tierOverride == Tier.LITE, { a.setTier(Tier.LITE) },
        subtitle = "Lighter images, no fades, memory handed to the app you're watching.")
    OptionRow("Standard", m.tierOverride == Tier.STANDARD, { a.setTier(Tier.STANDARD) },
        subtitle = "Full-size artwork with fades.")
    OptionRow("Premium", m.tierOverride == Tier.PREMIUM, { a.setTier(Tier.PREMIUM) },
        subtitle = "The sharpest artwork for this screen and faster transitions.")
}

@Composable
private fun UpdatesSection(m: SettingsModel, a: SettingsActions) {
    Note(when (m.updateState) {
        UpdateState.IDLE -> "Version ${m.version}."
        UpdateState.CHECKING -> "Checking for updates…"
        UpdateState.CHECK_FAILED -> "Couldn't check for updates. Check the internet connection and try again."
        UpdateState.UP_TO_DATE -> "Froyer is up to date (version ${m.version})."
        UpdateState.AVAILABLE -> "Version ${m.release?.versionName} is ready to install. You have ${m.version}."
        UpdateState.NEEDS_PERMISSION -> "Allow Froyer to install apps on the screen that opened, then press Install again."
        UpdateState.DOWNLOADING -> if (m.updateProgress < 0f) "Downloading…" else "Downloading… ${(m.updateProgress * 100).toInt()}%"
        UpdateState.INSTALLING -> "Confirm the install on the TV's screen. Froyer restarts when it's done."
        UpdateState.FAILED -> "The update didn't install. Check the internet connection and try again."
    })
    if (m.updateState == UpdateState.AVAILABLE || m.updateState == UpdateState.NEEDS_PERMISSION || m.updateState == UpdateState.FAILED) {
        SettingRow("Install version ${m.release?.versionName ?: ""}".trim(), a::installUpdate,
            subtitle = "Downloads and installs; your list and settings stay.")
    }
    SettingRow("Check for updates", a::checkForUpdate, enabled = m.updateState != UpdateState.CHECKING && m.updateState != UpdateState.DOWNLOADING)
    ToggleRow("Check automatically", m.autoUpdateCheck, a::setAutoUpdate, subtitle = "Once a day. You always choose when to install.")
}

@Composable
private fun PrivacySection(m: SettingsModel, a: SettingsActions) {
    Note(
        "Froyer has no ads and no tracking. It asks TMDB for film and series details and artwork, " +
            "and GitHub for updates. Your list and settings stay on this TV.",
    )
    SettingRow("Clear My list", a::clearMyList, enabled = m.myListCount > 0, value = "${m.myListCount} saved")
    SettingRow("Clear cached artwork", a::clearCaches, subtitle = "Frees space; artwork downloads again when needed.")
}

@Composable
private fun AboutSection(m: SettingsModel) {
    var showReport by remember { mutableStateOf(false) }
    SectionLabel("This TV")
    m.deviceDetails.forEach { d -> SettingRow(d.label, {}, value = d.value) }
    SettingRow("Artwork", {}, value = when (m.artwork) {
        ArtworkState.READY -> "Connected"
        ArtworkState.LOADING -> "Loading"
        ArtworkState.NO_KEY -> "Not set up in this build"
        ArtworkState.FAILED -> "Can't reach TMDB"
    })
    if (m.safetyOff.isNotEmpty()) {
        SettingRow("Switched off for this TV model", {}, value = m.safetyOff.keys.joinToString(),
            subtitle = m.safetyOff.values.filter { it.isNotBlank() }.joinToString(" ").ifBlank { null })
    }
    SectionLabel("Help us support more TVs")
    SettingRow(
        if (showReport) "Hide compatibility report" else "Send a compatibility report",
        { showReport = !showReport },
        subtitle = "Shows exactly what it contains first. You send it from your phone by scanning a code.",
    )
    if (showReport) ReportPanel(m.report, m.reportUrl, Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp))
    Spacer(Modifier.height(8.dp))
    Note("Film and series data and artwork from TMDB. This product uses the TMDB API but is not endorsed or certified by TMDB.")
    Note("Made with Jetpack Compose for TV, Coil, OkHttp, dadb, ZXing and the Inter typeface (SIL Open Font License).")
}
