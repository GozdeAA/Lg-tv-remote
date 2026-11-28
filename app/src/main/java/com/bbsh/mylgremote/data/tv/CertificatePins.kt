package com.bbsh.mylgremote.data.tv

import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap

/**
 * Trust-on-first-use pinning of the TV's self-signed certificate.
 *
 * The first time we pair with a TV, its certificate fingerprint is remembered ([lastSeen]) and,
 * once pairing succeeds, saved as the pin. From then on a connection presenting a different
 * certificate is refused, so another device on the network cannot impersonate the TV.
 */
object CertificatePins {
    const val CHANGED_MESSAGE = "TV certificate changed"

    private val pinned = ConcurrentHashMap<String, String>()
    private val lastSeen = ConcurrentHashMap<String, String>()

    fun setPin(ip: String, fingerprint: String?) {
        if (fingerprint.isNullOrBlank()) pinned.remove(ip) else pinned[ip] = fingerprint
    }

    fun clear() = pinned.clear()

    /** Fingerprint of the certificate the TV at [ip] presented most recently. */
    fun lastSeen(ip: String): String? = lastSeen[ip]

    fun check(ip: String, leaf: X509Certificate) {
        val actual = fingerprint(leaf.encoded)
        lastSeen[ip] = actual
        if (!decide(pinned[ip], actual)) throw CertificateException(CHANGED_MESSAGE)
    }

    /** No pin yet (first use) → accept; otherwise the fingerprints must match. */
    fun decide(expected: String?, actual: String): Boolean =
        expected == null || MessageDigest.isEqual(expected.toByteArray(), actual.toByteArray())

    /** Lowercase hex SHA-256 of the DER-encoded certificate. */
    fun fingerprint(der: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(der).joinToString("") { "%02x".format(it) }
}
