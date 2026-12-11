package com.quarris.browser

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private enum class Page { Web, Bookmarks, History }

@Composable
fun BrowserScreen(browser: Browser) {
    var page by remember { mutableStateOf(Page.Web) }
    var tabsOpen by remember { mutableStateOf(false) }
    val tab = browser.current
    val back = { page = Page.Web }
    val open = { url: String ->
        tab.load(url)
        page = Page.Web
    }

    BackHandler(page != Page.Web, back)
    BackHandler(page == Page.Web && tab.canGoBack, tab.webView::goBack)
    BackHandler(page == Page.Web && tabsOpen) { tabsOpen = false }

    when (page) {
        Page.Web -> WebPage(browser, tabsOpen, { tabsOpen = !tabsOpen }) { page = it }
        Page.Bookmarks -> EntriesPage("Bookmarks", browser.store.bookmarks, open, back)
        Page.History -> EntriesPage("History", browser.store.history, open, back, clearable = true)
    }
}

@Composable
private fun WebPage(browser: Browser, tabsOpen: Boolean, toggleTabs: () -> Unit, navigate: (Page) -> Unit) {
    val tab = browser.current
    Column(Modifier.fillMaxSize().imePadding()) {
        AddressBar(tab)
        key(tab) {
            AndroidView(
                factory = { tab.webView.apply { (parent as? ViewGroup)?.removeView(this) } },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
        if (tabsOpen) TabStrip(browser)
        BottomBar(browser, tabsOpen, toggleTabs, navigate)
    }
}

@Composable
private fun AddressBar(tab: Tab) {
    var field by remember(tab, tab.url) { mutableStateOf(TextFieldValue(tab.url)) }
    val focus = LocalFocusManager.current
    val loading = tab.progress < 100
    Column(Modifier.statusBarsPadding()) {
        OutlinedTextField(
            value = field,
            onValueChange = { field = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .onTripleTap { field = field.copy(selection = TextRange(0, field.text.length)) },
            placeholder = { Text("Search or type URL") },
            trailingIcon = {
                IconButton({ if (loading) tab.webView.stopLoading() else tab.webView.reload() }) {
                    Icon(if (loading) Icons.Default.Close else Icons.Default.Refresh, if (loading) "Stop" else "Reload")
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = {
                tab.load(field.text)
                focus.clearFocus()
            }),
            singleLine = true
        )
        LinearProgressIndicator(
            progress = { tab.progress / 100f },
            modifier = Modifier.fillMaxWidth().alpha(if (loading) 1f else 0f)
        )
    }
}

// Watches taps before the text field sees them; the third tap is consumed so the field can't override the selection.
@Composable
private fun Modifier.onTripleTap(action: () -> Unit): Modifier {
    val current by rememberUpdatedState(action)
    return pointerInput(Unit) {
        var taps = 0
        var lastUp = 0L
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            taps = if (down.uptimeMillis - lastUp < viewConfiguration.doubleTapTimeoutMillis) taps + 1 else 1
            if (taps == 3) down.consume()
            val up = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture
            lastUp = up.uptimeMillis
            if (taps == 3) {
                up.consume()
                taps = 0
                current()
            }
        }
    }
}

@Composable
private fun TabStrip(browser: Browser) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(browser.tabs) { tab ->
            Circle(tab == browser.current, { browser.current = tab }, { browser.close(tab) }) {
                val icon = tab.icon
                if (icon != null) {
                    Image(icon.asImageBitmap(), tab.title, Modifier.size(20.dp))
                } else {
                    Text(Uri.parse(tab.url).host.orEmpty().removePrefix("www.").take(1).uppercase())
                }
            }
        }
        item {
            Circle(false, { browser.newTab() }) { Icon(Icons.Default.Add, "New tab") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Circle(selected: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(colors.surfaceVariant)
            .border(2.dp, if (selected) colors.primary else Color.Transparent, CircleShape)
            .combinedClickable(onLongClick = onLongClick, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun BottomBar(browser: Browser, tabsOpen: Boolean, toggleTabs: () -> Unit, navigate: (Page) -> Unit) {
    val tab = browser.current
    val store = browser.store
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().navigationBarsPadding(), horizontalArrangement = Arrangement.SpaceEvenly) {
        IconButton(tab.webView::goBack, enabled = tab.canGoBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
        }
        IconButton(tab.webView::goForward, enabled = tab.canGoForward) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, "Forward")
        }
        IconButton({ store.bookmarks.toggle(tab.title, tab.url) }) {
            val saved = tab.url in store.bookmarks
            Icon(
                Icons.Default.Star,
                "Bookmark",
                tint = if (saved) MaterialTheme.colorScheme.primary else LocalContentColor.current.copy(alpha = 0.4f)
            )
        }
        IconButton(toggleTabs) {
            val color = if (tabsOpen) MaterialTheme.colorScheme.primary else LocalContentColor.current
            Box(
                Modifier.size(22.dp).border(2.dp, color, MaterialTheme.shapes.extraSmall),
                contentAlignment = Alignment.Center
            ) {
                Text("${browser.tabs.size}", color = color, style = MaterialTheme.typography.labelMedium)
            }
        }
        Box {
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Menu") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("New tab") }, {
                    menu = false
                    browser.newTab()
                })
                DropdownMenuItem({ Text("Bookmarks") }, {
                    menu = false
                    navigate(Page.Bookmarks)
                })
                DropdownMenuItem({ Text("History") }, {
                    menu = false
                    navigate(Page.History)
                })
                DropdownMenuItem(
                    { Text("Block ads") },
                    { store.adBlock = !store.adBlock },
                    trailingIcon = { Checkbox(store.adBlock, null) }
                )
            }
        }
    }
}
