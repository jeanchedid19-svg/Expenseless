package com.expenseless.app.domain.statement

import java.time.LocalDate

/**
 * Pure Kotlin Quicken Interchange Format (QIF) statement parser.
 * Zero `android.*` imports.
 */
object QifStatementParser {

    fun parse(content: String): ParsedStatement {
        val rows = mutableListOf<ParsedStatementRow>()
        var dateEpochDay: Long? = null
        var amount: Double? = null
        var payee = ""
        var memo = ""
        var refNumber: String? = null

        fun flush() {
            val d = dateEpochDay
            val a = amount
            if (d != null && a != null) {
                rows.add(
                    ParsedStatementRow(
                        dateEpochDay = d,
                        amount = -a, // QIF negative = outflow -> Expenseless positive expense
                        merchant = payee.ifBlank { memo.ifBlank { "Bank Transaction" } },
                        memo = if (memo != payee) memo else "",
                        externalFitId = refNumber?.takeIf { it.isNotBlank() }
                    )
                )
            }
            dateEpochDay = null
            amount = null
            payee = ""
            memo = ""
            refNumber = null
        }

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("!")) return@forEach
            when (line.first()) {
                '^' -> flush()
                'D' -> dateEpochDay = parseQifDate(line.substring(1).trim())
                'T' -> amount = parseQifAmount(line.substring(1).trim())
                'P' -> payee = line.substring(1).trim()
                'M' -> memo = line.substring(1).trim()
                'N' -> refNumber = line.substring(1).trim()
            }
        }
        flush()

        return ParsedStatement(
            format = StatementFormat.QIF,
            rows = rows
        )
    }

    private fun parseQifAmount(raw: String): Double? {
        val cleaned = raw.replace(" ", "").replace("\u00A0", "")
        val normalized = when {
            cleaned.contains(',') && cleaned.contains('.') -> {
                if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                    cleaned.replace(".", "").replace(",", ".")
                } else {
                    cleaned.replace(",", "")
                }
            }
            cleaned.contains(',') -> cleaned.replace(",", ".")
            else -> cleaned
        }
        return normalized.toDoubleOrNull()
    }

    private fun parseQifDate(raw: String): Long? {
        val cleaned = raw.replace("'", "/").replace("-", "/")
        val parts = cleaned.split("/").mapNotNull { it.trim().toIntOrNull() }
        if (parts.size != 3) return null
        return runCatching {
            val (day, month, yearRaw) = if (parts[0] > 12) {
                Triple(parts[0], parts[1], parts[2])
            } else if (parts[1] > 12) {
                Triple(parts[1], parts[0], parts[2])
            } else {
                // Default to DD/MM/YYYY for European statements
                Triple(parts[0], parts[1], parts[2])
            }
            val year = when {
                yearRaw < 100 -> 2000 + yearRaw
                else -> yearRaw
            }
            LocalDate.of(year, month, day).toEpochDay()
        }.getOrNull()
    }
}
