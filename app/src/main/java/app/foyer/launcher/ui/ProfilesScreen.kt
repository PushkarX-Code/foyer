package app.foyer.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.foyer.launcher.data.KidsLock
import app.foyer.launcher.data.Profile
import app.foyer.launcher.data.Profiles
import app.foyer.launcher.data.TvApp
import app.foyer.launcher.R
import androidx.compose.ui.draw.clip

/* ---------- Avatar ---------- */

private val faceArt = listOf(
    R.drawable.avatar_face_0, R.drawable.avatar_face_1, R.drawable.avatar_face_2, R.drawable.avatar_face_3,
    R.drawable.avatar_face_4, R.drawable.avatar_face_5, R.drawable.avatar_face_6, R.drawable.avatar_face_7,
    R.drawable.avatar_face_8, R.drawable.avatar_face_9, R.drawable.avatar_face_10, R.drawable.avatar_face_11,
)

/** A profile's avatar: a friendly face (DiceBear Thumbs, CC0) on its colour field, or the KIDS wordmark. */
@Composable
fun Avatar(p: Profile, size: Dp, modifier: Modifier = Modifier) = Avatar(p.face, p.colour, size, modifier)

@Composable
fun Avatar(face: Int, colour: Int, size: Dp, modifier: Modifier = Modifier) {
    if (face == Profiles.KIDS_FACE) {
        Box(
            modifier.size(size).background(Brush.linearGradient(listOf(Color(0xFFFF4FA3), Color(0xFF8B5CFF), Color(0xFF3A7BFF))), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("KiDS", fontSize = (size.value * 0.27f).sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = (-0.5).sp) }
        return
    }
    val (a, b, base) = Profiles.colours[colour.mod(Profiles.colours.size)].let { (x, y, z) -> Triple(Color(x), Color(y), Color(z)) }
    Box(
        modifier.size(size).clip(CircleShape).background(base).drawBehind {
            drawCircle(Brush.radialGradient(listOf(a, Color.Transparent), center = Offset(this.size.width * 0.2f, this.size.height * 0.15f), radius = this.size.width * 0.95f))
            drawCircle(Brush.radialGradient(listOf(b.copy(alpha = 0.9f), Color.Transparent), center = Offset(this.size.width * 0.9f, this.size.height * 0.95f), radius = this.size.width * 0.8f))
        },
    ) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(faceArt[face.mod(faceArt.size)]), null,
            Modifier.fillMaxSize().padding(start = size * 0.1f, end = size * 0.06f, top = size * 0.14f).offset(y = size * 0.04f),
        )
    }
}

/** The avatar in the top bar; pressing it opens "Who's watching?". */
class ProfileChip(val profile: Profile, val onClick: () -> Unit)

val LocalProfileChip = compositionLocalOf<ProfileChip?> { null }

@Composable
fun ProfileChipButton(chip: ProfileChip) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = chip.onClick,
        modifier = Modifier.size(34.dp).onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.12f),
        border = ClickableSurfaceDefaults.border(
            border = androidx.tv.material3.Border(BorderStroke(1.dp, Palette.Stroke), shape = CircleShape),
            focusedBorder = androidx.tv.material3.Border(BorderStroke(2.dp, Color.White), shape = CircleShape),
        ),
    ) { Avatar(chip.profile, 34.dp) }
}

/* ---------- Who's watching? ---------- */

private fun Modifier.stage() = this.fillMaxSize().background(Palette.Ink).background(
    Brush.radialGradient(listOf(Color(0xFF1E2B4D).copy(alpha = 0.55f), Color.Transparent), center = Offset(960f, -120f), radius = 1300f),
)

/**
 * "Who's watching?": profiles stand along a softly lit curve, like a stage. The chosen one is
 * large in the middle, the room takes on its colour, and its name sits under the light.
 * Left and right move along the curve (it loops), OK picks, Down reaches Edit profiles.
 */
