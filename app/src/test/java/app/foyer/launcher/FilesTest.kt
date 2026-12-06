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
}
