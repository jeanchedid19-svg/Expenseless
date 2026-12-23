package com.expenseless.app.domain

import java.security.MessageDigest
import java.util.Base64

data class E2eePairingPayload(
    val groupId: String,
    val keyBytes: ByteArray,
    val fingerprintHex: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is E2eePairingPayload) return false
        return groupId == other.groupId &&
            fingerprintHex == other.fingerprintHex &&
            keyBytes.contentEquals(other.keyBytes)
    }

    override fun hashCode(): Int {
        var result = groupId.hashCode()
        result = 31 * result + keyBytes.contentHashCode()
        result = 31 * result + fingerprintHex.hashCode()
        return result
    }
}

/**
 * Pure-Kotlin codec for in-person E2EE pairing QR payloads:
 *   `expenseless-e2ee://v1/<groupId>/<base64urlKey>/<fingerprint>`
 *
 * Zero `android.*` dependencies so it stays fully JVM-testable.
 */
object E2eePairingCodec {
    const val PREFIX = "expenseless-e2ee://v1/"
    const val KEY_BYTE_LENGTH = 32 // AES-256

    fun computeFingerprintHex(keyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(keyBytes)
        return digest.take(4).joinToString("") { "%02X".format(it) }
    }

    fun formatFingerprintForDisplay(fingerprintHex: String): String {
        val clean = fingerprintHex.uppercase().filter { it.isLetterOrDigit() }
        return if (clean.length == 8) "${clean.substring(0, 4)} ${clean.substring(4, 8)}" else clean
    }

    fun encode(groupId: String, keyBytes: ByteArray): String {
        require(groupId.isNotBlank() && !groupId.contains('/')) { "Invalid groupId" }
        require(keyBytes.size == KEY_BYTE_LENGTH) { "Space key must be $KEY_BYTE_LENGTH bytes" }
        val encodedKey = Base64.getUrlEncoder().withoutPadding().encodeToString(keyBytes)
        val fingerprint = computeFingerprintHex(keyBytes)
        return "$PREFIX$groupId/$encodedKey/$fingerprint"
    }

    fun decode(raw: String): Result<E2eePairingPayload> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.startsWith(PREFIX)) { "Invalid E2EE pairing prefix" }
        val parts = trimmed.removePrefix(PREFIX).split('/')
        require(parts.size == 3) { "Malformed E2EE pairing payload" }
        val groupId = parts[0]
        val keyBytes = Base64.getUrlDecoder().decode(parts[1])
        val providedFingerprint = parts[2].uppercase()

        require(groupId.isNotBlank()) { "Missing groupId" }
        require(keyBytes.size == KEY_BYTE_LENGTH) { "Invalid space key length" }
        val expectedFingerprint = computeFingerprintHex(keyBytes)
        require(providedFingerprint == expectedFingerprint) { "Safety fingerprint mismatch" }

        E2eePairingPayload(
            groupId = groupId,
            keyBytes = keyBytes,
            fingerprintHex = expectedFingerprint
        )
    }

    fun isPairingUri(raw: String): Boolean = raw.trim().startsWith(PREFIX)
}
