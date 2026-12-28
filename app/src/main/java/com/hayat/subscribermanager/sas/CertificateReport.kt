@file:OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)

package com.hayat.subscribermanager.sas

import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager
import kotlin.io.encoding.Base64

/**
 * يقرأ شهادة السيرفر حتى نعرف ليش الموبايل يرفضها.
 * المصافحة تنرفض دائماً، فما ينرسل أي شيء (لا يوزر ولا باسورد).
 */
fun readServerCertificates(host: String, port: Int = 443): List<X509Certificate> {
    var seen: List<X509Certificate> = emptyList()
    val recorder = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
            throw CertificateException()
        }

        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
            seen = chain.toList()
            throw CertificateException("read only")
        }

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
    val context = SSLContext.getInstance("TLS").apply { init(null, arrayOf(recorder), null) }
    Socket().use { plain ->
        plain.connect(InetSocketAddress(host, port), 15000)
        plain.soTimeout = 15000
        val socket = context.socketFactory.createSocket(plain, host, port, true) as SSLSocket
        runCatching { socket.startHandshake() }
    }
    return seen
}

fun describeCertificates(chain: List<X509Certificate>): String {
    if (chain.isEmpty()) return "ما استلمنا شهادة من السيرفر"
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return buildString {
        appendLine("certificates: ${chain.size}")
        chain.forEachIndexed { index, cert ->
            appendLine("== ${index + 1}")
            appendLine("subject: ${cert.subjectX500Principal.name}")
            appendLine("issuer: ${cert.issuerX500Principal.name}")
            appendLine("valid: ${date.format(cert.notBefore)} to ${date.format(cert.notAfter)}")
            issuerUrls(cert).forEach { appendLine("issuer url: $it") }
            val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
            appendLine("sha256: " + digest.joinToString("") { "%02x".format(it) })
            appendLine("-----BEGIN CERTIFICATE-----")
            Base64.encode(cert.encoded).chunked(64).forEach { appendLine(it) }
            appendLine("-----END CERTIFICATE-----")
        }
    }
}

/** روابط شهادة الجهة المُصدرة (Authority Information Access). */
private fun issuerUrls(cert: X509Certificate): List<String> {
    val bytes = cert.getExtensionValue("1.3.6.1.5.5.7.1.1") ?: return emptyList()
    return (0 until bytes.size - 1).mapNotNull { i ->
        val length = bytes[i + 1].toInt()
        if (bytes[i] != 0x86.toByte() || length <= 0 || i + 2 + length > bytes.size) null
        else String(bytes, i + 2, length, Charsets.US_ASCII).takeIf { it.startsWith("http") }
    }
}
