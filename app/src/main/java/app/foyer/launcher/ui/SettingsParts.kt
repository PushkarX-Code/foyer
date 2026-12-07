package app.foyer.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface
import androidx.tv.material3.Text

/** A short message in the top bar, such as "Update ready" or "Finish setup". */
data class TopNotice(val text: String, val onClick: () -> Unit)

val LocalTopNotice = compositionLocalOf<TopNotice?> { null }

private val RowShape = RoundedCornerShape(12.dp)

/** One line in Settings, styled like TV settings: white when focused. */
@Composable
fun SettingRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    enabled: Boolean = true,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    chevron: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 40.dp),
        shape = ClickableSurfaceDefaults.shape(RowShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF111111),
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Color.White.copy(alpha = 0.35f),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                StateIcon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, fontSize = 11.sp, lineHeight = 15.sp, color = LocalContentColor.current.copy(alpha = 0.62f))
                }
            }
            if (value != null) {
                Spacer(Modifier.width(12.dp))
                Text(value, fontSize = 12.sp, color = LocalContentColor.current.copy(alpha = 0.7f))
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
            if (chevron) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Chevron, contentDescription = null, modifier = Modifier.size(13.dp), tint = LocalContentColor.current.copy(alpha = 0.45f))
            }
        }
    }
}

@Composable
fun ToggleRow(title: String, checked: Boolean, onToggle: (Boolean) -> Unit, subtitle: String? = null) {
    SettingRow(title, onClick = { onToggle(!checked) }, subtitle = subtitle, trailing = { Toggle(checked) })
}

/** A choice in a list of options; [selected] shows a check. */
@Composable
fun OptionRow(title: String, selected: Boolean, onClick: () -> Unit, subtitle: String? = null, modifier: Modifier = Modifier) {
    SettingRow(title, onClick, modifier, subtitle = subtitle, trailing = {
        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            if (selected) Icon(Icons.Check, contentDescription = "Selected", modifier = Modifier.size(16.dp))
        }
    })
}

@Composable
private fun Toggle(on: Boolean) {
    val track = if (on) Palette.Good else LocalContentColor.current.copy(alpha = 0.25f)
    Box(
        Modifier.width(32.dp).height(18.dp).background(track, RoundedCornerShape(50)).padding(2.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(14.dp).background(Color.White, CircleShape))
    }
}

/** A row that turns into a text field when pressed, such as a city name. */
@Composable
fun TextFieldRow(title: String, value: String, placeholder: String, onDone: (String) -> Unit) {
    var editing by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    if (!editing) {
        SettingRow(title, { editing = true }, value = value.ifBlank { "Not set" }, chevron = true)
        return
    }
    var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(value) }
    val field = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    androidx.compose.runtime.LaunchedEffect(Unit) { field.requestFocusWhenReady(); keyboard?.show() }
    fun done() { keyboard?.hide(); editing = false; onDone(text) }
    Row(
        Modifier.fillMaxWidth().height(44.dp).background(Color.White, RowShape).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFF111111))
        Spacer(Modifier.width(16.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (text.isEmpty()) Text(placeholder, fontSize = 13.sp, color = Color(0x80111111))
            androidx.compose.foundation.text.BasicTextField(
                value = text,
                onValueChange = { text = it.take(40) },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = Inter, fontSize = 13.sp, color = Color(0xFF111111), textAlign = androidx.compose.ui.text.style.TextAlign.End),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF111111)),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { done() }),
                modifier = Modifier.fillMaxWidth().focusRequester(field),
            )
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 6.dp),
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = Palette.Faint,
    )
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier.padding(horizontal = 16.dp, vertical = 6.dp), fontSize = 11.sp, lineHeight = 16.sp, color = Palette.Dim)
}

/** Big rounded button used on setup screens. */
@Composable
fun ActionButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (primary) Color.White.copy(alpha = 0.16f) else Color.Transparent,
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color(0xFF0B0B0B),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
    ) {
        Box(Modifier.fillMaxHeight().padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun NoticeChip(notice: TopNotice) {
    Surface(
        onClick = notice.onClick,
        modifier = Modifier.height(26.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Palette.Accent.copy(alpha = 0.22f),
            contentColor = Palette.Accent,
            focusedContainerColor = Palette.Accent,
            focusedContentColor = Color(0xFF1A1206),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
    ) {
        Row(Modifier.fillMaxHeight().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text(notice.text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
