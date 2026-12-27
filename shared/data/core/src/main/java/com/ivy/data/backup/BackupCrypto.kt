package com.ivy.data.backup

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypts and decrypts local Trackspend backup payloads using
 * PBKDF2WithHmacSHA256 key derivation and AES-256-GCM authenticated encryption.
 */
@Suppress("MagicNumber")
object BackupCrypto {
    private val MAGIC_HEADER = byteArrayOf(
        'T'.code.toByte(),
        'S'.code.toByte(),
        'B'.code.toByte(),
        'A'.code.toByte(),
        'K'.code.toByte(),
        '1'.code.toByte(),
        0x00,
        0x01,
    )
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val PBKDF2_ITERATIONS = 120_000

    fun isEncryptedBackup(bytes: ByteArray): Boolean {
        if (bytes.size < MAGIC_HEADER.size) return false
        for (i in MAGIC_HEADER.indices) {
            if (bytes[i] != MAGIC_HEADER[i]) return false
        }
        return true
    }

    fun encrypt(plainBytes: ByteArray, password: String): ByteArray {
        require(password.isNotEmpty()) { "Backup password must not be empty" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainBytes)

        return ByteArray(MAGIC_HEADER.size + SALT_BYTES + IV_BYTES + ciphertext.size).apply {
            var offset = 0
            System.arraycopy(MAGIC_HEADER, 0, this, offset, MAGIC_HEADER.size)
            offset += MAGIC_HEADER.size
            System.arraycopy(salt, 0, this, offset, SALT_BYTES)
            offset += SALT_BYTES
            System.arraycopy(iv, 0, this, offset, IV_BYTES)
            offset += IV_BYTES
            System.arraycopy(ciphertext, 0, this, offset, ciphertext.size)
        }
    }

    fun decrypt(encryptedBytes: ByteArray, password: String): ByteArray {
        require(isEncryptedBackup(encryptedBytes)) { "Invalid encrypted backup header" }
        val minLength = MAGIC_HEADER.size + SALT_BYTES + IV_BYTES + (TAG_BITS / 8)
        require(encryptedBytes.size >= minLength) { "Corrupted encrypted backup" }

        var offset = MAGIC_HEADER.size
        val salt = encryptedBytes.copyOfRange(offset, offset + SALT_BYTES)
        offset += SALT_BYTES
        val iv = encryptedBytes.copyOfRange(offset, offset + IV_BYTES)
        offset += IV_BYTES
        val ciphertext = encryptedBytes.copyOfRange(offset, encryptedBytes.size)

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
