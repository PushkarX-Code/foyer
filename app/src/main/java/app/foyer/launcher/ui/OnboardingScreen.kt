package app.foyer.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.foyer.launcher.HomeViewModel
import app.foyer.launcher.R
import app.foyer.launcher.system.HomeMode

/** What the setup screens need to know and do. */
data class SetupModel(
    val homeMode: HomeMode,
    val serviceOn: Boolean,
    val proBusy: Boolean,
    val proMessage: String?,
    /** Android 13+ greys out accessibility for sideloaded apps until "restricted settings" are allowed. */
    val restrictedSettings: Boolean = false,
)

@Composable
fun OnboardingScreen(vm: HomeViewModel) {
    OnboardingContent(
        model = SetupModel(vm.homeMode, vm.redirectServiceOn, vm.proBusy, vm.proMessage, android.os.Build.VERSION.SDK_INT >= 33),
        onOpenService = { vm.openRedirectSettings() },
        onRunPro = vm::runProMode,
        onFinish = vm::finishOnboarding,
        profiles = vm.profiles,
        onEditProfile = vm::startEdit,
        onAddProfile = vm::addProfile,
        startStep = vm.setupStep,
        onStep = { vm.setupStep = it },
    )
}

/**
 * First start: 1 welcome, 2 profiles, 3 Home button service, 4 optional Pro mode, 5 done. The service
 * status refreshes when the user comes back from the TV's settings.
 */
@Composable
fun OnboardingContent(
    model: SetupModel,
    onOpenService: () -> Unit,
    onRunPro: () -> Unit,
    onFinish: () -> Unit,
    startStep: Int = 0,
    profiles: List<app.foyer.launcher.data.Profile> = listOf(app.foyer.launcher.data.Profiles.default()),
    onEditProfile: (app.foyer.launcher.data.Profile) -> Unit = {},
    onAddProfile: () -> Unit = {},
    onStep: (Int) -> Unit = {},
) {
    var step by rememberSaveable { mutableIntStateOf(startStep) }
    val primary = remember(step) { FocusRequester() }
    LaunchedEffect(step, model.serviceOn) { onStep(step); primary.requestFocusWhenReady() }

    Box(Modifier.fillMaxSize().background(Palette.Ink).background(
        Brush.radialGradient(listOf(Color(0xFF1E2B4D).copy(alpha = 0.7f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(960f, -100f), radius = 1300f),
    )) {
        Column(Modifier.align(Alignment.Center).widthIn(min = 560.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when (step) {
                0 -> {
                    Image(painterResource(R.drawable.lockup), contentDescription = "Froyer", modifier = Modifier.height(40.dp))
                    Spacer(Modifier.height(28.dp))
                    Body("A fast, ad-free home for your TV.")
                    Buttons {
                        CardPill("Get started", null, primary = true, onClick = { step = 1 }, modifier = Modifier.focusRequester(primary))
                        CardPill("Not now", null, primary = false, onClick = onFinish)
                    }
                }
                1 -> {
                    Title("Who's watching?")
                    Body("Add everyone who uses this TV. Kids profiles get their own space.")
                    Spacer(Modifier.height(30.dp))
                    ProfileRow(profiles, profiles.first(), managing = false, onChoose = onEditProfile, onAdd = onAddProfile, first = primary)
                    Buttons { CardPill("Next", null, primary = true, onClick = { step = 2 }) }
                }
                2 -> {
                    HeroIcon(Icons.House, Color(0xFF3A7BFF), Color(0xFF00D4A0))
                    Title("Use the Home button")
                    if (model.serviceOn) {
                        Body("Done. Home now opens here.")
                        Buttons { CardPill("Next", null, primary = true, onClick = { step = 3 }, modifier = Modifier.focusRequester(primary)) }
                    } else {
                        Body("In Accessibility, turn on Froyer Home button, then press Back.")
                        if (model.restrictedSettings) {
                            Spacer(Modifier.height(6.dp))
                            Text("Greyed out? Settings, Apps, Froyer, Allow restricted settings.", fontSize = 11.5.sp, color = Palette.Faint)
                        }
                        Buttons {
                            CardPill("Open settings", null, primary = true, onClick = onOpenService, modifier = Modifier.focusRequester(primary))
                            CardPill("Skip", null, primary = false, onClick = { step = 3 })
                        }
                    }
                }
                3 -> {
                    HeroIcon(Icons.Bolt, Color(0xFFFFB13B), Color(0xFFFF4FA3))
                    Title("Pro mode")
                    when {
                        model.homeMode == HomeMode.DEFAULT -> {
                            Body("Done. No flash at start-up.")
                            Buttons { CardPill("Next", null, primary = true, onClick = { step = 4 }, modifier = Modifier.focusRequester(primary)) }
                        }
                        model.proBusy -> Body(model.proMessage ?: "Working…")
                        else -> {
                            Body("No flash of the old home screen at start-up. Needs USB debugging.")
                            model.proMessage?.let { Spacer(Modifier.height(6.dp)); Text(it, fontSize = 11.5.sp, color = Palette.Accent) }
                            Buttons {
                                CardPill("Turn on", null, primary = true, onClick = onRunPro, modifier = Modifier.focusRequester(primary))
                                CardPill("Skip", null, primary = false, onClick = { step = 4 })
                            }
                        }
                    }
                }
                else -> {
                    HeroIcon(Icons.Check, Color(0xFF00D4A0), Color(0xFF3A7BFF))
                    Title("You're all set")
                    Body("Change anything later in Settings.")
                    Buttons { CardPill("Start", null, primary = true, onClick = onFinish, modifier = Modifier.focusRequester(primary)) }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(5) { i ->
                Box(Modifier.size(if (i == step) 22.dp else 7.dp, 7.dp).background(
                    if (i == step) Color.White else Color.White.copy(alpha = 0.3f), CircleShape,
                ))
            }
        }
    }
}

/** A large rounded icon on a soft colour field, in the same style as the tool tiles. */
@Composable
fun HeroIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, a: Color, b: Color) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
    Box(contentAlignment = Alignment.Center) {
        // A soft halo of the same colours behind the tile.
        Box(Modifier.size(150.dp).background(Brush.radialGradient(listOf(a.copy(alpha = 0.28f), Color.Transparent))))
        Box(
            Modifier.size(88.dp)
                .background(Color(0xFF14101F), shape)
                .background(Brush.radialGradient(listOf(a, Color.Transparent), center = androidx.compose.ui.geometry.Offset(30f, 24f), radius = 190f), shape)
                .background(Brush.radialGradient(listOf(b.copy(alpha = 0.9f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(170f, 170f), radius = 170f), shape)
                .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
            contentAlignment = Alignment.Center,
        ) { androidx.tv.material3.Icon(Icons.filled(icon), null, Modifier.size(36.dp), tint = Color.White) }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Title(text: String) {
    Text(text, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Body(text: String) {
    Text(text, fontSize = 14.sp, lineHeight = 21.sp, color = Palette.Dim, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable
private fun Buttons(content: @Composable () -> Unit) {
    Spacer(Modifier.height(28.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}
