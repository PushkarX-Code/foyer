package app.foyer.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.tv.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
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
import app.foyer.launcher.ArtworkState
import app.foyer.launcher.BuildConfig
import app.foyer.launcher.FoyerApp
import app.foyer.launcher.HomeViewModel
import app.foyer.launcher.system.KeyAction
import app.foyer.launcher.system.RemoteKeys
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
import app.foyer.launcher.system.AdBlock
import app.foyer.launcher.screensaver.Ambient
import app.foyer.launcher.screensaver.AmbientStyle

enum class SettingsSection(val label: String) {
    HOME("Home screen"),
    STARTUP("Start-up"),
    SCREENSAVER("Screensaver"),
    APPS("Apps"),
    CONTENT("Movies and shows"),
    INPUTS("Inputs"),
    DISPLAY("Display and sound"),
    NETWORK("Network and accounts"),
    REMOTES("Remotes and accessories"),
    PERFORMANCE("Performance"),
    UPDATES("Updates"),
    PRIVACY("Privacy"),
    ACCESS("Language and accessibility"),
    SYSTEM("System"),
    ABOUT("About"),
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
    val ambientStyle: AmbientStyle = AmbientStyle.NATURE,
    val ambientClock: Boolean = true,
    val ambientWeather: Boolean = true,
    val ambientSeconds: Int = 30,
    val weatherCity: String = "",
    val dreamMessage: String? = null,
    /** A picture from the chosen style for the preview card. */
    val ambientPreview: Any? = null,
    val dataSaver: Boolean = false,
    val onlyMine: Boolean = true,
    val profileCount: Int = 1,
    val keyMap: Map<Int, KeyAction> = emptyMap(),
    val capturing: Boolean = false,
    val choosingKey: Int? = null,
    val latestBackup: String? = null,
    val language: String = "auto",
    val reduceMotion: Boolean = false,
    val sounds: Boolean = true,
    val vibration: Boolean = true,
    val backupMessage: String? = null,
    val hasPin: Boolean = false,
    val playlistUrl: String = "",
    val adLevel: AdBlock.Level = AdBlock.Level.OFF,
    val adMessage: String? = null,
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
    fun setAmbientStyle(style: AmbientStyle) {}
    fun setAmbientClock(on: Boolean) {}
    fun setAmbientWeather(on: Boolean) {}
    fun setAmbientSeconds(seconds: Int) {}
    fun setWeatherCity(city: String) {}
    fun startScreensaver() {}
    fun useAsTvScreensaver() {}
    fun setDataSaver(on: Boolean) {}
    fun setOnlyMine(on: Boolean) {}
    fun openProfiles() {}
    fun quit() {}
    fun startCapture() {}
    fun cancelCapture() {}
    fun editKey(code: Int) {}
    fun mapKey(action: KeyAction?) {}
    fun backUp() {}
    fun setLanguage(code: String) {}
    fun setReduceMotion(on: Boolean) {}
    fun setSounds(on: Boolean) {}
    fun setVibration(on: Boolean) {}
    fun restore() {}
    fun changePin() {}
    fun setPlaylist(url: String) {}
    fun setAdLevel(level: AdBlock.Level) {}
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
    LaunchedEffect(Unit) { vm.refreshSetup(); vm.findBackup() }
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
        ambientStyle = vm.ambientStyle,
        ambientClock = vm.ambientClock,
        ambientWeather = vm.ambientWeather,
        ambientSeconds = vm.ambientSeconds,
        weatherCity = vm.weatherCity,
        dreamMessage = vm.dreamMessage,
        dataSaver = vm.dataSaver,
        onlyMine = vm.onlyMine,
        profileCount = vm.profiles.size,
        keyMap = vm.keyMap,
        capturing = vm.capturing,
        choosingKey = vm.choosingKey,
        latestBackup = vm.latestBackup,
        language = vm.language,
        reduceMotion = vm.reduceMotion,
        sounds = vm.sounds,
        vibration = vm.vibration,
        backupMessage = vm.backupMessage,
        hasPin = vm.hasPin,
        playlistUrl = vm.playlistUrl,
        adLevel = vm.adLevel,
        adMessage = vm.adMessage,
        ambientPreview = androidx.compose.runtime.produceState<Any?>(null, vm.ambientStyle) {
            value = runCatching { Ambient.preview(app, vm.ambientStyle) }.getOrNull()
        }.value,
    )
    val photos = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) vm.changeAmbientStyle(AmbientStyle.PHOTOS) }
    val actions = remember(vm) {
        object : SettingsActions {
            override fun setAmbientStyle(style: AmbientStyle) {
                if (style == AmbientStyle.PHOTOS && !Ambient.photosAllowed(ctx)) runCatching { photos.launch(Ambient.photosPermission) }
                else vm.changeAmbientStyle(style)
            }
            override fun setAmbientClock(on: Boolean) = vm.changeAmbientClock(on)
            override fun setAmbientWeather(on: Boolean) = vm.changeAmbientWeather(on)
            override fun setAmbientSeconds(seconds: Int) = vm.changeAmbientSeconds(seconds)
            override fun setWeatherCity(city: String) = vm.changeWeatherCity(city)
            override fun startScreensaver() = vm.startScreensaver()
            override fun useAsTvScreensaver() = vm.useAsTvScreensaver()
            override fun setDataSaver(on: Boolean) = vm.changeDataSaver(on)
            override fun setOnlyMine(on: Boolean) = vm.changeOnlyMine(on)
            override fun backUp() = vm.backUp()
            override fun startCapture() = vm.startCapture()
            override fun quit() = vm.quit()
            override fun cancelCapture() = vm.cancelCapture()
            override fun editKey(code: Int) = vm.editKey(code)
            override fun mapKey(action: KeyAction?) = vm.mapKey(action)
            override fun setLanguage(code: String) = vm.changeLanguage(code)
            override fun setReduceMotion(on: Boolean) = vm.changeReduceMotion(on)
            override fun setSounds(on: Boolean) = vm.changeSounds(on)
            override fun setVibration(on: Boolean) = vm.changeVibration(on)
            override fun restore() = vm.restoreBackup()
            override fun openProfiles() { vm.openPicker(); vm.toggleManage() }
            override fun changePin() = if (vm.hasPin) vm.changePin() else vm.askNewPin { }
            override fun setPlaylist(url: String) = vm.changePlaylistUrl(url)
            override fun setAdLevel(level: AdBlock.Level) = vm.changeAdLevel(level)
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
        // No tabs or clock here, as in Apple TV settings: Back returns to Home.
        Row(Modifier.fillMaxSize().padding(start = 44.dp, end = 44.dp, top = 40.dp)) {
            // Sections: moving focus through the list switches the panel, as on TV settings.
            LazyColumn(Modifier.width(224.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item {
                    Row(Modifier.padding(start = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassBox(Modifier.size(34.dp), androidx.compose.foundation.shape.CircleShape) {
                            RoundIconButton(Icons.Back, "Back", { actions.navigate(Screen.HOME) }, size = 34.dp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
                    }
                }
                items(SettingsSection.entries) { s ->
                    RailItem(
                        label = s.label,
                        icon = sectionIcon(s),
                        selected = s == section,
                        onFocus = { section = s },
                        modifier = if (s == initialSection) Modifier.focusRequester(first) else Modifier,
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
            Spacer(Modifier.width(32.dp))
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                    Text(section.label, Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    SectionBody(section, model, actions)
                }
            }
        }
    }
}

private fun sectionIcon(s: SettingsSection): ImageVector = when (s) {
    SettingsSection.HOME -> Icons.House
    SettingsSection.STARTUP -> Icons.Power
    SettingsSection.SCREENSAVER -> Icons.Landscape
    SettingsSection.APPS -> Icons.Grid
    SettingsSection.CONTENT -> Icons.Film
    SettingsSection.INPUTS -> Icons.Input
    SettingsSection.DISPLAY -> Icons.Picture
    SettingsSection.NETWORK -> Icons.Wifi
    SettingsSection.REMOTES -> Icons.Remote
    SettingsSection.PERFORMANCE -> Icons.Bolt
    SettingsSection.UPDATES -> Icons.Download
    SettingsSection.PRIVACY -> Icons.Shield
    SettingsSection.SYSTEM -> Icons.Settings
    SettingsSection.ABOUT -> Icons.Info
    SettingsSection.ACCESS -> Icons.Globe
}

@Composable
private fun RailItem(label: String, icon: ImageVector, selected: Boolean, onFocus: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onFocus,
        modifier = modifier.fillMaxWidth().height(36.dp).onFocusGained(onFocus),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Color.White.copy(alpha = 0.09f) else Color.Transparent,
            contentColor = if (selected) Color.White else Palette.Dim,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            StateIcon(icon, contentDescription = null, modifier = Modifier.size(15.dp), selected = selected)
            Spacer(Modifier.width(12.dp))
            Text(label, fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
        }
    }
}

/** A rounded card of rows, with an optional small heading above it, as in phone and TV settings. */
@Composable
internal fun Group(label: String? = null, content: @Composable ColumnScope.() -> Unit) {
    if (label != null) SectionLabel(label) else Spacer(Modifier.height(10.dp))
    Column(
        Modifier.fillMaxWidth().background(Color(0xFF16171B), RoundedCornerShape(16.dp)).padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) { content() }
}

@Composable
internal fun Status(text: String) {
    Text(text, Modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp), fontSize = 11.5.sp, lineHeight = 16.sp, color = Palette.Dim)
}

@Composable
private fun SectionBody(section: SettingsSection, m: SettingsModel, a: SettingsActions) {
    when (section) {
        SettingsSection.HOME -> HomeSection(m, a)
        SettingsSection.STARTUP -> StartupSection(m, a)
        SettingsSection.SCREENSAVER -> ScreensaverSection(m, a)
        SettingsSection.APPS -> AppsSection(m, a)
        SettingsSection.CONTENT -> ContentSection(m, a)
        SettingsSection.INPUTS -> InputsSection(m, a)
        SettingsSection.SYSTEM -> {
            Group("Backup") {
                SettingRow("Back up now", a::backUp, value = m.backupMessage, chevron = true)
                SettingRow("Restore", a::restore, value = m.latestBackup ?: "None found", enabled = m.latestBackup != null, chevron = true)
            }
            Spacer(Modifier.height(12.dp))
            Group { m.links[section].orEmpty().forEach { l -> SettingRow(l.title, { a.openLink(l) }, chevron = true) } }
        }
        SettingsSection.REMOTES -> {
            RemoteButtons(m, a)
            Spacer(Modifier.height(12.dp))
            Group { m.links[section].orEmpty().forEach { l -> SettingRow(l.title, { a.openLink(l) }, chevron = true) } }
        }
        SettingsSection.DISPLAY, SettingsSection.NETWORK -> {
            val links = m.links[section].orEmpty()
            if (links.isEmpty()) Status("This TV keeps these in its own Settings app.")
            else Group { links.forEach { l -> SettingRow(l.title, { a.openLink(l) }, chevron = true) } }
        }
        SettingsSection.PERFORMANCE -> PerformanceSection(m, a)
        SettingsSection.UPDATES -> UpdatesSection(m, a)
        SettingsSection.PRIVACY -> PrivacySection(m, a)
        SettingsSection.ABOUT -> AboutSection(m)
        SettingsSection.ACCESS -> {
            Group("Language") {
                OptionRow("Auto", m.language == "auto", { a.setLanguage("auto") })
                OptionRow("English", m.language == "en", { a.setLanguage("en") })
                OptionRow("हिन्दी", m.language == "hi", { a.setLanguage("hi") })
            }
            Spacer(Modifier.height(12.dp))
            Group("Feel") {
                ToggleRow("Interface sounds", m.sounds, a::setSounds)
                ToggleRow("Controller vibration", m.vibration, a::setVibration, subtitle = "Game controllers only. TV remotes can't vibrate.")
            }
            Spacer(Modifier.height(12.dp))
            Group {
                ToggleRow("Reduce motion", m.reduceMotion, a::setReduceMotion, subtitle = "Fewer animations and moving backgrounds")
                m.links[SettingsSection.SYSTEM].orEmpty().firstOrNull { it.title == "Accessibility" }?.let { l ->
                    SettingRow("Accessibility", { a.openLink(l) }, subtitle = "Spoken feedback and text size", chevron = true)
                }
            }
        }
    }
}

@Composable
private fun HomeSection(m: SettingsModel, a: SettingsActions) {
    Status(when (m.homeMode) {
        HomeMode.DEFAULT -> "This is the TV's home screen."
        HomeMode.REDIRECT -> if (m.redirectEnabled) "The Home button opens this home screen." else "Paused: Home opens the TV's own home screen."
        HomeMode.NONE -> "Not set up: Home still opens the TV's own home screen."
    })
    Group("Profiles") {
        SettingRow("Profiles", a::openProfiles, value = "${m.profileCount}", chevron = true)
        SettingRow("Parent PIN", a::changePin, value = if (m.hasPin) "On" else "Off", chevron = true)
    }
    Group {
        SettingRow("Home button service", a::openRedirectSettings, value = if (m.redirectServiceOn) "On" else "Off", chevron = true)
        if (m.redirectServiceOn) ToggleRow("Use as home screen", m.redirectEnabled, a::setRedirectEnabled)
        SettingRow(
            if (m.proBusy) "Pro mode: working…" else "Pro mode", a::runProMode, enabled = !m.proBusy,
            value = if (m.homeMode == HomeMode.DEFAULT) "On" else null,
        )
        if (m.proDisabled.isNotEmpty()) {
            SettingRow("Restore the TV's home screen", a::restoreTvHome, enabled = !m.proBusy)
        }
        SettingRow("Run setup again", a::reopenSetup, chevron = true)
    }
    Spacer(Modifier.height(12.dp))
    Group {
        SettingRow(
            "Quit Froyer", a::quit, icon = Icons.Power, enabled = m.homeMode != HomeMode.DEFAULT,
            subtitle = if (m.homeMode == HomeMode.DEFAULT) "Froyer is the TV's home screen. Restore the TV's own first." else "The TV's own home screen until you open Froyer again",
        )
    }
    m.proMessage?.let { Spacer(Modifier.height(6.dp)); Status(it) }

    Group("Size") {
        OptionRow("Standard", !m.compact, { a.setCompact(false) })
        OptionRow("Compact", m.compact, { a.setCompact(true) })
    }

    Group("On Home") {
        if (m.hasArtwork) {
            ToggleRow("Films and series", m.showTitlesOnHome, a::setShowTitles)
            if (m.showTitlesOnHome) ToggleRow("Top Shelf", m.topShelf, a::setTopShelf)
        }
        ToggleRow("Apps", m.showAppsOnHome, a::setShowApps)
        ToggleRow("Recently used", m.showRecentOnHome, a::setShowRecent)
        if (m.showRecentOnHome && !m.usageAccess) {
            SettingRow("Include all recently used apps", a::allowUsageAccess, enabled = !m.proBusy, chevron = true)
        }
        if (m.inputs.isNotEmpty()) ToggleRow("Inputs", m.showInputsOnHome, a::setShowInputs)
        ToggleRow("Games", m.showGamesOnHome, a::setShowGames)
    }
    m.usageMessage?.let { Spacer(Modifier.height(6.dp)); Status(it) }
}

@Composable
private fun StartupSection(m: SettingsModel, a: SettingsActions) {
    Group { OptionRow("Home screen", m.startTarget == StartTarget.Home, { a.setStartTarget(StartTarget.Home) }) }
    if (m.inputs.isNotEmpty()) Group("Inputs") {
        m.inputs.forEach { i -> OptionRow(i.label, m.startTarget == StartTarget.Input(i.id), { a.setStartTarget(StartTarget.Input(i.id)) }) }
    }
    Group("Apps") {
        m.apps.filter { it.pkg !in m.hiddenApps }.forEach { app ->
            OptionRow(app.label, m.startTarget == StartTarget.App(app.pkg), { a.setStartTarget(StartTarget.App(app.pkg)) })
        }
    }
    if (m.homeMode == HomeMode.NONE) { Spacer(Modifier.height(6.dp)); Status("Needs the Home button service.") }
}

@Composable
private fun ScreensaverSection(m: SettingsModel, a: SettingsActions) {
    Spacer(Modifier.height(6.dp))
    ScreensaverPreview(m, a::startScreensaver, a::useAsTvScreensaver)
    m.dreamMessage?.let { Spacer(Modifier.height(6.dp)); Status(it) }
    Group("Show") {
        AmbientStyle.entries.forEach { s ->
            OptionRow(s.label, m.ambientStyle == s, { a.setAmbientStyle(s) })
        }
    }
    Group("On screen") {
        if (m.ambientStyle != AmbientStyle.CLOCK) ToggleRow("Clock", m.ambientClock, a::setAmbientClock)
        ToggleRow("Weather", m.ambientWeather, a::setAmbientWeather)
        if (m.ambientWeather) TextFieldRow("City", m.weatherCity, "For example Mumbai", a::setWeatherCity)
    }
    if (m.ambientStyle != AmbientStyle.CLOCK) Group("Change picture every") {
        listOf(15 to "15 seconds", 30 to "30 seconds", 60 to "1 minute", 180 to "3 minutes").forEach { (sec, label) ->
            OptionRow(label, m.ambientSeconds == sec, { a.setAmbientSeconds(sec) })
        }
    }
    Group { SettingRow("When it starts", { m.links[SettingsSection.DISPLAY]?.firstOrNull { it.title == "Screensaver" }?.let(a::openLink) }, chevron = true) }
}

/** The chosen style as a wide card, fading to the new one when the style changes, with its two actions. */
@Composable
private fun ScreensaverPreview(m: SettingsModel, onStart: () -> Unit, onUseAsTv: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val ctx = LocalContext.current
    val loader = (ctx.applicationContext as? FoyerApp)?.imageLoader ?: coil3.SingletonImageLoader.get(ctx)
    Box(Modifier.fillMaxWidth().height(176.dp).clip(shape).background(Color(0xFF16171B))) {
        androidx.compose.animation.Crossfade(
            targetState = m.ambientStyle to m.ambientPreview,
            animationSpec = androidx.compose.animation.core.tween(450),
            label = "preview",
        ) { (style, picture) ->
            Box(Modifier.fillMaxSize()) {
                if (picture != null) {
                    coil3.compose.AsyncImage(picture, null, loader, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                } else {
                    // Clock only, or no picture downloaded yet: the clock itself, large and dim, as on the screensaver.
                    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF141821), Color(0xFF050608)))))
                    Text(
                        android.text.format.DateFormat.getTimeFormat(ctx).format(java.util.Date()).substringBefore(' '),
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 36.dp),
                        fontSize = 72.sp, fontWeight = FontWeight.Medium, letterSpacing = (-2).sp, color = Color.White.copy(alpha = 0.16f),
                    )
                }
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.78f), 0.65f to Color.Black.copy(alpha = 0.1f), 1f to Color.Transparent)))
                Column(Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 30.dp)) {
                    Text(style.label, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White, letterSpacing = (-0.3).sp)
                    Spacer(Modifier.height(4.dp))
                    val details = listOfNotNull(
                        if (style == AmbientStyle.CLOCK) null else when (m.ambientSeconds) { 60 -> "Every minute"; 180 -> "Every 3 minutes"; else -> "Every ${m.ambientSeconds} seconds" },
                        if (m.ambientClock || style == AmbientStyle.CLOCK) "Clock" else null,
                        if (m.ambientWeather && m.weatherCity.isNotBlank()) "Weather in ${m.weatherCity}" else null,
                    )
                    Text(details.joinToString(" · "), fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.72f))
                }
            }
        }
        Row(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 26.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CardButton("Start now", Icons.Play, primary = true, onClick = onStart)
            CardButton("Use as TV screensaver", null, primary = false, enabled = !m.proBusy, onClick = onUseAsTv)
        }
    }
}

