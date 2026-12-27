package com.sandeshkosh.app.domain.security

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class VaultCryptoTest {

    @Test
    fun `encrypts and decrypts skvault payload roundtrip with AES-256-GCM`() {
        val plaintext = """{"version":1,"threads":42,"messages":[{"id":1,"body":"OTP 123456"}]}"""
        val passphrase = "StrongIndianPassphrase!2026"

        val encrypted = VaultCrypto.encrypt(plaintext.toByteArray(Charsets.UTF_8), passphrase)
        val decrypted = VaultCrypto.decrypt(encrypted, passphrase).toString(Charsets.UTF_8)

        assertThat(decrypted).isEqualTo(plaintext)
        assertThat(encrypted.decodeToString()).doesNotContain("123456")
    }

    @Test
    fun `wrong passphrase fails authentication tag check`() {
        val encrypted = VaultCrypto.encrypt("secret sms data".toByteArray(), "correct-password")

        val result = runCatching {
            VaultCrypto.decrypt(encrypted, "wrong-password")
        }
        assertThat(result.isFailure).isTrue()
    }

    @Test
    fun `tampered ciphertext fails GCM verification`() {
        val encrypted = VaultCrypto.encrypt("secret sms data".toByteArray(), "pass1234")
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 0xFF).toByte()

        val result = runCatching {
            VaultCrypto.decrypt(encrypted, "pass1234")
        }
        assertThat(result.isFailure).isTrue()
    }
}
