package com.quarris.browser

import android.webkit.CookieManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.SortedMap

private typealias Cookies = Result<SortedMap<String, List<Cookie>>>?

private enum class Pane(val title: String, val icon: Int) {
    General("General", R.drawable.ic_tune),
    Cookies("Cookies", R.drawable.ic_cookie),
    Addresses("Addresses", R.drawable.ic_history)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(store: Store, onBack: () -> Unit) {
    val context = LocalContext.current
    var pane by remember { mutableStateOf<Pane?>(null) }
    var cookies by remember { mutableStateOf<Cookies>(null) }
    var reloads by remember { mutableStateOf(0) }
    LaunchedEffect(reloads) { cookies = withContext(Dispatchers.IO) { runCatching { readCookies(context) } } }
    BackHandler(pane != null) { pane = null }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(pane?.title ?: "Settings") },
            navigationIcon = {
                IconButton({ if (pane == null) onBack() else pane = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            },
            actions = { if (pane == null) ViewSwitch(store) }
        )
    }) { padding ->
        val modifier = Modifier.padding(padding)
        when (pane) {
            null -> Home(store, modifier, { subtitle(it, store, cookies) }) { pane = it }
            Pane.General -> General(store, modifier)
            Pane.Cookies -> CookiesPane(cookies, modifier) { reloads++ }
            Pane.Addresses -> AddressesPane(store.addresses, modifier)
        }
    }
}

private fun subtitle(pane: Pane, store: Store, cookies: Cookies) = when (pane) {
    Pane.General -> "Search engine, theme, ad blocking"
    Pane.Cookies -> cookieSummary(cookies)
    Pane.Addresses -> store.addresses.run { "${remembered.size} remembered · ${forgotten.size} forgotten" }
}

private fun cookieSummary(cookies: Cookies) = when {
    cookies == null -> "Loading…"
    cookies.isFailure -> "Couldn't read cookies: ${cookies.exceptionOrNull()?.message}"
    else -> cookies.getOrThrow().let { "${it.size} sites · ${it.values.sumOf(List<Cookie>::size)} cookies" }
}

