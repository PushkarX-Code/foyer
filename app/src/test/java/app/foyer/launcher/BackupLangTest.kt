package app.foyer.launcher

import app.foyer.launcher.data.Backup
import app.foyer.launcher.ui.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class BackupLangTest {
    @Test
    fun backupRoundTripSkipsDeviceKeys() {
        val files = mapOf(
            "foyer" to mapOf("my_list" to "[]", "only_mine" to true, "adb_trusted" to true, "used_minutes" to 40, "live_favourites" to setOf("a", "b")),
            "foyer_p_kids" to mapOf("app_order" to "x,y", "sleep_at" to 5L),
        )
        val back = Backup.parse(Backup.export(files, 1L).toString())!!
        assertEquals("[]", back["foyer"]!!["my_list"])
        assertEquals(true, back["foyer"]!!["only_mine"])
        assertEquals(setOf("a", "b"), back["foyer"]!!["live_favourites"])
        assertFalse(back["foyer"]!!.containsKey("adb_trusted"))
        assertFalse(back["foyer"]!!.containsKey("used_minutes"))
        assertEquals(5L, back["foyer_p_kids"]!!["sleep_at"])
        assertNull(Backup.parse("{\"app\":\"other\"}"))
    }

    @Test
    fun hindiLookupAndPatterns() {
        Lang.setting = "hi"
        try {
            assertEquals("सेटिंग", Lang.t("Settings"))
            assertEquals("नमस्ते, Aarav", Lang.t("Hi, Aarav"))
            assertEquals("45 मिनट बाकी", Lang.t("45 min left"))
            assertEquals("Netflix", Lang.t("Netflix"))
        } finally {
            Lang.setting = "en"
        }
        assertEquals("Settings", Lang.t("Settings"))
    }
}
