package app.foyer.launcher

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.foyer.launcher.data.Apps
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
import app.foyer.launcher.ui.SettingsSection
import org.json.JSONArray
import java.util.Locale

enum class Screen { HOME, MOVIES, SHOWS, APPS, LIBRARY, SETTINGS, SEARCH }

enum class ArtworkState { LOADING, READY, NO_KEY, FAILED }

enum class UpdateState { IDLE, CHECKING, CHECK_FAILED, UP_TO_DATE, AVAILABLE, NEEDS_PERMISSION, DOWNLOADING, INSTALLING, FAILED }

/** What the hero's main button does for a title. */
sealed interface Watch {
    data class Open(val label: String, val pkg: String) : Watch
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

    init {
        refreshApps()
        loadTitles()
        refreshWatchNext()
        myList = runCatching { foyer.tmdb.parse(JSONArray(foyer.prefs.myList)) }.getOrDefault(emptyList())
        refreshSetup()
        refreshSafety()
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
        apps = allApps.filter { it.pkg !in now }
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
        foyer.cacheDir.listFiles()?.filter { it.name == "tmdb.json" || it.name.startsWith("browse_") }?.forEach { it.delete() }
        rows = emptyMap(); rowsState = emptyMap(); browseHero = emptyMap()
        detailCache.clear()
        hero = null; titles = emptyList()
        artwork = ArtworkState.LOADING
        loadTitles()
    }

    val hasArtwork: Boolean get() = foyer.tmdb.enabled

    fun loadRows(type: String) {
        if (!foyer.tmdb.enabled || rowsState[type] == ArtworkState.READY || rowsState[type] == ArtworkState.LOADING) return
        rowsState = rowsState + (type to ArtworkState.LOADING)
        viewModelScope.launch {
            val result = runCatching { foyer.tmdb.browse(type, region(), foyer.cacheDir.resolve("browse_$type.json")) }.getOrNull()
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
    }

    private fun key(t: Title) = "${t.type}:${t.id}"

    fun refreshApps() {
        viewModelScope.launch {
            allApps = withContext(Dispatchers.IO) { Apps.load(foyer) }
            apps = allApps.filter { it.pkg !in hiddenApps }
        }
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

    private fun show(list: List<Title>) {
        titles = list
        if (hero == null || list.none { it.id == hero?.id }) hero = list.first()
        artwork = ArtworkState.READY
    }

    /** Focus landed on a card: show it in the hero once focus settles. */
    fun preview(t: Title) {
        heroJob?.cancel()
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
        if (!t.detailed) return Watch.Pending(t)
        val services = t.providers.mapNotNull { Services.forProviderName(it) }.distinct()
        val installed = services.firstNotNullOfOrNull { s ->
            s.packages.firstOrNull { Apps.isInstalled(foyer, it) }?.let { Watch.Open(s.label, it) }
        }
        if (installed != null) return installed
        services.firstOrNull()?.let { return Watch.Install(it.label, it.packages.first()) }
        return Watch.Search(t.name)
    }

    fun perform(w: Watch) {
        when (w) {
            is Watch.Open -> Apps.launch(foyer, w.pkg)
            is Watch.Install -> Apps.openStorePage(foyer, w.pkg)
            is Watch.Search -> Apps.openSearch(foyer, w.query)
            is Watch.Pending -> open(w.title)
        }
    }

    fun region(): String = regionOverride ?: Locale.getDefault().country.takeIf { it.length == 2 } ?: "US"
}