@Composable
fun ProfilePicker(
    profiles: List<Profile>,
    current: Profile,
    managing: Boolean,
    onChoose: (Profile) -> Unit,
    onAdd: () -> Unit,
    onManage: () -> Unit,
) {
    val canAdd = profiles.size < Profiles.MAX
    val count = profiles.size + if (canAdd) 1 else 0
    var sel by remember { mutableIntStateOf(profiles.indexOfFirst { it.id == current.id }.coerceAtLeast(0)) }
    val index = sel.mod(count)
    fun wrap(d: Float): Float { var x = d % count; if (x > count / 2f) x -= count; if (x <= -count / 2f) x += count; return x }
    val pos by androidx.compose.animation.core.animateFloatAsState(
        sel.toFloat(), androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 260f), label = "arc",
    )
    val arcFocus = remember { FocusRequester() }
    val pillFocus = remember { FocusRequester() }
    var arcFocused by remember { mutableStateOf(false) }
    LaunchedEffect(managing) { arcFocus.requestFocusWhenReady() }

    val chosen = profiles.getOrNull(index)
    val (ca, cb) = chosen?.let { p ->
        if (p.face == Profiles.KIDS_FACE) Color(0xFFFF4FA3) to Color(0xFF3A7BFF)
        else Profiles.colours[p.colour.mod(Profiles.colours.size)].let { Color(it.first) to Color(it.second) }
    } ?: (Color(0xFF8B5CFF) to Color(0xFF3A2470))
    val glowA by androidx.compose.animation.animateColorAsState(ca, androidx.compose.animation.core.tween(500), label = "a")
    val glowB by androidx.compose.animation.animateColorAsState(cb, androidx.compose.animation.core.tween(500), label = "b")

    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Ink)) {
        val w = maxWidth
        val h = maxHeight
        val rimLow = h * 0.70f
        val lift = h * 0.30f
        fun rimY(x: Dp): Dp { val t = (x - w / 2) / (w / 2); return rimLow - lift * (t * t) }
        fun offsetX(d: Float): Dp {
            val a = kotlin.math.abs(d)
            val o = when {
                a <= 1f -> a * 182f
                a <= 2f -> 182f + (a - 1f) * 128f
                else -> 310f + (a - 2f) * 104f
            }
            return (if (d < 0) -o else o).dp
        }
        fun sizeFor(d: Float): Dp {
            val a = kotlin.math.abs(d)
            return (if (a <= 1f) 148f + (92f - 148f) * a else (92f + (68f - 92f) * (a - 1f)).coerceAtLeast(56f)).dp
        }

        // The room takes on the chosen profile's colours.
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(glowA.copy(alpha = 0.30f), Color.Transparent), center = Offset(size.width / 2, size.height * 0.42f), radius = size.width * 0.55f))
            drawRect(Brush.radialGradient(listOf(glowB.copy(alpha = 0.16f), Color.Transparent), center = Offset(size.width * 0.5f, size.height * 1.05f), radius = size.width * 0.5f))
            // Stage: the curve, lit brightest in the middle and fading out at both ends.
            val rim = androidx.compose.ui.graphics.Path()
            val floor = androidx.compose.ui.graphics.Path()
            val steps = 80
            for (i in 0..steps) {
                val x = size.width * i / steps
                val t = (x - size.width / 2) / (size.width / 2)
                val y = rimLow.toPx() - lift.toPx() * t * t
                if (i == 0) { rim.moveTo(x, y); floor.moveTo(x, y) } else { rim.lineTo(x, y); floor.lineTo(x, y) }
            }
            floor.lineTo(size.width, size.height); floor.lineTo(0f, size.height); floor.close()
            drawPath(floor, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.035f), Color.Transparent), startY = rimLow.toPx() - lift.toPx(), endY = size.height))
            val light = Brush.horizontalGradient(listOf(Color.Transparent, glowA.copy(alpha = 0.5f), Color.White.copy(alpha = 0.9f), glowA.copy(alpha = 0.5f), Color.Transparent))
            drawPath(rim, light, alpha = 0.09f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 10.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            drawPath(rim, light, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()))
        }

        Text(
            if (managing) "Edit profiles" else "Who's watching?",
            Modifier.align(Alignment.TopCenter).padding(top = h * 0.11f),
            fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp,
        )

        Box(
            Modifier.fillMaxSize()
                .focusRequester(arcFocus)
                .onFocusChanged { arcFocused = it.isFocused }
                .focusable()
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionLeft -> { if (count > 1) sel--; true }
                        Key.DirectionRight -> { if (count > 1) sel++; true }
                        Key.DirectionDown -> { pillFocus.requestFocus(); true }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            val p = profiles.getOrNull(index)
                            if (p != null) onChoose(p) else onAdd()
                            true
                        }
                        else -> false
                    }
                },
        ) {
            (0 until count).sortedByDescending { kotlin.math.abs(wrap(it - pos)) }.forEach { i ->
                val d = wrap(i - pos)
                val a = kotlin.math.abs(d)
                if (a > 3.2f) return@forEach
                val size = sizeFor(d)
                val x = w / 2 + offsetX(d)
                // Each avatar stands just above the curve.
                val y = rimY(x) - 16.dp - size / 2
                val fade = (3.2f - a).coerceIn(0f, 1f)
                val dim = (a.coerceAtMost(1f) * 0.42f)
                Box(
                    Modifier.offset(x - size / 2, y - size / 2).size(size).graphicsLayer { alpha = fade },
                    contentAlignment = Alignment.Center,
                ) {
                    val p = profiles.getOrNull(i)
                    if (a < 0.5f) {
                        Box(Modifier.requiredSize(size * 1.9f).background(Brush.radialGradient(listOf(glowA.copy(alpha = 0.35f), Color.Transparent))))
                        // A ring with a small gap around the chosen avatar, brighter when the row has focus.
                        Box(Modifier.requiredSize(size + 16.dp).border(2.5.dp, Color.White.copy(alpha = if (arcFocused) 1f else 0.35f), CircleShape))
                    }
                    if (p != null) Avatar(p, size) else AddCircle(size)
                    if (dim > 0f) Box(Modifier.fillMaxSize().background(Palette.Ink.copy(alpha = dim), CircleShape))
                    if (managing && p != null) {
                        val badge = size * 0.24f
                        Box(
                            Modifier.align(Alignment.Center).offset(size * 0.35f, size * 0.35f).size(badge)
                                .background(Color.White, CircleShape).border(2.dp, Palette.Ink, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.SettingsFilled, null, Modifier.size(badge * 0.55f), tint = Color(0xFF111111)) }
                    }
                }
            }
        }

        // Name under the light.
        androidx.compose.animation.Crossfade(index, Modifier.align(Alignment.TopCenter).padding(top = rimLow + 18.dp), label = "name") { i ->
            val p = profiles.getOrNull(i)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p?.name ?: "Add profile", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp)
                if (p?.kids == true) { Spacer(Modifier.width(10.dp)); KidsBadge() }
            }
        }

        CardPill(
            if (managing) "Done" else "Edit profiles", if (managing) Icons.Check else Icons.Settings, primary = false, onClick = onManage,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = h * 0.07f).focusRequester(pillFocus)
                .onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionUp) { arcFocus.requestFocus(); true } else false
                },
        )
    }
}

