package com.bbsh.mylgremote

import com.bbsh.mylgremote.data.prefs.PrefixedSecretCipher
import com.bbsh.mylgremote.data.tv.CertificatePins
import com.bbsh.mylgremote.data.tv.LocalNetworkTls
import com.bbsh.mylgremote.data.tv.PointerMessages
import com.bbsh.mylgremote.data.tv.SsapManifest
import com.bbsh.mylgremote.data.tv.TvButton
import com.bbsh.mylgremote.data.tv.WakeOnLan
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolTest {
    @Test fun pointerMessages() {
        assertEquals("type:move\ndx:3\ndy:-2\ndown:0\n\n", PointerMessages.move(3, -2))
        assertEquals("type:click\n\n", PointerMessages.click())
        assertEquals("type:scroll\ndx:0\ndy:5\n\n", PointerMessages.scroll(0, 5))
        assertEquals("type:button\nname:HOME\n\n", PointerMessages.button(TvButton.HOME))
        assertEquals("type:button\nname:7\n\n", PointerMessages.button(TvButton.digit(7)))
    }

    @Test fun macParsing() {
        val expected = byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0x01, 0x02, 0x03)
        assertArrayEquals(expected, WakeOnLan.parseMac("AA:BB:CC:01:02:03"))
        assertArrayEquals(expected, WakeOnLan.parseMac("aa-bb-cc-01-02-03"))
        assertArrayEquals(expected, WakeOnLan.parseMac("aabbcc010203"))
        assertNull(WakeOnLan.parseMac("zz:bb:cc:01:02:03"))
        assertNull(WakeOnLan.parseMac("aa:bb"))
    }

    @Test fun magicPacket() {
        val mac = WakeOnLan.parseMac("01:23:45:67:89:ab")!!
        val p = WakeOnLan.magicPacket(mac)
        assertEquals(102, p.size)
        for (i in 0 until 6) assertEquals(0xFF.toByte(), p[i])
        for (r in 0 until 16) assertArrayEquals(mac, p.copyOfRange(6 + r * 6, 12 + r * 6))
    }

    @Test fun registerMessage() {
        val fresh = SsapManifest.registerMessage(null)
        assertEquals("register", fresh.getString("type"))
        assertEquals("PROMPT", fresh.getJSONObject("payload").getString("pairingType"))
        assertFalse(fresh.getJSONObject("payload").has("client-key"))
        val manifest = fresh.getJSONObject("payload").getJSONObject("manifest")
        assertTrue(manifest.getJSONArray("permissions").toString().contains("CONTROL_INPUT_TEXT"))

        assertTrue(manifest.has("signatures"))
        val unsigned = SsapManifest.registerMessage(null, signed = false)
            .getJSONObject("payload").getJSONObject("manifest")
        assertFalse(unsigned.has("signatures"))
        assertFalse(unsigned.has("signed"))
        assertTrue(unsigned.getJSONArray("permissions").toString().contains("CONTROL_MOUSE_AND_KEYBOARD"))

        val known = SsapManifest.registerMessage("abc123")
        assertEquals("abc123", known.getJSONObject("payload").getString("client-key"))
    }

    @Test fun selfSignedOnlyOnLocalNetwork() {
        assertTrue(LocalNetworkTls.isLocalNetworkAddress("192.168.1.50"))
        assertTrue(LocalNetworkTls.isLocalNetworkAddress("10.0.0.7"))
        assertTrue(LocalNetworkTls.isLocalNetworkAddress("172.20.1.1"))
        assertFalse(LocalNetworkTls.isLocalNetworkAddress("8.8.8.8"))
        assertFalse(LocalNetworkTls.isLocalNetworkAddress("example.com"))
        assertFalse(LocalNetworkTls.isLocalNetworkAddress("192.168.1.50.evil.com"))
        assertFalse(LocalNetworkTls.isLocalNetworkAddress(null))
    }

    @Test fun certificatePinDecision() {
        val fp = CertificatePins.fingerprint("tv-cert".toByteArray())
        assertEquals(64, fp.length)
        assertTrue(fp.all { it in '0'..'9' || it in 'a'..'f' })
        assertTrue(CertificatePins.decide(null, fp)) // first use
        assertTrue(CertificatePins.decide(fp, fp)) // same TV
        assertFalse(CertificatePins.decide(fp, CertificatePins.fingerprint("other".toByteArray())))
    }

    /** Test double: reversible transform instead of the Keystore, plain hex instead of android.util.Base64. */
    private class FakeCipher : PrefixedSecretCipher() {
        override fun seal(plain: ByteArray) = plain.reversedArray()
        override fun open(sealed: ByteArray) = sealed.reversedArray()
        override fun encode(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
        override fun decode(text: String) = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }

    @Test fun secretCipherPrefixAndMigration() {
        val c = FakeCipher()
        val stored = c.encrypt("client-key-123")
        assertTrue(stored.startsWith(PrefixedSecretCipher.PREFIX))
        assertFalse(stored.contains("client-key-123"))
        assertEquals("client-key-123", c.decrypt(stored))
        assertEquals("legacy-plain", c.decrypt("legacy-plain")) // written by an older version
        assertNull(c.decrypt(PrefixedSecretCipher.PREFIX + "zz")) // corrupt → null → re-pair
    }
}
