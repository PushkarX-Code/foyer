package app.foyer.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import app.foyer.launcher.data.Profile
import app.foyer.launcher.data.Profiles
import app.foyer.launcher.data.Row
import app.foyer.launcher.data.Title
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.perf.DeviceProfile
import coil3.ImageLoader

/**
 * Home for a Kids profile: only the apps a parent allowed and kid-safe titles. No tabs,
 * Settings or app menus.
 */
@Composable
fun KidsHome(
    profile: Profile,
    apps: List<TvApp>,
    rows: List<Row>,
    minutesLeft: Int?,
    device: DeviceProfile,
    loader: ImageLoader?,
    onLaunchApp: (String) -> Unit,
    onOpenTitle: (Title) -> Unit,
    onSwitch: () -> Unit,
) {
    val (a, b, _) = Profiles.colours[profile.colour.mod(Profiles.colours.size)].let { (x, y, z) -> Triple(Color(x), Color(y), Color(z)) }
    val first = remember { FocusRequester() }
    LaunchedEffect(apps.isNotEmpty()) { if (apps.isNotEmpty()) first.requestFocusWhenReady() }
    androidx.compose.runtime.CompositionLocalProvider(LocalPlayful provides true) {
    Box(
        Modifier.fillMaxSize().background(Palette.Ink)
            .background(Brush.radialGradient(listOf(a.copy(alpha = 0.32f), Color.Transparent), center = Offset(220f, -80f), radius = 1000f))
            .background(Brush.radialGradient(listOf(b.copy(alpha = 0.18f), Color.Transparent), center = Offset(1800f, 120f), radius = 800f)),
    ) {
        Column(Modifier.fillMaxSize().arrive(150).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(start = 48.dp, end = 44.dp, top = 26.dp), verticalAlignment = Alignment.CenterVertically) {
                ProfileChipButton(ProfileChip(profile, onSwitch))
                Spacer(Modifier.width(14.dp))
                Text("Hi, ${profile.name}", fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
                Spacer(Modifier.weight(1f))
                if (minutesLeft != null) {
                    GlassBox(Modifier.height(34.dp)) {
                        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Moon, null, Modifier.size(13.dp), tint = Palette.Accent)
                            Spacer(Modifier.width(8.dp))
                            Text(Profiles.limitLabel(minutesLeft).takeIf { minutesLeft > 0 }?.let { "$it left" } ?: "Time's up",
                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                }
                GlassBox(Modifier.height(34.dp)) { Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { Clock() } }
            }
            Spacer(Modifier.height(34.dp))
            if (apps.isEmpty()) {
                Text("No apps yet. Ask a grown-up to add some.", Modifier.padding(start = 48.dp), fontSize = 14.sp, color = Palette.Dim)
            } else {
                Box(Modifier.arrive(120)) { RowTitle("Apps") }
                LazyRow(
                    contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 6.dp, bottom = 30.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(apps, key = { it.pkg }) { app ->
                        Box(Modifier.arrive(180 + 70 * apps.indexOf(app), rise = 24f)) {
                            AppTile(app, device, { onLaunchApp(app.pkg) }, if (app.pkg == apps.first().pkg) Modifier.focusRequester(first) else Modifier)
                        }
                    }
                }
            }
            if (loader != null) rows.forEach { row ->
                RowTitle(row.title)
                LazyRow(
                    contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 6.dp, bottom = 26.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(row.items, key = { "${it.type}${it.id}" }) { t -> TitleCard(t, device, loader, {}, { onOpenTitle(t) }) }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
    }
}
