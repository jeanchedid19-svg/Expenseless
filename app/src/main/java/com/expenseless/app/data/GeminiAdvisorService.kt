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

data class ConnectionTestResult(
    val ok: Boolean,
    val modelId: String,
    val latencyMs: Long,
    val detectedTierHint: String? = null,
    val errorMessage: String? = null
)

object GeminiAdvisorService {

    const val DEFAULT_MODEL_ID = "gemini-helium"
    const val FAST_EXTRACTION_MODEL_ID = "gemini-helium"
    val FALLBACK_MODEL_IDS = listOf(
        "gemini-helium",
        "gemini-4-hydrogen",
        "gemini-3.8-flash",
        "gemini-3.5-flash-lite"
    )
    val PAID_TIER_PRESET_MODEL_IDS = listOf(
        "gemini-4-neon",
        "gemini-4-carbon"
    )
    internal val LEGACY_DEFAULT_MODEL_IDS = setOf(
        "gemini-2.5-flash",
        "gemini-2.0-flash",
        "gemini-1.5-flash"
    )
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

    internal fun isModernThinkingModel(modelId: String): Boolean {
        val normalized = modelId.trim().lowercase(Locale.ROOT)
        return normalized.contains("gemini-helium") ||
            normalized.contains("gemini-3") ||
            normalized.contains("gemini-4")
    }

    internal fun shouldSendTemperature(modelId: String): Boolean =
        !isModernThinkingModel(modelId)

    internal fun shouldRetryWithoutGroundingTools(code: Int, groundingEnabled: Boolean): Boolean =
        groundingEnabled && (code == 400 || code == 429 || code == 403)

    internal fun resolveThinkingConfigEntry(modelId: String, thinkingLevel: String): Pair<String, Any>? {
        val model = modelId.trim().lowercase(Locale.ROOT)
        val raw = thinkingLevel.trim().lowercase(Locale.ROOT)
        val level = when (raw) {
            "minimal", "low", "medium", "high", "xhigh" -> raw
            else -> DEFAULT_THINKING_LEVEL
        }
        return when {
            isModernThinkingModel(model) -> {
                val clamped = when {
                    model.contains("gemini-helium") -> level
                    model.contains("gemini-4-hydrogen") || model.contains("gemini-4-neon") ->
                        if (level == "minimal") "low" else level
                    model.contains("gemini-3.5-flash-lite") ->
                        if (level == "xhigh") "high" else level
                    else -> when (level) {
                        "minimal" -> "low"
                        "xhigh" -> "high"
                        else -> level
                    }
                }
                "thinkingLevel" to clamped.uppercase(Locale.ROOT)
            }

            model.contains("gemini-2.5") -> {
                val budget = when (level) {
                    "minimal", "low" -> 1024
                    "high", "xhigh" -> 8192
                    else -> 4096
                }
                "thinkingBudget" to budget
            }

            else -> null
        }
    }

    internal fun resolveFastExtractionThinkingLevel(modelId: String): String {
        val normalized = modelId.trim().lowercase(Locale.ROOT)
        return if (normalized.contains("gemini-helium") || normalized.contains("gemini-3.5-flash-lite")) {
            "minimal"
        } else {
            "low"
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
                userMessage = "Add your Google AI Studio API key to chat with Gemini Helium.",
                isAuthError = true
            )
        }

