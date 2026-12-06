package app.foyer.launcher.system

import android.os.Build
import app.foyer.launcher.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** What a TV is, as far as safety rules care. */
data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val device: String,
    val sdk: Int,
    val fingerprint: String,
) {
    companion object {
        fun current() = DeviceInfo(Build.MANUFACTURER, Build.MODEL, Build.DEVICE, Build.VERSION.SDK_INT, Build.FINGERPRINT)
    }
}

/** One rule: when every given field matches, the listed features are switched off. */
data class SafetyRule(
    val manufacturer: String? = null,
    val modelContains: String? = null,
    val device: String? = null,
    val sdkMin: Int? = null,
    val sdkMax: Int? = null,
    val fingerprintContains: String? = null,
    val appVersionMax: Int? = null,
    val disable: Set<String>,
    val note: String = "",
)

/**
 * Feature switches published in the repo (config/safety.json) and read once a day. If a TV
 * model or firmware turns out to misbehave with a feature, a rule turns that feature off on
 * matching TVs without waiting for an app update. Features: "proMode", "redirect", "debloat",
 * "adBlock", "updates".
 */
object SafetyRules {

    private val url get() = "https://raw.githubusercontent.com/${BuildConfig.UPDATE_REPO}/main/config/safety.json"

    fun parse(json: String): List<SafetyRule> = runCatching {
        val arr = JSONObject(json).getJSONArray("rules")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val m = o.optJSONObject("match") ?: JSONObject()
            SafetyRule(
                manufacturer = m.optString("manufacturer").ifBlank { null },
                modelContains = m.optString("modelContains").ifBlank { null },
                device = m.optString("device").ifBlank { null },
                sdkMin = if (m.has("sdkMin")) m.getInt("sdkMin") else null,
                sdkMax = if (m.has("sdkMax")) m.getInt("sdkMax") else null,
                fingerprintContains = m.optString("fingerprintContains").ifBlank { null },
                appVersionMax = if (m.has("appVersionMax")) m.getInt("appVersionMax") else null,
                disable = o.getJSONArray("disable").let { d -> (0 until d.length()).map { d.getString(it) }.toSet() },
                note = o.optString("note"),
            )
        }
    }.getOrDefault(emptyList())

    fun matches(rule: SafetyRule, d: DeviceInfo, appVersion: Int = BuildConfig.VERSION_CODE): Boolean =
        (rule.manufacturer == null || rule.manufacturer.equals(d.manufacturer, ignoreCase = true)) &&
            (rule.modelContains == null || d.model.contains(rule.modelContains, ignoreCase = true)) &&
            (rule.device == null || rule.device.equals(d.device, ignoreCase = true)) &&
            (rule.sdkMin == null || d.sdk >= rule.sdkMin) &&
            (rule.sdkMax == null || d.sdk <= rule.sdkMax) &&
            (rule.fingerprintContains == null || d.fingerprint.contains(rule.fingerprintContains)) &&
            (rule.appVersionMax == null || appVersion <= rule.appVersionMax)

    /** Features switched off on this TV, with the notes that explain why. */
    fun disabled(rules: List<SafetyRule>, d: DeviceInfo): Map<String, String> =
        rules.filter { matches(it, d) }.flatMap { r -> r.disable.map { it to r.note } }.toMap()

    fun cached(file: File): List<SafetyRule> = runCatching { parse(file.readText()) }.getOrDefault(emptyList())

    /** Downloads the latest rules into [file]; keeps the old copy when offline. */
    suspend fun refresh(http: OkHttpClient, file: File): List<SafetyRule> = withContext(Dispatchers.IO) {
        runCatching {
            http.newCall(Request.Builder().url(url).build()).execute().use { res ->
                if (res.isSuccessful) {
                    val body = res.body!!.string()
                    if (parse(body).isNotEmpty() || JSONObject(body).has("rules")) file.writeText(body)
                }
            }
        }
        cached(file)
    }
}
