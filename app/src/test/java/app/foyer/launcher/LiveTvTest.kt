package app.foyer.launcher

import app.foyer.launcher.live.LiveTv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveTvTest {
    private val m3u = """
        #EXTM3U
        #EXTINF:-1 tvg-id="a" tvg-logo="https://x/a.png" group-title="News",Aaj Tak (720p)
        https://a.example/live.m3u8
        #EXTINF:-1 tvg-id="b" group-title="Music",Music One [Geo-blocked]
        #EXTVLCOPT:http-user-agent=Mozilla/5.0
        #EXTVLCOPT:http-referrer=https://b.example/
        https://b.example/live.m3u8
        #EXTINF:-1 group-title="News",DD News
        https://c.example/live.m3u8
    """.trimIndent()

    @Test
    fun parsesChannels() {
        val c = LiveTv.parse(m3u)
        assertEquals(3, c.size)
        assertEquals("Aaj Tak", c[0].name)
        assertEquals("https://x/a.png", c[0].logo)
        assertEquals("News", c[0].group)
        assertNull(c[2].logo)
        assertEquals("Mozilla/5.0", c[1].userAgent)
        assertEquals("https://b.example/", c[1].referrer)
    }

    @Test
    fun favouritesFirstThenBiggestGroups() {
        val c = LiveTv.parse(m3u)
        val rows = LiveTv.rows(c, setOf("https://b.example/live.m3u8"))
        assertEquals("Favourites", rows[0].first)
        assertEquals("News", rows[1].first)
        assertEquals(2, rows[1].second.size)
    }
}
