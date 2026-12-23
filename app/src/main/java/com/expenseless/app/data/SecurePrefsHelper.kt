package com.expenseless.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive user credentials (e.g., Gemini API key) at rest using
 * Android Keystore AES-256-GCM.
 *
 * Performs a one-time backward-compatible migration from both legacy plaintext
 * keys (`"pref_gemini_api_key"` and `"gemini_api_key"`) and removes them on read/write.
 */
object SecurePrefsHelper {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "expenseless_secure_prefs_v1"
    private const val SECURE_PREFS_NAME = "expenseless_secure_prefs"
    private const val KEY_GEMINI_API_ENC = "enc_gemini_api_key"
    private const val GCM_TAG_BITS = 128

    private const val LEGACY_KEY_A = "pref_gemini_api_key"
    private const val LEGACY_KEY_B = PreferencesKeys.GEMINI_API_KEY // "gemini_api_key"

    fun getGeminiApiKey(context: Context): String {
        val securePrefs = context.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
        val encrypted = securePrefs.getString(KEY_GEMINI_API_ENC, null)
        if (!encrypted.isNullOrBlank()) {
            val decrypted = decryptFromBase64(encrypted)
            if (decrypted != null) {
                clearLegacyPlaintextKeys(context)
                return decrypted
            }
            return ""
        }

        // One-time migration from either legacy plaintext preference key
        val legacyPrefs = context.getSharedPreferences(PreferencesKeys.PREFS_NAME, Context.MODE_PRIVATE)
        val legacyValue = legacyPrefs.getString(LEGACY_KEY_A, null)?.takeIf { it.isNotBlank() }
            ?: legacyPrefs.getString(LEGACY_KEY_B, null)?.takeIf { it.isNotBlank() }
        if (!legacyValue.isNullOrBlank()) {
            setGeminiApiKey(context, legacyValue)
            return legacyValue.trim()
        }
        return ""
    }

    fun setGeminiApiKey(context: Context, rawKey: String) {
        val trimmed = rawKey.trim()
        val securePrefs = context.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
        if (trimmed.isEmpty()) {
            securePrefs.edit().remove(KEY_GEMINI_API_ENC).apply()
        } else {
            val enc = runCatching { encryptToBase64(trimmed) }.getOrNull()
            if (enc != null) {
                securePrefs.edit().putString(KEY_GEMINI_API_ENC, enc).apply()
            }
        }
        clearLegacyPlaintextKeys(context)
    }

    fun hasEncryptedGeminiKey(context: Context): Boolean {
        val securePrefs = context.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
        return !securePrefs.getString(KEY_GEMINI_API_ENC, null).isNullOrBlank()
    }

    private fun clearLegacyPlaintextKeys(context: Context) {
        val legacyPrefs = context.getSharedPreferences(PreferencesKeys.PREFS_NAME, Context.MODE_PRIVATE)
        if (legacyPrefs.contains(LEGACY_KEY_A) || legacyPrefs.contains(LEGACY_KEY_B)) {
            legacyPrefs.edit()
                .remove(LEGACY_KEY_A)
                .remove(LEGACY_KEY_B)
                .apply()
        }
    }

    private fun encryptToBase64(plaintext: String): String {
        val key = getOrCreateMasterKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ct = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val packed = ByteBuffer.allocate(1 + iv.size + ct.size)
            .put(iv.size.toByte())
            .put(iv)
            .put(ct)
            .array()
        return Base64.getEncoder().encodeToString(packed)
    }

    private fun decryptFromBase64(b64: String): String? {
        return runCatching {
            val packed = Base64.getDecoder().decode(b64)
            val buffer = ByteBuffer.wrap(packed)
            val ivLen = buffer.get().toInt() and 0xFF
            if (ivLen !in 12..16 || buffer.remaining() < 16) return null
            val iv = ByteArray(ivLen).also { buffer.get(it) }
            val ct = ByteArray(buffer.remaining()).also { buffer.get(it) }
            val key = getOrCreateMasterKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                MASTER_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }
}
