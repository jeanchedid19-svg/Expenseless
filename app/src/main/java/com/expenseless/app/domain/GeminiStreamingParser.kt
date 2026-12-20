package com.expenseless.app.domain

/**
 * Pure JVM SSE decoder for Gemini `:streamGenerateContent?alt=sse` responses.
 * Filters out `thought: true` parts and accumulates visible Markdown text.
 * Zero `android.*` or `org.json.*` stub dependencies.
 */
object GeminiStreamingParser {

    data class SseChunkResult(
        val visibleDelta: String,
        val groundingSources: List<String> = emptyList()
    )

    private val PART_OBJECT_REGEX = Regex("""\{[^{}]*"text"\s*:\s*"((?:\\.|[^"\\])*)"[^{}]*\}""")
    private val THOUGHT_TRUE_REGEX = Regex(""""thought"\s*:\s*true""")

    fun parseSseLine(line: String): SseChunkResult? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) return null
        val payload = trimmed.removePrefix("data:").trim()
        if (payload.isEmpty() || payload == "[DONE]") return null
        return parsePayloadJson(payload)
    }

    internal fun parsePayloadJson(rawJson: String): SseChunkResult? {
        val deltaBuilder = StringBuilder()
        var matchedAny = false
        for (match in PART_OBJECT_REGEX.findAll(rawJson)) {
            matchedAny = true
            val objText = match.value
            if (THOUGHT_TRUE_REGEX.containsMatchIn(objText)) continue
            val rawText = match.groupValues[1]
            deltaBuilder.append(unescapeJsonString(rawText))
        }
        if (!matchedAny) return null
        return SseChunkResult(visibleDelta = deltaBuilder.toString())
    }

    private fun unescapeJsonString(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                when (val next = raw[i + 1]) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'u' -> if (i + 5 < raw.length) {
                        val hex = raw.substring(i + 2, i + 6)
                        val code = hex.toIntOrNull(16)
                        if (code != null) {
                            sb.append(code.toChar())
                            i += 4
                        }
                    }
                    else -> sb.append(next)
                }
                i += 2
            } else {
                sb.append(c)
                i += 1
            }
        }
        return sb.toString()
    }

    class Accumulator {
        private val textBuilder = StringBuilder()
        private val sources = LinkedHashSet<String>()

        fun append(chunk: SseChunkResult): String {
            if (chunk.visibleDelta.isNotEmpty()) {
                textBuilder.append(chunk.visibleDelta)
            }
            for (s in chunk.groundingSources) {
                if (sources.size < 5) sources.add(s)
            }
            return textBuilder.toString()
        }

        fun currentText(): String = textBuilder.toString()
        fun currentSources(): List<String> = sources.toList()
    }
}
