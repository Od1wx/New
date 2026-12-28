package com.hayat.subscribermanager.sas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLServerSocket
import kotlin.concurrent.thread

class PinnedCertificateTest {

    /** سيرفر محلي بشهادة موقّعة ذاتياً اسمها sasradius مثل سيرفر حياة. */
    private fun withServer(block: (url: String, fingerprint: String) -> Unit) {
        val file = File(Files.createTempDirectory("pin").toFile(), "server.p12")
        val keytool = File(System.getProperty("java.home"), "bin/keytool").path
        val made = ProcessBuilder(
            keytool, "-genkeypair", "-keystore", file.path, "-storetype", "PKCS12", "-storepass", "secret1",
            "-alias", "s", "-keyalg", "RSA", "-keysize", "2048", "-dname", "CN=sasradius", "-validity", "1"
        ).inheritIO().start()
        assertEquals(0, made.waitFor())
        val keys = KeyStore.getInstance("PKCS12")
        file.inputStream().use { keys.load(it, "secret1".toCharArray()) }
        val managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        managers.init(keys, "secret1".toCharArray())
        val context = SSLContext.getInstance("TLS")
        context.init(managers.keyManagers, null, null)

        val server = context.serverSocketFactory.createServerSocket(0) as SSLServerSocket
        thread(isDaemon = true) {
            runCatching {
                server.accept().use { socket ->
                    val reader = socket.getInputStream().bufferedReader()
                    while (!reader.readLine().isNullOrEmpty()) Unit
                    socket.getOutputStream().apply {
                        write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\n{}".toByteArray())
                        flush()
                    }
                }
            }
        }
        try {
            block("https://localhost:${server.localPort}/", sha256Hex(keys.getCertificate("s")))
        } finally {
            server.close()
        }
    }

    @Test
    fun acceptsThePinnedCertificate() = withServer { url, fingerprint ->
        val reply = HttpTransport(url, fingerprint).send("GET", "user", null, null)
        assertEquals(200, reply.code)
        assertEquals("{}", reply.body)
    }

    @Test
    fun rejectsAnyOtherCertificate() = withServer { url, _ ->
        assertThrows(SSLException::class.java) {
            HttpTransport(url, "00".repeat(32)).send("GET", "user", null, null)
        }
    }

    @Test
    fun rejectsUntrustedCertificateWhenNothingIsPinned() = withServer { url, _ ->
        assertThrows(SSLException::class.java) {
            HttpTransport(url).send("GET", "user", null, null)
        }
    }
}
