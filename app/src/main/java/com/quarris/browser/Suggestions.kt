package com.quarris.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties

@Composable
fun Suggestions(list: List<String>, addresses: Addresses, onPick: (String) -> Unit, onEdit: (String) -> Unit) {
    val shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(3.dp, shape)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .padding(vertical = 4.dp)
    ) {
        list.forEach { address ->
            AddressRow(address, 44.dp, { onPick(address) }) { close ->
                DropdownMenuItem({ Text("Edit") }, { close(); onEdit(address) })
                DropdownMenuItem({ Text("Remove") }, { close(); addresses.remove(address) })
                DropdownMenuItem({ Text("Forget") }, { close(); addresses.forget(address) })
            }
        }
    }
}

// The hold menu must not take focus, or the address field would lose it and close the suggestions under the menu.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AddressRow(address: String, height: Dp, onClick: () -> Unit = {}, menu: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .combinedClickable(onLongClick = { open = true }, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(address, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
        DropdownMenu(open, { open = false }, properties = PopupProperties(focusable = false)) { menu { open = false } }
    }
}

@Composable
fun EditAddressDialog(address: String, addresses: Addresses, onDone: () -> Unit) {
    var text by remember { mutableStateOf(address) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Edit address") },
        text = {
            OutlinedTextField(
                text,
                { text = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
            )
        },
        confirmButton = {
            TextButton({ addresses.edit(address, text); onDone() }, shape = MaterialTheme.shapes.extraSmall) { Text("Save") }
        },
        dismissButton = {
            TextButton(onDone, shape = MaterialTheme.shapes.extraSmall) { Text("Cancel") }
        }
    )
}
