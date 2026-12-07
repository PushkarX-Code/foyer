package app.foyer.launcher.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.speech.RecognizerIntent
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import app.foyer.launcher.ui.Notice
import app.foyer.launcher.ui.Lang
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.core.view.doOnNextLayout
import app.foyer.launcher.FoyerApp
import app.foyer.launcher.data.Files
import app.foyer.launcher.data.Kind
import app.foyer.launcher.ui.FroyerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLEncoder

/**
 * A browser for the remote. The D-pad moves a pointer and OK clicks; at the top and bottom edges
 * the page scrolls. Ad and tracker servers are refused before they load. Private mode keeps no
 * history, cookies or cache.
 */
class BrowserActivity : ComponentActivity() {

    private lateinit var web: WebView
    private lateinit var blocklist: Blocklist
    private val state = BrowserState()

    /** The pointer, in pixels within the page. */
    private var cx by mutableFloatStateOf(0f)
    private var cy by mutableFloatStateOf(0f)
    /** True while a text box in the page has the keyboard. */
    private var typing = false
    private var held = 0

    private val voice = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(::go)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as FoyerApp
        blocklist = Blocklist(File(cacheDir, "blocklist.txt"))
        lifecycleScope.launch { blocklist.load(app.http); state.blocklistSize = blocklist.size }
        state.recent = app.prefs.browserRecent

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            // Web pages never read files or content from the TV.
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = false
            // Clicks come from the pointer, so the page itself never takes the D-pad.
            isFocusable = false
            isFocusableInTouchMode = false
            setBackgroundColor(0xFF08090C.toInt())
            webViewClient = Client()
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) { state.progress = newProgress / 100f }
                override fun onReceivedTitle(view: WebView, title: String?) { state.title = title.orEmpty() }
            }
            setDownloadListener { url, ua, disposition, mime, _ -> download(url, ua, URLUtil.guessFileName(url, disposition, mime)) }
        }

        setContent {
            FroyerTheme {
                BrowserScreen(
                    state = state, web = web, cursorX = cx, cursorY = cy,
                    onGo = ::go, onVoice = ::listen, onBack = ::back, onForward = { if (web.canGoForward()) web.goForward() },
                    onReload = { web.reload() }, onHome = ::home, onPrivate = ::togglePrivate, onClose = ::finish,
                    onToolbarLeft = { state.pointer = true },
                )
                Notice.Host()
            }
        }
        intent?.dataString?.let(::go)
    }

    /* ---------- Navigation ---------- */

    private fun go(input: String) {
        val text = input.trim()
        if (text.isEmpty()) return
        val url = when {
            text.startsWith("http://") || text.startsWith("https://") -> text
            ' ' !in text && '.' in text -> "https://$text"
            else -> "https://duckduckgo.com/?q=" + URLEncoder.encode(text, "UTF-8")
        }
        state.home = false
        state.pointer = true
        web.loadUrl(url)
        // The page view is attached on the next frame; centre the pointer once it has a size.
        if (web.isLaidOut && web.width > 0) { cx = web.width / 2f; cy = web.height / 3f }
        else web.doOnNextLayout { cx = web.width / 2f; cy = web.height / 3f }
    }

    private fun home() {
        state.home = true
        state.pointer = false
        web.stopLoading()
    }

    private fun back() {
        when {
            state.home -> finish()
            web.canGoBack() -> web.goBack()
            else -> home()
        }
    }

    private fun listen() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a website or a search")
        runCatching { voice.launch(i) }
    }

    private fun togglePrivate() {
        state.private = !state.private
        val s = web.settings
        CookieManager.getInstance().setAcceptCookie(!state.private)
        s.cacheMode = if (state.private) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        // Entering or leaving private mode, nothing from the private session is kept.
        wipeSession()
    }

    /** Removes cookies, page storage, cache and history. */
    private fun wipeSession() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        android.webkit.WebStorage.getInstance().deleteAllData()
        web.clearCache(true)
        web.clearHistory()
        web.clearFormData()
    }

    /* ---------- The pointer ---------- */

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (typing) return super.onKeyDown(keyCode, event)
        if (!state.pointer || state.home) return super.onKeyDown(keyCode, event)
        held = if (event.repeatCount == 0) 0 else held + 1
        val step = (12 + held * 4).coerceAtMost(48) * resources.displayMetrics.density / 2f
        val w = web.width.toFloat(); val h = web.height.toFloat()
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> cx = (cx - step).coerceAtLeast(0f)
            KeyEvent.KEYCODE_DPAD_RIGHT -> cx = (cx + step).coerceAtMost(w - 1)
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (cy <= 4f) {
                    if (web.canScrollVertically(-1)) web.scrollBy(0, -step.toInt() * 3) else state.pointer = false
                } else cy = (cy - step).coerceAtLeast(0f)
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (cy >= h - 4f) web.scrollBy(0, step.toInt() * 3) else cy = (cy + step).coerceAtMost(h - 1)
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> return true
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (!typing && state.pointer && !state.home && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)) {
            click(); return true
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (typing) { stopTyping(); return true }
            back(); return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun click() {
        val t = SystemClock.uptimeMillis()
        MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, cx, cy, 0).also { web.dispatchTouchEvent(it); it.recycle() }
        MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, cx, cy, 0).also { web.dispatchTouchEvent(it); it.recycle() }
        // If the click landed in a text box, hand the page the keyboard.
        web.postDelayed({
            web.evaluateJavascript("(function(){var e=document.activeElement;return !!e&&(e.isContentEditable||/^(INPUT|TEXTAREA)$/.test(e.tagName));})()") { r ->
                if (r == "true") startTyping()
            }
        }, 250)
    }

    private fun startTyping() {
        typing = true
        web.isFocusable = true
        web.isFocusableInTouchMode = true
        web.requestFocus()
        getSystemService(InputMethodManager::class.java)?.showSoftInput(web, 0)
    }

    private fun stopTyping() {
        typing = false
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(web.windowToken, 0)
        web.clearFocus()
        web.isFocusable = false
        web.isFocusableInTouchMode = false
    }

    /* ---------- Pages, blocking and downloads ---------- */

    private inner class Client : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            if (request.isForMainFrame || !blocklist.blocks(request.url.host)) return null
            state.blocked++
            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val scheme = request.url.scheme ?: return false
            if (scheme == "http" || scheme == "https") return false
            // intent:, market: and other app links open the right app instead of an error page.
            val intent = app.foyer.launcher.system.SafeIntents.fromWeb(request.url.toString(), packageName) ?: return true
            runCatching { startActivity(intent) }
            return true
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            state.url = url
            state.blocked = 0
            typing = false
        }

        override fun onPageFinished(view: WebView, url: String) {
            state.url = url
            state.canBack = view.canGoBack()
            state.canForward = view.canGoForward()
            if (!state.private) {
                val app = application as FoyerApp
                app.prefs.browserRecent = (listOf(url) + app.prefs.browserRecent.filter { it != url }).take(8)
                state.recent = app.prefs.browserRecent
            }
        }
    }

    private fun download(url: String, ua: String?, name: String) {
        val app = application as FoyerApp
        Notice.show(Lang.t("Downloading") + " " + name)
        lifecycleScope.launch {
            val dir = if (Files.canReadAll(this@BrowserActivity)) Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            else getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    dir.mkdirs()
                    // Only the file's own name: a page can't steer the download into another folder.
                    val safe = File(name).name.replace(Regex("[\\/:*?\"<>|]"), "_").ifBlank { "download" }.take(120)
                    val out = File(dir, safe)
                    app.http.newCall(Request.Builder().url(url).apply { if (ua != null) header("User-Agent", ua) }.build()).execute().use { r ->
                        check(r.isSuccessful)
                        out.outputStream().use { r.body!!.byteStream().copyTo(it) }
                    }
                    out
                }.getOrNull()
            }
            if (file == null) { Notice.show(Lang.t("Download failed")); return@launch }
            Notice.show(Lang.t("Saved to Downloads"))
            // Apps install straight away (the TV asks first); anything else opens if an app can show it.
            if (name.endsWith(".apk", true) || Files.kind(name) != Kind.OTHER) Files.open(this@BrowserActivity, file)
        }
    }

    override fun onDestroy() {
        if (state.private) wipeSession()
        (web.parent as? android.view.ViewGroup)?.removeView(web)
        web.destroy()
        super.onDestroy()
    }

}

/** What the browser's own interface shows. */
class BrowserState {
    var url by mutableStateOf("")
    var title by mutableStateOf("")
    var progress by mutableFloatStateOf(1f)
    var home by mutableStateOf(true)
    /** True while the D-pad moves the pointer on the page; false while it's on the toolbar. */
    var pointer by mutableStateOf(false)
    var private by mutableStateOf(false)
    var canBack by mutableStateOf(false)
    var canForward by mutableStateOf(false)
    var blocked by mutableStateOf(0)
    var blocklistSize by mutableStateOf(Blocklist.SEED.size)
    var recent by mutableStateOf<List<String>>(emptyList())
}
