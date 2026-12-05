package com.expenseless.app.domain

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

enum class DriveConnectionMode {
    NONE,
    SAF_DRIVE_FILE,
    GOOGLE_DRIVE_API
}

data class DriveSyncState(
    val mode: DriveConnectionMode = DriveConnectionMode.NONE,
    val accountEmail: String? = null,
    val accountDisplayName: String? = null,
    val linkedFileName: String? = null,
    val linkedFileUri: String? = null,
    val driveFileId: String? = null,
    val oauthClientId: String = "",
    val autoSyncEnabled: Boolean = false,
    val lastSyncedEpochMs: Long? = null,
    val isSyncing: Boolean = false,
    val lastError: String? = null
) {
    val isConnected: Boolean
        get() = when (mode) {
            DriveConnectionMode.SAF_DRIVE_FILE -> !linkedFileUri.isNullOrBlank()
            DriveConnectionMode.GOOGLE_DRIVE_API -> !accountEmail.isNullOrBlank()
            DriveConnectionMode.NONE -> false
        }
}

sealed class OAuthRedirectResult {
    data class Authorized(val code: String) : OAuthRedirectResult()
    data class Failed(val errorMessage: String) : OAuthRedirectResult()
}

object GoogleDriveProtocol {

    const val SNAPSHOT_FILE_NAME = "Expenseless_Finance_Brief.md"
    const val SNAPSHOT_MIME_TYPE = "text/markdown"
    const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val OAUTH_SCOPES = "https://www.googleapis.com/auth/drive.file openid email profile"
    const val OAUTH_REDIRECT_URI = "com.expenseless.app:/oauth2redirect"

    const val OAUTH_AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
    const val OAUTH_TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
    const val OAUTH_USERINFO_ENDPOINT = "https://www.googleapis.com/oauth2/v3/userinfo"
    const val DRIVE_FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
    const val DRIVE_UPLOAD_ENDPOINT = "https://www.googleapis.com/upload/drive/v3/files"

    private val secureRandom = SecureRandom()
    private val urlEncoder = Base64.getUrlEncoder().withoutPadding()
    private val driveFileIdRegex = Regex("""\"id\"\s*:\s*\"([^\"\\]+)\"""")
    private val filesArrayRegex = Regex("""\"files\"\s*:\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL)

    fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return urlEncoder.encodeToString(bytes)
    }

    fun generateCodeChallenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return urlEncoder.encodeToString(digest)
    }

    fun generateStateNonce(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return urlEncoder.encodeToString(bytes)
    }

    fun buildAuthorizationUrl(
        clientId: String,
        codeChallenge: String,
        state: String
    ): String {
        val params = listOf(
            "client_id" to clientId.trim(),
            "redirect_uri" to OAUTH_REDIRECT_URI,
            "response_type" to "code",
            "scope" to OAUTH_SCOPES,
            "access_type" to "offline",
            "prompt" to "consent",
            "code_challenge" to codeChallenge,
            "code_challenge_method" to "S256",
            "state" to state
        )
        val query = params.joinToString("&") { (key, value) ->
            "${urlEncode(key)}=${urlEncode(value)}"
        }
        return "$OAUTH_AUTH_ENDPOINT?$query"
    }

    fun parseOAuthRedirect(
        rawUri: String,
        expectedState: String?
    ): OAuthRedirectResult {
        val queryIndex = rawUri.indexOf('?')
        if (queryIndex < 0 || queryIndex == rawUri.lastIndex) {
            return OAuthRedirectResult.Failed("OAuth redirect missing query parameters")
        }
        val queryWithoutFragment = rawUri.substring(queryIndex + 1).substringBefore('#')
        val params = parseQueryParams(queryWithoutFragment)

        val error = params["error"]?.trim().orEmpty()
        if (error.isNotEmpty()) {
            val desc = params["error_description"]?.trim().orEmpty()
            val message = if (desc.isNotEmpty()) "$error: $desc" else error
            return OAuthRedirectResult.Failed("Google Sign-In failed ($message)")
        }

        val state = params["state"].orEmpty()
        if (!expectedState.isNullOrBlank() && state != expectedState) {
            return OAuthRedirectResult.Failed("OAuth state mismatch — please retry Google Sign-In")
        }

        val code = params["code"]?.trim().orEmpty()
        if (code.isEmpty()) {
            return OAuthRedirectResult.Failed("Google Sign-In did not return an authorization code")
        }
        return OAuthRedirectResult.Authorized(code)
    }

    fun buildMultipartUploadBody(
        fileName: String,
        mimeType: String,
        content: String,
        boundary: String = "expenseless_drive_boundary"
    ): ByteArray {
        val escapedName = fileName
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        val escapedMime = mimeType
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        val metadataJson = "{\"name\":\"$escapedName\",\"mimeType\":\"$escapedMime\"}"

        val sb = StringBuilder()
        sb.append("--").append(boundary).append("\r\n")
        sb.append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
        sb.append(metadataJson).append("\r\n")
        sb.append("--").append(boundary).append("\r\n")
        sb.append("Content-Type: ").append(mimeType).append("; charset=UTF-8\r\n\r\n")
        sb.append(content).append("\r\n")
        sb.append("--").append(boundary).append("--\r\n")
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    fun extractFirstDriveFileId(responseJson: String): String? {
        val filesMatch = filesArrayRegex.find(responseJson)
        if (filesMatch != null) {
            val arrayBody = filesMatch.groupValues[1]
            if (arrayBody.isBlank()) return null
            return driveFileIdRegex.find(arrayBody)?.groupValues?.get(1)
        }
        return driveFileIdRegex.find(responseJson)?.groupValues?.get(1)
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        query.split('&').forEach { pair ->
            if (pair.isNotBlank()) {
                val eqIndex = pair.indexOf('=')
                if (eqIndex > 0) {
                    val key = urlDecode(pair.substring(0, eqIndex))
                    val value = urlDecode(pair.substring(eqIndex + 1))
                    map[key] = value
                } else {
                    map[urlDecode(pair)] = ""
                }
            }
        }
        return map
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun urlDecode(value: String): String =
        URLDecoder.decode(value, Charsets.UTF_8.name())
}
