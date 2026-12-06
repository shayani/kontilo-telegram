package com.kontilo.telegram.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.core.content.edit
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface TokenStorage {
    fun getToken(): String?
    fun saveToken(token: String?)
    fun clearToken()
    fun isTokenConfigured(): Boolean

    /** Segredo HMAC do webhook do Hermes (independente do token do Telegram). */
    fun getWebhookSecret(): String?
    fun saveWebhookSecret(secret: String?)
    fun isWebhookSecretConfigured(): Boolean
}

class KeystoreTokenStorage(private val context: Context) : TokenStorage {

    companion object {
        private const val TAG = "KeystoreTokenStorage"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "kontilo_telegram_bot_token_v1"
        private const val PREFS_NAME = "kontilo_secure_prefs"
        private const val PREF_ENCRYPTED_TOKEN = "enc_token"
        private const val PREF_IV = "enc_iv"
        private const val PREF_ENCRYPTED_WEBHOOK = "enc_webhook_secret"
        private const val PREF_WEBHOOK_IV = "enc_webhook_iv"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH = 128
    }

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = runCatching { keyStore.getKey(KEY_ALIAS, null) as? SecretKey }.getOrNull()
        if (existing != null) return existing
        runCatching { keyStore.deleteEntry(KEY_ALIAS) }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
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

    @Synchronized
    override fun getToken(): String? {
        val encryptedBase64 = prefs.getString(PREF_ENCRYPTED_TOKEN, null) ?: return null
        val ivBase64 = prefs.getString(PREF_IV, null) ?: return null

        return try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val iv = Base64.getDecoder().decode(ivBase64)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH, iv))
            val ciphertext = Base64.getDecoder().decode(encryptedBase64)
            val decryptedBytes = cipher.doFinal(ciphertext)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decrypt token: ${e.javaClass.simpleName}")
            null
        }
    }

    @Synchronized
    override fun saveToken(token: String?) {
        val trimmed = token?.trim()
        if (trimmed.isNullOrBlank()) {
            clearToken()
            return
        }

        try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))

            prefs.edit {
                putString(PREF_ENCRYPTED_TOKEN, Base64.getEncoder().encodeToString(ciphertext))
                putString(PREF_IV, Base64.getEncoder().encodeToString(iv))
            }
        } catch (e: Exception) {
            // Never log token or cipher payload
            Log.e(TAG, "Failed to encrypt token: ${e.javaClass.simpleName}")
        }
    }

    @Synchronized
    override fun clearToken() {
        prefs.edit {
            remove(PREF_ENCRYPTED_TOKEN)
            remove(PREF_IV)
        }
    }

    override fun isTokenConfigured(): Boolean {
        return !getToken().isNullOrBlank()
    }

    // --- Segredo HMAC do webhook ---

    @Synchronized
    override fun getWebhookSecret(): String? {
        val encryptedBase64 = prefs.getString(PREF_ENCRYPTED_WEBHOOK, null) ?: return null
        val ivBase64 = prefs.getString(PREF_WEBHOOK_IV, null) ?: return null
        return try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                key,
                GCMParameterSpec(GCM_TAG_LENGTH, Base64.getDecoder().decode(ivBase64))
            )
            String(
                cipher.doFinal(Base64.getDecoder().decode(encryptedBase64)),
                Charsets.UTF_8
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decrypt webhook secret: ${e.javaClass.simpleName}")
            null
        }
    }

    @Synchronized
    override fun saveWebhookSecret(secret: String?) {
        val trimmed = secret?.trim()
        if (trimmed.isNullOrBlank()) {
            prefs.edit {
                remove(PREF_ENCRYPTED_WEBHOOK)
                remove(PREF_WEBHOOK_IV)
            }
            return
        }
        try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
            prefs.edit {
                putString(PREF_ENCRYPTED_WEBHOOK, Base64.getEncoder().encodeToString(ciphertext))
                putString(PREF_WEBHOOK_IV, Base64.getEncoder().encodeToString(cipher.iv))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt webhook secret: ${e.javaClass.simpleName}")
        }
    }

    override fun isWebhookSecretConfigured(): Boolean = !getWebhookSecret().isNullOrBlank()
}
