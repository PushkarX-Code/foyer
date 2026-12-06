package app.foyer.launcher.system

import android.content.Context
import app.foyer.launcher.MainActivity
import app.foyer.launcher.data.Prefs
import dadb.AdbKeyPair
import dadb.Dadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.ConnectException

/**
 * Makes Froyer the TV's real home screen without a computer: it talks to the TV's own
 * debugging service on this device (127.0.0.1:5555), which the user approves once on screen.
 * It first asks Android to prefer Froyer for Home, and only if the TV ignores that does it
 * switch the other home screen off. Everything it switches off is recorded for Restore.
 */
object ProMode {

    enum class Problem {
        /** Developer options or USB/network debugging is off. */
        DEBUGGING_OFF,
        /** The "Allow debugging?" prompt was declined or timed out. */
        NOT_ALLOWED,
        /** Connected, but the TV refused the change. */
        REFUSED,
        /** Switching the TV's home off could leave it restarting or on a black screen. */
        UNSAFE,
    }

    sealed interface Outcome {
        /** [switchedOff] lists the home screens turned off; empty when Android simply accepted Froyer. */
        data class Done(val switchedOff: List<String>) : Outcome
        data class Failed(val problem: Problem, val detail: String) : Outcome
    }

    suspend fun makeDefault(context: Context, prefs: Prefs): Outcome = withAdb(context) { adb ->
        val me = "${context.packageName}/${MainActivity::class.java.name}"
        // Ask nicely first: the home role (Android 10+) and the preferred home activity.
        adb.shell("cmd role add-role-holder --user 0 android.app.role.HOME ${context.packageName}")
        adb.shell("cmd package set-home-activity $me")
        if (HomeSetup.isDefault(context)) return@withAdb Outcome.Done(emptyList())

        val homes = HomeSetup.otherHomes(context)
        if (HomeSetup.blockers(homes).isNotEmpty()) {
            return@withAdb Outcome.Failed(Problem.UNSAFE, HomeSetup.blockers(homes).joinToString { it.pkg })
        }

        // Some builds exit 0 even when pm refuses, so confirm from its output.
        val off = HomeSetup.replaceable(homes).map { it.pkg }.distinct().filter { pkg ->
            val r = adb.shell("pm disable-user --user 0 $pkg")
            r.exitCode == 0 && "disabled" in r.allOutput.lowercase() && "error" !in r.allOutput.lowercase()
        }
        adb.shell("cmd package set-home-activity $me")
        if (HomeSetup.isDefault(context)) {
            prefs.proDisabled = prefs.proDisabled + off
            return@withAdb Outcome.Done(off)
        }
        // The TV still won't hand Home to Froyer (some Xiaomi firmware pins its own home):
        // leaving its home switched off would mean a black screen, so put everything back now.
        off.forEach { adb.shell("pm enable $it") }
        Outcome.Failed(Problem.REFUSED, "The TV kept its own home screen.")
    }

    /**
     * Hands Home back to the TV: switches on exactly what Pro mode switched off, gives up the
     * home role and points Home at the TV's own home screen again.
     */
    suspend fun restore(context: Context, prefs: Prefs): Outcome = withAdb(context) { adb ->
        val back = prefs.proDisabled.filter { pkg ->
            val r = adb.shell("pm enable $pkg")
            r.exitCode == 0 && "error" !in r.allOutput.lowercase()
        }
        prefs.proDisabled = prefs.proDisabled - back.toSet()
        adb.shell("cmd role remove-role-holder --user 0 android.app.role.HOME ${context.packageName}")
        HomeSetup.replaceable(HomeSetup.otherHomes(context)).firstOrNull()?.let { home ->
            adb.shell("cmd package set-home-activity ${home.pkg}/${home.cls}")
        }
        Outcome.Done(back)
    }

    /** Lets Froyer read which apps were used recently, on TVs that hide that setting. */
    suspend fun grantUsageAccess(context: Context): Outcome = withAdb(context) { adb ->
        val r = adb.shell("appops set ${context.packageName} GET_USAGE_STATS allow")
        if (Usage.granted(context)) Outcome.Done(emptyList())
        else Outcome.Failed(Problem.REFUSED, r.allOutput)
    }

