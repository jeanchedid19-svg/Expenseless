package com.expenseless.app.widget

import android.content.Context
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.PreferencesKeys
import com.expenseless.app.domain.BillingCycleCalculator
import com.expenseless.app.domain.DashboardAnalytics
import com.expenseless.app.ui.theme.AppThemeStyle
import java.time.LocalDate
import java.util.Locale

data class EnvelopeWidgetRow(
    val name: String,
    val spent: Double,
    val limit: Double,
    val remaining: Double,
    val progressPercent: Int
)

data class WidgetSnapshot(
    val themeStyle: AppThemeStyle,
    val currencySymbol: String,
    val isMasked: Boolean,
    val cycleLabel: String,
    val netSpend: Double,
    val monthlyBudget: Double,
    val budgetProgress: Float,
    val safeDailyAllowance: Double,
    val daysRemaining: Int,
    val envelopes: List<EnvelopeWidgetRow>,
    val sparklineMetric: String,
    val headlineSeriesValue: Double,
    val seriesDeltaPercent: Double?,
    val seriesPoints: List<Double>
)

object WidgetDataLoader {

    fun formatWidgetAmount(amount: Double, currencySymbol: String, masked: Boolean): String {
        return if (masked) {
            "•••• $currencySymbol"
        } else {
            String.format(Locale.US, "%.2f %s", amount, currencySymbol)
        }
    }

    fun selectTopEnvelopes(rows: List<EnvelopeWidgetRow>, limit: Int = 4): List<EnvelopeWidgetRow> {
        return rows
            .sortedWith(compareByDescending<EnvelopeWidgetRow> { it.progressPercent }.thenBy { it.remaining })
            .take(limit)
    }

    suspend fun load(context: Context): WidgetSnapshot {
        val db = AppDatabase.getInstance(context)
        val dao = db.expenseDao()
        val setting = dao.getCycleSettingOnce()
        val startDay = setting?.startDay ?: 26
        val budget = setting?.monthlyBudget ?: 2200.0

        val cycleWindow = BillingCycleCalculator.calculateCycle(
            referenceDate = LocalDate.now(),
            startDay = startDay,
            cycleOffset = 0
        )
        val transactions = dao.getTransactionsInRangeOnce(cycleWindow.startEpochDay, cycleWindow.endEpochDay)
        val summary = DashboardAnalytics.computeSummary(
            cycleWindow = cycleWindow,
            monthlyBudget = budget,
            cycleTransactions = transactions
        )

        val prefs = context.getSharedPreferences(PreferencesKeys.PREFS_NAME, Context.MODE_PRIVATE)
        val themeStyle = AppThemeStyle.fromPref(prefs.getString("pref_app_theme_style", AppThemeStyle.WARM_LIGHT.name))
        val currencySymbol = prefs.getString("pref_currency_symbol", "€") ?: "€"
        val isPrivacyBlur = prefs.getBoolean("pref_privacy_blur_enabled", false)
        val maskWidgets = prefs.getBoolean(PreferencesKeys.WIDGET_MASK_AMOUNTS, false)
        val isMasked = isPrivacyBlur || maskWidgets
        val sparklineMetric = prefs.getString(PreferencesKeys.WIDGET_SPARKLINE_METRIC, "NET_WORTH") ?: "NET_WORTH"

        val categoriesById = dao.getAllCategoriesOnce().associateBy { it.id }
        val spendByCategory = transactions
            .filter { !it.transaction.isNdf && it.transaction.transactionStatus != "SCHEDULED" && it.transaction.amount > 0.0 }
            .groupBy { it.transaction.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.transaction.amount } }

        val envelopeRows = db.envelopeDao().getAllOnce().filter { it.isActive }.map { env ->
            val spent = spendByCategory[env.categoryId] ?: 0.0
            val limit = env.monthlyCap.coerceAtLeast(0.01)
            val pct = ((spent / limit) * 100.0).toInt().coerceIn(0, 100)
            EnvelopeWidgetRow(
                name = categoriesById[env.categoryId]?.name ?: env.categoryId,
                spent = spent,
                limit = env.monthlyCap,
                remaining = env.monthlyCap - spent,
                progressPercent = pct
            )
        }

        val points: List<Double>
        val headlineValue: Double
        val deltaPct: Double?
        if (sparklineMetric == "CYCLE_SPEND") {
            val dailyMap = transactions
                .filter { !it.transaction.isNdf && it.transaction.amount > 0.0 }
                .groupBy { it.transaction.dateEpochDay }
                .mapValues { (_, list) -> list.sumOf { it.transaction.amount } }
            var running = 0.0
            points = (cycleWindow.startEpochDay..LocalDate.now().toEpochDay().coerceAtMost(cycleWindow.endEpochDay))
                .map { day ->
                    running += dailyMap[day] ?: 0.0
                    running
                }
            headlineValue = summary.netSpend
            deltaPct = if (budget > 0.0) ((summary.netSpend / budget) * 100.0) else null
        } else {
            val snapshots = dao.getAllNetWorthSnapshotsOnce().sortedBy { it.snapshotDateEpochDay }.takeLast(30)
            points = snapshots.map { it.netWorth }
            headlineValue = snapshots.lastOrNull()?.netWorth ?: 0.0
            val first = snapshots.firstOrNull()?.netWorth
            deltaPct = if (first != null && first != 0.0) ((headlineValue - first) / kotlin.math.abs(first)) * 100.0 else null
        }

        val formatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM")
        return WidgetSnapshot(
            themeStyle = themeStyle,
            currencySymbol = currencySymbol,
            isMasked = isMasked,
            cycleLabel = "${cycleWindow.startDate.format(formatter)} – ${cycleWindow.endDate.format(formatter)}",
            netSpend = summary.netSpend,
            monthlyBudget = budget,
            budgetProgress = summary.budgetProgress,
            safeDailyAllowance = summary.recommendedDailyAllowance,
            daysRemaining = cycleWindow.daysRemaining,
            envelopes = selectTopEnvelopes(envelopeRows, 4),
            sparklineMetric = sparklineMetric,
            headlineSeriesValue = headlineValue,
            seriesDeltaPercent = deltaPct,
            seriesPoints = points
        )
    }
}
