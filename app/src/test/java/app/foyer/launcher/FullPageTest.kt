package app.foyer.launcher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.detectEnvironment
import app.foyer.launcher.data.Title
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.data.WatchNextAccess
import app.foyer.launcher.data.WatchNextResult
import app.foyer.launcher.perf.DeviceProfile
import app.foyer.launcher.perf.Tier
import app.foyer.launcher.system.TvInput
import app.foyer.launcher.ui.FroyerTheme
import app.foyer.launcher.ui.HomeContent
import app.foyer.launcher.ui.HomeState
import coil3.ImageLoader
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import org.junit.Rule
import org.junit.Test
import java.io.File

/** The whole home page on one tall canvas, so every row can be checked at once. */
@OptIn(coil3.annotation.ExperimentalCoilApi::class)
class FullPageTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(
            screenWidth = 1920, screenHeight = 2400, xdpi = 320, ydpi = 320,
            density = Density.XHIGH, orientation = ScreenOrientation.PORTRAIT,
        ),
        theme = "android:Theme.DeviceDefault.NoActionBar",
        environment = detectEnvironment().copy(compileSdkVersion = 34),
        useDeviceResolution = true,
    )

    private val artDir = System.getProperty("foyer.art")?.let(::File)

    private fun art(name: String): Bitmap =
        artDir?.resolve(name)?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
            ?: Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)

    @Test
    fun homeAllRows() = paparazzi.snapshot {
        val apps = listOf(
            "netflix" to "Netflix", "youtube" to "YouTube", "primevideo" to "Prime Video", "appletv" to "Apple TV",
            "spotify" to "Spotify", "plex" to "Plex", "hbo" to "HBO",
        ).map { (id, l) -> TvApp(id, l, art("banner_$id.png").asImageBitmap(), true) }
        val hero = Title(
            693134, "movie", "Dune: Part Two", "Paul Atreides unites with Chani and the Fremen.", "2024", "Science Fiction", "2h 47m",
            "/hero_dune.jpg", "/logo_dune_white.png", listOf("Amazon Prime Video"),
        )
        val titles = listOf("c_severance.jpg", "c_mirzapur.jpg", "c_interstellar.jpg", "c_shogun.jpg", "c_bear.jpg").mapIndexed { i, f ->
            Title(i, "tv", f, "", "2024", "Drama", "", "/$f", null, listOf("Netflix"))
        }
        val handler = AsyncImagePreviewHandler { r -> art(r.data.toString().substringAfterLast('/')).asImage() }
        FroyerTheme {
            CompositionLocalProvider(LocalAsyncImagePreviewHandler provides handler, LocalInspectionMode provides true) {
                HomeContent(
                    state = HomeState(
                        apps, titles, hero, ArtworkState.READY, WatchNextResult(WatchNextAccess.BLOCKED, emptyList()),
                        inputs = listOf(TvInput("1", "HDMI 1"), TvInput("2", "HDMI 2 (ARC)"), TvInput("3", "AV")),
                        recents = listOf(apps[2], apps[0], apps[4]),
                        rows = listOf("Music" to listOf(apps[4], apps[1])),
                        games = listOf(TvApp("g", "Asphalt", art("banner_kodi.png").asImageBitmap(), true, isGame = true)),
                    ),
                    profile = DeviceProfile(1536, false, 1366, 768, Tier.LITE, Tier.LITE),
                    loader = ImageLoader.Builder(paparazzi.context).build(),
                    actionFor = { Watch.Open("Prime Video", "primevideo") },
                    onPreview = {}, onPerform = {}, onNavigate = {}, onLaunchApp = {}, onSearch = {},
                )
            }
        }
    }
}
