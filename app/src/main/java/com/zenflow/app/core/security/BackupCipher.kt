package com.zenflow.app.core.security

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCipher {
    private val header = "ZENFLOW1".toByteArray()
    private val random = SecureRandom()

    private fun cipher(mode: Int, password: String, salt: ByteArray, nonce: ByteArray): Cipher {
        val spec = PBEKeySpec(password.toCharArray(), salt, 600_000, 256)
        val key = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally { spec.clearPassword() }
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            key.fill(0)
            updateAAD(header)
        }
    }

    fun seal(json: String, password: String): ByteArray {
        require(password.length >= 12)
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        return header + salt + nonce + cipher(Cipher.ENCRYPT_MODE, password, salt, nonce).doFinal(json.toByteArray())
    }

    fun open(bytes: ByteArray, password: String): String {
        require(bytes.size > 52 && bytes.copyOfRange(0, 8).contentEquals(header))
        return cipher(Cipher.DECRYPT_MODE, password, bytes.copyOfRange(8, 24), bytes.copyOfRange(24, 36))
            .doFinal(bytes, 36, bytes.size - 36).decodeToString(throwOnInvalidSequence = true)
    }
}