        val resolvedModel = resolveSavedModelId(modelId)
        val resolvedThinking = when (thinkingLevel.trim().lowercase(Locale.ROOT)) {
            "minimal", "low", "medium", "high", "xhigh" -> thinkingLevel.trim().lowercase(Locale.ROOT)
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
     * Streams assistant reply tokens via `:streamGenerateContent?alt=sse`, suppressing
     * `thought: true` parts and invoking [onChunk] with the accumulated visible Markdown.
     * Falls back to non-streaming [sendMessage] if the response is not `text/event-stream`.
     */
    suspend fun sendMessageStreaming(
        apiKey: String,
        modelId: String = DEFAULT_MODEL_ID,
        thinkingLevel: String = DEFAULT_THINKING_LEVEL,
        systemPrompt: String,
        history: List<GeminiChatMessage>,
        enableGoogleSearchGrounding: Boolean = false,
        onStatusUpdate: ((String) -> Unit)? = null,
        onChunk: (accumulatedText: String, modelUsed: String) -> Unit
    ): GeminiAdvisorResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext GeminiAdvisorResult.Error(
                userMessage = "Add your Google AI Studio API key to chat with Gemini Helium.",
                isAuthError = true
            )
        }
        val resolvedModel = resolveSavedModelId(modelId)
        val attemptChain = buildModelAttemptChain(resolvedModel)
        for ((index, candidateModel) in attemptChain.withIndex()) {
            val isPrimary = index == 0
            var connection: HttpURLConnection? = null
            try {
                onStatusUpdate?.invoke(
                    if (isPrimary) "$candidateModel is streaming..."
                    else "$resolvedModel busy — trying $candidateModel..."
                )
                val encodedModel = URLEncoder.encode(candidateModel, Charsets.UTF_8.name())
                val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:streamGenerateContent?alt=sse"
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20_000
                    readTimeout = 90_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "text/event-stream")
                    setRequestProperty("x-goog-api-key", cleanKey)
                }

                val contentsArray = JSONArray()
                history.takeLast(14).forEach { msg ->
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
                resolveThinkingConfigEntry(candidateModel, thinkingLevel)?.let { entry ->
                    generationConfig.put("thinkingConfig", JSONObject().put(entry.first, entry.second))
                }
                val requestBody = JSONObject()
                    .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                    .put("contents", contentsArray)
                if (generationConfig.length() > 0) requestBody.put("generationConfig", generationConfig)
                if (enableGoogleSearchGrounding) {
                    requestBody.put("tools", JSONArray().put(JSONObject().put("googleSearch", JSONObject())))
                }

                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(requestBody.toString())
                    writer.flush()
                }

                val code = connection.responseCode
                if (code !in 200..299) {
                    val isKnownFallback = candidateModel.lowercase(Locale.ROOT) in FALLBACK_MODEL_IDS
                    if (index < attemptChain.lastIndex && shouldFallbackToNextModel(code, isPrimary, isKnownFallback)) {
                        continue
                    }
                    // Fall back cleanly to non-streaming path for detailed error/grounding handling
                    return@withContext sendMessage(
                        apiKey = cleanKey,
                        modelId = resolvedModel,
                        thinkingLevel = thinkingLevel,
                        systemPrompt = systemPrompt,
                        history = history,
                        enableGoogleSearchGrounding = enableGoogleSearchGrounding,
                        onStatusUpdate = onStatusUpdate
                    )
                }

                val contentType = connection.contentType.orEmpty().lowercase(Locale.ROOT)
                if (!contentType.contains("text/event-stream")) {
                    val raw = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val reply = extractCandidateReply(raw)
                    if (reply.isNotBlank()) {
                        onChunk(reply, candidateModel)
                        return@withContext GeminiAdvisorResult.Success(
                            replyText = reply,
                            modelUsed = candidateModel,
                            usedFallback = !isPrimary,
                            groundingSources = if (enableGoogleSearchGrounding) extractGroundingSources(raw) else emptyList()
                        )
                    }
                    continue
                }

