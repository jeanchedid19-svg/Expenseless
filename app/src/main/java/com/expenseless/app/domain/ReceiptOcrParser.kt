package com.expenseless.app.domain

import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.round

data class OcrLine(
    val text: String,
    val topY: Float = 0f,
    val leftX: Float = 0f
)

data class ParsedVatLine(
    val ratePercent: Double,
    val baseAmount: Double?,
    val vatAmount: Double
)

data class ParsedReceiptItem(
    val label: String,
    val quantity: Double,
    val lineTotal: Double,
    val mealVoucherEligible: Boolean
)

data class ParsedReceiptDraft(
    val merchant: String?,
    val dateEpochDay: Long?,
    val totalAmount: Double?,
    val vatBreakdown: List<ParsedVatLine>,
    val totalVatAmount: Double?,
    val items: List<ParsedReceiptItem>,
    val voucherEligibleTotal: Double,
    val personalComplementTotal: Double,
    val confidence: Float,
    val rawText: String,
    val source: String = "MLKIT"
)

/**
 * Pure Kotlin parser for French & English retail/restaurant receipts.
 * Extracts merchant, date, TOTAL TTC, statutory TVA/VAT rates, and Edenred/Swile meal voucher split.
 */
object ReceiptOcrParser {

    private val totalKeywords = listOf(
        "TOTAL TTC", "NET A PAYER", "NET À PAYER", "MONTANT TOTAL", "TOTAL EUR",
        "TOTAL DUE", "AMOUNT DUE", "TOTAL A PAYER", "TOTAL À PAYER", "TOTAL", "CB "
    )

    private val nonVoucherKeywords = listOf(
        "BIERE", "BIÈRE", "VIN ", "ROUGE", "BLANC", "ROSE", "ROSÉ", "CHAMPAGNE",
        "WHISKY", "VODKA", "RHUM", "GIN", "ALCOOL", "APERITIF", "APÉRITIF",
        "LESSIVE", "PAPIER TOILETTE", "SHAMPOING", "SAVON", "DENTIFRICE",
        "EPONGE", "ÉPONGE", "SAC POUBELLE", "NETTOYANT", "JAVEL", "TABAC", "CIGARETTE"
    )

    private val frenchMonths = mapOf(
        "janv" to 1, "jan" to 1, "janvier" to 1, "january" to 1,
        "fevr" to 2, "févr" to 2, "feb" to 2, "fevrier" to 2, "février" to 2, "february" to 2,
        "mars" to 3, "mar" to 3, "march" to 3,
        "avr" to 4, "apr" to 4, "avril" to 4, "april" to 4,
        "mai" to 5, "may" to 5,
        "juin" to 6, "jun" to 6, "june" to 6,
        "juil" to 7, "jul" to 7, "juillet" to 7, "july" to 7,
        "aout" to 8, "août" to 8, "aug" to 8, "august" to 8,
        "sept" to 9, "sep" to 9, "septembre" to 9, "september" to 9,
        "oct" to 10, "octobre" to 10, "october" to 10,
        "nov" to 11, "novembre" to 11, "november" to 11,
        "dec" to 12, "déc" to 12, "decembre" to 12, "décembre" to 12, "december" to 12
    )

    private val amountRegex = Regex("""(\d{1,5}[.,]\d{2})\s*(?:€|EUR)?""", RegexOption.IGNORE_CASE)
    private val numericDateRegex = Regex("""\b(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{2,4})\b""")
    private val isoDateRegex = Regex("""\b(\d{4})-(\d{2})-(\d{2})\b""")
    private val namedDateRegex = Regex("""\b(\d{1,2})\s+([a-zA-Zéèêëàâîïôûùç.]{3,10})\s+(\d{4})\b""")
    private val vatRateRegex = Regex("""(?:TVA|VAT|DONT\s+TVA)\s*[:\-]?\s*(20|10|5[.,]5|2[.,]1)\s*%?""", RegexOption.IGNORE_CASE)
    private val itemLineRegex = Regex("""^(.{3,35}?)\s+(?:(\d+)\s*[xX*]\s*)?(\d{1,4}[.,]\d{2})\s*(?:€|EUR)?$""")

