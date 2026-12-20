package com.expenseless.app.domain.statement

import java.time.LocalDate

/**
 * Pure Kotlin OFX v1 (SGML) & v2 (XML) statement parser.
 * Zero `android.*` imports.
 */
object OfxStatementParser {

    fun parse(content: String): ParsedStatement {
        val rows = mutableListOf<ParsedStatementRow>()
        val blockRegex = Regex("<STMTTRN>(.*?)(?:</STMTTRN>|(?=<STMTTRN>)|(?=</BANKTRANLIST>))", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

        blockRegex.findAll(content).forEach { match ->
            val block = match.groupValues[1]
            val fitId = extractTag(block, "FITID")?.takeIf { it.isNotBlank() }
            val dtPosted = extractTag(block, "DTPOSTED")
            val trnAmtRaw = extractTag(block, "TRNAMT")?.replace(",", ".")
            val name = extractTag(block, "NAME").orEmpty().trim()
            val memo = extractTag(block, "MEMO").orEmpty().trim()

            val dateEpochDay = parseOfxDate(dtPosted) ?: return@forEach
            val signedBankAmount = trnAmtRaw?.toDoubleOrNull() ?: return@forEach

            // Expenseless convention: positive = expense, negative = credit/refund
            val expenselessAmount = -signedBankAmount
            val merchant = name.ifBlank { memo.ifBlank { "Bank Transaction" } }

            rows.add(
                ParsedStatementRow(
                    dateEpochDay = dateEpochDay,
                    amount = expenselessAmount,
                    merchant = merchant,
                    memo = if (memo != merchant) memo else "",
                    externalFitId = fitId,
                    rawLine = block.trim().take(240)
                )
            )
        }

        val ledgerBlock = Regex("<LEDGERBAL>(.*?)(?:</LEDGERBAL>|(?=<AVAILBAL>)|(?=</STMTRS>))", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(content)?.groupValues?.getOrNull(1)
        val closingBalance = ledgerBlock?.let { extractTag(it, "BALAMT")?.replace(",", ".")?.toDoubleOrNull() }

        return ParsedStatement(
            format = StatementFormat.OFX,
            rows = rows,
            closingBalance = closingBalance
        )
    }

    private fun extractTag(block: String, tagName: String): String? {
        val xmlRegex = Regex("<$tagName>(.*?)</$tagName>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        xmlRegex.find(block)?.groupValues?.getOrNull(1)?.let { return it.trim() }

        val sgmlRegex = Regex("<$tagName>([^<\\r\\n]+)", RegexOption.IGNORE_CASE)
        return sgmlRegex.find(block)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun parseOfxDate(raw: String?): Long? {
        val digits = raw?.filter { it.isDigit() } ?: return null
        if (digits.length < 8) return null
        return runCatching {
            val year = digits.substring(0, 4).toInt()
            val month = digits.substring(4, 6).toInt()
            val day = digits.substring(6, 8).toInt()
            LocalDate.of(year, month, day).toEpochDay()
        }.getOrNull()
    }
}
