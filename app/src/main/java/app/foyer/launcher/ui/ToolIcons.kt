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
 * Froyer's own tools as glossy, lit 3D objects drawn in code (so they stay sharp at any size and
 * cost no image memory): a folder, a glass globe, a television and a set of app tiles.
 */
@Composable
fun BuiltinBanner(app: TvApp) {
    val glow = when (app.pkg) {
        Builtins.FILES -> Color(0xFF3B82F6)
        Builtins.BROWSER -> Color(0xFF22B8CF)
        Builtins.INFO -> Color(0xFF8B5CF6)
        else -> Color(0xFFF59E0B)
    }
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1B1D25), Color(0xFF0D0E12))))
            .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.32f), Color.Transparent), center = Offset.Unspecified, radius = 260f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ToolIcon(app.pkg, 50.dp)
            Spacer(Modifier.height(4.dp))
            Text(app.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.92f))
        }
    }
}

@Composable
fun ToolIcon(pkg: String, size: Dp) {
    Canvas(Modifier.size(size)) {
        when (pkg) {
            Builtins.FILES -> folder()
            Builtins.BROWSER -> globe()
            Builtins.INFO -> television()
            else -> tiles()
        }
    }
}

private fun DrawScope.u(x: Float) = x * size.width

private fun DrawScope.rr(l: Float, t: Float, r: Float, b: Float, rad: Float) =
    RoundRect(Rect(u(l), u(t), u(r), u(b)), CornerRadius(u(rad)))

private fun DrawScope.shadow(cy: Float = 0.9f, w: Float = 0.78f) {
    drawOval(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), center = Offset(u(0.5f), u(cy)), radius = u(w / 2)),
        topLeft = Offset(u(0.5f - w / 2), u(cy - 0.06f)), size = Size(u(w), u(0.12f)),
    )
}

/** A gloss across the top half of a shape. */
private fun DrawScope.gloss(path: Path, top: Float, bottom: Float, alpha: Float = 0.35f) {
    clipPath(path) {
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = alpha), Color.Transparent), startY = u(top), endY = u(top + (bottom - top) * 0.55f)))
    }
}

private fun DrawScope.folder() {
    shadow(0.9f, 0.82f)
    // Back with its tab.
    val back = Path().apply {
        addRoundRect(rr(0.08f, 0.24f, 0.92f, 0.84f, 0.08f))
        addRoundRect(rr(0.08f, 0.15f, 0.44f, 0.32f, 0.06f))
    }
    drawPath(back, Brush.verticalGradient(listOf(Color(0xFF3B7BF6), Color(0xFF1C3FAE)), startY = u(0.15f), endY = u(0.84f)))
    // Papers.
    drawRoundRect(Color(0xFFDDE5F3), Offset(u(0.17f), u(0.24f)), Size(u(0.62f), u(0.4f)), CornerRadius(u(0.035f)))
    drawRoundRect(Brush.verticalGradient(listOf(Color.White, Color(0xFFE9EEF8))), Offset(u(0.22f), u(0.29f)), Size(u(0.62f), u(0.4f)), CornerRadius(u(0.035f)))
    // Front, lighter and lit from above.
    val front = Path().apply { addRoundRect(rr(0.05f, 0.4f, 0.95f, 0.88f, 0.08f)) }
    drawPath(front, Brush.verticalGradient(listOf(Color(0xFF7BB4FF), Color(0xFF2F6BF2), Color(0xFF2554D8)), startY = u(0.4f), endY = u(0.88f)))
    gloss(front, 0.4f, 0.88f, 0.4f)
    drawLine(Color.White.copy(alpha = 0.6f), Offset(u(0.12f), u(0.415f)), Offset(u(0.88f), u(0.415f)), strokeWidth = u(0.012f))
}

private fun DrawScope.globe() {
    shadow(0.93f, 0.62f)
    val c = Offset(u(0.5f), u(0.48f)); val r = u(0.38f)
    val sphere = Path().apply { addOval(Rect(c, r)) }
    drawCircle(Brush.radialGradient(listOf(Color(0xFF8CF0FF), Color(0xFF1E9BE6), Color(0xFF0B3E8F)), center = Offset(u(0.36f), u(0.32f)), radius = r * 1.5f), r, c)
    clipPath(sphere) {
        val line = Stroke(width = u(0.016f))
        val white = Color.White.copy(alpha = 0.38f)
        // Meridians and latitudes.
        listOf(0.42f, 0.78f).forEach { k -> drawOval(white, Offset(c.x - r * k, c.y - r), Size(2 * r * k, 2 * r), style = line) }
        drawLine(white, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = u(0.016f))
        listOf(-0.5f, 0f, 0.5f).forEach { k ->
            val y = c.y + r * k
            val half = r * kotlin.math.sqrt(1 - k * k)
            drawOval(white, Offset(c.x - half, y - r * 0.12f), Size(2 * half, r * 0.24f), style = line)
        }
    }
    // Light catching the glass.
    drawOval(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.7f), Color.Transparent), center = Offset(u(0.37f), u(0.27f)), radius = u(0.16f)),
        topLeft = Offset(u(0.2f), u(0.16f)), size = Size(u(0.34f), u(0.22f)))
    drawCircle(Color.White.copy(alpha = 0.28f), r, c, style = Stroke(u(0.012f)))
}

private fun DrawScope.television() {
    shadow(0.92f, 0.7f)
    // Stand.
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF9AA1AE), Color(0xFF4B505B))), Offset(u(0.45f), u(0.7f)), Size(u(0.1f), u(0.1f)))
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFC4C9D2), Color(0xFF5B606B))), Offset(u(0.3f), u(0.79f)), Size(u(0.4f), u(0.05f)), CornerRadius(u(0.025f)))
    // Body and screen.
    val body = Path().apply { addRoundRect(rr(0.07f, 0.17f, 0.93f, 0.72f, 0.07f)) }
    drawPath(body, Brush.verticalGradient(listOf(Color(0xFF5A606E), Color(0xFF1C1F26)), startY = u(0.17f), endY = u(0.72f)))
    val screen = Path().apply { addRoundRect(rr(0.11f, 0.21f, 0.89f, 0.68f, 0.045f)) }
    drawPath(screen, Brush.linearGradient(listOf(Color(0xFFB36BFF), Color(0xFF5B6CFF), Color(0xFF00C6FF)), start = Offset(u(0.11f), u(0.21f)), end = Offset(u(0.89f), u(0.68f))))
    clipPath(screen) {
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), center = Offset(u(0.32f), u(0.3f)), radius = u(0.3f)), u(0.3f), Offset(u(0.32f), u(0.3f)))
    }
    gloss(body, 0.17f, 0.72f, 0.18f)
}

private fun DrawScope.tiles() {
    shadow(0.92f, 0.78f)
    val colours = listOf(
        Color(0xFFFFB35C) to Color(0xFFF0582B), Color(0xFFFF7AC0) to Color(0xFFD9336F),
        Color(0xFF5FE39A) to Color(0xFF16A34A), Color(0xFF6AB0FF) to Color(0xFF2563EB),
    )
    colours.forEachIndexed { i, (top, bottom) ->
        val x = 0.12f + (i % 2) * 0.4f
        val y = 0.1f + (i / 2) * 0.4f
        val tile = Path().apply { addRoundRect(rr(x, y, x + 0.36f, y + 0.36f, 0.1f)) }
        drawPath(tile, Brush.verticalGradient(listOf(top, bottom), startY = u(y), endY = u(y + 0.36f)))
        gloss(tile, y, y + 0.36f, 0.45f)
    }
}
