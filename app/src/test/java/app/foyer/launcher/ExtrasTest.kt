package app.foyer.launcher

import android.view.KeyEvent
import app.foyer.launcher.system.HiddenMenus
import app.foyer.launcher.system.KeyAction
import app.foyer.launcher.system.RemoteKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtrasTest {
    @Test
    fun keyMapRoundTripAndProtectedKeys() {
        val map = mapOf(183 to KeyAction.OpenApp("com.netflix.ninja"), 184 to KeyAction.Live, KeyEvent.KEYCODE_BACK to KeyAction.Home)
        val back = RemoteKeys.parse(RemoteKeys.toJson(map))
        assertEquals(KeyAction.OpenApp("com.netflix.ninja"), back[183])
        assertEquals(KeyAction.Live, back[184])
        assertFalse(back.containsKey(KeyEvent.KEYCODE_BACK))
        assertFalse(RemoteKeys.canMap(KeyEvent.KEYCODE_DPAD_CENTER))
        assertFalse(RemoteKeys.canMap(KeyEvent.KEYCODE_VOLUME_UP))
        assertTrue(RemoteKeys.canMap(KeyEvent.KEYCODE_PROG_RED))
        assertTrue(RemoteKeys.parse("not json").isEmpty())
    }

    @Test
    fun hiddenMenuNames() {
        assertTrue(HiddenMenus.looksHidden("com.mitv.factory.FactoryMenuActivity"))
        assertTrue(HiddenMenus.looksHidden("com.android.settings.TestingSettings"))
        assertFalse(HiddenMenus.looksHidden("com.netflix.ninja.MainActivity"))
    }
}
