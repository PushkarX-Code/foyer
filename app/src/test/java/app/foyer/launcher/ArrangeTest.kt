package app.foyer.launcher

import app.foyer.launcher.data.AppRow
import app.foyer.launcher.data.Arrange
import app.foyer.launcher.system.SleepTimer
import app.foyer.launcher.system.StartTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class ArrangeTest {

    private val apps = listOf("netflix", "youtube", "prime", "spotify", "plex")

    @Test
    fun savedOrderFirstThenNewAppsInDefaultOrder() {
        val ordered = Arrange.order(apps, listOf("plex", "gone", "youtube")) { it }
        assertEquals(listOf("plex", "youtube", "netflix", "prime", "spotify"), ordered)
    }

    @Test
    fun moveStopsAtTheEnds() {
        assertEquals(listOf("youtube", "netflix", "prime", "spotify", "plex"), Arrange.move(apps, "netflix", 1))
        assertEquals(apps, Arrange.move(apps, "netflix", -1))
        assertEquals(listOf("youtube", "prime", "spotify", "plex", "netflix"), Arrange.move(apps, "netflix", 9))
        assertEquals(apps, Arrange.move(apps, "missing", 1))
    }

    @Test
    fun toFront() {
        assertEquals(listOf("plex", "netflix", "youtube", "prime", "spotify"), Arrange.toFront(apps, "plex"))
    }

    @Test
    fun rowsAddRemoveAndDeleteWhenEmpty() {
        var rows = Arrange.toggleInRow(emptyList(), "Kids", "youtube")
        rows = Arrange.toggleInRow(rows, "Kids", "plex")
        assertEquals(listOf(AppRow("Kids", listOf("youtube", "plex"))), rows)
        rows = Arrange.toggleInRow(rows, "Kids", "youtube")
        rows = Arrange.toggleInRow(rows, "Kids", "plex")
        assertEquals(emptyList<AppRow>(), rows)
    }

    @Test
    fun rowsSurviveJson() {
        val rows = listOf(AppRow("Music", listOf("spotify")), AppRow("Sport", listOf("youtube", "prime")))
        assertEquals(rows, Arrange.rowsFromJson(Arrange.rowsToJson(rows)))
        assertEquals(emptyList<AppRow>(), Arrange.rowsFromJson("not json"))
    }

    @Test
    fun recentsMergeOwnLaunchesWithTvHistory() {
        var json = "{}"
        json = Arrange.recordLaunch(json, "netflix", 100)
        json = Arrange.recordLaunch(json, "spotify", 300)
        val usage = mapOf("netflix" to 500L, "plex" to 200L, "hidden" to 900L)
        val recents = Arrange.recents(Arrange.launchesFromJson(json), usage, apps, { it })
        assertEquals(listOf("netflix", "spotify", "plex"), recents)
    }

    @Test
    fun launchHistoryKeepsTwentyNewest() {
        var json = "{}"
        repeat(25) { json = Arrange.recordLaunch(json, "app$it", it.toLong()) }
        val kept = Arrange.launchesFromJson(json)
        assertEquals(20, kept.size)
        assertEquals(false, "app0" in kept)
    }

    @Test
    fun sleepTimerCycles() {
        assertEquals(15, SleepTimer.next(null))
        assertEquals(30, SleepTimer.next(15))
        assertEquals(30, SleepTimer.next(14))
        assertEquals(90, SleepTimer.next(60))
        assertEquals(0, SleepTimer.next(120))
    }

    @Test
    fun startTargetRoundTrips() {
        listOf(StartTarget.Home, StartTarget.App("com.netflix.ninja"), StartTarget.Input("com.mitv/.Hdmi/HW5")).forEach {
            assertEquals(it, StartTarget.parse(it.encode()))
        }
        assertEquals(StartTarget.Home, StartTarget.parse("app:"))
        assertEquals(StartTarget.Home, StartTarget.parse(null))
    }

    @Test
    fun onlyConnectedInputsUnlessTheTvReportsNone() {
        val hdmi1 = app.foyer.launcher.system.TvInput("1", "HDMI 1")
        val hdmi2 = app.foyer.launcher.system.TvInput("2", "HDMI 2")
        val sys = app.foyer.launcher.system.SystemSettings
        // 0 connected, 1 connected but in standby, 2 disconnected (Android's values).
        assertEquals(listOf(hdmi1), sys.pickConnected(listOf(hdmi1 to 0, hdmi2 to 2)))
        assertEquals(listOf(hdmi1, hdmi2), sys.pickConnected(listOf(hdmi1 to 1, hdmi2 to 0)))
        assertEquals(listOf(hdmi1, hdmi2), sys.pickConnected(listOf(hdmi1 to 2, hdmi2 to 2)))
    }
}
