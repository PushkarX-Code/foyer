package app.foyer.launcher

import app.foyer.launcher.data.KidsLock
import app.foyer.launcher.data.Profile
import app.foyer.launcher.data.Profiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ProfilesTest {
    @Test
    fun mainProfileAlwaysFirstAndNeverKids() {
        val list = Profiles.fromJson(Profiles.toJson(listOf(Profile("p1", "Aarav", 2, kids = true, apps = setOf("a.b")), Profile("main", "Mum", 1, kids = true))))
        assertEquals(listOf("main", "p1"), list.map { it.id })
        assertFalse(list[0].kids)
        assertEquals(setOf("a.b"), list[1].apps)
    }

    @Test
    fun emptyOrBrokenGivesOneProfile() {
        assertEquals(listOf("main"), Profiles.fromJson("").map { it.id })
        assertEquals(listOf("main"), Profiles.fromJson("{oops").map { it.id })
    }

    @Test
    fun locks() {
        val kid = Profile("p1", "A", kids = true, limitMinutes = 60, bedtime = 21 * 60)
        assertEquals(KidsLock.NONE, Profiles.lock(kid, 30, 18 * 60))
        assertEquals(KidsLock.LIMIT, Profiles.lock(kid, 60, 18 * 60))
        assertEquals(KidsLock.BEDTIME, Profiles.lock(kid, 0, 21 * 60 + 5))
        assertEquals(KidsLock.BEDTIME, Profiles.lock(kid, 0, 3 * 60))
        assertEquals(KidsLock.NONE, Profiles.lock(kid, 0, 7 * 60))
        assertEquals(KidsLock.NONE, Profiles.lock(kid.copy(kids = false), 500, 23 * 60))
        assertEquals(15, Profiles.minutesLeft(kid, 45))
    }

    @Test
    fun pinsAndLabels() {
        assertEquals(Profiles.hashPin("1234", "s"), Profiles.hashPin("1234", "s"))
        assertNotEquals(Profiles.hashPin("1234", "s"), Profiles.hashPin("1235", "s"))
        assertEquals("1 h 30 min", Profiles.limitLabel(90))
        assertEquals("9:30 PM", Profiles.timeLabel(21 * 60 + 30))
        assertEquals("p1", Profiles.newId(listOf(Profiles.default())))
    }

    @Test
    fun defaultKidsAndWhenToAsk() {
        val kids = Profiles.defaultKids { it == "com.google.android.youtube.tvkids" }
        assertEquals(setOf("com.google.android.youtube.tvkids"), kids.apps)
        assertEquals(Profiles.KIDS_FACE, kids.face)
        val me = Profiles.default()
        assertFalse(Profiles.asksOnWake(listOf(me, kids), me))
        assertEquals(true, Profiles.asksOnWake(listOf(me, kids), kids))
        assertEquals(true, Profiles.asksOnWake(listOf(me, Profile("p1", "Riya"), kids), me))
    }
}
