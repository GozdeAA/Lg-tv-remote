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
    /** SHA-256 fingerprint of the TV certificate, pinned after the first successful pairing. */
    val certPin: String? = null,
)

enum class ControlMode { BUTTONS, TOUCHPAD }

class TvPrefs(
    private val context: Context,
    private val cipher: SecretCipher = KeystoreSecretCipher(),
) {
    private object K {
        val IP = stringPreferencesKey("ip")
        val NAME = stringPreferencesKey("name")
        val CLIENT_KEY = stringPreferencesKey("client_key")
        val MAC = stringPreferencesKey("mac")
        val CERT_PIN = stringPreferencesKey("cert_pin")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val MODE = stringPreferencesKey("control_mode")
        val SENSITIVITY = floatPreferencesKey("touch_sensitivity")
    }

    private val store get() = context.dataStore

    val savedTv: Flow<SavedTv?> = store.data.map { p ->
        p[K.IP]?.let { ip ->
            SavedTv(
                ip = ip,
                name = p[K.NAME] ?: "LG TV",
                clientKey = p[K.CLIENT_KEY]?.let(cipher::decrypt),
                mac = p[K.MAC]?.let(cipher::decrypt),
                certPin = p[K.CERT_PIN],
            )
        }
    }
    val favorites: Flow<Set<String>> = store.data.map { it[K.FAVORITES] ?: emptySet() }
    val controlMode: Flow<ControlMode> = store.data.map { p ->
        p[K.MODE]?.let { runCatching { ControlMode.valueOf(it) }.getOrNull() } ?: ControlMode.BUTTONS
    }
    val sensitivity: Flow<Float> = store.data.map { it[K.SENSITIVITY] ?: 1.5f }

    suspend fun current(): SavedTv? = savedTv.first()

    /** Encrypts values that older app versions stored in plain text. */
    suspend fun migrateToEncrypted() = store.edit { p ->
        for (key in listOf(K.CLIENT_KEY, K.MAC)) {
            val v = p[key] ?: continue
            if (!v.startsWith(PrefixedSecretCipher.PREFIX)) p[key] = cipher.encrypt(v)
        }
    }

    suspend fun saveTv(ip: String, name: String) = store.edit {
        if (it[K.IP] != ip) { it.remove(K.CLIENT_KEY); it.remove(K.MAC); it.remove(K.CERT_PIN) }
        it[K.IP] = ip
        it[K.NAME] = name
    }

    suspend fun saveClientKey(key: String) = store.edit { it[K.CLIENT_KEY] = cipher.encrypt(key) }
    suspend fun saveMac(mac: String) = store.edit { it[K.MAC] = cipher.encrypt(mac) }
    suspend fun saveCertPin(fingerprint: String) = store.edit { it[K.CERT_PIN] = fingerprint }

    suspend fun forgetTv() = store.edit {
        it.remove(K.IP); it.remove(K.NAME); it.remove(K.CLIENT_KEY); it.remove(K.MAC); it.remove(K.CERT_PIN)
    }

    suspend fun toggleFavorite(appId: String) = store.edit {
        val cur = it[K.FAVORITES] ?: emptySet()
        it[K.FAVORITES] = if (appId in cur) cur - appId else cur + appId
    }

    suspend fun setControlMode(mode: ControlMode) = store.edit { it[K.MODE] = mode.name }
    suspend fun setSensitivity(v: Float) = store.edit { it[K.SENSITIVITY] = v }
}
