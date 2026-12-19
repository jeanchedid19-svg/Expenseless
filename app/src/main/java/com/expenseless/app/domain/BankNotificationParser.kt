package com.expenseless.app.domain

import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import java.util.Locale
import kotlin.math.roundToLong

enum class BankEventType {
    DEBIT,
    CREDIT_INCOME,
    REFUND,
    IGNORED_SECURITY
}

data class ParsedBankNotification(
    val eventType: BankEventType,
    val amount: Double,
    val currency: String,
    val merchant: String,
    val matchedCardId: String?,
    val matchedCategoryId: String?,
    val dedupKey: String,
    val sourcePackage: String
)

/**
 * Pure Kotlin parser & classifier for bank/wallet push notifications.
 * Covers BoursoBank, Société Générale, AMEX, Revolut, Edenred/Swile, and Google Wallet.
 * Drops OTP / 3-D Secure / SafeKey alerts immediately.
 */
object BankNotificationParser {

    const val DEDUP_WINDOW_MS = 90_000L

    private val supportedPackages = listOf(
        "com.boursorama",
        "boursobank",
        "fr.sg.",
        "societegenerale",
        "com.americanexpress",
        "com.revolut",
        "edenred",
        "swile",
        "com.google.android.apps.walletnfcrel"
    )

    private val securityIgnoreKeywords = listOf(
        "3-d secure", "3d secure", "safekey", "code de vérification", "code de verification",
        "otp", "mot de passe à usage unique", "mot de passe a usage unique",
        "validez votre paiement", "autorisation refusée", "autorisation refusee",
        "verification code", "one-time", "declined", "refused"
    )

    private val refundKeywords = listOf(
        "remboursement", "remboursé", "rembourse", "refund", "refunded", "credit applied", "avoir"
    )

    private val creditIncomeKeywords = listOf(
        "virement reçu", "virement recu", "rechargement", "crédit", "credit", "received",
        "salaire", "salary", "payroll", "top-up", "employer"
    )

    private val amountRegex = Regex(
        """(\d{1,6}(?:[ .]\d{3})*[.,]\d{2}|\d{1,6})\s*(€|EUR|\$|USD|£|GBP)""",
        RegexOption.IGNORE_CASE
    )
    private val prefixAmountRegex = Regex(
        """(€|EUR|\$|USD|£|GBP)\s*(\d{1,6}(?:[ .]\d{3})*[.,]\d{2}|\d{1,6})""",
        RegexOption.IGNORE_CASE
    )

    fun isSupportedPackage(packageName: String): Boolean {
        val pkg = packageName.lowercase(Locale.ROOT)
        return supportedPackages.any { pkg.contains(it) }
    }

    fun parse(
        packageName: String,
        title: String,
        text: String,
        cards: List<CardEntity>,
        categories: List<CategoryEntity>
    ): ParsedBankNotification? {
        val combined = "$title $text".trim()
        if (combined.isBlank()) return null
        val lower = combined.lowercase(Locale.ROOT)

        // Immediately drop security / OTP / declined messages
        if (securityIgnoreKeywords.any { lower.contains(it) }) {
            return ParsedBankNotification(
                eventType = BankEventType.IGNORED_SECURITY,
                amount = 0.0,
                currency = "EUR",
                merchant = "",
                matchedCardId = null,
                matchedCategoryId = null,
                dedupKey = "",
                sourcePackage = packageName
            )
        }

        val (amount, currency) = extractAmountAndCurrency(combined) ?: return null
        if (amount <= 0.0) return null

        val eventType = when {
            refundKeywords.any { lower.contains(it) } -> BankEventType.REFUND
            creditIncomeKeywords.any { lower.contains(it) } -> BankEventType.CREDIT_INCOME
            else -> BankEventType.DEBIT
        }

        val merchant = extractMerchant(title, text)
        val matchedCardId = matchCardId(packageName, lower, cards)
        val matchedCategoryId = MerchantCategoryMatcher.resolveCategoryId(merchant, categories)
            ?: MerchantCategoryMatcher.resolveCategoryId(combined, categories)
        val roundedCents = (amount * 100.0).roundToLong()
        val dedupKey = "${eventType.name}|$roundedCents"

        return ParsedBankNotification(
            eventType = eventType,
            amount = amount,
            currency = currency,
            merchant = merchant,
            matchedCardId = matchedCardId,
            matchedCategoryId = matchedCategoryId,
            dedupKey = dedupKey,
            sourcePackage = packageName
        )
    }

    private fun extractAmountAndCurrency(text: String): Pair<Double, String>? {
        amountRegex.find(text)?.let { m ->
            val amt = normalizeNumber(m.groupValues[1]) ?: return@let
            val cur = normalizeCurrency(m.groupValues[2])
            return amt to cur
        }
        prefixAmountRegex.find(text)?.let { m ->
            val cur = normalizeCurrency(m.groupValues[1])
            val amt = normalizeNumber(m.groupValues[2]) ?: return@let
            return amt to cur
        }
        return null
    }

    private fun normalizeNumber(raw: String): Double? {
        return raw.replace(" ", "").replace(",", ".").toDoubleOrNull()
    }

    private fun normalizeCurrency(raw: String): String = when (raw.uppercase(Locale.ROOT)) {
        "€", "EUR" -> "EUR"
        "$", "USD" -> "USD"
        "£", "GBP" -> "GBP"
        else -> "EUR"
    }

    private fun extractMerchant(title: String, text: String): String {
        val candidates = listOf(
            Regex("""(?:at|chez|pour|to)\s+([A-Za-z0-9À-ÿ&'._\- ]{2,32})""", RegexOption.IGNORE_CASE),
            Regex("""paiement(?:\s+carte)?\s+(?:chez\s+)?([A-Za-z0-9À-ÿ&'._\- ]{2,32})""", RegexOption.IGNORE_CASE)
        )
        for (regex in candidates) {
            regex.find(text)?.groupValues?.get(1)?.trim()?.let { if (it.length >= 2) return it }
            regex.find(title)?.groupValues?.get(1)?.trim()?.let { if (it.length >= 2) return it }
        }
        return title.trim().ifBlank { "Bank Payment" }.take(32)
    }

    private fun matchCardId(packageName: String, lowerCombined: String, cards: List<CardEntity>): String? {
        val pkg = packageName.lowercase(Locale.ROOT)
        return when {
            pkg.contains("americanexpress") || lowerCombined.contains("amex") ->
                cards.firstOrNull { it.name.contains("amex", ignoreCase = true) || it.name.contains("american", ignoreCase = true) }?.id
            pkg.contains("revolut") ->
                cards.firstOrNull { it.name.contains("revolut", ignoreCase = true) }?.id
            pkg.contains("edenred") || pkg.contains("swile") || lowerCombined.contains("edenred") || lowerCombined.contains("swile") ->
                cards.firstOrNull {
                    it.type.contains("VOUCHER", ignoreCase = true) ||
                        it.name.contains("edenred", ignoreCase = true) ||
                        it.name.contains("swile", ignoreCase = true)
                }?.id
            pkg.contains("boursorama") || pkg.contains("boursobank") ->
                cards.firstOrNull { it.name.contains("bourso", ignoreCase = true) }?.id
            pkg.contains("fr.sg") || pkg.contains("societegenerale") ->
                cards.firstOrNull { it.name.contains("sg", ignoreCase = true) || it.name.contains("societe", ignoreCase = true) || it.name.contains("société", ignoreCase = true) }?.id
            else -> null
        }
    }
}
