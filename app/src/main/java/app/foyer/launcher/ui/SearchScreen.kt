package app.foyer.launcher.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.foyer.launcher.HomeViewModel
import app.foyer.launcher.Screen
import app.foyer.launcher.data.Apps
import app.foyer.launcher.data.Title
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.perf.DeviceProfile
import coil3.ImageLoader

@Composable
fun SearchScreen(vm: HomeViewModel, profile: DeviceProfile, loader: ImageLoader) {
    val ctx = LocalContext.current
    val voiceIntent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a film, series or app")
    }
    val voiceAvailable = remember { voiceIntent.resolveActivity(ctx.packageManager) != null }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(vm::onQuery)
        }
    }
    LaunchedEffect(vm.voicePending) {
        if (vm.consumeVoiceRequest() && voiceAvailable) runCatching { voice.launch(voiceIntent) }
    }
    SearchContent(
        query = vm.query,
        apps = vm.searchApps(),
        titles = vm.searchTitles,
        saved = vm.searchMyList(),
        searching = vm.searching,
        hasArtwork = vm.hasArtwork,
        voiceAvailable = voiceAvailable,
        profile = profile,
        loader = loader,
        onQuery = vm::onQuery,
        onVoice = { runCatching { voice.launch(voiceIntent) } },
        onLaunchApp = { Apps.launch(ctx, it) },
        onOpen = vm::open,
        onNavigate = { vm.screen = it },
        tabs = if (vm.hasArtwork) AllTabs else AppsOnlyTabs,
    )
}

@Composable
fun SearchContent(
    query: String,
    apps: List<TvApp>,
    titles: List<Title>,
    saved: List<Title>,
    searching: Boolean,
    hasArtwork: Boolean,
    voiceAvailable: Boolean,
    profile: DeviceProfile,
    loader: ImageLoader,
    onQuery: (String) -> Unit,
    onVoice: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpen: (Title) -> Unit,
    onNavigate: (Screen) -> Unit,
    tabs: List<Screen> = AllTabs,
) {
    val field = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var fieldFocused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { field.requestFocusWhenReady() }

    Column(Modifier.fillMaxSize().background(Palette.Ink)) {
        TopBar(Screen.SEARCH, onNavigate = onNavigate, onSearch = {}, tabs = tabs)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(start = 48.dp, end = 48.dp, top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).height(48.dp)
                        .background(if (fieldFocused) Color.White else Palette.Glass, RoundedCornerShape(50))
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val textColor = if (fieldFocused) Color(0xFF111111) else Color.White
                    if (query.isEmpty()) {
                        Text(
                            if (voiceAvailable) "Search films, series and apps, or press the mic button" else "Search films, series and apps",
                            fontSize = 15.sp, color = textColor.copy(alpha = 0.55f),
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQuery,
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = Inter, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = textColor),
                        cursorBrush = SolidColor(textColor),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        modifier = Modifier.fillMaxWidth()
                            .focusRequester(field)
                            .onFocusChanged { fieldFocused = it.isFocused }
                            // On a TV the keyboard opens when OK is pressed on the field.
                            .onPreviewKeyEvent { e ->
                                if (e.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                                    e.nativeKeyEvent.keyCode in setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)
                                ) { keyboard?.show(); true } else false
                            },
                    )
                }
                if (voiceAvailable) {
                    Spacer(Modifier.width(12.dp))
                    GlassBox(Modifier.size(48.dp), CircleShape) {
                        RoundIconButton(Icons.Mic, "Search by voice", onVoice, size = 48.dp)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            val nothing = apps.isEmpty() && titles.isEmpty() && saved.isEmpty()
            when {
                query.isBlank() -> Message(
                    if (hasArtwork) "Find any film or series and where it streams, or one of your apps."
                    else "Find one of your apps.",
                )
                nothing && searching -> Message("Searching…")
                nothing -> Message("Nothing found for “$query”.")
            }
            if (apps.isNotEmpty()) {
                RowTitle("Apps")
                LazyRow(contentPadding = PaddingValues(horizontal = 48.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(apps, key = { it.pkg }) { app -> AppTile(app, profile, { onLaunchApp(app.pkg) }) }
                }
                Spacer(Modifier.height(18.dp))
            }
            if (saved.isNotEmpty()) {
                RowTitle("In My list")
                TitleRow(saved, profile, loader, onOpen)
            }
            if (titles.isNotEmpty()) {
                RowTitle("Films and series")
                TitleRow(titles, profile, loader, onOpen)
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun TitleRow(items: List<Title>, profile: DeviceProfile, loader: ImageLoader, onOpen: (Title) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 48.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(items, key = { "${it.type}:${it.id}" }) { t -> TitleCard(t, profile, loader, onFocus = {}, onClick = { onOpen(t) }) }
    }
    Spacer(Modifier.height(18.dp))
}
