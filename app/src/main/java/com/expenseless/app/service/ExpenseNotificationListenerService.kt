package com.expenseless.app.service

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.PendingBankDetectionEntity
import com.expenseless.app.data.PreferencesKeys
import com.expenseless.app.domain.BankEventType
import com.expenseless.app.domain.BankNotificationParser
import com.expenseless.app.domain.MerchantRuleEngine
import com.expenseless.app.receiver.QuickLogReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Notification listener gated by the user's configurable package allowlist
 * (defaults to **Google Wallet**, `com.google.android.apps.walletnfcrel`).
 * Notifications from non-selected apps are dropped immediately BEFORE reading
 * `notification.extras` or touching Room.
 */
class ExpenseNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null || sbn.isOngoing) return

        val notification = sbn.notification ?: return
        // Ignore group summary notifications to avoid duplicate triggers
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val prefs = getSharedPreferences(PreferencesKeys.PREFS_NAME, Context.MODE_PRIVATE)
        val isAutoDetectEnabled = prefs.getBoolean(PreferencesKeys.AUTO_DETECT_BANK_NOTIFICATIONS, true)
        if (!isAutoDetectEnabled) return

        val allowedPackages = BankNotificationParser.parseAllowedPackagesCsv(
            prefs.getString(PreferencesKeys.NOTIFICATION_ALLOWED_PACKAGES_CSV, null)
        )
        val pkgName = sbn.packageName ?: return
        // Strict early allowlist gate: drop all non-selected apps BEFORE reading extras
        if (!BankNotificationParser.isAllowedPackage(pkgName, allowedPackages)) return

        val extras = notification.extras ?: return
        val title = extras.getString(Notification.EXTRA_TITLE).orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val bodyText = "$text $bigText".trim()
        if (title.isBlank() && bodyText.isBlank()) return

        val appContext = applicationContext
        serviceScope.launch {
            try {
                val db = AppDatabase.getInstance(appContext)
                val dao = db.expenseDao()
                val pendingDao = db.pendingDetectionDao()
                val userCards = dao.getAllCardsOnce()
                val userCategories = dao.getAllCategoriesOnce()

                val parsed = BankNotificationParser.parse(
                    packageName = pkgName,
                    title = title,
                    text = bodyText,
                    cards = userCards,
                    categories = userCategories,
                    allowedPackages = allowedPackages
                ) ?: return@launch

                if (parsed.eventType == BankEventType.IGNORED_SECURITY) {
                    return@launch
                }

                // Evaluate user Merchant Rules before falling back to static category matching
                val matchedRule = MerchantRuleEngine.findFirstMatch(
                    rules = db.merchantRuleDao().getEnabled(),
                    merchant = parsed.merchant,
                    comments = bodyText
                )

                val resolvedCardId = matchedRule?.targetCardId
                    ?: parsed.matchedCardId
                    ?: userCards.firstOrNull()?.id
                val resolvedCardName = userCards.firstOrNull { it.id == resolvedCardId }?.name
                val resolvedCategoryId = matchedRule?.targetCategoryId
                    ?: parsed.matchedCategoryId
                    ?: QuickLogReceiver.resolveCategoryForMerchant(dao, parsed.merchant)

                // Persistent 90s dedup window in Room
                val now = System.currentTimeMillis()
                val recent = pendingDao.findRecentByDedupKey(
                    dedupKey = parsed.dedupKey,
                    sinceEpochMs = now - BankNotificationParser.DEDUP_WINDOW_MS
                )
                if (recent != null) {
                    val enriched = recent.copy(
                        parsedMerchant = if (parsed.merchant.length > recent.parsedMerchant.length) parsed.merchant else recent.parsedMerchant,
                        matchedCardId = recent.matchedCardId ?: resolvedCardId,
                        matchedCategoryId = recent.matchedCategoryId ?: resolvedCategoryId
                    )
                    pendingDao.update(enriched)
                    return@launch
                }

                pendingDao.insert(
                    PendingBankDetectionEntity(
                        eventType = parsed.eventType.name,
                        sourcePackage = pkgName,
                        rawTitle = title,
                        rawText = bodyText,
                        parsedAmount = parsed.amount,
                        parsedCurrency = parsed.currency,
                        parsedMerchant = parsed.merchant,
                        matchedCardId = resolvedCardId,
                        matchedCategoryId = resolvedCategoryId,
                        detectedAtEpochMs = now,
                        status = "PENDING",
                        dedupKey = parsed.dedupKey
                    )
                )

                QuickNotificationManager.postDetectedPaymentNotification(
                    context = appContext,
                    amount = parsed.amount,
                    place = parsed.merchant,
                    cardId = resolvedCardId,
                    cardName = resolvedCardName,
                    categoryId = resolvedCategoryId
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
