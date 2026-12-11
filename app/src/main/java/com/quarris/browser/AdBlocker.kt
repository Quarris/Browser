package com.quarris.browser

import android.content.Context

class AdBlocker(context: Context) {
    private val hosts = context.assets.open("blocklist.txt").bufferedReader().useLines { lines ->
        lines.map(String::trim).filter { it.isNotEmpty() && !it.startsWith("#") }.toHashSet()
    }

    fun isBlocked(host: String?): Boolean {
        var name = host ?: return false
        while (name !in hosts) name = name.substringAfter('.', "").ifEmpty { return false }
        return true
    }
}
