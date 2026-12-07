package app.foyer.launcher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.detectEnvironment
import app.foyer.launcher.data.Title
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.data.WatchNextAccess
import app.foyer.launcher.data.WatchNextResult
import app.foyer.launcher.perf.DeviceProfile
import app.foyer.launcher.perf.Tier
import app.foyer.launcher.ui.AppsContent
import app.foyer.launcher.ui.BrowseContent
import app.foyer.launcher.ui.LibraryContent
import app.foyer.launcher.data.Row
import app.foyer.launcher.ui.HomeContent
import app.foyer.launcher.ui.OnboardingContent
import app.foyer.launcher.ui.SafeModeContent
import app.foyer.launcher.ui.SearchContent
import app.foyer.launcher.system.Detail
import app.foyer.launcher.ui.SettingsActions
import app.foyer.launcher.ui.SettingsContent
import app.foyer.launcher.ui.SettingsModel
import app.foyer.launcher.ui.SettingsSection
import app.foyer.launcher.ui.SetupModel
import app.foyer.launcher.system.HomeMode
import app.foyer.launcher.system.Release
import app.foyer.launcher.system.SystemSettings
import app.foyer.launcher.system.TvInput
import app.foyer.launcher.ui.HomeState
import app.foyer.launcher.ui.FroyerTheme
import app.foyer.launcher.ui.AppMenu
import app.foyer.launcher.ui.AppMenuActions
import app.foyer.launcher.ui.LocalQuickPanel
import app.foyer.launcher.ui.QuickActions
import app.foyer.launcher.ui.QuickEntry
import app.foyer.launcher.ui.QuickModel
import app.foyer.launcher.ui.QuickPanel
import app.foyer.launcher.data.AppRow
import app.foyer.launcher.system.StartTarget
import coil3.ImageLoader
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import org.junit.Rule
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import java.io.File

/**
 * Renders the real home screen code at 1080p without a TV. Run with
 * FOYER_ART_DIR pointing at sample artwork:  ./gradlew recordPaparazziDebug
 */