@Composable
private fun CardButton(label: String, icon: ImageVector?, primary: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.bouncyFocus(1.05f).height(34.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = if (primary) 0.24f else 0.12f),
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Row(Modifier.fillMaxHeight().padding(start = if (icon != null) 14.dp else 18.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                StateIcon(icon, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AppsSection(m: SettingsModel, a: SettingsActions) {
    Group("Show on Home") {
        m.apps.forEach { app -> ToggleRow(app.label, app.pkg !in m.hiddenApps, { show -> a.setAppHidden(app.pkg, !show) }) }
    }
    if (m.customOrder || m.rows.isNotEmpty()) Group("Order and rows") {
        if (m.customOrder) SettingRow("Reset app order", a::resetOrder)
        m.rows.forEach { r ->
            SettingRow("Delete ${r.name}", { a.deleteRow(r.name) }, value = "${r.pkgs.size} ${if (r.pkgs.size == 1) "app" else "apps"}")
        }
    }
    Group { SettingRow("Uninstall, storage and permissions", a::openAppSettings, chevron = true) }
}

@Composable
private fun ContentSection(m: SettingsModel, a: SettingsActions) {
    Group { ToggleRow("Only what I can watch", m.onlyMine, a::setOnlyMine, subtitle = "On services installed on this TV") }
    Group("Live") { TextFieldRow("Your playlist", m.playlistUrl, "M3U link", a::setPlaylist) }
    Group("Region") {
        OptionRow("Auto", m.regionOverride == null, { a.setRegion(null) }, subtitle = Regions.firstOrNull { it.first == m.region }?.second ?: m.region)
        Regions.forEach { (code, name) -> OptionRow(name, m.regionOverride == code, { a.setRegion(code) }) }
    }
    Group {
        SettingRow("Continue watching", {}, value = when (m.watchNext) {
            WatchNextAccess.AVAILABLE -> "${m.watchNextCount} items"
            WatchNextAccess.OWN_ONLY -> "Not shared by this TV"
            WatchNextAccess.BLOCKED -> "Kept by the TV"
            WatchNextAccess.MISSING -> "Not supported"
        })
    }
}

@Composable
private fun InputsSection(m: SettingsModel, a: SettingsActions) {
    if (m.inputs.isEmpty()) {
        Status("This TV doesn't share its inputs. Use the remote's Input button.")
        return
    }
    Group { m.inputs.forEach { i -> SettingRow(i.label, { a.openInput(i) }, icon = Icons.Input, chevron = true) } }
}

@Composable
private fun PerformanceSection(m: SettingsModel, a: SettingsActions) {
    val p = m.profile
    Group {
        OptionRow("Auto", m.tierOverride == null, { a.setTier(null) }, subtitle = p.detected.label)
        OptionRow("Lite", m.tierOverride == Tier.LITE, { a.setTier(Tier.LITE) })
        OptionRow("Standard", m.tierOverride == Tier.STANDARD, { a.setTier(Tier.STANDARD) })
        OptionRow("Premium", m.tierOverride == Tier.PREMIUM, { a.setTier(Tier.PREMIUM) })
    }
    Group { ToggleRow("Data saver", m.dataSaver, a::setDataSaver) }
}

@Composable
private fun UpdatesSection(m: SettingsModel, a: SettingsActions) {
    Status(when (m.updateState) {
        UpdateState.IDLE -> "Version ${m.version}"
        UpdateState.CHECKING -> "Checking…"
        UpdateState.CHECK_FAILED -> "Couldn't check. Check the internet connection."
        UpdateState.UP_TO_DATE -> "Up to date (${m.version})"
        UpdateState.AVAILABLE -> "Version ${m.release?.versionName} is ready. You have ${m.version}."
        UpdateState.NEEDS_PERMISSION -> "Allow installing apps, then press Install again."
        UpdateState.DOWNLOADING -> if (m.updateProgress < 0f) "Downloading…" else "Downloading… ${(m.updateProgress * 100).toInt()}%"
        UpdateState.INSTALLING -> "Confirm on screen. The home screen restarts when it's done."
        UpdateState.FAILED -> "The update didn't install. Try again."
    })
    Group {
        if (m.updateState == UpdateState.AVAILABLE || m.updateState == UpdateState.NEEDS_PERMISSION || m.updateState == UpdateState.FAILED) {
            SettingRow("Install ${m.release?.versionName ?: ""}".trim(), a::installUpdate, icon = Icons.Download)
        }
        SettingRow("Check for updates", a::checkForUpdate, enabled = m.updateState != UpdateState.CHECKING && m.updateState != UpdateState.DOWNLOADING)
        ToggleRow("Check automatically", m.autoUpdateCheck, a::setAutoUpdate)
    }
}

@Composable
private fun PrivacySection(m: SettingsModel, a: SettingsActions) {
    Group("Block ads and trackers") {
        AdBlock.Level.entries.forEach { l ->
            OptionRow(l.label, m.adLevel == l, { a.setAdLevel(l) })
        }
    }
    m.adMessage?.let { Spacer(Modifier.height(6.dp)); Status(it) }
    Group {
        SettingRow("Clear My list", a::clearMyList, enabled = m.myListCount > 0, value = "${m.myListCount} saved")
        SettingRow("Clear cached artwork", a::clearCaches)
    }
}

@Composable
private fun AboutSection(m: SettingsModel) {
    var showReport by remember { mutableStateOf(false) }
    Group("This TV") {
        m.deviceDetails.forEach { d -> SettingRow(d.label, {}, value = d.value) }
        SettingRow("Artwork", {}, value = when (m.artwork) {
            ArtworkState.READY -> "Connected"
            ArtworkState.LOADING -> "Loading"
            ArtworkState.NO_KEY -> "Not set up"
            ArtworkState.FAILED -> "Can't reach TMDB"
        })
        if (m.safetyOff.isNotEmpty()) SettingRow("Switched off on this model", {}, value = m.safetyOff.keys.joinToString())
    }
    Group {
        SettingRow(if (showReport) "Hide compatibility report" else "Send a compatibility report", { showReport = !showReport }, icon = Icons.Info)
    }
    if (showReport) ReportPanel(m.report, m.reportUrl, Modifier.padding(start = 4.dp, top = 10.dp, bottom = 10.dp))
    Spacer(Modifier.height(10.dp))
    Status("Film and series data from TMDB. This product uses the TMDB API but is not endorsed or certified by TMDB.")
    Status("Sounds made with ElevenLabs.")
    Status("Open-source: Jetpack Compose, Coil, OkHttp, dadb, ZXing, Media3, Phosphor Icons (MIT), DiceBear Thumbs (CC0), Inter (OFL).")
}


/** Settings › Remotes: give the remote's extra buttons a new job. */
@Composable
private fun RemoteButtons(m: SettingsModel, a: SettingsActions) {
    fun label(k: KeyAction) = when (k) {
        is KeyAction.OpenApp -> m.apps.firstOrNull { it.pkg == k.pkg }?.label ?: k.pkg
        KeyAction.Home -> "Home"; KeyAction.Live -> "Live"; KeyAction.Quick -> "Quick settings"
        KeyAction.ScreenOff -> "Screen off"; KeyAction.Nothing -> "Nothing"
    }
    val key = m.choosingKey
    when {
        key != null -> {
            Status(RemoteKeys.name(key))
            val current = m.keyMap[key]
            Group("Does") {
                listOf(KeyAction.Home, KeyAction.Live, KeyAction.Quick, KeyAction.ScreenOff, KeyAction.Nothing).forEach { k ->
                    OptionRow(label(k), current == k, { a.mapKey(k) })
                }
            }
            Spacer(Modifier.height(12.dp))
            Group("Opens an app") {
                m.apps.filter { !app.foyer.launcher.data.Builtins.isBuiltin(it.pkg) }.forEach { app ->
                    OptionRow(app.label, current == KeyAction.OpenApp(app.pkg), { a.mapKey(KeyAction.OpenApp(app.pkg)) })
                }
            }
            Spacer(Modifier.height(12.dp))
            Group {
                if (current != null) SettingRow("Remove shortcut", { a.mapKey(null) }, icon = Icons.Trash)
                SettingRow("Cancel", a::cancelCapture)
            }
        }
        m.capturing -> {
            Group {
                SettingRow("Press a button on the remote", {}, subtitle = "Nothing happening? Turn the Home button service off and on once.")
                SettingRow("Cancel", a::cancelCapture)
            }
        }
        else -> Group("Button shortcuts") {
            m.keyMap.forEach { (code, k) -> SettingRow(RemoteKeys.name(code), { a.editKey(code) }, value = label(k), chevron = true) }
            SettingRow("Add a button", a::startCapture, enabled = m.redirectServiceOn, icon = Icons.Plus,
                subtitle = if (m.redirectServiceOn) null else "Needs the Home button service.")
        }
    }
}
