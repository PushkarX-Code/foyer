package app.foyer.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.foyer.launcher.data.Builtins
import app.foyer.launcher.data.TvApp

/**
 * Froyer's own tools as flat 2D illustrations: layered shapes in a few tones, no gloss or
 * shadows, on a calm two-tone background, with the name on the tile. Drawn in code, so always
 * sharp and free of image memory.
 */
@Composable
fun BuiltinBanner(app: TvApp) {
    val (top, bottom) = tileColours(app.pkg)
    val dark = app.pkg != Builtins.BROWSER
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, bottom)))) {
        Canvas(Modifier.size(58.dp).align(Alignment.Center).offset(y = (-8).dp)) { illustration(app.pkg) }
        Text(
            app.label, Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 8.dp),
            fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (dark) Color.White else Color(0xFF1C1C1E),
        )
    }
}

/** The tool as a rounded-square icon, for places other than the app grid. */
@Composable
fun ToolIcon(pkg: String, size: Dp) {
    val (top, bottom) = tileColours(pkg)
    Box(Modifier.size(size).background(Brush.verticalGradient(listOf(top, bottom)), RoundedCornerShape(size * 0.22f)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * 0.6f)) { illustration(pkg) }
    }
}

private fun tileColours(pkg: String): Pair<Color, Color> = when (pkg) {
    Builtins.FILES -> Color(0xFF0F2A5C) to Color(0xFF0A1C3F)
    Builtins.BROWSER -> Color(0xFFF7F8FB) to Color(0xFFE6E9F0)
    Builtins.INFO -> Color(0xFF26272D) to Color(0xFF17181C)
    else -> Color(0xFF2E1B55) to Color(0xFF1E1240)
}

private fun DrawScope.u(x: Float) = x * size.width

private fun DrawScope.illustration(pkg: String) {
    when (pkg) {
        Builtins.FILES -> files()
        Builtins.BROWSER -> browser()
        Builtins.INFO -> tvInfo()
        else -> apps()
    }
}

/** A folder: darker back with its tab, two sheets, a lighter front with a highlight band. */
private fun DrawScope.files() {
    drawRoundRect(Color(0xFF2B6FE0), Offset(u(0.06f), u(0.14f)), Size(u(0.38f), u(0.2f)), CornerRadius(u(0.06f)))
    drawRoundRect(Color(0xFF2B6FE0), Offset(u(0.06f), u(0.22f)), Size(u(0.88f), u(0.64f)), CornerRadius(u(0.08f)))
    drawRoundRect(Color(0xFFDCE6F7), Offset(u(0.16f), u(0.26f)), Size(u(0.62f), u(0.4f)), CornerRadius(u(0.04f)))
    drawRoundRect(Color.White, Offset(u(0.22f), u(0.3f)), Size(u(0.62f), u(0.4f)), CornerRadius(u(0.04f)))
    drawRoundRect(Color(0xFF4C93FF), Offset(u(0.04f), u(0.42f)), Size(u(0.92f), u(0.46f)), CornerRadius(u(0.08f)))
    drawRoundRect(Color(0xFF6FAAFF), Offset(u(0.04f), u(0.42f)), Size(u(0.92f), u(0.1f)), CornerRadius(u(0.08f)))
    drawRect(Color(0xFF4C93FF), Offset(u(0.04f), u(0.49f)), Size(u(0.92f), u(0.04f)))
}

/** A planet with an orbit and a moon: exploring the web, without borrowing any browser's mark. */
private fun DrawScope.browser() {
    val c = Offset(u(0.5f), u(0.5f)); val r = u(0.33f)
    val planet = Path().apply { addOval(Rect(c, r)) }
    val ringTopLeft = Offset(c.x - r * 1.45f, c.y - r * 0.42f)
    val ringSize = Size(r * 2.9f, r * 0.84f)
    val ring = Stroke(u(0.045f))
    // Back of the orbit, behind the planet.
    rotate(-22f, c) { drawArc(Color(0xFF0B1B3F), 180f, 180f, false, ringTopLeft, ringSize, style = ring) }
    drawCircle(Color(0xFF1D6BF3), r, c)
    clipPath(planet) {
        // Lit half and continents in flat tones.
        drawCircle(Color(0xFF3F8CFF), r * 1.05f, Offset(c.x - r * 0.35f, c.y - r * 0.35f))
        drawOval(Color(0xFF22C1A4), Offset(c.x - r * 0.6f, c.y - r * 0.45f), Size(r * 0.7f, r * 0.45f))
        drawOval(Color(0xFF22C1A4), Offset(c.x + r * 0.05f, c.y + r * 0.15f), Size(r * 0.55f, r * 0.4f))
    }
    // Front of the orbit, across the planet.
    rotate(-22f, c) { drawArc(Color(0xFF0B1B3F), 0f, 180f, false, ringTopLeft, ringSize, style = ring) }
    drawCircle(Color(0xFFFFB020), u(0.065f), Offset(u(0.86f), u(0.3f)))
}

/** A television with a colourful screen and an information badge. */
private fun DrawScope.tvInfo() {
    drawRoundRect(Color(0xFF8E93A0), Offset(u(0.43f), u(0.68f)), Size(u(0.14f), u(0.1f)))
    drawRoundRect(Color(0xFFB9BEC9), Offset(u(0.28f), u(0.77f)), Size(u(0.44f), u(0.06f)), CornerRadius(u(0.03f)))
    drawRoundRect(Color(0xFFE9ECF1), Offset(u(0.04f), u(0.14f)), Size(u(0.92f), u(0.56f)), CornerRadius(u(0.07f)))
    val screen = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(u(0.09f), u(0.19f), u(0.91f), u(0.65f)), CornerRadius(u(0.04f)))) }
    clipPath(screen) {
        drawRect(Color(0xFF5B5CF0))
        drawCircle(Color(0xFF8B6CFF), u(0.38f), Offset(u(0.2f), u(0.16f)))
        drawCircle(Color(0xFF2EC5FF), u(0.3f), Offset(u(0.95f), u(0.72f)))
    }
    drawCircle(Color.White, u(0.14f), Offset(u(0.8f), u(0.66f)))
    drawCircle(Color(0xFF2E6BF2), u(0.115f), Offset(u(0.8f), u(0.66f)))
    drawCircle(Color.White, u(0.018f), Offset(u(0.8f), u(0.615f)))
    drawRoundRect(Color.White, Offset(u(0.785f), u(0.645f)), Size(u(0.03f), u(0.07f)), CornerRadius(u(0.015f)))
}

/** Four app squares in flat colours, each with a lighter upper half. */
private fun DrawScope.apps() {
    val colours = listOf(
        Color(0xFFFFA43A) to Color(0xFFFF8A1F), Color(0xFFFF6FAE) to Color(0xFFF2468F),
        Color(0xFF3DDC84) to Color(0xFF1FBF6A), Color(0xFF5AA2FF) to Color(0xFF2F7BF2),
    )
    colours.forEachIndexed { i, (light, main) ->
        val x = 0.08f + (i % 2) * 0.46f
        val y = 0.08f + (i / 2) * 0.46f
        val tile = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(u(x), u(y), u(x + 0.38f), u(y + 0.38f)), CornerRadius(u(0.1f)))) }
        drawPath(tile, main)
        clipPath(tile) { drawRect(light, Offset(u(x), u(y)), Size(u(0.38f), u(0.19f))) }
    }
}
