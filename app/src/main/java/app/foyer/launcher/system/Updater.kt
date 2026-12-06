package app.foyer.launcher.system

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import app.foyer.launcher.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/** A newer build published on GitHub. */
data class Release(val versionCode: Int, val versionName: String, val apkUrl: String)

sealed interface CheckResult {
    data class Newer(val release: Release) : CheckResult
    data object Current : CheckResult
    data object Failed : CheckResult
}

/**
 * Updates Froyer from its GitHub releases: CI publishes foyer.apk next to version.json, the
 * app compares version codes and installs with Android's own installer, which asks the user
 * to confirm. No pendrive, no computer.
 */
object Updater {

    private val base get() = "https://github.com/${BuildConfig.UPDATE_REPO}/releases/latest/download"

    /** Parses version.json; null when it is malformed. */
    fun parse(json: String): Release? = runCatching {
        val o = JSONObject(json)
        Release(o.getInt("versionCode"), o.getString("versionName"), "$base/${o.optString("apk", "foyer.apk")}")
    }.getOrNull()

    fun isNewer(release: Release, installedCode: Int = BuildConfig.VERSION_CODE) = release.versionCode > installedCode

    /** Final status of the last install, reported by the system installer. */
    val installStatus = MutableStateFlow<Int?>(null)

    suspend fun check(http: OkHttpClient): CheckResult = withContext(Dispatchers.IO) {
        if (BuildConfig.UPDATE_REPO.isBlank()) return@withContext CheckResult.Current
        val r = runCatching {
            http.newCall(Request.Builder().url("$base/version.json").build()).execute().use { res ->
                if (!res.isSuccessful) null else parse(res.body!!.string())
            }
        }.getOrNull() ?: return@withContext CheckResult.Failed
        if (isNewer(r)) CheckResult.Newer(r) else CheckResult.Current
    }

    /** Downloads the APK, reporting progress 0..1, or -1 when the size is unknown. */
    suspend fun download(http: OkHttpClient, release: Release, dir: File, progress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val out = File(dir, "update.apk")
            http.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { res ->
                check(res.isSuccessful) { "Download failed (${res.code})" }
                val body = res.body!!
                val total = body.contentLength()
                body.byteStream().use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            done += n
                            progress(if (total > 0) (done.toFloat() / total).coerceAtMost(1f) else -1f)
                        }
                    }
                }
            }
            out
        }

    fun canInstall(context: Context) = context.packageManager.canRequestPackageInstalls()

    /** Opens the "install unknown apps" switch for Froyer (or the closest screen this TV has). */
    fun openInstallPermission(context: Context) = HomeSetup.startFirst(
        context,
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
        Intent(Settings.ACTION_SECURITY_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    /** Hands the APK to Android's installer; the TV then asks the user to confirm. */
    fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            .apply { setAppPackageName(context.packageName) }
        val id = installer.createSession(params)
        installStatus.value = null
        try {
            installer.openSession(id).use { session ->
                session.openWrite("froyer.apk", 0, apk.length()).use { out -> apk.inputStream().use { it.copyTo(out) }; session.fsync(out) }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val pi = PendingIntent.getBroadcast(context, id, Intent(context, UpdateResultReceiver::class.java), flags)
                session.commit(pi.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}

/** Shows the system's confirmation screen when the installer asks for it. */
class UpdateResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            // Success restarts Froyer; anything else (cancelled, failed) goes back to the screen.
            Updater.installStatus.value = status
        }
    }
}
