package app.foyer.launcher.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import app.foyer.launcher.ArtworkState
import app.foyer.launcher.HomeViewModel
import app.foyer.launcher.Screen
import app.foyer.launcher.Watch
import app.foyer.launcher.data.Apps
import app.foyer.launcher.data.Title
import app.foyer.launcher.data.TmdbImages
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.data.WatchNextResult
import app.foyer.launcher.data.WatchNextAccess
import app.foyer.launcher.data.WatchNextItem
import app.foyer.launcher.perf.DeviceProfile
import app.foyer.launcher.system.TvInput
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(vm: HomeViewModel, profile: DeviceProfile, loader: ImageLoader) {
    HomeContent(
        state = HomeState(
            apps = vm.apps,
            titles = vm.titles,
            hero = vm.hero,
            artwork = vm.artwork,
            watchNext = vm.watchNext,
            homePresses = vm.homePresses,
            myList = vm.myList,
            tabs = if (vm.hasArtwork) AllTabs else AppsOnlyTabs,
            showTitles = vm.showTitlesOnHome,
            showApps = vm.showAppsOnHome,
            inputs = if (vm.showInputsOnHome) vm.inputs else emptyList(),
            recents = if (vm.showRecentOnHome) vm.recents else emptyList(),
            rows = vm.appRows.map { it.name to vm.rowApps(it) }.filter { it.second.isNotEmpty() },
            games = if (vm.showGamesOnHome) vm.apps.filter { it.isGame } else emptyList(),
            forYou = vm.forYou,
            movingPkg = vm.movingPkg,
            focusPkg = vm.focusPkg,
            focusTick = vm.focusTick,
        ),
        onToggleList = vm::toggleMyList,
        profile = profile,
        loader = loader,
        actionFor = vm::watchAction,
        onPreview = vm::preview,
        onPerform = vm::perform,
        onNavigate = { vm.screen = it },
        onLaunchApp = vm::launchApp,
        onSearch = { vm.openSearch(voice = false) },
        onAppFocus = vm::previewApp,
        onAppMenu = vm::openAppMenu,
        onMove = vm::moveBy,
        onDrop = vm::endMove,
        onInput = vm::openInput,
        onFocusDone = vm::consumeFocus,
    )
}

/** Everything the home screen shows. Kept separate from the view model so the screen
 *  can be rendered in tests and previews without a TV. */
data class HomeState(
    val apps: List<TvApp>,
    val titles: List<Title>,
    val hero: Title?,
    val artwork: ArtworkState,
    val watchNext: WatchNextResult,
    val homePresses: Int = 0,
    val myList: List<Title> = emptyList(),
    val tabs: List<Screen> = AllTabs,
    val showTitles: Boolean = true,
    val showApps: Boolean = true,
    val inputs: List<TvInput> = emptyList(),
    val recents: List<TvApp> = emptyList(),
    /** The user's own rows: name and apps. */
    val rows: List<Pair<String, List<TvApp>>> = emptyList(),
    val games: List<TvApp> = emptyList(),
    /** Recommendations from what you open and save. */
    val forYou: List<Title> = emptyList(),
    val movingPkg: String? = null,
    val focusPkg: String? = null,
    val focusTick: Int = 0,
)

