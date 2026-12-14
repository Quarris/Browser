package com.quarris.browser

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

data class Entry(val title: String, val url: String)

enum class Theme { Auto, Light, Dark }

enum class SearchEngine(val label: String, val home: String, val search: String) {
    Google("Google", "https://www.google.com", "https://www.google.com/search?q="),
    Bing("Bing", "https://www.bing.com", "https://www.bing.com/search?q="),
    DuckDuckGo("DuckDuckGo", "https://duckduckgo.com", "https://duckduckgo.com/?q="),
    Brave("Brave Search", "https://search.brave.com", "https://search.brave.com/search?q="),
    Ecosia("Ecosia", "https://www.ecosia.org", "https://www.ecosia.org/search?q=")
}

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("browser", Context.MODE_PRIVATE)
    private val adBlockState = mutableStateOf(prefs.getBoolean("adBlock", true))
    private val engineState = mutableStateOf(SearchEngine.entries.find { it.name == prefs.getString("engine", null) } ?: SearchEngine.Google)
    private val themeState = mutableStateOf(Theme.entries.find { it.name == prefs.getString("theme", null) } ?: Theme.Auto)
    private val settingsGridState = mutableStateOf(prefs.getBoolean("settingsGrid", false))

    val bookmarks = EntryList(prefs, "bookmarks")
    val history = EntryList(prefs, "history", limit = 500)

    var adBlock: Boolean
        get() = adBlockState.value
        set(value) {
            adBlockState.value = value
            prefs.edit { putBoolean("adBlock", value) }
        }

    var engine: SearchEngine
        get() = engineState.value
        set(value) {
            engineState.value = value
            prefs.edit { putString("engine", value.name) }
        }

    var theme: Theme
        get() = themeState.value
        set(value) {
            themeState.value = value
            prefs.edit { putString("theme", value.name) }
        }

    var settingsGrid: Boolean
        get() = settingsGridState.value
        set(value) {
            settingsGridState.value = value
            prefs.edit { putBoolean("settingsGrid", value) }
        }

    fun isDark(systemDark: Boolean) = when (theme) {
        Theme.Auto -> systemDark
        Theme.Light -> false
        Theme.Dark -> true
    }
}

class EntryList(private val prefs: SharedPreferences, private val key: String, private val limit: Int = Int.MAX_VALUE) {
    val items = mutableStateListOf<Entry>()

    init {
        val json = JSONArray(prefs.getString(key, null) ?: "[]")
        repeat(json.length()) { json.getJSONObject(it).run { items += Entry(getString("title"), getString("url")) } }
    }

    operator fun contains(url: String) = items.any { it.url == url }

    fun add(title: String, url: String) {
        items.removeAll { it.url == url }
        items.add(0, Entry(title.ifBlank { url }, url))
        while (items.size > limit) items.removeAt(items.lastIndex)
        save()
    }

    fun remove(url: String) {
        items.removeAll { it.url == url }
        save()
    }

    fun toggle(title: String, url: String) = if (url in this) remove(url) else add(title, url)

    fun clear() {
        items.clear()
        save()
    }

    private fun save() = prefs.edit {
        putString(key, JSONArray(items.map { JSONObject().put("title", it.title).put("url", it.url) }).toString())
    }
}
