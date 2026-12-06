package app.foyer.launcher

import app.foyer.launcher.data.Files
import app.foyer.launcher.data.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class FilesTest {
    @Test
    fun kindsByExtension() {
        assertEquals(Kind.VIDEO, Files.kind("Holiday.MKV"))
        assertEquals(Kind.IMAGE, Files.kind("beach.jpeg"))
        assertEquals(Kind.AUDIO, Files.kind("song.flac"))
        assertEquals(Kind.APK, Files.kind("vlc.apk"))
        assertEquals(Kind.OTHER, Files.kind("notes"))
        assertEquals(Kind.FOLDER, Files.kind("Movies", isDir = true))
    }

    @Test
    fun sizesInWords() {
        assertEquals("512 B", Files.size(512))
        assertEquals("2 KB", Files.size(2048))
        assertEquals("1.5 MB", Files.size(1_572_864))
        assertEquals("28.6 GB", Files.size((28.6 * (1L shl 30)).toLong()))
    }

    @Test
    fun speedInWords() {
        val st = app.foyer.launcher.system.SpeedTest
        assertEquals(80.0, st.mbps(10_000_000, 1_000_000_000), 0.001)
        assertEquals("Enough for 4K HDR", st.verdict(48.0))
        assertEquals("Enough for HD", st.verdict(7.5))
        assertEquals("Too slow for smooth streaming", st.verdict(1.2))
        assertEquals("Good", app.foyer.launcher.system.TvInfo.signalWords(-60))
    }
}