    fun parse(
        lines: List<OcrLine>,
        today: LocalDate = LocalDate.now(),
        dailyVoucherCapEur: Double = 25.0,
        voucherAlreadySpentToday: Double = 0.0,
        source: String = "MLKIT"
    ): ParsedReceiptDraft {
        val sorted = lines
            .map { it.copy(text = it.text.trim()) }
            .filter { it.text.isNotEmpty() }
            .sortedWith(compareBy<OcrLine> { it.topY }.thenBy { it.leftX })

        val rawText = sorted.joinToString("\n") { it.text }
        val merchant = extractMerchant(sorted)
        val dateEpochDay = extractDateEpochDay(sorted, today)
        val totalAmount = extractTotal(sorted)
        val vatBreakdown = extractVatBreakdown(sorted, totalAmount)
        val totalVat = if (vatBreakdown.isNotEmpty()) {
            round2(vatBreakdown.sumOf { it.vatAmount })
        } else {
            null
        }
        val items = extractItems(sorted)

        val remainingCap = (dailyVoucherCapEur - voucherAlreadySpentToday).coerceAtLeast(0.0)
        val rawVoucherEligible = if (items.isNotEmpty()) {
            items.filter { it.mealVoucherEligible }.sumOf { it.lineTotal }
        } else {
            totalAmount ?: 0.0
        }
        val voucherEligibleTotal = round2(min(rawVoucherEligible, remainingCap))
        val effectiveTotal = totalAmount ?: round2(items.sumOf { it.lineTotal })
        val personalComplement = round2((effectiveTotal - voucherEligibleTotal).coerceAtLeast(0.0))

        var confidence = 0.2f
        if (!merchant.isNullOrBlank()) confidence += 0.25f
        if (totalAmount != null && totalAmount > 0.0) confidence += 0.35f
        if (dateEpochDay != null) confidence += 0.1f
        if (vatBreakdown.isNotEmpty()) confidence += 0.1f

        return ParsedReceiptDraft(
            merchant = merchant,
            dateEpochDay = dateEpochDay,
            totalAmount = totalAmount,
            vatBreakdown = vatBreakdown,
            totalVatAmount = totalVat,
            items = items,
            voucherEligibleTotal = voucherEligibleTotal,
            personalComplementTotal = personalComplement,
            confidence = confidence.coerceIn(0f, 1f),
            rawText = rawText,
            source = source
        )
    }

    private fun extractMerchant(lines: List<OcrLine>): String? {
        return lines.take(5)
            .map { it.text }
            .firstOrNull { line ->
                val upper = line.uppercase(Locale.ROOT)
                line.length in 3..42 &&
                    !upper.startsWith("TICKET") &&
                    !upper.startsWith("FACTURE") &&
                    !upper.startsWith("SIRET") &&
                    !upper.startsWith("TVA") &&
                    !upper.startsWith("DATE") &&
                    !line.all { it.isDigit() || it.isWhitespace() || it in "-/:." }
            }
    }

    private fun extractTotal(lines: List<OcrLine>): Double? {
        val candidates = mutableListOf<Pair<Double, Int>>()
        lines.forEachIndexed { index, ocrLine ->
            val upper = ocrLine.text.uppercase(Locale.ROOT)
            val matchedKwIndex = totalKeywords.indexOfFirst { upper.contains(it) }
            if (matchedKwIndex >= 0 && !upper.contains("SOUS-TOTAL") && !upper.contains("SUBTOTAL") && !upper.contains("TOTAL HT")) {
                val amounts = amountRegex.findAll(ocrLine.text)
                    .mapNotNull { parseAmount(it.groupValues[1]) }
                    .toList()
                val chosen = amounts.lastOrNull()
                if (chosen != null && chosen > 0.0) {
                    val priority = (totalKeywords.size - matchedKwIndex) * 100 + index
                    candidates += chosen to priority
                }
            }
        }
        if (candidates.isNotEmpty()) {
            return round2(candidates.maxByOrNull { it.second }!!.first)
        }
        // Fallback: largest amount on receipt
        return lines.flatMap { line ->
            amountRegex.findAll(line.text).mapNotNull { parseAmount(it.groupValues[1]) }.toList()
        }.maxOrNull()?.let { round2(it) }
    }

