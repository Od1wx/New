package com.hayat.subscribermanager.sas

import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.Certificate
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

fun sha256Hex(cert: Certificate): String =
    MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02x".format(it) }

/**
 * يثق بشهادة واحدة محددة ببصمتها (سيرفر حياة شهادته موقّعة ذاتياً).
 * أي شهادة غيرها تمر بفحص النظام العادي.
 */
class PinnedCertificate(private val sha256: String) {
    private val system: X509TrustManager =
        TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(null as KeyStore?) }
            .trustManagers.filterIsInstance<X509TrustManager>().first()

    private val trust = object : X509TrustManager {
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
            val leaf = chain.firstOrNull()
            if (leaf != null && sha256Hex(leaf) == sha256) return
            system.checkServerTrusted(chain, authType)
        }

        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
            system.checkClientTrusted(chain, authType)
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = system.acceptedIssuers
    }

    private val factory =
        SSLContext.getInstance("TLS").apply { init(null, arrayOf(trust), null) }.socketFactory

    fun protect(connection: HttpsURLConnection) {
        val standard = HttpsURLConnection.getDefaultHostnameVerifier()
        connection.sslSocketFactory = factory
        // اسم الشهادة sasradius وليس اسم الموقع، فنقبلها فقط إذا طابقت البصمة
        connection.hostnameVerifier = HostnameVerifier { host, session ->
            standard.verify(host, session) ||
                runCatching { sha256Hex(session.peerCertificates[0]) == sha256 }.getOrDefault(false)
        }
    }
}
