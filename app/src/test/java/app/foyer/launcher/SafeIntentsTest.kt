package app.foyer.launcher

import android.content.Intent
import app.cash.paparazzi.Paparazzi
import app.foyer.launcher.system.SafeIntents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Runs on Paparazzi's real Android framework, so Intent parsing is the real thing. */
class SafeIntentsTest {
    @get:Rule val paparazzi = Paparazzi()

    @Test
    fun webLinksCannotReachFroyerOrNamedScreens() {
        val own = "app.foyer.launcher"
        assertNull(SafeIntents.fromWeb("intent:#Intent;package=$own;end", own))
        val i = SafeIntents.fromWeb("intent://x#Intent;scheme=https;component=com.evil/.Hidden;SEL;action=a;end", own)
        assertNotNull(i)
        assertNull(i!!.component)
        assertNull(i.selector)
        assertTrue(i.hasCategory(Intent.CATEGORY_BROWSABLE))
    }

    @Test
    fun appLinksStayInTheirOwnApp() {
        val ctx = paparazzi.context
        assertNull(SafeIntents.fromApp("intent:#Intent;component=${ctx.packageName}/.MainActivity;end", ctx))
        assertNull(SafeIntents.fromApp("intent:#Intent;package=com.other;end", ctx, expectedPackage = "com.netflix.ninja"))
        val ok = SafeIntents.fromApp("intent://title/1#Intent;scheme=nflx;package=com.netflix.ninja;launchFlags=0x10000000;end", ctx, "com.netflix.ninja")
        assertEquals("com.netflix.ninja", ok?.`package`)
        assertEquals(0, ok?.flags)
    }
}
