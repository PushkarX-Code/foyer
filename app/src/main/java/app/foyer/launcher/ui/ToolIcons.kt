package app.foyer.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.foyer.launcher.data.Builtins
import app.foyer.launcher.data.TvApp

/**
 * Froyer's own tools, drawn like Apple TV app tiles: one bold colour filling the tile and a single
 * flat white symbol, with the name small underneath. Drawn in code, so always sharp.
 */
@Composable
fun BuiltinBanner(app: TvApp) {
    val (top, bottom) = tileColours(app.pkg)
    val light = app.pkg == Builtins.BROWSER
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, bottom))), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(38.dp)) { glyph(app.pkg, if (light) Color(0xFF1D72F2) else Color.White, top) }
            Spacer(Modifier.height(6.dp))
            Text(app.label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = if (light) Color(0xFF1C1C1E) else Color.White)
        }
    }
}

private fun tileColours(pkg: String): Pair<Color, Color> = when (pkg) {
    Builtins.FILES -> Color(0xFF4A9BFF) to Color(0xFF1667E8)
    Builtins.BROWSER -> Color(0xFFFFFFFF) to Color(0xFFE4E7EE)
    Builtins.INFO -> Color(0xFF3B3E46) to Color(0xFF17181C)
    else -> Color(0xFFB574FA) to Color(0xFF7A3BE6)
}

/** The tool's symbol on its own, for places other than the tile. */
@Composable
fun ToolIcon(pkg: String, size: Dp) {
    val (top, bottom) = tileColours(pkg)
    Box(Modifier.size(size).background(Brush.verticalGradient(listOf(top, bottom)), androidx.compose.foundation.shape.RoundedCornerShape(size * 0.22f)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * 0.55f)) { glyph(pkg, if (pkg == Builtins.BROWSER) Color(0xFF1D72F2) else Color.White, top) }
    }
}

/** A flat symbol in [ink]; [hole] is the tile colour, used to cut details out of it. */
private fun DrawScope.glyph(pkg: String, ink: Color, hole: Color) {
    when (pkg) {
        Builtins.FILES -> {
            val folder = Path().apply {
                addRoundRect(rr(0.04f, 0.16f, 0.46f, 0.34f, 0.06f))
                addRoundRect(rr(0.04f, 0.24f, 0.96f, 0.86f, 0.08f))
            }
            drawPath(folder, ink)
            drawRoundRect(hole.copy(alpha = 0.35f), Offset(u(0.04f), u(0.36f)), Size(u(0.92f), u(0.025f)))
        }
        Builtins.BROWSER -> {
            val c = Offset(u(0.5f), u(0.5f)); val r = u(0.46f)
            drawCircle(ink, r, c)
            val cut = Stroke(u(0.055f))
            drawOval(hole, Offset(c.x - r * 0.42f, c.y - r), Size(r * 0.84f, 2 * r), style = cut)
            drawLine(hole, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = u(0.055f))
            listOf(-0.52f, 0.52f).forEach { k ->
                val half = r * kotlin.math.sqrt(1 - k * k)
                drawLine(hole, Offset(c.x - half, c.y + r * k), Offset(c.x + half, c.y + r * k), strokeWidth = u(0.05f))
            }
        }
        Builtins.INFO -> {
            drawRoundRect(ink, Offset(u(0.02f), u(0.12f)), Size(u(0.96f), u(0.62f)), CornerRadius(u(0.08f)))
            drawRoundRect(ink, Offset(u(0.3f), u(0.8f)), Size(u(0.4f), u(0.07f)), CornerRadius(u(0.035f)))
            // An "i" cut out of the screen.
            drawCircle(hole, u(0.05f), Offset(u(0.5f), u(0.27f)))
            drawRoundRect(hole, Offset(u(0.455f), u(0.36f)), Size(u(0.09f), u(0.26f)), CornerRadius(u(0.045f)))
        }
        else -> {
            listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1).forEach { (cx, cy) ->
                drawRoundRect(ink.copy(alpha = if (cx == 1 && cy == 1) 0.55f else 1f), Offset(u(0.05f + cx * 0.5f), u(0.05f + cy * 0.5f)), Size(u(0.4f), u(0.4f)), CornerRadius(u(0.11f)))
            }
        }
    }
}

private fun DrawScope.u(x: Float) = x * size.width

private fun DrawScope.rr(l: Float, t: Float, r: Float, b: Float, rad: Float) =
    RoundRect(Rect(u(l), u(t), u(r), u(b)), CornerRadius(u(rad)))
