package app.foyer.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.foyer.launcher.data.Builtins
import app.foyer.launcher.R
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.foyer.launcher.data.TvApp

/**
 * Froyer's own tools in the Apple TV style: a gradient lit from above, a raised white symbol with
 * a soft shadow, and no text on the tile (the name shows under the tile when it's selected).
 * Drawn in code, so always sharp and free of image memory.
 */
@Composable
fun BuiltinBanner(app: TvApp) {
    val art = when (app.pkg) {
        Builtins.FILES -> R.drawable.tool_files
        Builtins.BROWSER -> R.drawable.tool_browser
        Builtins.INFO -> R.drawable.tool_tvinfo
        else -> R.drawable.tool_apps
    }
    Box(Modifier.fillMaxSize()) {
        // Lifted a little so the object clears the name at the bottom.
        Image(painterResource(art), app.label, Modifier.fillMaxSize().graphicsLayer {
            scaleX = 1.16f; scaleY = 1.16f; translationY = -size.height * 0.07f
        }, contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.45f))))
        Text(app.label, Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 8.dp),
            fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

/** The tool's tile on its own, as a rounded square, for places other than the app grid. */
@Composable
fun ToolIcon(pkg: String, size: Dp) {
    val (top, bottom) = tileColours(pkg)
    Box(Modifier.size(size).background(Brush.verticalGradient(listOf(top, bottom)), RoundedCornerShape(size * 0.22f)), contentAlignment = Alignment.Center) {
        Symbol(pkg, size * 0.55f, pkg == Builtins.BROWSER)
    }
}

@Composable
private fun Symbol(pkg: String, size: Dp, light: Boolean) {
    // Offscreen, so details cut out of the symbol show the tile through them.
    Canvas(Modifier.size(size).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        translate(top = this.size.height * 0.05f) { glyph(pkg, Color.Black.copy(alpha = if (light) 0.12f else 0.28f)) }
        glyph(pkg, if (light) Color(0xFF1D72F2) else Color.White)
    }
}

private fun tileColours(pkg: String): Pair<Color, Color> = when (pkg) {
    Builtins.FILES -> Color(0xFF4A9BFF) to Color(0xFF1667E8)
    Builtins.BROWSER -> Color(0xFFFFFFFF) to Color(0xFFE4E7EE)
    Builtins.INFO -> Color(0xFF3B3E46) to Color(0xFF17181C)
    else -> Color(0xFFB574FA) to Color(0xFF7A3BE6)
}

private fun DrawScope.u(x: Float) = x * size.width

private fun DrawScope.rr(l: Float, t: Float, r: Float, b: Float, rad: Float) =
    RoundRect(Rect(u(l), u(t), u(r), u(b)), CornerRadius(u(rad)))

/** A flat symbol in [ink], with its details cut out. */
private fun DrawScope.glyph(pkg: String, ink: Color) {
    val clear = BlendMode.Clear
    when (pkg) {
        Builtins.FILES -> {
            val folder = Path().apply {
                addRoundRect(rr(0.04f, 0.14f, 0.46f, 0.34f, 0.06f))
                addRoundRect(rr(0.04f, 0.24f, 0.96f, 0.86f, 0.08f))
            }
            drawPath(folder, ink)
            drawRect(Color.Black, Offset(u(0.04f), u(0.355f)), Size(u(0.92f), u(0.03f)), blendMode = clear)
        }
        Builtins.BROWSER -> {
            val c = Offset(u(0.5f), u(0.5f)); val r = u(0.46f)
            drawCircle(ink, r, c)
            drawOval(Color.Black, Offset(c.x - r * 0.42f, c.y - r), Size(r * 0.84f, 2 * r), style = Stroke(u(0.055f)), blendMode = clear)
            drawLine(Color.Black, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = u(0.055f), blendMode = clear)
            listOf(-0.52f, 0.52f).forEach { k ->
                val half = r * kotlin.math.sqrt(1 - k * k)
                drawLine(Color.Black, Offset(c.x - half, c.y + r * k), Offset(c.x + half, c.y + r * k), strokeWidth = u(0.05f), blendMode = clear)
            }
        }
        Builtins.INFO -> {
            drawRoundRect(ink, Offset(u(0.02f), u(0.12f)), Size(u(0.96f), u(0.62f)), CornerRadius(u(0.08f)))
            drawRoundRect(ink, Offset(u(0.3f), u(0.8f)), Size(u(0.4f), u(0.07f)), CornerRadius(u(0.035f)))
            drawCircle(Color.Black, u(0.05f), Offset(u(0.5f), u(0.27f)), blendMode = clear)
            drawRoundRect(Color.Black, Offset(u(0.455f), u(0.36f)), Size(u(0.09f), u(0.26f)), CornerRadius(u(0.045f)), blendMode = clear)
        }
        else -> {
            listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1).forEach { (cx, cy) ->
                drawRoundRect(ink.copy(alpha = if (cx == 1 && cy == 1) ink.alpha * 0.55f else ink.alpha),
                    Offset(u(0.05f + cx * 0.5f), u(0.05f + cy * 0.5f)), Size(u(0.4f), u(0.4f)), CornerRadius(u(0.11f)))
            }
        }
    }
}
