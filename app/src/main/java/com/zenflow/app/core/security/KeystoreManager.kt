package com.zenflow.app.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

class DatabaseKeyException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

/**
 * Manages an AES-256-GCM master key in AndroidKeyStore to wrap and unwrap
 * the SQLCipher database passphrase without storing raw secrets on disk.
 */
@Singleton
class KeystoreManager @Inject constructor() {

    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    fun generateRandomPassphraseBytes(): ByteArray {
        val bytes = ByteArray(PASSPHRASE_BYTE_LENGTH)
        SecureRandom().nextBytes(bytes)
        return bytes
    }

    fun encryptPassphrase(rawPassphrase: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(rawPassphrase)
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    /**
     * Unwraps a passphrase with the existing Keystore key. Never creates a replacement key:
     * a new key cannot read data that was wrapped by the previous one.
     */
    fun decryptPassphrase(encodedPayload: String): ByteArray {
        val key = existingMasterKey()
            ?: throw DatabaseKeyException("The database key in Android Keystore is missing.")
        val combined = try {
            Base64.decode(encodedPayload, Base64.NO_WRAP)
        } catch (error: IllegalArgumentException) {
            throw DatabaseKeyException("The stored database passphrase is corrupt.", error)
        }
        if (combined.size < 2) {
            throw DatabaseKeyException("The stored database passphrase is corrupt.")
        }
        val ivLength = combined[0].toInt() and 0xFF
        if (ivLength == 0 || combined.size <= 1 + ivLength) {
            throw DatabaseKeyException("The stored database passphrase is corrupt.")
        }
        val iv = combined.copyOfRange(1, 1 + ivLength)
        val ciphertext = combined.copyOfRange(1 + ivLength, combined.size)
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            return cipher.doFinal(ciphertext)
        } catch (error: Exception) {
            throw DatabaseKeyException("The database passphrase could not be unwrapped.", error)
        }
    }

    fun discardMasterKey() {
        try {
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        } catch (error: Exception) {
            throw DatabaseKeyException("The unusable database key could not be removed.", error)
        }
    }

    private fun existingMasterKey(): SecretKey? {
        return try {
            (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        } catch (error: Exception) {
            throw DatabaseKeyException("The database key in Android Keystore is unavailable.", error)
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        try {
            val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
            if (existing != null) return existing.secretKey
        } catch (error: Exception) {
            runCatching { keyStore.deleteEntry(KEY_ALIAS) }
        }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "zenflow_db_master_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val PASSPHRASE_BYTE_LENGTH = 32
    }
}
