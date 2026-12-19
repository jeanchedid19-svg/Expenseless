package com.expenseless.app.receiver

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.expenseless.app.data.AccountBalanceCoordinator
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.ExpenseDao
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.service.QuickNotificationManager
import com.expenseless.app.widget.ExpenselessWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

class QuickLogReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (notificationId != -1) {
            notificationManager.cancel(notificationId)
        }

        when (intent.action) {
            ACTION_CONFIRM_QUICK_LOG -> {
                val amount = intent.getDoubleExtra(EXTRA_AMOUNT, 0.0)
                val place = intent.getStringExtra(EXTRA_PLACE)?.trim().orEmpty().ifEmpty { "Expense" }
                val cardId = intent.getStringExtra(EXTRA_CARD_ID)
                val explicitCategoryId = intent.getStringExtra(EXTRA_CATEGORY_ID)

                if (amount <= 0.0 && place.isEmpty()) return

                val appContext = context.applicationContext
                val pendingResult = goAsync()
                receiverScope.launch {
                    try {
                        val db = AppDatabase.getInstance(appContext)
                        val dao = db.expenseDao()

                        val matchedCategoryId = explicitCategoryId
                            ?: resolveCategoryForMerchant(dao, place)

                        val resolvedCardId = cardId ?: dao.getMerchantSuggestionsOnce()
                            .firstOrNull { it.place.equals(place, ignoreCase = true) }
                            ?.cardId

                        val tx = TransactionEntity(
                            dateEpochDay = LocalDate.now().toEpochDay(),
                            place = place,
                            comments = "Auto-logged from bank alert",
                            amount = amount,
                            cardId = resolvedCardId,
                            categoryId = matchedCategoryId,
                            isNdf = false
                        )
                        dao.insertTransaction(tx)
                        AccountBalanceCoordinator.applyTransactionBalanceDelta(
                            dao = dao,
                            transaction = tx,
                            multiplier = 1.0
                        )

                        // Refresh both Home Screen Widgets and Ongoing Notification
                        ExpenselessWidgetProvider.updateAllWidgets(appContext)
                        QuickNotificationManager.refreshOngoingIfEnabled(appContext)

                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(
                                appContext,
                                "Logged ${String.format(Locale.US, "%.2f €", amount)} at $place",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_MICRO_QUICK_LOG -> {
                val amount = intent.getDoubleExtra(EXTRA_AMOUNT, 0.0)
                if (amount <= 0.0) return

                val appContext = context.applicationContext
                val pendingResult = goAsync()
                receiverScope.launch {
                    try {
                        val db = AppDatabase.getInstance(appContext)
                        val dao = db.expenseDao()
                        val defaultCardId = com.expenseless.app.domain.AccountResolutionHelper
                            .resolveDefaultCardId(dao.getAllCardsOnce())
                        val tx = TransactionEntity(
                            dateEpochDay = LocalDate.now().toEpochDay(),
                            place = "Quick Expense",
                            comments = "Quick-log +${String.format(Locale.US, "%.0f", amount)}€ from shade",
                            amount = amount,
                            cardId = defaultCardId,
                            categoryId = null,
                            isNdf = false
                        )
                        dao.insertTransaction(tx)
                        AccountBalanceCoordinator.applyTransactionBalanceDelta(
                            dao = dao,
                            transaction = tx,
                            multiplier = 1.0
                        )
                        ExpenselessWidgetProvider.updateAllWidgets(appContext)
                        QuickNotificationManager.refreshOngoingIfEnabled(appContext)

                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(
                                appContext,
                                "Quick-logged +${String.format(Locale.US, "%.2f €", amount)}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_UNDO_QUICK_LOG -> {
                val txId = intent.getStringExtra(EXTRA_TRANSACTION_ID) ?: return
                val appContext = context.applicationContext
                val pendingResult = goAsync()
                receiverScope.launch {
                    try {
                        val db = AppDatabase.getInstance(appContext)
                        val dao = db.expenseDao()
                        val tx = dao.getTransactionByIdOnce(txId) ?: return@launch
                        AccountBalanceCoordinator.applyTransactionBalanceDelta(
                            dao = dao,
                            transaction = tx,
                            multiplier = -1.0
                        )
                        dao.deleteTransaction(tx)
                        ExpenselessWidgetProvider.updateAllWidgets(appContext)
                        QuickNotificationManager.refreshOngoingIfEnabled(appContext)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_DISMISS_NOTIFICATION -> {
                // Notification already cancelled above
            }
        }
    }

    companion object {
        const val ACTION_CONFIRM_QUICK_LOG = "com.expenseless.app.ACTION_CONFIRM_QUICK_LOG"
        const val ACTION_MICRO_QUICK_LOG = "com.expenseless.app.ACTION_MICRO_QUICK_LOG"
        const val ACTION_UNDO_QUICK_LOG = "com.expenseless.app.ACTION_UNDO_QUICK_LOG"
        const val ACTION_DISMISS_NOTIFICATION = "com.expenseless.app.ACTION_DISMISS_NOTIFICATION"

        const val EXTRA_AMOUNT = "extra_amount"
        const val EXTRA_PLACE = "extra_place"
        const val EXTRA_CARD_ID = "extra_card_id"
        const val EXTRA_CATEGORY_ID = "extra_category_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_TRANSACTION_ID = "extra_transaction_id"

        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        suspend fun resolveCategoryForMerchant(dao: ExpenseDao, place: String): String? {
            val cleanPlace = place.trim()
            val merchantSuggestions = dao.getMerchantSuggestionsOnce()

            // 1. Exact or substring match from user's historical transactions
            val historicalMatch = merchantSuggestions.firstOrNull {
                it.place.equals(cleanPlace, ignoreCase = true) ||
                    cleanPlace.contains(it.place, ignoreCase = true) ||
                    it.place.contains(cleanPlace, ignoreCase = true)
            }
            if (historicalMatch?.categoryId != null) {
                return historicalMatch.categoryId
            }

            // 2. Keyword heuristics mapped to user's categories
            val categories = dao.getAllCategoriesOnce()
            if (categories.isEmpty()) return null

            val lowerPlace = cleanPlace.lowercase(Locale.ROOT)
            val targetCategoryName = when {
                lowerPlace.containsAny(
                    "carrefour", "monoprix", "auchan", "franprix", "leclerc",
                    "lidl", "intermarche", "picard", "naturalia", "biocoop", "supermarche"
                ) -> "Groceries"

                lowerPlace.containsAny(
                    "uber eats", "deliveroo", "restaurant", "bistro", "brasserie",
                    "boulangerie", "cafe", "coffee", "starbucks", "mcdonald", "burger", "pizza", "sushi"
                ) -> "Dining"

                lowerPlace.containsAny(
                    "sncf", "ratp", "navigo", "trainline", "uber", "bolt", "taxi",
                    "total", "esso", "shell", "sanef", "vinci", "parking", "velib", "lime"
                ) -> "Transport"

                lowerPlace.containsAny(
                    "amazon", "fnac", "darty", "zara", "uniqlo", "decathlon", "ikea", "leroy merlin", "apple"
                ) -> "Shopping"

                lowerPlace.containsAny(
                    "edf", "engie", "orange", "sfr", "bouygues", "free", "loyer", "assurance"
                ) -> "Housing & Bills"

                lowerPlace.containsAny(
                    "cinema", "ugc", "pathe", "mk2", "spotify", "netflix", "steam", "playstation"
                ) -> "Leisure"

                else -> null
            }

            if (targetCategoryName != null) {
                categories.findByName(targetCategoryName)?.let { return it.id }
            }

            // 3. Direct category name match or first non-NDF category fallback
            categories.firstOrNull { cleanPlace.contains(it.name, ignoreCase = true) }?.let {
                return it.id
            }

            return categories.firstOrNull { !it.name.equals("NDF", ignoreCase = true) }?.id
                ?: categories.first().id
        }

        private fun String.containsAny(vararg keywords: String): Boolean {
            return keywords.any { this.contains(it) }
        }

        private fun List<CategoryEntity>.findByName(name: String): CategoryEntity? {
            return firstOrNull { it.name.equals(name, ignoreCase = true) }
        }
    }
}
