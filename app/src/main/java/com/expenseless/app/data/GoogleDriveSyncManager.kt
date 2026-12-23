package com.expenseless.app.data

import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.expenseless.app.domain.DriveConnectionMode
import com.expenseless.app.domain.DriveSyncState
import com.expenseless.app.domain.FinancialSnapshotResult
import com.expenseless.app.domain.GoogleDriveProtocol
import com.expenseless.app.domain.OAuthRedirectResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class GoogleDriveSyncManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(): DriveSyncState {
        val rawMode = prefs.getString(PREF_DRIVE_MODE, DriveConnectionMode.NONE.name).orEmpty()
        val mode = DriveConnectionMode.entries.firstOrNull { it.name == rawMode }
            ?: DriveConnectionMode.NONE
        val lastSynced = prefs.getLong(PREF_DRIVE_LAST_SYNCED_MS, -1L).takeIf { it > 0L }
        return DriveSyncState(
            mode = mode,
            accountEmail = prefs.getString(PREF_DRIVE_ACCOUNT_EMAIL, null)?.takeIf { it.isNotBlank() },
            accountDisplayName = prefs.getString(PREF_DRIVE_ACCOUNT_NAME, null)?.takeIf { it.isNotBlank() },
            linkedFileName = prefs.getString(PREF_DRIVE_FILE_NAME, null)?.takeIf { it.isNotBlank() },
            linkedFileUri = prefs.getString(PREF_DRIVE_FILE_URI, null)?.takeIf { it.isNotBlank() },
            driveFileId = prefs.getString(PREF_DRIVE_FILE_ID, null)?.takeIf { it.isNotBlank() },
            oauthClientId = prefs.getString(PREF_DRIVE_OAUTH_CLIENT_ID, "").orEmpty(),
            autoSyncEnabled = prefs.getBoolean(PREF_DRIVE_AUTO_SYNC, false),
            lastSyncedEpochMs = lastSynced,
            isSyncing = false,
            lastError = prefs.getString(PREF_DRIVE_LAST_ERROR, null)?.takeIf { it.isNotBlank() }
        )
    }

    fun getLastSyncedContentHash(): String? =
        prefs.getString(PREF_DRIVE_LAST_CONTENT_HASH, null)?.takeIf { it.isNotBlank() }

    fun saveOAuthClientId(clientId: String): DriveSyncState {
        prefs.edit().putString(PREF_DRIVE_OAUTH_CLIENT_ID, clientId.trim()).apply()
        return loadState()
    }

    fun setAutoSyncEnabled(enabled: Boolean): DriveSyncState {
        prefs.edit().putBoolean(PREF_DRIVE_AUTO_SYNC, enabled).apply()
        return loadState()
    }

    fun saveSelectedGoogleAccount(email: String): DriveSyncState {
        prefs.edit()
            .putString(PREF_DRIVE_ACCOUNT_EMAIL, email.trim())
            .remove(PREF_DRIVE_LAST_ERROR)
            .apply()
        return loadState()
    }

    fun linkSafDocument(uri: Uri): DriveSyncState {
        val resolver = appContext.contentResolver
        try {
            resolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            try {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Provider may manage temporary/implicit grant across reboots
            }
        }

        val displayName = resolveDocumentDisplayName(uri) ?: GoogleDriveProtocol.SNAPSHOT_FILE_NAME
        prefs.edit()
            .putString(PREF_DRIVE_MODE, DriveConnectionMode.SAF_DRIVE_FILE.name)
            .putString(PREF_DRIVE_FILE_URI, uri.toString())
            .putString(PREF_DRIVE_FILE_NAME, displayName)
            .remove(PREF_DRIVE_LAST_ERROR)
            .apply()
        return loadState()
    }

    fun createOAuthSignInIntent(clientId: String): Result<Intent> {
        val cleanClientId = clientId.trim()
        if (cleanClientId.isEmpty()) {
            return Result.failure(
                IllegalArgumentException(
                    "Enter your Google Cloud OAuth Android Client ID first, or use Link Google Drive File for zero-setup linking."
                )
            )
        }
        val verifier = GoogleDriveProtocol.generateCodeVerifier()
        val challenge = GoogleDriveProtocol.generateCodeChallenge(verifier)
        val state = GoogleDriveProtocol.generateStateNonce()
        prefs.edit()
            .putString(PREF_DRIVE_OAUTH_CLIENT_ID, cleanClientId)
            .putString(PREF_DRIVE_PKCE_VERIFIER, verifier)
            .putString(PREF_DRIVE_PKCE_STATE, state)
            .remove(PREF_DRIVE_LAST_ERROR)
            .apply()

        val authUrl = GoogleDriveProtocol.buildAuthorizationUrl(
            clientId = cleanClientId,
            codeChallenge = challenge,
            state = state
        )
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        return Result.success(intent)
    }

    suspend fun completeOAuthRedirect(redirectUri: Uri): Result<DriveSyncState> = withContext(Dispatchers.IO) {
        val expectedState = prefs.getString(PREF_DRIVE_PKCE_STATE, null)
        val verifier = prefs.getString(PREF_DRIVE_PKCE_VERIFIER, null).orEmpty()
        val clientId = prefs.getString(PREF_DRIVE_OAUTH_CLIENT_ID, "").orEmpty().trim()

        if (verifier.isBlank() || clientId.isBlank()) {
            return@withContext recordErrorResult("Missing PKCE session or OAuth Client ID — please sign in again.")
        }

        val parsed = GoogleDriveProtocol.parseOAuthRedirect(redirectUri.toString(), expectedState)
        val code = when (parsed) {
            is OAuthRedirectResult.Authorized -> parsed.code
            is OAuthRedirectResult.Failed -> return@withContext recordErrorResult(parsed.errorMessage)
        }

        val form = mapOf(
            "code" to code,
            "client_id" to clientId,
            "redirect_uri" to GoogleDriveProtocol.OAUTH_REDIRECT_URI,
            "grant_type" to "authorization_code",
            "code_verifier" to verifier
        )
        val tokenResp = postForm(GoogleDriveProtocol.OAUTH_TOKEN_ENDPOINT, form)
        if (tokenResp.code !in 200..299) {
            return@withContext recordErrorResult(
                "Google OAuth token exchange failed (HTTP ${tokenResp.code}): ${extractHttpError(tokenResp.body)}"
            )
        }

        val tokenJson = JSONObject(tokenResp.body)
        val accessToken = tokenJson.optString("access_token").orEmpty()
        if (accessToken.isBlank()) {
            return@withContext recordErrorResult("Google OAuth did not return an access token.")
        }
        val refreshToken = tokenJson.optString("refresh_token").orEmpty()
        val expiresInSec = tokenJson.optLong("expires_in", 3600L).coerceAtLeast(60L)
        val expiresAtMs = System.currentTimeMillis() + (expiresInSec * 1000L)

        val userInfo = fetchUserInfo(accessToken)
        val email = userInfo.first ?: prefs.getString(PREF_DRIVE_ACCOUNT_EMAIL, null)
        val displayName = userInfo.second ?: email

        val editor = prefs.edit()
            .putString(PREF_DRIVE_MODE, DriveConnectionMode.GOOGLE_DRIVE_API.name)
            .putString(PREF_DRIVE_ACCESS_TOKEN, accessToken)
            .putLong(PREF_DRIVE_TOKEN_EXPIRES_MS, expiresAtMs)
            .putString(PREF_DRIVE_FILE_NAME, GoogleDriveProtocol.SNAPSHOT_FILE_NAME)
            .remove(PREF_DRIVE_PKCE_VERIFIER)
            .remove(PREF_DRIVE_PKCE_STATE)
            .remove(PREF_DRIVE_LAST_ERROR)
        if (refreshToken.isNotBlank()) {
            editor.putString(PREF_DRIVE_REFRESH_TOKEN, refreshToken)
        }
        if (!email.isNullOrBlank()) {
            editor.putString(PREF_DRIVE_ACCOUNT_EMAIL, email)
        }
        if (!displayName.isNullOrBlank()) {
            editor.putString(PREF_DRIVE_ACCOUNT_NAME, displayName)
        }
        editor.apply()

        Result.success(loadState())
    }

    suspend fun syncSnapshot(snapshot: FinancialSnapshotResult): Result<DriveSyncState> =
        withContext(Dispatchers.IO) {
            val state = loadState()
            if (!state.isConnected) {
                return@withContext recordErrorResult("Google Drive is not connected yet.")
            }

            return@withContext when (state.mode) {
                DriveConnectionMode.SAF_DRIVE_FILE -> writeSnapshotToSaf(snapshot, state.linkedFileUri.orEmpty())
                DriveConnectionMode.GOOGLE_DRIVE_API -> uploadSnapshotToDriveApi(snapshot)
                DriveConnectionMode.NONE -> recordErrorResult("Google Drive is not connected.")
            }
        }

    fun disconnect(): DriveSyncState {
        val oldUri = prefs.getString(PREF_DRIVE_FILE_URI, null)
        if (!oldUri.isNullOrBlank()) {
            try {
                appContext.contentResolver.releasePersistableUriPermission(
                    Uri.parse(oldUri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Ignore if already revoked
            }
        }
        prefs.edit()
            .putString(PREF_DRIVE_MODE, DriveConnectionMode.NONE.name)
            .remove(PREF_DRIVE_ACCOUNT_EMAIL)
            .remove(PREF_DRIVE_ACCOUNT_NAME)
            .remove(PREF_DRIVE_FILE_NAME)
            .remove(PREF_DRIVE_FILE_URI)
            .remove(PREF_DRIVE_FILE_ID)
            .remove(PREF_DRIVE_ACCESS_TOKEN)
            .remove(PREF_DRIVE_REFRESH_TOKEN)
            .remove(PREF_DRIVE_TOKEN_EXPIRES_MS)
            .remove(PREF_DRIVE_LAST_SYNCED_MS)
            .remove(PREF_DRIVE_LAST_CONTENT_HASH)
            .remove(PREF_DRIVE_PKCE_VERIFIER)
            .remove(PREF_DRIVE_PKCE_STATE)
            .remove(PREF_DRIVE_LAST_ERROR)
            .putBoolean(PREF_DRIVE_AUTO_SYNC, false)
            .apply()
        return loadState()
    }

    private fun writeSnapshotToSaf(
        snapshot: FinancialSnapshotResult,
        rawUri: String
    ): Result<DriveSyncState> {
        return try {
            val uri = Uri.parse(rawUri)
            val bytes = snapshot.markdown.toByteArray(Charsets.UTF_8)
            val resolver = appContext.contentResolver
            val stream = try {
                resolver.openOutputStream(uri, "wt")
            } catch (_: Exception) {
                resolver.openOutputStream(uri, "w")
            } ?: resolver.openOutputStream(uri)
                ?: return recordErrorResult(
                    "Unable to open linked Drive file. Re-link the file in Settings."
                )

            stream.use { out ->
                out.write(bytes)
                out.flush()
            }

            prefs.edit()
                .putLong(PREF_DRIVE_LAST_SYNCED_MS, System.currentTimeMillis())
                .putString(PREF_DRIVE_LAST_CONTENT_HASH, snapshot.contentFingerprint)
                .remove(PREF_DRIVE_LAST_ERROR)
                .apply()
            Result.success(loadState())
        } catch (e: SecurityException) {
            recordErrorResult(
                "Drive file permission expired (${e.message ?: "SecurityException"}). Please re-link."
            )
        } catch (e: Exception) {
            recordErrorResult("Drive SAF sync failed: ${e.message ?: e::class.java.simpleName}")
        }
    }

    private fun uploadSnapshotToDriveApi(snapshot: FinancialSnapshotResult): Result<DriveSyncState> {
        var accessToken = ensureValidAccessToken()
            ?: return recordErrorResult("Google Drive session expired. Please sign in again.")

        var fileId = prefs.getString(PREF_DRIVE_FILE_ID, null)?.takeIf { it.isNotBlank() }
        if (fileId == null) {
            fileId = findExistingDriveFileId(accessToken, snapshot.fileName)
        }

        if (fileId != null) {
            var patchResp = patchDriveFileContent(accessToken, fileId, snapshot.markdown)
            if (patchResp.code == 401) {
                accessToken = refreshAccessToken()
                    ?: return recordErrorResult("Google Drive authorization expired. Please sign in again.")
                patchResp = patchDriveFileContent(accessToken, fileId, snapshot.markdown)
            }
            if (patchResp.code in 200..299) {
                prefs.edit()
                    .putString(PREF_DRIVE_FILE_ID, fileId)
                    .putString(PREF_DRIVE_FILE_NAME, snapshot.fileName)
                    .putLong(PREF_DRIVE_LAST_SYNCED_MS, System.currentTimeMillis())
                    .putString(PREF_DRIVE_LAST_CONTENT_HASH, snapshot.contentFingerprint)
                    .remove(PREF_DRIVE_LAST_ERROR)
                    .apply()
                return Result.success(loadState())
            }
            if (patchResp.code != 404) {
                return recordErrorResult(
                    "Google Drive update failed (HTTP ${patchResp.code}): ${extractHttpError(patchResp.body)}"
                )
            }
            // File deleted on Drive; fall through to re-create cleanly
            prefs.edit().remove(PREF_DRIVE_FILE_ID).apply()
        }

        var createResp = createDriveFileMultipart(accessToken, snapshot.fileName, snapshot.markdown)
        if (createResp.code == 401) {
            accessToken = refreshAccessToken()
                ?: return recordErrorResult("Google Drive authorization expired. Please sign in again.")
            createResp = createDriveFileMultipart(accessToken, snapshot.fileName, snapshot.markdown)
        }
        if (createResp.code !in 200..299) {
            return recordErrorResult(
                "Google Drive upload failed (HTTP ${createResp.code}): ${extractHttpError(createResp.body)}"
            )
        }

        val createdId = GoogleDriveProtocol.extractFirstDriveFileId(createResp.body)
        val editor = prefs.edit()
            .putString(PREF_DRIVE_FILE_NAME, snapshot.fileName)
            .putLong(PREF_DRIVE_LAST_SYNCED_MS, System.currentTimeMillis())
            .putString(PREF_DRIVE_LAST_CONTENT_HASH, snapshot.contentFingerprint)
            .remove(PREF_DRIVE_LAST_ERROR)
        if (!createdId.isNullOrBlank()) {
            editor.putString(PREF_DRIVE_FILE_ID, createdId)
        }
        editor.apply()
        return Result.success(loadState())
    }

    fun getValidAccessToken(): String? = ensureValidAccessToken()

    private fun ensureValidAccessToken(): String? {
        val currentToken = prefs.getString(PREF_DRIVE_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() }
        val expiresAt = prefs.getLong(PREF_DRIVE_TOKEN_EXPIRES_MS, 0L)
        if (currentToken != null && System.currentTimeMillis() + 60_000L < expiresAt) {
            return currentToken
        }
        return refreshAccessToken()
    }

    private fun refreshAccessToken(): String? {
        val refreshToken = prefs.getString(PREF_DRIVE_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() }
            ?: return null
        val clientId = prefs.getString(PREF_DRIVE_OAUTH_CLIENT_ID, "").orEmpty().trim()
        if (clientId.isEmpty()) return null

        val resp = postForm(
            GoogleDriveProtocol.OAUTH_TOKEN_ENDPOINT,
            mapOf(
                "client_id" to clientId,
                "refresh_token" to refreshToken,
                "grant_type" to "refresh_token"
            )
        )
        if (resp.code !in 200..299) return null

        return try {
            val json = JSONObject(resp.body)
            val newAccessToken = json.optString("access_token").takeIf { it.isNotBlank() } ?: return null
            val expiresIn = json.optLong("expires_in", 3600L).coerceAtLeast(60L)
            prefs.edit()
                .putString(PREF_DRIVE_ACCESS_TOKEN, newAccessToken)
                .putLong(PREF_DRIVE_TOKEN_EXPIRES_MS, System.currentTimeMillis() + expiresIn * 1000L)
                .apply()
            newAccessToken
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchUserInfo(accessToken: String): Pair<String?, String?> {
        return try {
            val conn = (URL(GoogleDriveProtocol.OAUTH_USERINFO_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val code = conn.responseCode
            val body = readResponseBody(conn, code in 200..299)
            conn.disconnect()
            if (code in 200..299) {
                val obj = JSONObject(body)
                val email = obj.optString("email").takeIf { it.isNotBlank() }
                val name = obj.optString("name").takeIf { it.isNotBlank() }
                email to name
            } else {
                null to null
            }
        } catch (_: Exception) {
            null to null
        }
    }

    private fun findExistingDriveFileId(accessToken: String, fileName: String): String? {
        return try {
            val escaped = fileName.replace("'", "\\'")
            val q = URLEncoder.encode("name='$escaped' and trashed=false", Charsets.UTF_8.name())
            val url = "${GoogleDriveProtocol.DRIVE_FILES_ENDPOINT}?q=$q&fields=files(id,name)&pageSize=1"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            val code = conn.responseCode
            val body = readResponseBody(conn, code in 200..299)
            conn.disconnect()
            if (code in 200..299) {
                GoogleDriveProtocol.extractFirstDriveFileId(body)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun patchDriveFileContent(
        accessToken: String,
        fileId: String,
        markdown: String
    ): HttpResponse {
        val url = "${GoogleDriveProtocol.DRIVE_UPLOAD_ENDPOINT}/${URLEncoder.encode(fileId, Charsets.UTF_8.name())}?uploadType=media"
        return executeBytesRequest(
            urlString = url,
            method = "POST",
            methodOverride = "PATCH",
            accessToken = accessToken,
            contentType = "${GoogleDriveProtocol.SNAPSHOT_MIME_TYPE}; charset=UTF-8",
            payload = markdown.toByteArray(Charsets.UTF_8)
        )
    }

    private fun createDriveFileMultipart(
        accessToken: String,
        fileName: String,
        markdown: String
    ): HttpResponse {
        val boundary = "expenseless_${System.currentTimeMillis()}"
        val bodyBytes = GoogleDriveProtocol.buildMultipartUploadBody(
            fileName = fileName,
            mimeType = GoogleDriveProtocol.SNAPSHOT_MIME_TYPE,
            content = markdown,
            boundary = boundary
        )
        return executeBytesRequest(
            urlString = "${GoogleDriveProtocol.DRIVE_UPLOAD_ENDPOINT}?uploadType=multipart&fields=id,name",
            method = "POST",
            methodOverride = null,
            accessToken = accessToken,
            contentType = "multipart/related; boundary=$boundary",
            payload = bodyBytes
        )
    }

    private fun resolveDocumentDisplayName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun recordErrorResult(message: String): Result<DriveSyncState> {
        prefs.edit().putString(PREF_DRIVE_LAST_ERROR, message).apply()
        return Result.failure(IllegalStateException(message))
    }

    private data class HttpResponse(val code: Int, val body: String)

    private fun postForm(urlString: String, form: Map<String, String>): HttpResponse {
        val encoded = form.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, Charsets.UTF_8.name())}=${URLEncoder.encode(v, Charsets.UTF_8.name())}"
        }
        return executeBytesRequest(
            urlString = urlString,
            method = "POST",
            methodOverride = null,
            accessToken = null,
            contentType = "application/x-www-form-urlencoded; charset=UTF-8",
            payload = encoded.toByteArray(Charsets.UTF_8)
        )
    }

    private fun executeBytesRequest(
        urlString: String,
        method: String,
        methodOverride: String?,
        accessToken: String?,
        contentType: String,
        payload: ByteArray
    ): HttpResponse {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", contentType)
                if (!methodOverride.isNullOrBlank()) {
                    setRequestProperty("X-HTTP-Method-Override", methodOverride)
                }
                if (!accessToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
            }
            conn.outputStream.use { out ->
                out.write(payload)
                out.flush()
            }
            val code = conn.responseCode
            val body = readResponseBody(conn, code in 200..299)
            conn.disconnect()
            HttpResponse(code, body)
        } catch (e: Exception) {
            HttpResponse(-1, e.message ?: "Network error")
        }
    }

    private fun readResponseBody(conn: HttpURLConnection, isSuccess: Boolean): String {
        val stream = (if (isSuccess) conn.inputStream else conn.errorStream) ?: return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    private fun extractHttpError(body: String): String {
        return try {
            val json = JSONObject(body)
            val errObj = json.optJSONObject("error")
            val msg = errObj?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: json.optString("error_description").takeIf { it.isNotBlank() }
                ?: json.optString("error").takeIf { it.isNotBlank() }
            msg ?: body.take(180).ifBlank { "Unknown error" }
        } catch (_: Exception) {
            body.take(180).ifBlank { "Unknown error" }
        }
    }

    companion object {
        private const val PREFS_NAME = "expenseless_preferences"

        private const val PREF_DRIVE_MODE = "pref_drive_mode"
        private const val PREF_DRIVE_ACCOUNT_EMAIL = "pref_drive_account_email"
        private const val PREF_DRIVE_ACCOUNT_NAME = "pref_drive_account_name"
        private const val PREF_DRIVE_FILE_NAME = "pref_drive_file_name"
        private const val PREF_DRIVE_FILE_URI = "pref_drive_file_uri"
        private const val PREF_DRIVE_FILE_ID = "pref_drive_file_id"
        private const val PREF_DRIVE_OAUTH_CLIENT_ID = "pref_drive_oauth_client_id"
        private const val PREF_DRIVE_ACCESS_TOKEN = "pref_drive_access_token"
        private const val PREF_DRIVE_REFRESH_TOKEN = "pref_drive_refresh_token"
        private const val PREF_DRIVE_TOKEN_EXPIRES_MS = "pref_drive_token_expires_ms"
        private const val PREF_DRIVE_AUTO_SYNC = "pref_drive_auto_sync"
        private const val PREF_DRIVE_LAST_SYNCED_MS = "pref_drive_last_synced_ms"
        private const val PREF_DRIVE_LAST_CONTENT_HASH = "pref_drive_last_content_hash"
        private const val PREF_DRIVE_PKCE_VERIFIER = "pref_drive_pkce_verifier"
        private const val PREF_DRIVE_PKCE_STATE = "pref_drive_pkce_state"
        private const val PREF_DRIVE_LAST_ERROR = "pref_drive_last_error"

        fun createNewDriveFileIntent(): Intent =
            Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = GoogleDriveProtocol.SNAPSHOT_MIME_TYPE
                putExtra(Intent.EXTRA_TITLE, GoogleDriveProtocol.SNAPSHOT_FILE_NAME)
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                )
            }

        fun openExistingDriveFileIntent(): Intent =
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(
                    Intent.EXTRA_MIME_TYPES,
                    arrayOf(
                        GoogleDriveProtocol.SNAPSHOT_MIME_TYPE,
                        "text/plain",
                        "application/octet-stream"
                    )
                )
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                )
            }

        @Suppress("DEPRECATION")
        fun createGoogleAccountPickerIntent(): Intent =
            AccountManager.newChooseAccountIntent(
                null,
                null,
                arrayOf("com.google"),
                null,
                null,
                null,
                null
            )
    }
}
