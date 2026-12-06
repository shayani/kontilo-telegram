package com.kontilo.telegram.security

import org.junit.Assert.*
import org.junit.Test

class TokenStorageTest {

    class InMemoryTokenStorage : TokenStorage {
        private var storedToken: String? = null
        private var storedSecret: String? = null

        override fun getToken(): String? = storedToken

        override fun saveToken(token: String?) {
            val trimmed = token?.trim()
            if (trimmed.isNullOrBlank()) {
                clearToken()
            } else {
                storedToken = trimmed
            }
        }

        override fun clearToken() {
            storedToken = null
        }

        override fun isTokenConfigured(): Boolean = !storedToken.isNullOrBlank()

        override fun getWebhookSecret(): String? = storedSecret

        override fun saveWebhookSecret(secret: String?) {
            val trimmed = secret?.trim()
            storedSecret = if (trimmed.isNullOrBlank()) null else trimmed
        }

        override fun isWebhookSecretConfigured(): Boolean = !storedSecret.isNullOrBlank()
    }

    @Test
    fun `token storage saves and retrieves trimmed token`() {
        val storage = InMemoryTokenStorage()
        assertFalse(storage.isTokenConfigured())
        assertNull(storage.getToken())

        storage.saveToken("  123456:ABC-DEF1234ghIkl-zyx57W2v1u123ew11  ")
        assertTrue(storage.isTokenConfigured())
        assertEquals("123456:ABC-DEF1234ghIkl-zyx57W2v1u123ew11", storage.getToken())
    }

    @Test
    fun `saving blank or null clears token`() {
        val storage = InMemoryTokenStorage()
        storage.saveToken("valid_token")
        assertTrue(storage.isTokenConfigured())

        storage.saveToken("   ")
        assertFalse(storage.isTokenConfigured())
        assertNull(storage.getToken())

        storage.saveToken("valid_token_2")
        assertTrue(storage.isTokenConfigured())

        storage.saveToken(null)
        assertFalse(storage.isTokenConfigured())
        assertNull(storage.getToken())
    }

    @Test
    fun `clearToken removes stored token`() {
        val storage = InMemoryTokenStorage()
        storage.saveToken("token_to_clear")
        assertTrue(storage.isTokenConfigured())

        storage.clearToken()
        assertFalse(storage.isTokenConfigured())
        assertNull(storage.getToken())
    }

    @Test
    fun `AES-GCM transformation roundtrips encrypted token securely without plaintext leak`() {
        val keyGen = javax.crypto.KeyGenerator.getInstance("AES")
        keyGen.init(256)
        val key = keyGen.generateKey()

        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val plainText = "123456:ABC-DEF1234ghIkl-zyx57W2v1u123ew11"
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

        assertFalse(String(cipherText, Charsets.ISO_8859_1).contains(plainText))

        val decryptCipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        decryptCipher.init(javax.crypto.Cipher.DECRYPT_MODE, key, javax.crypto.spec.GCMParameterSpec(128, iv))
        val decrypted = String(decryptCipher.doFinal(cipherText), Charsets.UTF_8)

        assertEquals(plainText, decrypted)
    }
}
