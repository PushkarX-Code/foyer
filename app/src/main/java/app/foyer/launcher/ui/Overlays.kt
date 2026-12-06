package app.foyer.launcher.ui

import android.text.format.DateFormat
import android.view.KeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.foyer.launcher.data.AppRow
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.system.SystemSettings.Net
import app.foyer.launcher.system.TvInput
import java.util.Date

/** Dims the screen behind a panel and keeps the remote's focus inside the panel. */
@Composable
private fun Overlay(alignment: Alignment, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)), contentAlignment = alignment) {
        content()
    }
}

private fun Modifier.trapFocus() = focusProperties { onExit = { cancelFocusChange() } }.focusGroup()

private val PanelColor = Color(0xFF121317)
private val PanelShape = RoundedCornerShape(22.dp)

/* ---------------------------------------------------------------- Quick settings */

data class QuickModel(
    val network: Net,
    val castName: String,
    val inputs: List<TvInput>,
    /** Wall-clock time the sleep timer ends, or 0. */
    val sleepEndsAt: Long,
    val sleepAvailable: Boolean,
    val now: Long = System.currentTimeMillis(),
)

interface QuickActions {
    fun picture() {}
    fun sound() {}
    fun network() {}
    fun sleep() {}
    fun cast() {}
    fun screensaver() {}
    fun input(input: TvInput) {}
    fun froyerSettings() {}
}

@Composable
fun QuickPanel(model: QuickModel, actions: QuickActions) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocusWhenReady() }
    val ctx = LocalContext.current
    Overlay(Alignment.CenterEnd) {
        Column(
            Modifier.padding(18.dp).width(352.dp).fillMaxHeight()
                .background(PanelColor, PanelShape).border(1.dp, Palette.Stroke, PanelShape)
                .padding(20.dp)
                .trapFocus()
                .verticalScroll(rememberScrollState()),
        ) {
            Text("Quick settings", fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
            Spacer(Modifier.height(14.dp))

            val sleepValue = when {
                !model.sleepAvailable -> "Needs the Home button service"
                model.sleepEndsAt == 0L -> "Off"
                else -> {
                    val left = ((model.sleepEndsAt - model.now + 59_999) / 60_000).coerceAtLeast(1)
                    "Off at ${DateFormat.getTimeFormat(ctx).format(Date(model.sleepEndsAt))} · $left min"
                }
            }
            val net = when (model.network) {
                Net.WIFI -> "Connected"
                Net.ETHERNET -> "Ethernet"
                Net.OFFLINE -> "Not connected"
            }
            TileGrid(
                listOf(
                    Tile(Icons.Picture, "Picture", "Mode and brightness", actions::picture),
                    Tile(Icons.Sound, "Sound", "Mode and speakers", actions::sound),
                    Tile(Icons.Wifi, if (model.network == Net.ETHERNET) "Network" else "Wi-Fi", net, actions::network),
                    Tile(Icons.Moon, "Sleep timer", sleepValue, actions::sleep, active = model.sleepEndsAt != 0L),
                    Tile(Icons.Cast, "Cast", model.castName, actions::cast),
                    Tile(Icons.Landscape, "Screensaver", "Style and timing", actions::screensaver),
                ),
                first,
            )
            Spacer(Modifier.height(10.dp))
            Note("To cast, press Cast in YouTube, Netflix or any app on your phone and choose ${model.castName}.", Modifier.padding(horizontal = 0.dp))

            if (model.inputs.isNotEmpty()) {
                SectionLabel("Inputs")
                model.inputs.forEach { i -> SettingRow(i.label, { actions.input(i) }) }
            }
            Spacer(Modifier.height(10.dp))
            SettingRow("Froyer settings", actions::froyerSettings)
        }
    }
}

private class Tile(val icon: ImageVector, val title: String, val value: String, val onClick: () -> Unit, val active: Boolean = false)

@Composable
private fun TileGrid(tiles: List<Tile>, first: FocusRequester) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEachIndexed { r, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEachIndexed { c, t ->
                    QuickTile(t, Modifier.weight(1f).then(if (r == 0 && c == 0) Modifier.focusRequester(first) else Modifier))
                }
            }
        }
    }
}

