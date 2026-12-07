package app.foyer.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Apple's own deceleration curve for app open and close. */
private val Ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * The whole of Froyer as one card, so it can open and close like an app on an iPhone.
 * [openTick] grows it in from a smaller, rounded card; [homeTick] is a quicker settle when you
 * come back with Home; [closing] shrinks it to the centre and fades, then calls [onClosed].
 */
@Composable
fun WindowMotion(openTick: Int, homeTick: Int, closing: Boolean, onClosed: () -> Unit, content: @Composable () -> Unit) {
    val still = Motion.reduced || androidx.compose.ui.platform.LocalInspectionMode.current
    val scale = remember { Animatable(if (still) 1f else 0.86f) }
    val alpha = remember { Animatable(if (still) 1f else 0f) }
    val corner = remember { Animatable(if (still) 0f else 28f) }

    LaunchedEffect(openTick) {
        if (still) { scale.snapTo(1f); alpha.snapTo(1f); corner.snapTo(0f); return@LaunchedEffect }
        scale.snapTo(0.86f); alpha.snapTo(0f); corner.snapTo(28f)
        launch { alpha.animateTo(1f, tween(240, easing = Ease)) }
        launch { corner.animateTo(0f, tween(420, 60, Ease)) }
        scale.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 240f))
    }
    LaunchedEffect(homeTick) {
        if (homeTick == 0 || still) return@LaunchedEffect
        scale.snapTo(1.04f); alpha.snapTo(0.5f)
        launch { alpha.animateTo(1f, tween(220, easing = Ease)) }
        scale.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 380f))
    }
    LaunchedEffect(closing) {
        if (!closing) return@LaunchedEffect
        if (!still) {
            launch { corner.animateTo(40f, tween(260, easing = Ease)) }
            launch { alpha.animateTo(0f, tween(300, 120, Ease)) }
            scale.animateTo(0.78f, tween(420, easing = Ease))
        }
        onClosed()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale.value; scaleY = scale.value
                this.alpha = alpha.value
                shape = RoundedCornerShape(corner.value.dp)
                clip = corner.value > 0.5f
            },
        ) { content() }
    }
}
