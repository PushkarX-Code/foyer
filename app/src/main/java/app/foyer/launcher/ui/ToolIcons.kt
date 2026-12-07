package app.foyer.launcher.ui

import app.foyer.launcher.data.Profiles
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
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.foyer.launcher.data.Builtins
import app.foyer.launcher.data.TvApp

/**
 * Froyer's own tools as flat 2D illustrations: layered shapes in a few tones, no gloss or
 * shadows, on a calm two-tone background, with the name on the tile. Drawn in code, so always
 * sharp and free of image memory.
 */
/** The look of the tool tiles. */
enum class ToolStyle { ILLUSTRATION, WORDMARK, GEOMETRIC, AURORA }

var toolStyle = ToolStyle.AURORA

@Composable
fun BuiltinBanner(app: TvApp, style: ToolStyle = toolStyle) {
    when (style) {
        ToolStyle.WORDMARK -> { WordmarkTile(app); return }
        ToolStyle.GEOMETRIC -> { GeometricTile(app); return }
        ToolStyle.AURORA -> { AuroraTile(app); return }
        ToolStyle.ILLUSTRATION -> Unit
    }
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


/* ---------- Concept A: wordmarks, like Apple TV's "movies" and "tv shows" tiles ---------- */

@Composable
private fun WordmarkTile(app: TvApp) {
    data class W(val word: String, val bg: Color, val ink: Color, val dot: Color)
    val w = when (app.pkg) {
        Builtins.FILES -> W("files", Color(0xFF0A84FF), Color.White, Color(0xFFFFD60A))
        Builtins.BROWSER -> W("web", Color(0xFFF5F5F7), Color(0xFF1C1C1E), Color(0xFF0A84FF))
        Builtins.INFO -> W("info", Color(0xFF1C1C1E), Color.White, Color(0xFF30D158))
        else -> W("apps", Color(0xFFFF375F), Color.White, Color(0xFF1C1C1E))
    }
    Box(Modifier.fillMaxSize().background(w.bg), contentAlignment = Alignment.Center) {
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append(w.word)
                pushStyle(androidx.compose.ui.text.SpanStyle(color = w.dot)); append("."); pop()
            },
            fontSize = 34.sp, fontWeight = FontWeight.Bold, color = w.ink, letterSpacing = (-1.5).sp,
        )
    }
}

/* ---------- Concept B: abstract geometry, no literal objects ---------- */

@Composable
private fun GeometricTile(app: TvApp) {
    val bg = when (app.pkg) {
        Builtins.FILES -> Color(0xFFF2EADF)
        Builtins.BROWSER -> Color(0xFF0E7C7B)
        Builtins.INFO -> Color(0xFF1B1B2F)
        else -> Color(0xFFFFC145)
    }
    val ink = if (app.pkg == Builtins.FILES || app.pkg == Builtins.MANAGER) Color(0xFF1C1C1E) else Color.White
    Box(Modifier.fillMaxSize().background(bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            when (app.pkg) {
                Builtins.FILES -> {
                    // Stacked sheets, offset like a fanned pile.
                    drawRoundRect(Color(0xFFE85D3F), Offset(w * 0.52f, h * 0.18f), Size(w * 0.3f, h * 0.48f), CornerRadius(h * 0.06f))
                    drawRoundRect(Color(0xFF2D5BFF), Offset(w * 0.6f, h * 0.26f), Size(w * 0.3f, h * 0.48f), CornerRadius(h * 0.06f))
                    drawRoundRect(Color(0xFF1C1C1E), Offset(w * 0.68f, h * 0.34f), Size(w * 0.3f, h * 0.48f), CornerRadius(h * 0.06f))
                }
                Builtins.BROWSER -> {
                    // Half circles and a path: going somewhere.
                    drawCircle(Color(0xFFF4D35E), h * 0.36f, Offset(w * 0.78f, h * 0.42f))
                    drawArc(Color(0xFF0B3C49), 180f, 180f, true, Offset(w * 0.52f, h * 0.42f), Size(h * 0.6f, h * 0.6f))
                    drawLine(Color.White, Offset(w * 0.5f, h * 0.72f), Offset(w * 0.98f, h * 0.72f), strokeWidth = h * 0.03f)
                }
                Builtins.INFO -> {
                    // Concentric arcs: a signal.
                    listOf(0.62f to Color(0xFF5E5CE6), 0.44f to Color(0xFFBF5AF2), 0.26f to Color(0xFFFF6482)).forEach { (r, c) ->
                        drawArc(c, 180f, 90f, true, Offset(w * 0.98f - h * r, h * 0.98f - h * r), Size(h * r * 2, h * r * 2))
                    }
                }
                else -> {
                    // A grid of dots with one picked out.
                    for (row in 0 until 3) for (col in 0 until 4) {
                        val picked = row == 1 && col == 2
                        drawCircle(if (picked) Color(0xFFD7263D) else Color(0xFF1C1C1E), h * (if (picked) 0.085f else 0.06f),
                            Offset(w * (0.56f + col * 0.12f), h * (0.24f + row * 0.22f)))
                    }
                }
            }
        }
        Text(app.label, Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 12.dp),
            fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ink, letterSpacing = (-0.3).sp)
    }
}

