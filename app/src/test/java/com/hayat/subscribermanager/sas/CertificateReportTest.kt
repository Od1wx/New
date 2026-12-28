package com.hayat.subscribermanager.sas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import kotlin.concurrent.thread

class CertificateReportTest {

    @Test
    fun readsUntrustedCertificateWithoutSendingData() {
        val file = File(Files.createTempDirectory("tls").toFile(), "server.p12")
        val keytool = File(System.getProperty("java.home"), "bin/keytool").path
        val made = ProcessBuilder(
            keytool, "-genkeypair", "-keystore", file.path, "-storetype", "PKCS12", "-storepass", "secret1",
            "-alias", "s", "-keyalg", "RSA", "-keysize", "2048", "-dname", "CN=test.local", "-validity", "1"
        ).inheritIO().start()
        assertEquals(0, made.waitFor())
        val keys = KeyStore.getInstance("PKCS12")
        file.inputStream().use { keys.load(it, "secret1".toCharArray()) }
        val managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        managers.init(keys, "secret1".toCharArray())
        val context = SSLContext.getInstance("TLS")
        context.init(managers.keyManagers, null, null)

        val server = context.serverSocketFactory.createServerSocket(0) as SSLServerSocket
        var received = -1
        val worker = thread { runCatching { server.accept().use { received = it.getInputStream().read() } } }

        val chain = readServerCertificates("localhost", server.localPort)
        worker.join(10000)
        server.close()

        assertEquals(-1, received)
        val report = describeCertificates(chain)
        assertTrue(report.contains("CN=test.local"))
        assertTrue(report.contains("BEGIN CERTIFICATE"))
    }
}
