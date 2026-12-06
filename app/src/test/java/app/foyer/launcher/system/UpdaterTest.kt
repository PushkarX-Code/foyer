package app.foyer.launcher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {

    @Test
    fun readsVersionJson() {
        val r = Updater.parse("""{"versionCode": 12, "versionName": "0.1.12", "apk": "foyer.apk"}""")!!
        assertEquals(12, r.versionCode)
        assertEquals("0.1.12", r.versionName)
        assertTrue(r.apkUrl.endsWith("/releases/latest/download/foyer.apk"))
    }

    @Test
    fun defaultsTheApkName() {
        assertTrue(Updater.parse("""{"versionCode": 3, "versionName": "0.1.3"}""")!!.apkUrl.endsWith("/foyer.apk"))
    }

    @Test
    fun rejectsBrokenFiles() {
        assertNull(Updater.parse("not json"))
        assertNull(Updater.parse("""{"versionName": "0.1.3"}"""))
    }

    @Test
    fun onlyOffersNewerBuilds() {
        val r = Release(10, "0.1.10", "x")
        assertTrue(Updater.isNewer(r, installedCode = 9))
        assertFalse(Updater.isNewer(r, installedCode = 10))
        assertFalse(Updater.isNewer(r, installedCode = 11))
    }
}
