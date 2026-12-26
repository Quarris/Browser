package com.quarris.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

enum class Level { Error, Failed, Blocked, Warning, Log }

class ConsoleEntry(val level: Level, val message: String, val source: String)

@Composable
fun ConsolePanel(tab: Tab, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val errors = tab.console.count { it.level == Level.Error || it.level == Level.Failed }
    Column(Modifier.fillMaxWidth().height(400.dp).background(colors.surfaceContainer)) {
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.height(44.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Console", style = MaterialTheme.typography.titleSmall)
            Text(
                if (errors == 1) " · 1 error" else " · $errors errors",
                Modifier.weight(1f),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton({ tab.console.clear() }, shape = MaterialTheme.shapes.extraSmall) { Text("Clear") }
            IconButton(onClose) { Icon(Icons.Default.Close, "Close console") }
        }
        LazyColumn {
            items(tab.console) { ConsoleRow(it) }
            if (tab.console.isEmpty()) item {
                Text("No messages from this page", Modifier.padding(16.dp), color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ConsoleRow(entry: ConsoleEntry) {
    val colors = MaterialTheme.colorScheme
    val color = when (entry.level) {
        Level.Error, Level.Failed -> colors.error
        Level.Blocked, Level.Warning -> colors.tertiary
        Level.Log -> colors.onSurfaceVariant
    }
    HorizontalDivider(color = colors.outlineVariant)
    SelectionContainer {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(entry.level.name, Modifier.width(56.dp), color = color, style = MaterialTheme.typography.labelSmall)
            Column {
                Text(entry.message, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                Text(entry.source, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