@Composable
private fun QuickTile(t: Tile, modifier: Modifier) {
    Surface(
        onClick = t.onClick,
        modifier = modifier.height(78.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(16.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (t.active) Palette.Accent.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.07f),
            contentColor = if (t.active) Palette.Accent else Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(t.icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Column {
                Text(t.title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Text(t.value, fontSize = 10.5.sp, color = LocalContentColor.current.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Quick settings bound to the view model. */
@Composable
fun QuickSettings(vm: app.foyer.launcher.HomeViewModel) {
    val ctx = LocalContext.current
    val sys = app.foyer.launcher.system.SystemSettings
    // Refresh the minutes left while the panel is open.
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vm.sleepEndsAt) {
        while (true) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(15_000) }
    }
    val model = QuickModel(
        network = remember { sys.network(ctx) },
        castName = remember { sys.castName(ctx) },
        inputs = vm.inputs,
        sleepEndsAt = vm.sleepEndsAt,
        sleepAvailable = vm.sleepAvailable(),
        now = now,
    )
    fun openFirst(links: List<app.foyer.launcher.system.SystemLink>) {
        sys.available(ctx, links).firstOrNull()?.let { sys.open(ctx, it); vm.closeQuick() }
    }
    QuickPanel(model, object : QuickActions {
        override fun picture() = openFirst(sys.display.filter { it.title == "Display and picture" })
        override fun sound() = openFirst(sys.display.filter { it.title == "Sound" })
        override fun network() = openFirst(sys.network)
        override fun sleep() {
            if (vm.sleepAvailable()) vm.cycleSleep()
            else { vm.closeQuick(); vm.openSettings(SettingsSection.HOME) }
        }
        override fun cast() = openFirst(sys.cast)
        override fun screensaver() = openFirst(sys.display.filter { it.title == "Screensaver" })
        override fun input(input: TvInput) { vm.closeQuick(); vm.openInput(input) }
        override fun froyerSettings() { vm.closeQuick(); vm.openSettings(SettingsSection.HOME) }
    })
}

/* ---------------------------------------------------------------- App menu */

interface AppMenuActions {
    fun move() {}
    fun toFront() {}
    fun toggleRow(name: String) {}
    fun hide() {}
    fun info() {}
    fun uninstall() {}
}

/** Opened by holding OK on an app. [canMove] is false where the order can't change (recent apps, rows). */
@Composable
fun AppMenu(app: TvApp, rows: List<AppRow>, canMove: Boolean, actions: AppMenuActions) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocusWhenReady() }
    var naming by remember { mutableStateOf(false) }
    Overlay(Alignment.Center) {
        Column(
            Modifier.width(460.dp).heightIn(max = 500.dp)
                .background(PanelColor, PanelShape).border(1.dp, Palette.Stroke, PanelShape)
                .padding(18.dp)
                .trapFocus()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)) {
                Box(Modifier.size(width = 96.dp, height = 54.dp).background(Color(0xFF1A1C22), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                    if (app.isBanner) Image(app.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Image(app.art, null, Modifier.size(30.dp))
                }
                Spacer(Modifier.width(14.dp))
                Text(app.label, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val firstMod = Modifier.focusRequester(first)
            if (canMove) {
                SettingRow("Move", actions::move, firstMod, subtitle = "Then use left and right to place it, and press OK.")
                SettingRow("Move to the front", actions::toFront)
            }
            SectionLabel("Rows on Home")
            rows.forEachIndexed { i, r ->
                OptionRow(r.name, app.pkg in r.pkgs, { actions.toggleRow(r.name) }, modifier = if (!canMove && i == 0) firstMod else Modifier)
            }
            if (naming) {
                NewRowField(onDone = { name -> naming = false; if (name.isNotBlank()) actions.toggleRow(name.trim()) })
            } else {
                SettingRow("New row with this app", { naming = true },
                    modifier = if (!canMove && rows.isEmpty()) firstMod else Modifier,
                    subtitle = "Name it, for example Kids, Music or Sport.")
            }
            SectionLabel("App")
            SettingRow("Hide from Home", actions::hide, subtitle = "It stays installed. Show it again in Settings, Apps.")
            SettingRow("App info", actions::info, subtitle = "Storage, permissions and force stop.")
            SettingRow("Uninstall", actions::uninstall)
        }
    }
}

@Composable
private fun NewRowField(onDone: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val field = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { field.requestFocusWhenReady(); keyboard?.show() }
    Row(Modifier.padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.weight(1f).height(40.dp)
                .background(if (focused) Color.White else Color.White.copy(alpha = 0.08f), RoundedCornerShape(50))
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val color = if (focused) Color(0xFF111111) else Color.White
            if (name.isEmpty()) Text("Row name", fontSize = 13.sp, color = color.copy(alpha = 0.5f))
            BasicTextField(
                value = name,
                onValueChange = { name = it.take(24) },
                singleLine = true,
                textStyle = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = color),
                cursorBrush = SolidColor(color),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { keyboard?.hide(); onDone(name) }),
                modifier = Modifier.fillMaxWidth().focusRequester(field)
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { e ->
                        if (e.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                            e.nativeKeyEvent.keyCode in setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)
                        ) { keyboard?.show(); true } else false
                    },
            )
        }
        Spacer(Modifier.width(10.dp))
        ActionButton("Add", { keyboard?.hide(); onDone(name) })
    }
}