@Composable
private fun Home(store: Store, modifier: Modifier, subtitle: (Pane) -> String, open: (Pane) -> Unit) {
    if (store.settingsGrid) {
        Column(modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pane.entries.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { Tile(it, subtitle(it), Modifier.weight(1f)) { open(it) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    } else {
        Column(modifier) {
            Pane.entries.forEach {
                ListItem(
                    headlineContent = { Text(it.title) },
                    supportingContent = { Text(subtitle(it)) },
                    leadingContent = { Icon(painterResource(it.icon), null) },
                    modifier = Modifier.clickable { open(it) }
                )
            }
        }
    }
}

@Composable
private fun Tile(pane: Pane, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.extraSmall
    Column(
        modifier
            .height(112.dp)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(painterResource(pane.icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(pane.title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ViewSwitch(store: Store) = Box(Modifier.padding(end = 12.dp)) {
    Segmented(listOf(false, true), store.settingsGrid, { store.settingsGrid = it }, 32.dp) { grid, color ->
        val modifier = Modifier.size(20.dp)
        if (grid) Icon(painterResource(R.drawable.ic_grid), "Grid view", modifier, color)
        else Icon(Icons.AutoMirrored.Filled.List, "List view", modifier, color)
    }
}

@Composable
private fun General(store: Store, modifier: Modifier) {
    var picking by remember { mutableStateOf(false) }
    Column(modifier.verticalScroll(rememberScrollState())) {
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
    if (picking) EngineDialog(store) { picking = false }
}

@Composable
private fun CookiesPane(cookies: Cookies, modifier: Modifier, onCleared: () -> Unit) {
    var open by remember { mutableStateOf<String?>(null) }
    var confirming by remember { mutableStateOf(false) }
    val sites = cookies?.getOrNull()
    LazyColumn(modifier) {
        item {
            Row(Modifier.padding(start = 16.dp, end = 8.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(cookieSummary(cookies), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                if (!sites.isNullOrEmpty()) {
                    TextButton({ confirming = true }, shape = MaterialTheme.shapes.extraSmall) { Text("Clear all") }
                }
            }
        }
        sites?.forEach { (site, list) ->
            item(site) {
                ListItem(
                    headlineContent = { Text(site) },
                    supportingContent = { Text(if (list.size == 1) "1 cookie" else "${list.size} cookies") },
                    modifier = Modifier.clickable { open = if (open == site) null else site }
                )
            }
            if (open == site) items(list) { CookieRow(it) }
        }
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("Clear all cookies?") },
        text = { Text("You'll be signed out of most sites.") },
        confirmButton = {
            TextButton({
                confirming = false
                CookieManager.getInstance().removeAllCookies { onCleared() }
            }, shape = MaterialTheme.shapes.extraSmall) { Text("Clear") }
        },
        dismissButton = {
            TextButton({ confirming = false }, shape = MaterialTheme.shapes.extraSmall) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddressesPane(addresses: Addresses, modifier: Modifier) {
    var editing by remember { mutableStateOf<String?>(null) }
    LazyColumn(modifier) {
        item {
            Column {
                Section("Suggestions")
                ListItem(
                    headlineContent = { Text("Suggest after typing") },
                    supportingContent = { Text("Times typed") },
                    trailingContent = { NumberSwitch(addresses.suggestAfter) { addresses.suggestAfter = it } }
                )
                ListItem(
                    headlineContent = { Text("Suggestions shown") },
                    trailingContent = { NumberSwitch(addresses.shown) { addresses.shown = it } }
                )
                Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.Bottom) {
                    Box(Modifier.weight(1f)) { Section("Remembered") }
                    if (addresses.remembered.isNotEmpty()) {
                        TextButton(addresses::clear, shape = MaterialTheme.shapes.extraSmall) { Text("Clear all") }
                    }
                }
            }
        }
        items(addresses.remembered, { it.address }) { typed ->
            AddressRow(typed.address, 52.dp) { close ->
                DropdownMenuItem({ Text("Edit") }, { close(); editing = typed.address })
                DropdownMenuItem({ Text("Remove") }, { close(); addresses.remove(typed.address) })
                DropdownMenuItem({ Text("Forget") }, { close(); addresses.forget(typed.address) })
            }
        }
        if (addresses.remembered.isEmpty()) item { Hint("Addresses you type appear here") }
        item { Section("Forgotten") }
        items(addresses.forgotten, { it }) { address ->
            AddressRow(address, 52.dp) { close ->
                DropdownMenuItem({ Text("Remember again") }, { close(); addresses.rememberAgain(address) })
            }
        }
        if (addresses.forgotten.isEmpty()) item { Hint("Addresses you forget appear here") }
    }
    editing?.let { EditAddressDialog(it, addresses) { editing = null } }
}

@Composable
private fun NumberSwitch(value: Int, onPick: (Int) -> Unit) = Segmented((1..5).toList(), value, onPick, 28.dp) { n, color ->
    Text("$n", color = color, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun Hint(text: String) = Text(
    text,
    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodyMedium
)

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
private fun ThemeSwitch(store: Store) = Segmented(Theme.entries, store.theme, { store.theme = it }, 28.dp) { theme, color ->
    Text(theme.name, color = color, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun <T> Segmented(options: List<T>, selected: T, onPick: (T) -> Unit, height: Dp, content: @Composable (T, Color) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.extraSmall
    Row(Modifier.border(1.dp, colors.outline, shape).clip(shape)) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier
                    .height(height)
                    .background(if (on) colors.primary else Color.Transparent)
                    .clickable(role = Role.Button) { onPick(option) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) { content(option, if (on) colors.onPrimary else colors.onSurface) }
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