@Composable
private fun AddCircle(size: Dp) {
    Box(Modifier.size(size).background(Color(0xFF3A2470), CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Plus, "Add profile", Modifier.size(size * 0.3f), tint = Color.White)
    }
}

/** Everyone's avatars and an Add button, as on "Who's watching?". */
@Composable
fun ProfileRow(profiles: List<Profile>, current: Profile, managing: Boolean, onChoose: (Profile) -> Unit, onAdd: () -> Unit, first: FocusRequester) {
    Row(horizontalArrangement = Arrangement.spacedBy(36.dp), verticalAlignment = Alignment.Top) {
        val start = profiles.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        profiles.forEachIndexed { i, p ->
            ProfileTile(p, managing, p.id == current.id && profiles.size > 1, { onChoose(p) }, if (i == start) Modifier.focusRequester(first) else Modifier)
        }
        if (profiles.size < Profiles.MAX) AddTile(onAdd)
    }
}

@Composable
private fun ProfileTile(p: Profile, managing: Boolean, isCurrent: Boolean, onClick: () -> Unit, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    val glow by animateFloatAsState(if (focused) 1f else 0f, label = "glow")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(132.dp)) {
        Box(contentAlignment = Alignment.Center) {
            val c = Color(Profiles.colours[p.colour.mod(Profiles.colours.size)].first)
            Box(Modifier.size(170.dp).background(Brush.radialGradient(listOf(c.copy(alpha = 0.35f * glow), Color.Transparent))))
            Surface(
                onClick = onClick,
                modifier = modifier.size(120.dp).onFocusChanged { focused = it.isFocused },
                shape = ClickableSurfaceDefaults.shape(CircleShape),
                colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
                border = ClickableSurfaceDefaults.border(focusedBorder = androidx.tv.material3.Border(BorderStroke(3.dp, Color.White), shape = CircleShape)),
            ) {
                Avatar(p, 120.dp)
            }
            if (managing || isCurrent) {
                Box(
                    Modifier.align(Alignment.Center).offset(42.dp, 42.dp).size(34.dp).background(Color.White, CircleShape)
                        .border(3.dp, Palette.Ink, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (managing) Icon(Icons.SettingsFilled, "Edit", Modifier.size(16.dp), tint = Color(0xFF111111))
                    else Icon(Icons.CheckFilled, "Current profile", Modifier.size(16.dp), tint = Color(0xFF111111))
                }
            }
        }
        Text(p.name, fontSize = 15.sp, fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
            color = if (focused) Color.White else Palette.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (p.kids) {
            Spacer(Modifier.height(6.dp))
            KidsBadge()
        }
    }
}

@Composable
fun KidsBadge() {
    Box(
        Modifier.background(Brush.horizontalGradient(listOf(Color(0xFFFFC83D), Color(0xFFFF7A59))), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 2.dp),
    ) { Text("Kids", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2A1406)) }
}

