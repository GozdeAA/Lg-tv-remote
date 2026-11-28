package com.bbsh.mylgremote.ui.remote

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.Input
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bbsh.mylgremote.data.tv.TvButton
import com.bbsh.mylgremote.data.tv.TvRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NumbersSheet(repo: TvRepository, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val rows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { d -> NumKey("$d") { repo.button(TvButton.digit(d)) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NumKey("–") { repo.button(TvButton.DASH) }
                NumKey("0") { repo.button(TvButton.digit(0)) }
                NumKey("List") { repo.button(TvButton.LIST) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NumKey("Guide") { repo.button(TvButton.GUIDE) }
                NumKey("Info") { repo.button(TvButton.INFO) }
                NumKey("Exit") { repo.button(TvButton.EXIT) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun NumKey(label: String, onClick: () -> Unit) =
    RemoteKey(onClick, label = label, size = 72.dp, shape = RoundedCornerShape(20.dp))

/**
 * Text typed here is mirrored into the focused text field on the TV.
 * Only the difference to the previous value is sent (insert / delete).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyboardSheet(repo: TvRepository, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(Unit) { focus.requestFocus() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Type on TV", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = text,
                onValueChange = { new ->
                    val old = text
                    val common = old.commonPrefixWith(new).length
                    val toDelete = old.length - common
                    val toInsert = new.substring(common)
                    if (toDelete > 0) repo.deleteChars(toDelete)
                    if (toInsert.isNotEmpty()) repo.insertText(toInsert)
                    text = new
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text("Search, username…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { repo.sendEnter() }),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(onClick = { repo.deleteChars(1); text = text.dropLast(1) }) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, null)
                    Text("  Delete")
                }
                FilledTonalButton(onClick = {
                    if (text.isNotEmpty()) repo.deleteChars(text.length)
                    text = ""
                }) { Text("Clear") }
                FilledTonalButton(onClick = { repo.sendEnter() }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardReturn, null)
                    Text("  Send")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputSourceSheet(repo: TvRepository, onDismiss: () -> Unit) {
    val inputs by repo.inputs.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { repo.refreshInputs() }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text("Input source", Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium)
        if (inputs.isEmpty()) {
            Text("No inputs found", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn {
            items(inputs, key = { it.id }) { input ->
                ListItem(
                    headlineContent = { Text(input.label) },
                    supportingContent = { Text(if (input.connected) "Device connected" else "Empty") },
                    leadingContent = { Icon(Icons.AutoMirrored.Rounded.Input, null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .clickable { repo.switchInput(input.id); onDismiss() },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
