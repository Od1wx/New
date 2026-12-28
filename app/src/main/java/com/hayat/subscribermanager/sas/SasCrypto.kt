@file:OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)

package com.hayat.subscribermanager.sas

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64

/** تغليف الطلبات بنفس صيغة CryptoJS التي تستعملها واجهة SAS4. */
object SasCrypto {
    // مفتاح SAS4 الافتراضي (منشور في مكتبات الربط الخاصة به)
    private const val PASSPHRASE = "abcdefghijuklmno0123456789012345"

    fun encrypt(plain: String, salt: ByteArray = randomSalt()): String {
        val keyIv = deriveKeyIv(PASSPHRASE.toByteArray(), salt)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyIv, 0, 32, "AES"), IvParameterSpec(keyIv, 32, 16))
        return Base64.encode("Salted__".toByteArray() + salt + cipher.doFinal(plain.toByteArray()))
    }

    private fun randomSalt() = ByteArray(8).also { SecureRandom().nextBytes(it) }

    private fun deriveKeyIv(pass: ByteArray, salt: ByteArray): ByteArray {
        val md5 = MessageDigest.getInstance("MD5")
        var block = ByteArray(0)
        var out = ByteArray(0)
        while (out.size < 48) {
            block = md5.digest(block + pass + salt)
            out += block
        }
        return out
    }
}
