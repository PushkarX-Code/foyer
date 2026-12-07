package app.foyer.launcher

import android.app.Application
import android.content.ComponentCallbacks2
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.foyer.launcher.data.Prefs
import app.foyer.launcher.data.Tmdb
import app.foyer.launcher.perf.DeviceProfile
import app.foyer.launcher.perf.Tier
import app.foyer.launcher.system.CrashGuard
import app.foyer.launcher.system.SleepTimer
import app.foyer.launcher.system.StartTarget
import app.foyer.launcher.system.Startup
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowRgb565
import coil3.request.crossfade
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.util.concurrent.TimeUnit

class FoyerApp : Application() {

    lateinit var prefs: Prefs
        private set
    lateinit var http: OkHttpClient
        private set
    lateinit var tmdb: Tmdb
        private set

    var profile by mutableStateOf<DeviceProfile?>(null)
        private set
    var imageLoader by mutableStateOf<ImageLoader?>(null)
        private set

    lateinit var crashGuard: CrashGuard
        private set

    override fun onCreate() {
        super.onCreate()
        crashGuard = CrashGuard(this).also { it.install() }
        prefs = Prefs(this)
        http = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            // Wikimedia and others ask apps to identify themselves; nothing about the user is sent.
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder()
                    .header("User-Agent", "Froyer/${BuildConfig.VERSION_NAME} (Android TV home screen; https://github.com/PushkarX-Code/foyer)")
                    .build())
            }
            .build()
        app.foyer.launcher.ui.Lang.setting = prefs.language
        app.foyer.launcher.ui.Motion.reduced = prefs.reduceMotion
        app.foyer.launcher.system.Feedback.init(this, prefs.sounds, prefs.vibration)
        tmdb = Tmdb(BuildConfig.TMDB_TOKEN, http, cacheDir.resolve("tmdb.json"))
        applyProfile(DeviceProfile.detect(this, prefs.tierOverride).copy(dataSaver = prefs.dataSaver))
        SleepTimer.init(this, prefs)
        app.foyer.launcher.system.KidsClock.init(this, prefs)
        watchScreenOn()
    }

    /**
     * Start-up choice on wake from standby: if Home doesn't appear within a few seconds (the TV
     * went back to the last app), open the chosen app or input anyway.
     */
    private fun watchScreenOn() {
        val handler = android.os.Handler(mainLooper)
        val fallback = Runnable {
            if (Startup.screenOnAt != 0L && !crashGuard.safeMode && !prefs.quit) {
                Startup.screenOnAt = 0L
                Startup.open(this, StartTarget.parse(prefs.startup))
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (StartTarget.parse(prefs.startup) == StartTarget.Home) return
                Startup.screenOnAt = SystemClock.elapsedRealtime()
                handler.removeCallbacks(fallback)
                handler.postDelayed(fallback, 5_000)
            }
        }
        ContextCompat.registerReceiver(this, receiver, IntentFilter(Intent.ACTION_SCREEN_ON), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    /** Switch tier at runtime: rebuilds the image pipeline with the new limits. */
    fun setTier(override: Tier?) {
        prefs.tierOverride = override
        applyProfile(DeviceProfile.detect(this, override).copy(dataSaver = prefs.dataSaver))
    }

    fun setDataSaver(on: Boolean) {
        prefs.dataSaver = on
        profile?.let { applyProfile(it.copy(dataSaver = on)) }
    }

    private fun applyProfile(p: DeviceProfile) {
        val old = imageLoader
        profile = p
        imageLoader = ImageLoader.Builder(this)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { http })) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(this, p.memoryCachePercent).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("img").toOkioPath())
                    .maxSizeBytes(150L * 1024 * 1024)
                    .build()
            }
            .crossfade(p.crossfade && !prefs.reduceMotion)
            .allowRgb565(p.allowRgb565)
            .build()
        old?.shutdown()
    }

    /**
     * When the user opens Netflix or another app, Foyer is hidden: give its image
     * memory back so the streaming app has room. Artwork reloads from disk on return.
     */
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        val cache = imageLoader?.memoryCache ?: return
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> cache.clear()
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ->
                if (profile?.tier == Tier.LITE) cache.clear() else cache.trimToSize(cache.size / 2)
        }
    }
}
