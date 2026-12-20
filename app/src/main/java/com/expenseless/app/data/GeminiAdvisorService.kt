package com.expenseless.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale
import java.util.UUID

data class GeminiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "user" or "model"
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val modelUsed: String? = null,
    val groundingSources: List<String> = emptyList()
)

sealed class GeminiAdvisorResult {
    data class Success(
        val replyText: String,
        val modelUsed: String = GeminiAdvisorService.DEFAULT_MODEL_ID,
        val usedFallback: Boolean = false,
        val groundingSources: List<String> = emptyList()
    ) : GeminiAdvisorResult()

    data class Error(val userMessage: String, val isAuthError: Boolean = false) : GeminiAdvisorResult()
}

object GeminiAdvisorService {

    const val DEFAULT_MODEL_ID = "gemini-3.8-flash"
    val FALLBACK_MODEL_IDS = listOf(
        "gemini-3.8-flash",
        "gemini-3.6-flash",
        "gemini-3.5-flash-lite"
    )
    internal val LEGACY_DEFAULT_MODEL_IDS = setOf("gemini-4-hydrogen", "gemini-2.5-flash")
    const val DEFAULT_THINKING_LEVEL = "medium"

    internal const val PRIMARY_MODEL_MAX_ATTEMPTS = 2
    internal const val FALLBACK_MODEL_MAX_ATTEMPTS = 1
    internal const val RETRY_BASE_DELAY_MS = 1_200L

    const val PREF_GEMINI_API_KEY = "pref_gemini_api_key"
    const val PREF_GEMINI_MODEL_ID = "pref_gemini_model_id"
    const val PREF_GEMINI_THINKING_LEVEL = "pref_gemini_thinking_level"

    internal fun isLegacyDefaultModelId(savedModelId: String?): Boolean {
        val trimmed = savedModelId?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return trimmed in LEGACY_DEFAULT_MODEL_IDS
    }

    internal fun resolveSavedModelId(savedModelId: String?): String {
        val trimmed = savedModelId?.trim().orEmpty()
        return if (trimmed.isEmpty() || isLegacyDefaultModelId(trimmed)) {
            DEFAULT_MODEL_ID
        } else {
            trimmed
        }
    }

    internal fun buildModelAttemptChain(primaryModelId: String): List<String> {
        val primary = primaryModelId.trim().ifEmpty { DEFAULT_MODEL_ID }
        val result = mutableListOf(primary)
        val seen = mutableSetOf(primary.lowercase(Locale.ROOT))
        for (fallback in FALLBACK_MODEL_IDS) {
            val key = fallback.lowercase(Locale.ROOT)
            if (seen.add(key)) {
                result.add(fallback)
            }
        }
        return result
    }

    internal fun isTransientOverloadStatus(code: Int): Boolean =
        code == 503 || code == 500 || code == 502 || code == 504

    internal fun shouldFallbackToNextModel(
        code: Int,
        isPrimaryModel: Boolean,
        isKnownFallbackModel: Boolean
    ): Boolean = when (code) {
        503, 500, 502, 504, 429 -> true
        404 -> !isPrimaryModel || isKnownFallbackModel
        else -> false
    }

    internal fun shouldSendTemperature(modelId: String): Boolean {
        val normalized = modelId.trim().lowercase(Locale.ROOT)
        return !(normalized.contains("gemini-3") || normalized.contains("gemini-4"))
    }

    internal fun shouldRetryWithoutGroundingTools(code: Int, groundingEnabled: Boolean): Boolean =
        groundingEnabled && (code == 400 || code == 429 || code == 403)

    internal fun resolveThinkingConfigEntry(modelId: String, thinkingLevel: String): Pair<String, Any>? {
        val model = modelId.trim().lowercase(Locale.ROOT)
        val level = when (thinkingLevel.trim().lowercase(Locale.ROOT)) {
            "low", "medium", "high" -> thinkingLevel.trim().lowercase(Locale.ROOT)
            else -> DEFAULT_THINKING_LEVEL
        }
        return when {
            model.contains("gemini-3") || model.contains("gemini-4") ->
                "thinkingLevel" to level.uppercase(Locale.ROOT)

            model.contains("gemini-2.5") -> {
                val budget = when (level) {
                    "low" -> 1024
                    "high" -> 8192
                    else -> 4096
                }
                "thinkingBudget" to budget
            }

            else -> null
        }
    }

