package app.foyer.launcher.screensaver

import android.text.format.DateFormat
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.foyer.launcher.ui.Text
import app.foyer.launcher.FoyerApp
import app.foyer.launcher.perf.Tier
import app.foyer.launcher.ui.Palette
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.delay
import java.util.Date

/** Everything the screensaver shows; built from settings, or by hand in tests. */
data class AmbientState(
    val style: AmbientStyle,
    val slides: List<Slide>,
    val weather: Weather?,
    val showClock: Boolean,
    val seconds: Int,
    val tier: Tier,
    /** Shown instead of pictures when there are none (no photos, no connection). */
    val empty: String? = null,
)

/** The screensaver, loading its own pictures and weather from settings. */
@Composable
fun AmbientScreen(app: FoyerApp) {
    val prefs = app.prefs
    val style = remember { AmbientStyle.parse(prefs.ambientStyle) }
    val slides by produceState<List<Slide>?>(null) { value = runCatching { Ambient.slides(app, style) }.getOrDefault(emptyList()) }
    val weather by produceState<Weather?>(null) {
        if (!prefs.ambientWeather) return@produceState
        while (true) {
            Ambient.weather(app, prefs.weatherCity)?.let { value = it }
            delay(30 * 60_000L)
        }
    }
    val loader = app.imageLoader ?: return
    val list = slides
    AmbientContent(
        AmbientState(
            style = style,
            slides = list.orEmpty(),
            weather = weather,
            showClock = prefs.ambientClock || style == AmbientStyle.CLOCK,
            seconds = prefs.ambientSeconds,
            tier = app.profile?.tier ?: Tier.STANDARD,
            empty = when {
                list == null || style == AmbientStyle.CLOCK || list.isNotEmpty() -> null
                style == AmbientStyle.PHOTOS && !Ambient.photosAllowed(app) -> "Allow photos in Settings, Screensaver"
                style == AmbientStyle.PHOTOS -> "No photos on this TV or USB drive"
                else -> null
            },
        ),
        loader,
    )
}

@Composable
fun AmbientContent(state: AmbientState, loader: ImageLoader) {
    val ctx = LocalContext.current
    var index by remember { mutableIntStateOf(0) }
    val slides = state.slides
    val pictures = slides.isNotEmpty() && state.style != AmbientStyle.CLOCK

    if (pictures) {
        LaunchedEffect(slides) {
            while (true) {
                // Fetch the next picture while this one is on screen, so the change is instant.
                loader.enqueue(ImageRequest.Builder(ctx).data(slides[(index + 1) % slides.size].model).build())
                delay(state.seconds * 1000L)
                index = (index + 1) % slides.size
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (pictures) {
            Crossfade(index, animationSpec = tween(if (state.tier == Tier.LITE) 600 else 1600), label = "slide") { i ->
                val slide = slides[i % slides.size]
                // A slow drift across each picture (not on Lite TVs, to keep the GPU idle).
                val zoom = remember(i) { Animatable(1f) }
                if (state.tier != Tier.LITE) {
                    LaunchedEffect(i) { zoom.animateTo(1.07f, tween(state.seconds * 1000 + 2000, easing = LinearEasing)) }
                }
                val origin = remember(i) { listOf(TransformOrigin(0.2f, 0.3f), TransformOrigin(0.8f, 0.4f), TransformOrigin(0.5f, 0.7f))[i % 3] }
                Box(Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = slide.model, contentDescription = slide.title, imageLoader = loader,
                        modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = zoom.value; scaleY = zoom.value; transformOrigin = origin },
                        contentScale = ContentScale.Crop,
                    )
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))))
                    if (slide.title.isNotBlank() || slide.credit.isNotBlank()) {
                        Column(Modifier.align(Alignment.BottomEnd).padding(end = 48.dp, bottom = 40.dp).widthIn(max = 320.dp), horizontalAlignment = Alignment.End) {
                            if (slide.title.isNotBlank()) {
                                Text(slide.title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
                            }
                            if (slide.credit.isNotBlank()) {
                                Text(slide.credit, fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.55f), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
                            }
                        }
                    }
                }
            }
            if (state.showClock) Box(Modifier.align(Alignment.BottomStart).padding(start = 48.dp, bottom = 36.dp)) { ClockBlock(state.weather, big = false) }
        } else {
            // Clock only (or nothing to show yet): it moves a little every minute so the screen can't burn in.
            var minute by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000) }
            LaunchedEffect(Unit) { while (true) { delay(60_000 - System.currentTimeMillis() % 60_000 + 100); minute = System.currentTimeMillis() / 60_000 } }
            val dx = listOf(0, -60, 50, -30, 70, 20)[(minute % 6).toInt()].dp
            val dy = listOf(0, 30, -40, 50, -20, -50)[(minute % 6).toInt()].dp
            Column(Modifier.align(Alignment.Center).offset(dx, dy), horizontalAlignment = Alignment.CenterHorizontally) {
                ClockBlock(state.weather, big = true)
                state.empty?.let {
                    Spacer(Modifier.height(18.dp))
                    Text(it, fontSize = 11.sp, color = Palette.Faint)
                }
            }
        }
    }
}

@Composable
private fun ClockBlock(weather: Weather?, big: Boolean) {
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000 - System.currentTimeMillis() % 60_000 + 100); now = System.currentTimeMillis() } }
    val time = DateFormat.getTimeFormat(ctx).format(Date(now)).replace(" AM", "").replace(" PM", "").replace(" am", "").replace(" pm", "")
    val date = DateFormat.format("EEEE, d MMMM", now).toString()
    Column(horizontalAlignment = if (big) Alignment.CenterHorizontally else Alignment.Start) {
        Text(time, fontSize = if (big) 96.sp else 64.sp, fontWeight = FontWeight.Medium, letterSpacing = (-2).sp,
            color = if (big) Color.White.copy(alpha = 0.78f) else Color.White, lineHeight = if (big) 100.sp else 68.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text(date, fontSize = if (big) 15.sp else 14.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = if (big) 0.55f else 0.8f))
            if (weather != null) {
                Spacer(Modifier.width(14.dp))
                Text("${weather.temperature}°", fontSize = if (big) 15.sp else 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = if (big) 0.7f else 0.95f))
                Spacer(Modifier.width(6.dp))
                Text("${weather.condition} · ${weather.place}".trim(' ', '·'), fontSize = if (big) 15.sp else 14.sp, color = Color.White.copy(alpha = if (big) 0.55f else 0.8f))
            }
        }
    }
}
