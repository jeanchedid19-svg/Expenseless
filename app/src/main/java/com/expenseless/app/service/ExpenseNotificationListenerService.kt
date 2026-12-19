package com.expenseless.app.service

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.CardEntity
import com.expenseless.app.receiver.QuickLogReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.regex.Pattern
import kotlin.math.abs

class ExpenseNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastDetectedSignature: String = ""

    @Volatile
    private var lastDetectedTimestampMs: Long = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null || sbn.isOngoing) return

        val notification = sbn.notification ?: return
        // Ignore group summary notifications to avoid duplicate triggers
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val prefs = getSharedPreferences("expenseless_preferences", Context.MODE_PRIVATE)
        val isAutoDetectEnabled = prefs.getBoolean("pref_auto_detect_bank_notifications", true)
        if (!isAutoDetectEnabled) return

        val pkgName = sbn.packageName ?: return
        if (pkgName == packageName) return // Never listen to our own notifications

        val extras = notification.extras ?: return
        val title = extras.getString(Notification.EXTRA_TITLE).orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val fullContent = "$title $text $bigText".trim()
        if (fullContent.isEmpty()) return

        val parsedAmount = extractAmount(fullContent) ?: return

        val appContext = applicationContext
        serviceScope.launch {
            try {
                val db = AppDatabase.getInstance(appContext)
                val dao = db.expenseDao()
                val pendingDao = db.pendingDetectionDao()
                val userCards = dao.getAllCardsOnce()
                val userCategories = dao.getAllCategoriesOnce()

                val parsedV2 = com.expenseless.app.domain.BankNotificationParser.parse(
                    packageName = pkgName,
                    title = title,
                    text = "$text $bigText".trim(),
                    cards = userCards,
                    categories = userCategories
                )
                if (parsedV2?.eventType == com.expenseless.app.domain.BankEventType.IGNORED_SECURITY) {
                    return@launch // Immediately drop OTP / 3DS / declined alerts
                }

                val bankMatch = matchBankPackageOrContent(pkgName, fullContent, userCards)
                val resolvedAmount = parsedV2?.amount ?: parsedAmount
                val resolvedPlace = parsedV2?.merchant?.takeIf { it.isNotBlank() }
                    ?: bankMatch?.let { extractPlace(fullContent, it.defaultPlace) }
                    ?: return@launch
                val resolvedCardId = parsedV2?.matchedCardId ?: bankMatch?.cardId
                val resolvedCardName = userCards.firstOrNull { it.id == resolvedCardId }?.name ?: bankMatch?.cardName
                val matchedCategoryId = parsedV2?.matchedCategoryId
                    ?: QuickLogReceiver.resolveCategoryForMerchant(dao, resolvedPlace)
                val eventType = parsedV2?.eventType?.name ?: "DEBIT"
                val dedupKey = parsedV2?.dedupKey ?: "${eventType}|${(resolvedAmount * 100.0).toLong()}"

                // Persistent 90s dedup window in Room (Wallet + Bank double-push enrichment)
                val now = System.currentTimeMillis()
                val recent = pendingDao.findRecentByDedupKey(
                    dedupKey = dedupKey,
                    sinceEpochMs = now - com.expenseless.app.domain.BankNotificationParser.DEDUP_WINDOW_MS
                )
                if (recent != null) {
                    val enriched = recent.copy(
                        parsedMerchant = if (resolvedPlace.length > recent.parsedMerchant.length) resolvedPlace else recent.parsedMerchant,
                        matchedCardId = recent.matchedCardId ?: resolvedCardId,
                        matchedCategoryId = recent.matchedCategoryId ?: matchedCategoryId
                    )
                    pendingDao.update(enriched)
                    return@launch
                }

                pendingDao.insert(
                    com.expenseless.app.data.PendingBankDetectionEntity(
                        eventType = eventType,
                        sourcePackage = pkgName,
                        rawTitle = title,
                        rawText = "$text $bigText".trim(),
                        parsedAmount = resolvedAmount,
                        parsedCurrency = parsedV2?.currency ?: "EUR",
                        parsedMerchant = resolvedPlace,
                        matchedCardId = resolvedCardId,
                        matchedCategoryId = matchedCategoryId,
                        detectedAtEpochMs = now,
                        status = "PENDING",
                        dedupKey = dedupKey
                    )
                )

                QuickNotificationManager.postDetectedPaymentNotification(
                    context = appContext,
                    amount = resolvedAmount,
                    place = resolvedPlace,
                    cardId = resolvedCardId,
                    cardName = resolvedCardName,
                    categoryId = matchedCategoryId
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private data class BankMatch(
        val cardId: String,
        val cardName: String,
        val defaultPlace: String = "Expense"
    )

    private fun matchBankPackageOrContent(
        pkg: String,
        content: String,
        userCards: List<CardEntity>
    ): BankMatch? {
        val lowerPkg = pkg.lowercase(Locale.ROOT)
        val lowerContent = content.lowercase(Locale.ROOT)

        // 1. Check if any user-configured card name appears directly in package or notification text
        for (card in userCards) {
            val lowerCardName = card.name.lowercase(Locale.ROOT).trim()
            if (lowerCardName.length >= 2 && (lowerContent.contains(lowerCardName) || lowerPkg.contains(lowerCardName))) {
                return BankMatch(cardId = card.id, cardName = card.name)
            }
        }

        // 2. Built-in French & European banking app package & keyword rules
        return when {
            lowerPkg.contains("americanexpress") || lowerContent.contains("amex") || lowerContent.contains("american express") ->
                resolveCardMatch(userCards, "card_amex", "AMEX")

            lowerPkg.contains("fr.sg") || lowerPkg.contains("societegenerale") ||
                lowerContent.contains("société générale") || lowerContent.contains("societe generale") ->
                resolveCardMatch(userCards, "card_sg", "SG")

            lowerPkg.contains("edenred") || lowerContent.contains("edenred") || lowerContent.contains("ticket restaurant") ->
                resolveCardMatch(userCards, "card_edenred", "Edenred")

            lowerPkg.contains("revolut") || lowerContent.contains("revolut") ->
                resolveCardMatch(userCards, "card_revolut", "Revolut")

            lowerPkg.contains("boursorama") || lowerPkg.contains("boursobank") || lowerContent.contains("bourso") ->
                resolveCardMatch(userCards, "card_bourso", "BoursoBank")

            lowerPkg.contains("ubercab.eats") || lowerContent.contains("uber eats") ->
                resolveCardMatch(userCards, "card_amex", "AMEX", defaultPlace = "Uber Eats")

            lowerPkg.contains("walletnfcrel") || lowerContent.contains("google pay") || lowerContent.contains("google wallet") ->
                resolveCardMatch(userCards, userCards.firstOrNull()?.id ?: "card_sg", userCards.firstOrNull()?.name ?: "Card", defaultPlace = "Contactless Payment")

            // Generic payment notification keywords from any banking app
            lowerContent.contains("paiement de") || lowerContent.contains("achat de") ||
                lowerContent.contains("paiement par carte") || lowerContent.contains("payment of") ||
                lowerContent.contains("transaction approuvée") ->
                resolveCardMatch(userCards, userCards.firstOrNull()?.id ?: "card_sg", userCards.firstOrNull()?.name ?: "Card")

            else -> null
        }
    }

    private fun resolveCardMatch(
        userCards: List<CardEntity>,
        fallbackId: String,
        fallbackName: String,
        defaultPlace: String = "Expense"
    ): BankMatch {
        val matched = userCards.firstOrNull {
            it.id == fallbackId || it.name.equals(fallbackName, ignoreCase = true)
        }
        return BankMatch(
            cardId = matched?.id ?: fallbackId,
            cardName = matched?.name ?: fallbackName,
            defaultPlace = defaultPlace
        )
    }

    private fun extractAmount(content: String): Double? {
        val matcher = AMOUNT_PATTERN.matcher(content)
        if (matcher.find()) {
            val amountStr = (matcher.group(1) ?: matcher.group(2))
                ?.replace(" ", "")
                ?.replace('\u00A0', ' ')
                ?.trim()
                ?.replace(',', '.')
                ?: return null
            val value = amountStr.toDoubleOrNull()
            if (value != null && value > 0.0) {
                return value
            }
        }
        return null
    }

    private fun extractPlace(content: String, defaultPlace: String): String {
        val matcher = PLACE_PATTERN.matcher(content)
        if (matcher.find()) {
            val candidate = matcher.group(1)?.trim()
            if (!candidate.isNullOrBlank() && candidate.length >= 2) {
                return candidate
                    .split(
                        "\n", ".", ",", " • ",
                        " avec ", " sur ", " par ",
                        " le ", " on ", " du ", " with "
                    )[0]
                    .trim()
                    .ifEmpty { defaultPlace }
            }
        }
        return defaultPlace
    }

    companion object {
        private const val DEDUP_WINDOW_MS = 15_000L

        // Matches currency-prefixed ("€15.43", "EUR 15,43") or currency-suffixed ("15,43 €", "129.75 EUR") amounts
        private val AMOUNT_PATTERN: Pattern = Pattern.compile(
            "(?i)(?:(?:€|EUR|\\$)\\s*([0-9]{1,5}(?:[.,][0-9]{2})?)|([0-9]{1,5}[.,][0-9]{2})\\s*(?:€|EUR|\\$))"
        )

        // Matches merchant names after whole-word prepositions ("chez", "at", "auprès de", "marchand :")
        private val PLACE_PATTERN: Pattern = Pattern.compile(
            "(?iu)(?:\\b(?:chez|at|aupr[eè]s\\s+de|marchand\\s*:)|\\sà)\\s+([\\p{L}0-9\\s'&._-]{2,35})"
        )
    }
}
