package com.expenseless.app

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CategoryEnvelopeEntity
import com.expenseless.app.data.ReceiptAttachmentEntity
import com.expenseless.app.data.SavingsGoalEntity
import com.expenseless.app.domain.CashFlowForecastSummary
import com.expenseless.app.domain.CashFlowSurplusSummary
import com.expenseless.app.domain.PaydayRoutineCalculator
import com.expenseless.app.domain.PaydayStepKind
import com.expenseless.app.domain.ReceiptLineSplitCalculator
import com.expenseless.app.domain.ReceiptSplitBucket
import com.expenseless.app.domain.ReceiptSplitLine
import com.expenseless.app.domain.ReceiptVaultCalculator
import com.expenseless.app.domain.VaultExpiryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PaydayRoutineAndVaultTest {

    @Test
    fun paydayRoutineDetectsQuinzaineAndPlannedAllocations() {
        val plan = PaydayRoutineCalculator.buildPlan(
            forecastSummary = CashFlowForecastSummary(),
            savingsGoals = listOf(SavingsGoalEntity(id = "g1", name = "Trip", targetAmount = 2000.0, monthlyContributionTarget = 200.0)),
            envelopes = listOf(CategoryEnvelopeEntity(id = "e1", categoryId = "cat_food", monthlyCap = 400.0)),
            accounts = listOf(AccountEntity(id = "a1", name = "Livret A", type = "SAVINGS", colorHex = "#10B981", balance = 3000.0)),
            surplusSummary = CashFlowSurplusSummary(investableSurplus = 350.0),
            today = LocalDate.of(2026, 12, 29)
        )
        assertTrue(plan.isQuinzaineOptimalWindow)
        assertTrue(plan.steps.any { it.kind == PaydayStepKind.LIVRET_QUINZAINE_CHECK })
        assertEquals(550.0, plan.totalPlannedAllocationEur, 0.01)
    }

    @Test
    fun receiptVaultClassifiesExpiringReturnsAndWarranties() {
        val today = 20_000L
        val receipts = listOf(
            ReceiptAttachmentEntity(
                id = "r1", localFilePath = "/tmp/1.jpg", extractedMerchant = "Fnac",
                returnDeadlineEpochDay = today + 5, warrantyExpiryEpochDay = today + 300
            ),
            ReceiptAttachmentEntity(
                id = "r2", localFilePath = "/tmp/2.jpg", extractedMerchant = "IKEA",
                returnDeadlineEpochDay = today - 2, warrantyExpiryEpochDay = today + 10
            )
        )
        val summary = ReceiptVaultCalculator.summarize(receipts, today)
        assertEquals(2, summary.expiringSoonCount)
        assertEquals(VaultExpiryStatus.EXPIRING_SOON, summary.items.first { it.receipt.id == "r1" }.returnStatus)
        assertEquals(VaultExpiryStatus.EXPIRED, summary.items.first { it.receipt.id == "r2" }.returnStatus)
        assertEquals(VaultExpiryStatus.EXPIRING_SOON, summary.items.first { it.receipt.id == "r2" }.warrantyStatus)
    }

    @Test
    fun receiptLineSplitComputesBucketTotalsAndRemainder() {
        val summary = ReceiptLineSplitCalculator.computeSummary(
            lines = listOf(
                ReceiptSplitLine("1", "Hotel Room", 120.0, ReceiptSplitBucket.NDF),
                ReceiptSplitLine("2", "Minibar", 15.0, ReceiptSplitBucket.PERSONAL),
                ReceiptSplitLine("3", "Shared Dinner", 45.0, ReceiptSplitBucket.SHARED_SPLIT)
            ),
            receiptTotal = 200.0
        )
        assertEquals(120.0, summary.ndfTotal, 0.01)
        assertEquals(15.0, summary.personalTotal, 0.01)
        assertEquals(45.0, summary.sharedTotal, 0.01)
        assertEquals(20.0, summary.unassignedRemainder, 0.01)
    }
}
