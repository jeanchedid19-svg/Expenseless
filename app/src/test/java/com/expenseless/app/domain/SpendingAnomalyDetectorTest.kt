package com.expenseless.app.domain

import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.TransactionEntity
import org.junit.Assert.assertTrue
import org.junit.Test

class SpendingAnomalyDetectorTest {

    @Test
    fun detectsCashCrunchDuplicateAndRespectsDismissedIds() {
        val cats = listOf(CategoryEntity("cat_subs", "Subs", "Subscriptions", "#6366F1"))
        val txs = listOf(
            TransactionEntity("d1", 198L, "Netflix", "", 15.99, "c1", "cat_subs"),
            TransactionEntity("d2", 199L, "Netflix", "", 15.99, "c1", "cat_subs")
        )
        val forecast = CashFlowForecastSummary(checkingTotal = 1000.0, totalTrueFreeCash = 50.0)

        val alerts = SpendingAnomalyDetector.detect(
            transactions = txs,
            categories = cats,
            forecastSummary = forecast,
            cycleStartEpochDay = 175L,
            cycleEndEpochDay = 204L,
            todayEpochDay = 200L,
            lowBalanceWarningEur = 200.0
        )

        val kinds = alerts.map { it.kind }.toSet()
        assertTrue(AnomalyKind.CASH_CRUNCH_WARNING in kinds)
        assertTrue(AnomalyKind.DUPLICATE_CHARGE_SUSPECT in kinds)

        val filtered = SpendingAnomalyDetector.detect(
            transactions = txs,
            categories = cats,
            forecastSummary = forecast,
            cycleStartEpochDay = 175L,
            cycleEndEpochDay = 204L,
            todayEpochDay = 200L,
            lowBalanceWarningEur = 200.0,
            dismissedIds = setOf("cash_crunch_200")
        )
        assertTrue(filtered.none { it.id == "cash_crunch_200" })
    }

    @Test
    fun detectsMerchantSpikeAndCategoryPacingAlert() {
        val cats = listOf(CategoryEntity("cat_food", "Food", "Restaurant", "#F59E0B"))
        val txs = listOf(
            TransactionEntity("p1", 120L, "Boulangerie", "", 20.0, "c1", "cat_food"),
            TransactionEntity("p2", 130L, "Boulangerie", "", 20.0, "c1", "cat_food"),
            TransactionEntity("s1", 195L, "Boulangerie", "", 80.0, "c1", "cat_food")
        )

        val alerts = SpendingAnomalyDetector.detect(
            transactions = txs,
            categories = cats,
            forecastSummary = CashFlowForecastSummary(checkingTotal = 2000.0, totalTrueFreeCash = 1500.0),
            cycleStartEpochDay = 175L,
            cycleEndEpochDay = 204L,
            todayEpochDay = 200L,
            lowBalanceWarningEur = 200.0
        )

        val kinds = alerts.map { it.kind }.toSet()
        assertTrue(AnomalyKind.MERCHANT_SPIKE in kinds)
        assertTrue(AnomalyKind.CATEGORY_PACING_ALERT in kinds)

        // All alert IDs must be stable and comma-free for SharedPreferences CSV persistence
        alerts.forEach { assertTrue("Alert ID must not contain comma: ${it.id}", ',' !in it.id) }
        val persistedCsv = alerts.joinToString(",") { it.id }
        val reloadedIds = persistedCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val afterDismiss = SpendingAnomalyDetector.detect(
            transactions = txs,
            categories = cats,
            forecastSummary = CashFlowForecastSummary(checkingTotal = 2000.0, totalTrueFreeCash = 1500.0),
            cycleStartEpochDay = 175L,
            cycleEndEpochDay = 204L,
            todayEpochDay = 200L,
            lowBalanceWarningEur = 200.0,
            dismissedIds = reloadedIds
        )
        assertTrue(afterDismiss.isEmpty())
    }
}
