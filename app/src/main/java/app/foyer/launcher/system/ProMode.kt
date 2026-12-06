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
    }

    sealed interface Outcome {
        /** [switchedOff] lists the home screens turned off; empty when Android simply accepted Froyer. */
        data class Done(val switchedOff: List<String>) : Outcome
        data class Failed(val problem: Problem, val detail: String) : Outcome
    }

    suspend fun makeDefault(context: Context, prefs: Prefs): Outcome = withAdb(context) { adb ->
        val me = "${context.packageName}/${MainActivity::class.java.name}"
        adb.shell("cmd package set-home-activity $me")
        if (HomeSetup.isDefault(context)) return@withAdb Outcome.Done(emptyList())

        val targets = HomeSetup.replaceable(HomeSetup.otherHomes(context)).map { it.pkg }.distinct()
        // Some builds exit 0 even when pm refuses, so confirm from its output.
        val off = targets.filter { pkg ->
            val r = adb.shell("pm disable-user --user 0 $pkg")
            r.exitCode == 0 && "disabled" in r.allOutput.lowercase() && "error" !in r.allOutput.lowercase()
        }
        prefs.proDisabled = prefs.proDisabled + off
        adb.shell("cmd package set-home-activity $me")
        if (HomeSetup.isDefault(context)) Outcome.Done(off)
        else Outcome.Failed(Problem.REFUSED, "The TV kept its own home screen.")
    }

    /** Switches back on exactly what Pro mode switched off. */
    suspend fun restore(context: Context, prefs: Prefs): Outcome = withAdb(context) { adb ->
        val back = prefs.proDisabled.filter { pkg ->
            val r = adb.shell("pm enable $pkg")
            r.exitCode == 0 && "error" !in r.allOutput.lowercase()
        }
        prefs.proDisabled = prefs.proDisabled - back.toSet()
        Outcome.Done(back)
    }

    private suspend fun withAdb(context: Context, block: (Dadb) -> Outcome): Outcome = withContext(Dispatchers.IO) {
        try {
            // The TV shows "Allow debugging?" on first use; give the user a minute to answer.
            Dadb.create("127.0.0.1", 5555, keyPair(context), 3_000, 60_000).use { adb ->
                adb.shell("echo ok")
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
