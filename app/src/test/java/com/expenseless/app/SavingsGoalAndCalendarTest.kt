package com.expenseless.app

import com.expenseless.app.data.SavingsGoalEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.CashFlowCalendarCalculator
import com.expenseless.app.domain.SavingsGoalCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SavingsGoalAndCalendarTest {

    @Test
    fun `savings goal progress computes fraction and ETA months`() {
        val goal = SavingsGoalEntity(
            id = "g1",
            name = "Emergency Fund",
            targetAmount = 1000.0,
            currentAmount = 250.0,
            monthlyContributionTarget = 250.0
        )
        val progress = SavingsGoalCalculator.computeProgress(goal)
        assertEquals(0.25f, progress.progressFraction, 0.001f)
        assertEquals(750.0, progress.remainingAmount, 0.001)
        assertEquals(3, progress.projectedMonthsToGoal)
    }

    @Test
    fun `detects over-allocated accounts`() {
        val goals = listOf(
            SavingsGoalEntity(id = "g1", name = "A", targetAmount = 1000.0, currentAmount = 600.0, linkedAccountId = "acc_1"),
            SavingsGoalEntity(id = "g2", name = "B", targetAmount = 1000.0, currentAmount = 500.0, linkedAccountId = "acc_1")
        )
        val over = SavingsGoalCalculator.findOverAllocatedAccounts(goals, mapOf("acc_1" to 1000.0))
        assertTrue("acc_1" in over)
    }

    @Test
    fun `calendar aggregates monthly spend`() {
        val month = YearMonth.of(2026, 12)
        val txs = listOf(
            TransactionEntity(
                id = "t1",
                dateEpochDay = LocalDate.of(2026, 12, 5).toEpochDay(),
                place = "Cafe",
                amount = 12.50,
                cardId = null,
                categoryId = null
            )
        )
        val cal = CashFlowCalendarCalculator.buildMonth(month, txs, emptyList(), emptyList())
        assertEquals(31, cal.days.size)
        assertEquals(12.50, cal.totalSpend, 0.001)
    }
}
