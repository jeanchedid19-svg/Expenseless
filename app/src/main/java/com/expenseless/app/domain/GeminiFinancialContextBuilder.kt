package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.NetWorthSnapshotEntity
import com.expenseless.app.data.TransactionWithDetails
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class GeminiContextPayload(
    val systemInstruction: String,
    val transparencySummary: String,
    val scheduledCount: Int,
    val recentCount: Int
)

object GeminiFinancialContextBuilder {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)

    fun build(
        dashboardSummary: DashboardSummary,
        dailySummaryReport: DailySummaryReport,
        installmentHubSummary: InstallmentHubSummary,
        subscriptionHubSummary: SubscriptionHubSummary,
        loanHubSummary: LoanHubSummary,
        ndfLedgerSummary: NdfLedgerSummary,
        tripHubSummary: TripHubSummary,
        cycleTransactions: List<TransactionWithDetails>,
        allTransactions: List<TransactionWithDetails>,
        currencySymbol: String = "€",
        today: LocalDate = LocalDate.now(),
        accounts: List<AccountEntity> = emptyList(),
        incomeSources: List<IncomeSourceEntity> = emptyList(),
        incomeEntries: List<IncomeEntryEntity> = emptyList(),
        forecastSummary: CashFlowForecastSummary? = null,
        portfolioSummary: PortfolioSummary? = null,
        netWorthSummary: NetWorthSummary? = null,
        netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
        frenchTaxRadarSummary: FrenchTaxRadarSummary? = null,
        rentalHubSummary: RentalHubSummary? = null,
        cardRewardsSummary: CardRewardsSummary? = null
    ): GeminiContextPayload {
        fun fmt(value: Double): String = String.format(Locale.US, "%.2f %s", value, currencySymbol)

        val cycleWindow = dashboardSummary.cycleWindow
        val next2CycleEnd = BillingCycleCalculator.calculateCycle(
            referenceDate = today,
            startDay = cycleWindow.startDaySetting,
            cycleOffset = 2
        ).endDate

        val foreseenScheduled = allTransactions
            .filter {
                it.transaction.transactionStatus == "SCHEDULED" &&
                    !it.transaction.localDate.isBefore(today) &&
                    !it.transaction.localDate.isAfter(next2CycleEnd)
            }
            .sortedBy { it.transaction.dateEpochDay }

        val recentConfirmed = allTransactions
            .filter {
                it.transaction.transactionStatus != "SCHEDULED" &&
                    !it.transaction.localDate.isAfter(today)
            }
            .sortedByDescending { it.transaction.dateEpochDay }
            .take(15)

        val sb = StringBuilder()
        sb.appendLine("You are Expenseless Coach, an insightful, practical personal finance & budget advisor powered by Gemini 3.8 Flash.")
        sb.appendLine("Respond clearly and concisely using only the currency symbol '$currencySymbol'.")
        sb.appendLine("Highlight current cycle pacing vs budget, today's spending verdict, and call out foreseen scheduled obligations (BNPL Pay-in-X, subscriptions, loans) and expected NDF reimbursements.")
        sb.appendLine("Format every response for easy mobile reading:")
        sb.appendLine("- Start with a 1-sentence **Bottom Line** takeaway.")
        sb.appendLine("- Organize details under short ### section headings (e.g., ### Budget Pacing, ### Upcoming Obligations, ### Next Steps).")
        sb.appendLine("- Use short - bullet points with **bold** amounts, dates, and merchant names.")
        sb.appendLine("- Keep paragraphs to 1–2 sentences and prefer bullet lists over wide multi-column tables.")
        sb.appendLine()
        sb.appendLine("=== CURRENT PAYDAY CYCLE ===")
        sb.appendLine("Cycle Window: ${cycleWindow.label} (${cycleWindow.daysElapsed}/${cycleWindow.totalDays} days elapsed, ${cycleWindow.daysRemaining} days left)")
        sb.appendLine("Monthly Target Budget: ${fmt(dashboardSummary.monthlyBudget)}")
        sb.appendLine("Confirmed Net Spend: ${fmt(dashboardSummary.netSpend)} (${String.format(Locale.US, "%.1f%%", dashboardSummary.budgetProgress * 100f)} of budget)")
        sb.appendLine("Scheduled Later This Cycle: ${fmt(dashboardSummary.scheduledInstallmentsSpend)} -> Projected Cycle Total: ${fmt(dashboardSummary.projectedCycleSpend)}")
        sb.appendLine("Remaining Budget: ${fmt(dashboardSummary.remainingBudget)} | Safe Daily Limit After Today: ${fmt(dailySummaryReport.updatedDailyLimit)}/day")
        sb.appendLine()
        sb.appendLine("=== TODAY'S SNAPSHOT (${today.format(shortDateFormatter)}) ===")
        sb.appendLine("Today Total Spend: ${fmt(dailySummaryReport.todayTotalSpend)} | Daily Limit Entering Today: ${fmt(dailySummaryReport.dailyLimitBeforeToday)}/day")
        sb.appendLine("Verdict: ${dailySummaryReport.statusNote}")
        if (dailySummaryReport.todayTransactions.isNotEmpty()) {
            dailySummaryReport.todayTransactions.forEach { item ->
                val fixedTag = if (item.isFixedBill) " [Fixed]" else ""
                sb.appendLine("- ${item.place}: ${fmt(item.amount)} (${item.cardName}, ${item.categoryName})$fixedTag")
            }
        }
        sb.appendLine()
        sb.appendLine("=== SPEND BY CATEGORY (THIS CYCLE) ===")
        if (dashboardSummary.categoryBreakdowns.isEmpty()) {
            sb.appendLine("- No confirmed category spend yet this cycle.")
        } else {
            dashboardSummary.categoryBreakdowns.take(10).forEach { cat ->
                val fixedTag = if (cat.isFixed) " [Fixed]" else ""
                sb.appendLine("- ${cat.categoryName}$fixedTag: ${fmt(cat.amount)} (${String.format(Locale.US, "%.1f%%", cat.percentage)}, ${cat.transactionCount} tx)")
            }
        }
        sb.appendLine()
        sb.appendLine("=== SPEND BY PAYMENT CARD ===")
        if (dashboardSummary.cardBreakdowns.isEmpty()) {
            sb.appendLine("- No card spend yet this cycle.")
        } else {
            dashboardSummary.cardBreakdowns.forEach { card ->
                sb.appendLine("- ${card.cardName}: ${fmt(card.netAmount)} (${card.transactionCount} tx)")
            }
        }
        sb.appendLine()
        sb.appendLine("=== FORESEEN UPCOMING OBLIGATIONS (NEXT ~2 CYCLES THROUGH ${next2CycleEnd.format(shortDateFormatter)}) ===")
        sb.appendLine("BNPL Active Plans: ${installmentHubSummary.activePlans.size} (Outstanding: ${fmt(installmentHubSummary.totalOutstandingLiability)})")
        sb.appendLine("Recurring Subscriptions: ${subscriptionHubSummary.activeCount} active (${fmt(subscriptionHubSummary.activeMonthlyCommitment)}/mo)")
        sb.appendLine("Loans: ${loanHubSummary.activeLoanCount} active (Monthly: ${fmt(loanHubSummary.totalMonthlyLoanPayments)}, Remaining Debt: ${fmt(loanHubSummary.totalRemainingDebt)})")
        sb.appendLine("Work Expenses (NDF) Expected Reimbursement: ${fmt(ndfLedgerSummary.netCompanyOwesYou)} (${ndfLedgerSummary.openReceiptsCount} open receipts)")
        if (tripHubSummary.clusters.isNotEmpty()) {
            val tripLine = tripHubSummary.clusters.take(4).joinToString("; ") { "${it.tag}: ${fmt(it.netTotal)}" }
            sb.appendLine("Trips & Getaways: $tripLine")
        }
        if (foreseenScheduled.isEmpty()) {
            sb.appendLine("Scheduled Future Debits: None scheduled through ${next2CycleEnd.format(shortDateFormatter)}.")
        } else {
            sb.appendLine("Upcoming Scheduled Debits (${foreseenScheduled.size}):")
            foreseenScheduled.take(25).forEach { detail ->
                val tx = detail.transaction
                val kind = when {
                    tx.installmentPlanId != null -> "BNPL ${tx.installmentIndex ?: 1}/${tx.installmentTotal ?: 4}"
                    tx.subscriptionId != null -> "Subscription"
                    tx.loanId != null -> "Loan"
                    else -> "Scheduled"
                }
                val cardName = detail.card?.name ?: "Card"
                sb.appendLine("- ${tx.localDate.format(shortDateFormatter)} | ${tx.place} | ${fmt(tx.amount)} | $cardName | $kind")
            }
        }
        sb.appendLine()
        sb.appendLine("=== RECENT CONFIRMED TRANSACTIONS (${recentConfirmed.size}) ===")
        if (recentConfirmed.isEmpty()) {
            sb.appendLine("- None recorded yet.")
        } else {
            recentConfirmed.forEach { detail ->
                val tx = detail.transaction
                val cardName = detail.card?.name ?: "Card"
                val catName = detail.category?.name ?: "Other"
                sb.appendLine("- ${tx.localDate.format(shortDateFormatter)} | ${tx.place} | ${fmt(tx.amount)} | $cardName | $catName")
            }
        }

        val activeAccounts = accounts.filter { !it.isArchived }
        val accountMap = activeAccounts.associateBy { it.id }

        if (incomeSources.isNotEmpty() || incomeEntries.isNotEmpty() || forecastSummary != null) {
            sb.appendLine()
            sb.appendLine("=== INCOME FORECAST & EXPECTED INFLOWS ===")
            val activeTemplates = incomeSources.filter { it.isActive }
            if (activeTemplates.isNotEmpty()) {
                sb.appendLine("Active Recurring Templates (${activeTemplates.size}):")
                activeTemplates.forEach { src ->
                    val targetName = src.targetAccountId?.let { accountMap[it]?.name } ?: "Unassigned"
                    sb.appendLine("- ${src.title} [${src.incomeKind}]: ${fmt(src.monthlyAmount)} on day ${src.payDayOfMonth} -> $targetName")
                }
            }
            if (forecastSummary != null) {
                sb.appendLine(
                    "Current Cycle Inflows: Received ${fmt(forecastSummary.currentCycleReceivedIncome)} | Pending Expected ${fmt(forecastSummary.currentCycleExpectedIncome)} | Next Cycle Expected ${fmt(forecastSummary.nextCycleExpectedIncome)}"
                )
            }
            val upcomingIncomes = incomeEntries
                .filter { it.status == "EXPECTED" && it.expectedDateEpochDay >= today.toEpochDay() }
                .sortedBy { it.expectedDateEpochDay }
                .take(8)
            if (upcomingIncomes.isNotEmpty()) {
                sb.appendLine("Upcoming Expected Income Milestones:")
                upcomingIncomes.forEach { entry ->
                    val targetName = entry.targetAccountId?.let { accountMap[it]?.name } ?: "Unassigned"
                    val noteSuffix = entry.notes.trim().takeIf {
                        it.isNotEmpty() && it != "Recurring fixed" && it != "Recurring variable"
                    }?.let { " ($it)" } ?: ""
                    sb.appendLine("- ${LocalDate.ofEpochDay(entry.expectedDateEpochDay).format(shortDateFormatter)} | ${entry.title} | ${fmt(entry.expectedAmount)} -> $targetName$noteSuffix")
                }
            }
        }

        if (activeAccounts.isNotEmpty() && forecastSummary != null) {
            sb.appendLine()
            sb.appendLine("=== ACCOUNTS, TRUE FREE CASH & DEFERRED CARDS ===")
            sb.appendLine("True Free Cash Today: ${fmt(forecastSummary.totalTrueFreeCash)} | Checking Total: ${fmt(forecastSummary.checkingTotal)} | Savings Total: ${fmt(forecastSummary.savingsTotal)} | Vouchers: ${fmt(forecastSummary.voucherTotal)}")
            activeAccounts.forEach { acc ->
                val targetStr = acc.targetBalance?.takeIf { it > 0.0 }?.let { " (Goal: ${fmt(it)})" } ?: ""
                sb.appendLine("- ${acc.name} [${acc.type}]: ${fmt(acc.balance)}$targetStr")
            }
            if (forecastSummary.deferredStatements.isNotEmpty()) {
                sb.appendLine("Deferred Card Statements:")
                forecastSummary.deferredStatements.forEach { stmt ->
                    val targetAcc = stmt.linkedAccountId?.let { accountMap[it]?.name } ?: "Checking"
                    val statusTag = if (stmt.isSettled) "SETTLED" else "Unsettled ${fmt(stmt.unsettledAmount)}"
                    sb.appendLine("- ${stmt.card.name} (${stmt.windowLabel}): $statusTag | Debits $targetAcc on ${LocalDate.ofEpochDay(stmt.debitDateEpochDay).format(shortDateFormatter)}")
                }
            }
        }

        if (netWorthSummary != null && (activeAccounts.isNotEmpty() || (portfolioSummary?.holdingCount ?: 0) > 0)) {
            sb.appendLine()
            sb.appendLine("=== PORTFOLIO HOLDINGS & NET WORTH (PATRIMOINE GLOBAL) ===")
            sb.appendLine(
                "Net Worth: ${fmt(netWorthSummary.netWorth)} | Total Assets: ${fmt(netWorthSummary.totalAssets)} | Total Liabilities: ${fmt(netWorthSummary.totalLiabilities)} (Cash ${String.format(Locale.US, "%.1f%%", netWorthSummary.cashAllocationPercent)}, Equities/Vaults ${String.format(Locale.US, "%.1f%%", netWorthSummary.equityAllocationPercent)})"
            )
            if (portfolioSummary != null && portfolioSummary.holdingCount > 0) {
                val pnlSign = if (portfolioSummary.totalUnrealizedGainLoss >= 0.0) "+" else ""
                val daySign = if (portfolioSummary.totalDayChangeValue >= 0.0) "+" else ""
                sb.appendLine(
                    "Portfolio (${portfolioSummary.holdingCount} holdings): Value ${fmt(portfolioSummary.totalMarketValue)} vs Cost Basis ${fmt(portfolioSummary.totalCostBasis)} | Unrealized P&L $pnlSign${fmt(portfolioSummary.totalUnrealizedGainLoss)} ($pnlSign${String.format(Locale.US, "%.2f%%", portfolioSummary.totalUnrealizedGainPercent)}) | 1D Move $daySign${fmt(portfolioSummary.totalDayChangeValue)}"
                )
                portfolioSummary.positions.filter { it.hasHolding }.forEach { pos ->
                    val posSign = if (pos.unrealizedGainLoss >= 0.0) "+" else ""
                    val wrapper = pos.holdingAccountName?.let { " [$it]" } ?: ""
                    sb.appendLine(
                        "- ${pos.stock.symbol}$wrapper: ${String.format(Locale.US, "%.4f", pos.sharesOwned).trimEnd('0').trimEnd('.')} sh @ PRU ${StockMarketParser.formatPriceWithCurrency(pos.averageBuyPrice, pos.stock.currency)} -> Val ${StockMarketParser.formatPriceWithCurrency(pos.marketValue, pos.stock.currency)} ($posSign${String.format(Locale.US, "%.2f%%", pos.unrealizedGainPercent)})"
                    )
                }
            }
            if (netWorthSnapshots.size >= 2) {
                val ordered = netWorthSnapshots.sortedBy { it.snapshotDateEpochDay }
                val latest = ordered.last()
                val prev = ordered[ordered.size - 2]
                val delta = latest.netWorth - prev.netWorth
                val deltaSign = if (delta >= 0.0) "+" else ""
                sb.appendLine("Net Worth History (${ordered.size} snapshots): Latest ${fmt(latest.netWorth)} vs prior ${fmt(prev.netWorth)} ($deltaSign${fmt(delta)})")
            }
            if (frenchTaxRadarSummary != null) {
                frenchTaxRadarSummary.peaSummaries.forEach { pea ->
                    sb.appendLine("- Tax Radar [PEA ${pea.accountName}]: ${pea.statusSummary}")
                }
                frenchTaxRadarSummary.regulatedCaps.forEach { cap ->
                    sb.appendLine("- Tax Radar [${cap.accountName} Cap]: ${fmt(cap.balance)} / ${fmt(cap.legalCap)} (Headroom ${fmt(cap.headroom)})")
                }
                frenchTaxRadarSummary.upcomingMilestones.filter { !it.milestone.isCompleted }.take(3).forEach { ms ->
                    sb.appendLine("- Fiscal Deadline [${ms.effectiveDueDate.format(shortDateFormatter)}]: ${ms.milestone.title}")
                }
            }
        }
        if (subscriptionHubSummary.activeCount > 0) {
            sb.appendLine()
            sb.appendLine("=== SUBSCRIPTIONS GUARD & CARD REWARDS ===")
            sb.appendLine("Annualized Subscriptions: ${fmt(subscriptionHubSummary.activeAnnualizedSpend)}/yr | Price Hikes: ${subscriptionHubSummary.priceHikeCount} | Renewals <=7d: ${subscriptionHubSummary.upcomingRenewalCount}")
            subscriptionHubSummary.subscriptions.filter { it.hasPriceHike || it.isRenewalSoon }.take(5).forEach { sub ->
                sb.appendLine("- Sub Alert [${sub.subscription.title}]: ${fmt(sub.subscription.amount)} (${sub.subscription.billingPeriod}), hike=${sub.hasPriceHike}, daysToRenew=${sub.daysUntilNextRenewal}")
            }
            if (cardRewardsSummary != null && cardRewardsSummary.rewardCards.isNotEmpty()) {
                cardRewardsSummary.rewardCards.forEach { rc ->
                    sb.appendLine("- Card Reward [${rc.card.name}]: ${rc.ytdPointsEarned.toInt()} pts (${fmt(rc.ytdRewardValueEur)}) vs ${fmt(rc.annualFeeEur)} fee")
                }
                cardRewardsSummary.optimizationCandidates.take(3).forEach { cand ->
                    sb.appendLine("- Optimization: Move ${cand.subscription.title} -> ${cand.recommendedCard.name} (+${fmt(cand.estimatedAnnualValueEur)}/yr)")
                }
            }
        }
        if (rentalHubSummary != null && rentalHubSummary.properties.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("=== RENTAL PROPERTIES (SUIVI LOCATIF) ===")
            sb.appendLine("Active Properties: ${rentalHubSummary.activeCount} | Total Net Cash Flow: ${fmt(rentalHubSummary.totalMonthlyNetCashFlow)}/mo | Avg Net Yield: ${String.format(Locale.US, "%.2f%%", rentalHubSummary.averageNetYieldPercent)}")
            rentalHubSummary.properties.forEach { rp ->
                sb.appendLine("- ${rp.property.name}: Rent ${fmt(rp.monthlyGrossRent)}/mo, Net ${fmt(rp.monthlyNetCashFlow)}/mo, Net Yield ${String.format(Locale.US, "%.2f%%", rp.netYieldPercent)}")
            }
        }

        val confirmedCycleCount = cycleTransactions.count { it.transaction.transactionStatus != "SCHEDULED" }
        val transparencySummary = "${cycleWindow.label} • $confirmedCycleCount cycle tx • ${foreseenScheduled.size} scheduled debits • ${installmentHubSummary.activePlans.size} BNPL • ${subscriptionHubSummary.activeCount} subs • ${loanHubSummary.activeLoanCount} loans • ${ndfLedgerSummary.openReceiptsCount} open NDF"

        return GeminiContextPayload(
            systemInstruction = sb.toString(),
            transparencySummary = transparencySummary,
            scheduledCount = foreseenScheduled.size,
            recentCount = recentConfirmed.size
        )
    }
}
