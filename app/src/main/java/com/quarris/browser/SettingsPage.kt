package com.quarris.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(store: Store, onBack: () -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Settings") },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
        )
    }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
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
