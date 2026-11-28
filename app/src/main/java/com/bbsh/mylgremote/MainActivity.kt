package com.bbsh.mylgremote

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bbsh.mylgremote.ui.RemoteViewModel
import com.bbsh.mylgremote.ui.apps.AppsScreen
import com.bbsh.mylgremote.ui.connect.ConnectScreen
import com.bbsh.mylgremote.ui.remote.RemoteScreen
import com.bbsh.mylgremote.ui.settings.SettingsScreen
import com.bbsh.mylgremote.ui.theme.MyLgRemoteTheme

class MainActivity : ComponentActivity() {
    private val vm: RemoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MyLgRemoteTheme { RemoteRoot(vm) } }
    }

    /** Phone volume keys control the TV while connected. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val repo = vm.repo
        if (repo.isConnected && (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP) repo.volumeUp() else repo.volumeDown()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    REMOTE("Remote", Icons.Rounded.SettingsRemote),
    APPS("Apps", Icons.Rounded.Apps),
    SETTINGS("Settings", Icons.Rounded.Settings),
}

@Composable
private fun RemoteRoot(vm: RemoteViewModel) {
    val tv by vm.savedTv.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.clearMessage() }
    }

    // No paired TV yet → pairing screen.
    val paired = tv?.clientKey != null

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (paired) NavigationBar {
                Tab.entries.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        if (!paired) {
            ConnectScreen(vm, m)
        } else when (Tab.entries[tab]) {
            Tab.REMOTE -> RemoteScreen(vm, m)
            Tab.APPS -> AppsScreen(vm, m)
            Tab.SETTINGS -> SettingsScreen(vm, m)
        }
    }
}