    private sealed class SingleAttemptOutcome {
        data class Success(
            val replyText: String,
            val groundingSources: List<String> = emptyList()
        ) : SingleAttemptOutcome()

        data class HttpFailure(val code: Int, val apiMessage: String) : SingleAttemptOutcome()
        data class NetworkFailure(val userMessage: String, val isTimeout: Boolean) : SingleAttemptOutcome()
    }

    suspend fun sendMessage(
        apiKey: String,
        modelId: String = DEFAULT_MODEL_ID,
        thinkingLevel: String = DEFAULT_THINKING_LEVEL,
        systemPrompt: String,
        history: List<GeminiChatMessage>,
        enableGoogleSearchGrounding: Boolean = false,
        onStatusUpdate: ((String) -> Unit)? = null
    ): GeminiAdvisorResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext GeminiAdvisorResult.Error(
                userMessage = "Add your Google AI Studio API key to chat with Gemini 3.8 Flash.",
                isAuthError = true
            )
        }

        val resolvedModel = modelId.trim().ifEmpty { DEFAULT_MODEL_ID }
        val resolvedThinking = when (thinkingLevel.trim().lowercase(Locale.ROOT)) {
            "low", "medium", "high" -> thinkingLevel.trim().lowercase(Locale.ROOT)
            else -> DEFAULT_THINKING_LEVEL
        }

        val attemptChain = buildModelAttemptChain(resolvedModel)
        val attemptedModels = mutableListOf<String>()
        var lastErrorResult: GeminiAdvisorResult.Error? = null
        var allowGrounding = enableGoogleSearchGrounding

        for ((index, candidateModel) in attemptChain.withIndex()) {
            val isPrimary = index == 0
            val maxAttempts = if (isPrimary) PRIMARY_MODEL_MAX_ATTEMPTS else FALLBACK_MODEL_MAX_ATTEMPTS
            val hasMoreModels = index < attemptChain.lastIndex
            val isKnownFallback = candidateModel.lowercase(Locale.ROOT) in FALLBACK_MODEL_IDS
            attemptedModels.add(candidateModel)

            for (attempt in 1..maxAttempts) {
                val statusText = when {
                    isPrimary && attempt == 1 && allowGrounding ->
                        "$candidateModel is searching live market context..."
                    isPrimary && attempt == 1 -> "$candidateModel is thinking..."
                    isPrimary -> "$candidateModel busy (HTTP 503) — retrying..."
                    else -> "$resolvedModel busy — trying $candidateModel..."
                }
                onStatusUpdate?.invoke(statusText)

                var outcome = executeSingleRequest(
                    cleanKey = cleanKey,
                    candidateModel = candidateModel,
                    resolvedThinking = resolvedThinking,
                    systemPrompt = systemPrompt,
                    history = history,
                    useGoogleSearchGrounding = allowGrounding
                )

                if (outcome is SingleAttemptOutcome.HttpFailure &&
                    shouldRetryWithoutGroundingTools(outcome.code, allowGrounding)
                ) {
                    allowGrounding = false
                    onStatusUpdate?.invoke("$candidateModel web search quota limited — retrying with live watchlist quotes...")
                    outcome = executeSingleRequest(
                        cleanKey = cleanKey,
                        candidateModel = candidateModel,
                        resolvedThinking = resolvedThinking,
                        systemPrompt = systemPrompt,
                        history = history,
                        useGoogleSearchGrounding = false
                    )
                }

                when (outcome) {
                    is SingleAttemptOutcome.Success -> {
                        return@withContext GeminiAdvisorResult.Success(
                            replyText = outcome.replyText,
                            modelUsed = candidateModel,
                            usedFallback = !isPrimary,
                            groundingSources = outcome.groundingSources
                        )
                    }

                    is SingleAttemptOutcome.HttpFailure -> {
                        if (outcome.code == 401 || outcome.code == 403) {
                            return@withContext GeminiAdvisorResult.Error(
                                userMessage = "API key rejected (HTTP ${outcome.code}). Check your Google AI Studio key.${outcome.apiMessage.suffix()}",
                                isAuthError = true
                            )
                        }

                        if (isTransientOverloadStatus(outcome.code) && attempt < maxAttempts) {
                            delay(RETRY_BASE_DELAY_MS * attempt)
                            continue
                        }

                        if (hasMoreModels && shouldFallbackToNextModel(outcome.code, isPrimary, isKnownFallback)) {
                            lastErrorResult = formatHttpError(
                                code = outcome.code,
                                candidateModel = candidateModel,
                                apiMessage = outcome.apiMessage,
                                attemptedModels = attemptedModels
                            )
                            break
                        }

                        return@withContext formatHttpError(
                            code = outcome.code,
                            candidateModel = candidateModel,
                            apiMessage = outcome.apiMessage,
                            attemptedModels = attemptedModels
                        )
                    }

                    is SingleAttemptOutcome.NetworkFailure -> {
                        if (!outcome.isTimeout) {
                            return@withContext GeminiAdvisorResult.Error(outcome.userMessage)
                        }
                        if (attempt < maxAttempts) {
                            delay(RETRY_BASE_DELAY_MS)
                            continue
                        }
                        if (hasMoreModels) {
                            lastErrorResult = GeminiAdvisorResult.Error(outcome.userMessage)
                            break
                        }
                        return@withContext GeminiAdvisorResult.Error(outcome.userMessage)
                    }
                }
            }
        }

        lastErrorResult ?: GeminiAdvisorResult.Error(
            "Gemini request could not be completed. Please try again."
        )
    }

    private fun formatHttpError(
        code: Int,
        candidateModel: String,
        apiMessage: String,
        attemptedModels: List<String>
    ): GeminiAdvisorResult.Error = when (code) {
        503 -> GeminiAdvisorResult.Error(
            userMessage = "Gemini servers are experiencing high demand right now (HTTP 503) across ${attemptedModels.joinToString(", ")}. Tap Retry in a moment or switch to gemini-3.5-flash-lite in Settings."
        )

        429 -> GeminiAdvisorResult.Error(
            userMessage = "Gemini rate limit or quota reached (HTTP 429). Wait a moment and retry.${apiMessage.suffix()}"
        )

        404 -> GeminiAdvisorResult.Error(
            userMessage = "Model '$candidateModel' was not found (HTTP 404). Verify the model ID in Settings.${apiMessage.suffix()}"
        )

        else -> GeminiAdvisorResult.Error(
            userMessage = "Gemini request failed (HTTP $code).${apiMessage.suffix()}"
        )
    }

    private fun executeSingleRequest(
        cleanKey: String,
        candidateModel: String,
        resolvedThinking: String,
        systemPrompt: String,
        history: List<GeminiChatMessage>,
        useGoogleSearchGrounding: Boolean
    ): SingleAttemptOutcome {
        var connection: HttpURLConnection? = null
        return try {
            val encodedModel = URLEncoder.encode(candidateModel, Charsets.UTF_8.name())
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent"
            val url = URL(endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", cleanKey)
            }

            val contentsArray = JSONArray()
            val recentTurns = history.takeLast(14)
            recentTurns.forEach { msg ->
                val partsArray = JSONArray().put(JSONObject().put("text", msg.text))
                contentsArray.put(
                    JSONObject()
                        .put("role", if (msg.role == "model") "model" else "user")
                        .put("parts", partsArray)
                )
            }

            val generationConfig = JSONObject()
            if (shouldSendTemperature(candidateModel)) {
                generationConfig.put("temperature", 0.4)
            }
            val thinkingEntry = resolveThinkingConfigEntry(candidateModel, resolvedThinking)
            if (thinkingEntry != null) {
                generationConfig.put(
                    "thinkingConfig",
                    JSONObject().put(thinkingEntry.first, thinkingEntry.second)
                )
            }

            val requestBody = JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
                .put("contents", contentsArray)
            if (generationConfig.length() > 0) {
                requestBody.put("generationConfig", generationConfig)
            }
            if (useGoogleSearchGrounding) {
                requestBody.put(
                    "tools",
                    JSONArray().put(JSONObject().put("googleSearch", JSONObject()))
                )
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            val responseCode = connection.responseCode
            val stream = if (responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseText = if (stream != null) {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }

            if (responseCode in 200..299) {
                val reply = extractCandidateReply(responseText)
                if (reply.isNotBlank()) {
                    val sources = if (useGoogleSearchGrounding) {
                        extractGroundingSources(responseText)
                    } else {
                        emptyList()
                    }
                    SingleAttemptOutcome.Success(replyText = reply, groundingSources = sources)
                } else {
                    SingleAttemptOutcome.NetworkFailure(
                        userMessage = "Gemini returned an empty response. Please try asking again.",
                        isTimeout = false
                    )
                }
            } else {
                SingleAttemptOutcome.HttpFailure(
                    code = responseCode,
                    apiMessage = parseApiErrorMessage(responseText)
                )
            }
        } catch (_: UnknownHostException) {
            SingleAttemptOutcome.NetworkFailure(
                userMessage = "Offline: Unable to reach Gemini API. Check your internet connection.",
                isTimeout = false
            )
        } catch (_: ConnectException) {
            SingleAttemptOutcome.NetworkFailure(
                userMessage = "Connection failed while reaching Gemini API. Check your network.",
                isTimeout = false
            )
        } catch (_: SocketTimeoutException) {
            SingleAttemptOutcome.NetworkFailure(
                userMessage = "Gemini took too long to respond. Retry or switch thinking level to low.",
                isTimeout = true
            )
        } catch (e: Exception) {
            SingleAttemptOutcome.NetworkFailure(
                userMessage = "Gemini error: ${e.message ?: "Unexpected failure"}",
                isTimeout = false
            )
        } finally {
            connection?.disconnect()
        }
    }

    internal fun extractCandidateReply(rawJson: String): String {
        val root = JSONObject(rawJson)
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val firstCandidate = candidates.optJSONObject(0) ?: return ""
        val content = firstCandidate.optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        val visibleChunks = mutableListOf<String>()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            if (text.isNotBlank()) {
                visibleChunks.add(text)
            }
        }
        return visibleChunks.joinToString("\n\n").trim()
    }

    internal fun extractGroundingSources(rawJson: String): List<String> {
        return try {
            val root = JSONObject(rawJson)
            val candidates = root.optJSONArray("candidates") ?: return emptyList()
            val firstCandidate = candidates.optJSONObject(0) ?: return emptyList()
            val metadata = firstCandidate.optJSONObject("groundingMetadata") ?: return emptyList()
            val chunks = metadata.optJSONArray("groundingChunks") ?: return emptyList()
            val sources = LinkedHashSet<String>()
            for (i in 0 until chunks.length()) {
                val chunk = chunks.optJSONObject(i) ?: continue
                val web = chunk.optJSONObject("web") ?: continue
                val label = web.optString("title", "").trim().ifBlank {
                    web.optString("uri", "").trim()
                }
                if (label.isNotBlank()) {
                    sources.add(label)
                }
                if (sources.size >= 5) break
            }
            sources.toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseApiErrorMessage(rawJson: String): String {
        if (rawJson.isBlank()) return ""
        return try {
            val errObj = JSONObject(rawJson).optJSONObject("error")
            errObj?.optString("message", "")?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun String.suffix(): String = if (isNotBlank()) " ($this)" else ""

    /**
     * Sends a short AAC/M4A audio clip inline to Gemini for one-shot Audio -> Structured Expense JSON.
     * Validates card/category IDs through `GeminiVoiceExpenseMapper`.
     */
    suspend fun extractExpenseFromAudio(
        apiKey: String,
        audioFile: java.io.File,
        cardOptions: List<Pair<String, String>>,
        categoryOptions: List<Pair<String, String>>,
        modelId: String = DEFAULT_MODEL_ID
    ): Result<List<com.expenseless.app.domain.GeminiVoiceExpenseMapper.ValidatedVoiceExpense>> =
        withContext(Dispatchers.IO) {
            try {
                if (apiKey.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Gemini API key is not configured."))
                }
                if (!audioFile.exists() || audioFile.length() == 0L) {
                    return@withContext Result.failure(IllegalArgumentException("Audio recording is empty."))
                }
                val base64Audio = android.util.Base64.encodeToString(
                    audioFile.readBytes(),
                    android.util.Base64.NO_WRAP
                )
                val cardsDesc = cardOptions.joinToString(", ") { "${it.first}:${it.second}" }
                val catsDesc = categoryOptions.joinToString(", ") { "${it.first}:${it.second}" }
                val prompt = """
                    Extract expense(s) from this voice recording (French or English, handle self-corrections).
                    Return a JSON array where each element has:
                    {"place": string, "amount": number, "cardId": string|null, "categoryId": string|null, "tripTag": string|null, "isNdf": boolean, "comments": string}
                    Available cards (id:name): [$cardsDesc]
                    Available categories (id:name): [$catsDesc]
                    Only use IDs from the lists above or null.
                """.trimIndent()

                val bodyJson = JSONObject().apply {
                    put("contents", JSONArray().apply {
                        put(JSONObject().apply {
                            put("parts", JSONArray().apply {
                                put(JSONObject().put("text", prompt))
                                put(JSONObject().put("inlineData", JSONObject().apply {
                                    put("mimeType", "audio/mp4")
                                    put("data", base64Audio)
                                }))
                            })
                        })
                    })
                    put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
                }

                val attemptChain = buildModelAttemptChain(resolveSavedModelId(modelId))
                var lastError = "Gemini audio parsing failed"
                for (attemptModel in attemptChain) {
                    val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$attemptModel:generateContent?key=${apiKey.trim()}"
                    val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    }
                    try {
                        conn.outputStream.use { it.write(bodyJson.toString().toByteArray(Charsets.UTF_8)) }
                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                        if (code in 200..299) {
                            val reply = extractCandidateReply(raw).trim()
                            val cleanJson = reply.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                            val array = if (cleanJson.startsWith("[")) JSONArray(cleanJson) else JSONArray().put(JSONObject(cleanJson))
                            val rawList = mutableListOf<com.expenseless.app.domain.GeminiVoiceExpenseMapper.RawVoiceExpense>()
                            for (i in 0 until array.length()) {
                                val obj = array.optJSONObject(i) ?: continue
                                rawList.add(
                                    com.expenseless.app.domain.GeminiVoiceExpenseMapper.RawVoiceExpense(
                                        place = obj.optString("place", ""),
                                        amount = obj.optDouble("amount", 0.0),
                                        cardId = obj.optString("cardId").takeIf { it.isNotBlank() && it != "null" },
                                        categoryId = obj.optString("categoryId").takeIf { it.isNotBlank() && it != "null" },
                                        tripTag = obj.optString("tripTag").takeIf { it.isNotBlank() && it != "null" },
                                        isNdf = obj.optBoolean("isNdf", false),
                                        comments = obj.optString("comments", "")
                                    )
                                )
                            }
                            val validated = com.expenseless.app.domain.GeminiVoiceExpenseMapper.validate(
                                items = rawList,
                                validCardIds = cardOptions.map { it.first }.toSet(),
                                validCategoryIds = categoryOptions.map { it.first }.toSet()
                            )
                            return@withContext Result.success(validated)
                        } else {
                            lastError = "HTTP $code${parseApiErrorMessage(raw).suffix()} ($attemptModel)"
                            if (!isTransientOverloadStatus(code)) break
                        }
                    } finally {
                        conn.disconnect()
                    }
                }
                Result.failure(IllegalStateException(lastError))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
