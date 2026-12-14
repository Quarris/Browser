package com.quarris.browser

import android.webkit.CookieManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.SortedMap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(store: Store, onBack: () -> Unit) {
    var picking by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) }
    Scaffold(topBar = {
        Column {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
            PrimaryTabRow(tab) {
                listOf("General", "Cookies").forEachIndexed { index, title ->
                    Tab(tab == index, { tab = index }, text = { Text(title) })
                }
            }
        }
    }) { padding ->
        if (tab == 1) CookiesTab(Modifier.padding(padding))
        else Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            Section("Search")
            ListItem(
                headlineContent = { Text("Search engine") },
                supportingContent = { Text(store.engine.label) },
                modifier = Modifier.clickable { picking = true }
            )
            Section("Appearance")
            ListItem(headlineContent = { Text("Theme") }, trailingContent = { ThemeSwitch(store) })
            Section("Privacy")
            ListItem(
                headlineContent = { Text("Block ads and trackers") },
                trailingContent = { Checkbox(store.adBlock, null) },
                modifier = Modifier.clickable { store.adBlock = !store.adBlock }
            )
            Section("About")
            ListItem(headlineContent = { Text("Version ${BuildConfig.VERSION_CODE}") })
        }
    }
    if (picking) EngineDialog(store) { picking = false }
}

@Composable
private fun CookiesTab(modifier: Modifier) {
    val context = LocalContext.current
    var result by remember { mutableStateOf<Result<SortedMap<String, List<Cookie>>>?>(null) }
    var open by remember { mutableStateOf<String?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var reloads by remember { mutableStateOf(0) }
    LaunchedEffect(reloads) { result = withContext(Dispatchers.IO) { runCatching { readCookies(context) } } }
    val sites = result?.getOrNull()
    LazyColumn(modifier) {
        item {
            val status = when {
                result == null -> "Loading…"
                sites == null -> "Couldn't read cookies: ${result?.exceptionOrNull()?.message}"
                else -> "${sites.size} sites · ${sites.values.sumOf { it.size }} cookies"
            }
            Row(Modifier.padding(start = 16.dp, end = 8.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(status, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                if (!sites.isNullOrEmpty()) {
                    TextButton({ confirming = true }, shape = MaterialTheme.shapes.extraSmall) { Text("Clear all") }
                }
            }
        }
        sites?.forEach { (site, cookies) ->
            item(site) {
                ListItem(
                    headlineContent = { Text(site) },
                    supportingContent = { Text(if (cookies.size == 1) "1 cookie" else "${cookies.size} cookies") },
                    modifier = Modifier.clickable { open = if (open == site) null else site }
                )
            }
            if (open == site) items(cookies) { CookieRow(it) }
        }
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("Clear all cookies?") },
        text = { Text("You'll be signed out of most sites.") },
        confirmButton = {
            TextButton({
                confirming = false
                CookieManager.getInstance().removeAllCookies { reloads++ }
            }, shape = MaterialTheme.shapes.extraSmall) { Text("Clear") }
        },
        dismissButton = {
            TextButton({ confirming = false }, shape = MaterialTheme.shapes.extraSmall) { Text("Cancel") }
        }
    )
}

@Composable
private fun CookieRow(cookie: Cookie) {
    val details = listOfNotNull(
        "Path ${cookie.path}",
        cookie.expires?.let { "Expires " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) } ?: "Session",
        "Secure".takeIf { cookie.secure },
        "HttpOnly".takeIf { cookie.httpOnly },
        "SameSite ${cookie.sameSite}"
    ).joinToString(" · ")
    SelectionContainer {
        Column(Modifier.fillMaxWidth().padding(start = 32.dp, end = 16.dp, top = 6.dp, bottom = 10.dp)) {
            Text(cookie.name, style = MaterialTheme.typography.titleSmall)
            Text(cookie.value, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            Text(details, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Section(title: String) = Text(
    title,
    Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    color = MaterialTheme.colorScheme.primary,
    style = MaterialTheme.typography.titleSmall
)

@Composable
private fun ThemeSwitch(store: Store) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.extraSmall
    Row(Modifier.border(1.dp, colors.outline, shape).clip(shape)) {
        Theme.entries.forEach { theme ->
            val selected = theme == store.theme
            Box(
                Modifier
                    .height(28.dp)
                    .background(if (selected) colors.primary else Color.Transparent)
                    .clickable(role = Role.Button) { store.theme = theme }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(theme.name, color = if (selected) colors.onPrimary else colors.onSurface, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun EngineDialog(store: Store, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search engine") },
        text = {
            Column {
                SearchEngine.entries.forEach { engine ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable(role = Role.RadioButton) {
                                store.engine = engine
                                onDismiss()
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(engine == store.engine, null, Modifier.padding(end = 12.dp))
                        Text(engine.label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onDismiss, shape = MaterialTheme.shapes.extraSmall) { Text("Cancel") }
        }
    )
}
