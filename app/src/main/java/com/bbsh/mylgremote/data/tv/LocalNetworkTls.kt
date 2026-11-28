package com.bbsh.mylgremote.data.tv

import android.annotation.SuppressLint
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.net.Socket
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager

/**
 * webOS TVs serve a self-signed certificate on port 3001.
 *
 * Self-signed certificates are accepted **only** for hosts that are literal private-network
 * IP addresses (192.168.x.x, 10.x.x.x, 172.16–31.x.x, link-local), and only if they match the
 * fingerprint pinned on first pairing (see [CertificatePins]). Every other host goes through the
 * platform's normal certificate and hostname checks.
 */
object LocalNetworkTls {

    /** True if [host] is a literal IPv4/IPv6 address on a private or link-local network. */
    fun isLocalNetworkAddress(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val isIpv4Literal = host.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$"""))
        val isIpv6Literal = host.contains(':')
        if (!isIpv4Literal && !isIpv6Literal) return false // never resolve host names here
        val addr = runCatching { InetAddress.getByName(host) }.getOrNull() ?: return false
        return addr.isSiteLocalAddress || addr.isLinkLocalAddress
    }

    private val systemTrust: X509TrustManager by lazy {
        val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        tmf.init(null as KeyStore?)
        tmf.trustManagers.filterIsInstance<X509TrustManager>().first()
    }

    @SuppressLint("CustomX509TrustManager")
    private val localNetworkTrust = object : X509ExtendedTrustManager() {
        override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String, socket: Socket?) {
            checkLocalOrSystem(chain, authType, socket?.inetAddress?.hostAddress)
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String, engine: SSLEngine?) {
            checkLocalOrSystem(chain, authType, engine?.peerHost)
        }

        // Without connection info we cannot tell where we are connecting: use normal validation.
        override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) =
            systemTrust.checkServerTrusted(chain, authType)

        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String, socket: Socket?) =
            systemTrust.checkClientTrusted(chain, authType)

        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String, engine: SSLEngine?) =
            systemTrust.checkClientTrusted(chain, authType)

        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) =
            systemTrust.checkClientTrusted(chain, authType)

        override fun getAcceptedIssuers(): Array<X509Certificate> = systemTrust.acceptedIssuers

        /** LAN TV: self-signed, checked against the pinned fingerprint. Anything else: normal validation. */
        private fun checkLocalOrSystem(chain: Array<out X509Certificate>, authType: String, host: String?) {
            if (host != null && isLocalNetworkAddress(host) && chain.isNotEmpty()) {
                CertificatePins.check(host, chain[0])
            } else {
                systemTrust.checkServerTrusted(chain, authType)
            }
        }
    }

    /** The TV's certificate is issued for its model name, not its IP: skip the name check only on the LAN. */
    private val hostnameVerifier = HostnameVerifier { host, session ->
        isLocalNetworkAddress(host) || HttpsURLConnection.getDefaultHostnameVerifier().verify(host, session)
    }

    fun client(): OkHttpClient {
        val ssl = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf<TrustManager>(localNetworkTrust), SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(ssl.socketFactory, localNetworkTrust)
            .hostnameVerifier(hostnameVerifier)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }
}
