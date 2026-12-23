package com.expenseless.app.domain

import com.expenseless.app.data.DividendEntryEntity
import com.expenseless.app.data.TrackedStockEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DividendIncomeCalculatorTest {

    @Test
    fun computeNetDividend_appliesPeaAndCtoRates() {
        val pea = DividendIncomeCalculator.computeNetDividend(100.0, "PEA")
        assertEquals(17.2, pea.taxAmount, 0.001)
        assertEquals(82.8, pea.netAmount, 0.001)

        val cto = DividendIncomeCalculator.computeNetDividend(100.0, "CTO")
        assertEquals(30.0, cto.taxAmount, 0.001)
        assertEquals(70.0, cto.netAmount, 0.001)
    }

    @Test
    fun buildCalendarSummary_computesBucketsTaxSavingsAndYieldOnCost() {
        val stocks = listOf(
            TrackedStockEntity(
                symbol = "TTE.PA",
                displayName = "TotalEnergies",
                currency = "EUR",
                lastPrice = 60.0,
                sharesOwned = 10.0,
                averageBuyPrice = 50.0
            )
        )
        val portfolio = PortfolioAnalyticsCalculator.computePortfolio(stocks, emptyList())
        val entries = listOf(
            DividendEntryEntity(
                id = "d1",
                symbol = "TTE.PA",
                wrapperType = "PEA",
                payDateEpochDay = LocalDate.of(2026, 3, 15).toEpochDay(),
                grossAmount = 100.0,
                withholdingTaxAmount = 17.2,
                netAmount = 82.8,
                status = "RECEIVED"
            ),
            DividendEntryEntity(
                id = "d2",
                symbol = "AAPL",
                wrapperType = "CTO",
                payDateEpochDay = LocalDate.of(2026, 6, 15).toEpochDay(),
                grossAmount = 50.0,
                withholdingTaxAmount = 15.0,
                netAmount = 35.0,
                currency = "USD",
                fxRateToBase = 0.90,
                status = "EXPECTED"
            )
        )

        val summary = DividendIncomeCalculator.buildCalendarSummary(
            year = 2026,
            entries = entries,
            trackedStocks = stocks,
            portfolioSummary = portfolio,
            today = LocalDate.of(2026, 4, 1)
        )

        assertEquals(12.8, summary.peaVsCtoBreakdown.taxSavedByPeaVsCtoEur, 0.01)
        assertEquals(82.8, summary.ytdReceivedNet, 0.01)
        assertEquals(31.5, summary.upcomingExpectedNet, 0.01) // 35 * 0.90
        assertEquals(82.8, summary.monthlyBuckets[2].receivedNet, 0.01)
        assertEquals(31.5, summary.monthlyBuckets[5].expectedNet, 0.01)

        val tte = summary.perHoldingStats.first { it.symbol == "TTE.PA" }
        assertEquals(20.0, tte.yieldOnCostPercent, 0.01) // 100 / 500 cost basis
    }
}