    /** Makes Froyer's screensaver the TV's own, on TVs whose settings don't list other screensavers. */
    suspend fun setScreensaver(context: Context): Outcome = withAdb(context) { adb ->
        val me = "${context.packageName}/app.foyer.launcher.screensaver.FroyerDream"
        adb.shell("settings put secure screensaver_components $me")
        adb.shell("settings put secure screensaver_enabled 1")
        val now = adb.shell("settings get secure screensaver_components").allOutput
        if (me in now) Outcome.Done(emptyList()) else Outcome.Failed(Problem.REFUSED, now)
    }

    /** "All files access" for Files, on TVs that hide that setting. */
    suspend fun grantAllFiles(context: Context): Outcome = withAdb(context) { adb ->
        val r = adb.shell("appops set --uid ${context.packageName} MANAGE_EXTERNAL_STORAGE allow")
        if (app.foyer.launcher.data.Files.canReadAll(context)) Outcome.Done(emptyList())
        else Outcome.Failed(Problem.REFUSED, r.allOutput)
    }

    /**
     * Switches the TV maker's apps off (disable-user, never uninstall) or back on. Returns the
     * packages that changed; [Debloat.safe] is checked again right before each one.
     */
    suspend fun setEnabled(context: Context, pkgs: List<String>, on: Boolean): Outcome = withAdb(context) { adb ->
        val homes = HomeSetup.otherHomes(context).map { it.pkg }.toSet()
        val changed = pkgs.filter { pkg ->
            if (!on && !app.foyer.launcher.data.Debloat.safe(pkg, homes)) return@filter false
            val r = adb.shell(if (on) "pm enable $pkg" else "pm disable-user --user 0 $pkg")
            r.exitCode == 0 && "error" !in r.allOutput.lowercase() && "exception" !in r.allOutput.lowercase()
        }
        Outcome.Done(changed)
    }

    /** Switches the TV's Private DNS to [level] and checks the TV kept it. */
    suspend fun setDns(context: Context, level: AdBlock.Level): Outcome = withAdb(context) { adb ->
        AdBlock.commands(level).forEach { adb.shell(it) }
        val mode = adb.shell("settings get global private_dns_mode").allOutput.trim()
        val host = adb.shell("settings get global private_dns_specifier").allOutput.trim()
        val ok = if (level.host == null) mode != "hostname" else mode == "hostname" && host == level.host
        if (ok) Outcome.Done(emptyList()) else Outcome.Failed(Problem.REFUSED, "$mode $host")
    }

    /** Sends the remote's sleep key. Only used once the TV already trusts Froyer's key. */
    suspend fun sleep(context: Context): Outcome = withAdb(context) { adb ->
        adb.shell("input keyevent KEYCODE_SLEEP")
        Outcome.Done(emptyList())
    }

    private suspend fun withAdb(context: Context, block: (Dadb) -> Outcome): Outcome = withContext(Dispatchers.IO) {
        try {
            // The TV shows "Allow debugging?" on first use; give the user a minute to answer.
            Dadb.create("127.0.0.1", 5555, keyPair(context), 3_000, 60_000).use { adb ->
                adb.shell("echo ok")
                Prefs(context).adbTrusted = true
                block(adb)
            }
        } catch (e: ConnectException) {
            Outcome.Failed(Problem.DEBUGGING_OFF, e.message.orEmpty())
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            if ("refused" in msg.lowercase()) Outcome.Failed(Problem.DEBUGGING_OFF, msg)
            else Outcome.Failed(Problem.NOT_ALLOWED, msg)
        }
    }

    private fun keyPair(context: Context): AdbKeyPair {
        val dir = File(context.filesDir, "adb").apply { mkdirs() }
        val priv = File(dir, "adbkey"); val pub = File(dir, "adbkey.pub")
        if (!priv.exists() || !pub.exists()) AdbKeyPair.generate(priv, pub)
        return AdbKeyPair.read(priv, pub)
    }
}
