package app.foyer.launcher.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyRulesTest {
    private val xiaomi14 = DeviceInfo("Xiaomi", "MiTV-AXFU0", "arctictale", 34, "Xiaomi/arctictale/arctictale:14/UKG3.241124.001/V816.0.9.0.UXFAATV:user/release-keys")
    private val sony = DeviceInfo("Sony", "BRAVIA 4K VH2", "BRAVIA_VH2", 31, "Sony/BRAVIA_VH2/BRAVIA_VH2:12/...")

    private val json = """
        {"rules": [
          {"match": {"manufacturer": "xiaomi", "sdkMin": 34}, "disable": ["proMode"], "note": "Restart loop risk."},
          {"match": {"modelContains": "BRAVIA", "sdkMax": 30}, "disable": ["redirect"]},
          {"match": {"fingerprintContains": "V816.0.9.0"}, "disable": ["debloat"]}
        ]}
    """.trimIndent()

    @Test fun parsesRules() = assertEquals(3, SafetyRules.parse(json).size)

    @Test fun ignoresBrokenFiles() {
        assertTrue(SafetyRules.parse("oops").isEmpty())
        assertTrue(SafetyRules.parse("""{"rules": []}""").isEmpty())
    }

    @Test fun everyFieldMustMatch() {
        val off = SafetyRules.disabled(SafetyRules.parse(json), xiaomi14)
        assertEquals(setOf("proMode", "debloat"), off.keys)
        assertEquals("Restart loop risk.", off["proMode"])
    }

    @Test fun otherTvsAreUntouched() {
        // Sony matches the model but is newer than sdkMax 30.
        assertTrue(SafetyRules.disabled(SafetyRules.parse(json), sony).isEmpty())
    }

    @Test fun appVersionLimitLetsFixedBuildsThrough() {
        val rule = SafetyRule(manufacturer = "Xiaomi", appVersionMax = 20, disable = setOf("redirect"))
        assertTrue(SafetyRules.matches(rule, xiaomi14, appVersion = 20))
        assertFalse(SafetyRules.matches(rule, xiaomi14, appVersion = 21))
    }
}
