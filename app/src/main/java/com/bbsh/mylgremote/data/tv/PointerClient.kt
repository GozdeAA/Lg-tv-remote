package com.bbsh.mylgremote.data.tv

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/** Buttons understood by the webOS pointer input socket. */
enum class TvButton {
    UP, DOWN, LEFT, RIGHT, ENTER, BACK, HOME, MENU, EXIT, INFO, QMENU,
    RED, GREEN, YELLOW, BLUE,
    VOLUMEUP, VOLUMEDOWN, MUTE, CHANNELUP, CHANNELDOWN,
    PLAY, PAUSE, STOP, REWIND, FASTFORWARD,
    DASH, LIST, GUIDE, ASTERISK,
    NUM_0, NUM_1, NUM_2, NUM_3, NUM_4, NUM_5, NUM_6, NUM_7, NUM_8, NUM_9;

    /** Name sent on the wire (digits are plain "0".."9"). */
    val wireName: String get() = if (name.startsWith("NUM_")) name.removePrefix("NUM_") else name

    companion object {
        fun digit(d: Int): TvButton = valueOf("NUM_$d")
    }
}

/** Formats messages for the pointer input socket (plain text, key:value lines). */
object PointerMessages {
    fun move(dx: Int, dy: Int, down: Boolean = false) =
        "type:move\ndx:$dx\ndy:$dy\ndown:${if (down) 1 else 0}\n\n"

    fun click() = "type:click\n\n"
    fun scroll(dx: Int, dy: Int) = "type:scroll\ndx:$dx\ndy:$dy\n\n"
    fun button(button: TvButton) = "type:button\nname:${button.wireName}\n\n"
}

/** Second WebSocket used for mouse movement and remote buttons. */
class PointerClient(private val http: OkHttpClient) {
    @Volatile
    private var socket: WebSocket? = null

    val isOpen: Boolean get() = socket != null

    fun open(socketPath: String, onClosed: () -> Unit) {
        close()
        // Path comes back as wss://ip:3001/resources/... on newer firmware.
        val request = Request.Builder().url(socketPath).build()
        socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket === socket) { socket = null; onClosed() }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket === socket) { socket = null; onClosed() }
            }
        })
    }

    fun close() {
        socket?.close(1000, null)
        socket = null
    }

    fun move(dx: Int, dy: Int) = send(PointerMessages.move(dx, dy))
    fun click() = send(PointerMessages.click())
    fun scroll(dx: Int, dy: Int) = send(PointerMessages.scroll(dx, dy))
    fun button(button: TvButton) = send(PointerMessages.button(button))

    private fun send(msg: String): Boolean = socket?.send(msg) ?: false
}
