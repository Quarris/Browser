package com.quarris.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntriesPage(title: String, entries: EntryList, onOpen: (String) -> Unit, onBack: () -> Unit, clearable: Boolean = false) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = {
                if (clearable) TextButton(entries::clear, shape = MaterialTheme.shapes.extraSmall) { Text("Clear") }
            }
        )
    }) { padding ->
        LazyColumn(contentPadding = padding) {
            if (entries.items.isEmpty()) item { Text("Nothing here yet", Modifier.padding(16.dp)) }
            items(entries.items) { entry ->
                ListItem(
                    headlineContent = { Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(entry.url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingContent = { IconButton({ entries.remove(entry.url) }) { Icon(Icons.Default.Delete, "Remove") } },
                    modifier = Modifier.clickable { onOpen(entry.url) }
                )
            }
        }
    }
}