@Composable
private fun AddTile(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(132.dp)) {
        Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
            Surface(
                onClick = onClick,
                modifier = Modifier.size(120.dp).onFocusChanged { focused = it.isFocused },
                shape = ClickableSurfaceDefaults.shape(CircleShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color(0xFF3A2470), contentColor = Color.White,
                    focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Plus, "Add profile", Modifier.size(36.dp)) }
            }
        }
        Text("Add", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = if (focused) Color.White else Palette.Dim)
    }
}

/* ---------- New or edit profile ---------- */

@Composable
fun ProfileEditor(
    profile: Profile,
    isNew: Boolean,
    apps: List<TvApp>,
    onSave: (Profile) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    var draft by remember(profile.id) { mutableStateOf(profile) }
    val main = profile.id == Profiles.MAIN
    Box(Modifier.stage()) {
        Row(Modifier.fillMaxSize().padding(start = 96.dp, end = 72.dp, top = 56.dp, bottom = 40.dp)) {
            // Live preview of the avatar.
            Column(Modifier.width(300.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(contentAlignment = Alignment.Center) {
                    val c = Color(Profiles.colours[draft.colour.mod(Profiles.colours.size)].first)
                    Box(Modifier.size(260.dp).background(Brush.radialGradient(listOf(c.copy(alpha = 0.3f), Color.Transparent))))
                    Avatar(draft, 168.dp)
                }
                Text(draft.name.ifBlank { if (isNew) "New profile" else profile.name }, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (draft.kids) { Spacer(Modifier.height(8.dp)); KidsBadge() }
            }
            Spacer(Modifier.width(56.dp))
            LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item {
                    Group {
                        TextFieldRow("Name", draft.name, "Type a name") { draft = draft.copy(name = it.take(20)) }
                    }
                    Spacer(Modifier.height(14.dp))
                    SectionLabel("Avatar")
                    val faces = (if (draft.kids) listOf(Profiles.KIDS_FACE) else emptyList()) + (0 until Profiles.FACES)
                    faces.chunked(7).forEach { line ->
                        Row(Modifier.padding(start = 6.dp, top = 4.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            line.forEach { f -> FaceChoice(f, draft.colour, draft.face == f) { draft = draft.copy(face = f) } }
                        }
                    }
                    if (draft.face != Profiles.KIDS_FACE) {
                        SectionLabel("Colour")
                        Row(Modifier.padding(start = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Profiles.colours.indices.forEach { i -> Swatch(i, draft.colour == i) { draft = draft.copy(colour = i) } }
                        }
                    }
                    if (!main) {
                        Spacer(Modifier.height(8.dp))
                        Group { ToggleRow("Kids profile", draft.kids, { on ->
                            draft = draft.copy(kids = on, face = when {
                                on -> Profiles.KIDS_FACE
                                draft.face == Profiles.KIDS_FACE -> 0
                                else -> draft.face
                            })
                        }) }
                    }
                }
                if (draft.kids) {
                    item {
                        Spacer(Modifier.height(12.dp))
                        Group("Limits") {
                            SettingRow("Daily limit", { draft = draft.copy(limitMinutes = next(Profiles.limits, draft.limitMinutes)) },
                                value = Profiles.limitLabel(draft.limitMinutes), chevron = true)
                            SettingRow("Bedtime", { draft = draft.copy(bedtime = next(Profiles.bedtimes, draft.bedtime)) },
                                value = Profiles.timeLabel(draft.bedtime), chevron = true)
                        }
                        Spacer(Modifier.height(12.dp))
                        SectionLabel("Apps they can open")
                    }
                    items(apps, key = { it.pkg }) { app ->
                        OptionRow(app.label, app.pkg in draft.apps, {
                            draft = draft.copy(apps = if (app.pkg in draft.apps) draft.apps - app.pkg else draft.apps + app.pkg)
                        })
                    }
                }
                item {
                    Spacer(Modifier.height(24.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CardPill("Save", Icons.Check, primary = true, onClick = { onSave(draft) })
                        CardPill("Cancel", null, primary = false, onClick = onCancel)
                        if (!isNew && !main) CardPill("Delete", Icons.Trash, primary = false, onClick = onDelete)
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun FaceChoice(face: Int, colour: Int, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.15f),
        border = ClickableSurfaceDefaults.border(
            border = androidx.tv.material3.Border(BorderStroke(2.5.dp, if (selected) Color.White else Color.Transparent), shape = CircleShape),
            focusedBorder = androidx.tv.material3.Border(BorderStroke(2.5.dp, Color.White), shape = CircleShape),
        ),
    ) { Avatar(face, colour, 48.dp) }
}

private fun next(list: List<Int>, value: Int): Int = list[(list.indexOf(value) + 1).mod(list.size)]

@Composable
private fun Swatch(index: Int, selected: Boolean, onClick: () -> Unit) {
    val (a, b, base) = Profiles.colours[index].let { (x, y, z) -> Triple(Color(x), Color(y), Color(z)) }
    Surface(
        onClick = onClick,
        modifier = Modifier.size(34.dp),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(containerColor = base, focusedContainerColor = base),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.18f),
        border = ClickableSurfaceDefaults.border(
            border = androidx.tv.material3.Border(BorderStroke(2.dp, if (selected) Color.White else Color.Transparent), shape = CircleShape),
            focusedBorder = androidx.tv.material3.Border(BorderStroke(2.dp, Color.White), shape = CircleShape),
        ),
    ) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(a, b)), CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Icon(Icons.Check, null, Modifier.size(14.dp), tint = Color.White)
        }
    }
}

/* ---------- Parent PIN ---------- */

/**
 * Four-digit PIN pad. Works with the on-screen keys or the remote's number buttons. Choosing a
 * new PIN asks for it twice.
 */
@Composable
fun PinPad(create: Boolean, onSubmit: (String) -> Boolean, onCancel: () -> Unit) {
    var digits by remember { mutableStateOf("") }
    var first by remember { mutableStateOf<String?>(null) }
    var wrong by remember { mutableStateOf(false) }
    val title = when {
        !create -> "Parent PIN"
        first == null -> "Choose a parent PIN"
        else -> "Enter it again"
    }
    fun type(d: Char) {
        if (digits.length >= 4) return
        wrong = false
        digits += d
        if (digits.length < 4) return
        when {
            create && first == null -> { first = digits; digits = "" }
            create && first != digits -> { wrong = true; first = null; digits = "" }
            else -> if (!onSubmit(digits)) { wrong = true; digits = "" }
        }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocusWhenReady() }
    Box(
        Modifier.fillMaxSize().background(Palette.Ink.copy(alpha = 0.97f)).onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val n = e.nativeKeyEvent.keyCode
            when {
                n in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9 -> { type('0' + (n - android.view.KeyEvent.KEYCODE_0)); true }
                e.key == Key.Back || e.key == Key.Escape -> { onCancel(); true }
                else -> false
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(48.dp).background(Brush.linearGradient(listOf(Color(0xFFFFC83D), Color(0xFFFF7A59))), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Lock, null, Modifier.size(20.dp), tint = Color(0xFF2A1406))
            }
            Spacer(Modifier.height(16.dp))
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { i ->
                    val filled = i < digits.length
                    Box(Modifier.size(14.dp).then(
                        if (filled) Modifier.background(Color.White, CircleShape)
                        else Modifier.border(1.5.dp, if (wrong) Color(0xFFFF8A80) else Color.White.copy(alpha = 0.4f), CircleShape),
                    ))
                }
            }
            Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
                if (wrong) Text(if (create) "PINs didn't match" else "Wrong PIN", fontSize = 12.sp, color = Color(0xFFFF8A80))
            }
            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "x", "0", "<")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                keys.chunked(3).forEachIndexed { r, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEachIndexed { c, k ->
                            val m = if (r == 0 && c == 0) Modifier.focusRequester(focus) else Modifier
                            when (k) {
                                "x" -> PadKey(null, Icons.Close, "Cancel", onCancel, m)
                                "<" -> PadKey(null, Icons.Back, "Delete", { digits = digits.dropLast(1) }, m)
                                else -> PadKey(k, null, k, { type(k[0]) }, m)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PadKey(label: String?, icon: androidx.compose.ui.graphics.vector.ImageVector?, description: String, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(54.dp),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = if (label != null) 0.1f else 0f), contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (label != null) Text(label, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            else if (icon != null) StateIcon(icon, description, Modifier.size(20.dp))
        }
    }
}

/* ---------- Time's up ---------- */

@Composable
fun TimesUpScreen(profile: Profile, lock: KidsLock, onMore: () -> Unit, onSwitch: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocusWhenReady() }
    val bedtime = lock == KidsLock.BEDTIME
    Box(
        Modifier.fillMaxSize().background(Color(0xFF070812)).background(
            Brush.radialGradient(listOf((if (bedtime) Color(0xFF3B3B98) else Color(0xFF8B5CFF)).copy(alpha = 0.35f), Color.Transparent),
                center = Offset(960f, 300f), radius = 900f),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(profile, 96.dp)
            Spacer(Modifier.height(26.dp))
            Text(if (bedtime) "Bedtime" else "Time's up", fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
            Spacer(Modifier.height(8.dp))
            Text(if (bedtime) "Good night, ${profile.name}." else "See you tomorrow, ${profile.name}.", fontSize = 15.sp, color = Palette.Dim, textAlign = TextAlign.Center)
            Spacer(Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CardPill("30 more minutes", Icons.Lock, primary = true, onClick = onMore, modifier = Modifier.focusRequester(focus))
                CardPill("Switch profile", null, primary = false, onClick = onSwitch)
            }
        }
    }
}
