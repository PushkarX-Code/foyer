package app.foyer.launcher.ui

import androidx.compose.ui.graphics.Brush
import app.foyer.launcher.data.Profiles
import android.text.format.DateFormat
import android.view.KeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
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
import androidx.activity.compose.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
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
import app.foyer.launcher.data.AppRow
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.data.Builtins
import app.foyer.launcher.data.Files
import app.foyer.launcher.data.Volume
import app.foyer.launcher.system.SystemSettings.Net
import app.foyer.launcher.system.TvInput
import java.util.Date

/** Dims the screen behind a panel and keeps the remote's focus inside the panel. */
@Composable
internal fun Overlay(alignment: Alignment, scrim: Float = 0.5f, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim)), contentAlignment = alignment) {
        content()
    }
}

internal fun Modifier.trapFocus() = focusProperties { onExit = { cancelFocusChange() } }.focusGroup()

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
    fun bluetooth() {}
    fun screenOff() {}
}

@Composable
fun QuickPanel(model: QuickModel, actions: QuickActions) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocusWhenReady() }
    val ctx = LocalContext.current
    Overlay(Alignment.CenterEnd, scrim = 0.68f) {
        Column(
            Modifier.padding(12.dp).width(300.dp).fillMaxHeight()
                .background(PanelColor, PanelShape).border(1.dp, Palette.Stroke, PanelShape)
                .padding(16.dp)
                .trapFocus()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Quick settings", fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp, modifier = Modifier.weight(1f))
                GlassBox(Modifier.size(30.dp), androidx.compose.foundation.shape.CircleShape) {
                    RoundIconButton(Icons.Settings, "All settings", actions::froyerSettings, size = 30.dp)
                }
            }
            Spacer(Modifier.height(12.dp))

            val sleepValue = when {
                !model.sleepAvailable -> "Needs the Home button service"
                model.sleepEndsAt == 0L -> "Off"
                else -> {
                    val left = ((model.sleepEndsAt - model.now + 59_999) / 60_000).coerceAtLeast(1)
                    "Off in $left min"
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
                    Tile(Icons.Landscape, "Screensaver", "Start now", actions::screensaver),
                    Tile(Icons.Remote, "Bluetooth", "Remotes and devices", actions::bluetooth),
                    Tile(Icons.Power, "Screen off", "Standby now", actions::screenOff),
                ),
                first,
            )

            if (model.inputs.isNotEmpty()) {
                Text("Inputs", Modifier.padding(start = 2.dp, top = 14.dp, bottom = 8.dp), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Palette.Faint)
                Column(
                    Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp)).padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    model.inputs.forEach { i -> InputChip(i.label, { actions.input(i) }, Modifier.fillMaxWidth()) }
                }
            }
        }
    }
}

@Composable
private fun InputChip(label: String, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(11.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            StateIcon(Icons.Input, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.Chevron, contentDescription = null, modifier = Modifier.size(12.dp), tint = LocalContentColor.current.copy(alpha = 0.45f))
        }
    }
}

private class Tile(val icon: ImageVector, val title: String, val value: String, val onClick: () -> Unit, val active: Boolean = false)

@Composable
private fun TileGrid(tiles: List<Tile>, first: FocusRequester?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(2).forEachIndexed { r, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { c, t ->
                    QuickTile(t, Modifier.weight(1f).then(if (r == 0 && c == 0 && first != null) Modifier.focusRequester(first) else Modifier))
                }
            }
        }
    }
}

