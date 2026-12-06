package app.foyer.launcher.ui

import android.graphics.Bitmap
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.foyer.launcher.FoyerApp
import app.foyer.launcher.R
import app.foyer.launcher.system.CheckResult
import app.foyer.launcher.system.CompatReport
import app.foyer.launcher.system.Detail
import app.foyer.launcher.system.HomeSetup
import app.foyer.launcher.system.ProMode
import app.foyer.launcher.system.Updater
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.launch

/** A black-on-white QR code for [text], or null when it is too long to encode. */
fun qrBitmap(text: String, size: Int = 512): ImageBitmap? = runCatching {
    val m = QRCodeWriter().encode(
        text, BarcodeFormat.QR_CODE, size, size,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L, EncodeHintType.MARGIN to 1),
    )
    val px = IntArray(size * size) { i -> if (m[i % size, i / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    Bitmap.createBitmap(px, size, size, Bitmap.Config.RGB_565).asImageBitmap()
}.getOrNull()

/** The report text next to a QR code that opens it, pre-filled, as a GitHub issue on a phone. */
@Composable
fun ReportPanel(report: String, url: String, modifier: Modifier = Modifier) {
    val qr = remember(url) { qrBitmap(url) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Column(Modifier.width(420.dp)) {
            Text("Report", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp)).padding(14.dp)) {
                Text(report, fontSize = 10.sp, lineHeight = 14.sp, color = Palette.Dim)
            }
            Spacer(Modifier.height(8.dp))
            Text("Nothing personal is included.", fontSize = 11.sp, color = Palette.Faint)
        }
        Column {
            Text("Scan to send", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            if (qr != null) {
                Box(Modifier.background(Color.White, RoundedCornerShape(12.dp)).padding(10.dp)) {
                    Image(qr, contentDescription = "QR code for the report", modifier = Modifier.size(150.dp))
                }
            } else {
                Text("The report is too long for a QR code on this TV.", fontSize = 11.sp, color = Palette.Faint)
            }
        }
    }
}

/**
 * Shown instead of the normal screens after Froyer crashed twice in a row. It loads nothing
 * that could have caused the crash: no artwork, no lists, no view model.
 */
@Composable
fun SafeModeScreen(onTryAgain: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as FoyerApp
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    val report = remember { CompatReport.text(ctx, listOf(Detail("Safe mode", "on")), app.crashGuard.lastCrash) }
    SafeModeContent(
        message = message,
        report = report,
        reportUrl = CompatReport.issueUrl(report, android.os.Build.MODEL),
        tvHomeOff = app.prefs.proDisabled.isNotEmpty() || HomeSetup.isDefault(ctx),
        onTryAgain = onTryAgain,
        onCheckUpdate = {
            message = "Checking…"
            scope.launch {
                message = when (val r = Updater.check(app.http)) {
                    is CheckResult.Newer -> {
                        if (!Updater.canInstall(ctx)) { Updater.openInstallPermission(ctx); "Allow Froyer to install apps, then press Check again." }
                        else runCatching {
                            Updater.install(ctx, Updater.download(app.http, r.release, ctx.cacheDir) {})
                            "Confirm the install on screen."
                        }.getOrElse { "The update didn't download. Check the internet connection." }
                    }
                    CheckResult.Current -> "No newer version yet. Try again later."
                    CheckResult.Failed -> "Couldn't check. Check the internet connection."
                }
            }
        },
        onGiveHomeBack = {
            message = "Look at the TV: allow debugging if it asks."
            scope.launch {
                message = when (ProMode.restore(ctx, app.prefs)) {
                    is ProMode.Outcome.Done -> "Done. Home opens the TV's own home screen."
                    is ProMode.Outcome.Failed -> "Couldn't change it: turn USB debugging on in Developer options and try again."
                }
            }
        },
    )
}

@Composable
fun SafeModeContent(
    message: String?,
    report: String,
    reportUrl: String,
    tvHomeOff: Boolean,
    onTryAgain: () -> Unit,
    onCheckUpdate: () -> Unit,
    onGiveHomeBack: () -> Unit,
    startWithReport: Boolean = false,
) {
    var showReport by remember { mutableStateOf(startWithReport) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocusWhenReady() }

    Column(
        Modifier.fillMaxSize().background(Palette.Ink).verticalScroll(rememberScrollState()).padding(top = if (showReport) 40.dp else 120.dp, bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HeroIcon(Icons.Refresh, Color(0xFFFF7A59), Color(0xFFFF4FA3))
        Text("Something went wrong", fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
        Spacer(Modifier.height(10.dp))
        Text("Your TV's own home screen is on for now.", fontSize = 14.sp, color = Palette.Dim)
        message?.let { Spacer(Modifier.height(10.dp)); Text(it, fontSize = 13.sp, color = Palette.Accent) }
        Spacer(Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CardPill("Try again", null, primary = true, onClick = onTryAgain, modifier = Modifier.focusRequester(first))
            CardPill("Check for update", null, primary = false, onClick = onCheckUpdate)
            CardPill(if (showReport) "Hide report" else "Send report", null, primary = false, onClick = { showReport = !showReport })
            if (tvHomeOff) CardPill("Use TV home", null, primary = false, onClick = onGiveHomeBack)
        }
        if (showReport) {
            Spacer(Modifier.height(28.dp))
            ReportPanel(report, reportUrl)
        }
    }
}
