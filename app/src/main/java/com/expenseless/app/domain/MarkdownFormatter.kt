package com.expenseless.app.domain

data class MarkdownSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val code: Boolean = false,
    val strikethrough: Boolean = false,
    val linkUrl: String? = null
)

sealed class MarkdownBlock {
    data class Heading(val level: Int, val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class Paragraph(val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class BulletItem(val indentLevel: Int, val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class NumberedItem(val number: String, val indentLevel: Int, val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class Quote(val spans: List<MarkdownSpan>) : MarkdownBlock()
    data class CodeBlock(val language: String?, val code: String) : MarkdownBlock()
    data class Table(
        val headers: List<List<MarkdownSpan>>,
        val rows: List<List<List<MarkdownSpan>>>
    ) : MarkdownBlock()

    data object Divider : MarkdownBlock()
}

object MarkdownFormatter {

    private val orderedItemRegex = Regex("""^(\d{1,3})[.)]\s+(.*)$""")
    private val escapedCharSet = setOf('*', '_', '`', '[', ']', '\\', '~')

    fun parseBlocks(rawMarkdown: String): List<MarkdownBlock> {
        val normalized = rawMarkdown
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        if (normalized.isBlank()) return emptyList()

        val lines = normalized.split('\n')
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0

        while (i < lines.size) {
            val rawLine = lines[i]
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // 1. Fenced code block
            if (trimmed.startsWith("```")) {
                val language = trimmed.removePrefix("```").trim().takeIf { it.isNotEmpty() }
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size && lines[i].trim().startsWith("```")) {
                    i++
                }
                blocks.add(
                    MarkdownBlock.CodeBlock(
                        language = language,
                        code = codeLines.joinToString("\n")
                    )
                )
                continue
            }

            // 2. Horizontal rule
            if (isHorizontalRule(trimmed)) {
                blocks.add(MarkdownBlock.Divider)
                i++
                continue
            }

            // 3. Heading
            val heading = parseHeadingLine(trimmed)
            if (heading != null) {
                blocks.add(heading)
                i++
                continue
            }

            // 4. Pipe table
            if (looksLikeTableRow(trimmed) && i + 1 < lines.size && isTableSeparatorLine(lines[i + 1].trim())) {
                val headers = splitTableCells(trimmed).map { parseInlineSpans(it) }
                i += 2
                val rows = mutableListOf<List<List<MarkdownSpan>>>()
                while (i < lines.size) {
                    val rowTrimmed = lines[i].trim()
                    if (rowTrimmed.isEmpty() || !looksLikeTableRow(rowTrimmed)) break
                    val rawCells = splitTableCells(rowTrimmed).map { parseInlineSpans(it) }.toMutableList()
                    while (rawCells.size < headers.size) {
                        rawCells.add(emptyList())
                    }
                    rows.add(
                        if (rawCells.size > headers.size && headers.isNotEmpty()) {
                            rawCells.take(headers.size)
                        } else {
                            rawCells
                        }
                    )
                    i++
                }
                if (headers.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Table(headers = headers, rows = rows))
                    continue
                }
            }

            // 5. Blockquote
            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size) {
                    val qt = lines[i].trim()
                    if (!qt.startsWith(">")) break
                    val stripped = qt.removePrefix(">").let {
                        if (it.startsWith(" ")) it.substring(1) else it
                    }
                    quoteLines.add(stripped)
                    i++
                }
                val content = quoteLines.joinToString("\n").trim()
                if (content.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Quote(parseInlineSpans(content)))
                }
                continue
            }

            // 6. Unordered bullet
            val bullet = parseUnorderedBullet(rawLine)
            if (bullet != null) {
                blocks.add(bullet)
                i++
                continue
            }

            // 7. Numbered list item
            val numbered = parseOrderedItem(rawLine)
            if (numbered != null) {
                blocks.add(numbered)
                i++
                continue
            }

            // 8. Paragraph (preserve intentional single line breaks)
            val paragraphLines = mutableListOf<String>()
            while (i < lines.size) {
                val candidate = lines[i]
                val candidateTrimmed = candidate.trim()
                if (candidateTrimmed.isEmpty()) break
                if (paragraphLines.isNotEmpty() && isBlockStarter(lines, i)) break
                paragraphLines.add(candidate.trimEnd())
                i++
            }
            if (paragraphLines.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(parseInlineSpans(paragraphLines.joinToString("\n"))))
            }
        }

        return blocks
    }

    fun parseInlineSpans(input: String): List<MarkdownSpan> {
        if (input.isEmpty()) return emptyList()
        val spans = mutableListOf<MarkdownSpan>()
        parseInlineInto(
            input = input,
            bold = false,
            italic = false,
            strikethrough = false,
            linkUrl = null,
            out = spans
        )
        return coalescePlainSpans(spans)
    }

    private fun parseInlineInto(
        input: String,
        bold: Boolean,
        italic: Boolean,
        strikethrough: Boolean,
        linkUrl: String?,
        out: MutableList<MarkdownSpan>
    ) {
        val plainBuffer = StringBuilder()
        var idx = 0

        fun flushPlain() {
            if (plainBuffer.isNotEmpty()) {
                appendSpanMerged(
                    out,
                    MarkdownSpan(
                        text = plainBuffer.toString(),
                        bold = bold,
                        italic = italic,
                        code = false,
                        strikethrough = strikethrough,
                        linkUrl = linkUrl
                    )
                )
                plainBuffer.setLength(0)
            }
        }

        while (idx < input.length) {
            val ch = input[idx]

            // Escape sequence
            if (ch == '\\' && idx + 1 < input.length && input[idx + 1] in escapedCharSet) {
                plainBuffer.append(input[idx + 1])
                idx += 2
                continue
            }

            // Inline code `...`
            if (ch == '`') {
                val closeIdx = input.indexOf('`', startIndex = idx + 1)
                if (closeIdx > idx + 1) {
                    flushPlain()
                    appendSpanMerged(
                        out,
                        MarkdownSpan(
                            text = input.substring(idx + 1, closeIdx),
                            bold = bold,
                            italic = italic,
                            code = true,
                            strikethrough = strikethrough,
                            linkUrl = linkUrl
                        )
                    )
                    idx = closeIdx + 1
                    continue
                }
            }

            // Link [label](url)
            if (ch == '[') {
                val parsedLink = tryParseLink(input, idx)
                if (parsedLink != null) {
                    flushPlain()
                    parseInlineInto(
                        input = parsedLink.label,
                        bold = bold,
                        italic = italic,
                        strikethrough = strikethrough,
                        linkUrl = parsedLink.url,
                        out = out
                    )
                    idx = parsedLink.endIndexExclusive
                    continue
                }
            }

            // Bold + Italic ***...***
            if (input.startsWith("***", idx)) {
                val closeIdx = findClosingMultiDelimiter(input, idx + 3, "***")
                if (closeIdx != -1) {
                    flushPlain()
                    parseInlineInto(
                        input = input.substring(idx + 3, closeIdx),
                        bold = true,
                        italic = true,
                        strikethrough = strikethrough,
                        linkUrl = linkUrl,
                        out = out
                    )
                    idx = closeIdx + 3
                    continue
                }
            }

            // Bold **...** or __...__
            if (input.startsWith("**", idx) || input.startsWith("__", idx)) {
                val delim = input.substring(idx, idx + 2)
                val closeIdx = findClosingMultiDelimiter(input, idx + 2, delim)
                if (closeIdx != -1) {
                    flushPlain()
                    parseInlineInto(
                        input = input.substring(idx + 2, closeIdx),
                        bold = true,
                        italic = italic,
                        strikethrough = strikethrough,
                        linkUrl = linkUrl,
                        out = out
                    )
                    idx = closeIdx + 2
                    continue
                }
            }

            // Strikethrough ~~...~~
            if (input.startsWith("~~", idx)) {
                val closeIdx = findClosingMultiDelimiter(input, idx + 2, "~~")
                if (closeIdx != -1) {
                    flushPlain()
                    parseInlineInto(
                        input = input.substring(idx + 2, closeIdx),
                        bold = bold,
                        italic = italic,
                        strikethrough = true,
                        linkUrl = linkUrl,
                        out = out
                    )
                    idx = closeIdx + 2
                    continue
                }
            }

            // Italic *...*
            if (ch == '*' && !input.startsWith("**", idx)) {
                val closeIdx = findClosingSingleAsterisk(input, idx + 1)
                if (closeIdx != -1) {
                    flushPlain()
                    parseInlineInto(
                        input = input.substring(idx + 1, closeIdx),
                        bold = bold,
                        italic = true,
                        strikethrough = strikethrough,
                        linkUrl = linkUrl,
                        out = out
                    )
                    idx = closeIdx + 1
                    continue
                }
            }

            // Italic _..._ on word boundaries (preserves snake_case identifiers)
            if (ch == '_' && !input.startsWith("__", idx) && isUnderscoreOpenerValid(input, idx)) {
                val closeIdx = findClosingSingleUnderscore(input, idx + 1)
                if (closeIdx != -1) {
                    flushPlain()
                    parseInlineInto(
                        input = input.substring(idx + 1, closeIdx),
                        bold = bold,
                        italic = true,
                        strikethrough = strikethrough,
                        linkUrl = linkUrl,
                        out = out
                    )
                    idx = closeIdx + 1
                    continue
                }
            }

            plainBuffer.append(ch)
            idx++
        }

        flushPlain()
    }

    private data class ParsedLink(val label: String, val url: String, val endIndexExclusive: Int)

    private fun tryParseLink(input: String, startIdx: Int): ParsedLink? {
        var idx = startIdx + 1
        while (idx < input.length) {
            val c = input[idx]
            if (c == '\\' && idx + 1 < input.length) {
                idx += 2
                continue
            }
            if (c == '\n') return null
            if (c == ']') break
            idx++
        }
        if (idx >= input.length || input[idx] != ']') return null
        if (idx + 1 >= input.length || input[idx + 1] != '(') return null

        val label = input.substring(startIdx + 1, idx)
        if (label.isEmpty()) return null

        val urlStart = idx + 2
        val closeParen = input.indexOf(')', startIndex = urlStart)
        if (closeParen == -1) return null
        val url = input.substring(urlStart, closeParen).trim()
        if (url.isEmpty() || url.contains('\n')) return null

        return ParsedLink(label = label, url = url, endIndexExclusive = closeParen + 1)
    }

    private fun findClosingMultiDelimiter(input: String, searchFrom: Int, delimiter: String): Int {
        if (searchFrom >= input.length) return -1
        if (input[searchFrom].isWhitespace()) return -1
        var idx = searchFrom
        while (idx <= input.length - delimiter.length) {
            if (input[idx] == '\\' && idx + 1 < input.length) {
                idx += 2
                continue
            }
            if (input.startsWith(delimiter, idx)) {
                if (idx > searchFrom && !input[idx - 1].isWhitespace()) {
                    return idx
                }
            }
            idx++
        }
        return -1
    }

    private fun findClosingSingleAsterisk(input: String, searchFrom: Int): Int {
        if (searchFrom >= input.length) return -1
        if (input[searchFrom].isWhitespace()) return -1
        var idx = searchFrom
        while (idx < input.length) {
            val c = input[idx]
            if (c == '\\' && idx + 1 < input.length) {
                idx += 2
                continue
            }
            if (c == '*') {
                if (idx + 1 < input.length && input[idx + 1] == '*') {
                    idx += 2
                    continue
                }
                if (idx > searchFrom && !input[idx - 1].isWhitespace()) {
                    return idx
                }
            }
            idx++
        }
        return -1
    }

    private fun isUnderscoreOpenerValid(input: String, openerIdx: Int): Boolean {
        if (openerIdx + 1 >= input.length) return false
        if (input[openerIdx + 1].isWhitespace()) return false
        val prevIsWord = openerIdx > 0 && input[openerIdx - 1].isLetterOrDigit()
        return !prevIsWord
    }

    private fun findClosingSingleUnderscore(input: String, searchFrom: Int): Int {
        var idx = searchFrom
        while (idx < input.length) {
            val c = input[idx]
            if (c == '\\' && idx + 1 < input.length) {
                idx += 2
                continue
            }
            if (c == '_') {
                if (idx + 1 < input.length && input[idx + 1] == '_') {
                    idx += 2
                    continue
                }
                val nextIsWord = idx + 1 < input.length && input[idx + 1].isLetterOrDigit()
                if (!nextIsWord && idx > searchFrom && !input[idx - 1].isWhitespace()) {
                    return idx
                }
            }
            idx++
        }
        return -1
    }

    private fun appendSpanMerged(target: MutableList<MarkdownSpan>, next: MarkdownSpan) {
        if (next.text.isEmpty()) return
        val last = target.lastOrNull()
        if (last != null &&
            last.bold == next.bold &&
            last.italic == next.italic &&
            last.code == next.code &&
            last.strikethrough == next.strikethrough &&
            last.linkUrl == next.linkUrl
        ) {
            target[target.lastIndex] = last.copy(text = last.text + next.text)
        } else {
            target.add(next)
        }
    }

    private fun coalescePlainSpans(spans: List<MarkdownSpan>): List<MarkdownSpan> {
        if (spans.size <= 1) return spans
        val result = mutableListOf<MarkdownSpan>()
        for (span in spans) {
            appendSpanMerged(result, span)
        }
        return result
    }

    private fun isBlockStarter(lines: List<String>, index: Int): Boolean {
        val raw = lines[index]
        val trimmed = raw.trim()
        return trimmed.startsWith("```") ||
            isHorizontalRule(trimmed) ||
            parseHeadingLine(trimmed) != null ||
            trimmed.startsWith(">") ||
            parseUnorderedBullet(raw) != null ||
            parseOrderedItem(raw) != null ||
            (looksLikeTableRow(trimmed) && index + 1 < lines.size && isTableSeparatorLine(lines[index + 1].trim()))
    }

    private fun isHorizontalRule(trimmed: String): Boolean {
        if (trimmed.length < 3) return false
        val noSpaces = trimmed.replace(" ", "")
        if (noSpaces.length < 3) return false
        val first = noSpaces[0]
        if (first != '-' && first != '*' && first != '_') return false
        return noSpaces.all { it == first }
    }

    private fun parseHeadingLine(trimmed: String): MarkdownBlock.Heading? {
        var hashes = 0
        while (hashes < trimmed.length && hashes < 6 && trimmed[hashes] == '#') {
            hashes++
        }
        if (hashes == 0) return null
        if (hashes < trimmed.length && trimmed[hashes] != ' ' && trimmed[hashes] != '\t') return null
        var content = trimmed.substring(hashes).trim()
        // Strip optional closing ### markers preceded by whitespace
        val strippedClosing = content.trimEnd('#').let { withoutHashes ->
            if (withoutHashes.length < content.length && withoutHashes.endsWith(" ")) {
                withoutHashes.trimEnd()
            } else {
                content
            }
        }
        content = strippedClosing
        if (content.isEmpty()) return null
        return MarkdownBlock.Heading(
            level = hashes.coerceIn(1, 4),
            spans = parseInlineSpans(content)
        )
    }

    private fun parseUnorderedBullet(rawLine: String): MarkdownBlock.BulletItem? {
        val firstNonSpace = rawLine.indexOfFirst { it != ' ' && it != '\t' }
        if (firstNonSpace == -1) return null
        val afterIndent = rawLine.substring(firstNonSpace)
        val hasMarker = (afterIndent.startsWith("- ") ||
            afterIndent.startsWith("* ") ||
            afterIndent.startsWith("• ") ||
            afterIndent.startsWith("-\t") ||
            afterIndent.startsWith("*\t") ||
            afterIndent.startsWith("•\t"))
        if (!hasMarker) return null

        val indentLevel = if (firstNonSpace >= 2 || rawLine.startsWith("\t")) 1 else 0
        val content = afterIndent.substring(2).trimStart()
        return MarkdownBlock.BulletItem(
            indentLevel = indentLevel,
            spans = parseInlineSpans(content)
        )
    }

    private fun parseOrderedItem(rawLine: String): MarkdownBlock.NumberedItem? {
        val firstNonSpace = rawLine.indexOfFirst { it != ' ' && it != '\t' }
        if (firstNonSpace == -1) return null
        val afterIndent = rawLine.substring(firstNonSpace)
        val match = orderedItemRegex.matchEntire(afterIndent) ?: return null
        val indentLevel = if (firstNonSpace >= 2 || rawLine.startsWith("\t")) 1 else 0
        val number = match.groupValues[1]
        val content = match.groupValues[2].trimStart()
        return MarkdownBlock.NumberedItem(
            number = number,
            indentLevel = indentLevel,
            spans = parseInlineSpans(content)
        )
    }

    private fun looksLikeTableRow(trimmed: String): Boolean =
        trimmed.contains('|') && trimmed.replace("|", "").trim().isNotEmpty()

    private fun isTableSeparatorLine(trimmed: String): Boolean {
        if (!trimmed.contains('|') || !trimmed.contains('-')) return false
        val cells = splitTableCells(trimmed)
        if (cells.isEmpty()) return false
        return cells.all { cell ->
            val clean = cell.trim()
            clean.isNotEmpty() &&
                clean.count { it == '-' } >= 1 &&
                clean.all { it == '-' || it == ':' }
        }
    }

    private fun splitTableCells(trimmed: String): List<String> {
        var core = trimmed.trim()
        if (core.startsWith("|")) core = core.substring(1)
        if (core.endsWith("|")) core = core.substring(0, core.length - 1)
        if (core.isEmpty()) return emptyList()
        return core.split('|').map { it.trim() }
    }
}
