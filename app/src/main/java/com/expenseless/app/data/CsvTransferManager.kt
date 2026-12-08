package com.expenseless.app.data

import com.expenseless.app.domain.TripClusterCalculator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class CsvImportResult(
    val importedTransactions: List<TransactionEntity>,
    val newCards: List<CardEntity>,
    val newCategories: List<CategoryEntity>,
    val skippedRows: Int
)

object CsvTransferManager {

    private val dateFormatters = listOf(
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("d/M/yyyy"),
        DateTimeFormatter.ofPattern("dd/MM/yy"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy")
    )

    fun parseCsv(
        csvContent: String,
        existingCards: List<CardEntity>,
        existingCategories: List<CategoryEntity>
    ): CsvImportResult {
        val lines = csvContent
            .replace("\uFEFF", "") // Strip UTF-8 BOM if present
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (lines.isEmpty()) {
            return CsvImportResult(emptyList(), emptyList(), emptyList(), 0)
        }

        val delimiter = detectDelimiter(lines.first())
        val firstRow = splitCsvLine(lines.first(), delimiter)

        // Check whether first row is a header row or data row
        val hasHeader = parseDate(firstRow.firstOrNull().orEmpty()) == null &&
            firstRow.any { cell ->
                val lower = cell.lowercase(Locale.ROOT)
                lower.contains("date") || lower.contains("amount") ||
                    lower.contains("montant") || lower.contains("place") ||
                    lower.contains("merchant") || lower.contains("card") ||
                    lower.contains("carte") || lower.contains("category")
            }

        val colMap = if (hasHeader) {
            detectColumnIndices(firstRow)
        } else {
            ColumnIndices()
        }

        val cardsByName = existingCards.associateBy { it.name.lowercase(Locale.ROOT) }.toMutableMap()
        val categoriesByName = existingCategories.associateBy { it.name.lowercase(Locale.ROOT) }.toMutableMap()
        val newCards = mutableListOf<CardEntity>()
        val newCategories = mutableListOf<CategoryEntity>()
        val transactions = mutableListOf<TransactionEntity>()
        var skippedRows = 0

        val dataLines = if (hasHeader) lines.drop(1) else lines

        for (line in dataLines) {
            val cols = splitCsvLine(line, delimiter)
            if (cols.size < 2) {
                skippedRows++
                continue
            }

            val dateStr = cols.getOrNull(colMap.dateIndex).orEmpty()
            val parsedDate = parseDate(dateStr)
            val amountStr = cols.getOrNull(colMap.amountIndex).orEmpty()
            val parsedAmount = parseAmount(amountStr)

            if (parsedDate == null || parsedAmount == null) {
                skippedRows++
                continue
            }

            val place = cols.getOrNull(colMap.placeIndex)?.trim().orEmpty().ifEmpty { "Expense" }
            val rawComments = cols.getOrNull(colMap.commentsIndex)?.trim().orEmpty()
val rawCardName = cols.getOrNull(colMap.cardIndex)?.trim().orEmpty().ifEmpty {
                existingCards.firstOrNull()?.name ?: "Debit Card"
            }
            val rawCategoryName = cols.getOrNull(colMap.categoryIndex)?.trim().orEmpty().ifEmpty {
                if (parsedAmount < 0.0) {
                    existingCategories.firstOrNull { it.id == "cat_ndf" }?.name ?: "Work & Reimbursable"
                } else {
                    existingCategories.firstOrNull { it.id == "cat_shopping" }?.name ?: "Shopping"
                }
            }

            // Resolve or create Card
            val cardKey = rawCardName.lowercase(Locale.ROOT)
            val card = cardsByName[cardKey] ?: run {
                val created = CardEntity(
                    id = "card_" + cardKey.replace(Regex("[^a-z0-9]"), "_"),
                    name = rawCardName,
                    colorHex = "#A1A1AA",
                    type = "CREDIT"
                )
                cardsByName[cardKey] = created
                newCards.add(created)
                created
            }

            // Resolve or create Category
            val categoryKey = rawCategoryName.lowercase(Locale.ROOT)
            val category = categoriesByName[categoryKey] ?: run {
                val created = CategoryEntity(
                    id = "cat_" + categoryKey.replace(Regex("[^a-z0-9]"), "_"),
                    name = rawCategoryName,
                    iconName = "Category",
                    colorHex = "#A1A1AA"
                )
                categoriesByName[categoryKey] = created
                newCategories.add(created)
                created
            }

            val isNdf = parsedAmount < 0.0 ||
                category.id == "cat_ndf" ||
                category.name.equals("NDF", ignoreCase = true) ||
                category.name.equals("Work & Reimbursable", ignoreCase = true)
            val ndfStatus = when {
                !isNdf -> "NONE"
                parsedAmount < 0.0 -> "REFUND"
                else -> "OPEN"
            }

            val inferredTripTag = TripClusterCalculator.inferTripTag(place, rawComments)

            transactions.add(
                TransactionEntity(
                    dateEpochDay = parsedDate.toEpochDay(),
                    place = place,
                    comments = rawComments,
                    amount = parsedAmount,
                    cardId = card.id,
                    categoryId = category.id,
                    isNdf = isNdf,
                    tripTag = inferredTripTag,
                    ndfStatus = ndfStatus
                )
            )
        }

        return CsvImportResult(
            importedTransactions = transactions,
            newCards = newCards,
            newCategories = newCategories,
            skippedRows = skippedRows
        )
    }

    fun exportToCsv(transactions: List<TransactionWithDetails>): String {
        val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        val sb = StringBuilder()
        sb.appendLine("Date;Place;Comments;Amount;Card;Category")
        for (item in transactions) {
            val t = item.transaction
            val dateStr = t.localDate.format(formatter)
            val place = escapeCsvField(t.place)
            val comments = escapeCsvField(t.comments)
            val amountStr = String.format(Locale.US, "%.2f", t.amount)
            val cardName = escapeCsvField(item.card?.name ?: "Other")
            val categoryName = escapeCsvField(item.category?.name ?: "Uncategorized")
            sb.appendLine("$dateStr;$place;$comments;$amountStr;$cardName;$categoryName")
        }
        return sb.toString()
    }

    fun exportNdfReportToCsv(transactions: List<TransactionWithDetails>): String {
        val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        val sb = StringBuilder()
        sb.appendLine("Date;Merchant;Business Purpose;Amount;Card;Category;NDF Status")
        for (item in transactions) {
            val t = item.transaction
            val dateStr = t.localDate.format(formatter)
            val merchant = escapeCsvField(t.place)
            val purpose = escapeCsvField(t.comments.ifBlank { "Business expense" })
            val amountStr = String.format(Locale.US, "%.2f", t.amount)
            val cardName = escapeCsvField(item.card?.name ?: "Other")
            val categoryName = escapeCsvField(item.category?.name ?: "NDF")
            val status = escapeCsvField(t.ndfStatus)
            sb.appendLine("$dateStr;$merchant;$purpose;$amountStr;$cardName;$categoryName;$status")
        }
        return sb.toString()
    }

    fun generateSampleTemplateCsv(): String {
        return """
            Date;Place;Comments;Amount;Card;Category
            28/10/2026;Supermarket;Weekly groceries;65.00;AMEX;Groceries
            04/11/2026;Acme Corp;Expense report reimbursement;-75.00;SG;NDF
            10/11/2026;Food Delivery;Lunch order;16.50;Edenred;Dining & Uber Eats
        """.trimIndent() + "\n"
    }

    private fun escapeCsvField(value: String): String {
        return if (value.contains(";") || value.contains("\"") || value.contains("\n")) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private data class ColumnIndices(
        val dateIndex: Int = 0,
        val placeIndex: Int = 1,
        val commentsIndex: Int = 2,
        val amountIndex: Int = 3,
        val cardIndex: Int = 4,
        val categoryIndex: Int = 5
    )

    private fun detectColumnIndices(headers: List<String>): ColumnIndices {
        var dateIdx = 0
        var placeIdx = 1
        var commentsIdx = 2
        var amountIdx = 3
        var cardIdx = 4
        var categoryIdx = 5

        headers.forEachIndexed { index, raw ->
            val h = raw.lowercase(Locale.ROOT).trim()
            when {
                h.contains("date") -> dateIdx = index
                h.contains("place") || h.contains("merchant") || h.contains("lieu") || h.contains("enseigne") || h == "description" -> placeIdx = index
                h.contains("comment") || h.contains("note") || h.contains("detail") -> commentsIdx = index
                h.contains("amount") || h.contains("montant") || h.contains("price") || h.contains("prix") || h.contains("cost") || h.contains("total") -> amountIdx = index
                h.contains("card") || h.contains("carte") || h.contains("payment") || h.contains("paiement") -> cardIdx = index
                h.contains("categor") || h.contains("catégor") || h.contains("type") -> categoryIdx = index
            }
        }
        return ColumnIndices(dateIdx, placeIdx, commentsIdx, amountIdx, cardIdx, categoryIdx)
    }

    private fun detectDelimiter(headerLine: String): Char {
        val semicolons = headerLine.count { it == ';' }
        val commas = headerLine.count { it == ',' }
        val tabs = headerLine.count { it == '\t' }
        return when {
            tabs > semicolons && tabs > commas -> '\t'
            semicolons >= commas && semicolons > 0 -> ';'
            else -> ','
        }
    }

    internal fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString().trim())
        return result
    }

