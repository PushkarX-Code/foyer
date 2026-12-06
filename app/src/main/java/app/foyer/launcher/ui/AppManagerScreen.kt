package app.foyer.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.foyer.launcher.data.Files
import app.foyer.launcher.data.GroupState
import app.foyer.launcher.data.InstalledApp

enum class ManagerSection(val label: String) { APPS("Your apps"), CLEAN("Clean-up") }

data class ManagerState(
    val apps: List<InstalledApp>?,
    val groups: List<GroupState>,
    val cleanedCount: Int,
    val busy: Boolean,
    val message: String?,
    val usageAccess: Boolean,
)

interface ManagerActions {
    fun back() {}
    fun open(pkg: String) {}
    fun info(pkg: String) {}
    fun uninstall(pkg: String) {}
    fun setGroup(g: GroupState, off: Boolean) {}
    fun restoreAll() {}
    fun allowSizes() {}
}

/** App manager bound to the view model. */
@Composable
fun AppManagerScreen(vm: app.foyer.launcher.HomeViewModel) {
    AppManagerContent(
        ManagerState(vm.installed, vm.cleanGroups, vm.cleanedCount(), vm.proBusy, vm.cleanMessage ?: vm.usageMessage, vm.usageAccess),
        object : ManagerActions {
            override fun back() { vm.screen = app.foyer.launcher.Screen.HOME }
            override fun open(pkg: String) = vm.launchApp(pkg)
            override fun info(pkg: String) = vm.appInfo(pkg)
            override fun uninstall(pkg: String) = vm.uninstall(pkg)
            override fun setGroup(g: GroupState, off: Boolean) = vm.setGroup(g, off)
            override fun restoreAll() = vm.restoreClean()
            override fun allowSizes() = vm.allowUsageAccess()
        },
    )
}

@Composable
fun AppManagerContent(state: ManagerState, actions: ManagerActions, start: ManagerSection = ManagerSection.APPS) {
    var section by remember(start) { mutableStateOf(start) }
    var menu by remember { mutableStateOf<InstalledApp?>(null) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocusWhenReady() }
    Box(Modifier.fillMaxSize().background(Palette.Ink)) {
        Row(Modifier.fillMaxSize().padding(start = 44.dp, end = 44.dp, top = 40.dp)) {
            Column(Modifier.width(224.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ToolHeader("App manager", actions::back)
                ManagerSection.entries.forEach { s ->
                    RailRow(s.label, null, if (s == ManagerSection.APPS) Icons.Grid else Icons.Sparkles, s == section, { section = s },
                        (if (s == start) Modifier.focusRequester(first) else Modifier).onFocusGained { section = s })
                }
            }
            Spacer(Modifier.width(32.dp))
            Column(Modifier.fillMaxSize()) {
                Text(section.label, Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                when (section) {
                    ManagerSection.APPS -> AppsList(state, onPick = { menu = it }, onAllowSizes = actions::allowSizes)
                    ManagerSection.CLEAN -> CleanUp(state, actions)
                }
            }
        }
        menu?.let { a ->
            androidx.activity.compose.BackHandler { menu = null }
            ActionMenu(a.label, listOf(
                MenuItem(Icons.Play, "Open") { menu = null; actions.open(a.pkg) },
                MenuItem(Icons.Info, "App info") { menu = null; actions.info(a.pkg) },
                MenuItem(Icons.Trash, "Uninstall", danger = true) { menu = null; actions.uninstall(a.pkg) },
            ))
        }
    }
}

@Composable
private fun AppsList(state: ManagerState, onPick: (InstalledApp) -> Unit, onAllowSizes: () -> Unit) {
    val apps = state.apps
    if (apps == null) { Status("Loading…"); return }
    val known = apps.mapNotNull { it.bytes }
    Status(
        if (known.isNotEmpty()) "${apps.size} apps you installed, using ${Files.size(known.sum())}."
        else "${apps.size} apps you installed.",
    )
    if (!state.usageAccess) {
        Spacer(Modifier.height(8.dp))
        Row { CardPill("Show app sizes", Icons.HardDrive, primary = false, onClick = onAllowSizes, enabled = !state.busy) }
    }
    Spacer(Modifier.height(10.dp))
    LazyColumn(
        Modifier.fillMaxSize().padding(bottom = 30.dp).background(Color(0xFF16171B), RoundedCornerShape(16.dp)),
        contentPadding = PaddingValues(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(apps, key = { it.pkg }) { a ->
            Surface(
                onClick = { onPick(a) },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color.Transparent, contentColor = Color.White,
                    focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
            ) {
                Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(a.icon, null, Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)))
                    Spacer(Modifier.width(12.dp))
                    Text(a.label, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    val used = a.lastUsed?.let { lastUsedWords(it) }
                    Text(listOfNotNull(a.bytes?.let { Files.size(it) }, used).joinToString(" · "), fontSize = 11.5.sp, color = LocalContentColor.current.copy(alpha = 0.6f))
                }
            }
        }
    }
}

fun lastUsedWords(t: Long, now: Long = System.currentTimeMillis()): String {
    val days = ((now - t) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Used today"
        days == 1 -> "Used yesterday"
        days < 7 -> "Used $days days ago"
        else -> "Not used this week"
    }
}

@Composable
private fun CleanUp(state: ManagerState, actions: ManagerActions) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
        Status("Switches off the TV maker's background apps to free memory. Nothing is uninstalled, and everything can be switched back on.")
        if (state.groups.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Status("Nothing to clean up on this TV.")
        } else {
            Group {
                state.groups.forEach { g ->
                    ToggleRow(g.group.title, !g.off, { running -> actions.setGroup(g, off = !running) },
                        subtitle = if (g.off) "Off · ${g.present.size} ${if (g.present.size == 1) "app" else "apps"}" else "Turning off removes: ${g.group.lose}")
                }
            }
        }
        state.message?.let { Spacer(Modifier.height(6.dp)); Status(it) }
        if (state.cleanedCount > 0) {
            Group { SettingRow("Switch everything back on", actions::restoreAll, enabled = !state.busy, value = "${state.cleanedCount} apps") }
        }
    }
}
