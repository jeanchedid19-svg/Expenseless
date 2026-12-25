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

data class KnownFinanceApp(
    val packageName: String,
    val displayLabel: String,
    val cardHint: String? = null
)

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
 * Pure Kotlin payment notification parser & classifier using a user-configurable
 * package allowlist. Defaults to **Google Wallet** (`com.google.android.apps.walletnfcrel`)
 * for backward compatibility; all non-allowlisted apps are dropped immediately.
 * Drops OTP / 3DS / declined / boarding, transit, and loyalty pass alerts for ALL apps.
 */
object BankNotificationParser {

    const val DEDUP_WINDOW_MS = 90_000L
    const val GOOGLE_WALLET_PACKAGE = "com.google.android.apps.walletnfcrel"
    val GOOGLE_WALLET_PACKAGES: Set<String> = setOf(GOOGLE_WALLET_PACKAGE)
    val DEFAULT_ALLOWED_PACKAGES: Set<String> = setOf(GOOGLE_WALLET_PACKAGE)

    /**
     * Display badge & card-matching metadata for common finance apps.
     * These are NEVER auto-enabled — only Google Wallet is enabled by default.
     */
    val KNOWN_FINANCE_APPS: List<KnownFinanceApp> = listOf(
        KnownFinanceApp(GOOGLE_WALLET_PACKAGE, "Google Wallet", cardHint = null),
        KnownFinanceApp("com.revolut.revolut", "Revolut", cardHint = "revolut"),
        KnownFinanceApp("com.boursorama.android.clients", "BoursoBank", cardHint = "bourso"),
        KnownFinanceApp("fr.sg.android", "Société Générale", cardHint = "sg"),
        KnownFinanceApp("com.americanexpress.android.acctsvcs.fr", "American Express FR", cardHint = "amex"),
        KnownFinanceApp("com.edenred.myedenred", "Edenred", cardHint = "edenred"),
        KnownFinanceApp("com.swile.app", "Swile", cardHint = "swile"),
        KnownFinanceApp("de.number26.android", "N26", cardHint = "n26"),
        KnownFinanceApp("com.transferwise.android", "Wise", cardHint = "wise")
    )

