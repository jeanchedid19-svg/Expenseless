package com.expenseless.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.expenseless.app.MainActivity
import com.expenseless.app.R
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.domain.BillingCycleCalculator
import com.expenseless.app.domain.BurnRateNotificationFormatter
import com.expenseless.app.domain.DailyLimitVerdict
import com.expenseless.app.domain.DailySummaryCalculator
import com.expenseless.app.domain.DailySummaryReport
import com.expenseless.app.domain.DashboardAnalytics
import com.expenseless.app.domain.QuinzaineOptimizerCalculator
import com.expenseless.app.domain.SubscriptionAndLoanManager
import com.expenseless.app.receiver.QuickLogReceiver
import com.expenseless.app.widget.ExpenselessWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

object QuickNotificationManager {

    const val CHANNEL_PERSISTENT_ID = "channel_expenseless_persistent"
    const val CHANNEL_DETECTIONS_ID = "channel_expenseless_detections"
    const val CHANNEL_DAILY_SUMMARY_ID = "channel_expenseless_daily_summary"
    private const val NOTIFICATION_PERSISTENT_ID = 1001
    private const val NOTIFICATION_DAILY_SUMMARY_ID = 1002
    private const val NOTIFICATION_SUBSCRIPTION_RENEWAL_ID = 1003
    private const val NOTIFICATION_QUINZAINE_NUDGE_ID = 1004
    private val notificationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val persistentChannel = NotificationChannel(
                CHANNEL_PERSISTENT_ID,
                "Persistent Quick Add",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows current cycle spend and a 1-tap button to add an expense"
                setShowBadge(false)
            }

            val detectionsChannel = NotificationChannel(
                CHANNEL_DETECTIONS_ID,
                "Bank Payment Detections",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a bank payment notification is detected with 1-tap logging"
                enableVibration(true)
                setShowBadge(true)
            }

            val dailySummaryChannel = NotificationChannel(
                CHANNEL_DAILY_SUMMARY_ID,
                "Daily Spending Summary",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Evening summary of today's merchants, limit check & updated daily pace"
                enableVibration(true)
                setShowBadge(true)
            }

