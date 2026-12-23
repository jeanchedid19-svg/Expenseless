package com.expenseless.app.domain.statement

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Pure Kotlin line parser extracting draft statement rows from OCR'd bank PDF text.
 */
object BankPdfLineParser {

    private val datePrefixRegex = Regex("^(\\d{2}[/.-]\\d{2}[/.-]\\d{4}|\\d{4}-\\d{2}-\\d{2})\\s+(.+?)\\s+([+-]?\\d{1,3}(?:[ .\\u00A0]\\d{3})*[.,]\\d{2})\\s*€?$")
    private val closingBalanceRegex = Regex("(?:solde|closing|balance|nouveau solde)[^0-9+-]*([+-]?\\d{1,3}(?:[ .\\u00A0]\\d{3})*[.,]\\d{2})", RegexOption.IGNORE_CASE)

    fun parseLines(rawText: String): ParsedStatement {
        val rows = mutableListOf<ParsedStatementRow>()
        var closingBalance: Double? = null

        rawText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            closingBalanceRegex.find(line)?.let { m ->
                closingBalance = normalizeAmount(m.groupValues[1])
            }
            val match = datePrefixRegex.find(line) ?: return@forEach
            val date = parseDate(match.groupValues[1]) ?: return@forEach
            val label = match.groupValues[2].trim()
            val amount = normalizeAmount(match.groupValues[3]) ?: return@forEach
            rows.add(
                ParsedStatementRow(
                    dateEpochDay = date.toEpochDay(),
                    amount = -amount,
                    merchant = label,
                    memo = "PDF OCR draft",
                    externalFitId = "pdf_${date.toEpochDay()}_${label.hashCode()}_$amount",
                    rawLine = line
                )
            )
        }
        return ParsedStatement(
            format = StatementFormat.PDF,
            rows = rows,
            closingBalance = closingBalance
        )
    }

    private fun parseDate(raw: String): LocalDate? {
        val patterns = listOf("dd/MM/yyyy", "dd-MM-yyyy", "dd.MM.yyyy", "yyyy-MM-dd")
        for (p in patterns) {
            try {
                return LocalDate.parse(raw, DateTimeFormatter.ofPattern(p))
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun normalizeAmount(raw: String): Double? {
        val cleaned = raw.replace("\u00A0", "").replace(" ", "").replace(",", ".")
        return cleaned.toDoubleOrNull()
    }
}
