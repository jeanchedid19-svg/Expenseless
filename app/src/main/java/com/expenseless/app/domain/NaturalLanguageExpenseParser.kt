package com.expenseless.app.domain

import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

data class ParsedPaymentLeg(
    val amount: Double,
    val cardId: String?,
    val cardLabelRaw: String?
)

data class ParsedExpenseCommand(
    val place: String,
    val totalAmount: Double?,
    val legs: List<ParsedPaymentLeg>,
    val primaryCardId: String? = null,
    val categoryId: String?,
    val dateEpochDay: Long?,
    val isNdf: Boolean,
    val tripTag: String?,
    val comments: String,
    val confidence: Float,
    val warnings: List<String>
)

/**
 * Pure Kotlin natural-language & voice quick-entry parser.
 * Example: "32€ Carrefour, 19€ Edenred and 13€ AMEX #Paris ndf"
 */
object NaturalLanguageExpenseParser {

    private val amountWithCurrencyRegex = Regex(
        """(?:€|\$|£)\s*(\d+(?:[.,]\d{1,2})?)|(\d+(?:[.,]\d{1,2})?)\s*(?:€|euros?|eur|\$|£)""",
        RegexOption.IGNORE_CASE
    )
    private val tripTagRegex = Regex("""#([A-Za-z0-9_\-]{2,24})""")
    private val remainderRegex = Regex("""\b(?:rest|reste)\s+(?:on\s+|sur\s+)?([A-Za-z0-9À-ÿ_\-]{2,20})""", RegexOption.IGNORE_CASE)
    private val legRegex = Regex(
        """(\d+(?:[.,]\d{1,2})?)\s*(?:€|euros?|eur|\$|£)?\s*(?:on\s+|with\s+|avec\s+|sur\s+|par\s+)?([A-Za-zÀ-ÿ][A-Za-z0-9À-ÿ_\-]{1,20})""",
        RegexOption.IGNORE_CASE
    )

    private val ndfKeywords = listOf("ndf", "note de frais", "reimbursable", "expense report", "client")

    fun parse(
        input: String,
        cards: List<CardEntity>,
        categories: List<CategoryEntity>,
        today: LocalDate = LocalDate.now()
    ): ParsedExpenseCommand {
        val raw = input.trim()
        if (raw.isEmpty()) {
            return ParsedExpenseCommand(
                place = "",
                totalAmount = null,
                legs = emptyList(),
                categoryId = null,
                dateEpochDay = today.toEpochDay(),
                isNdf = false,
                tripTag = null,
                comments = "",
                confidence = 0f,
                warnings = emptyList()
            )
        }

        val lower = raw.lowercase(Locale.ROOT)
        val isNdf = ndfKeywords.any { lower.contains(it) }
        val tripTag = tripTagRegex.find(raw)?.groupValues?.get(1)
        val dateEpochDay = extractRelativeDate(lower, today)

        val amountMatches = amountWithCurrencyRegex.findAll(raw).toList()
        val firstAmount = amountMatches.firstOrNull()?.let { m ->
            val numStr = m.groupValues[1].ifEmpty { m.groupValues[2] }
            numStr.replace(",", ".").toDoubleOrNull()
        }

        // Split legs after first comma / separator if present
        val splitParts = raw.split(Regex("""[,+]|(?:\b(?:and|et|with|avec|dont)\b)""", RegexOption.IGNORE_CASE))
        val legs = mutableListOf<ParsedPaymentLeg>()
        val warnings = mutableListOf<String>()

        if (splitParts.size >= 2) {
            for (part in splitParts.drop(1)) {
                val cleanPart = part.trim()
                val match = legRegex.find(cleanPart) ?: continue
                val legAmt = match.groupValues[1].replace(",", ".").toDoubleOrNull() ?: continue
                val token = match.groupValues[2].trim()
                val matchedCard = matchCard(token, cards)
                if (matchedCard != null || token.lowercase(Locale.ROOT) in listOf("amex", "edenred", "swile", "revolut", "sg", "bourso", "visa", "mastercard", "tr")) {
                    legs += ParsedPaymentLeg(
                        amount = round2(legAmt),
                        cardId = matchedCard?.id,
                        cardLabelRaw = token
                    )
                }
            }
        }

        // Remainder inference: "32€ Carrefour, 19€ Edenred rest AMEX"
        val remMatch = remainderRegex.find(raw)
        if (remMatch != null && firstAmount != null && legs.isNotEmpty()) {
            val remCardToken = remMatch.groupValues[1].trim()
            val remAmount = round2(firstAmount - legs.sumOf { it.amount })
            if (remAmount > 0.0) {
                val remCard = matchCard(remCardToken, cards)
                legs += ParsedPaymentLeg(
                    amount = remAmount,
                    cardId = remCard?.id,
                    cardLabelRaw = remCardToken
                )
            }
        }

        // Warn if legs sum != totalAmount
        if (firstAmount != null && legs.isNotEmpty()) {
            val sumLegs = round2(legs.sumOf { it.amount })
            if (abs(sumLegs - firstAmount) > 0.01) {
                warnings += "Split legs ($sumLegs €) do not match total ($firstAmount €)"
            }
        }

        val place = extractPlace(splitParts.firstOrNull() ?: raw, tripTag)
        val primaryCardId = legs.firstOrNull()?.cardId ?: findCardMentionInParts(splitParts, raw, cards)?.id
        val categoryId = MerchantCategoryMatcher.resolveCategoryId(place, categories)
            ?: MerchantCategoryMatcher.resolveCategoryId(raw, categories)

        var confidence = 0.2f
        if (firstAmount != null && firstAmount > 0.0) confidence += 0.35f
        if (place.isNotBlank()) confidence += 0.25f
        if (categoryId != null) confidence += 0.1f
        if (legs.isNotEmpty() || primaryCardId != null) confidence += 0.1f

        return ParsedExpenseCommand(
            place = place,
            totalAmount = firstAmount?.let { round2(it) },
            legs = legs,
            primaryCardId = primaryCardId,
            categoryId = categoryId,
            dateEpochDay = dateEpochDay,
            isNdf = isNdf,
            tripTag = tripTag,
            comments = "",
            confidence = confidence.coerceIn(0f, 1f),
            warnings = warnings
        )
    }