@Composable
private fun QuickTile(t: Tile, modifier: Modifier) {
    Surface(
        onClick = t.onClick,
        modifier = modifier.bouncyFocus(1.04f).height(64.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (t.active) Palette.Accent.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.07f),
            contentColor = if (t.active) Palette.Accent else Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.SpaceBetween) {
            StateIcon(t.icon, contentDescription = null, modifier = Modifier.size(15.dp))
            Column {
                Text(t.title, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                Text(t.value, fontSize = 9.5.sp, color = LocalContentColor.current.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        override fun screensaver() { vm.closeQuick(); vm.startScreensaver() }
        override fun input(input: TvInput) { vm.closeQuick(); vm.openInput(input) }
        override fun froyerSettings() { vm.closeQuick(); vm.openSettings(SettingsSection.HOME) }
        override fun bluetooth() = openFirst(sys.remotes)
        override fun screenOff() {
            vm.closeQuick()
            if (vm.sleepAvailable()) app.foyer.launcher.system.SleepTimer.sleepNow(ctx) else vm.openSettings(SettingsSection.HOME)
        }
    })
}

/* ---------------------------------------------------------------- App menu */

interface AppMenuActions {
    fun open() {}
    fun move() {}
    fun toggleRow(name: String) {}
    fun hide() {}
    fun info() {}
    fun uninstall() {}
    fun rename(name: String) {}
    fun tile(colour: Int?) {}
}

private enum class MenuPage { MAIN, ROWS, NAME, RENAME, TILE }

/**
 * Opened by holding OK on an app: the app lifts where it is and a short list of actions opens
 * beside it, like a phone's long-press menu. [anchor] is the tile's position on screen in pixels.
 */
@Composable
fun AppMenu(app: TvApp, anchor: Rect?, rows: List<AppRow>, canMove: Boolean, actions: AppMenuActions) {
    var page by remember { mutableStateOf(MenuPage.MAIN) }
    val first = remember { FocusRequester() }
    BackHandler(enabled = page != MenuPage.MAIN) { page = MenuPage.MAIN }

    val d = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f))) {
        // Inside the box: its content is composed during layout, after effects outside it run.
        LaunchedEffect(page) { first.requestFocusWhenReady() }
        val screenW = maxWidth
        val screenH = maxHeight
        val tileW = anchor?.let { with(d) { it.width.toDp() } } ?: 160.dp
        val tileH = anchor?.let { with(d) { it.height.toDp() } } ?: 90.dp
        val tileX = anchor?.let { with(d) { it.left.toDp() } } ?: (screenW - tileW - MenuWidth - 18.dp) / 2
        val tileY = anchor?.let { with(d) { it.top.toDp() } } ?: (screenH - tileH) / 2
        val menuW = if (page == MenuPage.NAME || page == MenuPage.RENAME || page == MenuPage.TILE) 260.dp else MenuWidth
        val right = tileX + tileW + 18.dp
        val menuX = if (right + menuW <= screenW - 24.dp) right else (tileX - 18.dp - menuW).coerceAtLeast(24.dp)

        // The app itself, lifted.
        val shape = RoundedCornerShape(10.dp)
        Box(
            Modifier.offset(tileX, tileY).size(tileW, tileH)
                .graphicsLayer { scaleX = 1.08f; scaleY = 1.08f }
                .shadow(24.dp, shape)
                .clip(shape)
                .background(Color(0xFF1A1C22))
                .border(2.dp, Color.White, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (Builtins.isBuiltin(app.pkg)) BuiltinBanner(app)
            else if (app.tile != null) ColourTile(app)
            else if (app.isBanner) Image(app.art, app.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Image(app.art, app.label, Modifier.size(36.dp))
        }

        // The menu beside it, centred on the app and kept on screen.
        Box(
            Modifier.fillMaxSize().layout { m, c ->
                val margin = 24.dp.roundToPx()
                val p = m.measure(Constraints(maxWidth = menuW.roundToPx(), maxHeight = c.maxHeight - 2 * margin))
                val centre = (tileY + tileH / 2).roundToPx()
                val y = (centre - p.height / 2).coerceIn(margin, (c.maxHeight - margin - p.height).coerceAtLeast(margin))
                layout(c.maxWidth, c.maxHeight) { p.place(menuX.roundToPx(), y) }
            },
        ) {
            Column(
                Modifier.width(menuW)
                    .shadow(30.dp, MenuShape)
                    .background(Color(0xFF1C1D22), MenuShape)
                    .border(1.dp, Palette.Stroke, MenuShape)
                    .padding(6.dp)
                    .trapFocus()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val f = Modifier.focusRequester(first)
                when (page) {
                    MenuPage.MAIN -> {
                        MenuButton(Icons.Play, "Open", actions::open, f)
                        if (canMove) MenuButton(Icons.Arrows, "Move", actions::move)
                        MenuButton(Icons.Rows, "Add to row", { page = MenuPage.ROWS }, chevron = true)
                        MenuButton(Icons.Eraser, "Rename", { page = MenuPage.RENAME }, chevron = true)
                        if (!Builtins.isBuiltin(app.pkg)) MenuButton(Icons.Landscape, "Tile", { page = MenuPage.TILE }, chevron = true)
                        MenuButton(Icons.EyeOff, "Hide", actions::hide)
                        if (!Builtins.isBuiltin(app.pkg)) {
                            MenuButton(Icons.Info, "App info", actions::info)
                            Box(Modifier.padding(horizontal = 10.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(Palette.Stroke))
                            MenuButton(Icons.Trash, "Uninstall", actions::uninstall, danger = true)
                        }
                    }
                    MenuPage.ROWS -> {
                        MenuButton(Icons.Back, "Back", { page = MenuPage.MAIN }, f)
                        Box(Modifier.padding(horizontal = 10.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(Palette.Stroke))
                        rows.forEach { r ->
                            MenuButton(Icons.Rows, r.name, { actions.toggleRow(r.name) }, checked = app.pkg in r.pkgs)
                        }
                        MenuButton(Icons.Plus, "New row", { page = MenuPage.NAME })
                    }
                    MenuPage.RENAME -> NewRowField(first, placeholder = "Name", button = "Save", initial = app.label) { name -> actions.rename(name) }
                    MenuPage.TILE -> {
                        MenuButton(Icons.Back, "Back", { page = MenuPage.MAIN }, f)
                        Box(Modifier.padding(horizontal = 10.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(Palette.Stroke))
                        MenuButton(Icons.Landscape, "Own icon", { actions.tile(null) }, checked = app.tile == null)
                        TileSwatches(app.tile) { actions.tile(it) }
                    }
                    MenuPage.NAME -> NewRowField(first) { name ->
                        if (name.isNotBlank()) actions.toggleRow(name.trim())
                        page = MenuPage.ROWS
                    }
                }
            }
        }
    }
}

private val MenuWidth = 208.dp
internal val MenuShape = RoundedCornerShape(18.dp)

@Composable
internal fun MenuButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    checked: Boolean = false,
    chevron: Boolean = false,
) {
    val red = Color(0xFFFF6B61)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(38.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = if (danger) red else Color.White,
            focusedContainerColor = if (danger) red else Color.White,
            focusedContentColor = if (danger) Color.White else Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            StateIcon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (checked) Icon(Icons.Check, contentDescription = "In this row", modifier = Modifier.size(15.dp))
            if (chevron) Icon(Icons.Chevron, contentDescription = null, modifier = Modifier.size(13.dp), tint = LocalContentColor.current.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun NewRowField(field: FocusRequester, placeholder: String = "Row name", button: String = "Create row", initial: String = "", onDone: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { keyboard?.show() }
    Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.fillMaxWidth().height(38.dp)
                .background(if (focused) Color.White else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val color = if (focused) Color(0xFF111111) else Color.White
            if (name.isEmpty()) Text(placeholder, fontSize = 13.sp, color = color.copy(alpha = 0.5f))
            BasicTextField(
                value = name,
                onValueChange = { name = it.take(24) },
                singleLine = true,
                textStyle = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = color),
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
        MenuButton(Icons.Check, button, { keyboard?.hide(); onDone(name) })
    }
}

class MenuItem(val icon: ImageVector, val label: String, val danger: Boolean = false, val onClick: () -> Unit)

/** A short centred list of actions with a title, for files and other items. */
@Composable
fun ActionMenu(title: String, items: List<MenuItem>) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocusWhenReady() }
    Overlay(Alignment.Center, scrim = 0.62f) {
        Column(
            Modifier.width(260.dp).shadow(30.dp, MenuShape).background(Color(0xFF1C1D22), MenuShape)
                .border(1.dp, Palette.Stroke, MenuShape).padding(6.dp).trapFocus(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold, color = Palette.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            items.forEachIndexed { i, it ->
                MenuButton(it.icon, it.label, it.onClick, if (i == 0) Modifier.focusRequester(first) else Modifier, danger = it.danger)
            }
        }
    }
}

/**
 * A USB drive was connected while Froyer is on screen: a card slides in at the bottom right, as
 * notifications do on Apple TV, and slides away on its own after a few seconds.
 */
@Composable
fun UsbPopup(volume: Volume, onOpen: () -> Unit, onDismiss: () -> Unit, animate: Boolean = true) {
    val first = remember { FocusRequester() }
    val shown = remember { androidx.compose.animation.core.MutableTransitionState(!animate) }.apply { targetState = true }
    LaunchedEffect(Unit) { first.requestFocusWhenReady() }
    LaunchedEffect(volume) { kotlinx.coroutines.delay(12_000); onDismiss() }
    Box(Modifier.fillMaxSize().padding(end = 28.dp, bottom = 28.dp), contentAlignment = Alignment.BottomEnd) {
        androidx.compose.animation.AnimatedVisibility(
            visibleState = shown,
            enter = androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(380)) { it + 60 } +
                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(380)),
        ) {
            Column(
                Modifier.width(330.dp).shadow(28.dp, RoundedCornerShape(20.dp))
                    .background(Color(0xFF1C1D22), RoundedCornerShape(20.dp))
                    .border(1.dp, Palette.Stroke, RoundedCornerShape(20.dp))
                    .padding(14.dp).trapFocus(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.UsbDrive, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(volume.name, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Connected · ${Files.size(volume.free)} free", fontSize = 11.sp, color = Palette.Dim)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardPill("Open", null, primary = true, onClick = onOpen, modifier = Modifier.weight(1f).focusRequester(first), fill = true)
                    CardPill("Dismiss", null, primary = false, onClick = onDismiss, modifier = Modifier.weight(1f), fill = true)
                }
            }
        }
    }
}

/** Shown at the bottom of the screen while an app is being moved. */
@Composable
fun MoveHint() {
    Box(Modifier.fillMaxSize().padding(bottom = 28.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.background(Color(0xF01C1D22), RoundedCornerShape(50)).border(1.dp, Palette.Stroke, RoundedCornerShape(50))
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Arrows, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
            Text("Move", fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(16.dp))
            Box(Modifier.background(Color.White, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp)) {
                Text("OK", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111111))
            }
            Spacer(Modifier.width(8.dp))
            Text("Done", fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(8.dp))
        }
    }
}


/** Colour tiles to pick from for an app, two rows of four. */
@Composable
private fun TileSwatches(selected: Int?, onPick: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Profiles.colours.indices.chunked(4).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                line.forEach { i ->
                    val (a, b, _) = Profiles.colours[i]
                    Surface(
                        onClick = { onPick(i) },
                        modifier = Modifier.size(46.dp, 28.dp),
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.12f),
                        border = ClickableSurfaceDefaults.border(
                            border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(2.dp, if (selected == i) Color.White else Color.Transparent), shape = RoundedCornerShape(8.dp)),
                            focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(2.dp, Color.White), shape = RoundedCornerShape(8.dp)),
                        ),
                    ) { Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(a), Color(b))))) }
                }
            }
        }
    }
}
