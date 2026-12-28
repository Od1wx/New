package com.hayat.subscribermanager.sas

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

data class SasStatus(
    val fullName: String?,
    val expiration: String?,
    /** null يعني ما قدرنا نعرف */
    val isOnline: Boolean?
)

data class HttpReply(val code: Int, val body: String) {
    fun json(): JSONObject? = runCatching { JSONObject(body) }.getOrNull()
}

class SasException(message: String) : Exception(message)

fun interface SasTransport {
    fun send(method: String, route: String, payload: JSONObject?, token: String?): HttpReply
}

/** يدخل لبوابة المشترك بيوزره وباسورده ويقرأ حالته. */
class SasClient(private val transport: SasTransport = HttpTransport(DEFAULT_BASE_URL, HAYAT_CERT_SHA256)) {

    fun fetchStatus(username: String, password: String): SasStatus {
        val token = tokenFrom(login(username, password))
        val user = read("GET", "user", null, token)
        val service = read("GET", "service", null, token)
        val sessions = read("POST", "index/session", sessionQuery(), token)

        val expiration = findString(service, "expiration") ?: findString(user, "expiration")
        val name = listOfNotNull(findString(user, "firstname"), findString(user, "lastname"))
            .joinToString(" ").ifBlank { null }
        val online = parseOnline(sessions)

        if (expiration == null && online == null) {
            throw SasException("دخل للحساب لكن ما فهم الرد. شغّل «تشخيص الاتصال»")
        }
        return SasStatus(name, expiration, online)
    }

    /** تقرير بشكل ردود السيرفر، بدون الباسورد والتوكن والمعلومات الشخصية. */
    fun diagnose(username: String, password: String): String {
        val out = StringBuilder()
        fun report(title: String, reply: HttpReply) {
            out.appendLine("== $title  HTTP ${reply.code}")
            val json = reply.json()
            if (json == null) out.appendLine("(ليس JSON) " + reply.body.take(120))
            else describe(json, "", out)
        }
        val login = login(username, password)
        report("POST auth/login", login)
        val token = tokenFrom(login)
        report("GET user", transport.send("GET", "user", null, token))
        report("GET service", transport.send("GET", "service", null, token))
        report("POST index/session", transport.send("POST", "index/session", sessionQuery(), token))
        return out.toString()
    }

    private fun login(username: String, password: String): HttpReply = transport.send(
        "POST",
        "auth/login",
        JSONObject().put("username", username).put("password", password).put("language", "en"),
        null
    )

    private fun tokenFrom(reply: HttpReply): String {
        val json = reply.json()
        return findString(json, "token") ?: throw SasException(
            "فشل الدخول (HTTP ${reply.code}) " + (findString(json, "message") ?: "")
        )
    }

    private fun read(method: String, route: String, payload: JSONObject?, token: String): JSONObject? {
        val reply = transport.send(method, route, payload, token)
        return if (reply.code in 200..299) reply.json() else null
    }

    private fun sessionQuery() = JSONObject()
        .put("page", 1)
        .put("count", 10)
        .put("sortBy", "acctstarttime")
        .put("direction", "desc")
        .put("search", "")

    private fun parseOnline(sessions: JSONObject?): Boolean? {
        val rows = sessions?.optJSONArray("data") ?: return null
        if (rows.length() == 0) return false
        var understood = false
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            if (!row.has("acctstoptime")) continue
            understood = true
            if (row.isNull("acctstoptime") || row.optString("acctstoptime").isBlank()) return true
        }
        return if (understood) false else null
    }

    private fun findString(node: Any?, key: String): String? = when (node) {
        is JSONObject -> (node.opt(key) as? String)?.takeIf { it.isNotBlank() }
            ?: node.keys().asSequence().firstNotNullOfOrNull { findString(node.opt(it), key) }
        is JSONArray -> (0 until node.length()).firstNotNullOfOrNull { findString(node.opt(it), key) }
        else -> null
    }

    private fun describe(node: Any?, path: String, out: StringBuilder) {
        when (node) {
            is JSONObject -> node.keys().forEach {
                describe(node.opt(it), if (path.isEmpty()) it else "$path.$it", out)
            }
            is JSONArray -> {
                out.appendLine("$path: list(${node.length()})")
                if (node.length() > 0) describe(node.opt(0), "$path[0]", out)
            }
            else -> {
                val key = path.substringAfterLast('.').lowercase()
                val safe = SAFE_KEYS.any { it in key }
                val kind = when (node) {
                    is String -> "text"
                    is Number -> "number"
                    is Boolean -> "bool"
                    else -> "null"
                }
                out.appendLine("$path: " + if (safe) node.toString() else "<$kind>")
            }
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://ftth.hayat-isp.net/user/api/index.php/api/"
        /** بصمة شهادة سيرفر حياة (CN=sasradius، تنتهي 2031). إذا تغيرت لازم تتحدث هنا. */
        const val HAYAT_CERT_SHA256 = "a8117cf21ad735d7444efbfe19d0c99870718c64565751e0966192e77ccdc73c"
        private val SAFE_KEYS = listOf("expir", "status", "online", "acctstarttime", "acctstoptime", "message")
    }
}

class HttpTransport(private val baseUrl: String, pinnedSha256: String? = null) : SasTransport {
    private val pinned = pinnedSha256?.let { PinnedCertificate(it) }

    override fun send(method: String, route: String, payload: JSONObject?, token: String?): HttpReply {
        val connection = URL(baseUrl + route).openConnection() as HttpURLConnection
        try {
            if (connection is HttpsURLConnection) pinned?.protect(connection)
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/json")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (payload != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                val body = JSONObject().put("payload", SasCrypto.encrypt(payload.toString()))
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = connection.responseCode
            val stream = if (code >= 400) connection.errorStream else connection.inputStream
            return HttpReply(code, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } finally {
            connection.disconnect()
        }
    }
}
