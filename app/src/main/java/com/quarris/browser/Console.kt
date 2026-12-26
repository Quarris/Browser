package com.quarris.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Level { Error, Failed, Blocked, Warning, Log, Input, Result }

class ConsoleEntry(val level: Level, val message: String, val source: String)

@Composable
fun ConsolePanel(tab: Tab, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val errors = tab.console.count { it.level == Level.Error || it.level == Level.Failed }
    val list = rememberLazyListState()
    var command by remember { mutableStateOf("") }
    val run = {
        tab.run(command)
        command = ""
    }
    LaunchedEffect(tab.console.size) { if (tab.console.isNotEmpty()) list.animateScrollToItem(tab.console.lastIndex) }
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
        LazyColumn(Modifier.weight(1f), list) {
            items(tab.console) { ConsoleRow(it) }
            if (tab.console.isEmpty()) item {
                Text("No messages from this page", Modifier.padding(16.dp), color = colors.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.height(44.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("›", color = colors.primary, fontFamily = FontFamily.Monospace)
            BasicTextField(
                command,
                { command = it },
                Modifier.weight(1f).padding(horizontal = 8.dp),
                singleLine = true,
                textStyle = TextStyle(color = colors.onSurface, fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (command.isNotBlank()) run() }),
                decorationBox = { field ->
                    if (command.isEmpty()) Text("Run JavaScript on this page", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    field()
                }
            )
            TextButton(run, enabled = command.isNotBlank(), shape = MaterialTheme.shapes.extraSmall) { Text("Run") }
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
        Level.Input -> colors.primary
        Level.Result -> colors.onSurface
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
