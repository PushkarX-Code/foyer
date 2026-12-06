package app.foyer.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
    )
}

/**
 * First start: 1 welcome, 2 Home button service, 3 optional Pro mode, 4 done. The service
 * status refreshes when the user comes back from the TV's settings.
 */
@Composable
fun OnboardingContent(
    model: SetupModel,
    onOpenService: () -> Unit,
    onRunPro: () -> Unit,
    onFinish: () -> Unit,
    startStep: Int = 0,
) {
    var step by rememberSaveable { mutableIntStateOf(startStep) }
    val primary = remember(step) { FocusRequester() }
    LaunchedEffect(step, model.serviceOn) { primary.requestFocusWhenReady() }

    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(Color(0xFF1C1712), Palette.Ink), radius = 1400f),
        ),
    ) {
        Column(Modifier.padding(start = 96.dp, top = 70.dp).width(520.dp)) {
            Image(painterResource(R.drawable.lockup), contentDescription = "Froyer", modifier = Modifier.height(30.dp))
            Spacer(Modifier.height(44.dp))
            when (step) {
                0 -> {
                    Title("Welcome to Froyer.")
                    Body("A fast, ad-free home screen for this TV. Two quick steps make it open whenever you press Home.")
                    Buttons {
                        ActionButton("Set up", { step = 1 }, Modifier.focusRequester(primary))
                        ActionButton("Not now", onFinish, primary = false)
                    }
                }
                1 -> {
                    Title("Open Froyer with the Home button.")
                    if (model.serviceOn) {
                        Body("Done. Pressing Home and turning on the TV now open Froyer.")
                        Buttons { ActionButton("Next", { step = 2 }, Modifier.focusRequester(primary)) }
                    } else {
                        Body(
                            "In the TV's settings, open Accessibility, choose Froyer Home button and turn it on. " +
                                "Then press Back to return here. It only checks which app just opened, never what's on screen.",
                        )
                        if (model.restrictedSettings) {
                            Note(
                                "If Froyer is greyed out there: open Settings, Apps, Froyer and choose Allow restricted settings, then try again.",
                                Modifier.padding(top = 8.dp),
                            )
                        }
                        Buttons {
                            ActionButton("Open settings", onOpenService, Modifier.focusRequester(primary))
                            ActionButton("Skip", { step = 2 }, primary = false)
                        }
                    }
                }
                2 -> {
                    Title("Optional: Pro mode.")
                    when {
                        model.homeMode == HomeMode.DEFAULT -> {
                            Body("Froyer is now the TV's home screen. No flash of the old one at start-up.")
                            Buttons { ActionButton("Next", { step = 3 }, Modifier.focusRequester(primary)) }
                        }
                        model.proBusy -> Body(model.proMessage ?: "Working…")
                        else -> {
                            Body(
                                "Makes Froyer the TV's only home screen, so the old one never flashes at start-up. " +
                                    "It needs Developer options and USB debugging on (Settings, System, About: press " +
                                    "Android TV OS build 7 times). You can undo it any time in Froyer's Settings.",
                            )
                            model.proMessage?.let { Note(it, Modifier.padding(top = 8.dp)) }
                            Buttons {
                                ActionButton("Turn on Pro mode", onRunPro, Modifier.focusRequester(primary))
                                ActionButton("Skip", { step = 3 }, primary = false)
                            }
                        }
                    }
                }
                else -> {
                    Title("You're all set.")
                    Body("Everything here can be changed later in Settings, the sliders icon at the top right.")
                    Buttons { ActionButton("Start", onFinish, Modifier.focusRequester(primary)) }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomStart).padding(start = 96.dp, bottom = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(4) { i ->
                Box(Modifier.size(if (i == step) 22.dp else 7.dp, 7.dp).background(
                    if (i == step) Color.White else Color.White.copy(alpha = 0.3f), CircleShape,
                ))
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun Body(text: String) {
    Text(text, fontSize = 14.sp, lineHeight = 21.sp, color = Palette.Dim)
}

@Composable
private fun Buttons(content: @Composable () -> Unit) {
    Spacer(Modifier.height(28.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}
