package app.foyer.launcher.live

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Icon
import app.foyer.launcher.ui.Text
import app.foyer.launcher.FoyerApp
import app.foyer.launcher.ui.FroyerTheme
import app.foyer.launcher.ui.Icons
import app.foyer.launcher.ui.Palette
import coil3.compose.AsyncImage

/**
 * Full-screen live TV. Up and down (or the remote's channel buttons) change channel, OK shows
 * what's on and a second OK adds it to Favourites, Back leaves.
 */
@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer
    private var index by mutableIntStateOf(0)
    private var overlay by mutableStateOf(true)
    private var error by mutableStateOf<String?>(null)
    private var favourite by mutableStateOf(false)
    private val hide = Runnable { overlay = false }
    private val channels get() = LiveTv.playing

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (channels.isEmpty()) { finish(); return }
        index = intent.getIntExtra("index", 0).coerceIn(0, channels.lastIndex)
        player = ExoPlayer.Builder(this).build().apply {
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlayerError(e: PlaybackException) {
                    error = "This channel isn't available right now"
                    showOverlay()
                }
                override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) error = null }
            })
        }
        tune(index)
        setContent {
            FroyerTheme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    AndroidView({ ctx -> PlayerView(ctx).apply { useController = false; player = this@PlayerActivity.player } }, Modifier.fillMaxSize())
                    if (overlay) Overlay()
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Overlay() {
        val ch = channels.getOrNull(index) ?: return
        ChannelOverlay(ch, index, channels.size, favourite, error, (application as FoyerApp).imageLoader)
    }

    private fun tune(i: Int) {
        val ch = channels[i]
        index = i
        error = null
        favourite = ch.url in (application as FoyerApp).prefs.liveFavourites
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
            .apply { ch.userAgent?.let(::setUserAgent) }
            .apply { ch.referrer?.let { setDefaultRequestProperties(mapOf("Referer" to it)) } }
        player.setMediaSource(DefaultMediaSourceFactory(http).createMediaSource(MediaItem.fromUri(ch.url)))
        player.prepare()
        showOverlay()
    }

    private fun showOverlay() {
        overlay = true
        window.decorView.removeCallbacks(hide)
        window.decorView.postDelayed(hide, 5_000)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (channels.isEmpty()) return super.onKeyDown(keyCode, event)
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> tune((index + 1) % channels.size)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> tune((index - 1 + channels.size) % channels.size)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (overlay) toggleFavourite() else showOverlay()
            }
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    private fun toggleFavourite() {
        val prefs = (application as FoyerApp).prefs
        val url = channels[index].url
        prefs.liveFavourites = if (url in prefs.liveFavourites) prefs.liveFavourites - url else prefs.liveFavourites + url
        favourite = url in prefs.liveFavourites
        showOverlay()
    }

    override fun onStop() {
        super.onStop()
        if (::player.isInitialized) player.pause()
    }

    override fun onStart() {
        super.onStart()
        if (::player.isInitialized) player.play()
    }

    override fun onDestroy() {
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }
}

/** What's on: logo, name, group and position, shown over the picture when changing channel. */
@androidx.compose.runtime.Composable
fun ChannelOverlay(ch: Channel, index: Int, total: Int, favourite: Boolean, error: String?, loader: coil3.ImageLoader?) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.88f)))) {
        Row(Modifier.align(Alignment.BottomStart).padding(start = 48.dp, bottom = 40.dp, end = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(84.dp, 56.dp).background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                if (ch.logo != null && loader != null) AsyncImage(ch.logo, null, loader, Modifier.padding(10.dp).fillMaxSize())
                else Text(ch.name.take(2).uppercase(), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.background(Color(0xFFE5484D), RoundedCornerShape(5.dp)).padding(horizontal = 7.dp, vertical = 2.dp)) {
                        Text("LIVE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(ch.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Spacer(Modifier.height(4.dp))
                Text(error ?: listOfNotNull(ch.group, "${index + 1} of $total").joinToString(" · "), fontSize = 13.sp,
                    color = if (error != null) Color(0xFFFF8A80) else Palette.Dim)
            }
            Row(Modifier.background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("OK", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.7f))
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Star, if (favourite) "Remove from Favourites" else "Add to Favourites", Modifier.size(16.dp),
                    tint = if (favourite) Color(0xFFFFC94A) else Color.White.copy(alpha = 0.55f))
            }
        }
    }
}
