package com.quarris.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.ByteArrayInputStream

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

    val webView = WebView(context)

    init {
        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, true)
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                if (!request.isForMainFrame && browser.store.adBlock && browser.adBlocker.isBlocked(request.url.host)) {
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
                icon = favicon
                sync()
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
        }
    }

    fun load(input: String) = webView.loadUrl(toUrl(input, browser.store.engine))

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
