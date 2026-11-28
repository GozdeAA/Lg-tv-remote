package com.bbsh.mylgremote.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bbsh.mylgremote.service.RemoteNotificationService
import com.bbsh.mylgremote.data.tv.ConnState
import com.bbsh.mylgremote.ui.CertificateWarning
import com.bbsh.mylgremote.ui.RemoteViewModel
import com.bbsh.mylgremote.ui.remote.statusText

@Composable
fun SettingsScreen(vm: RemoteViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tv by vm.savedTv.collectAsStateWithLifecycle()
    val state by vm.repo.state.collectAsStateWithLifecycle()
    val sensitivity by vm.sensitivity.collectAsStateWithLifecycle()
    val notifRunning by RemoteNotificationService.running.collectAsStateWithLifecycle()

    var mac by remember { mutableStateOf("") }
    var macError by remember { mutableStateOf(false) }
    LaunchedEffect(tv?.mac) { mac = tv?.mac.orEmpty() }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) RemoteNotificationService.start(context)
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)

        if (state == ConnState.CertificateChanged) CertificateWarning(onRepair = { vm.forgetTv() })

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tv?.name ?: "-", style = MaterialTheme.typography.titleMedium)
                Text("IP: ${tv?.ip ?: "-"}")
                Text("Status: ${statusText(state)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Text("Turn on the TV from your phone (Wake-on-LAN)", style = MaterialTheme.typography.titleMedium)
        Text(
            "On the TV, enable Settings › General › Devices › External Devices › “Turn on via Mobile”. " +
                "The MAC address is read automatically on the first connection; if it is missing, enter it here " +
                "(TV: Settings › General › Network › Wired/Wi-Fi connection).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = mac,
                onValueChange = { mac = it; macError = false },
                label = { Text("MAC address") },
                placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                isError = macError,
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = {
                val ok = mac.split(",").all { vm.saveMac(it) }
                macError = !ok
            }) { Text("Save") }
        }

        HorizontalDivider()

        Text("Touchpad sensitivity: ${"%.1f".format(sensitivity)}×", style = MaterialTheme.typography.titleMedium)
        Slider(value = sensitivity, onValueChange = vm::setSensitivity, valueRange = 0.5f..4f, steps = 6)

        HorizontalDivider()

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Notification remote", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Power and volume keys in the notification shade. Keeps the TV connection open in the background.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = notifRunning, onCheckedChange = { on ->
                if (!on) {
                    RemoteNotificationService.stop(context)
                } else if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    RemoteNotificationService.start(context)
                }
            })
        }
        Text(
            "Home screen widget: long-press the home screen › Widgets › LG Remote.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider()

        OutlinedButton(onClick = { vm.forgetTv() }, modifier = Modifier.fillMaxWidth()) {
            Text("Change TV / reset pairing")
        }
    }
}