/* ---------- Concept C: soft colour fields with the name large ---------- */

@Composable
private fun AuroraTile(app: TvApp) {
    val (a, b, c) = when (app.pkg) {
        Builtins.FILES -> Triple(Color(0xFF3A7BFF), Color(0xFF00C2FF), Color(0xFF0B1E4A))
        Builtins.BROWSER -> Triple(Color(0xFF00D4A0), Color(0xFF3A7BFF), Color(0xFF062A33))
        Builtins.INFO -> Triple(Color(0xFFFF7A59), Color(0xFFB15CFF), Color(0xFF231233))
        else -> Triple(Color(0xFFFF4FA3), Color(0xFFFFB13B), Color(0xFF331126))
    }
    val icon = when (app.pkg) {
        Builtins.FILES -> Icons.Folder
        Builtins.BROWSER -> Icons.Globe
        Builtins.INFO -> Icons.Tv
        else -> Icons.Grid
    }
    Box(
        Modifier.fillMaxSize().background(c)
            .background(Brush.radialGradient(listOf(a, Color.Transparent), center = Offset(60f, 40f), radius = 380f))
            .background(Brush.radialGradient(listOf(b.copy(alpha = 0.85f), Color.Transparent), center = Offset(380f, 260f), radius = 320f)),
    ) {
        androidx.tv.material3.Icon(Icons.filled(icon), null, Modifier.align(Alignment.TopEnd).padding(12.dp).size(18.dp), tint = Color.White.copy(alpha = 0.9f))
        Text(app.label, Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 11.dp),
            fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White, letterSpacing = (-0.5).sp, lineHeight = 20.sp)
    }
}


/** An app shown as a Froyer colour tile with its name, and its own small icon in the corner. */
@Composable
fun ColourTile(app: TvApp) {
    val (a, b, c) = Profiles.colours[(app.tile ?: 0).mod(Profiles.colours.size)]
        .let { (x, y, z) -> Triple(Color(x), Color(y), Color(z)) }
    Box(
        Modifier.fillMaxSize().background(c)
            .background(Brush.radialGradient(listOf(a, Color.Transparent), center = Offset(60f, 40f), radius = 380f))
            .background(Brush.radialGradient(listOf(b.copy(alpha = 0.85f), Color.Transparent), center = Offset(380f, 260f), radius = 320f)),
    ) {
        // The app's real icon in the corner: its launcher icon, or its own art when that is already square.
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val icon = androidx.compose.runtime.remember(app.pkg) {
            runCatching { ctx.packageManager.getApplicationIcon(app.pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        } ?: app.art.takeIf { !app.isBanner }
        if (icon != null) androidx.compose.foundation.Image(icon, null,
            Modifier.align(Alignment.TopEnd).padding(10.dp).size(28.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(7.dp)))
        Text(app.label, Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 10.dp, bottom = 11.dp),
            fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White, letterSpacing = (-0.5).sp, lineHeight = 20.sp, maxLines = 2)
    }
}
