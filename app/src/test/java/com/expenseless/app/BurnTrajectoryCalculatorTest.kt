package com.expenseless.app

import com.expenseless.app.domain.BurnPaceStatus
import com.expenseless.app.domain.BurnTrajectoryCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BurnTrajectoryCalculatorTest {

    @Test
    fun computesTrajectoryAndWhatIfImpact() {
        val trajectory = BurnTrajectoryCalculator.computeTrajectory(
            cycleStartEpochDay = 100L,
            cycleEndEpochDay = 109L, // 10 days
            todayEpochDay = 104L,      // 5 days elapsed
            monthlyBudget = 1000.0,
            dailyActualSpend = mapOf(
                100L to 100.0,
                101L to 100.0,
                102L to 100.0,
                103L to 100.0,
                104L to 100.0
            )
        )
        assertEquals(10, trajectory.points.size)
        assertEquals(1000.0, trajectory.projectedEndOfCycleSpend, 0.01)
        assertEquals(BurnPaceStatus.CAUTION, trajectory.status)

        val whatIf = BurnTrajectoryCalculator.simulateWhatIf(
            monthlyBudget = 1000.0,
            currentNetSpend = 500.0,
            daysRemaining = 5,
            baseTrajectory = trajectory,
            hypotheticalAmount = 150.0
        )
        assertEquals(100.0, whatIf.previousDailyAllowance, 0.01)
        assertEquals(70.0, whatIf.newDailyAllowance, 0.01)
        assertEquals(-30.0, whatIf.dailyAllowanceDelta, 0.01)
        assertEquals(50.0, whatIf.suggestedInstallment3x, 0.01)
        assertTrue(whatIf.newProjectedEndOfCycleSpend > 1000.0)
    }
}
