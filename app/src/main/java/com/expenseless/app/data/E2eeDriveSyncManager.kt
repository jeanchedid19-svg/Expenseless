package com.expenseless.app.data

import android.content.Context
import com.expenseless.app.domain.HouseholdSyncBundle
import com.expenseless.app.domain.HouseholdSyncCodec
import com.expenseless.app.domain.SplitLedgerBundle
import com.expenseless.app.domain.SplitLedgerSyncCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Result of a zero-knowledge E2EE Drive space sync attempt.
 */
data class E2eeSyncOutcome(
    val status: String, // 'SYNCED', 'CONFLICT', 'ERROR'
    val newEtag: String? = null,
    val message: String,
    val mergedChanges: Int = 0
)

/**
 * Serverless E2EE partner sync transport using an opaque AES-256-GCM ciphertext blob
 * (`expenseless_space_<shortId>.enc`) stored in a user-shared Google Drive file.
 *
 * Uses `If-Match` ETag optimistic concurrency so concurrent edits from two devices
 * trigger a deterministic LWW CRDT merge via [SplitLedgerSyncCodec].
 * Google Drive never sees plaintext amounts, merchants, or participant names.
 */
object E2eeDriveSyncManager {

    private const val DRIVE_FILES_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"

    fun fileNameForGroup(groupId: String): String {
        val shortId = groupId.filter { it.isLetterOrDigit() }.take(10).ifEmpty { "space" }
        return "expenseless_space_${shortId}.enc"
    }

    fun householdFileNameForSpace(spaceId: String): String {
        val shortId = spaceId.filter { it.isLetterOrDigit() }.take(10).ifEmpty { "space" }
        return "expenseless_household_${shortId}.enc"
    }

    /**
     * Encrypts and pushes shared household envelopes & savings goals to Drive
     * using the same Keystore-wrapped space key and ETag LWW CRDT merge.
     */
    suspend fun syncHouseholdBundle(
        context: Context,
        space: E2eeSyncSpaceEntity,
        localBundle: HouseholdSyncBundle,
        accessToken: String?,
        householdDriveFileId: String? = space.driveFileId,
        onMergedBundle: suspend (HouseholdSyncBundle) -> Unit
    ): E2eeSyncOutcome = withContext(Dispatchers.IO) {
        val fileId = householdDriveFileId?.takeIf { it.isNotBlank() }
            ?: return@withContext E2eeSyncOutcome(
                status = "LOCAL_ONLY",
                message = "No Google Drive file linked for household sync yet."
            )
        if (accessToken.isNullOrBlank()) {
            return@withContext E2eeSyncOutcome(
                status = "ERROR",
                message = "Google Drive OAuth token unavailable. Reconnect Drive in Settings."
            )
        }
        val keyBytes = E2eeCryptoEngine.loadWrappedSpaceKey(context, space.wrappedKeyAlias)
            ?: return@withContext E2eeSyncOutcome(
                status = "ERROR",
                message = "Local E2EE space key missing. Re-pair with your partner."
            )

        val encodedPlain = HouseholdSyncCodec.encode(localBundle).toByteArray(StandardCharsets.UTF_8)
        val ciphertext = E2eeCryptoEngine.encryptBytes(encodedPlain, keyBytes)

        val uploadResult = uploadCiphertext(fileId, ciphertext, accessToken, space.lastEtag)
        if (uploadResult.code in 200..299) {
            return@withContext E2eeSyncOutcome(
                status = "SYNCED",
                newEtag = uploadResult.etag,
                message = "Encrypted household envelopes & goals synced."
            )
        }

        if (uploadResult.code == 412 || uploadResult.code == 409) {
            val remote = downloadCiphertext(fileId, accessToken)
                ?: return@withContext E2eeSyncOutcome(
                    status = "CONFLICT",
                    message = "Remote household blob changed, download failed. Retry."
                )
            val decrypted = E2eeCryptoEngine.decryptBytes(remote.bytes, keyBytes).getOrElse {
                return@withContext E2eeSyncOutcome(
                    status = "ERROR",
                    message = "Failed to decrypt household blob (${it.message})."
                )
            }
            val remoteBundle = HouseholdSyncCodec.decode(decrypted.toString(StandardCharsets.UTF_8)).getOrElse {
                return@withContext E2eeSyncOutcome(
                    status = "ERROR",
                    message = "Remote household payload invalid (${it.message})."
                )
            }
            val merged = HouseholdSyncCodec.merge(localBundle, remoteBundle)
            onMergedBundle(merged.mergedBundle)

            val reEncrypted = E2eeCryptoEngine.encryptBytes(
                HouseholdSyncCodec.encode(merged.mergedBundle).toByteArray(StandardCharsets.UTF_8),
                keyBytes
            )
            val retry = uploadCiphertext(fileId, reEncrypted, accessToken, remote.etag)
            return@withContext if (retry.code in 200..299) {
                E2eeSyncOutcome(
                    status = "SYNCED",
                    newEtag = retry.etag,
                    message = "Merged ${merged.totalChanges} household change(s) and re-synced.",
                    mergedChanges = merged.totalChanges
                )
            } else {
                E2eeSyncOutcome(
                    status = "CONFLICT",
                    newEtag = remote.etag,
                    message = "Merged locally, retry upload returned HTTP ${retry.code}."
                )
            }
        }

        E2eeSyncOutcome(
            status = "ERROR",
            message = "Household upload failed (HTTP ${uploadResult.code})."
        )
    }

