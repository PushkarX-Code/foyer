package app.foyer.launcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.LocalTextStyle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import app.foyer.launcher.R
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

object Palette {
    val Ink = Color(0xFF08090C)
    val Text = Color.White
    val Dim = Color.White.copy(alpha = 0.72f)
    val Faint = Color.White.copy(alpha = 0.5f)
    /** Pre-tinted fill used instead of live blur: looks the same at TV distance, costs nothing. */
    val Glass = Color(0xB8151619)
    val GlassFocused = Color(0x40FFFFFF)
    val Stroke = Color(0x26FFFFFF)
    val Accent = Color(0xFFF2C27A)
    val Good = Color(0xFF8FD6A0)
}

object Icons {
    private fun stroke(name: String, vararg paths: String): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        paths.forEach {
            b.addPath(
                pathData = PathParser().parsePathString(it).toNodes(),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Search = stroke("search", "M11 4a7 7 0 1 1 0 14a7 7 0 0 1 0-14z", "M20 20l-4-4")
    val Settings = stroke(
        "settings",
        "M4 7h9", "M17 7h3", "M15 5v4",
        "M4 17h3", "M11 17h9", "M9 15v4",
    )
    val Play: ImageVector = ImageVector.Builder("play", 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = PathParser().parsePathString("M7 4.5v15l12.5-7.5z").toNodes(),
        fill = SolidColor(Color.White),
    ).build()
    val Plus = stroke("plus", "M12 5v14", "M5 12h14")
    val Mic = stroke("mic", "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z", "M5 11a7 7 0 0 0 14 0", "M12 18v3")
    val Check = stroke("check", "M5 12.5l4.5 4.5L19 7")
    val Download = stroke("download", "M12 4v11", "M7 10l5 5 5-5", "M5 20h14")
    val Quick = stroke("quick", "M5 4h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
        "M15 4h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
        "M5 14h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1z",
        "M15 14h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1z")
    val Input = stroke("input", "M4 8h16v5l-2.5 3h-11L4 13z", "M9 11.5h6")
    val Moon = stroke("moon", "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z")
    val Cast = stroke("cast", "M3 7V6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-5",
        "M3 11a9 9 0 0 1 9 9", "M3 15a5 5 0 0 1 5 5", "M3 19.5h0.01")
    val Wifi = stroke("wifi", "M2.5 9a14 14 0 0 1 19 0", "M5.5 12.5a9.5 9.5 0 0 1 13 0", "M8.8 16a5 5 0 0 1 6.4 0", "M12 19.5h0.01")
    val Picture = stroke("picture", "M12 8a4 4 0 1 1 0 8a4 4 0 0 1 0-8z", "M12 2.5v2", "M12 19.5v2", "M2.5 12h2", "M19.5 12h2",
        "M5.3 5.3l1.4 1.4", "M17.3 17.3l1.4 1.4", "M5.3 18.7l1.4-1.4", "M17.3 6.7l1.4-1.4")
    val Sound = stroke("sound", "M4 9.5h3.5L12 5.5v13l-4.5-4H4z", "M15.5 9a4 4 0 0 1 0 6", "M18 6.5a7.5 7.5 0 0 1 0 11")
    val Landscape = stroke("landscape", "M5 5h14a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z", "M4 16l5-5 4 4 2.5-2.5L20 17")
    val Arrows = stroke("arrows", "M8 7l-5 5 5 5", "M16 7l5 5-5 5")
    val Rows = stroke("rows", "M4 6h16", "M4 12h16", "M4 18h10")
    val EyeOff = stroke("eyeoff", "M3 3l18 18", "M10.6 6.1A10 10 0 0 1 12 6c5 0 8.5 4.5 9.5 6a17 17 0 0 1-2.6 3.2",
        "M6.6 6.6A16 16 0 0 0 2.5 12c1 1.5 4.5 6 9.5 6a9.5 9.5 0 0 0 5.4-1.6", "M9.9 9.9a3 3 0 0 0 4.2 4.2")
    val Info = stroke("info", "M12 3a9 9 0 1 1 0 18a9 9 0 0 1 0-18z", "M12 11v5", "M12 8h0.01")
    val Trash = stroke("trash", "M4 7h16", "M9 7V4.5h6V7", "M6.5 7l1 13h9l1-13")
    val Back = stroke("back", "M15 5l-7 7 7 7")
    val Chevron = stroke("chevron", "M9 5l7 7-7 7")
    val House = stroke("house", "M4 11l8-7 8 7", "M6 9.5V20h12V9.5", "M10 20v-5h4v5")
    val Power = stroke("power", "M12 3v8", "M7.5 6a7.5 7.5 0 1 0 9 0")
    val Film = stroke("film", "M5 4h14a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z", "M8 4v16", "M16 4v16", "M4 12h16")
    val Remote = stroke("remote", "M9 3h6a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M12 7.5a1.5 1.5 0 1 1 0 3a1.5 1.5 0 0 1 0-3z", "M10.5 15h3", "M10.5 18h3")
    val Bolt = stroke("bolt", "M13 3L5 13.5h6L10 21l8-10.5h-6z")
    val Shield = stroke("shield", "M12 3l7 3v5.5c0 4.5-3 8-7 9.5c-4-1.5-7-5-7-9.5V6z")
}

/** Inter, bundled (Latin subset) so every TV renders the same type regardless of its system font. */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

@Composable
fun FroyerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(background = Palette.Ink, surface = Palette.Ink)) {
        CompositionLocalProvider(
            LocalContentColor provides Color.White,
            // Material's TV text styles add wide letter spacing meant for Roboto; Inter
            // is designed to sit tight.
            LocalTextStyle provides TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, letterSpacing = 0.sp),
        ) { content() }
    }
}
