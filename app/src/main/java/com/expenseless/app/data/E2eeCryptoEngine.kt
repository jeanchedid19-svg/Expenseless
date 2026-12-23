package com.expenseless.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.expenseless.app.domain.E2eePairingCodec
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Zero-knowledge AES-256-GCM encryption engine for optional E2EE shared Split Ledgers.
 *
 * Blob wire format:
 *   `EXE2E1` (6 bytes) || `iv` (12 bytes) || `AES-256-GCM ciphertext + 128-bit auth tag`
 *
 * At rest on device, each space's raw 256-bit key is wrapped using an Android Keystore
 * master AES-256-GCM key (`wrappedKeyAlias`). Plaintext space keys never touch SQLite.
 */
object E2eeCryptoEngine {
    val MAGIC = byteArrayOf('E'.code.toByte(), 'X'.code.toByte(), 'E'.code.toByte(), '2'.code.toByte(), 'E'.code.toByte(), '1'.code.toByte())
    private const val IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "expenseless_e2ee_master_wrap_v1"
    private const val WRAPPED_KEYS_PREFS = "expenseless_e2ee_keystore_blobs"

    private val secureRandom = SecureRandom()

    fun generateSpaceKey(): ByteArray {
        return ByteArray(E2eePairingCodec.KEY_BYTE_LENGTH).also { secureRandom.nextBytes(it) }
    }

    fun fingerprintHex(keyBytes: ByteArray): String = E2eePairingCodec.computeFingerprintHex(keyBytes)

    fun aliasForGroup(groupId: String): String = "e2ee_space_${groupId.filter { it.isLetterOrDigit() }.take(24)}"

    /**
     * Pure AES-256-GCM encryption suitable for both Android runtime and JVM unit tests.
     */
    fun encryptBytes(plaintext: ByteArray, keyBytes: ByteArray): ByteArray {
        require(keyBytes.size == E2eePairingCodec.KEY_BYTE_LENGTH) { "Key must be 32 bytes (AES-256)" }
        val iv = ByteArray(IV_LENGTH).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val keySpec = SecretKeySpec(keyBytes, "AES")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)

        val out = ByteBuffer.allocate(MAGIC.size + IV_LENGTH + ciphertext.size)
        out.put(MAGIC)
        out.put(iv)
        out.put(ciphertext)
        return out.array()
    }

    /**
     * Pure AES-256-GCM decryption suitable for both Android runtime and JVM unit tests.
     */
    fun decryptBytes(blob: ByteArray, keyBytes: ByteArray): Result<ByteArray> = runCatching {
        require(keyBytes.size == E2eePairingCodec.KEY_BYTE_LENGTH) { "Key must be 32 bytes (AES-256)" }
        require(blob.size > MAGIC.size + IV_LENGTH + 16) { "Encrypted blob is too short" }
        val header = blob.copyOfRange(0, MAGIC.size)
        require(header.contentEquals(MAGIC)) { "Invalid E2EE blob header" }
        val iv = blob.copyOfRange(MAGIC.size, MAGIC.size + IV_LENGTH)
        val ciphertext = blob.copyOfRange(MAGIC.size + IV_LENGTH, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val keySpec = SecretKeySpec(keyBytes, "AES")
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.doFinal(ciphertext)
    }

    /**
     * Wraps a 256-bit space key using Android Keystore and persists only the wrapped blob.
     */
    fun storeWrappedSpaceKey(context: Context, alias: String, rawSpaceKey: ByteArray) {
        val masterKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val iv = cipher.iv
        val wrapped = cipher.doFinal(rawSpaceKey)
        val packed = ByteBuffer.allocate(1 + iv.size + wrapped.size)
            .put(iv.size.toByte())
            .put(iv)
            .put(wrapped)
            .array()
        val b64 = Base64.getEncoder().encodeToString(packed)
        context.getSharedPreferences(WRAPPED_KEYS_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(alias, b64)
            .apply()
    }

    /**
     * Unwraps a previously stored space key using Android Keystore. Returns null if missing/revoked.
     */
    fun loadWrappedSpaceKey(context: Context, alias: String): ByteArray? {
        val b64 = context.getSharedPreferences(WRAPPED_KEYS_PREFS, Context.MODE_PRIVATE)
            .getString(alias, null) ?: return null
        return runCatching {
            val packed = Base64.getDecoder().decode(b64)
            val buffer = ByteBuffer.wrap(packed)
            val ivLen = buffer.get().toInt() and 0xFF
            val iv = ByteArray(ivLen).also { buffer.get(it) }
            val wrapped = ByteArray(buffer.remaining()).also { buffer.get(it) }
            val masterKey = getOrCreateMasterKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(wrapped)
        }.getOrNull()
    }

    fun deleteWrappedSpaceKey(context: Context, alias: String) {
        context.getSharedPreferences(WRAPPED_KEYS_PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(alias)
            .apply()
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }
}
