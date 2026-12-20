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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    // Masked with an anti-aliased circle (not a clip) so the edge stays smooth on any TV.
    Box(
        modifier.size(size)
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                val r = this.size.minDimension / 2
                drawCircle(base, r)
                drawCircle(Brush.radialGradient(listOf(a, Color.Transparent), center = Offset(this.size.width * 0.2f, this.size.height * 0.15f), radius = this.size.width * 0.95f), r)
                drawCircle(Brush.radialGradient(listOf(b.copy(alpha = 0.9f), Color.Transparent), center = Offset(this.size.width * 0.9f, this.size.height * 0.95f), radius = this.size.width * 0.8f), r)
                drawContent()
                drawCircle(Color.Black, r, blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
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
        modifier = Modifier.bouncyFocus(1.12f).size(34.dp).onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = Lang.t("Switch profile") + ", " + chip.profile.name },
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        border = ClickableSurfaceDefaults.border(
            border = androidx.tv.material3.Border(BorderStroke(1.dp, Palette.Stroke), shape = CircleShape),
            focusedBorder = androidx.tv.material3.Border(BorderStroke(2.dp, Color.White), shape = CircleShape),
        ),
    ) { Avatar(chip.profile, 34.dp) }
}

/* ---------- Who's watching? ---------- */

private fun Modifier.stage() = this.fillMaxSize().background(Palette.Ink).background(
    Brush.radialGradient(listOf(Color(0xFF6E1440).copy(alpha = 0.55f), Color.Transparent), center = Offset(960f, -120f), radius = 1300f),
)

/**
 * "Who's watching?": one centred row of round avatars on a deep wine field with flowing light,
 * the focused one larger with a white ring. Every name stays visible underneath.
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
    val first = remember { FocusRequester() }
    LaunchedEffect(managing) { first.requestFocusWhenReady() }
    val start = profiles.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
    var focusedIdx by remember { mutableIntStateOf(start) }
    // Ten seconds to choose: any button restarts the clock; then the focused profile opens.
    var touched by remember { mutableIntStateOf(0) }
    val clock = remember { androidx.compose.animation.core.Animatable(0f) }
    // Leaving: the whole room zooms gently past you and fades, then the profile opens.
    var leaving by remember { mutableStateOf<Profile?>(null) }
    val out by animateFloatAsState(
        if (leaving != null && !Motion.reduced) 1f else 0f, androidx.compose.animation.core.tween(360),
        label = "leave", finishedListener = { v -> if (v == 1f) leaving?.let { p -> leaving = null; onChoose(p) } },
    )
    fun choose(p: Profile) { if (managing || Motion.reduced) onChoose(p) else leaving = p }
    LaunchedEffect(touched, managing) {
        clock.snapTo(0f)
        if (managing) return@LaunchedEffect
        clock.animateTo(1f, androidx.compose.animation.core.tween(10_000, easing = androidx.compose.animation.core.LinearEasing))
        choose(profiles.getOrNull(focusedIdx) ?: current)
    }
    LaunchedEffect(Unit) { if (!managing) app.foyer.launcher.system.Feedback.play(app.foyer.launcher.system.Sound.WELCOME) }
    // The light drifts slowly, like water.
    val drift = if (Motion.reduced || androidx.compose.ui.platform.LocalInspectionMode.current) null else
        androidx.compose.animation.core.rememberInfiniteTransition(label = "drift").animateFloat(
            0f, (2 * Math.PI).toFloat(),
            androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween<Float>(24_000, easing = androidx.compose.animation.core.LinearEasing)),
            label = "phase",
        )
    Box(Modifier.fillMaxSize().drawBehind { waves(still = Motion.reduced, phase = drift?.value ?: 0f) }
        .graphicsLayer { alpha = 1f - out; scaleX = 1f + 0.07f * out; scaleY = 1f + 0.07f * out }
        .onPreviewKeyEvent { if (it.type == KeyEventType.KeyDown) touched++; false }) {
        Column(Modifier.align(Alignment.Center).padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (managing) "Edit profiles" else "Who's watching?", Modifier.arrive(60), fontSize = 30.sp, fontWeight = FontWeight.Light, letterSpacing = (-0.4).sp)
            Spacer(Modifier.height(48.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Top) {
                profiles.forEachIndexed { i, p ->
                    Box(Modifier.arrive(180 + i * 80, rise = 28f)) {
                        PickTile(p.name, if (managing) "Edit" else null, p.kids, tintOf(p), { clock.value }, { focusedIdx = i }, { choose(p) },
                            if (i == start) Modifier.focusRequester(first) else Modifier) { Avatar(p, it) }
                    }
                }
                if (profiles.size < Profiles.MAX) Box(Modifier.arrive(180 + profiles.size * 80, rise = 28f)) {
                    PickTile("Add", null, false, Color(0xFF8B5CFF), { 0f }, { focusedIdx = profiles.size }, onAdd) { AddCircle(it) }
                }
            }
        }
        CardPill(
            if (managing) "Done" else "Edit profiles", if (managing) Icons.Check else Icons.Settings, primary = false, onClick = onManage,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp),
        )
    }
}

private fun tintOf(p: Profile): Color =
    if (p.face == Profiles.KIDS_FACE) Color(0xFFFF4FA3) else Color(Profiles.colours[p.colour.mod(Profiles.colours.size)].first)

/**
 * One avatar on "Who's watching?". When focused it grows with a fine ring hugging it; the ring
 * fills in as the ten-second clock runs.
 */
