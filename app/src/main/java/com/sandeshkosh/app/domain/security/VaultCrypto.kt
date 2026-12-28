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
 *
 * Wire format v2 (current):
 * [4-byte magic "SKV2"][4-byte int iterations][16-byte salt][12-byte GCM IV][AES-256-GCM ciphertext + 128-bit tag]
 *
 * Wire format v1 (legacy read-only compatibility):
 * [4-byte magic "SKV1"][16-byte salt][12-byte GCM IV][AES-256-GCM ciphertext + 128-bit tag]
 * (uses 120,000 PBKDF2 iterations)
 */
object VaultCrypto {
    private val MAGIC_V1 = byteArrayOf('S'.code.toByte(), 'K'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte())
    private val MAGIC_V2 = byteArrayOf('S'.code.toByte(), 'K'.code.toByte(), 'V'.code.toByte(), '2'.code.toByte())
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    const val LEGACY_V1_ITERATIONS = 120_000
    const val DEFAULT_ITERATIONS = 600_000
    private const val KEY_BITS = 256

    fun encrypt(
        plaintext: ByteArray,
        passphrase: String,
        iterations: Int = DEFAULT_ITERATIONS,
    ): ByteArray {
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }
        require(iterations >= LEGACY_V1_ITERATIONS) { "Iteration count too low" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also(random::nextBytes)
        val iv = ByteArray(IV_LEN).also(random::nextBytes)

        val secretKey = deriveKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)

        return ByteBuffer.allocate(MAGIC_V2.size + Int.SIZE_BYTES + SALT_LEN + IV_LEN + ciphertext.size)
            .put(MAGIC_V2)
            .putInt(iterations)
            .put(salt)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    internal fun encryptLegacyV1ForTest(plaintext: ByteArray, passphrase: String): ByteArray {
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also(random::nextBytes)
        val iv = ByteArray(IV_LEN).also(random::nextBytes)

        val secretKey = deriveKey(passphrase, salt, LEGACY_V1_ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)

        return ByteBuffer.allocate(MAGIC_V1.size + SALT_LEN + IV_LEN + ciphertext.size)
            .put(MAGIC_V1)
            .put(salt)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun decrypt(vaultBytes: ByteArray, passphrase: String): ByteArray {
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }
        require(vaultBytes.size > MAGIC_V1.size + SALT_LEN + IV_LEN + 16) { "Invalid .skvault payload" }

        val buffer = ByteBuffer.wrap(vaultBytes)
        val magic = ByteArray(4).also(buffer::get)

        val iterations: Int
        when {
            magic.contentEquals(MAGIC_V2) -> {
                require(buffer.remaining() > Int.SIZE_BYTES + SALT_LEN + IV_LEN + 16) { "Invalid .skvault v2 payload" }
                iterations = buffer.int
                require(iterations in 100_000..5_000_000) { "Invalid PBKDF2 iteration count: $iterations" }
            }
            magic.contentEquals(MAGIC_V1) -> {
                iterations = LEGACY_V1_ITERATIONS
            }
            else -> throw IllegalArgumentException("Unsupported .skvault header")
        }

        val salt = ByteArray(SALT_LEN).also(buffer::get)
        val iv = ByteArray(IV_LEN).also(buffer::get)
        val ciphertext = ByteArray(buffer.remaining()).also(buffer::get)

        val secretKey = deriveKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
