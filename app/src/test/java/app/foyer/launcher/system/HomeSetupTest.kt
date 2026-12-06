package app.foyer.launcher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSetupTest {

    private val googleTv = HomeActivity("com.google.android.apps.tv.launcherx", "com.google.android.apps.tv.launcherx.home.HomeActivity", null)
    private val patchwall = HomeActivity("com.mitv.tvhome.atv", "com.mitv.tvhome.MainActivity", "com.mitv.tvhome.RealHome")
    private val fallback = HomeActivity("com.android.tv.settings", "com.android.tv.settings.FallbackHome", null)
    private val setup = HomeActivity("com.google.android.tungsten.setupwraith", "com.google.android.tungsten.setupwraith.MainActivity", null)

    @Test
    fun neverReplacesTheEmergencyHomeOrSetupWizard() {
        val r = HomeSetup.replaceable(listOf(googleTv, patchwall, fallback, setup))
        assertEquals(listOf(googleTv, patchwall), r)
    }

    @Test
    fun redirectsOnlyForTheHomeActivityItself() {
        val homes = listOf(googleTv, patchwall)
        assertTrue(HomeSetup.isHomeWindow(homes, googleTv.pkg, googleTv.cls))
        // Other screens inside the same app (search, account picker) are left alone.
        assertFalse(HomeSetup.isHomeWindow(homes, googleTv.pkg, "com.google.android.apps.tv.launcherx.search.SearchActivity"))
        // A dialog or view class reported for the window is not the home screen either.
        assertFalse(HomeSetup.isHomeWindow(homes, googleTv.pkg, "android.widget.FrameLayout"))
        assertFalse(HomeSetup.isHomeWindow(homes, googleTv.pkg, null))
    }

    @Test
    fun matchesActivityAliasesByTheirRealClass() {
        assertTrue(HomeSetup.isHomeWindow(listOf(patchwall), patchwall.pkg, "com.mitv.tvhome.RealHome"))
        assertTrue(HomeSetup.isHomeWindow(listOf(patchwall), patchwall.pkg, "com.mitv.tvhome.MainActivity"))
    }

    @Test
    fun ignoresOtherApps() {
        assertFalse(HomeSetup.isHomeWindow(listOf(googleTv), "com.netflix.ninja", googleTv.cls))
    }

    @Test
    fun setupWizardRecoveryBlocksSwitchingOffOnGoogleTv14() {
        // Xiaomi A 32 (MiTV-AXFU0), Google TV, Android 14: launcherx, setupwraith RecoveryActivity, fallback.
        val recovery = HomeActivity("com.google.android.tungsten.setupwraith", "com.google.android.tungsten.setupwraith.RecoveryActivity", null)
        val homes = listOf(googleTv, recovery, fallback)
        assertEquals(listOf(recovery), HomeSetup.blockers(homes))
    }

    @Test
    fun noBlockersWhenOnlyTheEmergencyFallbackRemains() {
        assertTrue(HomeSetup.blockers(listOf(googleTv, fallback)).isEmpty())
        assertTrue(HomeSetup.blockers(listOf(patchwall, HomeActivity("com.xiaomi.mitv.settings", "com.xiaomi.mitv.settings.entry.FallbackHome", null))).isEmpty())
    }
}
