package com.expenseless.app

import com.expenseless.app.domain.NoSpendHeatmapCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class NoSpendHeatmapCalculatorTest {

    @Test
    fun computesNoSpendDaysAndStreaks() {
        val summary = NoSpendHeatmapCalculator.compute(
            startEpochDay = 100L,
            endEpochDay = 105L,
            todayEpochDay = 105L,
            dailySpend = mapOf(
                100L to 0.0,
                101L to 0.0,
                102L to 25.0,
                103L to 0.0,
                104L to 0.0,
                105L to 0.0
            ),
            recommendedDailyAllowance = 40.0
        )
        assertEquals(5, summary.totalNoSpendDays)
        assertEquals(3, summary.currentNoSpendStreak)
        assertEquals(3, summary.longestNoSpendStreak)
    }
}
