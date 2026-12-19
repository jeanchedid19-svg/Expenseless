package com.expenseless.app

import com.expenseless.app.data.CategoryEnvelopeEntity
import com.expenseless.app.domain.CategoryEnvelopeCalculator
import com.expenseless.app.domain.EnvelopeHealth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CategoryEnvelopeCalculatorTest {

    @Test
    fun computesRolloverSurplusAndCap() {
        val env = CategoryEnvelopeEntity(
            id = "e1",
            categoryId = "cat_groceries",
            monthlyCap = 400.0,
            rolloverMode = "ROLLOVER_SURPLUS",
            rolloverCap = 150.0,
            currentBalanceCarryover = 50.0
        )
        val status = CategoryEnvelopeCalculator.computeStatus(env, spentInCycle = 300.0, todayEpochDay = 20000L)
        assertEquals(450.0, status.effectiveCap, 0.01)
        assertEquals(150.0, status.remaining, 0.01)
        assertEquals(EnvelopeHealth.SAFE, status.health)

        val closing = CategoryEnvelopeCalculator.computeClosingCarryover(env, spentInCycle = 200.0)
        assertEquals(150.0, closing, 0.01) // clamped by rolloverCap
    }

    @Test
    fun computesRolloverBothAndSinkingFundSuggestion() {
        val both = CategoryEnvelopeEntity(
            id = "e2",
            categoryId = "cat_dining",
            monthlyCap = 200.0,
            rolloverMode = "ROLLOVER_BOTH",
            currentBalanceCarryover = 0.0
        )
        assertEquals(-40.0, CategoryEnvelopeCalculator.computeClosingCarryover(both, 240.0), 0.01)

        val sinking = CategoryEnvelopeEntity(
            id = "e3",
            categoryId = "cat_insurance",
            monthlyCap = 100.0,
            rolloverMode = "SINKING_FUND",
            sinkingTargetAmount = 600.0,
            sinkingTargetDateEpochDay = 20090L,
            currentBalanceCarryover = 0.0
        )
        val status = CategoryEnvelopeCalculator.computeStatus(sinking, spentInCycle = 0.0, todayEpochDay = 20000L)
        assertNotNull(status.suggestedMonthlyContribution)
        assertEquals(200.0, status.suggestedMonthlyContribution!!, 0.01)
    }
}
