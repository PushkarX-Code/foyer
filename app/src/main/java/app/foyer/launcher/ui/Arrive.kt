package app.foyer.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged

/**
 * Content arriving on screen: it rises a little and fades in, [delayMs] after it first appears,
 * so rows and avatars come in one after another. Skipped with Reduce motion.
 */
fun Modifier.arrive(delayMs: Int = 0, rise: Float = 18f, @Suppress("UNUSED_PARAMETER") durationMs: Int = 520): Modifier = composed {
    if (Motion.reduced || androidx.compose.ui.platform.LocalInspectionMode.current) return@composed this
    val playful = LocalPlayful.current
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(delayMs.toLong())
        // A spring that overshoots a touch and settles; more bounce in Kids.
        p.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = if (playful) 0.42f else 0.62f, stiffness = if (playful) 170f else 220f))
    }
    val px = with(LocalDensity.current) { (if (playful) rise * 2f else rise).dp.toPx() }
    graphicsLayer {
        alpha = (p.value * 1.6f).coerceIn(0f, 1f)
        translationY = (1f - p.value) * px
        if (playful) { val sc = 0.82f + 0.18f * p.value; scaleX = sc; scaleY = sc }
    }
}

/** A slow settle from slightly zoomed in, for big pictures when a screen opens. */
fun Modifier.settle(durationMs: Int = 1400): Modifier = composed {
    if (Motion.reduced || androidx.compose.ui.platform.LocalInspectionMode.current) return@composed this
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing)) }
    graphicsLayer {
        val s = 1.06f - 0.06f * p.value
        scaleX = s; scaleY = s
        alpha = (p.value * 2f).coerceAtMost(1f)
    }
}

/** Inside a Kids profile: everything moves with more bounce and play. */
val LocalPlayful = androidx.compose.runtime.compositionLocalOf { false }

/**
 * Focus with a springy lift: the item grows past its size and settles, like a console menu.
 * In Kids it bounces further and gives a little wiggle.
 */
fun Modifier.bouncyFocus(scale: Float): Modifier = composed {
    val playful = LocalPlayful.current
    var focused by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val target = if (focused) (if (playful) scale + 0.05f else scale) else 1f
    val s by androidx.compose.animation.core.animateFloatAsState(
        target,
        if (Motion.reduced) androidx.compose.animation.core.snap()
        else androidx.compose.animation.core.spring(dampingRatio = if (playful) 0.32f else 0.5f, stiffness = if (playful) 380f else 520f),
        label = "focus",
    )
    val wiggle = androidx.compose.runtime.remember { Animatable(0f) }
    LaunchedEffect(focused) {
        if (focused && playful && !Motion.reduced) {
            wiggle.animateTo(0f, androidx.compose.animation.core.keyframes {
                durationMillis = 420
                -3.5f at 80; 3f at 180; -1.5f at 280; 0f at 420
            })
        }
    }
    this.onFocusChanged { focused = it.hasFocus }.graphicsLayer {
        scaleX = s; scaleY = s
        rotationZ = wiggle.value
    }
}