    private fun extractVatBreakdown(lines: List<OcrLine>, totalAmount: Double?): List<ParsedVatLine> {
        val byRate = linkedMapOf<Double, ParsedVatLine>()
        for (line in lines) {
            val rateMatch = vatRateRegex.find(line.text) ?: continue
            val rate = parseAmount(rateMatch.groupValues[1]) ?: continue
            if (rate !in listOf(2.1, 5.5, 10.0, 20.0)) continue
            val afterRate = line.text.substring(rateMatch.range.last + 1)
            val amounts = amountRegex.findAll(afterRate)
                .mapNotNull { parseAmount(it.groupValues[1]) }
                .filter { it >= 0.0 }
                .toList()
            if (amounts.isEmpty()) continue
            val vatAmount = if (amounts.size == 1) amounts[0] else amounts.minOrNull() ?: amounts[0]
            val baseAmount = if (amounts.size >= 2) amounts.maxOrNull() else null
            if (totalAmount == null || vatAmount <= totalAmount) {
                byRate[rate] = ParsedVatLine(ratePercent = rate, baseAmount = baseAmount, vatAmount = round2(vatAmount))
            }
        }
        val list = byRate.values.toList()
        if (totalAmount != null && list.sumOf { it.vatAmount } > totalAmount + 0.01) {
            return emptyList()
        }
        return list
    }

    private fun extractItems(lines: List<OcrLine>): List<ParsedReceiptItem> {
        val items = mutableListOf<ParsedReceiptItem>()
        for (line in lines) {
            val upper = line.text.uppercase(Locale.ROOT)
            if (upper.contains("TOTAL") || upper.contains("TVA") || upper.contains("VAT") ||
                upper.contains("RENDU") || upper.contains("CB") || upper.contains("ESPECES") ||
                upper.contains("SOUS-TOTAL")
            ) {
                continue
            }
            val match = itemLineRegex.find(line.text) ?: continue
            val label = match.groupValues[1].trim()
            val qty = match.groupValues[2].toDoubleOrNull() ?: 1.0
            val price = parseAmount(match.groupValues[3]) ?: continue
            if (price <= 0.0 || price > 2000.0) continue
            val isNonVoucher = nonVoucherKeywords.any { upper.contains(it) }
            items += ParsedReceiptItem(
                label = label,
                quantity = qty,
                lineTotal = round2(price),
                mealVoucherEligible = !isNonVoucher
            )
        }
        return items
    }

    private fun extractDateEpochDay(lines: List<OcrLine>, today: LocalDate): Long? {
        val minDate = today.minusYears(5)
        val maxDate = today.plusDays(30)
        for (line in lines) {
            isoDateRegex.find(line.text)?.let { m ->
                val d = safeLocalDate(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
                if (d != null && !d.isBefore(minDate) && !d.isAfter(maxDate)) return d.toEpochDay()
            }
            numericDateRegex.find(line.text)?.let { m ->
                val day = m.groupValues[1].toInt()
                val month = m.groupValues[2].toInt()
                var year = m.groupValues[3].toInt()
                if (year < 100) year += 2000
                val d = safeLocalDate(year, month, day)
                if (d != null && !d.isBefore(minDate) && !d.isAfter(maxDate)) return d.toEpochDay()
            }
            namedDateRegex.find(line.text)?.let { m ->
                val day = m.groupValues[1].toInt()
                val monthToken = m.groupValues[2].trim('.').lowercase(Locale.ROOT)
                val year = m.groupValues[3].toInt()
                val month = frenchMonths[monthToken]
                if (month != null) {
                    val d = safeLocalDate(year, month, day)
                    if (d != null && !d.isBefore(minDate) && !d.isAfter(maxDate)) return d.toEpochDay()
                }
            }
        }
        return null
    }

    private fun safeLocalDate(year: Int, month: Int, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (_: Exception) {
        null
    }

    private fun parseAmount(raw: String): Double? {
        return raw.replace(",", ".").replace(" ", "").toDoubleOrNull()
    }

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0
}
