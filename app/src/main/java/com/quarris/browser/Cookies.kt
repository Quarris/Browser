package com.quarris.browser

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.webkit.CookieManager
import java.io.File
import java.util.SortedMap

data class Cookie(
    val name: String,
    val value: String,
    val path: String,
    val expires: Long?,
    val secure: Boolean,
    val httpOnly: Boolean,
    val sameSite: String
)

// WebView has no API to list cookies, so this reads a copy of its private Chromium cookie database, whose schema may change.
fun readCookies(context: Context): SortedMap<String, List<Cookie>> {
    CookieManager.getInstance().flush()
    val dir = File(context.dataDir, "app_webview")
    val source = listOf(File(dir, "Default/Cookies"), File(dir, "Cookies")).firstOrNull(File::exists)
        ?: return sortedMapOf()
    val copy = File(context.cacheDir, "cookies.db")
    val suffixes = listOf("", "-journal", "-wal")
    suffixes.forEach {
        val from = File(source.path + it)
        val to = File(copy.path + it)
        if (from.exists()) from.copyTo(to, overwrite = true) else to.delete()
    }
    return try {
        SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.rawQuery("SELECT * FROM cookies ORDER BY name", null).use { cursor ->
                buildList { while (cursor.moveToNext()) add(cursor.string("host_key").removePrefix(".") to cursor.toCookie()) }
            }
        }.groupBy({ it.first }, { it.second }).toSortedMap()
    } finally {
        suffixes.forEach { File(copy.path + it).delete() }
    }
}

private fun Cursor.toCookie(): Cookie {
    val value = string("value")
    val encrypted = getBlob(getColumnIndexOrThrow("encrypted_value"))
    val expires = long("expires_utc")
    return Cookie(
        name = string("name"),
        value = if (value.isEmpty() && encrypted != null && encrypted.isNotEmpty()) "(encrypted)" else value,
        path = string("path"),
        expires = if (expires == 0L) null else expires / 1000 - 11_644_473_600_000L,
        secure = long("is_secure") == 1L,
        httpOnly = long("is_httponly") == 1L,
        sameSite = when (long("samesite")) {
            0L -> "None"
            1L -> "Lax"
            2L -> "Strict"
            else -> "Default"
        }
    )
}

private fun Cursor.string(column: String) = getString(getColumnIndexOrThrow(column)).orEmpty()
private fun Cursor.long(column: String) = getLong(getColumnIndexOrThrow(column))
