package com.expenseless.app

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AccountTransferEntity
import com.expenseless.app.data.AppBackupManager
import com.expenseless.app.data.AppBackupSnapshot
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CsvTransferManager
import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.InstallmentPlanEntity
import com.expenseless.app.data.InstallmentSliceEntity
import com.expenseless.app.data.LoanEntity
import com.expenseless.app.data.NetWorthSnapshotEntity
import com.expenseless.app.data.RentalPropertyEntity
import com.expenseless.app.data.SeedData
import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.data.TaxMilestoneEntity
import com.expenseless.app.data.TrackedStockEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.data.TransactionWithDetails
import com.expenseless.app.domain.AccountResolutionHelper
import com.expenseless.app.domain.BillingCycleCalculator
import com.expenseless.app.domain.CardRewardsCalculator
import com.expenseless.app.domain.CashFlowForecastEngine
import com.expenseless.app.domain.CashFlowForecastSummary
import com.expenseless.app.domain.CashFlowSurplusCalculator
import com.expenseless.app.domain.DailyLimitVerdict
import com.expenseless.app.domain.DailySummaryCalculator
import com.expenseless.app.domain.DashboardAnalytics
import com.expenseless.app.domain.FinancialSnapshotGenerator
import com.expenseless.app.domain.SetupChecklistCalculator
import com.expenseless.app.domain.FrenchTaxRadarCalculator
import com.expenseless.app.domain.GeminiFinancialContextBuilder
import com.expenseless.app.domain.GoogleDriveProtocol
import com.expenseless.app.domain.InstallmentHubSummary
import com.expenseless.app.domain.InstallmentPlanManager
import com.expenseless.app.domain.InvestmentContextBuilder
import com.expenseless.app.domain.LoanHubSummary
import com.expenseless.app.domain.PeaExemptionStatus
import com.expenseless.app.domain.SavingsInterestCalculator
import com.expenseless.app.domain.NdfLedgerCalculator
import com.expenseless.app.domain.NdfLedgerSummary
import com.expenseless.app.domain.NetWorthSummary
import com.expenseless.app.domain.OAuthRedirectResult
import com.expenseless.app.domain.PortfolioAnalyticsCalculator
import com.expenseless.app.domain.RentalPropertyCalculator
import com.expenseless.app.domain.StockMarketParser
import com.expenseless.app.domain.SubscriptionAndLoanManager
import com.expenseless.app.domain.SubscriptionHubSummary
import com.expenseless.app.domain.TripClusterCalculator
import com.expenseless.app.domain.TripHubSummary
import com.expenseless.app.domain.WealthProjectionInput
import com.expenseless.app.domain.WealthProjector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExpenselessDomainTest {

    @Test
    fun `billing cycle 26th to 25th matches user spreadsheet cycle`() {
        val refDate = LocalDate.of(2026, 11, 11)
        val cycle = BillingCycleCalculator.calculateCycle(
            referenceDate = refDate,
            startDay = 26,
            cycleOffset = 0
        )

        assertEquals(LocalDate.of(2026, 10, 26), cycle.startDate)
        assertEquals(LocalDate.of(2026, 11, 25), cycle.endDate)
        assertEquals("26/10/2026 – 25/11/2026", cycle.label)
        assertEquals(31, cycle.totalDays)
    }

    @Test
    fun `csv parser handles French semicolon format and negative NDF values`() {
        val sampleCsv = """
            Date;Place;Comments;Amount;Card;Category
            29/10/2026;SNCF;Business trip;150,00 €;AMEX;NDF
            04/11/2026;Acme Corp;NDF reimbursement;-75,00 €;SG;NDF
            05/11/2026;Darty;Washing Machine;120,00;PayPal;Shopping
        """.trimIndent()

        val result = CsvTransferManager.parseCsv(
            csvContent = sampleCsv,
            existingCards = SeedData.defaultCards,
            existingCategories = SeedData.defaultCategories
        )

        assertEquals(3, result.importedTransactions.size)

        val sncf = result.importedTransactions[0]
        assertTrue(sncf.isNdf)
        assertEquals("OPEN", sncf.ndfStatus)
        assertEquals(150.00, sncf.amount, 0.001)

        val reimbursement = result.importedTransactions[1]
        assertTrue(reimbursement.isNdf)
        assertEquals("REFUND", reimbursement.ndfStatus)
        assertEquals(-75.00, reimbursement.amount, 0.001)
    }

    @Test
    fun `installment plan auto-scheduler splits 4x payments and excludes future scheduled debits from net spend`() {
        val refDate = LocalDate.of(2026, 11, 14)
        val creation = InstallmentPlanManager.createPlanAndTransactions(
            title = "Washing Machine",
            comments = "",
            enteredAmount = 519.00,
            isEnteredAmountTotal = true,
            installmentCount = 4,
            startDate = LocalDate.of(2026, 11, 14),
            cardId = "card_amex",
            categoryId = "cat_housing",
            autoScheduleFuture = true,
            referenceDate = refDate
        )

        assertEquals(4, creation.transactions.size)
        assertEquals("CONFIRMED", creation.transactions[0].transactionStatus)
        assertEquals("SCHEDULED", creation.transactions[1].transactionStatus)
        assertEquals(129.75, creation.transactions[0].amount, 0.001)
        assertEquals(LocalDate.of(2026, 12, 14), creation.transactions[1].localDate)
        assertEquals(LocalDate.of(2027, 1, 13), creation.transactions[2].localDate)
        assertEquals(LocalDate.of(2027, 2, 12), creation.transactions[3].localDate)

        val cycle = BillingCycleCalculator.calculateCycle(refDate, 26, 0)
        val details = creation.transactions.map { tx ->
            TransactionWithDetails(
                transaction = tx,
                card = SeedData.defaultCards.first(),
                category = SeedData.defaultCategories.first()
            )
        }
        val cycleOnly = details.filter {
            it.transaction.dateEpochDay in cycle.startEpochDay..cycle.endEpochDay
        }
        val summary = DashboardAnalytics.computeSummary(cycle, 2200.0, cycleOnly)
        assertEquals(129.75, summary.netSpend, 0.001)
    }

    @Test
    fun `ndf ledger calculator computes unsettled balance and auto-matches refund`() {
        val sample = SeedData.sampleTransactions().map { tx ->
            TransactionWithDetails(
                transaction = tx,
                card = SeedData.defaultCards.find { it.id == tx.cardId },
                category = SeedData.defaultCategories.find { it.id == tx.categoryId }
            )
        }
        val ledger = NdfLedgerCalculator.computeLedger(sample)
        assertEquals(115.00, ledger.netCompanyOwesYou, 0.01)
        assertEquals(4, ledger.openReceiptsCount)

        // Exact subset match for 35.00 + 20.00 = 55.00
        val suggested = NdfLedgerCalculator.suggestMatchingReceiptIds(
            openReceipts = ledger.openReceipts,
            refundAmountAbs = 55.00
        )
        assertEquals(2, suggested.size)
    }

    @Test
    fun `subscriptions schedule future months and respect end date`() {
        val today = LocalDate.of(2026, 11, 14)
        val sub = SubscriptionEntity(
            id = "sub_test",
            title = "Cloud Storage",
            amount = 9.99,
            billingDayOfMonth = 5,
            startDateEpochDay = LocalDate.of(2026, 10, 5).toEpochDay(),
            endDateEpochDay = LocalDate.of(2027, 1, 10).toEpochDay(),
            cardId = "card_amex",
            categoryId = "cat_subscriptions"
        )
        val txs = SubscriptionAndLoanManager.generateSubscriptionTransactions(sub, today = today)
        // Oct 5, Nov 5, Dec 5, Jan 5 = 4 transactions (stops before Feb 5)
        assertEquals(4, txs.size)
        assertEquals("CONFIRMED", txs[0].transactionStatus)
        assertEquals("CONFIRMED", txs[1].transactionStatus)
        assertEquals("SCHEDULED", txs[2].transactionStatus)
        assertEquals(LocalDate.of(2027, 1, 5), txs[3].localDate)

        val duplicatePass = SubscriptionAndLoanManager.generateSubscriptionTransactions(
            subscription = sub,
            today = today,
            existingTransactions = txs
        )
        assertEquals(0, duplicatePass.size)
    }

    @Test
    fun `loans create duration schedule and compute remaining debt`() {
        val today = LocalDate.of(2026, 11, 14)
        val result = SubscriptionAndLoanManager.createLoanAndTransactions(
            loanId = "loan_car",
            title = "Car Loan",
            startDate = LocalDate.of(2026, 10, 1),
            durationMonths = 12,
            paymentDayOfMonth = 15,
            monthlyInstallment = 250.0,
            cardId = "card_sg",
            categoryId = "cat_transport",
            today = today
        )
        assertEquals(12, result.transactions.size)
        assertEquals(LocalDate.of(2026, 10, 15), result.transactions.first().localDate)
        assertEquals(LocalDate.of(2027, 9, 15), result.transactions.last().localDate)

        val summary = SubscriptionAndLoanManager.computeLoanHubSummary(
            loans = listOf(result.loan),
            loanTransactions = result.transactions,
            cards = SeedData.defaultCards,
            categories = SeedData.defaultCategories
        )
        assertEquals(1, summary.loans.first().paidInstallments)
        assertEquals(11, summary.loans.first().scheduledInstallments)
        assertEquals(2750.0, summary.totalRemainingDebt, 0.01)
    }

    @Test
    fun `trip cluster calculator groups tags across NDF and personal spend`() {
        val summary = TripClusterCalculator.computeSummary(
            transactions = SeedData.sampleTransactions(),
            categories = SeedData.defaultCategories,
            cards = SeedData.defaultCards
        )
        assertEquals(2, summary.activeTripCount)
        assertEquals(225.00, summary.totalTripSpend, 0.01)
        val weekend = summary.clusters.first { it.tag == "#WeekendTrip" }
        assertEquals(125.00, weekend.netTotal, 0.01)
        assertEquals(60.00, weekend.ndfReimbursableTotal, 0.01)
        assertEquals(65.00, weekend.personalExpenseTotal, 0.01)
        assertEquals(3, weekend.topCategories.size)
    }

    @Test
    fun `json backup round-trips all entities losslessly`() {
        val snapshot = AppBackupSnapshot(
            schemaVersion = AppBackupManager.CURRENT_SCHEMA_VERSION,
            appVersion = "1.4.0",
            exportedAtEpochMs = 1763150000000L,
            cycleSetting = SeedData.defaultCycleSetting,
            cards = SeedData.defaultCards,
            categories = SeedData.defaultCategories,
            installmentPlans = SeedData.defaultInstallmentPlans(),
            subscriptions = SeedData.defaultSubscriptions(),
            loans = SeedData.defaultLoans(),
            transactions = SeedData.sampleTransactions() + TransactionEntity(
                id = "escape_test",
                dateEpochDay = LocalDate.of(2026, 11, 12).toEpochDay(),
                place = "Cafe \"Test\"\nLine2",
                comments = "Notes #Paris",
                amount = 19.50,
                cardId = "card_amex",
                categoryId = "cat_trip",
                tripTag = "#Paris"
            )
        )
        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertEquals(snapshot.cycleSetting, restored.cycleSetting)
        assertEquals(snapshot.cards, restored.cards)
        assertEquals(snapshot.categories, restored.categories)
        assertEquals(snapshot.installmentPlans, restored.installmentPlans)
        assertEquals(snapshot.subscriptions, restored.subscriptions)
        assertEquals(snapshot.loans, restored.loans)
        assertEquals(snapshot.transactions, restored.transactions)
    }

    @Test
    fun `daily summary calculator evaluates zero-spend, under-limit, over-limit, and fixed-bill exclusion`() {
        val today = LocalDate.of(2026, 11, 15) // Cycle Oct 26 .. Nov 25 -> 11 days remaining incl today, 10 days after today
        val cycle = BillingCycleCalculator.calculateCycle(referenceDate = today, startDay = 26, cycleOffset = 0)
        val monthlyBudget = 2200.0
        val defaultCard = SeedData.defaultCards.first()
        val groceryCategory = SeedData.defaultCategories.first { it.id == "cat_groceries" }
        val housingCategory = SeedData.defaultCategories.first { it.id == "cat_housing" }

        val priorSpendTx = TransactionWithDetails(
            transaction = TransactionEntity(
                id = "prior_tx",
                dateEpochDay = LocalDate.of(2026, 11, 1).toEpochDay(),
                place = "Carrefour",
                amount = 1100.0,
                cardId = defaultCard.id,
                categoryId = groceryCategory.id
            ),
            card = defaultCard,
            category = groceryCategory
        )

        // 1. Zero-spend day: 1100 / 11 = 100 entering today -> 1100 / 10 = 110 updated
        val zeroSpendReport = DailySummaryCalculator.compute(
            today = today,
            cycleWindow = cycle,
            monthlyBudget = monthlyBudget,
            cycleTransactions = listOf(priorSpendTx),
            currencySymbol = "€",
            excludeFixedBillsFromLimit = true
        )
        assertEquals(DailyLimitVerdict.ZERO_SPEND, zeroSpendReport.verdict)
        assertEquals(100.0, zeroSpendReport.dailyLimitBeforeToday, 0.01)
        assertEquals(110.0, zeroSpendReport.updatedDailyLimit, 0.01)
        assertEquals(10.0, zeroSpendReport.dailyLimitDelta, 0.01)

        // 2. Under-limit day (40 spent today -> saved 60 vs 100 limit; updated = (1100 - 40) / 10 = 106)
        val underTx = TransactionWithDetails(
            transaction = TransactionEntity(
                id = "today_under",
                dateEpochDay = today.toEpochDay(),
                place = "Uber Eats",
                amount = 40.0,
                cardId = defaultCard.id,
                categoryId = groceryCategory.id
            ),
            card = defaultCard,
            category = groceryCategory
        )
        val underReport = DailySummaryCalculator.compute(
            today = today,
            cycleWindow = cycle,
            monthlyBudget = monthlyBudget,
            cycleTransactions = listOf(priorSpendTx, underTx),
            currencySymbol = "€",
            excludeFixedBillsFromLimit = true
        )
        assertEquals(DailyLimitVerdict.UNDER_LIMIT, underReport.verdict)
        assertEquals(106.0, underReport.updatedDailyLimit, 0.01)
        assertEquals(60.0, underReport.limitDifferenceAmount, 0.01)

        // 3. Over-limit day (150 spent today -> over 100 limit by 50; updated = (1100 - 150) / 10 = 95)
        val overTx = TransactionWithDetails(
            transaction = TransactionEntity(
                id = "today_over",
                dateEpochDay = today.toEpochDay(),
                place = "Fnac",
                amount = 150.0,
                cardId = defaultCard.id,
                categoryId = groceryCategory.id
            ),
            card = defaultCard,
            category = groceryCategory
        )
        val overReport = DailySummaryCalculator.compute(
            today = today,
            cycleWindow = cycle,
            monthlyBudget = monthlyBudget,
            cycleTransactions = listOf(priorSpendTx, overTx),
            currencySymbol = "$",
            excludeFixedBillsFromLimit = true
        )
        assertEquals(DailyLimitVerdict.OVER_LIMIT, overReport.verdict)
        assertEquals(95.0, overReport.updatedDailyLimit, 0.01)
        assertEquals(50.0, overReport.limitDifferenceAmount, 0.01)
        assertTrue(overReport.statusNote.contains("$"))

        // 4. Fixed-bill exclusion: Rent (800) + Coffee (10) -> UNDER_LIMIT when excluded, OVER_LIMIT when included
        val rentTx = TransactionWithDetails(
            transaction = TransactionEntity(
                id = "today_rent",
                dateEpochDay = today.toEpochDay(),
                place = "Loyer Appartement",
                amount = 800.0,
                cardId = defaultCard.id,
                categoryId = housingCategory.id
            ),
            card = defaultCard,
            category = housingCategory
        )
        val coffeeTx = TransactionWithDetails(
            transaction = TransactionEntity(
                id = "today_coffee",
                dateEpochDay = today.toEpochDay(),
                place = "Cafe",
                amount = 10.0,
                cardId = defaultCard.id,
                categoryId = groceryCategory.id
            ),
            card = defaultCard,
            category = groceryCategory
        )
        val excludedFixedReport = DailySummaryCalculator.compute(
            today = today,
            cycleWindow = cycle,
            monthlyBudget = monthlyBudget,
            cycleTransactions = listOf(priorSpendTx, rentTx, coffeeTx),
            currencySymbol = "€",
            excludeFixedBillsFromLimit = true
        )
        assertEquals(2, excludedFixedReport.todayTransactions.size)
        assertEquals(810.0, excludedFixedReport.todayTotalSpend, 0.01)
        assertEquals(10.0, excludedFixedReport.todayEvaluatedSpend, 0.01)
        assertEquals(DailyLimitVerdict.UNDER_LIMIT, excludedFixedReport.verdict)

        val includedFixedReport = DailySummaryCalculator.compute(
            today = today,
            cycleWindow = cycle,
            monthlyBudget = monthlyBudget,
            cycleTransactions = listOf(priorSpendTx, rentTx, coffeeTx),
            currencySymbol = "€",
            excludeFixedBillsFromLimit = false
        )
        assertEquals(DailyLimitVerdict.OVER_LIMIT, includedFixedReport.verdict)
    }

    @Test
    fun `gemini context builder includes current spend and foreseen scheduled obligations`() {
        val today = LocalDate.of(2026, 11, 14)
        val cycle = BillingCycleCalculator.calculateCycle(referenceDate = today, startDay = 26, cycleOffset = 0)
        val sampleWithDetails = SeedData.sampleTransactions().map { tx ->
            TransactionWithDetails(
                transaction = tx,
                card = SeedData.defaultCards.find { it.id == tx.cardId },
                category = SeedData.defaultCategories.find { it.id == tx.categoryId }
            )
        }
        val cycleDetails = sampleWithDetails.filter {
            it.transaction.dateEpochDay in cycle.startEpochDay..cycle.endEpochDay
        }
        val dashboardSummary = DashboardAnalytics.computeSummary(cycle, 2200.0, cycleDetails)
        val dailyReport = DailySummaryCalculator.compute(today, cycle, 2200.0, cycleDetails, "€", true)
        val bnplSummary = InstallmentPlanManager.computeHubSummary(
            plans = SeedData.defaultInstallmentPlans(),
            installmentTransactions = sampleWithDetails.filter { it.transaction.isInstallment },
            cards = SeedData.defaultCards,
            cycleStartDay = 26,
            referenceDate = today
        )
        val subSummary = SubscriptionAndLoanManager.computeSubscriptionHubSummary(
            subscriptions = SeedData.defaultSubscriptions(),
            subscriptionTransactions = sampleWithDetails.map { it.transaction }.filter { it.subscriptionId != null },
            cards = SeedData.defaultCards,
            categories = SeedData.defaultCategories,
            today = today
        )
        val loanSummary = SubscriptionAndLoanManager.computeLoanHubSummary(
            loans = SeedData.defaultLoans(),
            loanTransactions = sampleWithDetails.map { it.transaction }.filter { it.loanId != null },
            cards = SeedData.defaultCards,
            categories = SeedData.defaultCategories
        )
        val ndfSummary = NdfLedgerCalculator.computeLedger(
            sampleWithDetails.filter { it.transaction.isNdf || it.transaction.amount < 0 }
        )
        val tripSummary = TripClusterCalculator.computeSummary(
            transactions = sampleWithDetails.map { it.transaction },
            categories = SeedData.defaultCategories,
            cards = SeedData.defaultCards
        )

        val payload = GeminiFinancialContextBuilder.build(
            dashboardSummary = dashboardSummary,
            dailySummaryReport = dailyReport,
            installmentHubSummary = bnplSummary,
            subscriptionHubSummary = subSummary,
            loanHubSummary = loanSummary,
            ndfLedgerSummary = ndfSummary,
            tripHubSummary = tripSummary,
            cycleTransactions = cycleDetails,
            allTransactions = sampleWithDetails,
            currencySymbol = "€",
            today = today
        )

        assertTrue(payload.systemInstruction.contains("Gemini 3.8 Flash"))
        assertTrue(payload.systemInstruction.contains("Bottom Line"))
        assertTrue(payload.systemInstruction.contains("CURRENT PAYDAY CYCLE"))
        assertTrue(payload.systemInstruction.contains("FORESEEN UPCOMING OBLIGATIONS"))
        assertTrue(payload.systemInstruction.contains("Smartwatch"))
        assertTrue(payload.systemInstruction.contains("Work Expenses (NDF) Expected Reimbursement"))
        assertTrue(payload.scheduledCount > 0)
        assertTrue(payload.recentCount > 0)
        assertTrue(payload.transparencySummary.contains("BNPL"))
    }

    @Test
    fun `cash flow surplus calculator deducts fixed commitments, day-to-day spend, and buffer without double counting`() {
        val today = LocalDate.of(2026, 11, 14)
        val incomes = listOf(
            IncomeSourceEntity(id = "inc_1", title = "Salary", monthlyAmount = 3500.0, payDayOfMonth = 26, isActive = true),
            IncomeSourceEntity(id = "inc_2", title = "Paused Freelance", monthlyAmount = 800.0, payDayOfMonth = 15, isActive = false)
        )
        val cards = SeedData.defaultCards
        val cats = SeedData.defaultCategories
        val subs = listOf(
            SubscriptionEntity(
                id = "sub_1",
                title = "Fiber",
                amount = 40.0,
                billingDayOfMonth = 5,
                startDateEpochDay = today.minusMonths(2).toEpochDay(),
                cardId = cards.first().id,
                categoryId = cats.first().id,
                status = "ACTIVE"
            )
        )
        val loans = listOf(
            com.expenseless.app.data.LoanEntity(
                id = "loan_1",
                title = "Auto Loan",
                startDateEpochDay = today.minusMonths(3).toEpochDay(),
                durationMonths = 24,
                paymentDayOfMonth = 10,
                monthlyInstallment = 260.0,
                cardId = cards.first().id,
                categoryId = cats.first().id,
                status = "ACTIVE"
            )
        )
        val subSummary = SubscriptionAndLoanManager.computeSubscriptionHubSummary(subs, emptyList(), cards, cats, today)
        val loanSummary = SubscriptionAndLoanManager.computeLoanHubSummary(loans, emptyList(), cards, cats)

        val cycleTxs = listOf(
            TransactionWithDetails(
                transaction = TransactionEntity(
                    id = "t_food",
                    dateEpochDay = today.toEpochDay(),
                    place = "Carrefour",
                    amount = 200.0,
                    cardId = cards.first().id,
                    categoryId = cats.first().id
                ),
                card = cards.first(),
                category = cats.first()
            ),
            // Linked subscription charge should not double count with subSummary
            TransactionWithDetails(
                transaction = TransactionEntity(
                    id = "t_sub",
                    dateEpochDay = today.toEpochDay(),
                    place = "Fiber",
                    amount = 40.0,
                    cardId = cards.first().id,
                    categoryId = cats.first().id,
                    subscriptionId = "sub_1"
                ),
                card = cards.first(),
                category = cats.first()
            ),
            // Future scheduled BNPL commitment this cycle should count in fixed commitments
            TransactionWithDetails(
                transaction = TransactionEntity(
                    id = "t_bnpl",
                    dateEpochDay = today.plusDays(4).toEpochDay(),
                    place = "Smartwatch",
                    amount = 100.0,
                    cardId = cards.first().id,
                    categoryId = cats.first().id,
                    isInstallment = true,
                    transactionStatus = "SCHEDULED"
                ),
                card = cards.first(),
                category = cats.first()
            ),
            // Work NDF should be excluded from personal day-to-day spend
            TransactionWithDetails(
                transaction = TransactionEntity(
                    id = "t_ndf",
                    dateEpochDay = today.toEpochDay(),
                    place = "Hotel",
                    amount = 300.0,
                    cardId = cards.first().id,
                    categoryId = "cat_ndf",
                    isNdf = true
                ),
                card = cards.first(),
                category = cats.first()
            )
        )

        val surplus = CashFlowSurplusCalculator.compute(
            incomeSources = incomes,
            subscriptionHubSummary = subSummary,
            loanHubSummary = loanSummary,
            cycleTransactions = cycleTxs,
            safetyBuffer = 400.0
        )
        assertEquals(3500.0, surplus.totalMonthlyIncome, 0.01)
        assertEquals(400.0, surplus.fixedCommitmentsTotal, 0.01) // 40 + 260 + 100
        assertEquals(200.0, surplus.dayToDaySpend, 0.01)
        assertEquals(2900.0, surplus.rawSurplusBeforeBuffer, 0.01) // 3500 - 400 - 200
        assertEquals(2500.0, surplus.investableSurplus, 0.01) // 2900 - 400
        assertTrue(surplus.hasIncomeConfigured)
    }

    @Test
    fun `stock market parser handles yahoo chart, yahoo search, finnhub quote, and malformed json`() {
        val yahooChartJson = """
            {
              "chart": {
                "result": [{
                  "meta": {
                    "symbol": "CW8.PA",
                    "longName": "Amundi MSCI World UCITS ETF",
                    "fullExchangeName": "Paris",
                    "currency": "EUR",
                    "instrumentType": "ETF",
                    "regularMarketPrice": 542.80,
                    "chartPreviousClose": 538.00,
                    "regularMarketDayHigh": 544.10,
                    "regularMarketDayLow": 539.20
                  },
                  "indicators": {
                    "quote": [{
                      "close": [539.50, null, 541.20, 542.80],
                      "high": [540.0, null, 544.10, 543.5],
                      "low": [539.2, null, 540.1, 542.0]
                    }]
                  }
                }]
              }
            }
        """.trimIndent()

        val quote = StockMarketParser.parseYahooChartResponse(yahooChartJson, "CW8.PA", fetchedAtEpochMs = 123456L)
        assertTrue(quote != null)
        assertEquals("CW8.PA", quote!!.symbol)
        assertEquals("EUR", quote.currency)
        assertEquals("ETF", quote.assetType)
        assertEquals(542.80, quote.lastPrice, 0.001)
        assertEquals(4.80, quote.changeAmount, 0.001)
        assertEquals(3, quote.sparklinePoints.size)

        val yahooSearchJson = """
            {
              "quotes": [
                {"symbol": "NVDA", "shortname": "NVIDIA Corporation", "exchDisp": "NASDAQ", "quoteType": "EQUITY"},
                {"symbol": "CW8.PA", "longname": "Amundi MSCI World", "exchange": "PAR", "quoteType": "ETF"}
              ]
            }
        """.trimIndent()
        val searchResults = StockMarketParser.parseYahooSearchResponse(yahooSearchJson)
        assertEquals(2, searchResults.size)
        assertEquals("NVDA", searchResults[0].symbol)
        assertEquals("USD", searchResults[0].currency)
        assertEquals("CW8.PA", searchResults[1].symbol)
        assertEquals("EUR", searchResults[1].currency)

        val existingStock = TrackedStockEntity(
            symbol = "AAPL",
            displayName = "Apple Inc.",
            exchange = "NASDAQ",
            currency = "USD",
            assetType = "STOCK",
            sparklineCsv = "220.00,221.50"
        )
        val finnhubJson = """{"c": 225.40, "d": 3.90, "dp": 1.7607, "h": 226.10, "l": 221.00, "pc": 221.50}"""
        val finnhubQuote = StockMarketParser.parseFinnhubQuoteResponse(finnhubJson, existingStock, fetchedAtEpochMs = 789L)
        assertTrue(finnhubQuote != null)
        assertEquals(225.40, finnhubQuote!!.lastPrice, 0.001)
        assertEquals("USD", finnhubQuote.currency)

        assertTrue(StockMarketParser.parseYahooChartResponse("{invalid json", "AAPL") == null)
        assertEquals(0, StockMarketParser.parseYahooSearchResponse("not-json").size)
    }

    @Test
    fun `investment context builder packages surplus, profile, disclaimer, and watchlist quotes`() {
        val today = LocalDate.of(2026, 11, 14)
        val cycle = BillingCycleCalculator.calculateCycle(today, 26, 0)
        val sampleWithDetails = SeedData.sampleTransactions().map { tx ->
            TransactionWithDetails(tx, SeedData.defaultCards.find { it.id == tx.cardId }, SeedData.defaultCategories.find { it.id == tx.categoryId })
        }
        val bnpl = InstallmentPlanManager.computeHubSummary(SeedData.defaultInstallmentPlans(), sampleWithDetails.filter { it.transaction.isInstallment }, SeedData.defaultCards, 26, today)
        val subs = SubscriptionAndLoanManager.computeSubscriptionHubSummary(SeedData.defaultSubscriptions(), emptyList(), SeedData.defaultCards, SeedData.defaultCategories, today)
        val loans = SubscriptionAndLoanManager.computeLoanHubSummary(SeedData.defaultLoans(), emptyList(), SeedData.defaultCards, SeedData.defaultCategories)
        val ndf = NdfLedgerCalculator.computeLedger(emptyList())
        val surplus = CashFlowSurplusCalculator.compute(
            incomeSources = listOf(IncomeSourceEntity(id = "inc", title = "Salary", monthlyAmount = 3400.0)),
            subscriptionHubSummary = subs,
            loanHubSummary = loans,
            cycleTransactions = emptyList(),
            safetyBuffer = 300.0
        )
        val payload = InvestmentContextBuilder.build(
            surplusSummary = surplus,
            trackedStocks = listOf(
                TrackedStockEntity(
                    symbol = "CW8.PA",
                    displayName = "Amundi MSCI World UCITS ETF",
                    exchange = "Paris",
                    currency = "EUR",
                    assetType = "ETF",
                    lastPrice = 542.80,
                    previousClose = 538.00,
                    changeAmount = 4.80,
                    changePercent = 0.89
                )
            ),
            installmentHubSummary = bnpl,
            subscriptionHubSummary = subs,
            loanHubSummary = loans,
            ndfLedgerSummary = ndf,
            riskProfile = "GROWTH",
            accountType = "PEA / ETF",
            currencySymbol = "€",
            today = today
        )
        assertTrue(payload.systemInstruction.contains("educational & informational research only"))
        assertTrue(payload.systemInstruction.contains("CW8.PA"))
        assertTrue(payload.systemInstruction.contains("GROWTH"))
        assertTrue(payload.systemInstruction.contains("PEA / ETF"))
        assertEquals(1, payload.trackedStockCount)
        assertTrue(payload.hasIncome)
        assertEquals(26, cycle.startDaySetting)
    }

    @Test
    fun `json backup v2_3_0 round-trips income and watchlist and stays compatible with v2_2 backups`() {
        val snapshot = AppBackupSnapshot(
            schemaVersion = AppBackupManager.CURRENT_SCHEMA_VERSION,
            appVersion = "2.3.0",
            exportedAtEpochMs = 1_760_000_000_000L,
            cycleSetting = SeedData.defaultCycleSetting,
            cards = SeedData.defaultCards,
            categories = SeedData.defaultCategories,
            incomeSources = listOf(
                IncomeSourceEntity(id = "inc_1", title = "Salary", monthlyAmount = 3300.0, payDayOfMonth = 26, isActive = true)
            ),
            trackedStocks = listOf(
                TrackedStockEntity(
                    symbol = "AAPL",
                    displayName = "Apple Inc.",
                    exchange = "NASDAQ",
                    currency = "USD",
                    assetType = "STOCK",
                    lastPrice = 225.4,
                    previousClose = 221.5,
                    changeAmount = 3.9,
                    changePercent = 1.76,
                    dayHigh = 226.1,
                    dayLow = 221.0,
                    sparklineCsv = "221.5000,225.4000",
                    lastUpdatedEpochMs = 1_760_000_000_000L,
                    addedAtEpochMs = 1_759_999_000_000L
                )
            )
        )
        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertEquals(snapshot.incomeSources, restored.incomeSources)
        assertEquals(snapshot.trackedStocks, restored.trackedStocks)

        // Legacy v2.2 JSON without income_sources or tracked_stocks
        val legacyJson = """
            {
              "schemaVersion": 1,
              "appVersion": "2.2.4",
              "exportedAtEpochMs": 1700000000000,
              "cycle_settings": {"id": 1, "startDay": 26, "monthlyBudget": 2200.0},
              "cards": [],
              "categories": [],
              "transactions": []
            }
        """.trimIndent()
        val restoredLegacy = AppBackupManager.importJson(legacyJson)
        assertEquals(1, restoredLegacy.schemaVersion)
        assertTrue(restoredLegacy.incomeSources.isEmpty())
        assertTrue(restoredLegacy.trackedStocks.isEmpty())
    }

    @Test
    fun `deferred card statement computes next month debit date and clears unsettled balance upon settlement`() {
        val today = LocalDate.of(2026, 11, 28) // Nov 25 AMEX cycle closed; debits Dec 2!
        val amex = SeedData.frenchEcosystemPreset().cards.first { it.id == "card_amex" }
        val sgAcc = AccountEntity(
            id = "acc_sg",
            name = "SG Checking",
            type = "CHECKING",
            balance = 3000.0,
            minimumBuffer = 300.0,
            lastReconciledEpochMs = java.time.Instant.parse("2026-11-28T10:00:00Z").toEpochMilli()
        )
        val txs = listOf(
            // Prior closed cycle (26 Oct - 25 Nov): debits Dec 2
            TransactionWithDetails(
                TransactionEntity(
                    id = "amex_oct_nov",
                    dateEpochDay = LocalDate.of(2026, 11, 10).toEpochDay(),
                    place = "SNCF",
                    amount = 420.0,
                    cardId = "card_amex",
                    categoryId = "cat_transport"
                ),
                card = amex,
                category = null
            ),
            // Current running cycle (26 Nov - 25 Dec): debits Jan 2
            TransactionWithDetails(
                TransactionEntity(
                    id = "amex_nov_dec",
                    dateEpochDay = LocalDate.of(2026, 11, 27).toEpochDay(),
                    place = "Carrefour",
                    amount = 80.0,
                    cardId = "card_amex",
                    categoryId = "cat_groceries"
                ),
                card = amex,
                category = null
            )
        )
        val cycleWindow = BillingCycleCalculator.calculateCycle(today, 26, 0)
        val beforeSettle = CashFlowForecastEngine.compute(
            accounts = listOf(sgAcc),
            cards = listOf(amex),
            allTransactions = txs,
            transfers = emptyList(),
            incomeEntries = emptyList(),
            cycleWindow = cycleWindow,
            ndfLedgerSummary = com.expenseless.app.domain.NdfLedgerSummary(),
            today = today
        )

        assertEquals(2, beforeSettle.deferredStatements.size)
        val closedStmt = beforeSettle.deferredStatements.first { it.isClosedStatement }
        assertEquals(LocalDate.of(2026, 12, 2).toEpochDay(), closedStmt.debitDateEpochDay)
        assertEquals(420.0, closedStmt.unsettledAmount, 0.01)
        assertEquals(500.0, beforeSettle.totalUnsettledDeferred, 0.01)
        // Free cash = 3000 - 500 - 300 = 2200
        assertEquals(2200.0, beforeSettle.totalTrueFreeCash, 0.01)

        // Settle the closed statement cleanly
        val settledTransfer = AccountTransferEntity(
            id = closedStmt.settlementTransferId,
            dateEpochDay = LocalDate.of(2026, 12, 2).toEpochDay(),
            fromAccountId = "acc_sg",
            toAccountId = "card_settlement:card_amex",
            amount = 420.0,
            kind = "CARD_SETTLEMENT"
        )
        val sgAfterSettle = sgAcc.copy(balance = 2580.0)
        val afterSettle = CashFlowForecastEngine.compute(
            accounts = listOf(sgAfterSettle),
            cards = listOf(amex),
            allTransactions = txs,
            transfers = listOf(settledTransfer),
            incomeEntries = emptyList(),
            cycleWindow = cycleWindow,
            ndfLedgerSummary = com.expenseless.app.domain.NdfLedgerSummary(),
            today = today
        )

        // Closed settled statement has 0 unsettled and only running Jan 2 statement (80.0) remains
        assertEquals(80.0, afterSettle.totalUnsettledDeferred, 0.01)
        assertEquals(2200.0, afterSettle.totalTrueFreeCash, 0.01)
    }

    @Test
    fun `true free cash deducts deferred statements, scheduled immediate bills, and buffer with zero double counting`() {
        val today = LocalDate.of(2026, 11, 14)
        val frenchCards = SeedData.frenchEcosystemPreset().cards
        val sgCard = frenchCards.first { it.id == "card_sg" }
        val amexCard = frenchCards.first { it.id == "card_amex" }
        val sgAcc = AccountEntity(
            id = "acc_sg",
            name = "SG Checking",
            type = "CHECKING",
            balance = 2000.0,
            minimumBuffer = 300.0
        )
        val txs = listOf(
            // Confirmed SG bill: already deducted in SG live balance -> must NOT subtract again!
            TransactionWithDetails(
                TransactionEntity(
                    id = "sg_conf",
                    dateEpochDay = today.minusDays(2).toEpochDay(),
                    place = "Already Paid",
                    amount = 150.0,
                    cardId = "card_sg",
                    categoryId = null,
                    transactionStatus = "CONFIRMED"
                ),
                card = sgCard,
                category = null
            ),
            // Scheduled future SG bill: not yet debited -> MUST subtract!
            TransactionWithDetails(
                TransactionEntity(
                    id = "sg_sched",
                    dateEpochDay = today.plusDays(4).toEpochDay(),
                    place = "Loan Installment",
                    amount = 200.0,
                    cardId = "card_sg",
                    categoryId = null,
                    transactionStatus = "SCHEDULED"
                ),
                card = sgCard,
                category = null
            ),
            // Current AMEX spend -> MUST subtract via deferred statement!
            TransactionWithDetails(
                TransactionEntity(
                    id = "amex_1",
                    dateEpochDay = today.toEpochDay(),
                    place = "Amazon",
                    amount = 250.0,
                    cardId = "card_amex",
                    categoryId = null,
                    transactionStatus = "CONFIRMED"
                ),
                card = amexCard,
                category = null
            )
        )
        val entries = listOf(
            // RECEIVED salary is ALREADY inside SG Checking balance (2000.0) -> must NOT double-add!
            IncomeEntryEntity(
                id = "inc_received",
                title = "Nov Rent Received",
                targetAccountId = "acc_sg",
                expectedDateEpochDay = LocalDate.of(2026, 11, 5).toEpochDay(),
                expectedAmount = 650.0,
                actualAmount = 650.0,
                receivedDateEpochDay = LocalDate.of(2026, 11, 5).toEpochDay(),
                status = "RECEIVED"
            ),
            // EXPECTED future salary should appear in timeline, not in Free Cash Today
            IncomeEntryEntity(
                id = "inc_expected",
                title = "Salary",
                targetAccountId = "acc_sg",
                expectedDateEpochDay = LocalDate.of(2026, 11, 26).toEpochDay(),
                expectedAmount = 3000.0,
                status = "EXPECTED"
            )
        )

        val forecast = CashFlowForecastEngine.compute(
            accounts = listOf(sgAcc),
            cards = listOf(sgCard, amexCard),
            allTransactions = txs,
            transfers = emptyList(),
            incomeEntries = entries,
            cycleWindow = BillingCycleCalculator.calculateCycle(today, 26, 0),
            ndfLedgerSummary = com.expenseless.app.domain.NdfLedgerSummary(),
            today = today
        )

        // True Free Cash Today = 2000 - 250 (AMEX) - 200 (scheduled SG) - 300 (buffer) = 1250
        assertEquals(1250.0, forecast.totalTrueFreeCash, 0.01)
        // Timeline contains ONLY EXPECTED income (not RECEIVED inc_received) + deferred debit + scheduled bill
        assertTrue(forecast.timelineItems.none { it.id == "tl_inc_inc_received" })
        assertTrue(forecast.timelineItems.any { it.id == "tl_inc_inc_expected" && it.amountDelta == 3000.0 })
    }

    @Test
    fun `recurring income horizon generation is idempotent and preserves received or skipped entries`() {
        val today = LocalDate.of(2026, 11, 21)
        val salarySource = IncomeSourceEntity(
            id = "src_sal",
            title = "Net Salary",
            monthlyAmount = 3000.0,
            payDayOfMonth = 26,
            isActive = true,
            targetAccountId = "acc_sg",
            incomeKind = "VARIABLE_RECURRING"
        )
        val existingNov = IncomeEntryEntity(
            id = "inc_entry_src_sal_2026_11",
            sourceId = "src_sal",
            title = "Net Salary",
            targetAccountId = "acc_sg",
            expectedDateEpochDay = LocalDate.of(2026, 11, 26).toEpochDay(),
            expectedAmount = 3000.0,
            actualAmount = 3150.0,
            receivedDateEpochDay = LocalDate.of(2026, 11, 26).toEpochDay(),
            status = "RECEIVED"
        )

        val generatedFirst = CashFlowForecastEngine.generateRecurringIncomeEntries(
            sources = listOf(salarySource),
            existingEntries = listOf(existingNov),
            today = today,
            horizonMonths = 3
        )
        // Nov skipped because already present as RECEIVED; Dec, Jan, Feb generated
        assertEquals(3, generatedFirst.size)
        assertTrue(generatedFirst.none { it.id == existingNov.id })

        // Re-running with combined list produces zero duplicates
        val generatedSecond = CashFlowForecastEngine.generateRecurringIncomeEntries(
            sources = listOf(salarySource),
            existingEntries = listOf(existingNov) + generatedFirst,
            today = today,
            horizonMonths = 3
        )
        assertEquals(0, generatedSecond.size)
    }

    @Test
    fun `ringfenced voucher spend and income stay isolated from checking surplus`() {
        val today = LocalDate.of(2026, 11, 14)
        val frenchPreset = SeedData.frenchEcosystemPreset()
        val accounts = frenchPreset.accounts
        val cards = frenchPreset.cards
        val sgCard = cards.first { it.id == "card_sg" }
        val edenredCard = cards.first { it.id == "card_edenred" }
        val incomes = listOf(
            IncomeSourceEntity(
                id = "inc_sal",
                title = "Salary",
                monthlyAmount = 3000.0,
                payDayOfMonth = 26,
                targetAccountId = "acc_sg",
                incomeKind = "VARIABLE_RECURRING"
            ),
            IncomeSourceEntity(
                id = "inc_eden",
                title = "Edenred Top-up",
                monthlyAmount = 190.0,
                payDayOfMonth = 2,
                targetAccountId = "acc_edenred",
                targetCardId = "card_edenred",
                incomeKind = "VARIABLE_RECURRING"
            )
        )
        val txs = listOf(
            TransactionWithDetails(
                TransactionEntity(id = "tx_sg", dateEpochDay = today.toEpochDay(), place = "Rent", amount = 900.0, cardId = "card_sg", categoryId = null),
                card = sgCard,
                category = null
            ),
            TransactionWithDetails(
                TransactionEntity(id = "tx_eden", dateEpochDay = today.toEpochDay(), place = "Lunch", amount = 85.0, cardId = "card_edenred", categoryId = null),
                card = edenredCard,
                category = null
            )
        )

        val surplus = CashFlowSurplusCalculator.compute(
            incomeSources = incomes,
            subscriptionHubSummary = SubscriptionAndLoanManager.computeSubscriptionHubSummary(emptyList(), emptyList(), cards, emptyList(), today),
            loanHubSummary = SubscriptionAndLoanManager.computeLoanHubSummary(emptyList(), emptyList(), cards, emptyList()),
            cycleTransactions = txs,
            safetyBuffer = 300.0,
            accounts = accounts,
            cards = cards
        )

        assertEquals(3000.0, surplus.totalMonthlyIncome, 0.01)
        assertEquals(190.0, surplus.voucherMonthlyIncome, 0.01)
        assertEquals(900.0, surplus.dayToDaySpend, 0.01) // Edenred 85.0 excluded!
        assertEquals(1800.0, surplus.investableSurplus, 0.01) // 3000 - 900 - 300
    }

    @Test
    fun `surplus waterfall deducts livret a target gap and computes french quinzaine hint`() {
        val today = LocalDate.of(2026, 11, 10)
        val accounts = listOf(
            AccountEntity(id = "acc_sg", name = "SG", type = "CHECKING", balance = 6000.0, minimumBuffer = 500.0),
            AccountEntity(id = "acc_livret_a", name = "Livret A", type = "SAVINGS", balance = 7000.0, targetBalance = 10000.0, apyPercent = 2.4)
        )
        val forecast = CashFlowForecastEngine.compute(
            accounts = accounts,
            cards = emptyList(),
            allTransactions = emptyList(),
            transfers = emptyList(),
            incomeEntries = emptyList(),
            cycleWindow = BillingCycleCalculator.calculateCycle(today, 26, 0),
            ndfLedgerSummary = com.expenseless.app.domain.NdfLedgerSummary(),
            today = today
        )

        assertEquals(5500.0, forecast.waterfall.trueFreeCash, 0.01)
        assertEquals(3000.0, forecast.waterfall.livretATargetGap, 0.01)
        assertEquals(2500.0, forecast.waterfall.deployableSurplus, 0.01)
        assertTrue(CashFlowForecastEngine.livretAQuinzaineHint(today).contains("15th"))
        assertTrue(CashFlowForecastEngine.livretAQuinzaineHint(LocalDate.of(2026, 11, 20)).contains("1st"))
    }

    @Test
    fun `json backup v3 round-trips accounts transfers and income entries and upgrades v2 backups cleanly`() {
        val snapshot = AppBackupSnapshot(
            schemaVersion = AppBackupManager.CURRENT_SCHEMA_VERSION,
            appVersion = "2.4.0",
            exportedAtEpochMs = 1_763_700_000_000L,
            cycleSetting = SeedData.defaultCycleSetting,
            cards = SeedData.defaultCards,
            categories = SeedData.defaultCategories,
            accounts = SeedData.sampleAccounts(),
            accountTransfers = SeedData.sampleAccountTransfers(LocalDate.of(2026, 11, 14)),
            incomeSources = SeedData.sampleIncomeSources(),
            incomeEntries = listOf(
                IncomeEntryEntity(
                    id = "inc_entry_sal_nov",
                    sourceId = "inc_salary",
                    title = "Net Salary",
                    targetAccountId = "acc_sg",
                    expectedDateEpochDay = LocalDate.of(2026, 11, 26).toEpochDay(),
                    expectedAmount = 3000.0,
                    actualAmount = 3050.0,
                    receivedDateEpochDay = LocalDate.of(2026, 11, 26).toEpochDay(),
                    status = "RECEIVED",
                    notes = "Bonus included"
                )
            )
        )

        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertEquals(AppBackupManager.CURRENT_SCHEMA_VERSION, restored.schemaVersion)
        assertEquals(snapshot.accounts, restored.accounts)
        assertEquals(snapshot.accountTransfers, restored.accountTransfers)
        assertEquals(snapshot.incomeEntries, restored.incomeEntries)
        assertEquals(snapshot.cards, restored.cards)

        // Legacy v2 backup without settlementMode or accounts infers AMEX deferred + Edenred ring-fenced cleanly
        val legacyV2 = """
            {
              "schemaVersion": 2,
              "appVersion": "2.3.2",
              "exportedAtEpochMs": 1700000000000,
              "cards": [
                {"id": "card_amex", "name": "AMEX", "colorHex": "#006FCF", "type": "CREDIT", "billingCutoffDay": 25},
                {"id": "card_edenred", "name": "Edenred", "colorHex": "#FF5A5F", "type": "MEAL_VOUCHER", "billingCutoffDay": 31}
              ],
              "income_sources": [
                {"id": "inc_1", "title": "Salary", "monthlyAmount": 3000.0, "payDayOfMonth": 26, "isActive": true}
              ],
              "transactions": []
            }
        """.trimIndent()
        val upgraded = AppBackupManager.importJson(legacyV2)
        val amexRestored = upgraded.cards.first { it.id == "card_amex" }
        val edenRestored = upgraded.cards.first { it.id == "card_edenred" }
        assertEquals("DEFERRED_MONTHLY", amexRestored.settlementMode)
        assertEquals(null, amexRestored.linkedAccountId)
        assertEquals("RINGFENCED", edenRestored.settlementMode)
        assertEquals(null, edenRestored.linkedAccountId)
        assertEquals(null, upgraded.incomeSources.first().targetAccountId)
    }

    @Test
    fun `bidirectional account card linking moves cards going forward and unlinks deselected cards`() {
        val sgCard = CardEntity(id = "card_sg", name = "SG", colorHex = "#1E293B", type = "DEBIT", linkedAccountId = "acc_sg")
        val amexCard = CardEntity(id = "card_amex", name = "AMEX", colorHex = "#006FCF", type = "CREDIT", settlementMode = "DEFERRED_MONTHLY", debitDayOfMonth = 2, linkedAccountId = "acc_sg")
        val revCard = CardEntity(id = "card_revolut", name = "Revolut", colorHex = "#3B82F6", type = "DEBIT", linkedAccountId = "acc_other")

        // On acc_sg, keep amexCard, unlink sgCard, and pull revCard in from acc_other
        val plan = CashFlowForecastEngine.applyAccountCardLinks(
            accountId = "acc_sg",
            selectedCardIds = setOf("card_amex", "card_revolut"),
            allCards = listOf(sgCard, amexCard, revCard)
        )

        assertEquals(2, plan.updatedCards.size)
        assertEquals(listOf("Revolut"), plan.reassignedCardNames)
        assertEquals(listOf("SG"), plan.unlinkedCardNames)
        val updatedSg = plan.updatedCards.first { it.id == "card_sg" }
        val updatedRev = plan.updatedCards.first { it.id == "card_revolut" }
        assertEquals(null, updatedSg.linkedAccountId)
        assertEquals("acc_sg", updatedRev.linkedAccountId)
    }

    @Test
    fun `unlinked card detection and live card routing hints cover all settlement modes`() {
        val sgAcc = AccountEntity(id = "acc_sg", name = "SG Checking", type = "CHECKING")
        val edenAcc = AccountEntity(id = "acc_edenred", name = "Edenred", type = "VOUCHER")
        val accounts = listOf(sgAcc, edenAcc)

        val frenchCards = SeedData.frenchEcosystemPreset().cards
        val sgCard = frenchCards.first { it.id == "card_sg" }
        val amexCard = frenchCards.first { it.id == "card_amex" }
        val edenCard = frenchCards.first { it.id == "card_edenred" }
        val revCard = frenchCards.first { it.id == "card_revolut" } // linkedAccountId = null
        val orphanCard = CardEntity(id = "card_ghost", name = "Old Bank", colorHex = "#000000", type = "DEBIT", linkedAccountId = "acc_deleted")

        val unlinked = CashFlowForecastEngine.unlinkedCards(
            cards = listOf(sgCard, amexCard, edenCard, revCard, orphanCard),
            accounts = accounts
        )
        assertEquals(listOf("Revolut", "Old Bank"), unlinked.map { it.name })

        assertTrue(CashFlowForecastEngine.formatCardRoutingHint(sgCard, accounts).contains("Debits SG Checking immediately"))
        assertTrue(CashFlowForecastEngine.formatCardRoutingHint(amexCard, accounts).contains("debits SG Checking on day 2"))
        assertTrue(CashFlowForecastEngine.formatCardRoutingHint(edenCard, accounts).contains("excluded from checking cash"))
        assertTrue(CashFlowForecastEngine.formatCardRoutingHint(revCard, accounts).contains("Not linked to an account"))
        assertEquals("SG Checking (SG, AMEX)", CashFlowForecastEngine.formatAccountLabelWithLinkedCards(sgAcc, listOf(sgCard, amexCard, edenCard)))
    }

    @Test
    fun `safe account deletion cleanup clears card and income account references`() {
        val cards = listOf(
            CardEntity(id = "c1", name = "BoursoBank", colorHex = "#000000", type = "DEBIT", linkedAccountId = "acc_tmp"),
            CardEntity(id = "c2", name = "SG", colorHex = "#1E293B", type = "DEBIT", linkedAccountId = "acc_sg")
        )
        val sources = listOf(
            IncomeSourceEntity(id = "s1", title = "Side Gig", monthlyAmount = 500.0, targetAccountId = "acc_tmp"),
            IncomeSourceEntity(id = "s2", title = "Salary", monthlyAmount = 3000.0, targetAccountId = "acc_sg")
        )
        val entries = listOf(
            IncomeEntryEntity(id = "e1", sourceId = "s1", title = "Side Gig", targetAccountId = "acc_tmp", expectedDateEpochDay = 20000L, expectedAmount = 500.0),
            IncomeEntryEntity(id = "e2", sourceId = "s2", title = "Salary", targetAccountId = "acc_sg", expectedDateEpochDay = 20001L, expectedAmount = 3000.0)
        )

        val cleaned = CashFlowForecastEngine.cleanupDeletedAccountReferences(
            deletedAccountId = "acc_tmp",
            cards = cards,
            incomeSources = sources,
            incomeEntries = entries
        )

        assertEquals(null, cleaned.updatedCards.first { it.id == "c1" }.linkedAccountId)
        assertEquals("acc_sg", cleaned.updatedCards.first { it.id == "c2" }.linkedAccountId)
        assertEquals(null, cleaned.updatedIncomeSources.first { it.id == "s1" }.targetAccountId)
        assertEquals("acc_sg", cleaned.updatedIncomeSources.first { it.id == "s2" }.targetAccountId)
        assertEquals(null, cleaned.updatedIncomeEntries.first { it.id == "e1" }.targetAccountId)
        assertEquals("acc_sg", cleaned.updatedIncomeEntries.first { it.id == "e2" }.targetAccountId)
    }

    @Test
    fun `seed data defaults omit paypal card and leave revolut unlinked by default`() {
        val frenchDefaults = SeedData.frenchEcosystemPreset().cards
        assertTrue(frenchDefaults.none { it.id == "card_paypal" || it.name.equals("PayPal", ignoreCase = true) })
        val revolut = frenchDefaults.first { it.id == "card_revolut" }
        assertEquals(null, revolut.linkedAccountId)
        assertEquals("acc_sg", frenchDefaults.first { it.id == "card_amex" }.linkedAccountId)
        assertEquals("acc_sg", frenchDefaults.first { it.id == "card_sg" }.linkedAccountId)
        assertEquals("acc_edenred", frenchDefaults.first { it.id == "card_edenred" }.linkedAccountId)
    }

    @Test
    fun `editing expected income updates forecast timeline and pending cycle income totals`() {
        val today = LocalDate.of(2026, 11, 21)
        val sgAcc = AccountEntity(id = "acc_sg", name = "SG Checking", type = "CHECKING", balance = 1200.0)
        val altAcc = AccountEntity(id = "acc_livret_a", name = "Livret A", type = "SAVINGS", balance = 5000.0)
        val originalEntry = IncomeEntryEntity(
            id = "inc_entry_src_sal_2026_11",
            sourceId = "src_sal",
            title = "Net Salary",
            targetAccountId = "acc_sg",
            expectedDateEpochDay = LocalDate.of(2026, 11, 25).toEpochDay(),
            expectedAmount = 3000.0,
            status = "EXPECTED",
            notes = "Recurring variable"
        )
        val cycleWindow = BillingCycleCalculator.calculateCycle(today, 26, 0)

        val beforeEdit = CashFlowForecastEngine.compute(
            accounts = listOf(sgAcc, altAcc),
            cards = emptyList(),
            allTransactions = emptyList(),
            transfers = emptyList(),
            incomeEntries = listOf(originalEntry),
            cycleWindow = cycleWindow,
            ndfLedgerSummary = com.expenseless.app.domain.NdfLedgerSummary(),
            today = today
        )
        assertEquals(3000.0, beforeEdit.currentCycleExpectedIncome, 0.01)

        // Simulate user modifying expected amount, date, target account, and notes before receipt
        val shiftedDate = LocalDate.of(2026, 11, 24)
        val editedEntry = originalEntry.copy(
            title = "Net Salary + Bonus",
            expectedAmount = 3420.50,
            expectedDateEpochDay = shiftedDate.toEpochDay(),
            targetAccountId = "acc_livret_a",
            notes = "Includes Nov bonus"
        )
        val afterEdit = CashFlowForecastEngine.compute(
            accounts = listOf(sgAcc, altAcc),
            cards = emptyList(),
            allTransactions = emptyList(),
            transfers = emptyList(),
            incomeEntries = listOf(editedEntry),
            cycleWindow = cycleWindow,
            ndfLedgerSummary = com.expenseless.app.domain.NdfLedgerSummary(),
            today = today
        )
        assertEquals(3420.50, afterEdit.currentCycleExpectedIncome, 0.01)
        val tlItem = afterEdit.timelineItems.first { it.id == "tl_inc_${originalEntry.id}" }
        assertEquals("Net Salary + Bonus", tlItem.title)
        assertEquals(3420.50, tlItem.amountDelta, 0.01)
        assertEquals(shiftedDate.toEpochDay(), tlItem.dateEpochDay)
        assertEquals("acc_livret_a", tlItem.accountId)
    }

    @Test
    fun `recurring income horizon preserves edited expected entry without overwriting or duplicating`() {
        val today = LocalDate.of(2026, 11, 21)
        val source = IncomeSourceEntity(
            id = "src_edenred",
            title = "Edenred Meal Top-up",
            monthlyAmount = 190.0,
            payDayOfMonth = 28,
            isActive = true,
            targetAccountId = "acc_edenred",
            incomeKind = "VARIABLE_RECURRING"
        )
        val customizedNov = IncomeEntryEntity(
            id = "inc_entry_src_edenred_2026_11",
            sourceId = "src_edenred",
            title = "Edenred (18 days)",
            targetAccountId = "acc_edenred",
            expectedDateEpochDay = LocalDate.of(2026, 11, 27).toEpochDay(),
            expectedAmount = 162.0,
            status = "EXPECTED",
            notes = "18 worked days"
        )

        val generated = CashFlowForecastEngine.generateRecurringIncomeEntries(
            sources = listOf(source),
            existingEntries = listOf(customizedNov),
            today = today,
            horizonMonths = 2
        )
        // Nov id must NOT be regenerated/overwritten; Dec & Jan generated cleanly
        assertEquals(2, generated.size)
        assertTrue(generated.none { it.id == customizedNov.id })
        assertTrue(generated.all { it.expectedAmount == 190.0 })
    }

    @Test
    fun `portfolio analytics calculator computes cost basis, unrealized gain loss, and 1-day holding move`() {
        val pea = AccountEntity(id = "acc_pea", name = "PEA Vault", type = "INVESTMENT", balance = 5000.0)
        val stocks = listOf(
            TrackedStockEntity(
                symbol = "CW8.PA",
                displayName = "Amundi MSCI World",
                exchange = "EPA",
                currency = "EUR",
                assetType = "ETF",
                lastPrice = 520.0,
                previousClose = 510.0,
                changeAmount = 10.0,
                changePercent = 1.96,
                sharesOwned = 5.0,
                averageBuyPrice = 480.0,
                holdingAccountId = "acc_pea"
            ),
            TrackedStockEntity(
                symbol = "AAPL",
                displayName = "Apple Inc.",
                currency = "USD",
                lastPrice = 200.0,
                previousClose = 205.0,
                changeAmount = -5.0,
                changePercent = -2.44,
                sharesOwned = 0.0, // Watchlist only
                averageBuyPrice = 0.0
            )
        )

        val portfolio = PortfolioAnalyticsCalculator.computePortfolio(stocks, listOf(pea))
        assertEquals(1, portfolio.holdingCount)
        assertEquals(2600.0, portfolio.totalMarketValue, 0.01)
        assertEquals(2400.0, portfolio.totalCostBasis, 0.01)
        assertEquals(200.0, portfolio.totalUnrealizedGainLoss, 0.01)
        assertEquals((200.0 / 2400.0) * 100.0, portfolio.totalUnrealizedGainPercent, 0.01)
        assertEquals(50.0, portfolio.totalDayChangeValue, 0.01)
        assertEquals("PEA Vault", portfolio.positions.first { it.stock.symbol == "CW8.PA" }.holdingAccountName)
        assertEquals(0.0, portfolio.positions.first { it.stock.symbol == "AAPL" }.marketValue, 0.01)
    }

    @Test
    fun `net worth cockpit avoids double counting linked investment vaults and toggles vouchers cleanly`() {
        val today = LocalDate.of(2026, 11, 14)
        val accounts = listOf(
            AccountEntity(id = "acc_sg", name = "SG", type = "CHECKING", balance = 3000.0, minimumBuffer = 300.0),
            AccountEntity(id = "acc_livret_a", name = "Livret A", type = "SAVINGS", balance = 7000.0, targetBalance = 10000.0),
            AccountEntity(id = "acc_edenred", name = "Edenred", type = "VOUCHER", balance = 200.0),
            AccountEntity(id = "acc_pea", name = "PEA", type = "INVESTMENT", balance = 2600.0),
            AccountEntity(id = "acc_cto", name = "CTO Cash", type = "INVESTMENT", balance = 1000.0)
        )
        val stocks = listOf(
            TrackedStockEntity(
                symbol = "CW8.PA",
                displayName = "MSCI World",
                lastPrice = 520.0,
                sharesOwned = 5.0,
                averageBuyPrice = 480.0,
                holdingAccountId = "acc_pea" // Links directly to acc_pea -> don't double-count acc_pea.balance!
            )
        )
        val cards = SeedData.frenchEcosystemPreset().cards
        val amex = cards.first { it.id == "card_amex" }
        val txs = listOf(
            TransactionWithDetails(
                TransactionEntity(id = "amex_1", dateEpochDay = today.toEpochDay(), place = "Flight", categoryId = null, amount = 400.0, cardId = "card_amex"),
                card = amex,
                category = null
            )
        )
        val forecast = CashFlowForecastEngine.compute(
            accounts = accounts,
            cards = cards,
            allTransactions = txs,
            transfers = emptyList(),
            incomeEntries = emptyList(),
            cycleWindow = BillingCycleCalculator.calculateCycle(today, 26, 0),
            ndfLedgerSummary = NdfLedgerCalculator.computeLedger(emptyList()),
            today = today
        )
        val portfolio = PortfolioAnalyticsCalculator.computePortfolio(stocks, accounts)
        val loanSummary = LoanHubSummary(totalRemainingDebt = 1500.0)
        val bnplSummary = InstallmentHubSummary(totalOutstandingLiability = 600.0)

        val nwWithoutVoucher = PortfolioAnalyticsCalculator.computeNetWorth(
            forecastSummary = forecast,
            portfolioSummary = portfolio,
            loanHubSummary = loanSummary,
            installmentHubSummary = bnplSummary,
            accounts = accounts,
            includeVouchers = false
        )
        // Assets = 3000 + 7000 + 2600 (portfolio) + 1000 (unlinked CTO vault) = 13600
        // Liabilities = 400 (AMEX) + 1500 (Loans) + 600 (BNPL) = 2500
        assertEquals(13600.0, nwWithoutVoucher.totalAssets, 0.01)
        assertEquals(2500.0, nwWithoutVoucher.totalLiabilities, 0.01)
        assertEquals(11100.0, nwWithoutVoucher.netWorth, 0.01)

        val nwWithVoucher = PortfolioAnalyticsCalculator.computeNetWorth(
            forecastSummary = forecast,
            portfolioSummary = portfolio,
            loanHubSummary = loanSummary,
            installmentHubSummary = bnplSummary,
            accounts = accounts,
            includeVouchers = true
        )
        assertEquals(13800.0, nwWithVoucher.totalAssets, 0.01)
        assertEquals(11300.0, nwWithVoucher.netWorth, 0.01)
    }

    @Test
    fun `ai coach and investment context builders include income forecast, free cash, deferred cards, and portfolio holdings`() {
        val today = LocalDate.of(2026, 11, 21)
        val cycleWindow = BillingCycleCalculator.calculateCycle(today, 26, 0)
        val accounts = listOf(
            AccountEntity(id = "acc_sg", name = "SG Checking", type = "CHECKING", balance = 2400.0, minimumBuffer = 300.0),
            AccountEntity(id = "acc_livret_a", name = "Livret A", type = "SAVINGS", balance = 8000.0, targetBalance = 10000.0, apyPercent = 2.4)
        )
        val sources = listOf(
            IncomeSourceEntity(id = "inc_sal", title = "Net Salary", monthlyAmount = 3200.0, payDayOfMonth = 26, targetAccountId = "acc_sg")
        )
        val entries = listOf(
            IncomeEntryEntity(
                id = "inc_entry_nov",
                sourceId = "inc_sal",
                title = "Net Salary",
                targetAccountId = "acc_sg",
                expectedDateEpochDay = LocalDate.of(2026, 11, 26).toEpochDay(),
                expectedAmount = 3200.0,
                status = "EXPECTED"
            )
        )
        val stocks = listOf(
            TrackedStockEntity(
                symbol = "CW8.PA",
                displayName = "Amundi MSCI World",
                currency = "EUR",
                assetType = "ETF",
                lastPrice = 520.0,
                previousClose = 510.0,
                changeAmount = 10.0,
                sharesOwned = 5.0,
                averageBuyPrice = 480.0
            )
        )
        val cards = SeedData.frenchEcosystemPreset().cards
        val amex = cards.first { it.id == "card_amex" }
        val txs = listOf(
            TransactionWithDetails(
                TransactionEntity(id = "amex_tx", dateEpochDay = today.toEpochDay(), place = "SNCF", categoryId = null, amount = 350.0, cardId = "card_amex"),
                card = amex,
                category = null
            )
        )
        val forecast = CashFlowForecastEngine.compute(accounts, cards, txs, emptyList(), entries, cycleWindow, NdfLedgerSummary(), today)
        val portfolio = PortfolioAnalyticsCalculator.computePortfolio(stocks, accounts)
        val netWorth = PortfolioAnalyticsCalculator.computeNetWorth(forecast, portfolio, LoanHubSummary(), InstallmentHubSummary(), accounts)

        val coachPayload = GeminiFinancialContextBuilder.build(
            dashboardSummary = DashboardAnalytics.computeSummary(cycleWindow, 2200.0, txs),
            dailySummaryReport = DailySummaryCalculator.compute(today, cycleWindow, 2200.0, txs),
            installmentHubSummary = InstallmentHubSummary(),
            subscriptionHubSummary = SubscriptionHubSummary(),
            loanHubSummary = LoanHubSummary(),
            ndfLedgerSummary = NdfLedgerSummary(),
            tripHubSummary = TripHubSummary(),
            cycleTransactions = txs,
            allTransactions = txs,
            currencySymbol = "€",
            today = today,
            accounts = accounts,
            incomeSources = sources,
            incomeEntries = entries,
            forecastSummary = forecast,
            portfolioSummary = portfolio,
            netWorthSummary = netWorth
        )
        assertTrue(coachPayload.systemInstruction.contains("INCOME FORECAST & EXPECTED INFLOWS"))
        assertTrue(coachPayload.systemInstruction.contains("Net Salary"))
        assertTrue(coachPayload.systemInstruction.contains("True Free Cash Today"))
        assertTrue(coachPayload.systemInstruction.contains("AMEX"))
        assertTrue(coachPayload.systemInstruction.contains("CW8.PA"))

        val surplus = CashFlowSurplusCalculator.compute(
            incomeSources = sources,
            subscriptionHubSummary = SubscriptionHubSummary(),
            loanHubSummary = LoanHubSummary(),
            cycleTransactions = txs,
            accounts = accounts,
            cards = cards,
            forecastSummary = forecast
        )
        val investPayload = InvestmentContextBuilder.build(
            surplusSummary = surplus,
            trackedStocks = stocks,
            installmentHubSummary = InstallmentHubSummary(),
            subscriptionHubSummary = SubscriptionHubSummary(),
            loanHubSummary = LoanHubSummary(),
            ndfLedgerSummary = NdfLedgerSummary(),
            riskProfile = "BALANCED",
            accountType = "PEA / ETF",
            currencySymbol = "€",
            today = today,
            forecastSummary = forecast,
            incomeSources = sources,
            incomeEntries = entries,
            portfolioSummary = portfolio,
            netWorthSummary = netWorth
        )
        assertTrue(investPayload.systemInstruction.contains("INCOME FORECAST & UPCOMING PAYCHECKS"))
        assertTrue(investPayload.systemInstruction.contains("TOTAL NET WORTH & PORTFOLIO HOLDINGS"))
        assertTrue(investPayload.systemInstruction.contains("PRU"))
        assertTrue(investPayload.systemInstruction.contains("CW8.PA"))
    }

    @Test
    fun `json backup v4 round-trips portfolio holdings and stays compatible with v3 backups`() {
        val snapshot = AppBackupSnapshot(
            schemaVersion = AppBackupManager.CURRENT_SCHEMA_VERSION,
            appVersion = "2.5.0",
            exportedAtEpochMs = 1_763_750_000_000L,
            trackedStocks = listOf(
                TrackedStockEntity(
                    symbol = "CW8.PA",
                    displayName = "Amundi MSCI World",
                    exchange = "EPA",
                    currency = "EUR",
                    assetType = "ETF",
                    lastPrice = 520.0,
                    previousClose = 510.0,
                    changeAmount = 10.0,
                    changePercent = 1.96,
                    sharesOwned = 5.25,
                    averageBuyPrice = 482.40,
                    holdingAccountId = "acc_pea",
                    lastUpdatedEpochMs = 1_763_750_000_000L,
                    addedAtEpochMs = 1_763_700_000_000L
                )
            )
        )
        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertEquals(AppBackupManager.CURRENT_SCHEMA_VERSION, restored.schemaVersion)
        assertEquals(1, restored.trackedStocks.size)
        val stock = restored.trackedStocks.first()
        assertEquals(5.25, stock.sharesOwned, 0.001)
        assertEquals(482.40, stock.averageBuyPrice, 0.001)
        assertEquals("acc_pea", stock.holdingAccountId)

        // Schema v3 backup without holding fields still imports cleanly with 0.0 / null defaults
        val legacyV3 = """
            {
              "schemaVersion": 3,
              "appVersion": "2.4.2",
              "exportedAtEpochMs": 1763700000000,
              "tracked_stocks": [
                {"symbol": "AAPL", "displayName": "Apple Inc.", "currency": "USD", "lastPrice": 220.0}
              ]
            }
        """.trimIndent()
        val restoredV3 = AppBackupManager.importJson(legacyV3)
        val aapl = restoredV3.trackedStocks.first()
        assertEquals(0.0, aapl.sharesOwned, 0.001)
        assertEquals(0.0, aapl.averageBuyPrice, 0.001)
        assertEquals(null, aapl.holdingAccountId)
    }

    @Test
    fun `financial snapshot generator renders all required markdown sections with accounts free cash liabilities income portfolio and gemini rules`() {
        val today = LocalDate.of(2026, 11, 21)
        val cycleWindow = BillingCycleCalculator.calculateCycle(today, 26, 0)
        val accounts = listOf(
            AccountEntity(id = "acc_sg", name = "SG Checking", type = "CHECKING", balance = 4200.0, minimumBuffer = 500.0),
            AccountEntity(id = "acc_livret_a", name = "Livret A", type = "SAVINGS", balance = 8000.0, targetBalance = 10000.0, apyPercent = 2.4),
            AccountEntity(id = "acc_edenred", name = "Edenred", type = "VOUCHER", balance = 190.0),
            AccountEntity(id = "acc_pea", name = "PEA", type = "INVESTMENT", balance = 0.0)
        )
        val cards = listOf(
            CardEntity(id = "card_sg", name = "SG", colorHex = "#1E293B", type = "DEBIT", settlementMode = "IMMEDIATE", linkedAccountId = "acc_sg"),
            CardEntity(id = "card_amex", name = "AMEX", colorHex = "#006FCF", type = "CREDIT", billingCutoffDay = 25, settlementMode = "DEFERRED_MONTHLY", debitDayOfMonth = 2, linkedAccountId = "acc_sg")
        )
        val sources = listOf(
            IncomeSourceEntity(id = "inc_sal", title = "Net Salary", monthlyAmount = 3100.0, payDayOfMonth = 26, targetAccountId = "acc_sg")
        )
        val entries = listOf(
            IncomeEntryEntity(
                id = "ent_sal_1",
                sourceId = "inc_sal",
                title = "Net Salary",
                targetAccountId = "acc_sg",
                expectedDateEpochDay = LocalDate.of(2026, 11, 26).toEpochDay(),
                expectedAmount = 3100.0,
                status = "EXPECTED"
            )
        )
        val stocks = listOf(
            TrackedStockEntity(
                symbol = "CW8.PA",
                displayName = "Amundi MSCI World",
                currency = "EUR",
                assetType = "ETF",
                lastPrice = 520.0,
                previousClose = 510.0,
                changeAmount = 10.0,
                changePercent = 1.96,
                sharesOwned = 5.0,
                averageBuyPrice = 480.0,
                holdingAccountId = "acc_pea"
            )
        )
        val txs = listOf(
            TransactionWithDetails(
                transaction = TransactionEntity(
                    id = "tx_amex_1",
                    dateEpochDay = today.toEpochDay(),
                    place = "SNCF",
                    amount = 120.0,
                    cardId = "card_amex",
                    categoryId = null
                ),
                card = cards[1],
                category = null
            )
        )

        val summary = DashboardAnalytics.computeSummary(cycleWindow, 2200.0, txs)
        val daily = DailySummaryCalculator.compute(today, cycleWindow, 2200.0, txs)
        val forecast = CashFlowForecastEngine.compute(
            accounts = accounts,
            cards = cards,
            allTransactions = txs,
            transfers = emptyList(),
            incomeEntries = entries,
            cycleWindow = cycleWindow,
            ndfLedgerSummary = NdfLedgerSummary(),
            today = today
        )
        val portfolio = PortfolioAnalyticsCalculator.computePortfolio(stocks, accounts)
        val netWorth = PortfolioAnalyticsCalculator.computeNetWorth(
            forecastSummary = forecast,
            portfolioSummary = portfolio,
            loanHubSummary = LoanHubSummary(),
            installmentHubSummary = InstallmentHubSummary(),
            accounts = accounts,
            includeVouchers = false
        )

        val snapshot = FinancialSnapshotGenerator.generate(
            dashboardSummary = summary,
            dailySummaryReport = daily,
            forecastSummary = forecast,
            portfolioSummary = portfolio,
            netWorthSummary = netWorth,
            installmentHubSummary = InstallmentHubSummary(),
            subscriptionHubSummary = SubscriptionHubSummary(),
            loanHubSummary = LoanHubSummary(),
            ndfLedgerSummary = NdfLedgerSummary(),
            accounts = accounts,
            cards = cards,
            incomeSources = sources,
            incomeEntries = entries,
            cycleTransactions = txs,
            allTransactions = txs,
            currencySymbol = "€",
            today = today,
            generatedAtEpochMs = 1_763_750_000_000L
        )

        assertEquals("Expenseless_Finance_Brief.md", snapshot.fileName)
        assertTrue(snapshot.markdown.contains("# Expenseless Financial Snapshot"))
        assertTrue(snapshot.markdown.contains("## Gemini CFO Instructions"))
        assertTrue(snapshot.markdown.contains("## True Free Cash Today & Cycle Budget"))
        assertTrue(snapshot.markdown.contains("## Accounts & Balances"))
        assertTrue(snapshot.markdown.contains("## Upcoming Liabilities & Deferred Card Statements"))
        assertTrue(snapshot.markdown.contains("## Income Forecast & Cash-Flow Timeline"))
        assertTrue(snapshot.markdown.contains("## Investment Portfolio & Total Net Worth (Patrimoine Global)"))
        assertTrue(snapshot.markdown.contains("SG Checking"))
        assertTrue(snapshot.markdown.contains("Livret A"))
        assertTrue(snapshot.markdown.contains("AMEX"))
        assertTrue(snapshot.markdown.contains("Net Salary"))
        assertTrue(snapshot.markdown.contains("CW8.PA"))
    }

    @Test
    fun `financial snapshot content fingerprint ignores timestamp changes and detects balance mutations`() {
        val today = LocalDate.of(2026, 11, 21)
        val cycleWindow = BillingCycleCalculator.calculateCycle(today, 26, 0)
        val accountsBase = listOf(AccountEntity(id = "acc_sg", name = "SG", type = "CHECKING", balance = 2500.0))
        val accountsModified = listOf(AccountEntity(id = "acc_sg", name = "SG", type = "CHECKING", balance = 2750.0))

        fun makeSnap(accs: List<AccountEntity>, ts: Long) = FinancialSnapshotGenerator.generate(
            dashboardSummary = DashboardAnalytics.computeSummary(cycleWindow, 2200.0, emptyList()),
            dailySummaryReport = DailySummaryCalculator.compute(today, cycleWindow, 2200.0, emptyList()),
            forecastSummary = CashFlowForecastEngine.compute(
                accounts = accs,
                cards = emptyList(),
                allTransactions = emptyList(),
                transfers = emptyList(),
                incomeEntries = emptyList(),
                cycleWindow = cycleWindow,
                ndfLedgerSummary = NdfLedgerSummary(),
                today = today
            ),
            portfolioSummary = PortfolioAnalyticsCalculator.computePortfolio(emptyList(), accs),
            netWorthSummary = PortfolioAnalyticsCalculator.computeNetWorth(
                forecastSummary = CashFlowForecastEngine.compute(
                    accounts = accs,
                    cards = emptyList(),
                    allTransactions = emptyList(),
                    transfers = emptyList(),
                    incomeEntries = emptyList(),
                    cycleWindow = cycleWindow,
                    ndfLedgerSummary = NdfLedgerSummary(),
                    today = today
                ),
                portfolioSummary = PortfolioAnalyticsCalculator.computePortfolio(emptyList(), accs),
                loanHubSummary = LoanHubSummary(),
                installmentHubSummary = InstallmentHubSummary(),
                accounts = accs,
                includeVouchers = false
            ),
            installmentHubSummary = InstallmentHubSummary(),
            subscriptionHubSummary = SubscriptionHubSummary(),
            loanHubSummary = LoanHubSummary(),
            ndfLedgerSummary = NdfLedgerSummary(),
            accounts = accs,
            cards = emptyList(),
            incomeSources = emptyList(),
            incomeEntries = emptyList(),
            cycleTransactions = emptyList(),
            allTransactions = emptyList(),
            currencySymbol = "€",
            today = today,
            generatedAtEpochMs = ts
        )

        val snapT1 = makeSnap(accountsBase, 1_763_750_000_000L)
        val snapT2 = makeSnap(accountsBase, 1_763_750_999_000L)
        val snapChanged = makeSnap(accountsModified, 1_763_750_999_000L)

        assertEquals(snapT1.contentFingerprint, snapT2.contentFingerprint)
        assertTrue(snapT1.contentFingerprint != snapChanged.contentFingerprint)
    }

    @Test
    fun `gemini gem prompt builder includes dynamic account names deferred card warning and currency symbol`() {
        val prompt = FinancialSnapshotGenerator.buildGeminiGemPrompt(
            currencySymbol = "$",
            accounts = listOf(
                AccountEntity(id = "acc_1", name = "Main Checking", type = "CHECKING"),
                AccountEntity(id = "acc_2", name = "High Yield Vault", type = "SAVINGS")
            ),
            cards = listOf(
                CardEntity(
                    id = "c_amex",
                    name = "AMEX Platinum",
                    colorHex = "#006FCF",
                    type = "CREDIT",
                    billingCutoffDay = 25,
                    settlementMode = "DEFERRED_MONTHLY",
                    debitDayOfMonth = 3
                )
            )
        )
        assertTrue(prompt.contains("Expenseless_Finance_Brief.md"))
        assertTrue(prompt.contains("Main Checking"))
        assertTrue(prompt.contains("High Yield Vault"))
        assertTrue(prompt.contains("AMEX Platinum"))
        assertTrue(prompt.contains("$"))
        assertTrue(prompt.contains("True Free Cash Today"))
    }

    @Test
    fun `google drive oauth pkce protocol builds valid drive file auth url parses redirect and builds multipart payload`() {
        val verifier = GoogleDriveProtocol.generateCodeVerifier()
        val challenge = GoogleDriveProtocol.generateCodeChallenge(verifier)
        val state = GoogleDriveProtocol.generateStateNonce()
        assertTrue(verifier.length >= 32)
        assertTrue(challenge.isNotBlank() && !challenge.contains("="))

        val authUrl = GoogleDriveProtocol.buildAuthorizationUrl(
            clientId = "12345-test.apps.googleusercontent.com",
            codeChallenge = challenge,
            state = state
        )
        assertTrue(authUrl.contains("scope="))
        assertTrue(authUrl.contains("drive.file"))
        assertTrue(authUrl.contains("code_challenge_method=S256"))
        assertTrue(authUrl.contains("state=$state"))

        val parsedOk = GoogleDriveProtocol.parseOAuthRedirect(
            rawUri = "com.expenseless.app:/oauth2redirect?code=auth_code_987&state=$state",
            expectedState = state
        )
        assertEquals(OAuthRedirectResult.Authorized("auth_code_987"), parsedOk)

        val parsedMismatch = GoogleDriveProtocol.parseOAuthRedirect(
            rawUri = "com.expenseless.app:/oauth2redirect?code=auth_code_987&state=wrong_state",
            expectedState = state
        )
        assertTrue(parsedMismatch is OAuthRedirectResult.Failed)

        val multipart = String(
            GoogleDriveProtocol.buildMultipartUploadBody(
                fileName = "Expenseless_Finance_Brief.md",
                mimeType = "text/markdown",
                content = "# Hello Brief",
                boundary = "b_test"
            ),
            Charsets.UTF_8
        )
        assertTrue(multipart.contains("--b_test"))
        assertTrue(multipart.contains("Expenseless_Finance_Brief.md"))
        assertTrue(multipart.contains("# Hello Brief"))

        val fileId = GoogleDriveProtocol.extractFirstDriveFileId("""{"files":[{"id":"drive_id_42","name":"Expenseless_Finance_Brief.md"}]}""")
        assertEquals("drive_id_42", fileId)
    }

    @Test
    fun `early pay now moves future installment slice to today and bills linked account`() {
        val startDate = LocalDate.of(2026, 11, 25)
        val payToday = LocalDate.of(2026, 11, 25)
        val futureDue = startDate.plusDays(30L)
        val creation = InstallmentPlanManager.createPlanAndTransactions(
            title = "Laptop 3x",
            comments = "Work gear",
            enteredAmount = 900.0,
            isEnteredAmountTotal = true,
            installmentCount = 3,
            startDate = startDate,
            cardId = "card_sg",
            categoryId = "cat_shopping",
            autoScheduleFuture = true,
            referenceDate = payToday
        )
        assertEquals(3, creation.slices.size)
        val slice2 = creation.slices[1]
        assertEquals("UNPAID", slice2.status)
        assertEquals(futureDue.toEpochDay(), slice2.dueDateEpochDay)
        assertEquals(null, slice2.paidDateEpochDay)
        val tx2 = creation.transactions.first { it.id == slice2.transactionId }
        assertEquals("SCHEDULED", tx2.transactionStatus)

        // Pay Slice 2 early on payToday (Nov 25) instead of waiting for Dec 25
        val mutation = InstallmentPlanManager.planPaySliceNow(
            plan = creation.plan,
            allPlanSlices = creation.slices,
            targetSlice = slice2,
            existingTx = tx2,
            paidDate = payToday
        )
        val updatedSlice2 = mutation.slicesToUpsert.first()
        assertEquals("PAID", updatedSlice2.status)
        assertEquals(futureDue.toEpochDay(), updatedSlice2.dueDateEpochDay)
        assertEquals(payToday.toEpochDay(), updatedSlice2.paidDateEpochDay)

        val updatedTx2 = mutation.transactionsToUpsert.first()
        assertEquals("CONFIRMED", updatedTx2.transactionStatus)
        assertEquals(payToday.toEpochDay(), updatedTx2.dateEpochDay)
        assertEquals(0, mutation.balanceDeltaReversedTxs.size)
        assertEquals(1, mutation.balanceDeltaAppliedTxs.size)
        assertEquals(2, mutation.updatedPlan.paidInstallments)
        assertEquals("ACTIVE", mutation.updatedPlan.status)
    }

    @Test
    fun `pay now on manual non-auto-scheduled plan creates confirmed transaction cleanly`() {
        val startDate = LocalDate.of(2026, 11, 1)
        val payToday = LocalDate.of(2026, 11, 25)
        val creation = InstallmentPlanManager.createPlanAndTransactions(
            title = "Camera Lens",
            comments = "",
            enteredAmount = 400.0,
            isEnteredAmountTotal = true,
            installmentCount = 4,
            startDate = startDate,
            cardId = "card_amex",
            categoryId = "cat_shopping",
            autoScheduleFuture = false,
            referenceDate = LocalDate.of(2026, 11, 1)
        )
        assertEquals(4, creation.slices.size)
        assertEquals(1, creation.transactions.size)
        val slice2 = creation.slices[1]
        assertEquals(null, slice2.transactionId)
        assertEquals("UNPAID", slice2.status)

        val mutation = InstallmentPlanManager.planPaySliceNow(
            plan = creation.plan,
            allPlanSlices = creation.slices,
            targetSlice = slice2,
            existingTx = null,
            paidDate = payToday
        )
        val paidSlice2 = mutation.slicesToUpsert.first()
        assertEquals("PAID", paidSlice2.status)
        assertEquals(payToday.toEpochDay(), paidSlice2.paidDateEpochDay)
        assertTrue(!paidSlice2.transactionId.isNullOrBlank())

        val createdTx = mutation.transactionsToUpsert.first()
        assertEquals(paidSlice2.transactionId, createdTx.id)
        assertEquals("CONFIRMED", createdTx.transactionStatus)
        assertEquals(payToday.toEpochDay(), createdTx.dateEpochDay)
        assertEquals(100.0, createdTx.amount, 0.01)
        assertEquals(1, mutation.balanceDeltaAppliedTxs.size)
    }

    @Test
    fun `toggling slice paid to unpaid and editing dates syncs transactions and balance deltas`() {
        val startDate = LocalDate.of(2026, 11, 1)
        val creation = InstallmentPlanManager.createPlanAndTransactions(
            title = "Bike Service",
            comments = "Pay 2x",
            enteredAmount = 200.0,
            isEnteredAmountTotal = true,
            installmentCount = 2,
            startDate = startDate,
            cardId = "card_sg",
            categoryId = "cat_transport",
            autoScheduleFuture = true,
            referenceDate = LocalDate.of(2026, 11, 10)
        )
        val slice1 = creation.slices[0]
        val tx1 = creation.transactions.first { it.id == slice1.transactionId }
        assertEquals("PAID", slice1.status)

        // Toggle slice 1 PAID -> UNPAID and move due date forward
        val newDue = LocalDate.of(2026, 12, 5)
        val revertMutation = InstallmentPlanManager.planUpdateSlice(
            plan = creation.plan,
            allPlanSlices = creation.slices,
            targetSlice = slice1,
            existingTx = tx1,
            newDueDate = newDue,
            newPaidDate = null,
            newStatus = "UNPAID",
            newAmount = 105.0
        )
        val revertedSlice1 = revertMutation.slicesToUpsert.first()
        assertEquals("UNPAID", revertedSlice1.status)
        assertEquals(null, revertedSlice1.paidDateEpochDay)
        assertEquals(newDue.toEpochDay(), revertedSlice1.dueDateEpochDay)
        assertEquals(1, revertMutation.balanceDeltaReversedTxs.size)
        assertEquals(0, revertMutation.balanceDeltaAppliedTxs.size)
        val scheduledTx1 = revertMutation.transactionsToUpsert.first()
        assertEquals("SCHEDULED", scheduledTx1.transactionStatus)
        assertEquals(newDue.toEpochDay(), scheduledTx1.dateEpochDay)
        assertEquals(105.0, scheduledTx1.amount, 0.01)
        assertEquals(0, revertMutation.updatedPlan.paidInstallments)
        assertEquals(205.0, revertMutation.updatedPlan.totalAmount, 0.01)

        // Toggle slice 1 back UNPAID -> PAID with custom payment date
        val customPayDate = LocalDate.of(2026, 11, 24)
        val payAgainMutation = InstallmentPlanManager.planUpdateSlice(
            plan = revertMutation.updatedPlan,
            allPlanSlices = listOf(revertedSlice1, creation.slices[1]),
            targetSlice = revertedSlice1,
            existingTx = scheduledTx1,
            newDueDate = newDue,
            newPaidDate = customPayDate,
            newStatus = "PAID",
            newAmount = 105.0
        )
        val paidAgainSlice = payAgainMutation.slicesToUpsert.first()
        assertEquals("PAID", paidAgainSlice.status)
        assertEquals(customPayDate.toEpochDay(), paidAgainSlice.paidDateEpochDay)
        assertEquals(0, payAgainMutation.balanceDeltaReversedTxs.size)
        assertEquals(1, payAgainMutation.balanceDeltaAppliedTxs.size)
        assertEquals("CONFIRMED", payAgainMutation.transactionsToUpsert.first().transactionStatus)
        assertEquals(customPayDate.toEpochDay(), payAgainMutation.transactionsToUpsert.first().dateEpochDay)
    }

    @Test
    fun `editing plan card count and total amount updates slices transactions and balance deltas`() {
        val startDate = LocalDate.of(2026, 11, 1)
        val refDate = LocalDate.of(2026, 11, 20)
        val creation = InstallmentPlanManager.createPlanAndTransactions(
            title = "Standing Desk",
            comments = "Old note",
            enteredAmount = 300.0,
            isEnteredAmountTotal = true,
            installmentCount = 3,
            startDate = startDate,
            cardId = "card_sg",
            categoryId = "cat_housing",
            autoScheduleFuture = true,
            referenceDate = refDate
        )
        // Slice 1 is paid (100.0), slices 2 and 3 are unpaid (100.0 each). Switch to AMEX & 4x total 400.0!
        val editMutation = InstallmentPlanManager.planEditPlan(
            plan = creation.plan,
            existingSlices = creation.slices,
            existingTransactions = creation.transactions,
            newTitle = "Standing Desk Pro",
            newComments = "Updated note",
            newEnteredAmount = 400.0,
            isEnteredAmountTotal = true,
            newInstallmentCount = 4,
            newStartDate = startDate,
            newCardId = "card_amex",
            newCategoryId = "cat_shopping",
            newTripTag = "#HomeOffice",
            newAutoScheduleFuture = true,
            referenceDate = refDate
        )
        assertEquals("Standing Desk Pro", editMutation.updatedPlan.title)
        assertEquals(4, editMutation.updatedPlan.totalInstallments)
        assertEquals(400.0, editMutation.updatedPlan.totalAmount, 0.01)
        assertEquals("card_amex", editMutation.updatedPlan.cardId)
        assertEquals(4, editMutation.slicesToUpsert.size)
        // Slice 1 preserved 100.0 PAID, remaining 300.0 split 100.0 across slices 2, 3, 4
        assertEquals("PAID", editMutation.slicesToUpsert[0].status)
        assertEquals(100.0, editMutation.slicesToUpsert[0].amount, 0.01)
        assertEquals("UNPAID", editMutation.slicesToUpsert[3].status)
        assertEquals(100.0, editMutation.slicesToUpsert[3].amount, 0.01)
        // Old SG CONFIRMED tx reversed, new AMEX CONFIRMED tx applied
        assertEquals(1, editMutation.balanceDeltaReversedTxs.size)
        assertEquals("card_sg", editMutation.balanceDeltaReversedTxs.first().cardId)
        assertEquals(1, editMutation.balanceDeltaAppliedTxs.size)
        assertEquals("card_amex", editMutation.balanceDeltaAppliedTxs.first().cardId)
    }

    @Test
    fun `delete plan reverses only confirmed slice balances`() {
        val creation = InstallmentPlanManager.createPlanAndTransactions(
            title = "Flight Split",
            comments = "",
            enteredAmount = 600.0,
            isEnteredAmountTotal = true,
            installmentCount = 3,
            startDate = LocalDate.of(2026, 11, 10),
            cardId = "card_sg",
            categoryId = "cat_trip",
            autoScheduleFuture = true,
            referenceDate = LocalDate.of(2026, 11, 20)
        )
        // Only slice 1 is CONFIRMED (Nov 10 <= Nov 20); slices 2 & 3 are SCHEDULED
        val deleteMutation = InstallmentPlanManager.planDeletePlan(
            plan = creation.plan,
            existingSlices = creation.slices,
            existingTransactions = creation.transactions
        )
        assertEquals(1, deleteMutation.balanceDeltaReversedTxs.size)
        assertEquals(200.0, deleteMutation.balanceDeltaReversedTxs.first().amount, 0.01)
        assertEquals(3, deleteMutation.slicesToDelete.size)
        assertEquals(3, deleteMutation.transactionsToDelete.size)
    }

    @Test
    fun `json backup v5 round-trips installment slices and upgrades v4 plans cleanly`() {
        val creation = InstallmentPlanManager.createPlanAndTransactions(
            title = "Espresso Machine",
            comments = "Kitchen",
            enteredAmount = 450.0,
            isEnteredAmountTotal = true,
            installmentCount = 3,
            startDate = LocalDate.of(2026, 11, 1),
            cardId = "card_amex",
            categoryId = "cat_shopping",
            autoScheduleFuture = false,
            referenceDate = LocalDate.of(2026, 11, 1),
            tripTag = "#Home"
        )
        val snapshot = AppBackupSnapshot(
            schemaVersion = AppBackupManager.CURRENT_SCHEMA_VERSION,
            appVersion = "2.7.0",
            exportedAtEpochMs = 1_764_000_000_000L,
            installmentPlans = listOf(creation.plan),
            installmentSlices = creation.slices,
            transactions = creation.transactions
        )
        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertEquals(AppBackupManager.CURRENT_SCHEMA_VERSION, restored.schemaVersion)
        assertEquals(1, restored.installmentPlans.size)
        assertEquals("Kitchen", restored.installmentPlans.first().comments)
        assertEquals("#Home", restored.installmentPlans.first().tripTag)
        assertEquals(false, restored.installmentPlans.first().autoScheduleFuture)
        assertEquals(3, restored.installmentSlices.size)
        assertEquals("PAID", restored.installmentSlices[0].status)
        assertEquals("UNPAID", restored.installmentSlices[1].status)
        assertEquals(null, restored.installmentSlices[1].transactionId)

        // Legacy v4 backup without installment_slices synthesizes authoritative slices automatically
        val legacyV4 = """
            {
              "schemaVersion": 4,
              "appVersion": "2.6.1",
              "exportedAtEpochMs": 1763900000000,
              "installment_plans": [
                {
                  "id": "plan_legacy_1",
                  "title": "Legacy Phone",
                  "totalAmount": 300.0,
                  "installmentAmount": 100.0,
                  "totalInstallments": 3,
                  "paidInstallments": 1,
                  "cardId": "card_sg",
                  "categoryId": "cat_shopping",
                  "startDateEpochDay": 20758,
                  "status": "ACTIVE"
                }
              ],
              "transactions": [
                {
                  "id": "tx_leg_1",
                  "dateEpochDay": 20758,
                  "place": "Legacy Phone",
                  "amount": 100.0,
                  "cardId": "card_sg",
                  "categoryId": "cat_shopping",
                  "isInstallment": true,
                  "installmentIndex": 1,
                  "installmentTotal": 3,
                  "installmentPlanId": "plan_legacy_1",
                  "transactionStatus": "CONFIRMED"
                }
              ]
            }
        """.trimIndent()
        val restoredV4 = AppBackupManager.importJson(legacyV4)
        assertEquals(3, restoredV4.installmentSlices.size)
        assertEquals("PAID", restoredV4.installmentSlices[0].status)
        assertEquals("tx_leg_1", restoredV4.installmentSlices[0].transactionId)
        assertEquals("UNPAID", restoredV4.installmentSlices[1].status)
        assertEquals("UNPAID", restoredV4.installmentSlices[2].status)
    }

    @Test
    fun weightedPruCalculationUpdatesAverageCostCorrectly() {
        // Initial buy: 10 shares @ 100.0 -> 1000.0 cost basis
        val (shares1, pru1) = PortfolioAnalyticsCalculator.computeWeightedPru(
            existingShares = 0.0,
            existingAveragePrice = 0.0,
            addedShares = 10.0,
            executionPrice = 100.0
        )
        assertEquals(10.0, shares1, 0.0001)
        assertEquals(100.0, pru1, 0.0001)

        // DCA buy: +5 shares @ 130.0 -> (1000 + 650) / 15 = 110.0
        val (shares2, pru2) = PortfolioAnalyticsCalculator.computeWeightedPru(
            existingShares = shares1,
            existingAveragePrice = pru1,
            addedShares = 5.0,
            executionPrice = 130.0
        )
        assertEquals(15.0, shares2, 0.0001)
        assertEquals(110.0, pru2, 0.0001)
    }

    @Test
    fun portfolioAllocationAndDcaSplitDetectsDriftAndOverAllocation() {
        val stocks = listOf(
            TrackedStockEntity(
                symbol = "CW8.PA",
                displayName = "Amundi MSCI World",
                lastPrice = 500.0,
                sharesOwned = 8.0, // 4000 EUR (80%)
                averageBuyPrice = 450.0,
                targetAllocationPercent = 70.0
            ),
            TrackedStockEntity(
                symbol = "PAEEM.PA",
                displayName = "Emerging Markets",
                lastPrice = 25.0,
                sharesOwned = 40.0, // 1000 EUR (20%)
                averageBuyPrice = 22.0,
                targetAllocationPercent = 30.0
            )
        )
        val portfolio = PortfolioAnalyticsCalculator.computePortfolio(stocks, emptyList())
        val alloc = PortfolioAnalyticsCalculator.computeAllocationAndDcaSplit(
            portfolioSummary = portfolio,
            deployableSurplus = 1000.0
        )

        assertEquals(100.0, alloc.totalAssignedTargetPercent, 0.001)
        assertFalse(alloc.exceedsHundredPercent)

        val cw8 = alloc.items.first { it.symbol == "CW8.PA" }
        val paeem = alloc.items.first { it.symbol == "PAEEM.PA" }
        assertEquals(80.0, cw8.actualPercent, 0.01)
        assertEquals(10.0, cw8.driftPercent!!, 0.01)
        assertEquals(20.0, paeem.actualPercent, 0.01)
        assertEquals(-10.0, paeem.driftPercent!!, 0.01)
        // Projected total = 6000; CW8 target = 4200 (deficit 200), PAEEM target = 1800 (deficit 800)
        assertEquals(200.0, cw8.recommendedDcaAmount, 0.1)
        assertEquals(800.0, paeem.recommendedDcaAmount, 0.1)

        // > 100% validation warning
        val overAllocatedStocks = stocks.map { it.copy(targetAllocationPercent = 60.0) }
        val overPortfolio = PortfolioAnalyticsCalculator.computePortfolio(overAllocatedStocks, emptyList())
        val overAlloc = PortfolioAnalyticsCalculator.computeAllocationAndDcaSplit(overPortfolio, 500.0)
        assertTrue(overAlloc.exceedsHundredPercent)
    }

    @Test
    fun savingsInterestCalculatorHandlesQuinzaineBoundariesAndLeapYears() {
        val livretA = AccountEntity(
            id = "acc_livret",
            name = "Livret A",
            type = "SAVINGS",
            balance = 12000.0,
            apyPercent = 2.4,
            regulatedCapAmount = 22950.0,
            ytdInterestSeed = 5.0
        )

        // Jan 15: 0 completed quinzaines -> only ytdInterestSeed
        val jan15 = SavingsInterestCalculator.computeForAccount(
            account = livretA,
            transfers = emptyList(),
            today = LocalDate.of(2026, 1, 15)
        )!!
        assertEquals(0, jan15.completedQuinzaines)
        assertEquals(5.0, jan15.ytdAccruedInterest, 0.001)
        assertEquals(LocalDate.of(2026, 1, 15), jan15.nextDepositCutoffDate)
        assertEquals(LocalDate.of(2026, 1, 16), jan15.nextWithdrawalOptimalDate)
        assertEquals(10950.0, jan15.capRemaining!!, 0.001)

        // Jan 16: 1 completed quinzaine (12000 * 0.024 / 24 = 12.0) + 5.0 seed = 17.0
        val jan16 = SavingsInterestCalculator.computeForAccount(
            account = livretA,
            transfers = emptyList(),
            today = LocalDate.of(2026, 1, 16)
        )!!
        assertEquals(1, jan16.completedQuinzaines)
        assertEquals(17.0, jan16.ytdAccruedInterest, 0.001)

        // Leap year Feb 20, 2024 -> cutoff is Feb 29, 2024; non-leap Feb 20, 2026 -> Feb 28, 2026
        val leapFeb = SavingsInterestCalculator.computeForAccount(
            account = livretA,
            transfers = emptyList(),
            today = LocalDate.of(2024, 2, 20)
        )!!
        assertEquals(LocalDate.of(2024, 2, 29), leapFeb.nextDepositCutoffDate)

        val nonLeapFeb = SavingsInterestCalculator.computeForAccount(
            account = livretA,
            transfers = emptyList(),
            today = LocalDate.of(2026, 2, 20)
        )!!
        assertEquals(LocalDate.of(2026, 2, 28), nonLeapFeb.nextDepositCutoffDate)
    }

    @Test
    fun backupSchemaV6RoundTripAndBackwardCompatibility() {
        val snapshot = AppBackupSnapshot(
            schemaVersion = 6,
            appVersion = "2.9.0",
            accounts = listOf(
                AccountEntity(
                    id = "acc_livret",
                    name = "Livret A",
                    type = "SAVINGS",
                    balance = 15000.0,
                    apyPercent = 2.4,
                    regulatedCapAmount = 22950.0,
                    ytdInterestSeed = 42.5
                )
            ),
            trackedStocks = listOf(
                TrackedStockEntity(
                    symbol = "CW8.PA",
                    displayName = "Amundi MSCI World",
                    sharesOwned = 10.0,
                    averageBuyPrice = 500.0,
                    targetAllocationPercent = 75.0
                )
            )
        )
        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertEquals(6, restored.schemaVersion)
        assertEquals(22950.0, restored.accounts.first().regulatedCapAmount!!, 0.001)
        assertEquals(42.5, restored.accounts.first().ytdInterestSeed, 0.001)
        assertEquals(75.0, restored.trackedStocks.first().targetAllocationPercent!!, 0.001)
    }

    @Test
    fun financialSnapshotUsesRolling7DayWindowWithoutTruncation() {
        val today = LocalDate.of(2026, 12, 6)
        val cycleWindow = BillingCycleCalculator.calculateCycle(referenceDate = today, startDay = 26)
        val card = SeedData.defaultCards.first()
        val category = SeedData.defaultCategories.first()

        fun txItem(id: String, date: LocalDate, place: String, amount: Double, status: String = "CONFIRMED") =
            TransactionWithDetails(
                transaction = TransactionEntity(
                    id = id,
                    dateEpochDay = date.toEpochDay(),
                    place = place,
                    amount = amount,
                    cardId = card.id,
                    categoryId = category.id,
                    transactionStatus = status
                ),
                card = card,
                category = category
            )

        // 15 confirmed transactions inside [today - 6 .. today], plus out-of-window & scheduled items
        val inWindow = (0 until 15).map { idx ->
            val date = today.minusDays((idx % 7).toLong())
            txItem("in_$idx", date, "InWindow_$idx", 10.0)
        }
        val boundaryOldIncluded = txItem("old_inc", today.minusDays(6), "BoundaryStart", 5.0)
        val boundaryTooOldExcluded = txItem("old_exc", today.minusDays(7), "TooOldTx", 99.0)
        val futureExcluded = txItem("fut_exc", today.plusDays(1), "FutureTx", 88.0)
        val scheduledExcluded = txItem("sched_exc", today, "ScheduledTx", 77.0, status = "SCHEDULED")

        val allTx = inWindow + listOf(boundaryOldIncluded, boundaryTooOldExcluded, futureExcluded, scheduledExcluded)
        val summary = DashboardAnalytics.computeSummary(cycleWindow, 2200.0, allTx)
        val daily = DailySummaryCalculator.compute(today, cycleWindow, 2200.0, allTx)
        val forecast = CashFlowForecastSummary()
        val portfolio = PortfolioAnalyticsCalculator.computePortfolio(emptyList(), SeedData.defaultAccounts)
        val netWorth = NetWorthSummary()

        val result = FinancialSnapshotGenerator.generate(
            dashboardSummary = summary,
            dailySummaryReport = daily,
            forecastSummary = forecast,
            portfolioSummary = portfolio,
            netWorthSummary = netWorth,
            installmentHubSummary = InstallmentHubSummary(),
            subscriptionHubSummary = SubscriptionHubSummary(),
            loanHubSummary = LoanHubSummary(),
            ndfLedgerSummary = NdfLedgerSummary(),
            accounts = SeedData.defaultAccounts,
            cards = SeedData.defaultCards,
            incomeSources = emptyList(),
            incomeEntries = emptyList(),
            cycleTransactions = allTx,
            allTransactions = allTx,
            today = today
        )

        // 15 + 1 boundary = 16 tx, Total = 155.00 €
        assertTrue(result.markdown.contains("Confirmed Transactions — Last 7 Days (2026-11-30 to 2026-12-06, 16 tx, Total 155.00 €):"))
        assertTrue(result.markdown.contains("BoundaryStart"))
        assertTrue(result.markdown.contains("InWindow_14"))
        assertFalse(result.markdown.contains("TooOldTx"))
        assertFalse(result.markdown.contains("FutureTx"))
        assertFalse(result.markdown.contains("ScheduledTx"))

        // Empty 7-day window check
        val emptyResult = FinancialSnapshotGenerator.generate(
            dashboardSummary = DashboardAnalytics.computeSummary(cycleWindow, 2200.0, emptyList()),
            dailySummaryReport = DailySummaryCalculator.compute(today, cycleWindow, 2200.0, emptyList()),
            forecastSummary = forecast,
            portfolioSummary = portfolio,
            netWorthSummary = netWorth,
            installmentHubSummary = InstallmentHubSummary(),
            subscriptionHubSummary = SubscriptionHubSummary(),
            loanHubSummary = LoanHubSummary(),
            ndfLedgerSummary = NdfLedgerCalculator.computeLedger(emptyList()),
            accounts = SeedData.defaultAccounts,
            cards = SeedData.defaultCards,
            incomeSources = emptyList(),
            incomeEntries = emptyList(),
            cycleTransactions = emptyList(),
            allTransactions = listOf(boundaryTooOldExcluded),
            today = today
        )
        assertTrue(emptyResult.markdown.contains("Confirmed Transactions — Last 7 Days (2026-11-30 to 2026-12-06, 0 tx, Total 0.00 €):"))
        assertTrue(emptyResult.markdown.contains("No confirmed transactions recorded in the last 7 days."))
    }

    @Test
    fun wealthProjectorHandlesCompoundGrowthCapSpilloverAndInflation() {
        // Livret A starts near cap (22000 / 22950); monthly contribution = 1000 -> cap fills in Year 1 and spills into equities
        val nominalResult = WealthProjector.simulate(
            WealthProjectionInput(
                initialSavingsBalance = 22_000.0,
                savingsLegalCapTotal = 22_950.0,
                savingsAnnualYieldPercent = 2.4,
                initialEquityAndCashBalance = 10_000.0,
                monthlyContribution = 1_000.0,
                expectedEquityCagrPercent = 8.0,
                annualInflationPercent = 0.0,
                horizonYears = 10
            )
        )
        assertEquals(11, nominalResult.points.size) // Years 0..10
        assertEquals(1, nominalResult.overflowYear)
        assertEquals(32_000.0 + 120_000.0, nominalResult.finalPrincipal, 0.01)
        assertTrue(nominalResult.finalCompoundedGrowth > 40_000.0)
        assertTrue(nominalResult.points.last().equityBalance > 140_000.0)

        // Same inputs with 2.0% inflation reduces real Net Worth below nominal
        val realResult = WealthProjector.simulate(
            WealthProjectionInput(
                initialSavingsBalance = 22_000.0,
                savingsLegalCapTotal = 22_950.0,
                savingsAnnualYieldPercent = 2.4,
                initialEquityAndCashBalance = 10_000.0,
                monthlyContribution = 1_000.0,
                expectedEquityCagrPercent = 8.0,
                annualInflationPercent = 2.0,
                horizonYears = 10
            )
        )
        assertEquals(nominalResult.finalNominalNetWorth, realResult.finalNominalNetWorth, 0.01)
        assertTrue(realResult.finalRealNetWorth < realResult.finalNominalNetWorth)
    }

    @Test
    fun frenchTaxRadarEvaluatesPeaFiveYearExactBoundaryAndCaps() {
        val opened = LocalDate.of(2021, 12, 6)
        val pea = AccountEntity(
            id = "acc_pea",
            name = "PEA Boursorama",
            type = "INVESTMENT",
            balance = 25_000.0,
            openedDateEpochDay = opened.toEpochDay()
        )
        val livretA = AccountEntity(
            id = "acc_livret",
            name = "Livret A",
            type = "SAVINGS",
            balance = 21_500.0
        )
        val ldds = AccountEntity(
            id = "acc_ldds",
            name = "LDDS",
            type = "SAVINGS",
            balance = 8_000.0
        )

        // Day before 5-year anniversary -> COUNTDOWN (1 day remaining)
        val dayBefore = FrenchTaxRadarCalculator.evaluatePeaExemption(pea, LocalDate.of(2026, 12, 5))
        assertEquals(PeaExemptionStatus.COUNTDOWN, dayBefore.status)
        assertEquals(1L, dayBefore.daysRemaining)

        // Exact 5-year anniversary -> TAX_EXEMPT_IR (0 days remaining)
        val onAnniversary = FrenchTaxRadarCalculator.evaluatePeaExemption(pea, LocalDate.of(2026, 12, 6))
        assertEquals(PeaExemptionStatus.TAX_EXEMPT_IR, onAnniversary.status)
        assertEquals(0L, onAnniversary.daysRemaining)

        val radar = FrenchTaxRadarCalculator.computeRadar(
            accounts = listOf(pea, livretA, ldds),
            milestones = emptyList(),
            today = LocalDate.of(2026, 12, 6)
        )
        assertEquals(1, radar.peaSummaries.size)
        assertEquals(2, radar.regulatedCaps.size)
        val livretCap = radar.regulatedCaps.first { it.accountId == "acc_livret" }
        assertEquals(22_950.0, livretCap.legalCap, 0.01)
        assertEquals(1_450.0, livretCap.headroom, 0.01)
        assertTrue(livretCap.isNearOrAtCap)
        val lddsCap = radar.regulatedCaps.first { it.accountId == "acc_ldds" }
        assertEquals(12_000.0, lddsCap.legalCap, 0.01)
        assertEquals(4_000.0, lddsCap.headroom, 0.01)
        assertFalse(lddsCap.isNearOrAtCap)
        assertTrue(radar.upcomingMilestones.size >= 3)
    }

    @Test
    fun backupSchemaV7RoundTripsNetWorthSnapshotsAndTaxMilestones() {
        val openedEpoch = LocalDate.of(2022, 3, 15).toEpochDay()
        val snap = NetWorthSnapshotEntity(
            id = "nw_cycle_26_Nov_25_Dec",
            snapshotDateEpochDay = LocalDate.of(2026, 11, 26).toEpochDay(),
            cycleLabel = "26 Nov – 25 Dec",
            cashAndSavings = 20_000.0,
            portfolioValue = 15_000.0,
            unlinkedInvestments = 0.0,
            voucherTotal = 250.0,
            totalLiabilities = 1_200.0,
            netWorth = 33_800.0,
            isAutoCaptured = true
        )
        val milestone = TaxMilestoneEntity(
            id = "tax_custom_1",
            title = "Taxe foncière",
            dueDateEpochDay = LocalDate.of(2026, 10, 15).toEpochDay(),
            category = "TAXE_FONCIERE",
            estimatedAmount = 1_150.0,
            isRecurringAnnual = true,
            isCompleted = false
        )
        val snapshot = AppBackupSnapshot(
            schemaVersion = 7,
            appVersion = "2.10.0",
            accounts = listOf(
                AccountEntity(
                    id = "acc_pea",
                    name = "PEA",
                    type = "INVESTMENT",
                    balance = 15_000.0,
                    openedDateEpochDay = openedEpoch
                )
            ),
            netWorthSnapshots = listOf(snap),
            taxMilestones = listOf(milestone)
        )
        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertEquals(7, restored.schemaVersion)
        assertEquals(openedEpoch, restored.accounts.first().openedDateEpochDay)
        assertEquals(1, restored.netWorthSnapshots.size)
        assertEquals(33_800.0, restored.netWorthSnapshots.first().netWorth, 0.01)
        assertEquals(1, restored.taxMilestones.size)
        assertEquals(1_150.0, restored.taxMilestones.first().estimatedAmount!!, 0.01)
    }

    @Test
    fun rentalPropertyCalculatorComputesYieldNetCashFlowAndTaxPrep() {
        val today = LocalDate.of(2026, 12, 6)
        val rentSource = IncomeSourceEntity(
            id = "inc_rent",
            title = "Tenant Rent",
            monthlyAmount = 1_200.0,
            payDayOfMonth = 5
        )
        val loan = LoanEntity(
            id = "loan_apt",
            title = "Mortgage",
            startDateEpochDay = LocalDate.of(2024, 1, 1).toEpochDay(),
            durationMonths = 240,
            paymentDayOfMonth = 5,
            monthlyInstallment = 650.0,
            cardId = "card_sg",
            categoryId = "cat_bills"
        )
        val prop = RentalPropertyEntity(
            id = "prop_paris",
            name = "Studio Paris 11",
            purchasePrice = 240_000.0,
            linkedIncomeSourceId = "inc_rent",
            linkedLoanId = "loan_apt",
            monthlyCondoFees = 150.0,
            annualPropertyTax = 1_200.0, // 100/mo
            annualInsurance = 240.0 // 20/mo
        )
        val repairTx = TransactionEntity(
            id = "tx_rep_1",
            dateEpochDay = LocalDate.of(2026, 6, 10).toEpochDay(),
            place = "Plumber",
            amount = 600.0, // 50/mo YTD amortized
            cardId = "card_sg",
            categoryId = "cat_home",
            propertyId = "prop_paris"
        )

        val summary = RentalPropertyCalculator.computeSummary(
            properties = listOf(prop),
            incomeSources = listOf(rentSource),
            incomeEntries = emptyList(),
            loans = listOf(loan),
            transactions = listOf(repairTx),
            today = today
        )

        assertEquals(1, summary.activeCount)
        val rp = summary.properties.first()
        // Annual gross rent = 14,400 -> gross yield = 14400 / 240000 = 6.0%
        assertEquals(6.0, rp.grossYieldPercent, 0.01)
        // Annual deductible = 1800 condo + 1200 tax + 240 ins + 600 repairs = 3,840
        assertEquals(3_840.0, rp.annualDeductibleExpenses, 0.01)
        // Net yield = (14400 - 3840) / 240000 = 4.4%
        assertEquals(4.4, rp.netYieldPercent, 0.01)
        // Monthly outflow = 650 mortgage + 150 condo + 100 tax + 20 ins + 50 repairs = 970 -> net = 1200 - 970 = 230
        assertEquals(230.0, rp.monthlyNetCashFlow, 0.01)
        assertTrue(rp.taxPrepSummary.contains("Studio Paris 11 (2026 Tax Prep)"))
    }

    @Test
    fun cardRewardsCalculatorComputesBreakEvenAndOptimizationCandidates() {
        val today = LocalDate.of(2026, 12, 6)
        val amex = CardEntity(
            id = "card_amex",
            name = "AMEX",
            colorHex = "#000000",
            type = "CREDIT",
            settlementMode = "DEFERRED_MONTHLY",
            rewardProgramName = "Membership Rewards",
            pointsPerEuro = 1.0,
            pointValueEur = 0.01, // 1% value
            annualFeeEur = 120.0
        )
        val sg = CardEntity(
            id = "card_sg",
            name = "SG",
            colorHex = "#1E293B",
            type = "DEBIT",
            settlementMode = "IMMEDIATE"
        )
        val txs = listOf(
            TransactionEntity(
                id = "tx_1",
                dateEpochDay = LocalDate.of(2026, 5, 1).toEpochDay(),
                place = "Airlines",
                amount = 6_000.0,
                cardId = "card_amex",
                categoryId = "cat_travel"
            )
        )
        val netflixOnSg = SubscriptionEntity(
            id = "sub_netflix",
            title = "Netflix",
            amount = 20.0,
            billingDayOfMonth = 10,
            startDateEpochDay = LocalDate.of(2026, 1, 10).toEpochDay(),
            cardId = "card_sg",
            categoryId = "cat_sub",
            billingPeriod = "MONTHLY"
        )

        val rewards = CardRewardsCalculator.computeRewards(
            cards = listOf(amex, sg),
            transactions = txs,
            subscriptions = listOf(netflixOnSg),
            today = today
        )

        assertEquals(1, rewards.rewardCards.size)
        val amexProg = rewards.rewardCards.first()
        assertEquals(6_000.0, amexProg.ytdPointsEarned, 0.01)
        assertEquals(60.0, amexProg.ytdRewardValueEur, 0.01)
        assertEquals(12_000.0, amexProg.breakEvenSpendRequired, 0.01)
        assertEquals(0.5f, amexProg.breakEvenProgressFraction, 0.01f)
        assertFalse(amexProg.isFeeCovered)

        // Netflix (240/yr) on SG should be recommended to move to AMEX (+2.40 EUR/yr)
        assertEquals(1, rewards.optimizationCandidates.size)
        assertEquals(2.40, rewards.totalPotentialGainEur, 0.01)
    }

    @Test
    fun subscriptionGuardDetectsPriceHikeYearlyPeriodAndSevenDayRenewalWindow() {
        val today = LocalDate.of(2026, 12, 1)
        val yearlyPrime = SubscriptionEntity(
            id = "sub_prime",
            title = "Amazon Prime",
            amount = 69.90,
            previousAmount = 49.00,
            billingPeriod = "YEARLY",
            billingDayOfMonth = 8, // Dec 8 = 7 days from Dec 1 -> IN 7-day window!
            startDateEpochDay = LocalDate.of(2025, 12, 8).toEpochDay(),
            cardId = "card_amex",
            categoryId = "cat_sub",
            renewalReminderDays = 7
        )
        val monthlyMusic = SubscriptionEntity(
            id = "sub_music",
            title = "Music",
            amount = 10.0,
            billingPeriod = "MONTHLY",
            billingDayOfMonth = 15, // Dec 15 = 14 days from Dec 1 -> OUTSIDE 7-day window
            startDateEpochDay = LocalDate.of(2026, 1, 15).toEpochDay(),
            cardId = "card_sg",
            categoryId = "cat_sub",
            renewalReminderDays = 7
        )

        val txs = listOf(
            TransactionEntity(
                id = "tx_prime_next",
                dateEpochDay = LocalDate.of(2026, 12, 8).toEpochDay(),
                place = "Amazon Prime",
                amount = 69.90,
                cardId = "card_amex",
                categoryId = "cat_sub",
                transactionStatus = "SCHEDULED",
                subscriptionId = "sub_prime"
            ),
            TransactionEntity(
                id = "tx_music_next",
                dateEpochDay = LocalDate.of(2026, 12, 15).toEpochDay(),
                place = "Music",
                amount = 10.0,
                cardId = "card_sg",
                categoryId = "cat_sub",
                transactionStatus = "SCHEDULED",
                subscriptionId = "sub_music"
            )
        )

        val summary = SubscriptionAndLoanManager.computeSubscriptionHubSummary(
            subscriptions = listOf(yearlyPrime, monthlyMusic),
            subscriptionTransactions = txs,
            cards = SeedData.defaultCards,
            categories = SeedData.defaultCategories,
            today = today
        )

        assertEquals(69.90 + 120.0, summary.activeAnnualizedSpend, 0.01)
        assertEquals(1, summary.priceHikeCount)
        assertEquals(1, summary.upcomingRenewalCount)

        val primeModel = summary.subscriptions.first { it.subscription.id == "sub_prime" }
        assertTrue(primeModel.hasPriceHike)
        assertEquals(20.90, primeModel.priceHikeDelta, 0.01)
        assertTrue(primeModel.isRenewalSoon)
        assertEquals(7L, primeModel.daysUntilNextRenewal)

        val musicModel = summary.subscriptions.first { it.subscription.id == "sub_music" }
        assertFalse(musicModel.hasPriceHike)
        assertFalse(musicModel.isRenewalSoon)
    }

    @Test
    fun backupSchemaV8RoundTripsRentalPropertiesCardRewardsAndSubscriptions() {
        val amexWithRewards = CardEntity(
            id = "card_amex",
            name = "AMEX",
            colorHex = "#000000",
            type = "CREDIT",
            rewardProgramName = "Membership Rewards",
            pointsPerEuro = 1.5,
            pointValueEur = 0.01,
            annualFeeEur = 180.0,
            annualFeeRenewalMonth = 11
        )
        val sub = SubscriptionEntity(
            id = "sub_1",
            title = "Cloud",
            amount = 99.0,
            billingDayOfMonth = 12,
            startDateEpochDay = LocalDate.of(2026, 1, 12).toEpochDay(),
            cardId = "card_amex",
            categoryId = "cat_sub",
            billingPeriod = "YEARLY",
            previousAmount = 79.0,
            renewalReminderDays = 7
        )
        val prop = RentalPropertyEntity(
            id = "prop_1",
            name = "Lyon Studio",
            purchasePrice = 150_000.0,
            monthlyCondoFees = 110.0,
            annualPropertyTax = 850.0,
            annualInsurance = 190.0
        )
        val tx = TransactionEntity(
            id = "tx_rep",
            dateEpochDay = LocalDate.of(2026, 6, 1).toEpochDay(),
            place = "Locksmith",
            amount = 240.0,
            cardId = "card_amex",
            categoryId = "cat_home",
            propertyId = "prop_1"
        )
        val snapshot = AppBackupSnapshot(
            schemaVersion = 8,
            appVersion = "2.11.0",
            cards = listOf(amexWithRewards),
            subscriptions = listOf(sub),
            rentalProperties = listOf(prop),
            transactions = listOf(tx)
        )
        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertEquals(8, restored.schemaVersion)
        assertEquals("Membership Rewards", restored.cards.first().rewardProgramName)
        assertEquals(1.5, restored.cards.first().pointsPerEuro, 0.001)
        assertEquals(11, restored.cards.first().annualFeeRenewalMonth)
        assertEquals("YEARLY", restored.subscriptions.first().billingPeriod)
        assertEquals(79.0, restored.subscriptions.first().previousAmount!!, 0.01)
        assertEquals(1, restored.rentalProperties.size)
        assertEquals(150_000.0, restored.rentalProperties.first().purchasePrice, 0.01)
        assertEquals("prop_1", restored.transactions.first().propertyId)
    }

    @Test
    fun neutralSeedDefaultsContainNoPersonalBankReferencesAndFrenchPresetIsOptIn() {
        val forbiddenTerms = listOf("sg", "livret", "edenred", "amex", "revolut", "deloitte", "honfleur", "uber eats")

        val allNeutralText = (
            SeedData.defaultAccounts.flatMap { listOf(it.id, it.name) } +
                SeedData.defaultCards.flatMap { listOf(it.id, it.name) } +
                SeedData.defaultCategories.map { it.name } +
                SeedData.sampleAccounts().flatMap { listOf(it.id, it.name) } +
                SeedData.sampleIncomeSources().flatMap { listOf(it.id, it.title, it.targetAccountId.orEmpty()) } +
                SeedData.sampleTransactions().flatMap { listOf(it.place, it.comments, it.cardId.orEmpty()) }
            ).joinToString(" ").lowercase()

        forbiddenTerms.forEach { term ->
            assertFalse("Neutral defaults/demo must not contain '$term'", allNeutralText.contains(term))
        }

        assertEquals("acc_main_checking", SeedData.defaultAccounts.single().id)
        assertEquals("Main Checking", SeedData.defaultAccounts.single().name)
        assertEquals("Debit Card", SeedData.defaultCards.single().name)
        assertEquals(1, SeedData.defaultCycleSetting.startDay)
        assertEquals(2000.0, SeedData.defaultCycleSetting.monthlyBudget, 0.01)

        // Opt-in French pack preserves expected regional accounts and caps
        val frenchPack = SeedData.frenchEcosystemPreset()
        assertEquals(26, frenchPack.cycleSetting.startDay)
        assertTrue(frenchPack.accounts.any { it.name == "SG Checking" && it.type == "CHECKING" })
        val livretA = frenchPack.accounts.first { it.name == "Livret A" }
        assertEquals(22_950.0, livretA.regulatedCapAmount!!, 0.01)
        assertEquals(2.4, livretA.apyPercent!!, 0.01)
        assertTrue(frenchPack.cards.any { it.name == "AMEX" && it.settlementMode == "DEFERRED_MONTHLY" })
    }

    @Test
    fun dynamicAccountResolutionWorksWithoutAccSg() {
        val customAccounts = listOf(
            AccountEntity(id = "acc_savings_1", name = "Emergency Fund", type = "SAVINGS", balance = 5000.0),
            AccountEntity(id = "acc_chase", name = "Chase Checking", type = "CHECKING", balance = 1800.0),
            AccountEntity(id = "acc_swile", name = "Work Meal Card", type = "VOUCHER", balance = 120.0)
        )
        assertEquals("acc_chase", AccountResolutionHelper.resolveDefaultCheckingAccountId(customAccounts))
        assertEquals("acc_savings_1", AccountResolutionHelper.resolveDefaultSavingsAccountId(customAccounts))
        assertEquals("acc_swile", AccountResolutionHelper.resolveDefaultVoucherAccountId(customAccounts))

        // Archived checking is skipped cleanly
        val withArchivedChecking = listOf(
            AccountEntity(id = "acc_old", name = "Old", type = "CHECKING", isArchived = true),
            AccountEntity(id = "acc_new", name = "New", type = "CHECKING", isArchived = false)
        )
        assertEquals("acc_new", AccountResolutionHelper.resolveDefaultCheckingAccountId(withArchivedChecking))
    }

    @Test
    fun setupChecklistTracksProgressFromZeroToFive() {
        val zero = SetupChecklistCalculator.compute(
            accounts = SeedData.defaultAccounts,
            cards = SeedData.defaultCards,
            incomeSources = emptyList(),
            transactionCount = 0,
            cycleReviewed = false,
            cardsReviewed = false,
            isAppLockEnabled = false,
            isPrivacyBlurEnabled = false
        )
        assertEquals(0, zero.completedCount)
        assertEquals(5, zero.totalCount)
        assertFalse(zero.isAllCompleted)

        val step3 = SetupChecklistCalculator.compute(
            accounts = listOf(AccountEntity(id = "acc_main_checking", name = "My Bank", type = "CHECKING", balance = 1200.0)),
            cards = SeedData.defaultCards + CardEntity(id = "card_visa", name = "Visa", colorHex = "#000000", type = "DEBIT"),
            incomeSources = emptyList(),
            transactionCount = 0,
            cycleReviewed = true,
            cardsReviewed = false,
            isAppLockEnabled = false,
            isPrivacyBlurEnabled = false
        )
        assertEquals(3, step3.completedCount)

        val five = SetupChecklistCalculator.compute(
            accounts = listOf(
                AccountEntity(id = "acc_main_checking", name = "My Bank", type = "CHECKING", balance = 1200.0),
                AccountEntity(id = "acc_sav", name = "High Yield", type = "SAVINGS", balance = 3000.0)
            ),
            cards = SeedData.defaultCards,
            incomeSources = listOf(
                IncomeSourceEntity(id = "inc_1", title = "Salary", monthlyAmount = 3200.0, payDayOfMonth = 1)
            ),
            transactionCount = 0,
            cycleReviewed = true,
            cardsReviewed = true,
            isAppLockEnabled = true,
            isPrivacyBlurEnabled = false
        )
        assertEquals(5, five.completedCount)
        assertTrue(five.isAllCompleted)
    }

    @Test
    fun legacyBackupWithoutLinkedAccountResolvesCustomCheckingDynamically() {
        val json = """
            {
              "schemaVersion": 8,
              "appVersion": "2.12.0",
              "exportedAtEpochMs": 1765000000000,
              "accounts": [
                {
                  "id": "acc_custom_check",
                  "name": "Everyday Checking",
                  "type": "CHECKING",
                  "colorHex": "#1E293B",
                  "balance": 1500.0
                }
              ],
              "cards": [
                {
                  "id": "card_custom_1",
                  "name": "Rewards Visa",
                  "type": "CREDIT",
                  "settlementMode": "DEFERRED_MONTHLY"
                }
              ],
              "income_sources": [
                {
                  "id": "inc_1",
                  "title": "Paycheck",
                  "monthlyAmount": 2800.0,
                  "payDayOfMonth": 1
                }
              ]
            }
        """.trimIndent()

        val restored = AppBackupManager.importJson(json)
        assertEquals("2.12.0", restored.appVersion)
        assertEquals("acc_custom_check", restored.cards.single().linkedAccountId)
        assertEquals("acc_custom_check", restored.incomeSources.single().targetAccountId)
    }

    @Test
    fun csvParserFallsBackToExistingNeutralCardWhenColumnMissing() {
        val csv = """
            Date;Place;Comments;Amount;Card;Category
            14/11/2026;Bakery;Morning croissant;6.50;;Dining
        """.trimIndent()

        val result = CsvTransferManager.parseCsv(
            csvContent = csv,
            existingCards = SeedData.defaultCards,
            existingCategories = SeedData.defaultCategories
        )

        assertEquals(1, result.importedTransactions.size)
        assertEquals("card_main_debit", result.importedTransactions.single().cardId)
        assertTrue(result.newCards.isEmpty())
    }
}
