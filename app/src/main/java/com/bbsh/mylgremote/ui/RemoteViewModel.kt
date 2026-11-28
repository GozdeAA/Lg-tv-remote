package com.bbsh.mylgremote.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bbsh.mylgremote.container
import com.bbsh.mylgremote.data.prefs.ControlMode
import com.bbsh.mylgremote.data.tv.ConnState
import com.bbsh.mylgremote.data.tv.DiscoveredTv
import com.bbsh.mylgremote.data.tv.TvApp
import com.bbsh.mylgremote.data.tv.WakeOnLan
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppsUi(val favorites: List<TvApp>, val others: List<TvApp>, val favoriteIds: Set<String>)

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    val repo = c.repository
    private val prefs = c.prefs

    val savedTv = prefs.savedTv.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val controlMode = prefs.controlMode.stateIn(viewModelScope, SharingStarted.Eagerly, ControlMode.BUTTONS)
    val sensitivity = prefs.sensitivity.stateIn(viewModelScope, SharingStarted.Eagerly, 1.5f)

    val appsUi: StateFlow<AppsUi> = combine(repo.apps, prefs.favorites) { apps, favs ->
        val (f, o) = apps.partition { it.id in favs }
        AppsUi(f, o, favs)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppsUi(emptyList(), emptyList(), emptySet()))

    // ---- discovery ----
    private val _found = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val found: StateFlow<List<DiscoveredTv>> = _found.asStateFlow()
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()
    private var scanJob: Job? = null

    fun scan() {
        scanJob?.cancel()
        _found.value = emptyList()
        _scanning.value = true
        scanJob = viewModelScope.launch {
            try {
                c.discovery.scan().collect { tv -> _found.value = _found.value + tv }
            } catch (_: Exception) {
            } finally {
                _scanning.value = false
            }
        }
    }

    fun pair(ip: String, name: String) = viewModelScope.launch {
        prefs.saveTv(ip.trim(), name)
        repo.reconnect()
    }

    fun forgetTv() = viewModelScope.launch {
        prefs.forgetTv()
        repo.reconnect()
    }

    fun setControlMode(m: ControlMode) = viewModelScope.launch { prefs.setControlMode(m) }
    fun setSensitivity(v: Float) = viewModelScope.launch { prefs.setSensitivity(v) }
    fun toggleFavorite(id: String) = viewModelScope.launch { prefs.toggleFavorite(id) }

    /** Returns false if the MAC is invalid. */
    fun saveMac(mac: String): Boolean {
        if (WakeOnLan.parseMac(mac) == null) return false
        viewModelScope.launch { prefs.saveMac(mac.trim()) }
        return true
    }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun clearMessage() { _message.value = null }

    fun power() = viewModelScope.launch {
        if (repo.state.value == ConnState.Connected) {
            repo.togglePower()
        } else if (!repo.powerOn()) {
            _message.value = "A MAC address is needed to turn the TV on. Connect once while the TV is on, or enter it in Settings."
        } else {
            _message.value = "Wake signal sent…"
        }
    }
}
