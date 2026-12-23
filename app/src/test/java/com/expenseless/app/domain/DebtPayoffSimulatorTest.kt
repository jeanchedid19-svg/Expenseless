package com.expenseless.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DebtPayoffSimulatorTest {

    @Test
    fun avalancheBeatsOrMatchesSnowballOnInterestAndSavesVsBaseline() {
        val inputs = listOf(
            DebtAccountInput(id = "small_low", title = "Phone 0%", kind = "BNPL", balance = 600.0, aprPercent = 0.0, minimumMonthlyPayment = 100.0),
            DebtAccountInput(id = "big_high", title = "Auto Loan", kind = "LOAN", balance = 10_000.0, aprPercent = 12.0, minimumMonthlyPayment = 220.0),
            DebtAccountInput(id = "mid_med", title = "Personal", kind = "LOAN", balance = 3_000.0, aprPercent = 6.0, minimumMonthlyPayment = 100.0)
        )

        val comparison = DebtPayoffSimulator.compareStrategies(
            accounts = inputs,
            extraMonthlyBudget = 200.0,
            startDate = LocalDate.of(2026, 1, 1)
        )

        assertTrue(comparison.avalanche.totalInterestPaid <= comparison.snowball.totalInterestPaid + 0.01)
        assertTrue(comparison.interestSavedAvalancheVsBaseline > 0.0)
        assertTrue(comparison.monthsSavedAvalancheVsBaseline > 0)
        assertEquals("big_high", comparison.avalanche.payoffOrder.firstOrNull { it.id == "big_high" }?.id)
        assertEquals("small_low", comparison.snowball.payoffOrder.first().id)
        assertEquals(0.0, comparison.avalanche.balanceCurve.last(), 0.01)
    }

    @Test
    fun zeroBalanceReturnsImmediatePayoff() {
        val result = DebtPayoffSimulator.simulate(emptyList(), DebtPayoffStrategy.AVALANCHE, 100.0)
        assertEquals(0, result.monthsToPayoff)
        assertEquals(0.0, result.totalInterestPaid, 0.0)
    }
}
