package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.LoanEntity
import com.expenseless.app.data.TrackedStockEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WealthAssetBreakdownCalculatorTest {

    @Test
    fun computeBreakdown_convertsFxLinksHomeEquityAndPreventsDoubleCount() {
        val loan = LoanEntity(
            id = "loan_home",
            title = "Primary Mortgage",
            startDateEpochDay = 19000L,
            durationMonths = 240,
            paymentDayOfMonth = 5,
            monthlyInstallment = 1000.0,
            cardId = "c1",
            categoryId = "cat1",
            remainingPrincipalOverride = 180_000.0
        )
        val loanModel = LoanUiModel(
            loan = loan,
            card = null,
            category = null,
            paidInstallments = 10,
            scheduledInstallments = 230,
            totalRepayable = 240_000.0,
            paidAmount = 10_000.0,
            remainingBalance = 230_000.0,
            nextPaymentDate = null,
            endDate = null
        )

        val accounts = listOf(
            AccountEntity(id = "chk", name = "Checking", type = "CHECKING", balance = 5_000.0),
            AccountEntity(id = "pea", name = "PEA", type = "INVESTMENT", assetClass = "PEA", balance = 20_000.0),
            AccountEntity(
                id = "home",
                name = "Apartment",
                type = "INVESTMENT",
                assetClass = "REAL_ESTATE",
                balance = 300_000.0,
                linkedLoanId = "loan_home"
            ),
            AccountEntity(id = "scpi", name = "Corum", type = "INVESTMENT", assetClass = "SCPI", balance = 15_000.0),
            AccountEntity(id = "per", name = "PER Linxea", type = "INVESTMENT", assetClass = "PER", balance = 8_000.0),
            AccountEntity(
                id = "crypto",
                name = "Cold Wallet",
                type = "INVESTMENT",
                assetClass = "CRYPTO",
                currency = "USD",
                balance = 10_000.0
            )
        )
        val stock = TrackedStockEntity(
            symbol = "CW8.PA",
            displayName = "Amundi World",
            lastPrice = 500.0,
            sharesOwned = 40.0,
            averageBuyPrice = 400.0,
            holdingAccountId = "pea"
        )
        val portfolio = PortfolioAnalyticsCalculator.computePortfolio(listOf(stock), accounts)

        val breakdown = WealthAssetBreakdownCalculator.computeBreakdown(
            accounts = accounts,
            portfolioSummary = portfolio,
            loanModels = listOf(loanModel),
            fxRatesToBase = mapOf("USD_EUR" to 0.90)
        )

        assertEquals(20_000.0, breakdown.equitiesTotal, 0.01) // no double-counting of PEA balance!
        assertEquals(300_000.0, breakdown.realEstateGrossTotal, 0.01)
        assertEquals(180_000.0, breakdown.realEstateDebtLinkedTotal, 0.01)
        assertEquals(120_000.0, breakdown.realEstateNetEquityTotal, 0.01)
        assertEquals(15_000.0, breakdown.scpiTotal, 0.01)
        assertEquals(8_000.0, breakdown.retirementTotal, 0.01)
        assertEquals(9_000.0, breakdown.cryptoTotal, 0.01) // 10,000 USD * 0.90
        assertTrue(breakdown.missingFxCurrencies.isEmpty())

        val eq = breakdown.homeEquities.single()
        assertEquals(120_000.0, eq.netEquityEur, 0.01)
        assertEquals(60.0, eq.ltvPercent, 0.01)
    }
}
