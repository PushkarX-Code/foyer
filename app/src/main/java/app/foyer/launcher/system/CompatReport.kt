package app.foyer.launcher.system

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.StatFs
import android.view.Display
import app.foyer.launcher.BuildConfig
import java.net.URLEncoder

/** One line of device details, as shown in Settings and in the report. */
data class Detail(val label: String, val value: String)

/**
 * Device details and the opt-in compatibility report. The report contains no accounts, no
 * viewing history and no network details: only what the TV is and how Froyer's setup went.
 * It is never sent by Froyer; the user scans a QR code and sends it from their phone.
 */
object CompatReport {

    fun deviceDetails(context: Context): List<Detail> {
        val am = context.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val mode = display.mode
        @Suppress("DEPRECATION")
        val hdrTypes: List<Int> = display.hdrCapabilities?.supportedHdrTypes?.toList().orEmpty()
        val hdr: List<String> = hdrTypes.mapNotNull {
            when (it) {
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
                else -> null
            }
        }
        val data = StatFs(context.filesDir.absolutePath)
        fun gb(bytes: Long) = "%.1f GB".format(bytes / 1_073_741_824.0)
        return listOf(
            Detail("Model", "${Build.MANUFACTURER} ${Build.MODEL}".trim()),
            Detail("Device code", Build.DEVICE),
            Detail("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"),
            Detail("Memory", "${gb(mem.totalMem)}${if (am.isLowRamDevice) ", low-memory device" else ""}"),
            Detail("Screen", "${maxOf(mode.physicalWidth, mode.physicalHeight)}×${minOf(mode.physicalWidth, mode.physicalHeight)} at ${mode.refreshRate.toInt()} Hz"),
            Detail("HDR", hdr.ifEmpty { listOf("None reported") }.joinToString()),
            Detail("Processor", Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"),
            Detail("Storage free", "${gb(data.availableBytes)} of ${gb(data.totalBytes)}"),
            Detail("Froyer", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"),
        )
    }

    /** The report as plain text; [setup] lines come from the caller (home mode, Pro mode, etc.). */
    fun text(context: Context, setup: List<Detail>, lastCrash: String?): String = buildString {
        appendLine("Froyer compatibility report")
        (deviceDetails(context) + Detail("Firmware", Build.FINGERPRINT)).forEach { appendLine("${it.label}: ${it.value}") }
        setup.forEach { appendLine("${it.label}: ${it.value}") }
        appendLine("Last crash: ${lastCrash ?: "none"}")
    }

    /** A GitHub "new issue" link with the report filled in, for the QR code. */
    fun issueUrl(report: String, model: String): String {
        val title = URLEncoder.encode("Compatibility: $model", "UTF-8")
        val body = URLEncoder.encode(report, "UTF-8")
        return "https://github.com/${BuildConfig.UPDATE_REPO}/issues/new?title=$title&body=$body"
    }
}
