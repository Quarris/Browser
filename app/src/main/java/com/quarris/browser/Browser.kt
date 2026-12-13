package com.quarris.browser

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.view.ContextThemeWrapper
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class Browser(private val context: Context, startUrl: String?) {
    val store = Store(context)
    val adBlocker = AdBlocker(context)
    private var dark = store.isDark((context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)
    val tabs = mutableStateListOf(createTab(startUrl ?: store.engine.home))
    var current by mutableStateOf<Tab?>(tabs.first())

    fun newTab(url: String = store.engine.home, focusAddress: Boolean = false) {
        current = createTab(url).also {
            it.focusAddress = focusAddress
            tabs += it
        }
    }

    // WebView only darkens pages when the theme it was created with is dark, so a theme change rebuilds every tab.
    fun applyTheme(dark: Boolean) {
        if (dark == this.dark) return
        this.dark = dark
        val index = current?.let(tabs::indexOf) ?: -1
        val old = tabs.toList()
        tabs.clear()
        old.forEach { tabs += createTab(it.url.ifEmpty { store.engine.home }) }
        current = tabs.getOrNull(index)
        old.forEach {
            (it.webView.parent as? ViewGroup)?.removeView(it.webView)
            it.webView.destroy()
        }
    }

    private fun createTab(url: String): Tab {
        val theme = if (dark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar
        return Tab(ContextThemeWrapper(context, theme), this).apply { load(url) }
    }

    fun open(input: String) {
        val tab = current
        if (tab == null) newTab(input) else tab.load(input)
    }

    fun close(tab: Tab) {
        val index = tabs.indexOf(tab)
        tabs.removeAt(index)
        tab.webView.destroy()
        if (tab == current) current = tabs.getOrNull(minOf(index, tabs.lastIndex))
    }

    fun destroy() = tabs.forEach { it.webView.destroy() }
}

fun toUrl(input: String, engine: SearchEngine): String {
    val text = input.trim()
    return when {
        "://" in text || text.startsWith("about:") -> text
        ' ' !in text && '.' in text -> "https://$text"
        else -> engine.search + Uri.encode(text)
    }
}
