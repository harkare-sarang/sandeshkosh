package com.sandeshkosh.app.domain.security

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure JVM AES-256-GCM + PBKDF2WithHmacSHA256 vault cipher for `.skvault` encrypted backups.
 * Wire format: [4-byte magic "SKV1"][16-byte salt][12-byte GCM IV][AES-256-GCM ciphertext + 128-bit tag]
 */
object VaultCrypto {
    private val MAGIC = byteArrayOf('S'.code.toByte(), 'K'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte())
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_BITS = 256

    fun encrypt(plaintext: ByteArray, passphrase: String): ByteArray {
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also(random::nextBytes)
        val iv = ByteArray(IV_LEN).also(random::nextBytes)

        val secretKey = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)

        return ByteBuffer.allocate(MAGIC.size + SALT_LEN + IV_LEN + ciphertext.size)
            .put(MAGIC)
            .put(salt)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun decrypt(vaultBytes: ByteArray, passphrase: String): ByteArray {
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }
        require(vaultBytes.size > MAGIC.size + SALT_LEN + IV_LEN + 16) { "Invalid .skvault payload" }

        val buffer = ByteBuffer.wrap(vaultBytes)
        val magic = ByteArray(MAGIC.size).also(buffer::get)
        require(magic.contentEquals(MAGIC)) { "Unsupported .skvault header" }

        val salt = ByteArray(SALT_LEN).also(buffer::get)
        val iv = ByteArray(IV_LEN).also(buffer::get)
        val ciphertext = ByteArray(buffer.remaining()).also(buffer::get)

        val secretKey = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
