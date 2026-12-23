package com.expenseless.app.domain.statement

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * Pure Kotlin CSV statement mapper with presets for BoursoBank, SG, Revolut, AMEX, and custom columns.
 * Zero `android.*` imports so it stays 100% JVM-testable.
 */
object StatementColumnMapper {

    data class ColumnMapping(
        val delimiter: Char = ';',
        val dateCol: Int = 0,
        val labelCol: Int = 1,
        val amountCol: Int = 2,
        val invertSign: Boolean = false,
        val hasHeader: Boolean = true
    )

    fun mappingForPreset(preset: BankPreset, headerLine: String = ""): ColumnMapping {
        return when (preset) {
            BankPreset.BOURSOBANK -> ColumnMapping(delimiter = ';', dateCol = 0, labelCol = 2, amountCol = 6, invertSign = false)
            BankPreset.SG -> ColumnMapping(delimiter = ';', dateCol = 0, labelCol = 2, amountCol = 3, invertSign = false)
            BankPreset.REVOLUT -> ColumnMapping(delimiter = ',', dateCol = 2, labelCol = 4, amountCol = 5, invertSign = false)
            BankPreset.AMEX -> ColumnMapping(delimiter = ',', dateCol = 0, labelCol = 1, amountCol = 2, invertSign = true)
            BankPreset.AUTO, BankPreset.CUSTOM -> detectFromHeader(headerLine)
        }
    }

    fun detectFromHeader(headerLine: String): ColumnMapping {
        val delimiter = if (headerLine.count { it == ';' } >= headerLine.count { it == ',' }) ';' else ','
        val cols = splitCsvLine(headerLine, delimiter).map { it.trim().lowercase() }
        val dateCol = cols.indexOfFirst { it.contains("date") }.takeIf { it >= 0 } ?: 0
        val labelCol = cols.indexOfFirst {
            it.contains("label") || it.contains("libell") || it.contains("description") || it.contains("merchant")
        }.takeIf { it >= 0 } ?: 1
        val amountCol = cols.indexOfFirst {
            it.contains("amount") || it.contains("montant")
        }.takeIf { it >= 0 } ?: (cols.size - 1).coerceAtLeast(2)
        return ColumnMapping(delimiter = delimiter, dateCol = dateCol, labelCol = labelCol, amountCol = amountCol)
    }

    fun parseCsv(
        csvText: String,
        preset: BankPreset = BankPreset.AUTO,
        customMapping: ColumnMapping? = null
    ): ParsedStatement {
        val lines = csvText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) {
            return ParsedStatement(format = StatementFormat.CSV, rows = emptyList())
        }
        val mapping = customMapping ?: mappingForPreset(preset, lines.first())
        val dataLines = if (mapping.hasHeader && lines.size > 1) lines.drop(1) else lines

        val rows = dataLines.mapNotNull { line ->
            val cols = splitCsvLine(line, mapping.delimiter)
            if (cols.size <= maxOf(mapping.dateCol, mapping.labelCol, mapping.amountCol)) return@mapNotNull null
            val date = parseFlexibleDate(cols[mapping.dateCol]) ?: return@mapNotNull null
            val rawAmt = parseFlexibleAmount(cols[mapping.amountCol]) ?: return@mapNotNull null
            val amount = if (mapping.invertSign) -rawAmt else rawAmt
            val label = cols[mapping.labelCol].trim().ifEmpty { "Statement entry" }
            // Expenseless stores expenses as positive numbers and refunds/income as negative
            ParsedStatementRow(
                dateEpochDay = date.toEpochDay(),
                amount = -amount,
                merchant = label,
                memo = "",
                externalFitId = "csv_${date.toEpochDay()}_${label.hashCode()}_${abs(amount)}",
                rawLine = line
            )
        }
        return ParsedStatement(format = StatementFormat.CSV, rows = rows)
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString().trim())
        return result
    }

    private fun parseFlexibleDate(raw: String): LocalDate? {
        val cleaned = raw.trim().substringBefore(" ").substringBefore("T")
        val patterns = listOf("yyyy-MM-dd", "dd/MM/yyyy", "dd-MM-yyyy", "MM/dd/yyyy", "dd.MM.yyyy")
        for (pattern in patterns) {
            try {
                return LocalDate.parse(cleaned, DateTimeFormatter.ofPattern(pattern))
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun parseFlexibleAmount(raw: String): Double? {
        val cleaned = raw
            .replace("\u00A0", "")
            .replace(" ", "")
            .replace("€", "")
            .replace("$", "")
            .replace("£", "")
            .trim()
        if (cleaned.isEmpty()) return null
        val normalized = if (cleaned.contains(",") && cleaned.contains(".")) {
            if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                cleaned.replace(".", "").replace(",", ".")
            } else {
                cleaned.replace(",", "")
            }
        } else {
            cleaned.replace(",", ".")
        }
        return normalized.toDoubleOrNull()
    }
}
