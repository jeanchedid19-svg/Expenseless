package com.expenseless.app

import com.expenseless.app.data.AppBackupManager
import com.expenseless.app.data.AppBackupSnapshot
import com.expenseless.app.data.E2eeCryptoEngine
import com.expenseless.app.data.E2eeSyncSpaceEntity
import com.expenseless.app.domain.E2eePairingCodec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class E2eeCryptoEngineTest {

    @Test
    fun encryptAndDecryptRoundTripSucceeds() {
        val key = E2eeCryptoEngine.generateSpaceKey()
        val plaintext = "expenseless-split://v1/deadbeef/sample-payload".toByteArray(StandardCharsets.UTF_8)

        val blob = E2eeCryptoEngine.encryptBytes(plaintext, key)
        val decrypted = E2eeCryptoEngine.decryptBytes(blob, key)

        assertTrue(decrypted.isSuccess)
        assertArrayEquals(plaintext, decrypted.getOrNull())
    }

    @Test
    fun decryptWithWrongKeyFails() {
        val keyA = E2eeCryptoEngine.generateSpaceKey()
        val keyB = E2eeCryptoEngine.generateSpaceKey()
        val blob = E2eeCryptoEngine.encryptBytes("secret".toByteArray(StandardCharsets.UTF_8), keyA)

        val decrypted = E2eeCryptoEngine.decryptBytes(blob, keyB)
        assertTrue(decrypted.isFailure)
    }

    @Test
    fun decryptWithTamperedCiphertextFails() {
        val key = E2eeCryptoEngine.generateSpaceKey()
        val blob = E2eeCryptoEngine.encryptBytes("tamper test".toByteArray(StandardCharsets.UTF_8), key)
        blob[blob.lastIndex] = (blob[blob.lastIndex].toInt() xor 0xFF).toByte()

        val decrypted = E2eeCryptoEngine.decryptBytes(blob, key)
        assertTrue(decrypted.isFailure)
    }

    @Test
    fun pairingCodecRoundTripAndFingerprintCheck() {
        val key = E2eeCryptoEngine.generateSpaceKey()
        val uri = E2eePairingCodec.encode("grp-paris-2026", key)
        assertTrue(E2eePairingCodec.isPairingUri(uri))

        val decoded = E2eePairingCodec.decode(uri)
        assertTrue(decoded.isSuccess)
        val payload = decoded.getOrThrow()
        assertEquals("grp-paris-2026", payload.groupId)
        assertArrayEquals(key, payload.keyBytes)
        assertEquals(8, payload.fingerprintHex.length)
        assertTrue(E2eePairingCodec.formatFingerprintForDisplay(payload.fingerprintHex).contains(" "))
    }

    @Test
    fun pairingCodecRejectsWrongFingerprint() {
        val key = E2eeCryptoEngine.generateSpaceKey()
        val uri = E2eePairingCodec.encode("grp-1", key)
        val tampered = uri.dropLast(2) + if (uri.endsWith("00")) "FF" else "00"
        assertTrue(E2eePairingCodec.decode(tampered).isFailure)
    }

    @Test
    fun backupV17ExportsAndImportsE2eeMetadataOnly() {
        val space = E2eeSyncSpaceEntity(
            groupId = "grp-couple",
            driveFileId = "drive-file-123",
            lastEtag = "\"etag-v1\"",
            wrappedKeyAlias = "e2ee_space_grpcouple",
            keyFingerprintHex = "A1B2C3D4",
            syncStatus = "SYNCED",
            lastSyncedAtEpochMs = 1_766_500_000_000L,
            autoSyncEnabled = true
        )
        val snapshot = AppBackupSnapshot(
            schemaVersion = AppBackupManager.CURRENT_SCHEMA_VERSION,
            appVersion = "5.0.0",
            exportedAtEpochMs = 1_766_500_000_000L,
            e2eeSyncSpaces = listOf(space)
        )
        assertEquals(17, AppBackupManager.CURRENT_SCHEMA_VERSION)

        val json = AppBackupManager.exportJson(snapshot)
        assertTrue(json.contains("\"e2ee_sync_spaces\""))
        assertFalse(json.contains("rawKey"))

        val restored = AppBackupManager.importJson(json)
        assertEquals(1, restored.e2eeSyncSpaces.size)
        assertEquals(space, restored.e2eeSyncSpaces.first())
    }
}
