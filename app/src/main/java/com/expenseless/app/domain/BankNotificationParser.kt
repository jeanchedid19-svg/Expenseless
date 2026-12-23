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
 * Pure Kotlin parser & classifier strictly scoped to **Google Wallet**
 * (`com.google.android.apps.walletnfcrel`) notifications (v4.7.0).
 * Drops all other apps' notifications immediately, as well as OTP / declined /
 * boarding, transit, and loyalty pass alerts.
 */
object BankNotificationParser {

    const val DEDUP_WINDOW_MS = 90_000L
    const val GOOGLE_WALLET_PACKAGE = "com.google.android.apps.walletnfcrel"
    val GOOGLE_WALLET_PACKAGES: Set<String> = setOf(GOOGLE_WALLET_PACKAGE)

    private val securityIgnoreKeywords = listOf(
        "3-d secure", "3d secure", "safekey", "code de vérification", "code de verification",
        "otp", "mot de passe à usage unique", "mot de passe a usage unique",
        "validez votre paiement", "autorisation refusée", "autorisation refusee",
        "verification code", "one-time", "declined", "refused", "refusé", "refuse",
        "boarding pass", "carte d'embarquement", "loyalty", "fidélité", "fidelite",
        "pass added", "carte ajoutée", "carte ajoutee", "transit pass", "titre de transport"
    )

    private val refundKeywords = listOf(
        "remboursement", "remboursé", "rembourse", "refund", "refunded", "credit applied", "avoir"
    )

    private val creditIncomeKeywords = listOf(
        "virement reçu", "virement recu", "rechargement", "crédit", "credit", "received",
        "salaire", "salary", "payroll", "top-up", "employer"
    )

    private val amountRegex = Regex(
        """(\d{1,6}(?:[ .\u00A0]\d{3})*[.,]\d{2}|\d{1,6})\s*(€|EUR|\$|USD|£|GBP)""",
        RegexOption.IGNORE_CASE
    )
    private val prefixAmountRegex = Regex(
        """(€|EUR|\$|USD|£|GBP)\s*(\d{1,6}(?:[ .\u00A0]\d{3})*[.,]\d{2}|\d{1,6})""",
        RegexOption.IGNORE_CASE
    )

    private val genericTitlePrefixes = listOf(
        Regex("""^google\s+wallet\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^google\s+pay\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^payment\s+to\s+""", RegexOption.IGNORE_CASE),
        Regex("""^paid\s+at\s+""", RegexOption.IGNORE_CASE),
        Regex("""^paiement\s+(?:chez|à|a)\s+""", RegexOption.IGNORE_CASE)
    )

    fun isGoogleWalletPackage(packageName: String): Boolean {
        return packageName.trim().lowercase(Locale.ROOT) in GOOGLE_WALLET_PACKAGES
    }

    fun isSupportedPackage(packageName: String): Boolean {
        return isGoogleWalletPackage(packageName)
    }

    fun parse(
        packageName: String,
        title: String,
        text: String,
        cards: List<CardEntity>,
        categories: List<CategoryEntity>
    ): ParsedBankNotification? {
        // Strict allowlist gate: never parse notifications from non-Google Wallet packages
        if (!isGoogleWalletPackage(packageName)) return null

        val combined = "$title $text".trim()
        if (combined.isBlank()) return null
        val lower = combined.lowercase(Locale.ROOT)

        // Immediately drop security / OTP / declined / non-payment pass alerts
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
        val matchedCardId = matchCardId(lower, cards)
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
        return raw.replace("\u00A0", "").replace(" ", "").replace(",", ".").toDoubleOrNull()
    }

    private fun normalizeCurrency(raw: String): String = when (raw.uppercase(Locale.ROOT)) {
        "€", "EUR" -> "EUR"
        "$", "USD" -> "USD"
        "£", "GBP" -> "GBP"
        else -> "EUR"
    }

    private fun extractMerchant(title: String, text: String): String {
        var cleanedTitle = title.trim()
        for (prefix in genericTitlePrefixes) {
            cleanedTitle = cleanedTitle.replace(prefix, "").trim()
        }
        val titleLooksGeneric = cleanedTitle.isBlank() ||
            cleanedTitle.equals("google wallet", ignoreCase = true) ||
            cleanedTitle.equals("google pay", ignoreCase = true) ||
            cleanedTitle.equals("refunded", ignoreCase = true) ||
            cleanedTitle.equals("remboursement", ignoreCase = true)

        if (!titleLooksGeneric && cleanedTitle.length >= 2) {
            return cleanedTitle.take(36)
        }

        val candidates = listOf(
            Regex("""(?:at|chez|pour|to)\s+([A-Za-z0-9À-ÿ&'._\- ]{2,32})""", RegexOption.IGNORE_CASE),
            Regex("""paiement(?:\s+carte)?\s+(?:chez\s+)?([A-Za-z0-9À-ÿ&'._\- ]{2,32})""", RegexOption.IGNORE_CASE)
        )
        for (regex in candidates) {
            regex.find(text)?.groupValues?.get(1)?.trim()?.let { if (it.length >= 2) return it.take(36) }
            regex.find(title)?.groupValues?.get(1)?.trim()?.let { if (it.length >= 2) return it.take(36) }
        }
        return cleanedTitle.ifBlank { "Google Wallet Payment" }.take(36)
    }

    private fun matchCardId(lowerCombined: String, cards: List<CardEntity>): String? {
        // 1. Direct match against user-configured card names
        cards.firstOrNull { card ->
            val cardName = card.name.trim().lowercase(Locale.ROOT)
            cardName.length >= 2 && lowerCombined.contains(cardName)
        }?.let { return it.id }

        // 2. Common French/European issuer hints inside Google Wallet alert text
        return when {
            lowerCombined.contains("amex") || lowerCombined.contains("american express") ->
                cards.firstOrNull { it.name.contains("amex", ignoreCase = true) || it.name.contains("american", ignoreCase = true) }?.id
            lowerCombined.contains("revolut") ->
                cards.firstOrNull { it.name.contains("revolut", ignoreCase = true) }?.id
            lowerCombined.contains("edenred") || lowerCombined.contains("swile") || lowerCombined.contains("ticket restaurant") ->
                cards.firstOrNull {
                    it.type.contains("VOUCHER", ignoreCase = true) ||
                        it.name.contains("edenred", ignoreCase = true) ||
                        it.name.contains("swile", ignoreCase = true)
                }?.id
            lowerCombined.contains("bourso") ->
                cards.firstOrNull { it.name.contains("bourso", ignoreCase = true) }?.id
            lowerCombined.contains("société générale") || lowerCombined.contains("societe generale") ->
                cards.firstOrNull {
                    it.name.contains("sg", ignoreCase = true) ||
                        it.name.contains("societe", ignoreCase = true) ||
                        it.name.contains("société", ignoreCase = true)
                }?.id
            else -> null
        }
    }
}
