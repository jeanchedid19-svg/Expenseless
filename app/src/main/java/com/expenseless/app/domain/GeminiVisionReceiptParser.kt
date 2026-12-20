package com.expenseless.app.domain

/**
 * Pure JVM validator/parser for structured receipt JSON returned by Gemini Vision.
 * Computes Edenred/Swile meal-voucher eligible vs personal split totals and guards
 * against hallucinated card/category IDs. Zero `android.*` or `org.json.*` stub dependencies.
 */
object GeminiVisionReceiptParser {

    data class ReceiptVatLine(
        val ratePercent: Double,
        val htAmount: Double,
        val vatAmount: Double
    )

    data class ReceiptLineItem(
        val name: String,
        val amount: Double,
        val mealVoucherEligible: Boolean
    )

    data class ParsedVisionReceipt(
        val merchant: String,
        val dateIso: String?,
        val totalTtc: Double,
        val totalHt: Double?,
        val totalVat: Double?,
        val vatLines: List<ReceiptVatLine>,
        val items: List<ReceiptLineItem>,
        val mealVoucherEligibleTotal: Double,
        val personalRemainderTotal: Double,
        val suggestedCardId: String?,
        val suggestedCategoryId: String?
    )

    private fun extractString(json: String, key: String): String? {
        val m = Regex(""""$key"\s*:\s*"((?:\\.|[^"\\])*)"""").find(json) ?: return null
        return m.groupValues[1].replace("\\\"", "\"").replace("\\\\", "\\").trim()
    }

    private fun extractDouble(json: String, key: String): Double? {
        val m = Regex(""""$key"\s*:\s*(-?\d+(?:\.\d+)?)""").find(json) ?: return null
        return m.groupValues[1].toDoubleOrNull()
    }

    private fun extractBoolean(json: String, key: String): Boolean {
        val m = Regex(""""$key"\s*:\s*(true|false)""").find(json) ?: return false
        return m.groupValues[1] == "true"
    }

    private fun extractArraySection(json: String, key: String): String? {
        val keyMatch = Regex(""""$key"\s*:\s*\[""").find(json) ?: return null
        val start = keyMatch.range.last
        var depth = 0
        for (i in start until json.length) {
            when (json[i]) {
                '[' -> depth++
                ']' -> {
                    depth--
                    if (depth == 0) return json.substring(start + 1, i)
                }
            }
        }
        return null
    }

    fun parseAndValidate(
        rawJson: String,
        validCardIds: Set<String>,
        validCategoryIds: Set<String>
    ): ParsedVisionReceipt? {
        val clean = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (clean.isEmpty()) return null

        val totalTtc = extractDouble(clean, "totalTtc") ?: return null
        if (!totalTtc.isFinite() || totalTtc <= 0.0 || totalTtc > 1_000_000.0) {
            return null
        }
        val merchant = extractString(clean, "merchant").orEmpty().ifBlank { "Receipt" }
        val dateIso = extractString(clean, "dateIso")?.takeIf { Regex("""^\d{4}-\d{2}-\d{2}$""").matches(it) }
        val totalHt = extractDouble(clean, "totalHt")?.takeIf { it.isFinite() && it >= 0.0 }
        val totalVat = extractDouble(clean, "totalVat")?.takeIf { it.isFinite() && it >= 0.0 }

        val objRegex = Regex("""\{[^{}]*\}""")
        val vatLines = mutableListOf<ReceiptVatLine>()
        extractArraySection(clean, "vatLines")?.let { section ->
            for (m in objRegex.findAll(section)) {
                val obj = m.value
                val rate = extractDouble(obj, "ratePercent") ?: continue
                val ht = extractDouble(obj, "htAmount") ?: 0.0
                val vat = extractDouble(obj, "vatAmount") ?: 0.0
                if (rate.isFinite() && ht.isFinite() && vat.isFinite() && rate >= 0.0 && vat >= 0.0) {
                    vatLines.add(ReceiptVatLine(ratePercent = rate, htAmount = ht, vatAmount = vat))
                }
            }
        }

        val items = mutableListOf<ReceiptLineItem>()
        extractArraySection(clean, "items")?.let { section ->
            for (m in objRegex.findAll(section)) {
                val obj = m.value
                val name = extractString(obj, "name").orEmpty().trim()
                val amt = extractDouble(obj, "amount") ?: 0.0
                if (name.isNotBlank() && amt.isFinite() && amt > 0.0) {
                    items.add(
                        ReceiptLineItem(
                            name = name,
                            amount = amt,
                            mealVoucherEligible = extractBoolean(obj, "mealVoucherEligible")
                        )
                    )
                }
            }
        }

        val eligibleTotal = items.filter { it.mealVoucherEligible }.sumOf { it.amount }
            .coerceAtMost(totalTtc)
        val personalRemainder = (totalTtc - eligibleTotal).coerceAtLeast(0.0)

        val rawCard = extractString(clean, "cardId")?.takeIf { it.isNotBlank() && it != "null" }
        val rawCat = extractString(clean, "categoryId")?.takeIf { it.isNotBlank() && it != "null" }

        return ParsedVisionReceipt(
            merchant = merchant,
            dateIso = dateIso,
            totalTtc = totalTtc,
            totalHt = totalHt,
            totalVat = totalVat,
            vatLines = vatLines,
            items = items,
            mealVoucherEligibleTotal = eligibleTotal,
            personalRemainderTotal = personalRemainder,
            suggestedCardId = rawCard?.takeIf { it in validCardIds },
            suggestedCategoryId = rawCat?.takeIf { it in validCategoryIds }
        )
    }
}
