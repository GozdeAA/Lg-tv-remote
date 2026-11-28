package com.bbsh.mylgremote.data.tv

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

sealed interface ConnState {
    data object Disconnected : ConnState
    data object Connecting : ConnState
    /** The TV is showing the "allow this device" prompt. */
    data object WaitingForPairing : ConnState
    data object Connected : ConnState
    data class Failed(val message: String) : ConnState
    /** The TV presented a certificate different from the pinned one; needs re-pairing. */
    data object CertificateChanged : ConnState
}

class SsapException(message: String) : Exception(message)

/** One WebSocket connection to a webOS TV speaking the SSAP protocol. */
class SsapClient(private val http: OkHttpClient) {

    private val _state = MutableStateFlow<ConnState>(ConnState.Disconnected)
    val state: StateFlow<ConnState> = _state.asStateFlow()

    private var socket: WebSocket? = null
    private val nextId = AtomicInteger(1)
    private val pending = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()
    private val subscriptions = ConcurrentHashMap<String, (JSONObject) -> Unit>()
    private var registered: CompletableDeferred<String>? = null

    /**
     * Connects and registers. Returns the client key (new or existing).
     * Suspends while the TV shows its pairing prompt.
     */
    suspend fun connect(ip: String, clientKey: String?): String {
        if (!useUnsignedManifest) {
            try {
                return connectOnce(ip, clientKey, signed = true)
            } catch (e: SsapException) {
                // Newer firmware blacklists LG's legacy test signature: retry without it.
                if (e.message?.contains("blacklisted", ignoreCase = true) != true) throw e
                useUnsignedManifest = true
            }
        }
        return connectOnce(ip, clientKey, signed = false)
    }

    /** Set once the TV rejected the signed manifest; remembered for this app session. */
    @Volatile
    private var useUnsignedManifest = false

    private suspend fun connectOnce(ip: String, clientKey: String?, signed: Boolean): String {
        disconnect()
        _state.value = ConnState.Connecting
        val done = CompletableDeferred<String>()
        registered = done
        val request = Request.Builder().url("wss://$ip:3001").build()
        val ws = http.newWebSocket(request, Listener())
        socket = ws
        ws.send(SsapManifest.registerMessage(clientKey, signed).toString())
        return try {
            // Pairing prompt on the TV may stay open for a while.
            val key = withTimeout(60_000) { done.await() }
            _state.value = ConnState.Connected
            key
        } catch (e: Exception) {
            val msg = e.message ?: "Could not connect"
            val certChanged = _state.value == ConnState.CertificateChanged
            disconnect()
            _state.value = if (certChanged) ConnState.CertificateChanged else ConnState.Failed(msg)
            throw e
        }
    }

    fun disconnect() {
        socket?.close(1000, null)
        socket = null
        failAll("Connection closed")
        val s = _state.value
        if (s !is ConnState.Failed && s != ConnState.CertificateChanged) _state.value = ConnState.Disconnected
    }

    suspend fun request(uri: String, payload: JSONObject? = null): JSONObject {
        val ws = socket ?: throw SsapException("Not connected to TV")
        val id = "req_${nextId.getAndIncrement()}"
        val deferred = CompletableDeferred<JSONObject>()
        pending[id] = deferred
        val msg = JSONObject().put("type", "request").put("id", id).put("uri", uri)
        if (payload != null) msg.put("payload", payload)
        if (!ws.send(msg.toString())) {
            pending.remove(id)
            throw SsapException("Send failed")
        }
        return try {
            withTimeout(8_000) { deferred.await() }
        } finally {
            pending.remove(id)
        }
    }

    /** Subscribes to a URI; each TV push is emitted. Cancelling the flow unsubscribes. */
    fun subscribe(uri: String, payload: JSONObject? = null): Flow<JSONObject> = callbackFlow {
        val ws = socket ?: throw SsapException("Not connected to TV")
        val id = "sub_${nextId.getAndIncrement()}"
        subscriptions[id] = { trySend(it) }
        val msg = JSONObject().put("type", "subscribe").put("id", id).put("uri", uri)
        if (payload != null) msg.put("payload", payload)
        ws.send(msg.toString())
        awaitClose {
            subscriptions.remove(id)
            socket?.send(JSONObject().put("type", "unsubscribe").put("id", id).put("uri", uri).toString())
        }
    }

    private fun failAll(reason: String) {
        pending.values.forEach { it.completeExceptionally(SsapException(reason)) }
        pending.clear()
        subscriptions.clear()
        registered?.takeIf { !it.isCompleted }?.completeExceptionally(SsapException(reason))
    }

    private fun handle(text: String) {
        val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
        val type = msg.optString("type")
        val id = msg.optString("id")
        val payload = msg.optJSONObject("payload") ?: JSONObject()

        if (id == "register_0") {
            when (type) {
                "response" -> if (payload.optString("pairingType") == "PROMPT") {
                    _state.value = ConnState.WaitingForPairing
                }
                "registered" -> registered?.complete(payload.optString("client-key"))
                "error" -> registered?.completeExceptionally(
                    SsapException(msg.optString("error", "Pairing rejected")),
                )
            }
            return
        }

        subscriptions[id]?.let { cb ->
            if (type != "error") cb(payload)
            return
        }

        val deferred = pending.remove(id) ?: return
        if (type == "error" || payload.optBoolean("returnValue", true) == false) {
            deferred.completeExceptionally(
                SsapException(msg.optString("error").ifBlank { payload.optString("errorText", "Error") }),
            )
        } else {
            deferred.complete(payload)
        }
    }

    private fun isCertificateChanged(t: Throwable): Boolean =
        generateSequence(t) { it.cause }.take(10)
            .any { it.message?.contains(CertificatePins.CHANGED_MESSAGE) == true }

    private inner class Listener : WebSocketListener() {
        override fun onMessage(webSocket: WebSocket, text: String) {
            if (webSocket === socket) handle(text)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (webSocket !== socket) return
            socket = null
            failAll("Connection closed")
            _state.value = ConnState.Disconnected
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (webSocket !== socket) return
            socket = null
            if (isCertificateChanged(t)) {
                _state.value = ConnState.CertificateChanged
                failAll(CertificatePins.CHANGED_MESSAGE)
            } else {
                failAll(t.message ?: "Connection error")
                _state.value = ConnState.Failed(t.message ?: "Connection error")
            }
        }
    }
}
