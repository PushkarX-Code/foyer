package app.foyer.launcher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashGuardTest {
    private val now = 1_000_000_000L

    @Test fun oneCrashIsNotEnough() = assertFalse(CrashGuard.shouldEnterSafeMode(listOf(now - 5_000), now))

    @Test fun twoCrashesWithinAMinuteTriggerSafeMode() =
        assertTrue(CrashGuard.shouldEnterSafeMode(listOf(now - 40_000, now - 5_000), now))

    @Test fun twoCrashesFarApartDoNot() =
        assertFalse(CrashGuard.shouldEnterSafeMode(listOf(now - 9 * 60_000, now - 2 * 60_000), now))

    @Test fun oldCrashesAreForgotten() =
        assertFalse(CrashGuard.shouldEnterSafeMode(listOf(now - 30 * 60_000, now - 29 * 60_000), now))

    @Test fun describesWithoutMessages() {
        val e = IllegalStateException("user@example.com secret")
        e.stackTrace = arrayOf(StackTraceElement("app.foyer.launcher.HomeViewModel", "loadTitles", "HomeViewModel.kt", 42))
        val d = CrashGuard.describe(RuntimeException("wrapper", e))
        assertEquals("IllegalStateException at HomeViewModel.loadTitles:42", d)
        assertFalse("secret" in d)
    }
}