    private val knownFinanceByPackage: Map<String, KnownFinanceApp> =
        KNOWN_FINANCE_APPS.associateBy { it.packageName }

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
        Regex("""^revolut\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^bourso\s*bank\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^boursorama\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^soci[eé]t[eé]\s+g[eé]n[eé]rale\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^american\s+express\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^paiement\s+par\s+carte(?:\s+(?:chez|à|a))?\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^card\s+payment(?:\s+(?:at|to))?\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^achat\s+carte(?:\s+(?:chez|à|a))?\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^transaction(?:\s+(?:at|chez|à|a|to))?\s*[-:•]?\s*""", RegexOption.IGNORE_CASE),
        Regex("""^payment\s+to\s+""", RegexOption.IGNORE_CASE),
        Regex("""^paid\s+at\s+""", RegexOption.IGNORE_CASE),
        Regex("""^paiement\s+(?:chez|à|a)\s+""", RegexOption.IGNORE_CASE)
    )

    private val genericTitles = setOf(
        "google wallet",
        "google pay",
        "revolut",
        "boursobank",
        "boursorama",
        "société générale",
        "societe generale",
        "american express",
        "card payment",
        "paiement par carte",
        "paiement",
        "achat carte",
        "transaction",
        "payment",
        "refunded",
        "remboursement"
    )

    fun normalizePackageName(packageName: String): String {
        return packageName.trim().lowercase(Locale.ROOT)
    }

    /**
     * Backward-compatibility contract:
     * - `null` (key absent) -> [DEFAULT_ALLOWED_PACKAGES] (Google Wallet only)
     * - `""` or blank (key explicitly cleared) -> `emptySet()` (never silently re-enables Wallet)
     */
    fun parseAllowedPackagesCsv(csv: String?): Set<String> {
        if (csv == null) return DEFAULT_ALLOWED_PACKAGES
        if (csv.isBlank()) return emptySet()
        return csv.split(',')
            .map(::normalizePackageName)
            .filter(String::isNotBlank)
            .toSortedSet()
    }

    fun formatAllowedPackagesCsv(packages: Set<String>): String {
        return packages
            .map(::normalizePackageName)
            .filter(String::isNotBlank)
            .toSortedSet()
            .joinToString(",")
    }

    fun isAllowedPackage(packageName: String, allowedPackages: Set<String>): Boolean {
        val normalized = normalizePackageName(packageName)
        if (normalized.isBlank() || allowedPackages.isEmpty()) return false
        return normalized in allowedPackages || allowedPackages.any { normalizePackageName(it) == normalized }
    }

    fun isGoogleWalletPackage(packageName: String): Boolean {
        return normalizePackageName(packageName) in GOOGLE_WALLET_PACKAGES
    }

    fun isSupportedPackage(
        packageName: String,
        allowedPackages: Set<String> = DEFAULT_ALLOWED_PACKAGES
    ): Boolean {
        return isAllowedPackage(packageName, allowedPackages)
    }

    fun parse(
        packageName: String,
        title: String,
        text: String,
        cards: List<CardEntity>,
        categories: List<CategoryEntity>,
        allowedPackages: Set<String> = DEFAULT_ALLOWED_PACKAGES
    ): ParsedBankNotification? {
        val normalizedPkg = normalizePackageName(packageName)
        // Strict allowlist gate: never parse notifications from non-selected packages
        if (!isAllowedPackage(normalizedPkg, allowedPackages)) return null

        val combined = "$title $text".trim()
        if (combined.isBlank()) return null
        val lower = combined.lowercase(Locale.ROOT)

        // Immediately drop security / OTP / declined / non-payment pass alerts for ALL apps
        if (securityIgnoreKeywords.any { lower.contains(it) }) {
            return ParsedBankNotification(
                eventType = BankEventType.IGNORED_SECURITY,
                amount = 0.0,
                currency = "EUR",
                merchant = "",
                matchedCardId = null,
                matchedCategoryId = null,
                dedupKey = "",
                sourcePackage = normalizedPkg
            )
        }

        val (amount, currency) = extractAmountAndCurrency(combined) ?: return null
        if (amount <= 0.0) return null

        val eventType = when {
            refundKeywords.any { lower.contains(it) } -> BankEventType.REFUND
            creditIncomeKeywords.any { lower.contains(it) } -> BankEventType.CREDIT_INCOME
            else -> BankEventType.DEBIT
        }

        val merchant = extractMerchant(title, text, normalizedPkg)
        val matchedCardId = matchCardId(lower, normalizedPkg, cards)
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
            sourcePackage = normalizedPkg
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

    private fun extractMerchant(title: String, text: String, normalizedPackage: String): String {
        var cleanedTitle = title.trim()
        for (prefix in genericTitlePrefixes) {
            cleanedTitle = cleanedTitle.replace(prefix, "").trim()
        }
        val titleLooksGeneric = cleanedTitle.isBlank() ||
            cleanedTitle.lowercase(Locale.ROOT) in genericTitles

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
        val fallback = if (isGoogleWalletPackage(normalizedPackage)) "Google Wallet Payment" else "Payment"
        return cleanedTitle.takeUnless { titleLooksGeneric }.orEmpty().ifBlank { fallback }.take(36)
    }

    private fun matchCardId(
        lowerCombined: String,
        normalizedPackage: String,
        cards: List<CardEntity>
    ): String? {
        // 1. Direct match against user-configured card names in notification text
        cards.firstOrNull { card ->
            val cardName = card.name.trim().lowercase(Locale.ROOT)
            cardName.length >= 2 && lowerCombined.contains(cardName)
        }?.let { return it.id }

        // 2. Common French/European issuer hints inside notification text
        matchCardByIssuerHint(lowerCombined, cards)?.let { return it }

        // 3. Fallback: package-based card hint from known finance apps metadata
        val packageHint = knownFinanceByPackage[normalizedPackage]?.cardHint ?: return null
        return matchCardByIssuerHint(packageHint, cards)
            ?: cards.firstOrNull { it.name.contains(packageHint, ignoreCase = true) }?.id
    }

    private fun matchCardByIssuerHint(hintText: String, cards: List<CardEntity>): String? {
        return when {
            hintText.contains("amex") || hintText.contains("american express") ->
                cards.firstOrNull {
                    it.name.contains("amex", ignoreCase = true) ||
                        it.name.contains("american", ignoreCase = true)
                }?.id
            hintText.contains("revolut") ->
                cards.firstOrNull { it.name.contains("revolut", ignoreCase = true) }?.id
            hintText.contains("edenred") || hintText.contains("swile") || hintText.contains("ticket restaurant") ->
                cards.firstOrNull {
                    it.type.contains("VOUCHER", ignoreCase = true) ||
                        it.name.contains("edenred", ignoreCase = true) ||
                        it.name.contains("swile", ignoreCase = true)
                }?.id
            hintText.contains("bourso") ->
                cards.firstOrNull { it.name.contains("bourso", ignoreCase = true) }?.id
            hintText == "sg" || hintText.contains("société générale") || hintText.contains("societe generale") ->
                cards.firstOrNull {
                    it.name.contains("sg", ignoreCase = true) ||
                        it.name.contains("societe", ignoreCase = true) ||
                        it.name.contains("société", ignoreCase = true)
                }?.id
            hintText.contains("n26") ->
                cards.firstOrNull { it.name.contains("n26", ignoreCase = true) }?.id
            hintText.contains("wise") ->
                cards.firstOrNull { it.name.contains("wise", ignoreCase = true) }?.id
            else -> null
        }
    }
}