                val accumulator = com.expenseless.app.domain.GeminiStreamingParser.Accumulator()
                BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val parsed = com.expenseless.app.domain.GeminiStreamingParser.parseSseLine(line!!) ?: continue
                        val accumulated = accumulator.append(parsed)
                        if (parsed.visibleDelta.isNotEmpty()) {
                            onChunk(accumulated, candidateModel)
                        }
                    }
                }
                val finalText = accumulator.currentText().trim()
                if (finalText.isNotBlank()) {
                    return@withContext GeminiAdvisorResult.Success(
                        replyText = finalText,
                        modelUsed = candidateModel,
                        usedFallback = !isPrimary,
                        groundingSources = accumulator.currentSources()
                    )
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                throw kotlinx.coroutines.CancellationException("Streaming cancelled by user")
            } catch (_: Exception) {
                if (index == attemptChain.lastIndex) {
                    return@withContext sendMessage(
                        apiKey = cleanKey,
                        modelId = resolvedModel,
                        thinkingLevel = thinkingLevel,
                        systemPrompt = systemPrompt,
                        history = history,
                        enableGoogleSearchGrounding = enableGoogleSearchGrounding,
                        onStatusUpdate = onStatusUpdate
                    )
                }
            } finally {
                connection?.disconnect()
            }
        }
        sendMessage(
            apiKey = cleanKey,
            modelId = resolvedModel,
            thinkingLevel = thinkingLevel,
            systemPrompt = systemPrompt,
            history = history,
            enableGoogleSearchGrounding = enableGoogleSearchGrounding,
            onStatusUpdate = onStatusUpdate
        )
    }

    /**
     * Generates an in-app Annual Year-in-Review brief from anonymized annual aggregates.
     */
    suspend fun generateYearInReviewBrief(
        apiKey: String,
        modelId: String = DEFAULT_MODEL_ID,
        thinkingLevel: String = DEFAULT_THINKING_LEVEL,
        anonymizedMarkdown: String
    ): GeminiAdvisorResult {
        val systemPrompt = """
            You are Expenseless's personal finance analyst. Analyze the anonymized annual financial snapshot below
            and write a crisp, encouraging Year-in-Review brief in Markdown with:
            1. **Executive Summary** (3 bullets)
            2. **Biggest Wins**
            3. **Watch-Outs / Drift**
            4. **3 Actionable Goals for Next Year**
            Keep it concrete, reference exact numbers/deltas, and avoid generic disclaimers.
        """.trimIndent()
        return sendMessage(
            apiKey = apiKey,
            modelId = modelId,
            thinkingLevel = thinkingLevel,
            systemPrompt = systemPrompt,
            history = listOf(GeminiChatMessage(role = "user", text = anonymizedMarkdown))
        )
    }

    /**
     * Sends a downscaled EXIF-stripped JPEG receipt image to Gemini Vision for structured
     * merchant / TVA / Edenred meal-voucher split extraction.
     */
    suspend fun extractReceiptStructured(
        apiKey: String,
        jpegBytes: ByteArray,
        cardOptions: List<Pair<String, String>>,
        categoryOptions: List<Pair<String, String>>,
        modelId: String = FAST_EXTRACTION_MODEL_ID
    ): Result<com.expenseless.app.domain.GeminiVisionReceiptParser.ParsedVisionReceipt> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Gemini API key is not configured."))
            }
            if (jpegBytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Receipt image is empty."))
            }
            val base64Image = android.util.Base64.encodeToString(jpegBytes, android.util.Base64.NO_WRAP)
            val cardsDesc = cardOptions.joinToString(", ") { "${it.first}:${it.second}" }
            val catsDesc = categoryOptions.joinToString(", ") { "${it.first}:${it.second}" }
            val prompt = """
                Parse this French/European receipt image into structured JSON.
                Extract merchant, dateIso (YYYY-MM-DD or null), totalTtc, totalHt, totalVat,
                vatLines (ratePercent, htAmount, vatAmount), line items with mealVoucherEligible (true for food/groceries eligible for Edenred/Swile, false for alcohol/non-food),
                and optional cardId / categoryId from the provided lists only.
                Available cards (id:name): [$cardsDesc]
                Available categories (id:name): [$catsDesc]
            """.trimIndent()

            val schema = JSONObject()
                .put("type", "OBJECT")
                .put("properties", JSONObject().apply {
                    put("merchant", JSONObject().put("type", "STRING"))
                    put("dateIso", JSONObject().put("type", "STRING").put("nullable", true))
                    put("totalTtc", JSONObject().put("type", "NUMBER"))
                    put("totalHt", JSONObject().put("type", "NUMBER").put("nullable", true))
                    put("totalVat", JSONObject().put("type", "NUMBER").put("nullable", true))
                    put("cardId", JSONObject().put("type", "STRING").put("nullable", true))
                    put("categoryId", JSONObject().put("type", "STRING").put("nullable", true))
                    put("vatLines", JSONObject().put("type", "ARRAY").put("items", JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", JSONObject().apply {
                            put("ratePercent", JSONObject().put("type", "NUMBER"))
                            put("htAmount", JSONObject().put("type", "NUMBER"))
                            put("vatAmount", JSONObject().put("type", "NUMBER"))
                        })
                    ))
                    put("items", JSONObject().put("type", "ARRAY").put("items", JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", JSONObject().apply {
                            put("name", JSONObject().put("type", "STRING"))
                            put("amount", JSONObject().put("type", "NUMBER"))
                            put("mealVoucherEligible", JSONObject().put("type", "BOOLEAN"))
                        })
                    ))
                })
                .put("required", JSONArray().put("merchant").put("totalTtc"))

            val attemptChain = buildModelAttemptChain(resolveSavedModelId(modelId))
            var lastError = "Gemini Vision receipt parsing failed"
            for ((index, attemptModel) in attemptChain.withIndex()) {
                val isPrimary = index == 0
                val thinkingLevel = resolveFastExtractionThinkingLevel(attemptModel)
                val genConfig = JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("responseSchema", schema)
                resolveThinkingConfigEntry(attemptModel, thinkingLevel)?.let { entry ->
                    genConfig.put("thinkingConfig", JSONObject().put(entry.first, entry.second))
                }
                val bodyJson = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().apply {
                        put(JSONObject().put("text", prompt))
                        put(JSONObject().put("inlineData", JSONObject()
                            .put("mimeType", "image/jpeg")
                            .put("data", base64Image)
                        ))
                    })))
                    put("generationConfig", genConfig)
                }
                val encodedModel = URLEncoder.encode(attemptModel, Charsets.UTF_8.name())
                val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("x-goog-api-key", cleanKey)
                }
                try {
                    conn.outputStream.use { it.write(bodyJson.toString().toByteArray(Charsets.UTF_8)) }
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code in 200..299) {
                        val reply = extractCandidateReply(raw)
                        val parsed = com.expenseless.app.domain.GeminiVisionReceiptParser.parseAndValidate(
                            rawJson = reply,
                            validCardIds = cardOptions.map { it.first }.toSet(),
                            validCategoryIds = categoryOptions.map { it.first }.toSet()
                        )
                        if (parsed != null) return@withContext Result.success(parsed)
                        lastError = "Could not parse receipt JSON from $attemptModel"
                    } else {
                        lastError = "HTTP $code${parseApiErrorMessage(raw).suffix()} ($attemptModel)"
                        val isKnownFallback = attemptModel.lowercase(Locale.ROOT) in FALLBACK_MODEL_IDS
                        if (!shouldFallbackToNextModel(code, isPrimary, isKnownFallback)) break
                    }
                } finally {
                    conn.disconnect()
                }
            }
            Result.failure(IllegalStateException(lastError))
        }

    /**
     * Minimal 1-token connection & tier diagnostic probe using `x-goog-api-key` header only.
     * Never logs or exposes the API key.
     */
    suspend fun testConnection(
        apiKey: String,
        modelId: String = DEFAULT_MODEL_ID
    ): ConnectionTestResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val resolvedModel = resolveSavedModelId(modelId)
        if (cleanKey.isEmpty()) {
            return@withContext ConnectionTestResult(
                ok = false,
                modelId = resolvedModel,
                latencyMs = 0L,
                errorMessage = "Enter an API key first."
            )
        }
        val startMs = System.currentTimeMillis()
        var conn: HttpURLConnection? = null
        try {
            val encodedModel = URLEncoder.encode(resolvedModel, Charsets.UTF_8.name())
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent"
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", cleanKey)
            }
            val body = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "OK")))))
                .put("generationConfig", JSONObject().put("maxOutputTokens", 4))
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val isPaidPreset = resolvedModel.lowercase(Locale.ROOT) in PAID_TIER_PRESET_MODEL_IDS
            when {
                code in 200..299 -> ConnectionTestResult(
                    ok = true,
                    modelId = resolvedModel,
                    latencyMs = latency,
                    detectedTierHint = if (isPaidPreset) "Paid tier active" else "Free / Paid compatible"
                )
                code == 401 || code == 403 -> ConnectionTestResult(
                    ok = false,
                    modelId = resolvedModel,
                    latencyMs = latency,
                    errorMessage = "Invalid or unauthorized API key (HTTP $code)."
                )
                code == 429 -> ConnectionTestResult(
                    ok = false,
                    modelId = resolvedModel,
                    latencyMs = latency,
                    detectedTierHint = "Rate limited",
                    errorMessage = "Rate limit or quota reached (HTTP 429)."
                )
                code == 404 -> ConnectionTestResult(
                    ok = false,
                    modelId = resolvedModel,
                    latencyMs = latency,
                    detectedTierHint = if (isPaidPreset) "Paid-tier model unavailable on this key" else null,
                    errorMessage = if (isPaidPreset) {
                        "$resolvedModel requires a Paid-tier key (HTTP 404). Switch to gemini-helium."
                    } else {
                        "Model '$resolvedModel' not found (HTTP 404)."
                    }
                )
                else -> ConnectionTestResult(
                    ok = false,
                    modelId = resolvedModel,
                    latencyMs = latency,
                    errorMessage = "Connection failed (HTTP $code)."
                )
            }
        } catch (_: UnknownHostException) {
            ConnectionTestResult(
                ok = false,
                modelId = resolvedModel,
                latencyMs = System.currentTimeMillis() - startMs,
                errorMessage = "Offline: unable to reach Gemini API."
            )
        } catch (_: SocketTimeoutException) {
            ConnectionTestResult(
                ok = false,
                modelId = resolvedModel,
                latencyMs = System.currentTimeMillis() - startMs,
                errorMessage = "Timed out waiting for Gemini API."
            )
        } catch (e: Exception) {
            ConnectionTestResult(
                ok = false,
                modelId = resolvedModel,
                latencyMs = System.currentTimeMillis() - startMs,
                errorMessage = e.message ?: "Unexpected network error."
            )
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Sends a short AAC/M4A audio clip inline to Gemini for one-shot Audio -> Structured Expense JSON.
     * Uses `x-goog-api-key` header, URL-encoded model ID, strict `responseSchema`, task-aware
     * `thinkingConfig` (`MINIMAL` / `LOW`), and full `429`/`404`/`503` fallback parity.
     */
    suspend fun extractExpenseFromAudio(
        apiKey: String,
        audioFile: java.io.File,
        cardOptions: List<Pair<String, String>>,
        categoryOptions: List<Pair<String, String>>,
        modelId: String = FAST_EXTRACTION_MODEL_ID
    ): Result<List<com.expenseless.app.domain.GeminiVoiceExpenseMapper.ValidatedVoiceExpense>> =
        withContext(Dispatchers.IO) {
            try {
                val cleanKey = apiKey.trim()
                if (cleanKey.isEmpty()) {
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
                val todayIso = java.time.LocalDate.now().toString()
                val prompt = """
                    Extract expense(s) from this voice recording (French or English, handle self-corrections).
                    Today is $todayIso. Resolve relative dates like "hier"/"yesterday" into dateIso (YYYY-MM-DD).
                    If the user splits one expense across two cards, populate splitLegs.
                    Available cards (id:name): [$cardsDesc]
                    Available categories (id:name): [$catsDesc]
                    Only use IDs from the lists above or null.
                """.trimIndent()

                val expenseSchema = JSONObject()
                    .put("type", "ARRAY")
                    .put("items", JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", JSONObject().apply {
                            put("place", JSONObject().put("type", "STRING"))
                            put("amount", JSONObject().put("type", "NUMBER"))
                            put("cardId", JSONObject().put("type", "STRING").put("nullable", true))
                            put("categoryId", JSONObject().put("type", "STRING").put("nullable", true))
                            put("tripTag", JSONObject().put("type", "STRING").put("nullable", true))
                            put("isNdf", JSONObject().put("type", "BOOLEAN"))
                            put("comments", JSONObject().put("type", "STRING"))
                            put("dateIso", JSONObject().put("type", "STRING").put("nullable", true))
                            put("splitLegs", JSONObject().put("type", "ARRAY").put("items", JSONObject()
                                .put("type", "OBJECT")
                                .put("properties", JSONObject().apply {
                                    put("amount", JSONObject().put("type", "NUMBER"))
                                    put("cardId", JSONObject().put("type", "STRING").put("nullable", true))
                                })
                            ))
                        })
                        .put("required", JSONArray().put("place").put("amount"))
                    )

                val attemptChain = buildModelAttemptChain(resolveSavedModelId(modelId))
                var lastError = "Gemini audio parsing failed"
                for ((index, attemptModel) in attemptChain.withIndex()) {
                    val isPrimary = index == 0
                    val maxAttempts = if (isPrimary) PRIMARY_MODEL_MAX_ATTEMPTS else FALLBACK_MODEL_MAX_ATTEMPTS
                    val isKnownFallback = attemptModel.lowercase(Locale.ROOT) in FALLBACK_MODEL_IDS
                    val thinkingLevel = resolveFastExtractionThinkingLevel(attemptModel)
                    val genConfig = JSONObject()
                        .put("responseMimeType", "application/json")
                        .put("responseSchema", expenseSchema)
                    resolveThinkingConfigEntry(attemptModel, thinkingLevel)?.let { entry ->
                        genConfig.put("thinkingConfig", JSONObject().put(entry.first, entry.second))
                    }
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
                        put("generationConfig", genConfig)
                    }

                    val encodedModel = URLEncoder.encode(attemptModel, Charsets.UTF_8.name())
                    val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent"

                    for (attempt in 1..maxAttempts) {
                        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 15_000
                            readTimeout = 30_000
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                            setRequestProperty("x-goog-api-key", cleanKey)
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
                                    val splitsArr = obj.optJSONArray("splitLegs")
                                    val rawSplits = mutableListOf<com.expenseless.app.domain.GeminiVoiceExpenseMapper.RawSplitLeg>()
                                    if (splitsArr != null) {
                                        for (s in 0 until splitsArr.length()) {
                                            val sObj = splitsArr.optJSONObject(s) ?: continue
                                            rawSplits.add(
                                                com.expenseless.app.domain.GeminiVoiceExpenseMapper.RawSplitLeg(
                                                    amount = sObj.optDouble("amount", 0.0),
                                                    cardId = sObj.optString("cardId").takeIf { it.isNotBlank() && it != "null" }
                                                )
                                            )
                                        }
                                    }
                                    rawList.add(
                                        com.expenseless.app.domain.GeminiVoiceExpenseMapper.RawVoiceExpense(
                                            place = obj.optString("place", ""),
                                            amount = obj.optDouble("amount", 0.0),
                                            cardId = obj.optString("cardId").takeIf { it.isNotBlank() && it != "null" },
                                            categoryId = obj.optString("categoryId").takeIf { it.isNotBlank() && it != "null" },
                                            tripTag = obj.optString("tripTag").takeIf { it.isNotBlank() && it != "null" },
                                            isNdf = obj.optBoolean("isNdf", false),
                                            comments = obj.optString("comments", ""),
                                            dateIso = obj.optString("dateIso").takeIf { it.isNotBlank() && it != "null" },
                                            splitLegs = rawSplits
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
                                if (isTransientOverloadStatus(code) && attempt < maxAttempts) {
                                    delay(RETRY_BASE_DELAY_MS * attempt)
                                    continue
                                }
                                if (index < attemptChain.lastIndex && shouldFallbackToNextModel(code, isPrimary, isKnownFallback)) {
                                    break
                                }
                                return@withContext Result.failure(IllegalStateException(lastError))
                            }
                        } finally {
                            conn.disconnect()
                        }
                    }
                }
                Result.failure(IllegalStateException(lastError))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
