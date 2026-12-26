package com.quarris.browser

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.ByteArrayInputStream

private val media = mapOf(
    PermissionRequest.RESOURCE_VIDEO_CAPTURE to ("camera" to listOf(Manifest.permission.CAMERA)),
    PermissionRequest.RESOURCE_AUDIO_CAPTURE to ("microphone" to listOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.MODIFY_AUDIO_SETTINGS))
)

@SuppressLint("SetJavaScriptEnabled")
class Tab(context: Context, private val browser: Browser) {
    var url by mutableStateOf("")
        private set
    var title by mutableStateOf("")
        private set
    var progress by mutableIntStateOf(0)
        private set
    var canGoBack by mutableStateOf(false)
        private set
    var canGoForward by mutableStateOf(false)
        private set
    var icon by mutableStateOf<Bitmap?>(null)
        private set
    var focusAddress = false
    val console = mutableStateListOf<ConsoleEntry>()

    // Without explicit match-parent params WebView treats its height as wrap-content and tells pages the viewport is a few pixels tall.
    val webView = WebView(context).apply { layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT) }

    init {
        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportMultipleWindows(true)
            // Sites serve reduced pages to WebView's user agent, so drop its WebView markers and present as Chrome.
            userAgentString = userAgentString.replace("; wv", "").replace(Regex("Version/\\S+ "), "")
        }
        webView.setDownloadListener { url, userAgent, disposition, mimeType, _ -> download(url, userAgent, disposition, mimeType) }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, true)
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                if (!request.isForMainFrame && browser.store.adBlock && browser.adBlocker.isBlocked(request.url.host)) {
                    log(Level.Blocked, "Blocked by ad blocker  ${request.url}")
                    WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                } else null

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                if (uri.scheme == "http" || uri.scheme == "https") return false
                val intent = externalIntent(uri)
                runCatching { context.startActivity(intent) }
                    .onFailure { intent.getStringExtra("browser_fallback_url")?.let(view::loadUrl) }
                return true
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                console.clear()
                icon = favicon
                sync()
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                log(Level.Failed, "${error.description}  ${request.url}")
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (response.statusCode >= 400) log(Level.Failed, "${response.statusCode} ${response.reasonPhrase}  ${request.url}")
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) = sync()

            override fun onPageFinished(view: WebView, url: String) {
                sync()
                if (url.startsWith("http")) browser.store.history.add(view.title.orEmpty(), url)
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress = newProgress
            }

            override fun onReceivedTitle(view: WebView, title: String) {
                this@Tab.title = title
            }

            override fun onReceivedIcon(view: WebView, icon: Bitmap) {
                this@Tab.icon = icon
            }

            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                val level = when (message.messageLevel()) {
                    ConsoleMessage.MessageLevel.ERROR -> Level.Error
                    ConsoleMessage.MessageLevel.WARNING -> Level.Warning
                    else -> Level.Log
                }
                log(level, message.message(), "${message.sourceId().substringAfter("://")}:${message.lineNumber()}")
                return true
            }

            override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                browser.pickFiles(params.createIntent()) { callback.onReceiveValue(it) }
                return true
            }

            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                (resultMsg.obj as WebView.WebViewTransport).webView = browser.openWindow().webView
                resultMsg.sendToTarget()
                return true
            }

            override fun onCloseWindow(window: WebView) {
                browser.tabs.find { it.webView == window }?.let(browser::close)
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                val resources = request.resources.filter { it in media }
                if (resources.isEmpty()) return request.deny()
                val what = resources.joinToString(" and ") { media.getValue(it).first }
                val permissions = resources.flatMap { media.getValue(it).second }.toTypedArray()
                browser.ask(request.origin.host.orEmpty(), what, permissions) { granted ->
                    if (granted) request.grant(resources.toTypedArray()) else request.deny()
                }
            }

            override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
                val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                browser.ask(Uri.parse(origin).host.orEmpty(), "location", permissions) { callback.invoke(origin, it, false) }
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                browser.fullscreen = Fullscreen(view) {
                    browser.fullscreen = null
                    callback.onCustomViewHidden()
                }
            }

            override fun onHideCustomView() {
                browser.fullscreen = null
            }
        }
    }

    fun load(input: String) = webView.loadUrl(toUrl(input, browser.store.engine))

    fun run(script: String) {
        log(Level.Input, script, "You")
        webView.evaluateJavascript(script) { log(Level.Result, it ?: "null", "Result") }
    }

    private fun log(level: Level, message: String, source: String = "Request") {
        webView.post {
            console += ConsoleEntry(level, message, source)
            if (console.size > 500) console.removeAt(0)
        }
    }

    private fun download(url: String, userAgent: String, disposition: String?, mimeType: String?) {
        val name = URLUtil.guessFileName(url, disposition, mimeType)
        val started = runCatching {
            val request = DownloadManager.Request(Uri.parse(url))
                .setMimeType(mimeType)
                .addRequestHeader("User-Agent", userAgent)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            CookieManager.getInstance().getCookie(url)?.let { request.addRequestHeader("Cookie", it) }
            webView.context.getSystemService(DownloadManager::class.java).enqueue(request)
        }.isSuccess
        Toast.makeText(webView.context, if (started) "Downloading $name" else "Can't download this file", Toast.LENGTH_SHORT).show()
    }

    private fun sync() {
        url = webView.url.orEmpty()
        canGoBack = webView.canGoBack()
        canGoForward = webView.canGoForward()
    }

    private fun externalIntent(uri: Uri): Intent =
        if (uri.scheme == "intent") {
            Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                component = null
                selector = null
            }
        } else Intent(Intent.ACTION_VIEW, uri)
}
