package com.bbsh.mylgremote.ui.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.automirrored.rounded.Input
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bbsh.mylgremote.data.prefs.ControlMode
import com.bbsh.mylgremote.data.tv.ConnState
import com.bbsh.mylgremote.data.tv.TvButton
import com.bbsh.mylgremote.ui.CertificateWarning
import com.bbsh.mylgremote.ui.RemoteViewModel
import com.bbsh.mylgremote.ui.theme.Accent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(vm: RemoteViewModel, modifier: Modifier = Modifier) {
    val repo = vm.repo
    val state by repo.state.collectAsStateWithLifecycle()
    val tv by vm.savedTv.collectAsStateWithLifecycle()
    val volume by repo.volume.collectAsStateWithLifecycle()
    val mode by vm.controlMode.collectAsStateWithLifecycle()
    val sensitivity by vm.sensitivity.collectAsStateWithLifecycle()
    val tvKeyboard by repo.keyboardOpen.collectAsStateWithLifecycle()

    var showNumbers by rememberSaveable { mutableStateOf(false) }
    var showKeyboard by rememberSaveable { mutableStateOf(false) }
    var showInputs by rememberSaveable { mutableStateOf(false) }

    // Open our keyboard automatically when a text field gets focus on the TV.
    LaunchedEffect(tvKeyboard) { if (tvKeyboard) showKeyboard = true }

    Column(
        modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (state == ConnState.CertificateChanged) CertificateWarning(onRepair = { vm.forgetTv() })

        // Header: power, name/status, input, keyboard
        Row(verticalAlignment = Alignment.CenterVertically) {
            RemoteKey({ vm.power() }, icon = Icons.Rounded.PowerSettingsNew, contentDescription = "Power", container = Accent, content = Color.White, size = 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tv?.name ?: "LG TV", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor(state)))
                    Spacer(Modifier.width(6.dp))
                    val vol = volume
                    Text(
                        statusText(state) + if (state == ConnState.Connected && vol != null) {
                            " • Volume ${vol.volume}${if (vol.muted) " (muted)" else ""}"
                        } else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            RemoteKey({ showInputs = true }, icon = Icons.AutoMirrored.Rounded.Input, contentDescription = "Input source", size = 48.dp)
            Spacer(Modifier.width(8.dp))
            RemoteKey({ showKeyboard = true }, icon = Icons.Rounded.Keyboard, contentDescription = "Keyboard", size = 48.dp)
        }

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ControlMode.entries.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = mode == m,
                    onClick = { vm.setControlMode(m) },
                    shape = SegmentedButtonDefaults.itemShape(i, ControlMode.entries.size),
                ) { Text(if (m == ControlMode.BUTTONS) "Buttons" else "Touchpad") }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (mode) {
                ControlMode.BUTTONS -> ButtonsPad(repo, onNumbers = { showNumbers = true }, modifier = Modifier.fillMaxSize())
                ControlMode.TOUCHPAD -> TouchPad(repo, sensitivity)
            }
        }

        // Bottom: VOL rocker, nav keys, CH rocker
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Rocker("VOL", repo::volumeUp, repo::volumeDown)
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    RemoteKey({ repo.button(TvButton.BACK) }, icon = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    RemoteKey({ repo.button(TvButton.HOME) }, icon = Icons.Rounded.Home, contentDescription = "Home")
                    RemoteKey({ repo.button(TvButton.MENU) }, icon = Icons.Rounded.Settings, contentDescription = "TV settings")
                }
                RemoteKey(
                    repo::toggleMute,
                    icon = if (volume?.muted == true) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Mute",
                    size = 48.dp,
                )
            }
            Rocker("CH", repo::channelUp, repo::channelDown)
        }
    }

    if (showNumbers) NumbersSheet(repo) { showNumbers = false }
    if (showKeyboard) KeyboardSheet(repo) { showKeyboard = false }
    if (showInputs) InputSourceSheet(repo) { showInputs = false }
}

fun statusText(state: ConnState) = when (state) {
    ConnState.Connected -> "Connected"
    ConnState.Connecting -> "Connecting…"
    ConnState.WaitingForPairing -> "Waiting for approval on TV"
    ConnState.Disconnected -> "Not connected"
    is ConnState.Failed -> "Connection failed"
    ConnState.CertificateChanged -> "Certificate changed"
}

fun statusColor(state: ConnState) = when (state) {
    ConnState.Connected -> Color(0xFF4CAF50)
    ConnState.Connecting, ConnState.WaitingForPairing -> Color(0xFFFFC107)
    ConnState.CertificateChanged -> Color(0xFFE53935)
    else -> Color(0xFF9E9E9E)
}
