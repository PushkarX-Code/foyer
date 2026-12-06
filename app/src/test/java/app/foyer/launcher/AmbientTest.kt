package app.foyer.launcher

import app.foyer.launcher.screensaver.Ambient
import org.junit.Assert.assertEquals
import org.junit.Test

class AmbientTest {

    private fun page(title: String, w: Int, h: Int, artist: String, licence: String) = """
        {"title":"File:$title.jpg","imageinfo":[{"width":$w,"height":$h,"thumburl":"https://thumb/$title.jpg",
         "extmetadata":{"ObjectName":{"value":"$title"},"Artist":{"value":"$artist"},"LicenseShortName":{"value":"$licence"}}}]}
    """

    @Test
    fun commonsKeepsLandscapePicturesWithCredits() {
        val json = """{"query":{"pages":[
            ${page("20190401 Lake Moraine", 6000, 4000, "<a href=\\\"x\\\">Jane Doe</a>", "CC BY-SA 4.0")},
            ${page("Panorama", 13000, 1486, "A", "CC0")},
            ${page("Tall tree", 3000, 4500, "B", "CC0")}
        ]}}"""
        val slides = Ambient.parseCommons(json)
        assertEquals(1, slides.size)
        assertEquals("Lake Moraine", slides[0].title)
        assertEquals("Photo: Jane Doe, CC BY-SA 4.0", slides[0].credit)
        assertEquals("https://thumb/20190401 Lake Moraine.jpg", slides[0].model)
    }

    @Test
    fun brokenResponsesGiveNoSlides() {
        assertEquals(0, Ambient.parseCommons("{}").size)
        assertEquals(0, Ambient.parseCommons("not json").size)
    }

    @Test
    fun weatherCodesInWords() {
        assertEquals("Clear", Ambient.condition(0))
        assertEquals("Partly cloudy", Ambient.condition(2))
        assertEquals("Rain", Ambient.condition(63))
        assertEquals("Thunderstorm", Ambient.condition(95))
    }
}