@Composable
fun HomeContent(
    state: HomeState,
    profile: DeviceProfile,
    loader: ImageLoader,
    actionFor: (Title) -> Watch,
    onPreview: (Title) -> Unit,
    onPerform: (Watch) -> Unit,
    onNavigate: (Screen) -> Unit,
    onLaunchApp: (String) -> Unit,
    onSearch: () -> Unit,
    onToggleList: (Title) -> Unit = {},
    onAppFocus: (String) -> Unit = {},
    onAppMenu: (TvApp, Boolean, Rect) -> Unit = { _, _, _ -> },
    onMove: (Int) -> Unit = {},
    onDrop: () -> Unit = {},
    onInput: (TvInput) -> Unit = {},
    onFocusDone: () -> Unit = {},
) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val primaryFocus = remember { FocusRequester() }
    val hero = state.hero
    val showHero = state.showTitles && state.artwork == ArtworkState.READY && hero != null

    LaunchedEffect(state.homePresses, showHero, state.apps.isNotEmpty()) {
        scroll.scrollTo(0)
        primaryFocus.requestFocusWhenReady()
    }

    Box(Modifier.fillMaxSize().background(Palette.Ink)) {
        if (showHero) Box(Modifier.fillMaxSize().settle()) { HeroBackdrop(hero!!, profile, loader) }

        Column(Modifier.fillMaxSize().arrive(150).verticalScroll(scroll)) {
            TopBar(Screen.HOME, onNavigate = onNavigate, onSearch = onSearch, tabs = state.tabs)

            if (showHero) {
                Spacer(Modifier.height(58.dp))
                val action = remember(hero, state.apps) { actionFor(hero!!) }
                HeroInfo(
                    title = hero!!,
                    action = action,
                    loader = loader,
                    profile = profile,
                    buttonModifier = Modifier
                        .focusRequester(primaryFocus)
                        .onFocusGained { scope.launch { scroll.animateScrollTo(0) } },
                    onAction = { onPerform(action) },
                    inList = state.myList.any { it.id == hero.id && it.type == hero.type },
                    onToggleList = { onToggleList(hero) },
                )
                Spacer(Modifier.height(24.dp))
            } else {
                Spacer(Modifier.height(36.dp))
            }

            // Apps sit right under the preview, as on Apple TV: focusing a streaming app shows
            // what's on it up there (Top Shelf).
            if (showHero) {
                if (state.showApps) {
                    RowTitle("Your apps")
                    AppsRow(state.apps, profile, state, onLaunchApp, onAppFocus, onAppMenu, onMove, onDrop, movable = true, onFocusDone = onFocusDone)
                    Spacer(Modifier.height(2.dp))
                }
            } else {
                // No artwork (or films switched off): the apps are the home screen, as a grid.
                RowTitle("Your apps")
                AppsGrid(state.apps, profile, state, onLaunchApp, onAppMenu, onMove, onDrop, Modifier.padding(horizontal = 48.dp, vertical = 6.dp), primaryFocus, onFocusDone)
                Spacer(Modifier.height(24.dp))
            }

            if (state.watchNext.access == WatchNextAccess.AVAILABLE) {
                RowTitle("Continue watching")
                WatchNextRow(state.watchNext.items, profile, loader)
                Spacer(Modifier.height(18.dp))
            }

            if (state.recents.size >= 2) {
                RowTitle("Recently used")
                AppsRow(state.recents, profile, state, onLaunchApp, onAppFocus, onAppMenu, onMove, onDrop, movable = false, keyPrefix = "r")
                Spacer(Modifier.height(2.dp))
            }

            if (showHero && state.forYou.isNotEmpty()) {
                RowTitle("For you")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 48.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(state.forYou, key = { _, t -> "fy" + t.type + t.id }) { _, t ->
                        TitleCard(title = t, profile = profile, loader = loader, onFocus = { onPreview(t) }, onClick = { onPerform(actionFor(t)) })
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            if (showHero) {
                RowTitle("Popular to stream")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 48.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(state.titles, key = { _, t -> t.id }) { _, t ->
                        TitleCard(
                            title = t,
                            profile = profile,
                            loader = loader,
                            onFocus = { onPreview(t) },
                            onClick = { onPerform(actionFor(t)) },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            if (state.inputs.isNotEmpty()) {
                RowTitle("Inputs")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 48.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(state.inputs, key = { _, i -> i.id }) { _, i -> InputTile(i.label, profile, { onInput(i) }) }
                }
                Spacer(Modifier.height(18.dp))
            }

            state.rows.forEach { (name, apps) ->
                RowTitle(name)
                AppsRow(apps, profile, state, onLaunchApp, onAppFocus, onAppMenu, onMove, onDrop, movable = false, keyPrefix = "row:$name")
                Spacer(Modifier.height(2.dp))
            }

            if (state.games.isNotEmpty()) {
                RowTitle("Games")
                AppsRow(state.games, profile, state, onLaunchApp, onAppFocus, onAppMenu, onMove, onDrop, movable = false, keyPrefix = "g")
                Spacer(Modifier.height(2.dp))
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/**
 * A row of apps. Only the main row is [movable]: there the menu offers Move, and focus returns
 * to the app after its menu closes or while it's being moved.
 */
@Composable
private fun AppsRow(
    apps: List<TvApp>,
    profile: DeviceProfile,
    state: HomeState,
    onLaunchApp: (String) -> Unit,
    onAppFocus: (String) -> Unit,
    onAppMenu: (TvApp, Boolean, Rect) -> Unit,
    onMove: (Int) -> Unit,
    onDrop: () -> Unit,
    movable: Boolean,
    keyPrefix: String = "",
    onFocusDone: () -> Unit = {},
) {
    val list = rememberLazyListState()
    val requesters = remember { HashMap<String, FocusRequester>() }
    if (movable) {
        LaunchedEffect(state.focusTick) {
            val pkg = state.focusPkg ?: return@LaunchedEffect
            val i = apps.indexOfFirst { it.pkg == pkg }
            if (i < 0) return@LaunchedEffect
            if (list.layoutInfo.visibleItemsInfo.none { it.index == i }) list.scrollToItem(i)
            requesters[pkg]?.requestFocusWhenReady()
            onFocusDone()
        }
        // Keep the app being moved in view.
        LaunchedEffect(apps.map { it.pkg }) {
            val i = apps.indexOfFirst { it.pkg == state.movingPkg }
            if (i >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == i && it.offset >= 0 }) list.animateScrollToItem((i - 2).coerceAtLeast(0))
        }
    }
    LazyRow(
        state = list,
        // Room below for the name of the selected app.
        contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 6.dp, bottom = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(apps, key = { _, a -> keyPrefix + a.pkg }) { _, app ->
            val requester = if (movable) requesters.getOrPut(app.pkg) { FocusRequester() } else null
            AppTile(
                app = app,
                profile = profile,
                onClick = { onLaunchApp(app.pkg) },
                onLongClick = { onAppMenu(app, movable, it) },
                onFocus = { onAppFocus(app.pkg) },
                moving = movable && state.movingPkg == app.pkg,
                onMove = onMove,
                onDrop = onDrop,
                modifier = if (requester != null) Modifier.focusRequester(requester) else Modifier,
            )
        }
    }
}

/** All apps as a grid of five; used on Home without artwork. */
@Composable
private fun AppsGrid(
    apps: List<TvApp>,
    profile: DeviceProfile,
    state: HomeState,
    onLaunchApp: (String) -> Unit,
    onAppMenu: (TvApp, Boolean, Rect) -> Unit,
    onMove: (Int) -> Unit,
    onDrop: () -> Unit,
    modifier: Modifier,
    primaryFocus: FocusRequester,
    onFocusDone: () -> Unit,
) {
    val requesters = remember { HashMap<String, FocusRequester>() }
    LaunchedEffect(state.focusTick) {
        state.focusPkg?.let { requesters[it]?.requestFocusWhenReady(); onFocusDone() }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(32.dp)) {
        apps.chunked(5).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { c, app ->
                    val requester = requesters.getOrPut(app.pkg) { FocusRequester() }
                    AppTile(
                        app = app,
                        profile = profile,
                        onClick = { onLaunchApp(app.pkg) },
                        onLongClick = { onAppMenu(app, true, it) },
                        moving = state.movingPkg == app.pkg,
                        columns = 5,
                        onMove = onMove,
                        onDrop = onDrop,
                        modifier = Modifier.focusRequester(requester)
                            .then(if (r == 0 && c == 0) Modifier.focusRequester(primaryFocus) else Modifier),
                    )
                }
            }
        }
    }
}

/** Full-bleed artwork behind the home screen. The previous image stays on screen
 *  until the next one is decoded, so switching never flashes black. */
@Composable
internal fun HeroBackdrop(title: Title, profile: DeviceProfile, loader: ImageLoader) {
    val ctx = LocalContext.current
    var lastKey by remember { mutableStateOf<MemoryCache.Key?>(null) }
    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = ImageRequest.Builder(ctx)
                .data(TmdbImages.url(title.backdrop, profile.heroImageSize))
                .placeholderMemoryCacheKey(lastKey)
                .build(),
            contentDescription = null,
            imageLoader = loader,
            onSuccess = { lastKey = it.result.memoryCacheKey },
            modifier = Modifier.fillMaxWidth().height(470.dp),
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, -0.3f),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Palette.Ink.copy(alpha = 0.6f), 0.18f to Color.Transparent)))
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to Palette.Ink.copy(alpha = 0.9f),
                    0.24f to Palette.Ink.copy(alpha = 0.62f),
                    0.5f to Palette.Ink.copy(alpha = 0.1f),
                    0.62f to Color.Transparent,
                ),
            ),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.38f to Color.Transparent,
                    0.55f to Palette.Ink.copy(alpha = 0.55f),
                    0.68f to Palette.Ink.copy(alpha = 0.92f),
                    0.8f to Palette.Ink,
                ),
            ),
        )
    }
}

