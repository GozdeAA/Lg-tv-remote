package com.bbsh.mylgremote.data.tv

import com.bbsh.mylgremote.data.prefs.SavedTv
import com.bbsh.mylgremote.data.prefs.TvPrefs
import com.bbsh.mylgremote.util.logW
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import org.json.JSONObject

data class VolumeState(val volume: Int, val muted: Boolean)
data class TvApp(val id: String, val title: String, val iconUrl: String?)
data class TvInput(val id: String, val label: String, val connected: Boolean)

/**
 * Single entry point the UI, notification and widget talk to.
 * Keeps the TV connection alive while at least one holder has called [acquire].
 */
class TvRepository(
    http: OkHttpClient,
    private val prefs: TvPrefs,
    private val scope: CoroutineScope,
) {
    private val ssap = SsapClient(http)
    private val pointer = PointerClient(http)

    val state: StateFlow<ConnState> = ssap.state
    val isConnected: Boolean get() = state.value == ConnState.Connected

    private val _volume = MutableStateFlow<VolumeState?>(null)
    val volume: StateFlow<VolumeState?> = _volume.asStateFlow()

    private val _apps = MutableStateFlow<List<TvApp>>(emptyList())
    val apps: StateFlow<List<TvApp>> = _apps.asStateFlow()

    private val _foregroundApp = MutableStateFlow<String?>(null)
    val foregroundApp: StateFlow<String?> = _foregroundApp.asStateFlow()

    private val _inputs = MutableStateFlow<List<TvInput>>(emptyList())
    val inputs: StateFlow<List<TvInput>> = _inputs.asStateFlow()

    /** True while a text field on the TV has focus (on-screen keyboard is up). */
    private val _keyboardOpen = MutableStateFlow(false)
    val keyboardOpen: StateFlow<Boolean> = _keyboardOpen.asStateFlow()

    private val _pointerReady = MutableStateFlow(false)
    val pointerReady: StateFlow<Boolean> = _pointerReady.asStateFlow()

    private var holders = 0
    private var loopJob: Job? = null

    // ---- connection lifecycle -------------------------------------------------------------

    @Synchronized
    fun acquire() {
        holders++
        if (loopJob?.isActive != true) loopJob = scope.launch { connectionLoop() }
    }

    @Synchronized
    fun release() {
        holders = (holders - 1).coerceAtLeast(0)
        if (holders == 0) {
            loopJob?.cancel()
            loopJob = null
            pointer.close()
            ssap.disconnect()
        }
    }

    /** Drop the current connection and start again (after the saved TV changed). */
    @Synchronized
    fun reconnect() {
        loopJob?.cancel()
        pointer.close()
        ssap.disconnect()
        if (holders > 0) loopJob = scope.launch { connectionLoop() }
    }

    private suspend fun connectionLoop() {
        var backoff = 2_000L
        while (scope.isActive) {
            val tv = prefs.current()
            if (tv == null) {
                prefs.savedTv.first { it != null }
                continue
            }
            if (state.value == ConnState.CertificateChanged) {
                // Don't keep retrying against a TV we no longer trust; wait for re-pairing
                // (forgetTv / pair call reconnect(), which restarts this loop).
                awaitCancellation()
            }
            try {
                runSession(tv)
                backoff = 2_000L
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                logW(TAG) { "connection failed: ${e.message}" }
            }
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(30_000L)
        }
    }

    private suspend fun runSession(tv: SavedTv) = coroutineScope {
        CertificatePins.setPin(tv.ip, tv.certPin)
        val key = ssap.connect(tv.ip, tv.clientKey)
        if (key.isNotBlank() && key != tv.clientKey) prefs.saveClientKey(key)
        if (tv.certPin == null) {
            // First successful pairing (or upgrade from a version without pinning): pin it now.
            CertificatePins.lastSeen(tv.ip)?.let { fp ->
                prefs.saveCertPin(fp)
                CertificatePins.setPin(tv.ip, fp)
            }
        }

        val session = launch {
            launch { openPointer() }
            launch { subscribeVolume() }
            launch { subscribeForegroundApp() }
            launch { subscribeKeyboard() }
            launch { refreshApps() }
            launch { refreshInputs() }
            if (tv.mac.isNullOrBlank()) launch { fetchMac() }
        }
        try {
            ssap.state.first { it != ConnState.Connected }
        } finally {
            session.cancel()
            pointer.close()
            _pointerReady.value = false
            _keyboardOpen.value = false
        }
    }

    private suspend fun openPointer() {
        runCatching {
            val path = ssap.request(SsapUris.POINTER_SOCKET).getString("socketPath")
            pointer.open(path) { _pointerReady.value = false }
            _pointerReady.value = true
        }.onFailure { logW(TAG) { "pointer socket: ${it.message}" } }
    }

    private suspend fun subscribeVolume() {
        ssap.subscribe(SsapUris.GET_VOLUME).catch { }.collect { p ->
            val status = p.optJSONObject("volumeStatus")
            _volume.value = if (status != null) {
                VolumeState(status.optInt("volume"), status.optBoolean("muteStatus"))
            } else {
                VolumeState(p.optInt("volume"), p.optBoolean("muted"))
            }
        }
    }

    private suspend fun subscribeForegroundApp() {
        ssap.subscribe(SsapUris.FOREGROUND_APP).catch { }.collect { p ->
            _foregroundApp.value = p.optString("appId").ifBlank { null }
        }
    }

    private suspend fun subscribeKeyboard() {
        ssap.subscribe(SsapUris.REGISTER_KEYBOARD).catch { }.collect { p ->
            p.optJSONObject("currentWidget")?.let { _keyboardOpen.value = it.optBoolean("focus") }
        }
    }

    suspend fun refreshApps() {
        runCatching {
            val arr = ssap.request(SsapUris.LIST_LAUNCH_POINTS).optJSONArray("launchPoints")
            _apps.value = buildList {
                if (arr != null) for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { continue }
                    add(
                        TvApp(
                            id = id,
                            title = o.optString("title", id),
                            iconUrl = o.optString("largeIcon").ifBlank { o.optString("icon") }.ifBlank { null },
                        ),
                    )
                }
            }
        }.onFailure { logW(TAG) { "apps: ${it.message}" } }
    }

    suspend fun refreshInputs() {
        runCatching {
            val arr = ssap.request(SsapUris.INPUT_LIST).optJSONArray("devices")
            _inputs.value = buildList {
                if (arr != null) for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(TvInput(o.getString("id"), o.optString("label", o.getString("id")), o.optBoolean("connected")))
                }
            }
        }.onFailure { logW(TAG) { "inputs: ${it.message}" } }
    }

    private suspend fun fetchMac() {
        runCatching {
            val p = ssap.request(SsapUris.CONNECTION_INFO)
            val macs = listOfNotNull(
                p.optJSONObject("wiredInfo")?.optString("macAddress"),
                p.optJSONObject("wifiInfo")?.optString("macAddress"),
            ).filter { WakeOnLan.parseMac(it) != null }
            if (macs.isNotEmpty()) prefs.saveMac(macs.joinToString(","))
        }.onFailure { logW(TAG) { "mac: ${it.message}" } }
    }

    /**
     * Runs [block] once connected. Used by the widget and notification, which may be called while
     * the app is closed: connects briefly, then lets go.
     */
    suspend fun withConnection(block: suspend TvRepository.() -> Unit) {
        if (isConnected) { block(); return }
        acquire()
        try {
            val ok = withTimeoutOrNull(10_000) { state.first { it == ConnState.Connected } }
            if (ok != null) block()
        } finally {
            scope.launch { delay(5_000); release() }
        }
    }

    // ---- commands -------------------------------------------------------------------------

    private fun fire(uri: String, payload: JSONObject? = null) {
        scope.launch { runCatching { ssap.request(uri, payload) }.onFailure { logW(TAG) { "$uri: ${it.message}" } } }
    }

    fun button(b: TvButton) {
        if (!pointer.button(b)) {
            // Fallback for keys that also have an SSAP call.
            when (b) {
                TvButton.VOLUMEUP -> volumeUp()
                TvButton.VOLUMEDOWN -> volumeDown()
                TvButton.CHANNELUP -> channelUp()
                TvButton.CHANNELDOWN -> channelDown()
                else -> Unit
            }
        }
    }

    fun move(dx: Int, dy: Int) { pointer.move(dx, dy) }
    fun click() { pointer.click() }
    fun scroll(dy: Int) { pointer.scroll(0, dy) }

    fun volumeUp() = fire(SsapUris.VOLUME_UP)
    fun volumeDown() = fire(SsapUris.VOLUME_DOWN)
    fun toggleMute() = fire(SsapUris.SET_MUTE, JSONObject().put("mute", !(volume.value?.muted ?: false)))
    fun channelUp() = fire(SsapUris.CHANNEL_UP)
    fun channelDown() = fire(SsapUris.CHANNEL_DOWN)
    fun play() = fire(SsapUris.PLAY)
    fun pause() = fire(SsapUris.PAUSE)
    fun stop() = fire(SsapUris.STOP)
    fun rewind() = fire(SsapUris.REWIND)
    fun fastForward() = fire(SsapUris.FAST_FORWARD)
    fun launchApp(id: String) = fire(SsapUris.LAUNCH, JSONObject().put("id", id))
    fun switchInput(id: String) = fire(SsapUris.SWITCH_INPUT, JSONObject().put("inputId", id))

    fun insertText(text: String) = fire(SsapUris.INSERT_TEXT, JSONObject().put("text", text).put("replace", 0))
    fun deleteChars(count: Int) = fire(SsapUris.DELETE_CHARS, JSONObject().put("count", count))
    fun sendEnter() = fire(SsapUris.SEND_ENTER)

    /** On: Wake-on-LAN, then reconnect. Off: system/turnOff. */
    suspend fun togglePower() {
        if (isConnected) {
            runCatching { ssap.request(SsapUris.TURN_OFF) }
        } else {
            powerOn()
        }
    }

    suspend fun powerOn(): Boolean {
        val tv = prefs.current() ?: return false
        val macs = tv.mac?.split(",")?.filter { it.isNotBlank() }.orEmpty()
        if (macs.isEmpty()) return false
        macs.forEach { mac -> runCatching { WakeOnLan.send(mac, tv.ip) } }
        reconnect()
        return true
    }

    private companion object {
        const val TAG = "TvRepository"
    }
}
