package com.bbsh.mylgremote.data.tv

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.MulticastSocket
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

data class DiscoveredTv(val ip: String, val name: String)

/** Finds webOS TVs on the LAN with an SSDP M-SEARCH. */
class TvDiscovery(private val context: Context) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .build()

    fun scan(durationMs: Long = 4_000): Flow<DiscoveredTv> = flow {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val lock = wifi.createMulticastLock("lg-remote-ssdp").apply { setReferenceCounted(false); acquire() }
        val seen = mutableSetOf<String>()
        try {
            MulticastSocket(null).use { socket ->
                socket.reuseAddress = true
                socket.soTimeout = 500
                socket.bind(null)
                val group = InetAddress.getByName(SSDP_HOST)
                val data = SEARCH.toByteArray()
                repeat(2) { socket.send(DatagramPacket(data, data.size, group, SSDP_PORT)) }

                val buf = ByteArray(2048)
                val end = System.currentTimeMillis() + durationMs
                while (System.currentTimeMillis() < end) {
                    val packet = DatagramPacket(buf, buf.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    val text = String(packet.data, 0, packet.length)
                    if (!text.contains("webos-second-screen", ignoreCase = true)) continue
                    val ip = packet.address.hostAddress ?: continue
                    if (!seen.add(ip)) continue
                    val location = header(text, "LOCATION")
                    val name = location?.let { friendlyName(it) } ?: "LG TV"
                    emit(DiscoveredTv(ip, name))
                }
            }
        } finally {
            lock.release()
        }
    }.flowOn(Dispatchers.IO)

    private fun header(response: String, name: String): String? =
        response.lineSequence()
            .firstOrNull { it.startsWith("$name:", ignoreCase = true) }
            ?.substringAfter(':')?.trim()

    private fun friendlyName(location: String): String? = runCatching {
        http.newCall(Request.Builder().url(location).build()).execute().use { resp ->
            val body = resp.body.string()
            Regex("<friendlyName>(.*?)</friendlyName>").find(body)?.groupValues?.get(1)
        }
    }.getOrNull()

    private companion object {
        const val SSDP_HOST = "239.255.255.250"
        const val SSDP_PORT = 1900
        const val SEARCH = "M-SEARCH * HTTP/1.1\r\n" +
            "HOST: 239.255.255.250:1900\r\n" +
            "MAN: \"ssdp:discover\"\r\n" +
            "MX: 2\r\n" +
            "ST: urn:lge-com:service:webos-second-screen:1\r\n\r\n"
    }
}
