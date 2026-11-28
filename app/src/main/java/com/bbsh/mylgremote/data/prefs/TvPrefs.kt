package com.bbsh.mylgremote.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "tv_prefs")

data class SavedTv(
    val ip: String,
    val name: String,
    val clientKey: String?,
    val mac: String?,
)

enum class ControlMode { BUTTONS, TOUCHPAD }

class TvPrefs(private val context: Context) {
    private object K {
        val IP = stringPreferencesKey("ip")
        val NAME = stringPreferencesKey("name")
        val CLIENT_KEY = stringPreferencesKey("client_key")
        val MAC = stringPreferencesKey("mac")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val MODE = stringPreferencesKey("control_mode")
        val SENSITIVITY = floatPreferencesKey("touch_sensitivity")
    }

    private val store get() = context.dataStore

    val savedTv: Flow<SavedTv?> = store.data.map { p ->
        p[K.IP]?.let { SavedTv(it, p[K.NAME] ?: "LG TV", p[K.CLIENT_KEY], p[K.MAC]) }
    }
    val favorites: Flow<Set<String>> = store.data.map { it[K.FAVORITES] ?: emptySet() }
    val controlMode: Flow<ControlMode> = store.data.map { p ->
        p[K.MODE]?.let { runCatching { ControlMode.valueOf(it) }.getOrNull() } ?: ControlMode.BUTTONS
    }
    val sensitivity: Flow<Float> = store.data.map { it[K.SENSITIVITY] ?: 1.5f }

    suspend fun current(): SavedTv? = savedTv.first()

    suspend fun saveTv(ip: String, name: String) = store.edit {
        if (it[K.IP] != ip) { it.remove(K.CLIENT_KEY); it.remove(K.MAC) }
        it[K.IP] = ip
        it[K.NAME] = name
    }

    suspend fun saveClientKey(key: String) = store.edit { it[K.CLIENT_KEY] = key }
    suspend fun saveMac(mac: String) = store.edit { it[K.MAC] = mac }

    suspend fun forgetTv() = store.edit {
        it.remove(K.IP); it.remove(K.NAME); it.remove(K.CLIENT_KEY); it.remove(K.MAC)
    }

    suspend fun toggleFavorite(appId: String) = store.edit {
        val cur = it[K.FAVORITES] ?: emptySet()
        it[K.FAVORITES] = if (appId in cur) cur - appId else cur + appId
    }

    suspend fun setControlMode(mode: ControlMode) = store.edit { it[K.MODE] = mode.name }
    suspend fun setSensitivity(v: Float) = store.edit { it[K.SENSITIVITY] = v }
}
