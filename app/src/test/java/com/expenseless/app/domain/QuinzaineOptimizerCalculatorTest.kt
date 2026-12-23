package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AccountTransferEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QuinzaineOptimizerCalculatorTest {

    @Test
    fun isNudgeDay_handlesRegularAndFebruaryDates() {
        assertTrue(QuinzaineOptimizerCalculator.isNudgeDay(LocalDate.of(2026, 3, 14)))
        assertTrue(QuinzaineOptimizerCalculator.isNudgeDay(LocalDate.of(2026, 3, 29)))
        assertTrue(QuinzaineOptimizerCalculator.isNudgeDay(LocalDate.of(2026, 4, 29)))
        assertTrue(QuinzaineOptimizerCalculator.isNudgeDay(LocalDate.of(2026, 2, 27))) // common year
        assertTrue(QuinzaineOptimizerCalculator.isNudgeDay(LocalDate.of(2028, 2, 28))) // leap year
        assertFalse(QuinzaineOptimizerCalculator.isNudgeDay(LocalDate.of(2026, 3, 15)))
        assertFalse(QuinzaineOptimizerCalculator.isNudgeDay(LocalDate.of(2026, 2, 28)))
    }

    @Test
    fun classifyCapStatus_detectsOpenNearAtAndOverCap() {
        assertEquals(QuinzaineCapStatus.OPEN, QuinzaineOptimizerCalculator.classifyCapStatus(10_000.0, 22_950.0))
        assertEquals(QuinzaineCapStatus.NEAR_CAP, QuinzaineOptimizerCalculator.classifyCapStatus(20_000.0, 22_950.0))
        assertEquals(QuinzaineCapStatus.AT_CAP, QuinzaineOptimizerCalculator.classifyCapStatus(22_950.0, 22_950.0))
        assertEquals(QuinzaineCapStatus.OVER_CAP, QuinzaineOptimizerCalculator.classifyCapStatus(23_400.0, 22_950.0))
    }

    @Test
    fun computeReport_tracksRegulatedSavingsAndPeaContributionCap() {
        val accounts = listOf(
            AccountEntity(id = "la", name = "Livret A", type = "SAVINGS", balance = 10_000.0, apyPercent = 2.4),
            AccountEntity(id = "ldds", name = "LDDS", type = "SAVINGS", balance = 12_200.0, apyPercent = 2.4),
            AccountEntity(id = "pea", name = "PEA Boursorama", type = "INVESTMENT", balance = 80_000.0, assetClass = "PEA")
        )
        val transfers = listOf(
            AccountTransferEntity(
                id = "t1",
                dateEpochDay = LocalDate.of(2026, 1, 10).toEpochDay(),
                fromAccountId = "chk",
                toAccountId = "pea",
                amount = 50_000.0
            )
        )

        val report = QuinzaineOptimizerCalculator.computeReport(
            accounts = accounts,
            transfers = transfers,
            today = LocalDate.of(2026, 5, 14)
        )

        assertTrue(report.isNudgeDay)
        assertNotNull(report.nudgeHeadline)
        assertEquals(LocalDate.of(2026, 5, 15), report.nextDepositCutoffDate)
        assertEquals(LocalDate.of(2026, 5, 16), report.nextWithdrawalOptimalDate)
        assertEquals(12_950.0, report.totalHeadroomAcrossRegulated, 0.01)

        val peaMeter = report.meters.first { it.accountId == "pea" }
        assertTrue(peaMeter.isContributionCapOnly)
        assertEquals(50_000.0, peaMeter.currentAmount, 0.01) // uses net contributions, not 80k market value
        assertEquals(100_000.0, peaMeter.headroom, 0.01)

        val lddsMeter = report.meters.first { it.accountId == "ldds" }
        assertEquals(QuinzaineCapStatus.OVER_CAP, lddsMeter.status)
        assertEquals(1.0, QuinzaineOptimizerCalculator.missedInterestIfLate(1000.0, 2.4), 0.001)
    }
}