@Composable
private fun PickTile(
    name: String, action: String?, kids: Boolean, tint: Color, progress: () -> Float, onFocus: () -> Unit, onClick: () -> Unit,
    modifier: Modifier = Modifier, art: @Composable (Dp) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val still = Motion.reduced
    val glow by animateFloatAsState(if (focused) 1f else 0f, if (still) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(), label = "glow")
    val grow by animateFloatAsState(if (focused) 1.14f else 1f, if (still) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = 0.48f, stiffness = 420f), label = "grow")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(150.dp)) {
        Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.requiredSize(230.dp).graphicsLayer { alpha = glow }.background(Brush.radialGradient(listOf(tint.copy(alpha = 0.45f), Color.Transparent))))
            Box(Modifier.size(122.dp).graphicsLayer { scaleX = grow; scaleY = grow }, contentAlignment = Alignment.Center) {
                if (focused) androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val stroke = 2.dp.toPx()
                    val r = size.minDimension / 2 - stroke / 2
                    drawCircle(Color.White.copy(alpha = 0.3f), r, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                    drawArc(
                        Color.White, -90f, 360f * progress(), false,
                        topLeft = Offset(center.x - r, center.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                    )
                }
                Surface(
                    onClick = onClick,
                    modifier = modifier.size(112.dp).onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
                        .semantics { contentDescription = Lang.t(name) + if (kids) ", " + Lang.t("Kids") else "" },
                    shape = ClickableSurfaceDefaults.shape(CircleShape),
                    colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
                ) { art(112.dp) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(name, fontSize = if (focused) 16.sp else 14.sp, fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
            color = if (focused) Color.White else Color.White.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            when {
                action != null && focused -> Text(action, fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                kids -> KidsBadge()
            }
        }
    }
}

/** Deep wine with slow ribbons of light, in Froyer's brand colours. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.waves(still: Boolean = false, phase: Float = 0f) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF5A0F33), Color(0xFF2C0719), Color(0xFF0E0409))))
    drawRect(Brush.radialGradient(listOf(Color(0xFFB8285F).copy(alpha = 0.35f), Color.Transparent), center = Offset(size.width * 0.5f, size.height * 0.05f), radius = size.width * 0.6f))
    val w = size.width
    val h = size.height
    fun ribbon(y0: Float, amp: Float, phase: Float, alpha: Float, width: Float) {
        val path = androidx.compose.ui.graphics.Path()
        val steps = 60
        for (i in 0..steps) {
            val x = w * i / steps
            val y = y0 + amp * kotlin.math.sin((i.toFloat() / steps) * 2f * Math.PI.toFloat() * 0.9f + phase) +
                amp * 0.4f * kotlin.math.sin((i.toFloat() / steps) * 5f + phase * 1.7f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFF4A3C0).copy(alpha = alpha), Color(0xFFFFE3EC).copy(alpha = alpha * 1.3f), Color.Transparent)),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = width))
    }
    if (still) return
    // A soft band and a few fine threads, like light through water.
    ribbon(h * 0.86f, h * 0.05f, 0.3f + phase, 0.05f, h * 0.10f)
    for (k in 0 until 7) ribbon(h * (0.83f + k * 0.010f), h * (0.05f + k * 0.006f), 0.3f + k * 0.18f + phase * (1f + k * 0.07f), 0.10f + (k % 3) * 0.04f, 1.2f + (k % 2))
}

@Composable
private fun PickTile(name: String, action: String?, kids: Boolean, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier, art: @Composable (Dp) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val glow by animateFloatAsState(if (focused) 1f else 0f, label = "glow")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(150.dp)) {
        Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.requiredSize(230.dp).graphicsLayer { alpha = glow }.background(Brush.radialGradient(listOf(tint.copy(alpha = 0.45f), Color.Transparent))))
            // A fine, soft ring with a small gap around the enlarged avatar.
            if (focused) Box(Modifier.size(146.dp).border(2.5.dp, Color.White.copy(alpha = 0.45f), CircleShape))
            Surface(
                onClick = onClick,
                modifier = modifier.bouncyFocus(1.18f).size(112.dp).onFocusChanged { focused = it.isFocused },
                shape = ClickableSurfaceDefaults.shape(CircleShape),
                colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
                border = ClickableSurfaceDefaults.border(
                    border = androidx.tv.material3.Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)), shape = CircleShape),
                    focusedBorder = androidx.tv.material3.Border(BorderStroke(0.dp, Color.Transparent), shape = CircleShape),
                ),
            ) { art(112.dp) }
        }
        Spacer(Modifier.height(6.dp))
        Text(name, fontSize = if (focused) 16.sp else 14.sp, fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
            color = if (focused) Color.White else Color.White.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            when {
                action != null && focused -> Text(action, fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
                kids -> KidsBadge()
            }
        }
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
                modifier = modifier.bouncyFocus(1.1f).size(120.dp).onFocusChanged { focused = it.isFocused },
                shape = ClickableSurfaceDefaults.shape(CircleShape),
                colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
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
                modifier = Modifier.bouncyFocus(1.1f).size(120.dp).onFocusChanged { focused = it.isFocused },
                shape = ClickableSurfaceDefaults.shape(CircleShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color(0xFF3A2470), contentColor = Color.White,
                    focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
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
        modifier = Modifier.bouncyFocus(1.15f).size(48.dp),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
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
        modifier = Modifier.bouncyFocus(1.18f).size(34.dp),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(containerColor = base, focusedContainerColor = base),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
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
            Row(Modifier.semantics { contentDescription = "${digits.length} / 4" }, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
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
        modifier = modifier.bouncyFocus(1.08f).size(54.dp),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = if (label != null) 0.1f else 0f), contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = Color(0xFF111111),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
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
    LaunchedEffect(Unit) { app.foyer.launcher.system.Feedback.play(app.foyer.launcher.system.Sound.TIMES_UP) }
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
            CompositionLocalProvider(LocalPlayful provides true) { Avatar(profile, 96.dp, Modifier.arrive(0, rise = 20f)) }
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