            notificationManager.createNotificationChannel(persistentChannel)
            notificationManager.createNotificationChannel(detectionsChannel)
            notificationManager.createNotificationChannel(dailySummaryChannel)
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun refreshOngoingIfEnabled(context: Context) {
        val prefs = context.getSharedPreferences("expenseless_preferences", Context.MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("pref_ongoing_quick_add", false)
        if (isEnabled) {
            updateOngoingNotification(context, true)
        }
    }

    fun updateOngoingNotification(context: Context, isEnabled: Boolean) {
        val appContext = context.applicationContext
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (!isEnabled) {
            notificationManager.cancel(NOTIFICATION_PERSISTENT_ID)
            return
        }

        if (!canPostNotifications(appContext)) return

        createNotificationChannels(appContext)

        notificationScope.launch {
            try {
                val db = AppDatabase.getInstance(appContext)
                val dao = db.expenseDao()
                val setting = dao.getCycleSettingOnce()
                val startDay = setting?.startDay ?: 26
                val budget = setting?.monthlyBudget ?: 2200.0

                val cycleWindow = BillingCycleCalculator.calculateCycle(
                    referenceDate = LocalDate.now(),
                    startDay = startDay,
                    cycleOffset = 0
                )

                val transactions = dao.getTransactionsInRangeOnce(
                    cycleWindow.startEpochDay,
                    cycleWindow.endEpochDay
                )

                val summary = DashboardAnalytics.computeSummary(
                    cycleWindow = cycleWindow,
                    monthlyBudget = budget,
                    cycleTransactions = transactions
                )

                val openIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openPendingIntent = PendingIntent.getActivity(
                    appContext,
                    101,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val quickAddIntent = Intent(appContext, MainActivity::class.java).apply {
                    action = ExpenselessWidgetProvider.ACTION_QUICK_ADD
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val quickAddPendingIntent = PendingIntent.getActivity(
                    appContext,
                    102,
                    quickAddIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val prefs = appContext.getSharedPreferences("expenseless_preferences", Context.MODE_PRIVATE)
                val todayEpochDay = LocalDate.now().toEpochDay()
                val spentToday = transactions
                    .filter { it.transaction.dateEpochDay == todayEpochDay && it.transaction.amount > 0.0 && !it.transaction.isNdf }
                    .sumOf { it.transaction.amount }
                val totalDays = (cycleWindow.endEpochDay - cycleWindow.startEpochDay + 1).coerceAtLeast(1)
                val elapsedDays = (todayEpochDay - cycleWindow.startEpochDay + 1).coerceIn(0, totalDays)
                val cycleProgressPercent = ((elapsedDays.toDouble() / totalDays.toDouble()) * 100.0).toInt()
                val micro1 = prefs.getFloat(com.expenseless.app.data.PreferencesKeys.MICRO_LOG_AMOUNT_1, 5f).toDouble()
                val micro2 = prefs.getFloat(com.expenseless.app.data.PreferencesKeys.MICRO_LOG_AMOUNT_2, 15f).toDouble()
                val micro3 = prefs.getFloat(com.expenseless.app.data.PreferencesKeys.MICRO_LOG_AMOUNT_3, 30f).toDouble()
                val content = BurnRateNotificationFormatter.format(
                    safeDailyAllowance = summary.recommendedDailyAllowance,
                    daysRemaining = cycleWindow.daysRemaining,
                    spentToday = spentToday,
                    cycleProgressPercent = cycleProgressPercent,
                    microAmounts = listOf(micro1, micro2, micro3)
                )

                val hideOnLock = prefs.getBoolean(com.expenseless.app.data.PreferencesKeys.HIDE_AMOUNTS_ON_LOCKSCREEN, false) ||
                    prefs.getBoolean(com.expenseless.app.data.PreferencesKeys.PRIVACY_BLUR_ENABLED, false)

                val publicRedacted = NotificationCompat.Builder(appContext, CHANNEL_PERSISTENT_ID)
                    .setSmallIcon(R.drawable.ic_stat_expenseless)
                    .setContentTitle(content.redactedTitle)
                    .setContentText(content.redactedSubtitle)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .build()

                val builder = NotificationCompat.Builder(appContext, CHANNEL_PERSISTENT_ID)
                    .setSmallIcon(R.drawable.ic_stat_expenseless)
                    .setContentTitle(if (hideOnLock) content.redactedTitle else content.title)
                    .setContentText(if (hideOnLock) content.redactedSubtitle else content.subtitle)
                    .setOngoing(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setPublicVersion(publicRedacted)
                    .setContentIntent(openPendingIntent)

                content.microAmounts.forEachIndexed { idx, amt ->
                    val microIntent = Intent(appContext, QuickLogReceiver::class.java).apply {
                        action = QuickLogReceiver.ACTION_MICRO_QUICK_LOG
                        putExtra(QuickLogReceiver.EXTRA_AMOUNT, amt)
                    }
                    val microPi = PendingIntent.getBroadcast(
                        appContext,
                        110 + idx,
                        microIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val label = if (amt % 1.0 == 0.0) "+${amt.toInt()} €" else String.format(Locale.US, "+%.2f €", amt)
                    builder.addAction(R.drawable.ic_add_white, label, microPi)
                }

                notificationManager.notify(NOTIFICATION_PERSISTENT_ID, builder.build())
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun postDetectedPaymentNotification(
        context: Context,
        amount: Double,
        place: String,
        cardId: String?,
        cardName: String?,
        categoryId: String? = null,
        rawDetectionId: Int = ((System.currentTimeMillis() and 0x7FFFFFFF) % 80000 + 2000).toInt()
    ) {
        val appContext = context.applicationContext
        if (!canPostNotifications(appContext)) return

        createNotificationChannels(appContext)

        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val prefs = appContext.getSharedPreferences("expenseless_preferences", Context.MODE_PRIVATE)
        val currencySymbol = prefs.getString("pref_currency_symbol", "€") ?: "€"
        val displayCard = cardName ?: "Card"
        val formattedAmount = String.format(Locale.US, "%.2f %s", amount, currencySymbol)

        // 1. Confirm & Log right away (1-Tap background save!)
        val confirmIntent = Intent(appContext, QuickLogReceiver::class.java).apply {
            action = QuickLogReceiver.ACTION_CONFIRM_QUICK_LOG
            putExtra(QuickLogReceiver.EXTRA_AMOUNT, amount)
            putExtra(QuickLogReceiver.EXTRA_PLACE, place)
            putExtra(QuickLogReceiver.EXTRA_CARD_ID, cardId)
            putExtra(QuickLogReceiver.EXTRA_CATEGORY_ID, categoryId)
            putExtra(QuickLogReceiver.EXTRA_NOTIFICATION_ID, rawDetectionId)
        }
        val confirmPendingIntent = PendingIntent.getBroadcast(
            appContext,
            rawDetectionId,
            confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 2. Edit & Review before saving
        val editIntent = Intent(appContext, MainActivity::class.java).apply {
            action = ExpenselessWidgetProvider.ACTION_QUICK_ADD
            putExtra(MainActivity.EXTRA_PREFILL_AMOUNT, amount)
            putExtra(MainActivity.EXTRA_PREFILL_PLACE, place)
            putExtra(MainActivity.EXTRA_PREFILL_CARD_ID, cardId)
            putExtra(MainActivity.EXTRA_PREFILL_CATEGORY_ID, categoryId)
            putExtra(QuickLogReceiver.EXTRA_NOTIFICATION_ID, rawDetectionId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val editPendingIntent = PendingIntent.getActivity(
            appContext,
            rawDetectionId + 1000,
            editIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 3. Dismiss Intent
        val dismissIntent = Intent(appContext, QuickLogReceiver::class.java).apply {
            action = QuickLogReceiver.ACTION_DISMISS_NOTIFICATION
            putExtra(QuickLogReceiver.EXTRA_NOTIFICATION_ID, rawDetectionId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            appContext,
            rawDetectionId + 2000,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_DETECTIONS_ID)
            .setSmallIcon(R.drawable.ic_stat_expenseless)
            .setContentTitle("Log $formattedAmount at $place?")
            .setContentText("Detected on $displayCard • Tap to record or edit")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(editPendingIntent)
            .addAction(
                R.drawable.ic_stat_expenseless,
                "✓ LOG NOW",
                confirmPendingIntent
            )
            .addAction(
                R.drawable.ic_add_white,
                "EDIT",
                editPendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "IGNORE",
                dismissPendingIntent
            )
            .build()

        notificationManager.notify(rawDetectionId, notification)
    }

    fun sendDailySummaryNow(context: Context) {
        val appContext = context.applicationContext
        notificationScope.launch {
            try {
                sendDailySummaryInternal(appContext)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun sendDailySummaryInternal(context: Context) {
        val appContext = context.applicationContext
        val db = AppDatabase.getInstance(appContext)
        val dao = db.expenseDao()
        val setting = dao.getCycleSettingOnce()
        val startDay = setting?.startDay ?: 26
        val budget = setting?.monthlyBudget ?: 2200.0
        val today = LocalDate.now()

        val cycleWindow = BillingCycleCalculator.calculateCycle(
            referenceDate = today,
            startDay = startDay,
            cycleOffset = 0
        )
        val cycleTransactions = dao.getTransactionsInRangeOnce(
            cycleWindow.startEpochDay,
            cycleWindow.endEpochDay
        )

        val prefs = appContext.getSharedPreferences(DailySummaryScheduler.PREFS_NAME, Context.MODE_PRIVATE)
        val currencySymbol = prefs.getString("pref_currency_symbol", "€") ?: "€"
        val excludeFixed = prefs.getBoolean(DailySummaryScheduler.PREF_DAILY_SUMMARY_EXCLUDE_FIXED, true)

        val report = DailySummaryCalculator.compute(
            today = today,
            cycleWindow = cycleWindow,
            monthlyBudget = budget,
            cycleTransactions = cycleTransactions,
            currencySymbol = currencySymbol,
            excludeFixedBillsFromLimit = excludeFixed
        )

        postDailySummaryNotification(appContext, report)
        ExpenselessWidgetProvider.updateAllWidgets(appContext)
    }

    fun postDailySummaryNotification(context: Context, report: DailySummaryReport) {
        val appContext = context.applicationContext
        if (!canPostNotifications(appContext)) return
        createNotificationChannels(appContext)

        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val openSummaryIntent = Intent(appContext, MainActivity::class.java).apply {
            action = DailySummaryScheduler.ACTION_OPEN_DAILY_SUMMARY
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openSummaryPendingIntent = PendingIntent.getActivity(
            appContext,
            105,
            openSummaryIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (report.todayTransactions.isEmpty()) {
            "Daily Summary • Zero-spend day!"
        } else {
            "Daily Summary • ${DailySummaryCalculator.formatMoney(report.todayTotalSpend, report.currencySymbol)} spent"
        }
        val updatedLimitText = "New daily limit: ${DailySummaryCalculator.formatMoney(report.updatedDailyLimit, report.currencySymbol)}/day"
        val summaryLine = "${report.statusNote} • $updatedLimitText"

        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(title)
            .setSummaryText(updatedLimitText)

        if (report.todayTransactions.isEmpty()) {
            inboxStyle.addLine("No confirmed purchases logged today.")
        } else {
            report.todayTransactions.take(5).forEach { item ->
                val fixedTag = if (item.isFixedBill) " [Fixed]" else ""
                inboxStyle.addLine(
                    "• ${item.place} — ${DailySummaryCalculator.formatMoney(item.amount, report.currencySymbol)} (${item.cardName})$fixedTag"
                )
            }
            if (report.todayTransactions.size > 5) {
                inboxStyle.addLine("+${report.todayTransactions.size - 5} more transactions today")
            }
        }
        inboxStyle.addLine(report.statusNote)
        inboxStyle.addLine(
            "Updated limit: ${DailySummaryCalculator.formatMoney(report.updatedDailyLimit, report.currencySymbol)}/day (${report.remainingDaysAfterToday}d left)"
        )

        val priority = if (report.verdict == DailyLimitVerdict.OVER_LIMIT) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_DAILY_SUMMARY_ID)
            .setSmallIcon(R.drawable.ic_stat_expenseless)
            .setContentTitle(title)
            .setContentText(summaryLine)
            .setStyle(inboxStyle)
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(openSummaryPendingIntent)
            .build()

        notificationManager.notify(NOTIFICATION_DAILY_SUMMARY_ID, notification)
    }

    suspend fun postUpcomingSubscriptionRenewalAlerts(context: Context) {
        val appContext = context.applicationContext
        if (!canPostNotifications(appContext)) return
        createNotificationChannels(appContext)
        val dao = AppDatabase.getInstance(appContext).expenseDao()
        val subs = dao.getAllSubscriptionsOnce()
        if (subs.isEmpty()) return
        val cards = dao.getAllCardsOnce()
        val categories = dao.getAllCategoriesOnce()
        val subTxs = dao.getAllTransactionEntitiesOnce().filter { it.subscriptionId != null }
        val today = LocalDate.now()
        val summary = SubscriptionAndLoanManager.computeSubscriptionHubSummary(
            subscriptions = subs,
            subscriptionTransactions = subTxs,
            cards = cards,
            categories = categories,
            today = today
        )
        val dueSoon = summary.subscriptions.filter { it.isRenewalSoon }
        if (dueSoon.isEmpty()) return

        val prefs = appContext.getSharedPreferences(DailySummaryScheduler.PREFS_NAME, Context.MODE_PRIVATE)
        val currencySymbol = prefs.getString("pref_currency_symbol", "€") ?: "€"
        val alertSignature = "${today.toEpochDay()}:${dueSoon.joinToString(",") { it.subscription.id }}"
        if (prefs.getString("pref_last_sub_renewal_alert_sig", null) == alertSignature) return
        prefs.edit().putString("pref_last_sub_renewal_alert_sig", alertSignature).apply()

        val first = dueSoon.first()
        val daysText = if (first.daysUntilNextRenewal == 0L) "today" else "in ${first.daysUntilNextRenewal}d"
        val contentTitle = if (dueSoon.size == 1) {
            "Renewal Alert: ${first.subscription.title} ($daysText)"
        } else {
            "${dueSoon.size} Subscriptions Renewing Soon"
        }
        val contentBody = dueSoon.take(3).joinToString(" • ") { item ->
            val d = if (item.daysUntilNextRenewal == 0L) "today" else "in ${item.daysUntilNextRenewal}d"
            "${item.subscription.title} ${String.format(Locale.US, "%.2f %s", item.subscription.amount, currencySymbol)} ($d)"
        }
        val openIntent = PendingIntent.getActivity(
            appContext,
            502,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(appContext, CHANNEL_DAILY_SUMMARY_ID)
            .setSmallIcon(R.drawable.ic_stat_expenseless)
            .setContentTitle(contentTitle)
            .setContentText(contentBody)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        notificationManager.notify(NOTIFICATION_SUBSCRIPTION_RENEWAL_ID, notification)
    }

    suspend fun postQuinzaineNudgeNotification(context: Context) {
        val appContext = context.applicationContext
        if (!canPostNotifications(appContext)) return
        val prefs = appContext.getSharedPreferences(com.expenseless.app.data.PreferencesKeys.PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(com.expenseless.app.data.PreferencesKeys.QUINZAINE_NUDGES_ENABLED, true)) return

        val today = LocalDate.now()
        if (!QuinzaineOptimizerCalculator.isNudgeDay(today)) return
        if (prefs.getLong(com.expenseless.app.data.PreferencesKeys.LAST_QUINZAINE_NUDGE_EPOCH_DAY, -1L) == today.toEpochDay()) return

        val dao = AppDatabase.getInstance(appContext).expenseDao()
        val accounts = dao.getAllAccountsOnce()
        val transfers = dao.getAllAccountTransfersOnce()
        val report = QuinzaineOptimizerCalculator.computeReport(accounts, transfers, today)
        if (report.totalHeadroomAcrossRegulated <= 0.0) return

        createNotificationChannels(appContext)
        prefs.edit().putLong(com.expenseless.app.data.PreferencesKeys.LAST_QUINZAINE_NUDGE_EPOCH_DAY, today.toEpochDay()).apply()

        val hideAmounts = prefs.getBoolean(com.expenseless.app.data.PreferencesKeys.HIDE_AMOUNTS_ON_LOCKSCREEN, false) ||
            prefs.getBoolean(com.expenseless.app.data.PreferencesKeys.PRIVACY_BLUR_ENABLED, false)
        val currencySymbol = prefs.getString(com.expenseless.app.data.PreferencesKeys.CURRENCY_SYMBOL, "€") ?: "€"
        val title = "Quinzaine Deposit Cutoff Tomorrow"
        val body = if (hideAmounts) {
            "Transfer to regulated savings before midnight to lock in interest."
        } else {
            "Deposit before midnight • ${String.format(Locale.US, "%,.0f", report.totalHeadroomAcrossRegulated)} $currencySymbol headroom left."
        }

        val openIntent = PendingIntent.getActivity(
            appContext,
            504,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(appContext, CHANNEL_DAILY_SUMMARY_ID)
            .setSmallIcon(R.drawable.ic_stat_expenseless)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        notificationManager.notify(NOTIFICATION_QUINZAINE_NUDGE_ID, notification)
    }
}
