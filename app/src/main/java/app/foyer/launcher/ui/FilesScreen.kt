package app.foyer.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.foyer.launcher.data.Entry
import app.foyer.launcher.data.Files
import app.foyer.launcher.data.Kind
import app.foyer.launcher.data.Volume
import coil3.ImageLoader
import coil3.compose.AsyncImage
import java.io.File
import java.text.DateFormat
import java.util.Date

/** What the Files screen shows. */
data class FilesState(
    val canRead: Boolean,
    val volumes: List<Volume>,
    val volume: Volume?,
    val dir: File?,
    val entries: List<Entry>,
    val message: String? = null,
)

interface FilesActions {
    fun back() {}
    fun allowAccess() {}
    fun openVolume(v: Volume) {}
    fun openEntry(e: Entry) {}
    fun up() {}
    fun delete(e: Entry) {}
}

fun kindIcon(k: Kind): ImageVector = when (k) {
    Kind.FOLDER -> Icons.Folder
    Kind.VIDEO -> Icons.FileVideo
    Kind.IMAGE -> Icons.FileImage
    Kind.AUDIO -> Icons.FileAudio
    Kind.APK -> Icons.Package
    Kind.OTHER -> Icons.FileIcon
}

@Composable
fun FilesContent(state: FilesState, actions: FilesActions, loader: ImageLoader?) {
    var viewing by remember { mutableStateOf<Entry?>(null) }
    var menu by remember { mutableStateOf<Entry?>(null) }
    val atRoot = state.dir == null || state.dir == state.volume?.root
    BackHandler(enabled = viewing == null && menu == null && !atRoot) { actions.up() }
    BackHandler(enabled = viewing != null) { viewing = null }
    BackHandler(enabled = menu != null) { menu = null }

    val first = remember { FocusRequester() }
    LaunchedEffect(state.dir, state.canRead) { first.requestFocusWhenReady() }

    Box(Modifier.fillMaxSize().background(Palette.Ink)) {
        Row(Modifier.fillMaxSize().padding(start = 44.dp, end = 44.dp, top = 40.dp)) {
            Column(Modifier.width(224.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ToolHeader("Files", actions::back)
                state.volumes.forEach { v ->
                    RailRow(
                        label = v.name,
                        sub = "${Files.size(v.free)} free",
                        icon = if (v.removable) Icons.UsbDrive else Icons.HardDrive,
                        selected = v == state.volume,
                        onClick = { actions.openVolume(v) },
                    )
                }
            }
            Spacer(Modifier.width(32.dp))
            Column(Modifier.fillMaxSize()) {
                val crumbs = state.dir?.let { d ->
                    val root = state.volume?.root
                    listOfNotNull(state.volume?.name) + (root?.let { d.relativeTo(it).path.split('/').filter { p -> p.isNotBlank() } } ?: emptyList())
                }.orEmpty()
                Text(crumbs.joinToString("  ›  ").ifBlank { "Files" }, Modifier.padding(start = 4.dp, top = 4.dp, bottom = 12.dp),
                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                when {
                    !state.canRead -> {
                        Text("Allow access to see what's on this TV and on USB drives.", Modifier.padding(start = 4.dp, bottom = 14.dp), fontSize = 12.sp, color = Palette.Dim)
                        Row { CardPill("Allow access", Icons.Lock, primary = true, onClick = actions::allowAccess, modifier = Modifier.focusRequester(first)) }
                        state.message?.let { Text(it, Modifier.padding(start = 4.dp, top = 12.dp), fontSize = 11.5.sp, color = Palette.Dim) }
                    }
                    state.entries.isEmpty() -> Text("This folder is empty.", Modifier.padding(start = 4.dp), fontSize = 12.sp, color = Palette.Dim)
                    else -> LazyColumn(
                        Modifier.fillMaxSize().background(Color(0xFF16171B), RoundedCornerShape(16.dp)),
                        contentPadding = PaddingValues(4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(state.entries, key = { it.file.path }) { e ->
                            FileRow(e, Modifier.then(if (e == state.entries.first()) Modifier.focusRequester(first) else Modifier),
                                onClick = { if (e.kind == Kind.IMAGE) viewing = e else actions.openEntry(e) },
                                onLongClick = { if (e.kind != Kind.FOLDER) menu = e })
                        }
                    }
                }
            }
        }
        viewing?.let { e ->
            val images = state.entries.filter { it.kind == Kind.IMAGE }
            ImageViewer(images, images.indexOf(e).coerceAtLeast(0), loader) { viewing = null }
        }
        menu?.let { e ->
            ActionMenu(e.name, listOf(
                MenuItem(Icons.Play, "Open") { menu = null; actions.openEntry(e) },
                MenuItem(Icons.Trash, "Delete", danger = true) { menu = null; actions.delete(e) },
            ))
        }
    }
}

@Composable
private fun FileRow(e: Entry, modifier: Modifier, onClick: () -> Unit, onLongClick: () -> Unit) {
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth().height(44.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent, contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(kindIcon(e.kind), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(12.dp))
            Text(e.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            val sub = if (e.kind == Kind.FOLDER) "${e.children} ${if (e.children == 1) "item" else "items"}"
            else "${Files.size(e.size)} · ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(e.modified))}"
            Text(sub, fontSize = 11.5.sp, color = LocalContentColor.current.copy(alpha = 0.6f))
            if (e.kind == Kind.FOLDER) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Chevron, contentDescription = null, modifier = Modifier.size(12.dp), tint = LocalContentColor.current.copy(alpha = 0.45f))
            }
        }
    }
}

/** Full-screen photos from the folder; left and right go through them. */
@Composable
private fun ImageViewer(images: List<Entry>, start: Int, loader: ImageLoader?, onClose: () -> Unit) {
    var index by remember { mutableStateOf(start) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocusWhenReady() }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { ev ->
                if (ev.nativeKeyEvent.action != android.view.KeyEvent.ACTION_DOWN) return@onKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    android.view.KeyEvent.KEYCODE_DPAD_LEFT -> { index = (index - 1 + images.size) % images.size; true }
                    android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> { index = (index + 1) % images.size; true }
                    android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER -> { onClose(); true }
                    else -> false
                }
            },
    ) {
        val e = images.getOrNull(index) ?: return@Box
        if (loader != null) AsyncImage(e.file, e.name, loader, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else AsyncImage(e.file, e.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        Text("${e.name}   ${index + 1} of ${images.size}", Modifier.align(Alignment.BottomStart).padding(28.dp), fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
    }
}

/* ---------- Pieces shared by the built-in tools ---------- */

/** Back button and title, as in Settings. */
@Composable
fun ToolHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(start = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassBox(Modifier.size(34.dp), CircleShape) { RoundIconButton(Icons.Back, "Back", onBack, size = 34.dp) }
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
    }
}

@Composable
fun RailRow(label: String, sub: String?, icon: ImageVector, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(if (sub != null) 48.dp else 36.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) Color.White.copy(alpha = 0.09f) else Color.Transparent,
            contentColor = if (selected) Color.White else Palette.Dim,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            StateIcon(icon, contentDescription = null, modifier = Modifier.size(15.dp), selected = selected)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(label, fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub != null) Text(sub, fontSize = 10.sp, color = LocalContentColor.current.copy(alpha = 0.6f), maxLines = 1)
            }
        }
    }
}

/** A rounded pill button, as on the screensaver card. */
@Composable
fun CardPill(label: String, icon: ImageVector?, primary: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, fill: Boolean = false) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(34.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = if (primary) 0.2f else 0.1f),
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
            disabledContainerColor = Color.White.copy(alpha = 0.05f),
            disabledContentColor = Color.White.copy(alpha = 0.35f),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
    ) {
        Row(
            Modifier.fillMaxHeight().then(if (fill) Modifier.fillMaxWidth() else Modifier).padding(start = if (icon != null) 14.dp else 18.dp, end = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                StateIcon(icon, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
