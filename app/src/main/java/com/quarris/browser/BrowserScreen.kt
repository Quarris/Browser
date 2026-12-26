package com.quarris.browser

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private enum class Page { Web, Bookmarks, History, Settings }

@Composable
fun BrowserScreen(browser: Browser) {
    var page by remember { mutableStateOf(Page.Web) }
    var tabsOpen by remember { mutableStateOf(false) }
    val tab = browser.current
    val back = { page = Page.Web }
    val open = { url: String ->
        browser.open(url)
        page = Page.Web
    }

    BackHandler(page != Page.Web, back)
    BackHandler(page == Page.Web && tab?.canGoBack == true) { tab?.webView?.goBack() }
    BackHandler(page == Page.Web && browser.consoleOpen) { browser.consoleOpen = false }
    BackHandler(page == Page.Web && tabsOpen) { tabsOpen = false }

    when (page) {
        Page.Web -> WebPage(browser, tabsOpen, { tabsOpen = !tabsOpen }) { page = it }
        Page.Bookmarks -> EntriesPage("Bookmarks", browser.store.bookmarks, open, back)
        Page.History -> EntriesPage("History", browser.store.history, open, back, clearable = true)
        Page.Settings -> SettingsPage(browser.store, back)
    }
    browser.prompt?.let { SitePromptDialog(it) }
    browser.fullscreen?.let { FullscreenVideo(it) }
}

@Composable
private fun WebPage(browser: Browser, tabsOpen: Boolean, toggleTabs: () -> Unit, navigate: (Page) -> Unit) {
    val tab = browser.current
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        if (tab == null) {
            StartPage(Modifier.weight(1f).fillMaxWidth())
        } else {
            key(tab) {
                AndroidView(
                    factory = { tab.webView.apply { (parent as? ViewGroup)?.removeView(this) } },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
        if (browser.consoleOpen && tab != null) ConsolePanel(tab) { browser.consoleOpen = false }
        if (tabsOpen) TabStrip(browser, toggleTabs)
        BottomBar(browser, tabsOpen, toggleTabs, navigate)
    }
}

@Composable
private fun StartPage(modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(144.dp), tint = MaterialTheme.colorScheme.primary)
        Text("Browser", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Search or type a URL below",
            Modifier.padding(top = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun BottomBar(browser: Browser, tabsOpen: Boolean, toggleTabs: () -> Unit, navigate: (Page) -> Unit) {
    val tab = browser.current
    Box(Modifier.navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            AddressField(browser, Modifier.weight(1f).padding(end = 16.dp))
            BarButton(toggleTabs) {
                val color = if (tabsOpen) MaterialTheme.colorScheme.primary else LocalContentColor.current
                Box(
                    Modifier.size(22.dp).border(2.dp, color, MaterialTheme.shapes.extraSmall),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${browser.tabs.size}", Modifier.offset(x = 0.5.dp), color = color, style = MaterialTheme.typography.labelMedium)
                }
            }
            Menu(browser, navigate)
        }
        if (tab != null && tab.progress < 100) {
            LinearProgressIndicator(progress = { tab.progress / 100f }, modifier = Modifier.fillMaxWidth().height(2.dp))
        }
    }
}

@Composable
private fun BarButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(44.dp, 40.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun AddressField(browser: Browser, modifier: Modifier) {
    val tab = browser.current
    val url = tab?.url.orEmpty()
    var field by remember(tab) { mutableStateOf(TextFieldValue(url)) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focus = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val addresses = browser.store.addresses
    var typing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(url, focused) {
        if (!focused) {
            field = TextFieldValue(url)
            typing = false
        }
    }
    LaunchedEffect(tab) {
        if (tab != null && tab.focusAddress) {
            tab.focusAddress = false
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    val go = { input: String ->
        addresses.record(input)
        browser.open(input)
        focus.clearFocus()
    }
    val suggestions = if (focused && typing) addresses.suggest(field.text) else emptyList()
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        if (suggestions.isNotEmpty()) Suggestions(suggestions, addresses, go) { editing = it }
        BasicTextField(
            value = field,
            onValueChange = {
                if (it.text != field.text) typing = true
                field = it
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp)
                .focusRequester(focusRequester)
                .onTripleTap { field = field.copy(selection = TextRange(0, field.text.length)) },
            textStyle = TextStyle(color = colors.onSurface, fontSize = 15.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { go(field.text) }),
            singleLine = true,
            interactionSource = interaction,
            cursorBrush = SolidColor(colors.primary),
            decorationBox = { input ->
                Row(
                    Modifier
                        .height(36.dp)
                        .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outline, MaterialTheme.shapes.extraSmall)
                        .padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        if (field.text.isEmpty()) Text("Search or type URL", color = colors.onSurfaceVariant, fontSize = 15.sp)
                        input()
                    }
                    if (tab != null) {
                        val loading = tab.progress < 100
                        Box(
                            Modifier
                                .size(32.dp)
                                .clickable(role = Role.Button) { if (loading) tab.webView.stopLoading() else tab.webView.reload() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (loading) Icons.Default.Close else Icons.Default.Refresh,
                                if (loading) "Stop" else "Reload",
                                Modifier.size(20.dp),
                                tint = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        )
    }
    editing?.let { EditAddressDialog(it, addresses) { editing = null } }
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
private fun Menu(browser: Browser, navigate: (Page) -> Unit) {
    val tab = browser.current
    val store = browser.store
    var open by remember { mutableStateOf(false) }
    val pick = { action: () -> Unit ->
        open = false
        action()
    }
    Box {
        BarButton({ open = true }) { Icon(Icons.Default.MoreVert, "Menu") }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("Forward") }, { pick { tab?.webView?.goForward() } }, enabled = tab?.canGoForward == true)
            DropdownMenuItem(
                { Text(if (tab != null && tab.url in store.bookmarks) "Remove bookmark" else "Bookmark this page") },
                { pick { tab?.let { store.bookmarks.toggle(it.title, it.url) } } },
                enabled = tab != null
            )
            DropdownMenuItem({ Text("New tab") }, { pick { browser.newTab(focusAddress = true) } })
            DropdownMenuItem({ Text("Bookmarks") }, { pick { navigate(Page.Bookmarks) } })
            DropdownMenuItem({ Text("History") }, { pick { navigate(Page.History) } })
            DropdownMenuItem({ Text("Settings") }, { pick { navigate(Page.Settings) } })
            DropdownMenuItem({ Text("Console") }, { pick { browser.consoleOpen = true } }, enabled = tab != null)
        }
    }
}

@Composable
private fun TabStrip(browser: Browser, close: () -> Unit) {
    Row(Modifier.padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(browser.tabs) { tab ->
                Circle(tab == browser.current, {
                    browser.current = tab
                    close()
                }, { browser.close(tab) }) {
                    val icon = tab.icon
                    if (icon != null) {
                        Image(icon.asImageBitmap(), tab.title, Modifier.size(20.dp))
                    } else {
                        Text(Uri.parse(tab.url).host.orEmpty().removePrefix("www.").take(1).uppercase())
                    }
                }
            }
            item {
                Circle(false, {
                    browser.newTab(focusAddress = true)
                    close()
                }) { Icon(Icons.Default.Add, "New tab") }
            }
        }
        browser.current?.let { current ->
            Circle(false, { browser.close(current) }, size = 28.dp) {
                Icon(Icons.Default.Close, "Close tab", Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Circle(
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    size: Dp = 40.dp,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.surfaceVariant)
            .border(2.dp, if (selected) colors.primary else Color.Transparent, CircleShape)
            .combinedClickable(onLongClick = onLongClick, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}
