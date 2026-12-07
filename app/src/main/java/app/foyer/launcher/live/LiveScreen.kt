package app.foyer.launcher.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import app.foyer.launcher.ui.Text
import app.foyer.launcher.Screen
import app.foyer.launcher.perf.DeviceProfile
import app.foyer.launcher.ui.AllTabs
import app.foyer.launcher.ui.Palette
import app.foyer.launcher.ui.RowTitle
import app.foyer.launcher.ui.TopBar
import app.foyer.launcher.ui.bouncyFocus
import app.foyer.launcher.ui.requestFocusWhenReady
import coil3.ImageLoader
import coil3.compose.AsyncImage

enum class LiveState { LOADING, READY, EMPTY }

@Composable
fun LiveContent(
    rows: List<Pair<String, List<Channel>>>,
    state: LiveState,
    profile: DeviceProfile,
    loader: ImageLoader?,
    onNavigate: (Screen) -> Unit,
    onSearch: () -> Unit,
    onPlay: (List<Channel>, Int) -> Unit,
    tabs: List<Screen> = AllTabs,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(rows.isNotEmpty()) { if (rows.isNotEmpty()) first.requestFocusWhenReady() }
    Column(Modifier.fillMaxSize().background(Palette.Ink).verticalScroll(rememberScrollState())) {
        TopBar(Screen.LIVE, onNavigate = onNavigate, onSearch = onSearch, tabs = tabs)
        Spacer(Modifier.height(24.dp))
        when (state) {
            LiveState.LOADING -> Text("Loading channels…", Modifier.padding(start = 48.dp), fontSize = 13.sp, color = Palette.Dim)
            LiveState.EMPTY -> Text("No channels found. Add a playlist link in Settings, Movies and shows.", Modifier.padding(start = 48.dp), fontSize = 13.sp, color = Palette.Dim)
            LiveState.READY -> rows.forEachIndexed { r, (name, channels) ->
                RowTitle(name)
                LazyRow(
                    contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 6.dp, bottom = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(channels, key = { _, c -> name + c.url }) { i, c ->
                        ChannelTile(c, profile, loader, { onPlay(channels, i) }, if (r == 0 && i == 0) Modifier.focusRequester(first) else Modifier)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ChannelTile(c: Channel, profile: DeviceProfile, loader: ImageLoader?, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.bouncyFocus(profile.focusScale).size(width = 160.dp, height = 90.dp),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color(0xFF1A1C22), focusedContainerColor = Color(0xFF262A33)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(2.dp, Color.White), shape = shape),
        ),
    ) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF23262E), Color(0xFF15171C)))))
        if (c.logo != null && loader != null) {
            AsyncImage(c.logo, c.name, loader, Modifier.align(Alignment.Center).padding(start = 26.dp, end = 26.dp, top = 14.dp, bottom = 30.dp).fillMaxSize())
        } else {
            Text(c.name.take(2).uppercase(), Modifier.align(Alignment.Center).padding(bottom = 14.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.7f))
        }
        Text(c.name, Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp, bottom = 7.dp), fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
