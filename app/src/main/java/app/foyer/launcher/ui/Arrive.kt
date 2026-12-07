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

/**
 * Content arriving on screen: it rises a little and fades in, [delayMs] after it first appears,
 * so rows and avatars come in one after another. Skipped with Reduce motion.
 */
fun Modifier.arrive(delayMs: Int = 0, rise: Float = 18f, durationMs: Int = 520): Modifier = composed {
    if (Motion.reduced || androidx.compose.ui.platform.LocalInspectionMode.current) return@composed this
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(durationMs, delayMs, FastOutSlowInEasing)) }
    val px = with(LocalDensity.current) { rise.dp.toPx() }
    graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * px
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
