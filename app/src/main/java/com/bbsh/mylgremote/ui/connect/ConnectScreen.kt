package com.bbsh.mylgremote.ui.connect

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bbsh.mylgremote.data.tv.ConnState
import com.bbsh.mylgremote.ui.RemoteViewModel

@Composable
fun ConnectScreen(vm: RemoteViewModel, modifier: Modifier = Modifier) {
    val found by vm.found.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val state by vm.repo.state.collectAsStateWithLifecycle()
    val saved by vm.savedTv.collectAsStateWithLifecycle()
    var manualIp by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.scan() }

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Connect your TV", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Your phone and TV must be on the same Wi-Fi network. With the TV on, pick it from the list, then accept the prompt that appears on the TV screen.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (saved != null && (state == ConnState.Connecting || state == ConnState.WaitingForPairing || state is ConnState.Failed)) {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state !is ConnState.Failed) CircularProgressIndicator(Modifier.size(24.dp))
                    Spacer(Modifier.size(12.dp))
                    Text(
                        when (state) {
                            ConnState.WaitingForPairing -> "Select “Allow” on the TV screen."
                            is ConnState.Failed -> "${saved?.ip}: couldn't connect. Retrying…"
                            else -> "${saved?.ip}: connecting…"
                        },
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TVs found", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (scanning) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else OutlinedButton(onClick = vm::scan) { Text("Scan again") }
        }

        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(found, key = { it.ip }) { tv ->
                ListItem(
                    headlineContent = { Text(tv.name) },
                    supportingContent = { Text(tv.ip) },
                    leadingContent = { Icon(Icons.Rounded.Tv, null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.padding(vertical = 4.dp).clickable { vm.pair(tv.ip, tv.name) },
                )
            }
            if (found.isEmpty() && !scanning) {
                item {
                    Text(
                        "No TV found. Make sure the TV is on, or enter its IP address manually (TV: Settings › General › Network).",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Text("Enter IP manually", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = manualIp,
                onValueChange = { manualIp = it },
                placeholder = { Text("192.168.1.0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { vm.pair(manualIp, "LG TV") },
                enabled = IP_REGEX.matches(manualIp.trim()),
            ) { Text("Connect") }
        }
    }
}

private val IP_REGEX = Regex("""^(\d{1,3}\.){3}\d{1,3}$""")
