package app.foyer.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import app.foyer.launcher.HomeViewModel
import app.foyer.launcher.Screen
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.perf.DeviceProfile

@Composable
fun AppsScreen(vm: HomeViewModel, profile: DeviceProfile) {
    AppsContent(
        apps = vm.apps,
        profile = profile,
        onNavigate = { vm.screen = it },
        onLaunchApp = vm::launchApp,
        onSearch = { vm.openSearch(voice = false) },
        tabs = if (vm.hasArtwork) AllTabs else AppsOnlyTabs,
        movingPkg = vm.movingPkg,
        focusPkg = vm.focusPkg,
        focusTick = vm.focusTick,
        onAppMenu = { app, at -> vm.openAppMenu(app, canMove = true, anchor = at) },
        onMove = vm::moveBy,
        onDrop = vm::endMove,
        onFocusDone = vm::consumeFocus,
    )
}

private const val Columns = 5

@Composable
fun AppsContent(
    apps: List<TvApp>,
    profile: DeviceProfile,
    onNavigate: (Screen) -> Unit,
    onLaunchApp: (String) -> Unit,
    onSearch: () -> Unit,
    tabs: List<Screen> = AllTabs,
    movingPkg: String? = null,
    focusPkg: String? = null,
    focusTick: Int = 0,
    onAppMenu: (TvApp, Rect) -> Unit = { _, _ -> },
    onMove: (Int) -> Unit = {},
    onDrop: () -> Unit = {},
    onFocusDone: () -> Unit = {},
) {
    val first = remember { FocusRequester() }
    val grid = rememberLazyGridState()
    val requesters = remember { HashMap<String, FocusRequester>() }
    LaunchedEffect(apps.isNotEmpty()) { if (focusPkg == null) first.requestFocusWhenReady() }
    LaunchedEffect(focusTick) {
        val pkg = focusPkg ?: return@LaunchedEffect
        val i = apps.indexOfFirst { it.pkg == pkg }
        if (i < 0) return@LaunchedEffect
        if (grid.layoutInfo.visibleItemsInfo.none { it.index == i }) grid.scrollToItem(i)
        requesters[pkg]?.requestFocusWhenReady()
        onFocusDone()
    }
    // Keep the app being moved on screen as it travels through the grid.
    LaunchedEffect(apps.map { it.pkg }) {
        val i = apps.indexOfFirst { it.pkg == movingPkg }
        if (i >= 0 && grid.layoutInfo.visibleItemsInfo.none { it.index == i }) grid.animateScrollToItem(i)
    }

    Column(Modifier.fillMaxSize().background(Palette.Ink)) {
        TopBar(Screen.APPS, onNavigate = onNavigate, onSearch = onSearch, tabs = tabs)
        Spacer(Modifier.height(22.dp))
        RowTitle("All apps")
        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Fixed(Columns),
            contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 6.dp, bottom = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(apps, key = { _, a -> a.pkg }) { i, app ->
                val requester = requesters.getOrPut(app.pkg) { FocusRequester() }
                AppTile(
                    app = app,
                    profile = profile,
                    onClick = { onLaunchApp(app.pkg) },
                    onLongClick = { onAppMenu(app, it) },
                    moving = movingPkg == app.pkg,
                    columns = Columns,
                    onMove = onMove,
                    onDrop = onDrop,
                    modifier = Modifier.focusRequester(requester)
                        .then(if (i == 0) Modifier.focusRequester(first) else Modifier),
                )
            }
        }
    }
}
