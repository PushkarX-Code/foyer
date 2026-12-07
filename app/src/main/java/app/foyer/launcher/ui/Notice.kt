package app.foyer.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A short message at the bottom of the screen in Froyer's own type, in place of the system toast. */
object Notice {
    var text by mutableStateOf<String?>(null)
        private set
    private var tick by mutableIntStateOf(0)

    fun show(message: String) { text = message; tick++ }

    @Composable
    fun Host() {
        LaunchedEffect(tick) { if (text != null) { kotlinx.coroutines.delay(2_800); text = null } }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(
                text != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                val shape = RoundedCornerShape(50)
                Box(
                    Modifier.padding(bottom = 40.dp).background(Color(0xF01B1D24), shape).border(1.dp, Palette.Stroke, shape)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                ) { Text(text.orEmpty(), fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            }
        }
    }
}
