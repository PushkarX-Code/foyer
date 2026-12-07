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

    @Test
    fun cleanUpNeverTouchesWhatTheTvNeeds() {
        val d = app.foyer.launcher.data.Debloat
        assertEquals(true, d.safe("com.miui.tv.analytics", emptySet()))
        assertEquals(false, d.safe("com.mitv.overseaservice", emptySet()))
        assertEquals(false, d.safe("com.google.android.apps.mediashell", emptySet()))
        assertEquals(false, d.safe("com.mitv.toolhouse", setOf("com.mitv.toolhouse")))
        // Nothing on the list is on the keep list.
        d.groups.flatMap { it.packages }.forEach { assertEquals(it, true, d.safe(it, emptySet())) }
    }

    @Test
    fun lastUsedInWords() {
        val now = 10 * 86_400_000L
        assertEquals("Used today", app.foyer.launcher.ui.lastUsedWords(now - 3_600_000, now))
        assertEquals("Used yesterday", app.foyer.launcher.ui.lastUsedWords(now - 86_400_000, now))
        assertEquals("Not used this week", app.foyer.launcher.ui.lastUsedWords(0, now))
    }

    @Test
    fun adBlockCommands() {
        val ab = app.foyer.launcher.system.AdBlock
        assertEquals(listOf("settings put global private_dns_specifier dns.adguard-dns.com", "settings put global private_dns_mode hostname"),
            ab.commands(app.foyer.launcher.system.AdBlock.Level.ADS))
        assertEquals("settings put global private_dns_mode opportunistic", ab.commands(app.foyer.launcher.system.AdBlock.Level.OFF).first())
    }

    @Test
    fun browserBlocksAdServersAndTheirSubdomains() {
        val b = app.foyer.launcher.browser.Blocklist(java.io.File("/nonexistent"))
        assertEquals(true, b.blocks("doubleclick.net"))
        assertEquals(true, b.blocks("stats.g.doubleclick.net"))
        assertEquals(false, b.blocks("netflix.com"))
        assertEquals(false, b.blocks("net"))
        assertEquals(false, b.blocks(null))
        assertEquals(setOf("ads.example.com", "tracker.example.org"),
            app.foyer.launcher.browser.Blocklist.parse("# comment\nads.example.com\n\ntracker.example.org  # note\nnot a host\n"))
    }

    @Test
    fun siteNames() {
        assertEquals("Wikipedia", app.foyer.launcher.browser.siteName("https://en.wikipedia.org/wiki/Dune"))
        assertEquals("Bbc", app.foyer.launcher.browser.siteName("https://www.bbc.com/news"))
    }

    @Test
    fun justWatchPicksTheRightTitleAndItsOffers() {
        val json = """{"data":{"popularTitles":{"edges":[
          {"node":{"id":"tm1","objectType":"MOVIE","content":{"title":"Dune: Part Two (Fan Cut)","originalReleaseYear":2025},"offers":[]}},
          {"node":{"id":"tm2","objectType":"MOVIE","content":{"title":"Dune: Part Two","originalReleaseYear":2024},"offers":[
            {"monetizationType":"FLATRATE","deeplinkURL":"intent://www.primevideo.com/detail/0X#Intent;package=com.amazon.amazonvideo.livingroom;scheme=https;end","standardWebURL":"https://www.primevideo.com/detail/0X","package":{"clearName":"Amazon Prime Video","technicalName":"amazonprime"}},
            {"monetizationType":"RENT","deeplinkURL":null,"standardWebURL":"https://play.google.com/x","package":{"clearName":"Google Play Movies","technicalName":"play"}}
          ]}}]}}}"""
        val offers = app.foyer.launcher.data.JustWatch.parse(json, "Dune: Part Two", 2024)
        assertEquals(2, offers.size)
        assertEquals("FLATRATE", offers[0].kind)
        assertEquals(true, offers[0].deeplink!!.startsWith("intent://"))
        assertEquals(null, offers[1].deeplink)
        assertEquals(0, app.foyer.launcher.data.JustWatch.parse(json, "Interstellar", 2014).size)
    }

    @Test
    fun webLinksMatchTheirApps() {
        val jw = app.foyer.launcher.data.JustWatch
        assertEquals(true, jw.webBelongsTo("www.netflix.com", "com.netflix.ninja"))
        assertEquals(true, jw.webBelongsTo("www.primevideo.com", "com.amazon.amazonvideo.livingroom"))
        assertEquals(false, jw.webBelongsTo("www.netflix.com", "com.amazon.amazonvideo.livingroom"))
    }
}
