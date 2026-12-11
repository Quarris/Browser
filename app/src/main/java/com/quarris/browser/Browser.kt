package com.quarris.browser

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

const val HOME = "https://duckduckgo.com"
private const val SEARCH = "https://duckduckgo.com/?q="

class Browser(private val context: Context, startUrl: String) {
    val store = Store(context)
    val adBlocker = AdBlocker(context)
    val tabs = mutableStateListOf(Tab(context, this).apply { load(startUrl) })
    var current by mutableStateOf(tabs.first())

    fun newTab(url: String = HOME) {
        current = Tab(context, this).also {
            it.load(url)
            tabs += it
        }
    }

    fun close(tab: Tab) {
        val index = tabs.indexOf(tab)
        tabs.removeAt(index)
        tab.webView.destroy()
        if (tabs.isEmpty()) newTab() else if (tab == current) current = tabs[minOf(index, tabs.lastIndex)]
    }

    fun destroy() = tabs.forEach { it.webView.destroy() }
}

fun toUrl(input: String): String {
    val text = input.trim()
    return when {
        "://" in text || text.startsWith("about:") -> text
        ' ' !in text && '.' in text -> "https://$text"
        else -> SEARCH + Uri.encode(text)
    }
}