    /**
     * Encrypts and pushes the local [SplitLedgerBundle] to the configured Drive file.
     * On HTTP 412 (Precondition Failed), downloads the remote ciphertext, decrypts,
     * merges via LWW CRDT, and retries once with the fresh ETag.
     */
    suspend fun syncSpace(
        context: Context,
        space: E2eeSyncSpaceEntity,
        localBundle: SplitLedgerBundle,
        accessToken: String?,
        onMergedBundle: suspend (SplitLedgerBundle) -> Unit
    ): E2eeSyncOutcome = withContext(Dispatchers.IO) {
        val fileId = space.driveFileId?.takeIf { it.isNotBlank() }
            ?: return@withContext E2eeSyncOutcome(
                status = "LOCAL_ONLY",
                message = "No Google Drive file linked yet. Use pairing QR or link a Drive file ID."
            )
        if (accessToken.isNullOrBlank()) {
            return@withContext E2eeSyncOutcome(
                status = "ERROR",
                message = "Google Drive OAuth token unavailable. Reconnect Drive in Settings."
            )
        }
        val keyBytes = E2eeCryptoEngine.loadWrappedSpaceKey(context, space.wrappedKeyAlias)
            ?: return@withContext E2eeSyncOutcome(
                status = "ERROR",
                message = "Local E2EE space key missing. Re-pair with your partner."
            )

        val encodedPlain = SplitLedgerSyncCodec.encode(localBundle).toByteArray(StandardCharsets.UTF_8)
        val ciphertext = E2eeCryptoEngine.encryptBytes(encodedPlain, keyBytes)

        val uploadResult = uploadCiphertext(fileId, ciphertext, accessToken, space.lastEtag)
        if (uploadResult.code in 200..299) {
            return@withContext E2eeSyncOutcome(
                status = "SYNCED",
                newEtag = uploadResult.etag,
                message = "Encrypted snapshot synced to Drive."
            )
        }

        if (uploadResult.code == 412 || uploadResult.code == 409) {
            val remote = downloadCiphertext(fileId, accessToken)
                ?: return@withContext E2eeSyncOutcome(
                    status = "CONFLICT",
                    message = "Remote changed concurrently, but download failed. Retry sync."
                )
            val decrypted = E2eeCryptoEngine.decryptBytes(remote.bytes, keyBytes).getOrElse {
                return@withContext E2eeSyncOutcome(
                    status = "ERROR",
                    message = "Failed to decrypt partner blob (${it.message}). Verify key fingerprint."
                )
            }
            val remoteEncoded = decrypted.toString(StandardCharsets.UTF_8)
            val remoteBundle = SplitLedgerSyncCodec.decode(remoteEncoded).getOrElse {
                return@withContext E2eeSyncOutcome(
                    status = "ERROR",
                    message = "Remote payload invalid (${it.message})."
                )
            }
            val merged = SplitLedgerSyncCodec.merge(
                local = localBundle,
                remote = remoteBundle
            )
            val mergedBundle = SplitLedgerBundle(
                group = merged.group,
                participants = merged.participants,
                entries = merged.entries
            )
            onMergedBundle(mergedBundle)

            val reEncrypted = E2eeCryptoEngine.encryptBytes(
                SplitLedgerSyncCodec.encode(mergedBundle).toByteArray(StandardCharsets.UTF_8),
                keyBytes
            )
            val retry = uploadCiphertext(fileId, reEncrypted, accessToken, remote.etag)
            return@withContext if (retry.code in 200..299) {
                E2eeSyncOutcome(
                    status = "SYNCED",
                    newEtag = retry.etag,
                    message = "Merged ${merged.totalChanges} partner change(s) and re-synced.",
                    mergedChanges = merged.totalChanges
                )
            } else {
                E2eeSyncOutcome(
                    status = "CONFLICT",
                    newEtag = remote.etag,
                    message = "Merged locally, but retry upload returned HTTP ${retry.code}."
                )
            }
        }

        E2eeSyncOutcome(
            status = "ERROR",
            message = "Drive upload failed (HTTP ${uploadResult.code})."
        )
    }

    private data class UploadResp(val code: Int, val etag: String?)
    private data class DownloadResp(val bytes: ByteArray, val etag: String?)

    private fun uploadCiphertext(
        fileId: String,
        ciphertext: ByteArray,
        accessToken: String,
        ifMatchEtag: String?
    ): UploadResp {
        val url = URL("$DRIVE_FILES_UPLOAD_URL/$fileId?uploadType=media")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "PATCH"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "application/octet-stream")
            if (!ifMatchEtag.isNullOrBlank()) {
                setRequestProperty("If-Match", ifMatchEtag)
            }
        }
        return try {
            BufferedOutputStream(conn.outputStream).use { it.write(ciphertext) }
            val code = conn.responseCode
            val etag = conn.getHeaderField("ETag")
            UploadResp(code, etag)
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadCiphertext(fileId: String, accessToken: String): DownloadResp? {
        val url = URL("$DRIVE_FILES_URL/$fileId?alt=media")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $accessToken")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            val etag = conn.getHeaderField("ETag")
            DownloadResp(bytes, etag)
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }
}