@OptIn(coil3.annotation.ExperimentalCoilApi::class)
class ScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenWidth = 1920,
            screenHeight = 1080,
            xdpi = 320,
            ydpi = 320,
            density = Density.XHIGH,
            orientation = ScreenOrientation.LANDSCAPE,
        ),
        theme = "android:Theme.DeviceDefault.NoActionBar",
        // The renderer bundled with Paparazzi 1.3 is Android 14; render as 34 so Compose
        // does not call text APIs that renderer lacks.
        environment = detectEnvironment().copy(compileSdkVersion = 34),
        useDeviceResolution = true,
    )

    private val artDir = System.getProperty("foyer.art")?.let(::File)

    private fun art(name: String): Bitmap =
        artDir?.resolve(name)?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
            ?: Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888).apply {
                eraseColor(if (name == "none.png") AColor.TRANSPARENT else AColor.DKGRAY)
            }

    private val apps by lazy { listOf(
        "netflix" to "Netflix", "youtube" to "YouTube", "primevideo" to "Prime Video", "appletv" to "Apple TV",
        "spotify" to "Spotify", "plex" to "Plex", "hbo" to "HBO", "crunchyroll" to "Crunchyroll",
    ).map { (id, label) -> TvApp(id, label, art("banner_$id.png").asImageBitmap(), true) } }

    private fun title(id: Int, name: String, type: String, file: String, logo: String?, genre: String, year: String, length: String, providers: List<String>, overview: String = "") =
        Title(id, type, name, overview, year, genre, length, "/$file", logo?.let { "/$it" }, providers)

    private val titles = listOf(
        title(693134, "Dune: Part Two", "movie", "hero_dune.jpg", "logo_dune_white.png", "Science Fiction", "2024", "2h 47m",
            listOf("Amazon Prime Video"),
            "Paul Atreides unites with Chani and the Fremen while on a path of revenge against the conspirators who destroyed his family."),
        title(95396, "Severance", "tv", "c_severance.jpg", "none.png", "Drama", "2022", "2 seasons", listOf("Apple TV Plus")),
        title(84105, "Mirzapur", "tv", "c_mirzapur.jpg", "none.png", "Crime", "2018", "3 seasons", listOf("Amazon Prime Video")),
        title(157336, "Interstellar", "movie", "c_interstellar.jpg", "none.png", "Adventure", "2014", "2h 49m", listOf("Netflix")),
        title(126308, "Shōgun", "tv", "c_shogun.jpg", "none.png", "Drama", "2024", "1 season", listOf("JioHotstar")),
        title(136315, "The Bear", "tv", "c_bear.jpg", "none.png", "Comedy", "2022", "4 seasons", listOf("JioHotstar")),
        title(569094, "Spider-Man: Across the Spider-Verse", "movie", "c_spiderverse.jpg", "none.png", "Animation", "2023", "2h 20m", listOf("Netflix")),
    )

    private fun profile(tier: Tier) = DeviceProfile(1536, false, 1366, 768, Tier.LITE, tier)

    @Composable
    private fun Frame(content: @Composable () -> Unit) {
        val handler = AsyncImagePreviewHandler { request ->
            art(request.data.toString().substringAfterLast('/')).asImage()
        }
        FroyerTheme {
            CompositionLocalProvider(
                LocalAsyncImagePreviewHandler provides handler,
                LocalInspectionMode provides true,
            ) { content() }
        }
    }

    private fun home(state: HomeState, tier: Tier) {
        paparazzi.snapshot {
            Frame {
                HomeContent(
                    state = state,
                    profile = profile(tier),
                    loader = ImageLoader.Builder(paparazzi.context).build(),
                    actionFor = { t ->
                        when {
                            "Prime" in t.providers.first() -> Watch.Open("Prime Video", "primevideo")
                            "Netflix" in t.providers.first() -> Watch.Open("Netflix", "netflix")
                            else -> Watch.Install("JioHotstar", "in.startv.hotstar")
                        }
                    },
                    onPreview = {}, onPerform = {}, onNavigate = {}, onLaunchApp = {}, onSearch = {},
                )
            }
        }
    }

    @Test
    fun homeWithArtwork() = home(
        HomeState(apps, titles.drop(1), titles.first(), ArtworkState.READY, WatchNextResult(WatchNextAccess.BLOCKED, emptyList())),
        Tier.LITE,
    )

    @Test
    fun homeWithoutArtwork() = home(
        HomeState(apps, emptyList(), null, ArtworkState.NO_KEY, WatchNextResult(WatchNextAccess.BLOCKED, emptyList())),
        Tier.LITE,
    )

    @Test
    fun appsGrid() = paparazzi.snapshot {
        Frame {
            val more = listOf("twitch", "applemusic", "kodi", "mubi", "tubi", "jellyfin", "youtubemusic")
                .map { TvApp(it, it, art("banner_$it.png").asImageBitmap(), true) }
            AppsContent(apps + more, profile(Tier.LITE), {}, {}, {})
        }
    }

    private fun settingsModel(proMessage: String? = null) = SettingsModel(
        profile = profile(Tier.LITE), tierOverride = null,
        homeMode = HomeMode.REDIRECT, redirectServiceOn = true, redirectEnabled = true,
        proDisabled = emptySet(), proBusy = false, proMessage = proMessage,
        showTitlesOnHome = true, showAppsOnHome = true,
        apps = apps, hiddenApps = setOf("hbo", "crunchyroll"),
        region = "IN", regionOverride = null,
        inputs = listOf(TvInput("hdmi1", "HDMI 1"), TvInput("hdmi2", "HDMI 2 (ARC)"), TvInput("av", "AV")),
        links = mapOf(
            SettingsSection.DISPLAY to SystemSettings.display,
            SettingsSection.NETWORK to SystemSettings.network + SystemSettings.accounts,
            SettingsSection.REMOTES to SystemSettings.remotes,
            SettingsSection.SYSTEM to SystemSettings.system,
        ),
        watchNext = WatchNextAccess.BLOCKED, watchNextCount = 0,
        artwork = ArtworkState.READY, hasArtwork = true, myListCount = 7,
        version = "0.1.12", updateState = UpdateState.AVAILABLE,
        release = Release(14, "0.1.14", "x"), updateProgress = 0f, autoUpdateCheck = true,
    )

    private fun settings(section: SettingsSection) = paparazzi.snapshot {
        Frame { SettingsContent(settingsModel(), object : SettingsActions {}, initialSection = section) }
    }

    @Test fun settingsHome() = settings(SettingsSection.HOME)
    @Test fun settingsApps() = settings(SettingsSection.APPS)
    @Test fun settingsContent() = settings(SettingsSection.CONTENT)
    @Test fun settingsInputs() = settings(SettingsSection.INPUTS)
    @Test fun settingsDisplay() = settings(SettingsSection.DISPLAY)
    @Test fun settingsUpdates() = settings(SettingsSection.UPDATES)
    @Test fun settingsSystem() = settings(SettingsSection.SYSTEM)

    private fun setup(step: Int, model: SetupModel) = paparazzi.snapshot {
        Frame { OnboardingContent(model, {}, {}, {}, startStep = step) }
    }

    @Test fun setupWelcome() = setup(0, SetupModel(HomeMode.NONE, false, false, null))
    @Test fun setupService() = setup(1, SetupModel(HomeMode.NONE, false, false, null))
    @Test fun setupPro() = setup(2, SetupModel(HomeMode.REDIRECT, true, false, null))

    /** Real Movies-tab data saved from TMDB into FOYER_ART_DIR/movies.tsv. */
    private val movies by lazy {
        val lines = artDir?.resolve("movies.tsv")?.takeIf { it.exists() }?.readLines().orEmpty().map { it.split('\t') }
        val hero = lines.firstOrNull { it[0] == "HERO" }?.let {
            Title(it[1].toInt(), "movie", it[2], it[9], it[3], it[4], it[5], "/${it[6]}", it[7].ifBlank { null }?.let { l -> "/$l" }, listOf(it[8]))
        }
        val rows = lines.filter { it[0] == "ROW" }.groupBy { it[1] }.map { (name, items) ->
            Row(name, items.map { Title(it[2].toInt(), "movie", it[3], it[7], it[4], it[5], "", "/${it[6]}", null, emptyList(), detailed = false) })
        }
        hero to rows
    }

    @Test
    fun moviesTab() = paparazzi.snapshot {
        val (hero, rows) = movies
        Frame {
            BrowseContent(
                screen = Screen.MOVIES, rows = rows, state = ArtworkState.READY, hero = hero, myList = emptyList(),
                profile = profile(Tier.LITE), loader = ImageLoader.Builder(paparazzi.context).build(),
                actionFor = { Watch.Open("Prime Video", "primevideo") },
                onPreview = {}, onOpen = {}, onPerform = {}, onToggleList = {}, onNavigate = {}, onSearch = {},
            )
        }
    }

    @Test
    fun library() = paparazzi.snapshot {
        val saved = movies.second.flatMap { it.items }.distinctBy { it.id }.take(7)
        Frame {
            LibraryContent(
                myList = saved, watchNext = WatchNextResult(WatchNextAccess.BLOCKED, emptyList()),
                profile = profile(Tier.LITE), loader = ImageLoader.Builder(paparazzi.context).build(),
                onOpen = {}, onNavigate = {}, onSearch = {},
            )
        }
    }

    @Test
    fun search() = paparazzi.snapshot {
        val (_, rows) = movies
        Frame {
            SearchContent(
                query = "pro", apps = apps.filter { "Pr" in it.label }, titles = rows.first().items.take(5), saved = emptyList(),
                searching = false, hasArtwork = true, voiceAvailable = true, profile = profile(Tier.LITE),
                loader = ImageLoader.Builder(paparazzi.context).build(),
                onQuery = {}, onVoice = {}, onLaunchApp = {}, onOpen = {}, onNavigate = {},
            )
        }
    }

    @Test
    fun safeMode() = paparazzi.snapshot {
        val report = "Froyer compatibility report\nModel: Xiaomi MiTV-AXFU0\nAndroid: 14 (API 34)\nMemory: 1.4 GB\nFroyer: 0.1.14 (14)\nSafe mode: on\nLast crash: IllegalStateException at HomeViewModel.loadTitles:42"
        Frame {
            SafeModeContent(null, report, "https://github.com/PushkarX-Code/foyer/issues/new?title=Compatibility", true, {}, {}, {}, startWithReport = true)
        }
    }

    @Test
    fun settingsAbout() = paparazzi.snapshot {
        Frame {
            SettingsContent(
                settingsModel().copy(deviceDetails = listOf(
                    Detail("Model", "Xiaomi MiTV-AXFU0"), Detail("Android", "14 (API 34)"), Detail("Memory", "1.4 GB, low-memory device"),
                    Detail("Screen", "1366×768 at 60 Hz"), Detail("HDR", "HDR10, HLG"), Detail("Storage free", "2.1 GB of 5.8 GB"),
                )),
                object : SettingsActions {}, initialSection = SettingsSection.ABOUT,
            )
        }
    }
    /* ---------- Step 2: daily use ---------- */

    private val inputs = listOf(TvInput("hdmi1", "HDMI 1"), TvInput("hdmi2", "HDMI 2 (ARC)"), TvInput("av", "AV"))

    private fun fullState(moving: String? = null) = HomeState(
        apps, titles.drop(1), titles.first(), ArtworkState.READY, WatchNextResult(WatchNextAccess.BLOCKED, emptyList()),
        inputs = inputs,
        recents = listOf(apps[2], apps[0], apps[4], apps[1]),
        rows = listOf("Music" to listOf(apps[4], apps[1])),
        games = listOf(TvApp("asphalt", "Asphalt", art("banner_kodi.png").asImageBitmap(), true, isGame = true)),
        movingPkg = moving,
    )

    @Composable
    private fun FullHome(state: HomeState) {
        HomeContent(
            state = state, profile = profile(Tier.LITE), loader = ImageLoader.Builder(paparazzi.context).build(),
            actionFor = { t ->
                when {
                    "Prime" in t.providers.first() -> Watch.Open("Prime Video", "primevideo")
                    "Netflix" in t.providers.first() -> Watch.Open("Netflix", "netflix")
                    else -> Watch.Install("JioHotstar", "in.startv.hotstar")
                }
            },
            onPreview = {}, onPerform = {}, onNavigate = {}, onLaunchApp = {}, onSearch = {},
        )
    }

    @Test fun homeTopShelf() = paparazzi.snapshot { Frame { FullHome(fullState()) } }

    @Test fun homeMovingApp() = paparazzi.snapshot { Frame { FullHome(fullState(moving = "primevideo")); app.foyer.launcher.ui.MoveHint() } }

    @Test
    fun quickSettings() = paparazzi.snapshot {
        Frame {
            CompositionLocalProvider(LocalQuickPanel provides QuickEntry({})) {
                FullHome(fullState())
                QuickPanel(
                    QuickModel(SystemSettings.Net.WIFI, "Living room TV", inputs, sleepEndsAt = 1_000_000L + 28 * 60_000L, sleepAvailable = true, now = 1_000_000L),
                    object : QuickActions {},
                )
            }
        }
    }

    @Test
    fun appMenu() = paparazzi.snapshot {
        Frame {
            FullHome(fullState())
            AppMenu(apps[2], androidx.compose.ui.geometry.Rect(792f, 697f, 1112f, 877f), listOf(AppRow("Music", listOf("spotify"))), canMove = true, object : AppMenuActions {})
        }
    }

    @Test fun settingsStartup() = paparazzi.snapshot {
        Frame {
            SettingsContent(settingsModel().copy(startTarget = StartTarget.Input("hdmi1")), object : SettingsActions {}, initialSection = SettingsSection.STARTUP)
        }
    }

    @Test
    fun homeCompact() = paparazzi.snapshot {
        Frame {
            val base = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(base.density * 0.85f, base.fontScale)) {
                FullHome(fullState())
            }
        }
    }

    /* ---------- Step 3: screensaver ---------- */

    private fun ambient(state: app.foyer.launcher.screensaver.AmbientState) = paparazzi.snapshot {
        Frame { app.foyer.launcher.screensaver.AmbientContent(state, ImageLoader.Builder(paparazzi.context).build()) }
    }

    @Test fun screensaverNature() = ambient(
        app.foyer.launcher.screensaver.AmbientState(
            app.foyer.launcher.screensaver.AmbientStyle.NATURE,
            listOf(app.foyer.launcher.screensaver.Slide("https://x/hero_dune.jpg", "Erg Chebbi dunes at sunrise", "Photo: Jane Doe, CC BY-SA 4.0")),
            app.foyer.launcher.screensaver.Weather(24, "Partly cloudy", "Delhi"), showClock = true, seconds = 30, tier = Tier.STANDARD,
        ),
    )

    @Test fun screensaverClock() = ambient(
        app.foyer.launcher.screensaver.AmbientState(
            app.foyer.launcher.screensaver.AmbientStyle.CLOCK, emptyList(),
            app.foyer.launcher.screensaver.Weather(24, "Clear", "Delhi"), showClock = true, seconds = 30, tier = Tier.LITE,
        ),
    )

    @Test fun settingsScreensaver() = paparazzi.snapshot {
        Frame {
            SettingsContent(settingsModel().copy(ambientPreview = "https://x/hero_dune.jpg", weatherCity = "Delhi"), object : SettingsActions {}, initialSection = SettingsSection.SCREENSAVER)
        }
    }

    /* ---------- Step 4: tools ---------- */

    private val usb = app.foyer.launcher.data.Volume("SanDisk Ultra", File("/storage/usb"), true, 21L shl 30, 29L shl 30)
    private val tvVol = app.foyer.launcher.data.Volume("This TV", File("/storage/emulated/0"), false, 2L shl 30, 6L shl 30)

    private fun entry(name: String, kind: app.foyer.launcher.data.Kind, size: Long = 0, children: Int = 0) =
        app.foyer.launcher.data.Entry(File("/storage/usb/Movies/$name"), name, kind, size, 1_733_000_000_000, children)

    @Test fun filesList() = paparazzi.snapshot {
        Frame {
            app.foyer.launcher.ui.FilesContent(
                app.foyer.launcher.ui.FilesState(true, listOf(tvVol, usb), usb, File("/storage/usb/Movies"), listOf(
                    entry("2024", app.foyer.launcher.data.Kind.FOLDER, children = 12),
                    entry("Holidays", app.foyer.launcher.data.Kind.FOLDER, children = 48),
                    entry("Dune Part Two.mkv", app.foyer.launcher.data.Kind.VIDEO, 4_400_000_000),
                    entry("Interstellar.mp4", app.foyer.launcher.data.Kind.VIDEO, 2_900_000_000),
                    entry("Beach sunset.jpg", app.foyer.launcher.data.Kind.IMAGE, 3_400_000),
                    entry("Soundtrack.flac", app.foyer.launcher.data.Kind.AUDIO, 38_000_000),
                    entry("VLC.apk", app.foyer.launcher.data.Kind.APK, 41_000_000),
                )),
                object : app.foyer.launcher.ui.FilesActions {}, null,
            )
        }
    }

    @Test fun filesNoAccess() = paparazzi.snapshot {
        Frame {
            app.foyer.launcher.ui.FilesContent(app.foyer.launcher.ui.FilesState(false, listOf(tvVol, usb), tvVol, tvVol.root, emptyList()),
                object : app.foyer.launcher.ui.FilesActions {}, null)
        }
    }

    @Test fun usbPopup() = paparazzi.snapshot {
        Frame {
            FullHome(fullState().copy(apps = apps + app.foyer.launcher.data.Builtins.all))
            app.foyer.launcher.ui.UsbPopup(usb, {}, {}, animate = false)
        }
    }

    @Test fun toolIcons() = paparazzi.snapshot {
        Frame {
            androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().padding(80.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(40.dp)) {
                app.foyer.launcher.data.Builtins.all.forEach { app.foyer.launcher.ui.ToolIcon(it.pkg, 160.dp) }
            }
        }
    }

    @Test fun appsWithTools() = paparazzi.snapshot {
        Frame { AppsContent(apps + app.foyer.launcher.data.Builtins.all, profile(Tier.LITE), {}, {}, {}) }
    }

    private val info = app.foyer.launcher.ui.TvInfoState(
        device = listOf(Detail("Model", "Xiaomi MiTV-AXFU0"), Detail("Android", "14 (API 34)"), Detail("Memory", "1.4 GB, low-memory device"),
            Detail("Screen", "1366×768 at 60 Hz"), Detail("HDR", "HDR10, HLG"), Detail("Processor", "armeabi-v7a")),
        live = listOf(Detail("Memory free now", "0.5 GB of 1.4 GB"), Detail("Chip", "Amlogic T950D5"), Detail("On for", "3 h 12 min")),
        network = listOf(Detail("Connection", "Wi-Fi"), Detail("Signal", "Good (-61 dBm)"), Detail("Link speed", "144 Mbps"), Detail("Band", "5 GHz"),
            Detail("IP address", "192.168.1.24"), Detail("Private DNS", "Off")),
        volumes = listOf(tvVol, usb),
        speed = app.foyer.launcher.ui.SpeedState(mbps = 48.3, pingMs = 18),
    )

    @Test fun tvInfoOverview() = paparazzi.snapshot { Frame { app.foyer.launcher.ui.TvInfoContent(info, {}, {}) } }
    @Test fun tvInfoSpeed() = paparazzi.snapshot { Frame { app.foyer.launcher.ui.TvInfoContent(info, {}, {}, app.foyer.launcher.ui.InfoSection.SPEED) } }
    @Test fun tvInfoStorage() = paparazzi.snapshot { Frame { app.foyer.launcher.ui.TvInfoContent(info, {}, {}, app.foyer.launcher.ui.InfoSection.STORAGE) } }

    private val manager by lazy { app.foyer.launcher.ui.ManagerState(
        apps = listOf("Netflix" to 412L, "Prime Video" to 388L, "YouTube" to 260L, "Spotify" to 180L, "VLC" to 96L, "Plex" to 74L).mapIndexed { i, (n, mb) ->
            app.foyer.launcher.data.InstalledApp("p$i", n, art("banner_netflix.png").asImageBitmap(), mb shl 20, System.currentTimeMillis() - i * 2 * 86_400_000L)
        },
        groups = app.foyer.launcher.data.Debloat.groups.mapIndexed { i, g -> app.foyer.launcher.data.GroupState(g, g.packages, off = i == 0) },
        cleanedCount = 4, busy = false, message = null, usageAccess = true,
    ) }

    @Test fun managerApps() = paparazzi.snapshot { Frame { app.foyer.launcher.ui.AppManagerContent(manager, object : app.foyer.launcher.ui.ManagerActions {}) } }
    @Test fun managerClean() = paparazzi.snapshot { Frame { app.foyer.launcher.ui.AppManagerContent(manager, object : app.foyer.launcher.ui.ManagerActions {}, app.foyer.launcher.ui.ManagerSection.CLEAN) } }

    @Test fun settingsPrivacy() = paparazzi.snapshot {
        Frame { SettingsContent(settingsModel().copy(adLevel = app.foyer.launcher.system.AdBlock.Level.ADS), object : SettingsActions {}, initialSection = SettingsSection.PRIVACY) }
    }

    @Test fun browserStart() = paparazzi.snapshot {
        Frame {
            val st = app.foyer.launcher.browser.BrowserState().apply {
                recent = listOf("https://www.imdb.com/title/tt15239678/", "https://en.wikipedia.org/wiki/Dune", "https://www.bbc.com/news")
                blocklistSize = 3512
            }
            app.foyer.launcher.browser.BrowserScreen(st, null, 0f, 0f, {}, {}, {}, {}, {}, {}, {}, {}, {})
        }
    }


    /** The four tools in each tile concept, one row per concept, to choose from. */
    @Test fun toolConcepts() = paparazzi.snapshot {
        Frame {
            androidx.compose.foundation.layout.Column(
                Modifier.fillMaxSize().background(app.foyer.launcher.ui.Palette.Ink).padding(40.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(28.dp),
            ) {
                listOf(
                    "A  Wordmarks" to app.foyer.launcher.ui.ToolStyle.WORDMARK,
                    "B  Abstract geometry" to app.foyer.launcher.ui.ToolStyle.GEOMETRIC,
                    "C  Colour fields" to app.foyer.launcher.ui.ToolStyle.AURORA,
                ).forEach { (name, style) ->
                    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(20.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.tv.material3.Text(name, Modifier.width(150.dp), fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        app.foyer.launcher.data.Builtins.all.forEach { t ->
                            androidx.compose.foundation.layout.Box(Modifier.size(width = 160.dp, height = 90.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))) {
                                app.foyer.launcher.ui.BuiltinBanner(t, style)
                            }
                        }
                    }
                }
            }
        }
    }

    private val channels by lazy {
        listOf("Aaj Tak" to "News", "NDTV 24x7" to "News", "DD News" to "News", "India Today" to "News", "Republic" to "News", "Times Now" to "News", "CNBC" to "News",
            "9XM" to "Music", "B4U Music" to "Music", "Mastiii" to "Music", "Zoom" to "Music",
            "DD Sports" to "Sports", "Sony Ten" to "Sports", "Star Sports" to "Sports")
            .map { (n, g) -> app.foyer.launcher.live.Channel(n, "https://x/$n", null, g, null, null) }
    }

    @Test fun liveTab() = paparazzi.snapshot {
        Frame {
            val rows = app.foyer.launcher.live.LiveTv.rows(channels, setOf("https://x/Aaj Tak", "https://x/9XM"))
            app.foyer.launcher.live.LiveContent(rows, app.foyer.launcher.live.LiveState.READY, profile(Tier.LITE), null, {}, {}, { _, _ -> })
        }
    }

    @Test fun liveOverlay() = paparazzi.snapshot {
        Frame {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF2A3440))) {
                app.foyer.launcher.live.ChannelOverlay(channels[1], 1, 14, true, null, null)
            }
        }
    }

    private val family by lazy {
        listOf(
            app.foyer.launcher.data.Profile("main", "Pushkar", 0, face = 0),
            app.foyer.launcher.data.Profile("p1", "Riya", 1, face = 3),
            app.foyer.launcher.data.Profile("p2", "Aarav", 4, face = app.foyer.launcher.data.Profiles.KIDS_FACE, kids = true, apps = setOf("youtube", "netflix"), limitMinutes = 90, bedtime = 21 * 60),
        )
    }

    @Test fun profilePicker() = paparazzi.snapshot {
        Frame { app.foyer.launcher.ui.ProfilePicker(family, family[0], false, {}, {}, {}) }
    }

    @Test fun profilePickerEdit() = paparazzi.snapshot {
        Frame { app.foyer.launcher.ui.ProfilePicker(family, family[0], true, {}, {}, {}) }
    }

    @Test fun profileEditorKids() = paparazzi.snapshot {
        Frame { app.foyer.launcher.ui.ProfileEditor(family[2], false, apps, {}, {}, {}) }
    }

    @Test fun pinPad() = paparazzi.snapshot {
        Frame { app.foyer.launcher.ui.PinPad(create = false, onSubmit = { false }, onCancel = {}) }
    }

    @Test fun timesUp() = paparazzi.snapshot {
        Frame { app.foyer.launcher.ui.TimesUpScreen(family[2], app.foyer.launcher.data.KidsLock.LIMIT, {}, {}) }
    }

    @Test fun kidsHome() = paparazzi.snapshot {
        val (_, rows) = movies
        Frame {
            app.foyer.launcher.ui.KidsHome(family[2], apps.take(3), rows.take(2).map { app.foyer.launcher.data.Row(if (it === rows[0]) "Cartoons" else "Animated films", it.items) },
                45, profile(Tier.LITE), ImageLoader.Builder(paparazzi.context).build(), {}, {}, {})
        }
    }

    @Test fun setupProfiles() = paparazzi.snapshot {
        Frame { app.foyer.launcher.ui.OnboardingContent(SetupModel(HomeMode.NONE, false, false, null), {}, {}, {}, startStep = 1, profiles = family) }
    }

    @Test fun appsWithAvatar() = paparazzi.snapshot {
        Frame {
            androidx.compose.runtime.CompositionLocalProvider(app.foyer.launcher.ui.LocalProfileChip provides app.foyer.launcher.ui.ProfileChip(family[0]) {}) {
                AppsContent(apps, profile(Tier.LITE), {}, {}, {})
            }
        }
    }

    private fun hindi(block: @Composable () -> Unit) = paparazzi.snapshot {
        app.foyer.launcher.ui.Lang.setting = "hi"
        Frame { block() }
    }

    @org.junit.After fun englishAgain() { app.foyer.launcher.ui.Lang.setting = "auto" }

    @Test fun hindiPicker() = hindi { app.foyer.launcher.ui.ProfilePicker(family, family[0], false, {}, {}, {}) }

    @Test fun hindiSettings() = hindi {
        SettingsContent(settingsModel().copy(language = "hi"), object : SettingsActions {}, initialSection = SettingsSection.ACCESS)
    }

    @Test fun hindiHome() = hindi { FullHome(fullState()) }

    @Test fun testPatternBars() = paparazzi.snapshot { Frame { app.foyer.launcher.ui.TestPatternsScreen {} } }

    @Test fun appsColourTiles() = paparazzi.snapshot {
        Frame {
            val custom = apps.mapIndexed { i, a -> if (i % 3 == 1) TvApp(a.pkg, if (i == 1) "Kids TV" else a.label, a.art, a.isBanner, a.isGame, i % 8) else a }
            AppsContent(custom, profile(Tier.LITE), {}, {}, {})
        }
    }

    @Test fun settingsRemotes() = paparazzi.snapshot {
        Frame {
            SettingsContent(settingsModel().copy(keyMap = mapOf(183 to app.foyer.launcher.system.KeyAction.OpenApp("netflix"), 184 to app.foyer.launcher.system.KeyAction.Live)),
                object : SettingsActions {}, initialSection = SettingsSection.REMOTES)
        }
    }

    @Test fun tvInfoHidden() = paparazzi.snapshot {
        Frame {
            app.foyer.launcher.ui.TvInfoContent(info, {}, {}, app.foyer.launcher.ui.InfoSection.HIDDEN,
                hidden = listOf(app.foyer.launcher.system.HiddenMenu("Factory menu", "com.mitv.factory", "x"), app.foyer.launcher.system.HiddenMenu("Picture quality tool", "com.mitv.pq", "y")))
        }
    }
}