    private fun findCardMentionInParts(
        splitParts: List<String>,
        raw: String,
        cards: List<CardEntity>
    ): CardEntity? {
        // Check trailing comma/connector segments first (e.g. "15€ McDonald's, SG")
        for (part in splitParts.drop(1)) {
            val cleaned = part.replace(Regex("""\b(?:on|sur|avec|with|par|card|carte)\b""", RegexOption.IGNORE_CASE), " ").trim()
            if (cleaned.isNotEmpty()) {
                matchCard(cleaned, cards)?.let { return it }
            }
        }
        // Fallback: word-boundary match of any card name/alias anywhere in raw input
        val words = raw.split(Regex("""[\s,.;:!?()]+""")).filter { it.length >= 2 }
        for (word in words.asReversed()) {
            matchCard(word, cards)?.let { return it }
        }
        return null
    }

    private fun extractPlace(head: String, tripTag: String?): String {
        var cleaned = amountWithCurrencyRegex.replace(head, " ")
        cleaned = tripTagRegex.replace(cleaned, " ")
        cleaned = remainderRegex.replace(cleaned, " ")
        ndfKeywords.forEach { kw ->
            cleaned = cleaned.replace(Regex("""\b${Regex.escape(kw)}\b""", RegexOption.IGNORE_CASE), " ")
        }
        cleaned = cleaned.replace(Regex("""\b(?:today|yesterday|hier|avant-hier|aujourd'hui)\b""", RegexOption.IGNORE_CASE), " ")
        if (tripTag != null) {
            cleaned = cleaned.replace("#$tripTag", " ")
        }
        return cleaned.replace(Regex("""\s+"""), " ").trim(' ', ',', '-', ':')
    }

    private fun matchCard(token: String, cards: List<CardEntity>): CardEntity? {
        val t = token.lowercase(Locale.ROOT)
        // Exact/substring match
        cards.firstOrNull { card ->
            val name = card.name.lowercase(Locale.ROOT)
            name == t || name.contains(t) || t.contains(name)
        }?.let { return it }

        // Common meal-voucher aliases
        if (t in listOf("tr", "ticket", "edenred", "swile", "resto")) {
            cards.firstOrNull {
                it.type.contains("VOUCHER", ignoreCase = true) ||
                    it.name.contains("edenred", ignoreCase = true) ||
                    it.name.contains("swile", ignoreCase = true)
            }?.let { return it }
        }
        return null
    }

    private fun extractRelativeDate(lower: String, today: LocalDate): Long {
        return when {
            lower.contains("avant-hier") -> today.minusDays(2).toEpochDay()
            lower.contains("yesterday") || lower.contains("hier") -> today.minusDays(1).toEpochDay()
            lower.contains("today") || lower.contains("aujourd'hui") -> today.toEpochDay()
            lower.contains("lundi") || lower.contains("monday") -> previousOrSame(today, DayOfWeek.MONDAY).toEpochDay()
            lower.contains("mardi") || lower.contains("tuesday") -> previousOrSame(today, DayOfWeek.TUESDAY).toEpochDay()
            lower.contains("mercredi") || lower.contains("wednesday") -> previousOrSame(today, DayOfWeek.WEDNESDAY).toEpochDay()
            lower.contains("jeudi") || lower.contains("thursday") -> previousOrSame(today, DayOfWeek.THURSDAY).toEpochDay()
            lower.contains("vendredi") || lower.contains("friday") -> previousOrSame(today, DayOfWeek.FRIDAY).toEpochDay()
            lower.contains("samedi") || lower.contains("saturday") -> previousOrSame(today, DayOfWeek.SATURDAY).toEpochDay()
            lower.contains("dimanche") || lower.contains("sunday") -> previousOrSame(today, DayOfWeek.SUNDAY).toEpochDay()
            else -> today.toEpochDay()
        }
    }

    private fun previousOrSame(today: LocalDate, target: DayOfWeek): LocalDate {
        var d = today
        repeat(7) {
            if (d.dayOfWeek == target) return d
            d = d.minusDays(1)
        }
        return today
    }

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0
}
