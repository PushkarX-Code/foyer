package app.foyer.launcher

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.foyer.launcher.data.AppRow
import app.foyer.launcher.data.Apps
import app.foyer.launcher.screensaver.AmbientActivity
import app.foyer.launcher.screensaver.AmbientStyle
import app.foyer.launcher.data.Arrange
import app.foyer.launcher.data.Builtins
import app.foyer.launcher.data.Backup
import app.foyer.launcher.data.KidsLock
import app.foyer.launcher.data.Profile
import app.foyer.launcher.data.Profiles
import app.foyer.launcher.system.KidsClock
import app.foyer.launcher.system.RemoteKeys
import app.foyer.launcher.system.KeyAction
import app.foyer.launcher.system.HiddenMenus
import app.foyer.launcher.system.HiddenMenu
import app.foyer.launcher.system.Feedback as KidsFeedback
import app.foyer.launcher.system.Sound
import app.foyer.launcher.live.Channel
import app.foyer.launcher.live.LiveState
import app.foyer.launcher.live.LiveTv
import app.foyer.launcher.live.PlayerActivity
import app.foyer.launcher.data.JustWatch
import app.foyer.launcher.browser.BrowserActivity
import app.foyer.launcher.data.Debloat
import app.foyer.launcher.data.GroupState
import app.foyer.launcher.data.InstalledApp
import app.foyer.launcher.data.InstalledApps
import app.foyer.launcher.data.Entry
import app.foyer.launcher.data.Files
import app.foyer.launcher.data.Kind
import app.foyer.launcher.data.Volume
import app.foyer.launcher.ui.FilesState
import app.foyer.launcher.ui.SpeedState
import app.foyer.launcher.ui.TvInfoState
import app.foyer.launcher.system.TvInfo
import app.foyer.launcher.system.AdBlock
import app.foyer.launcher.system.SpeedTest
import app.foyer.launcher.data.Row
import app.foyer.launcher.data.Services
import app.foyer.launcher.data.Title
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.data.WatchNext
import app.foyer.launcher.data.WatchNextAccess
import app.foyer.launcher.data.WatchNextResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import app.foyer.launcher.system.CheckResult
import app.foyer.launcher.system.CompatReport
import app.foyer.launcher.system.Detail
import app.foyer.launcher.system.DeviceInfo
import app.foyer.launcher.system.SafetyRules
import app.foyer.launcher.system.HomeMode
import app.foyer.launcher.system.HomeSetup
import app.foyer.launcher.system.ProMode
import app.foyer.launcher.system.Release
import app.foyer.launcher.system.Updater
import app.foyer.launcher.system.SleepTimer
import app.foyer.launcher.system.StartTarget
import app.foyer.launcher.system.SystemSettings
import app.foyer.launcher.system.TvInput
import app.foyer.launcher.system.Usage
import kotlin.math.ceil
import app.foyer.launcher.ui.SettingsSection
import org.json.JSONArray
import java.util.Locale

enum class Screen { HOME, MOVIES, SHOWS, LIVE, APPS, LIBRARY, SETTINGS, SEARCH, FILES, TVINFO, APPMANAGER, PATTERNS }

/** The PIN pad: checking the parent PIN, or choosing a new one. */
data class PinPrompt(val create: Boolean, val onOk: () -> Unit)

enum class ArtworkState { LOADING, READY, NO_KEY, FAILED }

enum class UpdateState { IDLE, CHECKING, CHECK_FAILED, UP_TO_DATE, AVAILABLE, NEEDS_PERMISSION, DOWNLOADING, INSTALLING, FAILED }