@Composable
internal fun HeroInfo(
    title: Title,
    action: Watch,
    loader: ImageLoader,
    profile: DeviceProfile,
    buttonModifier: Modifier,
    onAction: () -> Unit,
    inList: Boolean = false,
    onToggleList: (() -> Unit)? = null,
) {
    Column(Modifier.padding(start = 48.dp).width(380.dp)) {
        if (title.logo != null) {
            AsyncImage(
                model = TmdbImages.url(title.logo, profile.logoImageSize),
                contentDescription = title.name,
                imageLoader = loader,
                modifier = Modifier.heightIn(max = 64.dp).widthIn(max = 320.dp),
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
            )
        } else {
            Text(title.name, fontSize = 34.sp, fontWeight = FontWeight.Bold, maxLines = 2, lineHeight = 36.sp, letterSpacing = (-0.6).sp)
        }
        Spacer(Modifier.height(14.dp))
        val service = when (action) {
            is Watch.Open -> action.label
            is Watch.Install -> action.label
            is Watch.Search, is Watch.Pending -> null
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val parts = listOfNotNull(
                if (title.type == "movie") "Movie" else "Series",
                title.genre.ifBlank { null },
                title.year.ifBlank { null },
                title.length.ifBlank { null },
            )
            if (service != null) {
                Text(service, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Dot()
            }
            parts.forEachIndexed { i, p ->
                if (i > 0) Dot()
                Text(p, fontSize = 11.sp, color = Palette.Dim, fontWeight = FontWeight.Medium)
            }
        }
        if (title.overview.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                title.overview,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            WatchButton(action, buttonModifier, onAction)
            if (onToggleList != null) {
                Spacer(Modifier.width(10.dp))
                GlassBox(Modifier.size(34.dp), CircleShape) {
                    RoundIconButton(if (inList) Icons.Check else Icons.Plus, if (inList) "Remove from My list" else "Add to My list", onToggleList, size = 34.dp)
                }
            }
        }
    }
}

@Composable
private fun Dot() {
    Box(Modifier.padding(horizontal = 7.dp).size(3.dp).background(Palette.Faint, CircleShape))
}

@Composable
private fun WatchButton(action: Watch, modifier: Modifier, onClick: () -> Unit) {
    val (icon, label) = when (action) {
        is Watch.Open -> Icons.Play to "Watch on ${action.label}"
        is Watch.Install -> Icons.Download to "Get ${action.label}"
        is Watch.Search -> Icons.Search to "Find where to watch"
        is Watch.Pending -> Icons.Play to "Watch"
    }
    Surface(
        onClick = onClick,
        modifier = modifier.bouncyFocus(1.05f).height(34.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.16f),
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF0B0B0B),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Row(
            Modifier.fillMaxHeight().padding(start = 16.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StateIcon(icon, contentDescription = null, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(7.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun WatchNextRow(items: List<WatchNextItem>, profile: DeviceProfile, loader: ImageLoader) {
    val ctx = LocalContext.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(items) { _, item ->
            val shape = RoundedCornerShape(10.dp)
            Surface(
                onClick = {
                    val ok = item.intent?.let { Apps.start(ctx, it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } ?: false
                    if (!ok) Apps.launch(ctx, item.pkg)
                },
                modifier = Modifier.bouncyFocus(profile.focusScale).size(width = 200.dp, height = 112.dp),
                shape = ClickableSurfaceDefaults.shape(shape),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
                colors = ClickableSurfaceDefaults.colors(containerColor = Color(0xFF1A1C22), focusedContainerColor = Color(0xFF1A1C22)),
            ) {
                AsyncImage(item.image, item.title, loader, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))))
                Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                    Text(item.title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (item.progress > 0f) {
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.3f), RoundedCornerShape(2.dp))) {
                            Box(Modifier.fillMaxWidth(item.progress).height(3.dp).background(Color.White, RoundedCornerShape(2.dp)))
                        }
                    }
                }
            }
        }
    }
}
