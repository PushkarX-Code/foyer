package app.foyer.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.foyer.launcher.data.Files
import app.foyer.launcher.data.Volume
import app.foyer.launcher.system.Detail
import app.foyer.launcher.system.SpeedTest

enum class InfoSection(val label: String) { OVERVIEW("Overview"), NETWORK("Network"), STORAGE("Storage"), SPEED("Speed test"), PATTERNS("Test patterns"), HIDDEN("Hidden menus") }

data class SpeedState(val running: Boolean = false, val mbps: Double? = null, val pingMs: Int? = null, val failed: Boolean = false)

data class TvInfoState(
    val device: List<Detail>,
    val live: List<Detail>,
    val network: List<Detail>,
    val volumes: List<Volume>,
    val speed: SpeedState,
)

/** TV info bound to the view model; live figures refresh every few seconds while it's open. */
@Composable
fun TvInfoScreen(vm: app.foyer.launcher.HomeViewModel) {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(5_000); tick++ } }
    val info = remember(tick, vm.speed) { vm.tvInfo() }
    LaunchedEffect(Unit) { vm.scanHiddenMenus() }
    TvInfoContent(info, { vm.screen = app.foyer.launcher.Screen.HOME }, vm::runSpeedTest,
        hidden = vm.hiddenMenus, onPatterns = { vm.screen = app.foyer.launcher.Screen.PATTERNS }, onHidden = vm::openHiddenMenu)
}

@Composable
fun TvInfoContent(
    state: TvInfoState, onBack: () -> Unit, onRunSpeed: () -> Unit, start: InfoSection = InfoSection.OVERVIEW,
    hidden: List<app.foyer.launcher.system.HiddenMenu>? = null, onPatterns: () -> Unit = {}, onHidden: (app.foyer.launcher.system.HiddenMenu) -> Unit = {},
) {
    var section by remember(start) { mutableStateOf(start) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocusWhenReady() }
    Box(Modifier.fillMaxSize().background(Palette.Ink)) {
        Row(Modifier.fillMaxSize().padding(start = 44.dp, end = 44.dp, top = 40.dp)) {
            Column(Modifier.width(224.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ToolHeader("TV info", onBack)
                InfoSection.entries.forEach { s ->
                    RailRow(
                        s.label, null,
                        when (s) {
                            InfoSection.OVERVIEW -> Icons.Tv; InfoSection.NETWORK -> Icons.Wifi; InfoSection.STORAGE -> Icons.HardDrive
                            InfoSection.SPEED -> Icons.Gauge; InfoSection.PATTERNS -> Icons.Picture; InfoSection.HIDDEN -> Icons.Cpu
                        },
                        selected = s == section, onClick = { section = s },
                        modifier = (if (s == start) Modifier.focusRequester(first) else Modifier).onFocusGained { section = s },
                    )
                }
            }
            Spacer(Modifier.width(32.dp))
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                Text(section.label, Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                when (section) {
                    InfoSection.OVERVIEW -> {
                        Group { state.device.forEach { SettingRow(it.label, {}, value = it.value) } }
                        Group("Right now") { state.live.forEach { SettingRow(it.label, {}, value = it.value) } }
                    }
                    InfoSection.NETWORK -> Group { state.network.forEach { SettingRow(it.label, {}, value = it.value) } }
                    InfoSection.STORAGE -> state.volumes.forEach { v -> StorageCard(v) }
                    InfoSection.SPEED -> SpeedCard(state.speed, onRunSpeed)
                    InfoSection.PATTERNS -> {
                        Status("Full-screen pictures for setting up the picture and spotting dead pixels. Left and right change pattern.")
                        Spacer(Modifier.height(10.dp))
                        CardPill("Start", Icons.Play, primary = true, onClick = onPatterns)
                    }
                    InfoSection.HIDDEN -> {
                        Status("Factory and engineering screens this TV lets apps open. They can change calibration or reset the TV, so only change what you understand.")
                        when {
                            hidden == null -> Status("Looking…")
                            hidden.isEmpty() -> Status("This TV doesn't share any.")
                            else -> Group { hidden.forEach { m -> SettingRow(m.title, { onHidden(m) }, subtitle = m.pkg, chevron = true) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageCard(v: Volume) {
    Spacer(Modifier.height(10.dp))
    Column(Modifier.fillMaxWidth().background(Color(0xFF16171B), RoundedCornerShape(16.dp)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(v.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("${Files.size(v.free)} free of ${Files.size(v.total)}", fontSize = 12.sp, color = Palette.Dim)
        }
        Spacer(Modifier.height(12.dp))
        val used = if (v.total > 0) (1f - v.free.toFloat() / v.total).coerceIn(0f, 1f) else 0f
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.1f))) {
            Box(Modifier.fillMaxWidth(used).fillMaxHeight().clip(RoundedCornerShape(50))
                .background(if (used > 0.9f) Color(0xFFFF6B61) else Color.White))
        }
    }
}

@Composable
private fun SpeedCard(s: SpeedState, onRun: () -> Unit) {
    Spacer(Modifier.height(10.dp))
    Box(
        Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1B2433), Color(0xFF0B0D12)))),
    ) {
        Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 28.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(s.mbps?.let { if (it >= 100) "%.0f".format(it) else "%.1f".format(it) } ?: "–",
                    fontSize = 64.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp, lineHeight = 64.sp)
                Spacer(Modifier.width(10.dp))
                Text("Mbps", Modifier.padding(bottom = 10.dp), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Palette.Dim)
            }
            Text(
                when {
                    s.failed -> "Couldn't reach the test server. Check the connection."
                    s.running -> "Testing download speed…"
                    s.mbps != null -> SpeedTest.verdict(s.mbps) + (s.pingMs?.let { " · Ping $it ms" } ?: "")
                    else -> "Download speed and response time"
                },
                fontSize = 12.5.sp, color = Color.White.copy(alpha = 0.75f),
            )
            Spacer(Modifier.height(18.dp))
            CardPill(if (s.mbps != null || s.failed) "Test again" else "Start test", Icons.Gauge, primary = true, onClick = onRun, enabled = !s.running)
        }
    }
    Spacer(Modifier.height(8.dp))
    Status("Uses Cloudflare's speed test servers. About 20 to 100 MB of data.")
}