    internal fun parseDate(raw: String): LocalDate? {
        val cleaned = raw.trim().removeSurrounding("\"")
        if (cleaned.isEmpty()) return null
        for (formatter in dateFormatters) {
            try {
                return LocalDate.parse(cleaned, formatter)
            } catch (_: Exception) {
            }
        }
        return null
    }

    internal fun parseAmount(raw: String): Double? {
        val cleaned = raw
            .replace("€", "")
            .replace("$", "")
            .replace("£", "")
            .replace("\u00A0", "")
            .replace(" ", "")
            .trim()
            .removeSurrounding("\"")
        if (cleaned.isEmpty()) return null

        val isParenthesizedNegative = cleaned.startsWith("(") && cleaned.endsWith(")")
        val core = if (isParenthesizedNegative) cleaned.substring(1, cleaned.length - 1) else cleaned

        val normalized = when {
            core.contains(",") && core.contains(".") -> {
                if (core.lastIndexOf(',') > core.lastIndexOf('.')) {
                    core.replace(".", "").replace(",", ".")
                } else {
                    core.replace(",", "")
                }
            }
            core.contains(",") -> core.replace(",", ".")
            else -> core
        }

        val value = normalized.toDoubleOrNull() ?: return null
        return if (isParenthesizedNegative && value > 0) -value else value
    }
}
