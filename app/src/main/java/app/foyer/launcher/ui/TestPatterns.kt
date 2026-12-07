package app.foyer.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One full-screen picture for checking or setting up the TV's panel. */
class Pattern(val name: String, val draw: DrawScope.() -> Unit)

private fun DrawScope.solid(c: Color) = drawRect(c)

val Patterns = listOf(
    Pattern("White") { solid(Color.White) },
    Pattern("Black") { solid(Color.Black) },
    Pattern("Red") { solid(Color(0xFFFF0000)) },
    Pattern("Green") { solid(Color(0xFF00FF00)) },
    Pattern("Blue") { solid(Color(0xFF0000FF)) },
    Pattern("Grey 50%") { solid(Color(0xFF808080)) },
    Pattern("Colour bars") {
        val bars = listOf(0xFFC0C0C0, 0xFFC0C000, 0xFF00C0C0, 0xFF00C000, 0xFFC000C0, 0xFFC00000, 0xFF0000C0)
        val w = size.width / bars.size
        bars.forEachIndexed { i, c -> drawRect(Color(c), Offset(i * w, 0f), Size(w + 1, size.height * 0.75f)) }
        val low = listOf(0xFF0000C0, 0xFF131313, 0xFFC000C0, 0xFF131313, 0xFF00C0C0, 0xFF131313, 0xFFC0C0C0)
        low.forEachIndexed { i, c -> drawRect(Color(c), Offset(i * w, size.height * 0.75f), Size(w + 1, size.height * 0.25f)) }
    },
    Pattern("Grey steps") {
        val n = 11; val w = size.width / n
        for (i in 0 until n) { val v = i / (n - 1f); drawRect(Color(v, v, v), Offset(i * w, 0f), Size(w + 1, size.height)) }
    },
    Pattern("Black detail") {
        // Near-black steps: on a well set TV, the first few are just visible.
        val n = 10; val w = size.width / n
        for (i in 0 until n) { val v = i * 0.02f; drawRect(Color(v, v, v), Offset(i * w, 0f), Size(w + 1, size.height)) }
    },
    Pattern("White detail") {
        val n = 10; val w = size.width / n
        for (i in 0 until n) { val v = 1f - (n - 1 - i) * 0.02f; drawRect(Color(v, v, v), Offset(i * w, 0f), Size(w + 1, size.height)) }
    },
    Pattern("Gradient") {
        val h = size.height / 4
        listOf(Color.White, Color.Red, Color.Green, Color.Blue).forEachIndexed { i, c ->
            drawRect(Brush.horizontalGradient(listOf(Color.Black, c)), Offset(0f, i * h), Size(size.width, h + 1))
        }
    },
    Pattern("Sharpness") {
        solid(Color(0xFF808080))
        // One-pixel lines get closer together across the screen.
        var x = 0f; var gap = 8f
        while (x < size.width) { drawLine(Color.Black, Offset(x, 0f), Offset(x, size.height * 0.5f), 1f); x += gap; gap = (gap * 0.97f).coerceAtLeast(2f) }
        val cell = 2f; var y = size.height * 0.5f
        while (y < size.height) {
            var cx = if (((y / cell).toInt() % 2) == 0) 0f else cell
            while (cx < size.width) { drawRect(Color.Black, Offset(cx, y), Size(cell, cell)); cx += cell * 2 }
            y += cell
        }
    },
    Pattern("Overscan") {
        solid(Color.Black)
        listOf(0f to Color.White, 0.025f to Color.Red, 0.05f to Color.Yellow).forEach { (f, c) ->
            val dx = size.width * f; val dy = size.height * f
            drawRect(c, Offset(dx, dy), Size(size.width - 2 * dx, size.height - 2 * dy), style = Stroke(2f))
        }
        drawLine(Color.White.copy(alpha = 0.5f), Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1f)
        drawLine(Color.White.copy(alpha = 0.5f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1f)
        drawCircle(Color.White, size.minDimension * 0.4f, style = Stroke(2f))
    },
)

/**
 * Test patterns, full screen. Left and right change pattern, OK shows or hides its name,
 * Back leaves. Useful for picture settings and for spotting dead pixels or uneven backlight.
 */
@Composable
fun TestPatternsScreen(onBack: () -> Unit) {
    var i by remember { mutableIntStateOf(0) }
    var label by remember { mutableStateOf(true) }
    var tick by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocusWhenReady() }
    LaunchedEffect(tick) { label = true; kotlinx.coroutines.delay(2_500); label = false }
    val p = Patterns[i]
    Box(
        Modifier.fillMaxSize().background(Color.Black).focusRequester(focus).focusable().onKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
            when (e.key) {
                Key.DirectionRight -> { i = (i + 1) % Patterns.size; tick++; true }
                Key.DirectionLeft -> { i = (i - 1 + Patterns.size) % Patterns.size; tick++; true }
                Key.DirectionCenter, Key.Enter -> { label = !label; true }
                Key.Back, Key.Escape -> { onBack(); true }
                else -> false
            }
        },
    ) {
        Canvas(Modifier.fillMaxSize()) { p.draw(this) }
        AnimatedVisibility(label, Modifier.align(Alignment.TopStart).padding(28.dp), enter = fadeIn(), exit = fadeOut()) {
            Column(Modifier.background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(p.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text("${i + 1} / ${Patterns.size}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
            }
        }
    }
}