/** What the hero's main button does for a title. */
sealed interface Watch {
    /** Opens [pkg]; with a [title], at that title's own page where the app allows it. */
    data class Open(val label: String, val pkg: String, val title: Title? = null) : Watch
    data class Install(val label: String, val pkg: String) : Watch
    data class Search(val query: String) : Watch
    /** Details still loading: pressing it looks them up, then opens the right app. */
    data class Pending(val title: Title) : Watch
}

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val foyer = app as FoyerApp

    var screen by mutableStateOf(Screen.HOME)
    /** Apps shown on Home and in Apps (hidden ones removed). */
    var apps by mutableStateOf<List<TvApp>>(emptyList())
        private set
    /** Every launchable app, for Settings > Apps. */
    var allApps by mutableStateOf<List<TvApp>>(emptyList())
        private set

    // Settings mirrored as state so screens update the moment they change.
    var hiddenApps by mutableStateOf(foyer.prefs.hiddenApps)
        private set
    var showTitlesOnHome by mutableStateOf(foyer.prefs.showTitlesOnHome)
        private set
    var showAppsOnHome by mutableStateOf(foyer.prefs.showAppsOnHome)
        private set
    var regionOverride by mutableStateOf(foyer.prefs.regionOverride)
        private set
    var autoUpdateCheck by mutableStateOf(foyer.prefs.autoUpdateCheck)
        private set
    var redirectEnabled by mutableStateOf(foyer.prefs.redirectEnabled)
        private set

    var homeMode by mutableStateOf(HomeMode.NONE)
        private set
    var redirectServiceOn by mutableStateOf(false)
        private set
    var proDisabled by mutableStateOf(foyer.prefs.proDisabled)
        private set
    var proBusy by mutableStateOf(false)
        private set
    /** Result of the last Pro mode or Restore run, in plain words. */
    var proMessage by mutableStateOf<String?>(null)
        private set
    var showOnboarding by mutableStateOf(!foyer.prefs.onboarded)
        private set
    /** Which setup page is showing, kept here so it survives a trip to the profile editor. */
    var setupStep by mutableStateOf(0)
    /** Section Settings opens on next time it's shown. */
    var settingsSection by mutableStateOf(SettingsSection.HOME)

    /** Settings opens on its first section unless something asked for another. */
    fun leaveSettings() { settingsSection = SettingsSection.HOME }

    fun openSettings(section: SettingsSection) {
        settingsSection = section
        screen = Screen.SETTINGS
    }

    var release by mutableStateOf<Release?>(null)
        private set
    var updateState by mutableStateOf(UpdateState.IDLE)
        private set
    var updateProgress by mutableStateOf(0f)
        private set
    var titles by mutableStateOf<List<Title>>(emptyList())
        private set
    var hero by mutableStateOf<Title?>(null)
        private set
    var artwork by mutableStateOf(ArtworkState.LOADING)
        private set
    var watchNext by mutableStateOf(WatchNextResult(WatchNextAccess.MISSING, emptyList()))
        private set
    /** Bumped each time the user presses Home, so the screen can reset focus. */
    var homePresses by mutableStateOf(0)
        private set

    /** Movies ("movie") and Shows ("tv") tabs: rows, load state and the title in the hero. */
    var rows by mutableStateOf<Map<String, List<Row>>>(emptyMap())
        private set
    var rowsState by mutableStateOf<Map<String, ArtworkState>>(emptyMap())
        private set
    var browseHero by mutableStateOf<Map<String, Title?>>(emptyMap())
        private set
    var myList by mutableStateOf<List<Title>>(emptyList())
        private set

    private var heroJob: Job? = null
    private var browseJob: Job? = null
    private val detailCache = HashMap<String, Title>()


    /* ---------- Search ---------- */

    var query by mutableStateOf("")
        private set
    var searchTitles by mutableStateOf<List<Title>>(emptyList())
        private set
    var searching by mutableStateOf(false)
        private set
    /** The remote's mic button asked for voice search; the search screen consumes it once. */
    var voicePending by mutableStateOf(false)
        private set

    fun consumeVoiceRequest(): Boolean = voicePending.also { voicePending = false }
    private var searchJob: Job? = null

    fun openSearch(voice: Boolean) {
        screen = Screen.SEARCH
        if (voice) voicePending = true
    }

    fun onQuery(q: String) {
        query = q
        searchJob?.cancel()
        if (q.trim().length < 2 || !foyer.tmdb.enabled) {
            searchTitles = emptyList(); searching = false
            return
        }
        searching = true
        searchJob = viewModelScope.launch {
            delay(350) // wait for typing to pause
            searchTitles = runCatching { foyer.tmdb.search(q) }.getOrDefault(emptyList())
            searching = false
        }
    }

    /** Installed apps whose name matches, best matches (name starts with the query) first. */
    fun searchApps(q: String = query): List<TvApp> {
        val t = q.trim().lowercase()
        if (t.isEmpty()) return emptyList()
        return apps.filter { t in it.label.lowercase() }.sortedBy { if (it.label.lowercase().startsWith(t)) 0 else 1 }
    }

    fun searchMyList(q: String = query): List<Title> {
        val t = q.trim().lowercase()
        return if (t.isEmpty()) emptyList() else myList.filter { t in it.name.lowercase() }
    }

    /* ---------- Safety list and device details ---------- */

    private val safetyFile = java.io.File(foyer.filesDir, "safety.json")
    /** Features the remote safety list switched off on this TV, with the reason. */
    var safetyOff by mutableStateOf(SafetyRules.disabled(SafetyRules.cached(safetyFile), DeviceInfo.current()))
        private set

    private fun refreshSafety() {
        viewModelScope.launch {
            safetyOff = SafetyRules.disabled(SafetyRules.refresh(foyer.http, safetyFile), DeviceInfo.current())
        }
    }

    fun deviceDetails(): List<Detail> = CompatReport.deviceDetails(foyer)

    fun reportText(): String = CompatReport.text(
        foyer,
        listOf(
            Detail("Home", homeMode.name.lowercase()),
            Detail("Home button service", if (redirectServiceOn) "on" else "off"),
            Detail("Other home screens", HomeSetup.otherHomes(foyer).joinToString { "${it.pkg}/${it.cls.substringAfterLast('.')}" }),
            Detail("Pro mode switched off", proDisabled.joinToString().ifEmpty { "nothing" }),
            Detail("Pro mode result", proMessage ?: "not run"),
            Detail("Continue watching", watchNext.access.name.lowercase()),
            Detail("Performance mode", foyer.profile?.tier?.label ?: "?"),
            Detail("Safety rules active", safetyOff.keys.joinToString().ifEmpty { "none" }),
        ),
        foyer.crashGuard.lastCrash,
    )

    /* ---------- Setup: default home ---------- */

    fun refreshSetup() {
        homeMode = HomeSetup.mode(foyer)
        redirectServiceOn = HomeSetup.redirectServiceOn(foyer)
        proDisabled = foyer.prefs.proDisabled
        refreshRecents()
    }

    fun finishOnboarding() {
        foyer.prefs.onboarded = true
        showOnboarding = false
        refreshSetup()
    }

    fun reopenOnboarding() { showOnboarding = true }

    fun openRedirectSettings() = HomeSetup.openAccessibilitySettings(foyer)

    fun changeRedirectEnabled(on: Boolean) {
        foyer.prefs.redirectEnabled = on
        redirectEnabled = on
    }

    fun runProMode() {
        safetyOff["proMode"]?.let { note ->
            proMessage = "Pro mode is switched off for this TV model. ${note.ifBlank { "It caused problems on TVs like this one." }}"
            return
        }
        proRun { ProMode.makeDefault(foyer, foyer.prefs) }
    }

    fun restoreTvHome() = proRun { ProMode.restore(foyer, foyer.prefs) }

    private fun proRun(block: suspend () -> ProMode.Outcome) {
        if (proBusy) return
        proBusy = true
        proMessage = "Look at the TV: if it asks to allow debugging, choose Always allow, then OK."
        viewModelScope.launch {
            proMessage = when (val r = block()) {
                is ProMode.Outcome.Done -> when {
                    HomeSetup.isDefault(foyer) && r.switchedOff.isEmpty() -> "Done. Froyer is now the TV's home screen."
                    HomeSetup.isDefault(foyer) -> "Done. Froyer is now the TV's home screen. Switched off: ${r.switchedOff.joinToString()}."
                    else -> "Done. The TV's own home screen is back on."
                }
                is ProMode.Outcome.Failed -> when (r.problem) {
                    ProMode.Problem.DEBUGGING_OFF ->
                        "Debugging is off. Turn on Developer options and USB debugging in the TV's settings, then try again."
                    ProMode.Problem.NOT_ALLOWED ->
                        "The TV didn't allow it. Try again and choose Always allow on the TV's prompt."
                    ProMode.Problem.REFUSED ->
                        "This TV kept its own home screen, so nothing was changed. The Home button service still sends you to Froyer."
                    ProMode.Problem.UNSAFE ->
                        "On this TV, switching the old home screen off can make it restart over and over, so Froyer left it alone. " +
                            "The Home button service still sends you to Froyer."
                }
            }
            proBusy = false
            refreshSetup()
        }
    }

    /* ---------- Updates ---------- */

    fun checkForUpdate(manual: Boolean = true) {
        if (updateState == UpdateState.CHECKING || updateState == UpdateState.DOWNLOADING) return
        updateState = UpdateState.CHECKING
        viewModelScope.launch {
            val r = Updater.check(foyer.http)
            if (r !is CheckResult.Failed) foyer.prefs.lastUpdateCheck = System.currentTimeMillis()
            release = (r as? CheckResult.Newer)?.release
            updateState = when {
                r is CheckResult.Newer -> UpdateState.AVAILABLE
                !manual -> UpdateState.IDLE
                r is CheckResult.Failed -> UpdateState.CHECK_FAILED
                else -> UpdateState.UP_TO_DATE
            }
        }
    }

    fun installUpdate() {
        val r = release ?: return
        if (!Updater.canInstall(foyer)) {
            updateState = UpdateState.NEEDS_PERMISSION
            Updater.openInstallPermission(foyer)
            return
        }
        updateState = UpdateState.DOWNLOADING
        updateProgress = 0f
        viewModelScope.launch {
            updateState = try {
                val apk = Updater.download(foyer.http, r, foyer.cacheDir) { p -> updateProgress = p }
                Updater.install(foyer, apk)
                UpdateState.INSTALLING
            } catch (e: Exception) {
                UpdateState.FAILED
            }
        }
    }

    fun changeAutoUpdateCheck(on: Boolean) {
        foyer.prefs.autoUpdateCheck = on
        autoUpdateCheck = on
    }

    /* ---------- Home, apps and content settings ---------- */

    fun setAppHidden(pkg: String, hidden: Boolean) {
        val now = if (hidden) hiddenApps + pkg else hiddenApps - pkg
        foyer.prefs.hiddenApps = now
        hiddenApps = now
        rebuildApps()
    }

    fun changeShowTitlesOnHome(on: Boolean) { foyer.prefs.showTitlesOnHome = on; showTitlesOnHome = on }

    fun changeShowAppsOnHome(on: Boolean) { foyer.prefs.showAppsOnHome = on; showAppsOnHome = on }

    /** Changing the region reloads everything that depends on where titles stream. */
    fun setRegion(code: String?) {
        foyer.prefs.regionOverride = code
        regionOverride = code
        reloadContent()
    }

    fun clearMyList() {
        myList = emptyList()
        foyer.prefs.myList = "[]"
    }

    /** Drops cached artwork and lists; they reload on demand. */
    fun clearCaches() {
        val loader = foyer.imageLoader
        loader?.memoryCache?.clear()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { loader?.diskCache?.clear() }
            reloadContent()
        }
    }

    private fun reloadContent() {
        providerIds = null; shelves.clear(); preferred.clear()
        foyer.cacheDir.listFiles()?.filter { it.name == "tmdb.json" || it.name.startsWith("browse_") }?.forEach { it.delete() }
        rows = emptyMap(); rowsState = emptyMap(); browseHero = emptyMap(); forYou = emptyList()
        detailCache.clear()
        hero = null; titles = emptyList()
        artwork = ArtworkState.LOADING
        loadTitles()
        refreshForYou()
    }

    val hasArtwork: Boolean get() = foyer.tmdb.enabled

    fun loadRows(type: String) {
        if (!foyer.tmdb.enabled || rowsState[type] == ArtworkState.READY || rowsState[type] == ArtworkState.LOADING) return
        rowsState = rowsState + (type to ArtworkState.LOADING)
        viewModelScope.launch {
            val filter = myProviderFilter()
            val result = runCatching { foyer.tmdb.browse(type, region(), foyer.cacheDir.resolve("browse_${type}_${filter?.hashCode() ?: 0}.json"), filter) }.getOrNull()
            if (result.isNullOrEmpty()) {
                rowsState = rowsState + (type to ArtworkState.FAILED)
            } else {
                rows = rows + (type to result)
                rowsState = rowsState + (type to ArtworkState.READY)
                if (browseHero[type] == null) showInBrowseHero(type, result.first().items.first(), 0L)
            }
        }
    }

    /** Focus landed on a card in the Movies or Shows tab. */
    fun previewBrowse(type: String, t: Title) = showInBrowseHero(type, t, foyer.profile?.heroDebounceMs ?: 200L)

    private fun showInBrowseHero(type: String, t: Title, wait: Long) {
        browseJob?.cancel()
        browseJob = viewModelScope.launch {
            delay(wait)
            browseHero = browseHero + (type to (detailCache[key(t)] ?: t))
            val full = detailed(t)
            if (browseHero[type]?.id == t.id) browseHero = browseHero + (type to full)
        }
    }

    /** Fetches logo, length and providers for a browse title, once. */
    suspend fun detailed(t: Title): Title {
        if (t.detailed) return t
        detailCache[key(t)]?.let { return it }
        val full = withContext(Dispatchers.IO) {
            runCatching { foyer.tmdb.details(t.type, t.id, region()) }.getOrNull()
        } ?: return t
        detailCache[key(t)] = full
        return full
    }

    /** Pressing a card: make sure we know where it streams, then open it. */
    fun open(t: Title) {
        viewModelScope.launch { perform(watchAction(detailed(t))) }
    }

    fun inMyList(t: Title): Boolean = myList.any { it.id == t.id && it.type == t.type }

    fun toggleMyList(t: Title) {
        myList = if (inMyList(t)) myList.filterNot { it.id == t.id && it.type == t.type } else listOf(t) + myList
        foyer.prefs.myList = foyer.tmdb.serialize(myList).toString()
        refreshForYou()
    }

    private fun key(t: Title) = "${t.type}:${t.id}"

    fun refreshApps() {
        viewModelScope.launch {
            allApps = withContext(Dispatchers.IO) { Apps.load(foyer) }
            refreshInputs()
            rebuildApps()
        }
    }

    private fun customNames(): Map<String, String> = runCatching {
        val o = org.json.JSONObject(foyer.prefs.appNames); o.keys().asSequence().associateWith { o.getString(it) }
    }.getOrDefault(emptyMap())

    private fun customTiles(): Map<String, Int> = runCatching {
        val o = org.json.JSONObject(foyer.prefs.appTiles); o.keys().asSequence().associateWith { o.getInt(it) }
    }.getOrDefault(emptyMap())

    /** The app with the name and tile this profile gave it. */
    private fun personal(a: TvApp, names: Map<String, String>, tiles: Map<String, Int>): TvApp {
        val n = names[a.pkg]; val t = tiles[a.pkg]
        return if (n == null && t == null) a else TvApp(a.pkg, n ?: a.label, a.art, a.isBanner, a.isGame, t)
    }

    /** Gives the app in the open menu a new name; blank puts its own name back. */
    fun renameMenuApp(name: String) {
        val pkg = menuApp?.pkg ?: return
        val map = customNames().toMutableMap()
        if (name.isBlank()) map.remove(pkg) else map[pkg] = name.trim().take(24)
        foyer.prefs.appNames = org.json.JSONObject(map as Map<*, *>).toString()
        menuApp = null
        rebuildApps()
    }

    /** A colour tile for the app in the open menu, or null for its own icon. */
    fun setMenuAppTile(colour: Int?) {
        val pkg = menuApp?.pkg ?: return
        val map = customTiles().toMutableMap()
        if (colour == null) map.remove(pkg) else map[pkg] = colour
        foyer.prefs.appTiles = org.json.JSONObject(map as Map<*, *>).toString()
        menuApp = null
        rebuildApps()
    }

    private fun rebuildApps() {
        val names = customNames(); val tiles = customTiles()
        apps = (if (current.kids) Arrange.order(allApps, appOrder) { it.pkg }.filter { it.pkg in current.apps }
        else Arrange.order(allApps, appOrder) { it.pkg }.filter { it.pkg !in hiddenApps }).map { personal(it, names, tiles) }
        recents = Arrange.recents(Arrange.launchesFromJson(foyer.prefs.launches), usageMap, apps, { it.pkg })
    }

    /* ---------- Arranging apps and rows ---------- */

    var appOrder by mutableStateOf(foyer.prefs.appOrder)
        private set
    var appRows by mutableStateOf(Arrange.rowsFromJson(foyer.prefs.appRows))
        private set
    /** The app being moved with the D-pad, if any. */
    var movingPkg by mutableStateOf<String?>(null)
        private set
    /** App whose menu is open, and whether Move is offered there. */
    var menuApp by mutableStateOf<TvApp?>(null)
        private set
    var menuCanMove by mutableStateOf(false)
        private set
    /** Asks the screen to focus this app's tile again (after its menu closes). */
    var focusPkg by mutableStateOf<String?>(null)
        private set
    var focusTick by mutableStateOf(0)
        private set

    /** Where the app's tile is on screen, so its menu opens beside it. */
    var menuAnchor by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
        private set

    fun openAppMenu(app: TvApp, canMove: Boolean, anchor: androidx.compose.ui.geometry.Rect? = null) {
        menuApp = app
        menuCanMove = canMove
        menuAnchor = anchor?.takeIf { !it.isEmpty }
    }

    fun openMenuApp() {
        val pkg = menuApp?.pkg ?: return
        menuApp = null
        launchApp(pkg)
    }

    fun closeAppMenu() {
        val pkg = menuApp?.pkg
        menuApp = null
        if (pkg != null) refocus(pkg)
    }

    private fun refocus(pkg: String) { focusPkg = pkg; focusTick++ }

    /** The screen has put focus back; coming back to it later starts at the top as usual. */
    fun consumeFocus() { focusPkg = null }

    fun startMove() {
        val pkg = menuApp?.pkg ?: return
        menuApp = null
        movingPkg = pkg
        refocus(pkg)
    }

    fun moveBy(delta: Int) {
        val pkg = movingPkg ?: return
        saveOrder(Arrange.move(apps.map { it.pkg }, pkg, delta))
    }

    fun endMove() { movingPkg = null }

    fun moveToFront() {
        val pkg = menuApp?.pkg ?: return
        saveOrder(Arrange.toFront(apps.map { it.pkg }, pkg))
        closeAppMenu()
    }

    /** [visible] is the new order of the shown apps; hidden apps keep their places after them. */
    private fun saveOrder(visible: List<String>) {
        val hidden = Arrange.order(allApps, appOrder) { it.pkg }.map { it.pkg }.filter { it !in visible }
        appOrder = visible + hidden
        foyer.prefs.appOrder = appOrder
        rebuildApps()
    }

    fun resetOrder() {
        appOrder = emptyList()
        foyer.prefs.appOrder = emptyList()
        rebuildApps()
    }

    fun toggleInRow(name: String) {
        val pkg = menuApp?.pkg ?: return
        appRows = Arrange.toggleInRow(appRows, name, pkg)
        foyer.prefs.appRows = Arrange.rowsToJson(appRows)
    }

    fun deleteRow(name: String) {
        appRows = appRows.filter { it.name != name }
        foyer.prefs.appRows = Arrange.rowsToJson(appRows)
    }

    fun rowApps(row: AppRow): List<TvApp> = row.pkgs.mapNotNull { p -> apps.firstOrNull { it.pkg == p } }

    fun hideMenuApp() {
        val pkg = menuApp?.pkg ?: return
        menuApp = null
        setAppHidden(pkg, true)
    }

    fun menuAppInfo() { menuApp?.pkg?.let { Apps.openInfo(foyer, it) }; menuApp = null }

    fun uninstallMenuApp() { menuApp?.pkg?.let { Apps.uninstall(foyer, it) }; menuApp = null }

    /* ---------- Recently used ---------- */

    var recents by mutableStateOf<List<TvApp>>(emptyList())
        private set
    var usageAccess by mutableStateOf(Usage.granted(foyer))
        private set
    var usageMessage by mutableStateOf<String?>(null)
        private set
    private var usageMap: Map<String, Long> = emptyMap()

    /** Opens an app and remembers it for Recently used (on this TV only). */
    fun launchApp(pkg: String) {
        if (if (Builtins.isBuiltin(pkg)) openBuiltin(pkg) else Apps.launch(foyer, pkg)) {
            foyer.prefs.launches = Arrange.recordLaunch(foyer.prefs.launches, pkg, System.currentTimeMillis())
            rebuildApps()
        }
    }

    fun refreshRecents() {
        viewModelScope.launch {
            usageAccess = Usage.granted(foyer)
            usageMap = withContext(Dispatchers.IO) { Usage.lastUsed(foyer) }
            rebuildApps()
        }
    }

    /** Lets Recently used include apps opened from the TV's own menus. */
    fun allowUsageAccess() {
        if (Usage.canOpenSettings(foyer)) { Usage.openSettings(foyer); return }
        if (proBusy) return
        proBusy = true
        usageMessage = "Look at the TV: if it asks to allow debugging, choose Always allow, then OK."
        viewModelScope.launch {
            usageMessage = when (val r = ProMode.grantUsageAccess(foyer)) {
                is ProMode.Outcome.Done -> "Done. Recently used now includes apps opened outside Froyer."
                is ProMode.Outcome.Failed -> when (r.problem) {
                    ProMode.Problem.DEBUGGING_OFF ->
                        "This TV hides the setting, so Froyer needs debugging: turn on Developer options and USB debugging, then try again."
                    ProMode.Problem.NOT_ALLOWED -> "The TV didn't allow it. Try again and choose Always allow."
                    else -> "This TV didn't allow it. Recently used still shows the apps you open from Froyer."
                }
            }
            proBusy = false
            refreshRecents()
        }
    }

    /* ---------- Home rows, inputs and start-up ---------- */

    /** Inputs with something plugged in; [allInputs] is every input, for Settings. */
    var inputs by mutableStateOf<List<TvInput>>(emptyList())
        private set
    var allInputs by mutableStateOf<List<TvInput>>(emptyList())
        private set
    private val stopWatchingInputs = SystemSettings.watchInputs(foyer) { refreshInputs() }

    fun refreshInputs() {
        viewModelScope.launch {
            inputs = withContext(Dispatchers.IO) { SystemSettings.connectedInputs(foyer) }
            allInputs = withContext(Dispatchers.IO) { SystemSettings.inputs(foyer) }
        }
    }

    override fun onCleared() {
        stopWatchingInputs()
        super.onCleared()
    }
    var showInputsOnHome by mutableStateOf(foyer.prefs.showInputsOnHome)
        private set
    var showRecentOnHome by mutableStateOf(foyer.prefs.showRecentOnHome)
        private set
    var showGamesOnHome by mutableStateOf(foyer.prefs.showGamesOnHome)
        private set
    var topShelf by mutableStateOf(foyer.prefs.topShelf)
        private set
    var startTarget by mutableStateOf(StartTarget.parse(foyer.prefs.startup))
        private set

    fun changeShowInputsOnHome(on: Boolean) { foyer.prefs.showInputsOnHome = on; showInputsOnHome = on }
    fun changeShowRecentOnHome(on: Boolean) { foyer.prefs.showRecentOnHome = on; showRecentOnHome = on }
    fun changeShowGamesOnHome(on: Boolean) { foyer.prefs.showGamesOnHome = on; showGamesOnHome = on }
    fun changeTopShelf(on: Boolean) { foyer.prefs.topShelf = on; topShelf = on }

    var compact by mutableStateOf(foyer.prefs.compact)
        private set

    fun changeCompact(on: Boolean) { foyer.prefs.compact = on; compact = on }

    fun changeStartTarget(t: StartTarget) {
        foyer.prefs.startup = t.encode()
        startTarget = t
    }

    fun openInput(input: TvInput) { SystemSettings.openInput(foyer, input) }

    /* ---------- Built-in tools ---------- */

    private fun openBuiltin(pkg: String): Boolean {
        when (pkg) {
            Builtins.FILES -> openFiles(null)
            Builtins.INFO -> screen = Screen.TVINFO
            Builtins.BROWSER -> Apps.start(foyer, android.content.Intent(foyer, BrowserActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            Builtins.MANAGER -> { screen = Screen.APPMANAGER; refreshManager() }
            else -> return false
        }
        return true
    }

    /* ---------- App manager, clean-up and data saver ---------- */

    var installed by mutableStateOf<List<InstalledApp>?>(null)
        private set
    var cleanGroups by mutableStateOf<List<GroupState>>(emptyList())
        private set
    var cleanMessage by mutableStateOf<String?>(null)
        private set
    var dataSaver by mutableStateOf(foyer.prefs.dataSaver)
        private set

    fun changeDataSaver(on: Boolean) { foyer.setDataSaver(on); dataSaver = on }

    fun refreshManager() {
        viewModelScope.launch {
            installed = withContext(Dispatchers.IO) { InstalledApps.load(foyer, usageMap) }
            refreshClean()
        }
    }

    private fun refreshClean() {
        val homes = HomeSetup.otherHomes(foyer).map { it.pkg }.toSet()
        cleanGroups = Debloat.state(foyer, homes)
    }

    /** Switches a group of the TV maker's apps off or back on, through debugging. */
    fun setGroup(g: GroupState, off: Boolean) = cleanRun(g.present, on = !off)

    /** Switches back on everything the clean-up switched off. */
    fun restoreClean() = cleanRun(foyer.prefs.cleaned.toList(), on = true)

    private fun cleanRun(pkgs: List<String>, on: Boolean) {
        if (proBusy || pkgs.isEmpty()) return
        proBusy = true
        cleanMessage = "Look at the TV: if it asks to allow debugging, choose Always allow, then OK."
        viewModelScope.launch {
            cleanMessage = when (val r = ProMode.setEnabled(foyer, pkgs, on)) {
                is ProMode.Outcome.Done -> {
                    foyer.prefs.cleaned = if (on) foyer.prefs.cleaned - r.switchedOff.toSet() else foyer.prefs.cleaned + r.switchedOff
                    if (r.switchedOff.isEmpty()) "The TV didn't change anything." else null
                }
                is ProMode.Outcome.Failed -> when (r.problem) {
                    ProMode.Problem.DEBUGGING_OFF -> "Clean-up needs USB debugging. Turn it on in Developer options, then try again."
                    ProMode.Problem.NOT_ALLOWED -> "The TV didn't allow it. Try again and choose Always allow."
                    else -> "The TV refused the change."
                }
            }
            proBusy = false
            refreshClean()
        }
    }

    fun cleanedCount() = foyer.prefs.cleaned.size

    fun uninstall(pkg: String) { Apps.uninstall(foyer, pkg) }
    fun appInfo(pkg: String) { Apps.openInfo(foyer, pkg) }

    /* ---------- Ad and tracker blocker ---------- */

    var adLevel by mutableStateOf(AdBlock.current(foyer))
        private set
    var adMessage by mutableStateOf<String?>(null)
        private set

    fun changeAdLevel(level: AdBlock.Level) {
        if (proBusy) return
        proBusy = true
        adMessage = "Look at the TV: if it asks to allow debugging, choose Always allow, then OK."
        viewModelScope.launch {
            val r = ProMode.setDns(foyer, level)
            adMessage = when {
                r is ProMode.Outcome.Done -> { adLevel = level; if (level.host == null) "Blocking is off." else "On for every app. Changes reach apps as they reconnect." }
                (r as ProMode.Outcome.Failed).problem == ProMode.Problem.DEBUGGING_OFF -> "Blocking needs USB debugging. Turn it on in Developer options, then try again."
                r.problem == ProMode.Problem.NOT_ALLOWED -> "The TV didn't allow it. Try again and choose Always allow."
                else -> "This TV doesn't support Private DNS, so blocking can't be switched on."
            }
            proBusy = false
        }
    }

    /* ---------- TV info and speed test ---------- */

    var speed by mutableStateOf(SpeedState())
        private set

    fun tvInfo() = TvInfoState(
        device = CompatReport.deviceDetails(foyer).filter { it.label != "Froyer" },
        live = TvInfo.live(foyer),
        network = TvInfo.network(foyer),
        volumes = Files.volumes(foyer),
        speed = speed,
    )

    fun runSpeedTest() {
        if (speed.running) return
        speed = SpeedState(running = true)
        viewModelScope.launch {
            speed = try {
                val ping = SpeedTest.ping(foyer.http)
                speed = speed.copy(pingMs = ping)
                val mbps = SpeedTest.download(foyer.http) { m ->
                    viewModelScope.launch { speed = speed.copy(mbps = m) }
                }
                SpeedState(mbps = mbps, pingMs = ping)
            } catch (e: Exception) {
                SpeedState(failed = true)
            }
        }
    }

    /* ---------- Files and USB drives ---------- */

    var files by mutableStateOf(FilesState(false, emptyList(), null, null, emptyList()))
        private set
    /** A USB drive was just connected (shown as a pop-up while Froyer is on screen). */
    var usbMounted by mutableStateOf<Volume?>(null)
        private set

    /** Opens Files on [volumeRoot] (a USB drive), or where it was last. */
    fun openFiles(volumeRoot: java.io.File?) {
        screen = Screen.FILES
        usbMounted = null
        refreshFiles(volumeRoot)
    }

    fun refreshFiles(volumeRoot: java.io.File? = null) {
        viewModelScope.launch {
            val can = Files.canReadAll(foyer)
            val vols = withContext(Dispatchers.IO) { Files.volumes(foyer) }
            val vol = vols.firstOrNull { it.root == volumeRoot } ?: vols.firstOrNull { it.root == files.volume?.root } ?: vols.firstOrNull()
            val dir = files.dir?.takeIf { volumeRoot == null && vol != null && it.path.startsWith(vol.root.path) && it.exists() } ?: vol?.root
            files = files.copy(canRead = can, volumes = vols, volume = vol, dir = dir,
                entries = if (can && dir != null) withContext(Dispatchers.IO) { Files.list(dir) } else emptyList())
        }
    }

    fun openVolume(v: Volume) {
        files = files.copy(volume = v, dir = v.root)
        listDir(v.root)
    }

    private fun listDir(dir: java.io.File) {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { Files.list(dir) }
            files = files.copy(dir = dir, entries = list)
        }
    }

    fun openEntry(e: Entry) {
        if (e.kind == Kind.FOLDER) { listDir(e.file); return }
        if (!Files.open(foyer, e.file)) {
            files = files.copy(message = when (e.kind) {
                Kind.VIDEO -> "No video player on this TV. VLC is free on the Play Store."
                Kind.AUDIO -> "No music player on this TV. VLC is free on the Play Store."
                else -> "No app on this TV can open ${e.name.substringAfterLast('.', "this file")} files."
            })
            if (e.kind == Kind.VIDEO || e.kind == Kind.AUDIO) Apps.openStorePage(foyer, "org.videolan.vlc")
        }
    }

    fun filesUp() {
        val dir = files.dir ?: return
        if (dir == files.volume?.root) return
        dir.parentFile?.let(::listDir)
    }

    fun deleteEntry(e: Entry) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { e.file.delete() }.getOrDefault(false) }
            files = files.copy(message = if (ok) null else "Couldn't delete ${e.name}.")
            files.dir?.let(::listDir)
        }
    }

    /** Access to every folder: the TV's own setting where it has one, otherwise through debugging. */
    fun allowFileAccess() {
        Files.accessSettings(foyer)?.let { Apps.start(foyer, it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); return }
        if (proBusy) return
        proBusy = true
        files = files.copy(message = "Look at the TV: if it asks to allow debugging, choose Always allow, then OK.")
        viewModelScope.launch {
            val r = ProMode.grantAllFiles(foyer)
            files = files.copy(message = when {
                r is ProMode.Outcome.Done -> null
                (r as ProMode.Outcome.Failed).problem == ProMode.Problem.DEBUGGING_OFF ->
                    "This TV hides the setting. Turn on USB debugging in Developer options, then try again."
                else -> "The TV didn't allow it. Try again and choose Always allow."
            })
            proBusy = false
            refreshFiles()
        }
    }

    fun onUsbMounted(root: java.io.File) {
        viewModelScope.launch {
            val v = withContext(Dispatchers.IO) { Files.volumes(foyer) }.firstOrNull { it.root == root && it.removable }
            if (v != null && screen != Screen.FILES) usbMounted = v
            if (screen == Screen.FILES) refreshFiles()
        }
    }

    fun onUsbRemoved() {
        usbMounted = null
        if (screen == Screen.FILES) refreshFiles()
    }

    fun dismissUsb() { usbMounted = null }

    /* ---------- Screensaver ---------- */

    var ambientStyle by mutableStateOf(AmbientStyle.parse(foyer.prefs.ambientStyle))
        private set
    var ambientClock by mutableStateOf(foyer.prefs.ambientClock)
        private set
    var ambientWeather by mutableStateOf(foyer.prefs.ambientWeather)
        private set
    var ambientSeconds by mutableStateOf(foyer.prefs.ambientSeconds)
        private set
    var weatherCity by mutableStateOf(foyer.prefs.weatherCity)
        private set
    var dreamMessage by mutableStateOf<String?>(null)
        private set
    private var dreamSettingsShown = false

    fun changeAmbientStyle(s: AmbientStyle) { foyer.prefs.ambientStyle = s.name; ambientStyle = s }
    fun changeAmbientClock(on: Boolean) { foyer.prefs.ambientClock = on; ambientClock = on }
    fun changeAmbientWeather(on: Boolean) { foyer.prefs.ambientWeather = on; ambientWeather = on }
    fun changeAmbientSeconds(s: Int) { foyer.prefs.ambientSeconds = s; ambientSeconds = s }
    fun changeWeatherCity(city: String) { foyer.prefs.weatherCity = city.trim(); weatherCity = city.trim() }

    fun startScreensaver() {
        Apps.start(foyer, android.content.Intent(foyer, AmbientActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Makes this the TV's screensaver: through debugging where the TV's settings hide it, else the TV's own settings. */
    fun useAsTvScreensaver() {
        if (proBusy) return
        val settings = android.content.Intent(android.provider.Settings.ACTION_DREAM_SETTINGS)
        // First press: the TV's own screensaver settings. Pressed again (it wasn't listed there), or
        // once the TV already trusts debugging: set it directly.
        if (!foyer.prefs.adbTrusted && !dreamSettingsShown && settings.resolveActivity(foyer.packageManager) != null) {
            dreamSettingsShown = true
            HomeSetup.startFirst(foyer, settings)
            dreamMessage = "Choose Froyer under Screensaver. If it isn't listed, turn on USB debugging in Developer options and press this again."
            return
        }
        proBusy = true
        dreamMessage = "Look at the TV: if it asks to allow debugging, choose Always allow, then OK."
        viewModelScope.launch {
            dreamMessage = when (val r = ProMode.setScreensaver(foyer)) {
                is ProMode.Outcome.Done -> "Done. This is now the TV's screensaver. The TV's settings decide when it starts."
                is ProMode.Outcome.Failed -> when (r.problem) {
                    ProMode.Problem.DEBUGGING_OFF -> "Debugging is off. Turn on USB debugging in Developer options, then try again."
                    ProMode.Problem.NOT_ALLOWED -> "The TV didn't allow it. Try again and choose Always allow."
                    else -> "This TV kept its own screensaver."
                }
            }
            proBusy = false
        }
    }

    /* ---------- Quick settings and sleep timer ---------- */

    var quickOpen by mutableStateOf(false)
    /** Bumped when Quick settings closes, so its top-bar button takes focus back. */
    var quickClosed by mutableStateOf(0)
        private set
    var sleepEndsAt by mutableStateOf(0L)
        private set

    fun closeQuick() {
        if (!quickOpen) return
        quickOpen = false
        quickClosed++
    }

    fun sleepAvailable(): Boolean = SleepTimer.available(foyer, foyer.prefs)

    /** Off → 15 → 30 → 45 → 60 → 90 → 120 minutes → off. */
    fun cycleSleep() {
        val left = if (sleepEndsAt == 0L) null else ceil((sleepEndsAt - System.currentTimeMillis()) / 60_000.0).toInt()
        SleepTimer.set(foyer, foyer.prefs, SleepTimer.next(left))
    }

    /* ---------- Profiles and Kids ---------- */

    var profiles by mutableStateOf(loadProfiles())
        private set
    var current by mutableStateOf(profiles.firstOrNull { it.id == foyer.prefs.profileId } ?: profiles.first())
        private set
    val isKids: Boolean get() = current.kids
    /** "Who's watching?" is showing. When [pickerForced] (start-up, wake), Back can't close it. */
    var pickerOpen by mutableStateOf(foyer.prefs.onboarded)
        private set
    var pickerForced by mutableStateOf(pickerOpen)
        private set
    var managing by mutableStateOf(false)
        private set
    /** Profile being created or edited. */
    var editing by mutableStateOf<Profile?>(null)
        private set
    var editingIsNew by mutableStateOf(false)
        private set
    var pinPrompt by mutableStateOf<PinPrompt?>(null)
        private set
    var kidsLock by mutableStateOf(KidsLock.NONE)
        private set
    var kidsLeft by mutableStateOf<Int?>(null)
        private set
    var kidsRows by mutableStateOf<List<Row>>(emptyList())
        private set
    val hasPin: Boolean get() = foyer.prefs.pinHash.isNotBlank()

    private fun loadProfiles(): List<Profile> {
        var list = Profiles.fromJson(foyer.prefs.profiles)
        if (!foyer.prefs.kidsSeeded) {
            if (list.none { it.kids }) list = list + Profiles.defaultKids { Apps.isInstalled(foyer, it) }
            foyer.prefs.profiles = Profiles.toJson(list)
            foyer.prefs.kidsSeeded = true
        }
        return list
    }

    fun openPicker(forced: Boolean = false) {
        pickerOpen = true
        pickerForced = forced
    }

    fun closePicker() {
        if (managing) { managing = false; return }
        if (!pickerForced) pickerOpen = false
    }

    fun chooseProfile(p: Profile) {
        if (managing) { startEdit(p); return }
        when {
            current.kids && !p.kids && hasPin -> askPin { switchTo(p) }
            // Kids is locked by the parent PIN, so one is set before the first visit.
            p.kids && !hasPin -> askNewPin { switchTo(p) }
            else -> switchTo(p)
        }
    }

    /** Edit mode on the picker. From a Kids profile, a parent's PIN is needed first. */
    fun toggleManage() = guarded { managing = !managing }

    fun addProfile() {
        if (profiles.size >= Profiles.MAX) return
        guarded {
            editing = Profile(Profiles.newId(profiles), "", Profiles.nextColour(profiles), Profiles.nextFace(profiles))
            editingIsNew = true
        }
    }

    fun startEdit(p: Profile) { editing = p; editingIsNew = false }

    fun cancelEdit() { editing = null }

    fun saveProfile(p: Profile) {
        val clean = p.copy(
            name = p.name.trim().ifBlank { if (p.kids) "Kids" else "Profile" }.take(20),
            kids = p.kids && p.id != Profiles.MAIN,
        )
        if (clean.kids && !hasPin) askNewPin { commitProfile(clean) } else commitProfile(clean)
    }

    private fun commitProfile(p: Profile) {
        profiles = if (profiles.any { it.id == p.id }) profiles.map { if (it.id == p.id) p else it } else profiles + p
        foyer.prefs.profiles = Profiles.toJson(profiles)
        if (p.id == current.id) {
            current = p
            rebuildApps()
            KidsClock.refresh()
            if (p.kids) loadKids()
        }
        editing = null
    }

    fun deleteProfile(p: Profile) {
        if (p.id == Profiles.MAIN) return
        profiles = profiles.filter { it.id != p.id }
        foyer.prefs.profiles = Profiles.toJson(profiles)
        foyer.prefs.deleteProfileData(p.id)
        editing = null
        if (current.id == p.id) switchTo(profiles.first())
        if (profiles.size < 2) { managing = false; pickerForced = false }
    }

    private fun switchTo(p: Profile) {
        KidsFeedback.play(Sound.PROFILE)
        val onlyBefore = onlyMine
        foyer.prefs.profileId = p.id
        current = p
        pickerOpen = false; pickerForced = false; managing = false
        val prefs = foyer.prefs
        hiddenApps = prefs.hiddenApps
        showTitlesOnHome = prefs.showTitlesOnHome
        showAppsOnHome = prefs.showAppsOnHome
        showInputsOnHome = prefs.showInputsOnHome
        showRecentOnHome = prefs.showRecentOnHome
        showGamesOnHome = prefs.showGamesOnHome
        appOrder = prefs.appOrder
        appRows = Arrange.rowsFromJson(prefs.appRows)
        topShelf = prefs.topShelf
        compact = prefs.compact
        onlyMine = prefs.onlyMine
        myList = runCatching { foyer.tmdb.parse(JSONArray(prefs.myList)) }.getOrDefault(emptyList())
        screen = Screen.HOME
        rebuildApps()
        if (onlyMine != onlyBefore) reloadContent() else refreshForYou()
        if (liveChannels.isNotEmpty()) liveRows = LiveTv.rows(liveChannels, prefs.liveFavourites)
        KidsClock.refresh()
        if (p.kids) loadKids()
    }

    /** Runs [action] at once, or after the parent PIN when a Kids profile is in use. */
    private fun guarded(action: () -> Unit) { if (isKids && hasPin) askPin(action) else action() }

    fun askPin(onOk: () -> Unit) { pinPrompt = PinPrompt(create = false, onOk = onOk) }

    fun askNewPin(onOk: () -> Unit) { pinPrompt = PinPrompt(create = true, onOk = onOk) }

    /** Checks or sets the PIN. Returns false when it's wrong. */
    fun submitPin(pin: String): Boolean {
        val prompt = pinPrompt ?: return false
        val hash = Profiles.hashPin(pin, foyer.prefs.pinSalt)
        if (prompt.create) foyer.prefs.pinHash = hash
        else if (hash != foyer.prefs.pinHash) { KidsFeedback.play(Sound.ERROR); return false }
        pinPrompt = null
        prompt.onOk()
        return true
    }

    fun cancelPin() { pinPrompt = null }

    fun changePin() = askPin { askNewPin { } }

    /** Time's up: a parent adds 30 minutes. */
    fun grantTime() = askPin { KidsClock.grant(30) }

    fun loadKids() {
        if (!foyer.tmdb.enabled || !current.kids) { kidsRows = emptyList(); return }
        val allowed = Services.all.filter { s -> s.packages.any { it in current.apps } }
        if (allowed.isEmpty()) { kidsRows = emptyList(); return }
        viewModelScope.launch {
            val ids = providerIds ?: runCatching { foyer.tmdb.providerIds(region()) }.getOrNull()
                ?.takeIf { it.isNotEmpty() }?.also { providerIds = it }
            val filter = ids?.let { m -> allowed.flatMap { m[it.label].orEmpty().take(1) }.joinToString("|").ifBlank { null } }
            if (filter == null) { kidsRows = emptyList(); return@launch }
            kidsRows = runCatching { foyer.tmdb.kids(region(), foyer.cacheDir.resolve("kids_${filter.hashCode()}.json"), filter) }.getOrDefault(emptyList())
        }
    }

    /** Opens a kids title in one of the allowed apps. */
    fun openKidsTitle(t: Title) {
        viewModelScope.launch {
            val full = detailed(t)
            val allowed = Services.all.filter { s -> s.packages.any { it in current.apps } }
            val service = full.providers.firstNotNullOfOrNull { Services.forProviderName(it)?.takeIf { s -> s in allowed } } ?: allowed.firstOrNull() ?: return@launch
            val pkg = service.packages.first { it in current.apps }
            perform(Watch.Open(service.label, pkg, full))
        }
    }

    /* ---------- Language and accessibility ---------- */

    var language by mutableStateOf(foyer.prefs.language)
        private set
    var reduceMotion by mutableStateOf(foyer.prefs.reduceMotion)
        private set

    fun changeLanguage(code: String) {
        foyer.prefs.language = code
        language = code
        app.foyer.launcher.ui.Lang.setting = code
    }

    var sounds by mutableStateOf(foyer.prefs.sounds)
        private set
    var vibration by mutableStateOf(foyer.prefs.vibration)
        private set

    fun changeSounds(on: Boolean) { foyer.prefs.sounds = on; sounds = on; KidsFeedback.sounds = on }

    fun changeVibration(on: Boolean) { foyer.prefs.vibration = on; vibration = on; KidsFeedback.vibration = on }

    fun changeReduceMotion(on: Boolean) {
        foyer.prefs.reduceMotion = on
        reduceMotion = on
        app.foyer.launcher.ui.Motion.reduced = on
    }

    /* ---------- Quit ---------- */

    /** Set while the close animation plays; MainActivity finishes the quit when it ends. */
    var quitting by mutableStateOf(false)

    fun quit() {
        if (homeMode == HomeMode.DEFAULT) return
        quitting = true
    }

    /* ---------- Remote button shortcuts ---------- */

    var keyMap by mutableStateOf(RemoteKeys.parse(foyer.prefs.keyMap))
        private set
    /** Waiting for a button press to map. */
    var capturing by mutableStateOf(false)
        private set
    /** The button being given an action. */
    var choosingKey by mutableStateOf<Int?>(null)
        private set

    fun startCapture() {
        choosingKey = null
        capturing = true
        RemoteKeys.capture = { code -> capturing = false; choosingKey = code }
    }

    fun cancelCapture() {
        capturing = false
        choosingKey = null
        RemoteKeys.capture = null
    }

    fun editKey(code: Int) { choosingKey = code }

    /** Gives the chosen button [action], or removes its shortcut when null. */
    fun mapKey(action: KeyAction?) {
        val k = choosingKey ?: return
        keyMap = if (action == null) keyMap - k else keyMap + (k to action)
        foyer.prefs.keyMap = RemoteKeys.toJson(keyMap)
        choosingKey = null
    }

    /* ---------- Hidden menus ---------- */

    var hiddenMenus by mutableStateOf<List<HiddenMenu>?>(null)
        private set

    fun scanHiddenMenus() {
        if (hiddenMenus != null) return
        viewModelScope.launch { hiddenMenus = withContext(Dispatchers.IO) { runCatching { HiddenMenus.scan(foyer) }.getOrDefault(emptyList()) } }
    }

    fun openHiddenMenu(m: HiddenMenu) {
        if (!HiddenMenus.open(foyer, m)) KidsFeedback.play(Sound.ERROR)
    }

    /* ---------- Backup and restore ---------- */

    /** Result of the last backup or restore, in plain words. */
    var backupMessage by mutableStateOf<String?>(null)
        private set
    /** The newest backup found, as a date, or null. */
    var latestBackup by mutableStateOf<String?>(null)
        private set

    private fun backupDate(f: java.io.File) =
        java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(f.lastModified()))

    fun findBackup() {
        if (!Files.canReadAll(foyer)) { latestBackup = null; return }
        viewModelScope.launch { latestBackup = withContext(Dispatchers.IO) { runCatching { Backup.latest(foyer) }.getOrNull() }?.let(::backupDate) }
    }

    fun backUp() {
        if (!Files.canReadAll(foyer)) { allowFileAccess(); return }
        viewModelScope.launch {
            val f = withContext(Dispatchers.IO) { runCatching { Backup.save(foyer, foyer.prefs) }.getOrNull() }
            backupMessage = if (f != null) "Saved to ${if (f.absolutePath.contains("Download")) "this TV" else "the USB drive"}" else "Couldn't save the backup"
            findBackup()
        }
    }

    /** Puts the newest backup back, then restarts Froyer so every screen reloads it. */
    fun restoreBackup() {
        if (!Files.canReadAll(foyer)) { allowFileAccess(); return }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { Backup.latest(foyer)?.let { Backup.restore(foyer, it) } ?: false }.getOrDefault(false) }
            if (!ok) { backupMessage = "No backup found"; return@launch }
            foyer.packageManager.getLaunchIntentForPackage(foyer.packageName)
                ?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                ?.let { Apps.start(foyer, it) }
            Runtime.getRuntime().exit(0)
        }
    }

    /* ---------- Live TV ---------- */

    var liveRows by mutableStateOf<List<Pair<String, List<Channel>>>>(emptyList())
        private set
    var liveState by mutableStateOf(LiveState.LOADING)
        private set
    var playlistUrl by mutableStateOf(foyer.prefs.playlistUrl)
        private set
    private var liveChannels: List<Channel> = emptyList()

    fun loadLive(force: Boolean = false) {
        if (!force && liveChannels.isNotEmpty()) { liveRows = LiveTv.rows(liveChannels, foyer.prefs.liveFavourites); return }
        liveState = LiveState.LOADING
        viewModelScope.launch {
            val sources = listOfNotNull(foyer.prefs.playlistUrl.ifBlank { null }, LiveTv.countryPlaylist(region()))
            liveChannels = sources.flatMap { LiveTv.load(foyer.http, it, foyer.cacheDir) }.distinctBy { it.url }
            liveRows = LiveTv.rows(liveChannels, foyer.prefs.liveFavourites)
            liveState = if (liveRows.isEmpty()) LiveState.EMPTY else LiveState.READY
        }
    }

    fun playChannel(list: List<Channel>, index: Int) {
        LiveTv.playing = list
        Apps.start(foyer, android.content.Intent(foyer, PlayerActivity::class.java)
            .putExtra("index", index).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun changePlaylistUrl(url: String) {
        foyer.prefs.playlistUrl = url.trim()
        playlistUrl = url.trim()
        liveChannels = emptyList()
        loadLive(force = true)
    }

    /* ---------- For you and only-what-you-can-watch ---------- */

    var onlyMine by mutableStateOf(foyer.prefs.onlyMine)
        private set
    var forYou by mutableStateOf<List<Title>>(emptyList())
        private set

    fun changeOnlyMine(on: Boolean) {
        foyer.prefs.onlyMine = on
        onlyMine = on
        reloadContent()
    }

    private fun installedServices() = Services.all.filter { s -> s.packages.any { Apps.isInstalled(foyer, it) } }

    /** True when the title streams on a service installed here, or when the filter is off. */
    private fun watchable(t: Title): Boolean {
        if (!onlyMine) return true
        val mine = installedServices()
        if (mine.isEmpty()) return true
        return t.providers.any { p -> Services.forProviderName(p) in mine }
    }

    /** TMDB provider ids of the installed services, as "8|119|122", or null when it can't be worked out. */
    private suspend fun myProviderFilter(): String? {
        if (!onlyMine) return null
        val ids = providerIds ?: runCatching { foyer.tmdb.providerIds(region()) }.getOrNull()
            ?.takeIf { it.isNotEmpty() }?.also { providerIds = it } ?: return null
        val mine = installedServices().flatMap { ids[it.label].orEmpty().take(1) }
        return mine.takeIf { it.isNotEmpty() }?.joinToString("|")
    }

    private fun watchedTitles(): List<Title> = runCatching { foyer.tmdb.parse(JSONArray(foyer.prefs.watched)) }.getOrDefault(emptyList())

    private fun rememberWatched(t: Title) {
        val list = (listOf(t) + watchedTitles().filterNot { it.id == t.id && it.type == t.type }).take(12)
        foyer.prefs.watched = foyer.tmdb.serialize(list).toString()
        refreshForYou()
    }

    /** Recommendations worked out on the TV from what you open and save; nothing is sent about you. */
    fun refreshForYou() {
        if (!foyer.tmdb.enabled) return
        viewModelScope.launch {
            val seeds = (watchedTitles() + myList).distinctBy { key(it) }.take(4)
            if (seeds.isEmpty()) { forYou = emptyList(); return@launch }
            val seen = (seeds + myList).map { key(it) }.toSet()
            val candidates = seeds.flatMap { s -> runCatching { foyer.tmdb.recommendations(s.type, s.id) }.getOrDefault(emptyList()).take(8) }
                .distinctBy { key(it) }.filter { key(it) !in seen }.take(16)
            val gate = kotlinx.coroutines.sync.Semaphore(4)
            val detailedList = kotlinx.coroutines.coroutineScope {
                candidates.map { c -> async { gate.withPermit { detailed(c) } } }.awaitAll()
            }
            forYou = detailedList.filter { it.detailed && it.providers.isNotEmpty() && watchable(it) }.take(12)
        }
    }

    /* ---------- Top Shelf ---------- */

    private var providerIds: Map<String, List<Int>>? = null
    private val shelves = HashMap<String, List<Title>>()
    /** Titles reached through a service's shelf open in that service. */
    private val preferred = HashMap<String, Watch.Open>()
    private var shelfJob: Job? = null

    /** Focus landed on an app: if it's a streaming service, show its top title in the preview. */
    fun previewApp(pkg: String) {
        shelfJob?.cancel()
        if (!topShelf || !showTitlesOnHome || !foyer.tmdb.enabled || foyer.prefs.dataSaver) return
        val service = Services.all.firstOrNull { pkg in it.packages } ?: return
        heroJob?.cancel()
        shelfJob = viewModelScope.launch {
            delay(foyer.profile?.heroDebounceMs?.plus(200) ?: 400L)
            val list = shelves[service.label] ?: loadShelf(service.label).also { if (it.isNotEmpty()) shelves[service.label] = it }
            val first = list.firstOrNull() ?: return@launch
            list.forEach { preferred[key(it)] = Watch.Open(service.label, pkg) }
            hero = detailCache[key(first)] ?: first
            val full = detailed(first)
            if (hero?.id == first.id) hero = full
        }
    }

    private suspend fun loadShelf(label: String): List<Title> {
        val ids = providerIds ?: runCatching { foyer.tmdb.providerIds(region()) }.getOrNull()
            ?.takeIf { it.isNotEmpty() }?.also { providerIds = it } ?: return emptyList()
        for (id in ids[label].orEmpty().take(2)) {
            val list = runCatching { foyer.tmdb.shelf(id, region()) }.getOrDefault(emptyList())
            if (list.isNotEmpty()) return list
        }
        return emptyList()
    }

    fun refreshWatchNext() {
        viewModelScope.launch { watchNext = withContext(Dispatchers.IO) { WatchNext.read(foyer) } }
    }

    private fun loadTitles() {
        val tmdb = foyer.tmdb
        if (!tmdb.enabled) { artwork = ArtworkState.NO_KEY; return }
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) { tmdb.cached() }
            if (cached.isNotEmpty()) show(cached)
            if (cached.isEmpty() || !tmdb.cacheIsFresh()) {
                val fresh = runCatching { tmdb.fetch(region()) }.getOrNull()
                when {
                    !fresh.isNullOrEmpty() -> show(fresh)
                    cached.isEmpty() -> artwork = ArtworkState.FAILED
                }
            }
        }
    }

    private fun show(all: List<Title>) {
        // Only what streams on services installed here, unless that leaves too little to show.
        val list = all.filter { watchable(it) }.takeIf { it.size >= 4 } ?: all
        titles = list
        if (hero == null || list.none { it.id == hero?.id }) hero = list.first()
        artwork = ArtworkState.READY
    }

    /** Focus landed on a card: show it in the hero once focus settles. */
    fun preview(t: Title) {
        heroJob?.cancel()
        shelfJob?.cancel()
        heroJob = viewModelScope.launch {
            delay(foyer.profile?.heroDebounceMs ?: 200L)
            hero = t
        }
    }

    fun onHomePressed() {
        screen = Screen.HOME
        homePresses++
        refreshWatchNext()
    }

    fun watchAction(t: Title): Watch {
        preferred[key(t)]?.let { if (Apps.isInstalled(foyer, it.pkg)) return it.copy(title = t) }
        if (!t.detailed) return Watch.Pending(t)
        val services = t.providers.mapNotNull { Services.forProviderName(it) }.distinct()
        val installed = services.firstNotNullOfOrNull { s ->
            s.packages.firstOrNull { Apps.isInstalled(foyer, it) }?.let { Watch.Open(s.label, it, t) }
        }
        if (installed != null) return installed
        services.firstOrNull()?.let { return Watch.Install(it.label, it.packages.first()) }
        return Watch.Search(t.name)
    }

    fun perform(w: Watch) {
        when (w) {
            is Watch.Open -> openTitle(w)
            is Watch.Install -> Apps.openStorePage(foyer, w.pkg)
            is Watch.Search -> Apps.openSearch(foyer, w.query)
            is Watch.Pending -> open(w.title)
        }
    }

    /** Opens a title inside its app (falling back to the app itself) and remembers it for For you. */
    private fun openTitle(w: Watch.Open) {
        val t = w.title ?: return launchApp(w.pkg)
        rememberWatched(t)
        viewModelScope.launch {
            val intent = kotlinx.coroutines.withTimeoutOrNull(4_000) {
                runCatching { JustWatch.offers(foyer.http, t, region()) }.getOrNull()
            }?.let { JustWatch.intentFor(foyer, it, w.pkg) }
            if (intent != null && Apps.start(foyer, intent)) {
                foyer.prefs.launches = Arrange.recordLaunch(foyer.prefs.launches, w.pkg, System.currentTimeMillis())
                rebuildApps()
            } else {
                launchApp(w.pkg)
            }
        }
    }

    fun region(): String = regionOverride ?: Locale.getDefault().country.takeIf { it.length == 2 } ?: "US"

    /* ---------- Start-up ---------- */

    // Last in the class on purpose: Kotlin runs initialisers top to bottom, and the work started
    // here touches properties declared above (a coroutine on the main thread runs at once).
    init {
        refreshApps()
        loadTitles()
        refreshWatchNext()
        myList = runCatching { foyer.tmdb.parse(JSONArray(foyer.prefs.myList)) }.getOrDefault(emptyList())
        refreshSetup()
        refreshSafety()
        refreshForYou()
        if (current.kids) loadKids()
        viewModelScope.launch { SleepTimer.endsAt.collect { sleepEndsAt = it } }
        viewModelScope.launch { KidsClock.lock.collect { kidsLock = it } }
        viewModelScope.launch { KidsClock.left.collect { kidsLeft = it } }
        viewModelScope.launch { KidsClock.slept.collect { openPicker(forced = true) } }
        viewModelScope.launch {
            Updater.installStatus.collect { status ->
                if (status != null && updateState == UpdateState.INSTALLING) {
                    updateState = if (status == android.content.pm.PackageInstaller.STATUS_FAILURE_ABORTED) UpdateState.AVAILABLE else UpdateState.FAILED
                }
            }
        }
        if (foyer.prefs.autoUpdateCheck && System.currentTimeMillis() - foyer.prefs.lastUpdateCheck > 24 * 3600_000L) {
            checkForUpdate(manual = false)
        }
    }
}
