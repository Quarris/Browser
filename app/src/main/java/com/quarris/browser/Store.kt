package com.quarris.browser

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

data class Entry(val title: String, val url: String)

data class Typed(val address: String, val count: Int)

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
    val addresses = Addresses(prefs)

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

class Addresses(private val prefs: SharedPreferences) {
    val remembered = mutableStateListOf<Typed>()
    val forgotten = mutableStateListOf<String>()
    private val suggestAfterState = mutableIntStateOf(prefs.getInt("suggestAfter", 2))
    private val shownState = mutableIntStateOf(prefs.getInt("suggestionsShown", 3))

    init {
        val typed = JSONArray(prefs.getString("typed", null) ?: "[]")
        repeat(typed.length()) { typed.getJSONObject(it).run { remembered += Typed(getString("address"), getInt("count")) } }
        val blocked = JSONArray(prefs.getString("forgotten", null) ?: "[]")
        repeat(blocked.length()) { forgotten += blocked.getString(it) }
    }

    var suggestAfter: Int
        get() = suggestAfterState.intValue
        set(value) {
            suggestAfterState.intValue = value
            prefs.edit { putInt("suggestAfter", value) }
        }

    var shown: Int
        get() = shownState.intValue
        set(value) {
            shownState.intValue = value
            prefs.edit { putInt("suggestionsShown", value) }
        }

    fun record(input: String) {
        val address = normalize(input) ?: return
        if (address in forgotten) return
        val count = remembered.find { it.address == address }?.count ?: 0
        remembered.removeAll { it.address == address }
        remembered.add(0, Typed(address, count + 1))
        save()
    }

    fun suggest(input: String): List<String> {
        val text = input.trim()
        if (text.isEmpty()) return emptyList()
        return remembered
            .filter { it.count >= suggestAfter && it.address.contains(text, ignoreCase = true) }
            .sortedWith(compareBy<Typed> { !it.address.startsWith(text, ignoreCase = true) }.thenByDescending { it.count })
            .take(shown)
            .map { it.address }
    }

    fun edit(address: String, to: String) {
        val target = normalize(to) ?: return
        val index = remembered.indexOfFirst { it.address == address }
        if (index < 0) return
        val edited = Typed(target, remembered[index].count)
        remembered[index] = edited
        remembered.removeAll { it.address == target && it !== edited }
        save()
    }

    fun remove(address: String) {
        remembered.removeAll { it.address == address }
        save()
    }

    fun forget(address: String) {
        remove(address)
        if (address !in forgotten) forgotten += address
        save()
    }

    fun rememberAgain(address: String) {
        forgotten.remove(address)
        save()
    }

    fun clear() {
        remembered.clear()
        save()
    }

    private fun normalize(input: String): String? {
        val text = input.trim().removeSuffix("/")
        val isAddress = "://" in text || text.startsWith("about:") || (' ' !in text && '.' in text)
        return if (isAddress) text.removePrefix("https://") else null
    }

    private fun save() = prefs.edit {
        putString("typed", JSONArray(remembered.map { JSONObject().put("address", it.address).put("count", it.count) }).toString())
        putString("forgotten", JSONArray(forgotten).toString())
    }
}
