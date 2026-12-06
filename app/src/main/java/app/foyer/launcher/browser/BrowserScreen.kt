package app.foyer.launcher.browser

import android.view.KeyEvent
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.foyer.launcher.ui.Icons
import app.foyer.launcher.ui.Inter
import app.foyer.launcher.ui.Palette
import app.foyer.launcher.ui.requestFocusWhenReady

/** Sites on the start page. */
val QuickSites = listOf(
    "Google" to "https://www.google.com", "DuckDuckGo" to "https://duckduckgo.com", "Wikipedia" to "https://www.wikipedia.org",
    "BBC News" to "https://www.bbc.com/news", "Reddit" to "https://www.reddit.com", "IMDb" to "https://www.imdb.com",
)

@Composable
fun BrowserScreen(
    state: BrowserState,
    web: WebView?,
    cursorX: Float,
    cursorY: Float,
    onGo: (String) -> Unit,
    onVoice: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onHome: () -> Unit,
    onPrivate: () -> Unit,
    onClose: () -> Unit,
    onToolbarLeft: () -> Unit,
) {
    val address = remember { FocusRequester() }
    var editing by remember { mutableStateOf(false) }
    // While the pointer is on the page nothing here may take focus, so the D-pad reaches the pointer.
    val toolbar = !state.pointer || state.home
    LaunchedEffect(toolbar, state.home) { if (toolbar) address.requestFocusWhenReady() }

    Column(Modifier.fillMaxSize().background(Palette.Ink)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 14.dp)
                .focusProperties { canFocus = toolbar }
                .onPreviewKeyEvent { e ->
                    if (!state.home && !editing && e.nativeKeyEvent.action == KeyEvent.ACTION_DOWN && e.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                        onToolbarLeft(); true
                    } else false
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ToolButton(Icons.Back, "Back", onBack, toolbar)
            ToolButton(Icons.Chevron, "Forward", onForward, toolbar && state.canForward)
            ToolButton(Icons.Refresh, "Reload", onReload, toolbar && !state.home)
            AddressBar(state, editing, { editing = it }, onGo, Modifier.weight(1f).focusRequester(address), toolbar)
            ToolButton(Icons.Mic, "Search by voice", onVoice, toolbar)
            ToolButton(Icons.Lock, if (state.private) "Private mode is on" else "Private mode", onPrivate, toolbar, active = state.private)
            ToolButton(Icons.House, "Start page", onHome, toolbar)
            ToolButton(Icons.Close, "Close", onClose, toolbar)
        }
        if (state.progress < 1f && !state.home) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.08f))) {
                Box(Modifier.fillMaxWidth(state.progress).fillMaxHeight().background(Color.White))
            }
        }
        Box(Modifier.fillMaxSize()) {
            if (web != null) {
                AndroidView({ web }, Modifier.fillMaxSize().padding(horizontal = if (state.home) 0.dp else 0.dp))
            }
            if (state.home) StartPage(state, onGo)
            else if (state.pointer) {
                val d = LocalDensity.current
                Box(
                    Modifier.offset(with(d) { cursorX.toDp() } - 9.dp, with(d) { cursorY.toDp() } - 9.dp)
                        .size(18.dp).shadow(6.dp, CircleShape).background(Color.White, CircleShape)
                        .border(2.dp, Color(0xFF111111), CircleShape),
                )
            }
        }
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean, active: Boolean = false) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(34.dp),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (active) Palette.Accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
            contentColor = if (active) Palette.Accent else Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
            disabledContainerColor = Color.White.copy(alpha = 0.04f),
            disabledContentColor = Color.White.copy(alpha = 0.3f),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(15.dp)) }
    }
}

@Composable
private fun AddressBar(state: BrowserState, editing: Boolean, setEditing: (Boolean) -> Unit, onGo: (String) -> Unit, modifier: Modifier, enabled: Boolean) {
    val keyboard = LocalSoftwareKeyboardController.current
    var text by remember(editing) { mutableStateOf(if (editing) state.url else "") }
    val field = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    if (editing) {
        LaunchedEffect(Unit) { field.requestFocusWhenReady(); keyboard?.show() }
        Box(modifier.height(38.dp).background(Color.White, RoundedCornerShape(50)).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) Text("Search or type a web address", fontSize = 13.sp, color = Color(0x80111111))
            BasicTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                textStyle = TextStyle(fontFamily = Inter, fontSize = 13.sp, color = Color(0xFF111111)),
                cursorBrush = SolidColor(Color(0xFF111111)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { keyboard?.hide(); setEditing(false); onGo(text) }),
                modifier = Modifier.fillMaxWidth().focusRequester(field)
                    .onPreviewKeyEvent { e ->
                        if (e.nativeKeyEvent.action == KeyEvent.ACTION_UP && e.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK) { setEditing(false); true } else false
                    },
            )
        }
        return
    }
    Surface(
        onClick = { setEditing(true) },
        enabled = enabled,
        modifier = modifier.height(38.dp).onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.08f), contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
            disabledContainerColor = Color.White.copy(alpha = 0.08f), disabledContentColor = Color.White,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (state.home) Icons.Search else if (state.url.startsWith("https")) Icons.Lock else Icons.Globe, null, Modifier.size(13.dp))
            Spacer(Modifier.width(10.dp))
            val host = state.url.substringAfter("://").substringBefore('/').removePrefix("www.")
            Text(if (state.home) "Search or type a web address" else host.ifBlank { state.url }, fontSize = 13.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (!state.home && state.blocked > 0) {
                Text("${state.blocked} blocked", fontSize = 11.sp, color = if (focused) Color(0xFF555555) else Palette.Good)
            }
        }
    }
}

@Composable
private fun StartPage(state: BrowserState, onGo: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.Ink).padding(horizontal = 48.dp, vertical = 18.dp)) {
        Text(if (state.private) "Private browsing" else "Start", fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
        Spacer(Modifier.height(4.dp))
        Text(
            if (state.private) "No history, cookies or cache are kept. Ads and trackers are blocked."
            else "Ads and trackers are blocked on every page (${state.blocklistSize} servers). Use the arrows to move the pointer and OK to click.",
            fontSize = 12.sp, color = Palette.Dim,
        )
        Spacer(Modifier.height(20.dp))
        SiteRow(QuickSites, onGo)
        val recent = if (state.private) emptyList() else state.recent
        if (recent.isNotEmpty()) {
            Text("Recent", Modifier.padding(top = 22.dp, bottom = 10.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            SiteRow(recent.take(6).map { it.substringAfter("://").substringBefore('/').removePrefix("www.") to it }, onGo)
        }
    }
}

@Composable
private fun SiteRow(sites: List<Pair<String, String>>, onGo: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        sites.forEach { (name, url) ->
            Surface(
                onClick = { onGo(url) },
                modifier = Modifier.width(140.dp).height(80.dp),
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color(0xFF16171B), contentColor = Color.White,
                    focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
            ) {
                Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.size(26.dp).background(Color.White.copy(alpha = 0.1f), CircleShape), contentAlignment = Alignment.Center) {
                        Text(name.take(1).uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

