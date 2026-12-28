package com.hayat.subscribermanager.sas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SasTest {

    private fun fake(sessions: String, service: String = """{"data":{"expiration":"2027-01-15 12:00:00"}}""") =
        SasClient(SasTransport { _, route, _, _ ->
            HttpReply(
                200, when (route) {
                    "auth/login" -> """{"status":200,"token":"SECRET-TOKEN"}"""
                    "user" -> """{"data":{"firstname":"Ali","lastname":"Hasan","phone":"07700000000"}}"""
                    "service" -> service
                    else -> sessions
                }
            )
        })

    @Test
    fun encryptionMatchesOpenSsl() {
        val salt = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        assertEquals(
            "U2FsdGVkX18BAgMEBQYHCKTtCgdecw60i03WUSpR4r/F43Gxs8fTF7H/FPPvw+n2",
            SasCrypto.encrypt("""{"username":"ali"}""", salt)
        )
    }

    @Test
    fun readsNameExpiryAndOpenSession() {
        val status = fake("""{"data":[{"acctstoptime":null}]}""").fetchStatus("u", "p")
        assertEquals("Ali Hasan", status.fullName)
        assertEquals("2027-01-15 12:00:00", status.expiration)
        assertEquals(true, status.isOnline)
    }

    @Test
    fun closedSessionsMeanOffline() {
        val status = fake("""{"data":[{"acctstoptime":"2026-12-28 01:00:00"}]}""").fetchStatus("u", "p")
        assertEquals(false, status.isOnline)
    }

    @Test
    fun unknownSessionShapeIsNotReportedAsOffline() {
        assertNull(fake("""{"message":"nope"}""").fetchStatus("u", "p").isOnline)
    }

    @Test(expected = SasException::class)
    fun failedLoginThrows() {
        SasClient(SasTransport { _, _, _, _ -> HttpReply(401, """{"message":"bad"}""") }).fetchStatus("u", "p")
    }

    @Test
    fun diagnosisHidesTokenAndPersonalData() {
        val report = fake("""{"data":[]}""").diagnose("u", "p")
        assertFalse(report.contains("SECRET-TOKEN"))
        assertFalse(report.contains("07700000000"))
        assertFalse(report.contains("Ali"))
        assertTrue(report.contains("2027-01-15"))
    }

    @Test
    fun dateOnlyExpiryLastsUntilEndOfDay() {
        assertEquals(parseExpiry("2027-01-02 00:00:00"), parseExpiry("2027-01-01"))
        assertNull(parseExpiry("soon"))
    }
}
