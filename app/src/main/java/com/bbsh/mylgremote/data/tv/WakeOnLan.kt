package com.bbsh.mylgremote.data.tv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object WakeOnLan {

    /** Parses "AA:BB:CC:DD:EE:FF" / "aa-bb-..." / "aabbcc..." into 6 bytes, or null. */
    fun parseMac(mac: String): ByteArray? {
        val hex = mac.replace(":", "").replace("-", "").replace(".", "").trim()
        if (hex.length != 12 || !hex.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        return ByteArray(6) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }

    /** 6 × 0xFF followed by the MAC repeated 16 times. */
    fun magicPacket(mac: ByteArray): ByteArray {
        require(mac.size == 6)
        val packet = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) packet[i] = 0xFF.toByte()
        for (r in 0 until 16) mac.copyInto(packet, 6 + r * 6)
        return packet
    }

    suspend fun send(mac: String, ip: String?) = withContext(Dispatchers.IO) {
        val bytes = parseMac(mac) ?: throw IllegalArgumentException("Invalid MAC address")
        val packet = magicPacket(bytes)
        val targets = buildList {
            add("255.255.255.255")
            // Subnet broadcast (assumes /24, the usual home network).
            ip?.substringBeforeLast('.', "")?.takeIf { it.isNotEmpty() }?.let { add("$it.255") }
        }
        DatagramSocket().use { socket ->
            socket.broadcast = true
            repeat(3) {
                for (t in targets) for (port in intArrayOf(9, 7)) {
                    socket.send(DatagramPacket(packet, packet.size, InetAddress.getByName(t), port))
                }
            }
        }
    }
}
