package com.expenseless.app.domain

import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.NetWorthSnapshotEntity
import com.expenseless.app.data.TrackedStockEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class InvestmentContextPayload(
    val systemInstruction: String,
    val transparencySummary: String,
    val trackedStockCount: Int,
    val hasIncome: Boolean
)

object InvestmentContextBuilder {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US)

    fun build(
        surplusSummary: CashFlowSurplusSummary,
        trackedStocks: List<TrackedStockEntity>,
        installmentHubSummary: InstallmentHubSummary,
        subscriptionHubSummary: SubscriptionHubSummary,
        loanHubSummary: LoanHubSummary,
        ndfLedgerSummary: NdfLedgerSummary,
        riskProfile: String,
        accountType: String,
        currencySymbol: String,
        today: LocalDate = LocalDate.now(),
        forecastSummary: CashFlowForecastSummary? = null,
        incomeSources: List<IncomeSourceEntity> = emptyList(),
        incomeEntries: List<IncomeEntryEntity> = emptyList(),
        portfolioSummary: PortfolioSummary? = null,
        netWorthSummary: NetWorthSummary? = null,
        allocationSummary: PortfolioAllocationSummary? = null,
        savingsInterestSummaries: Map<String, SavingsInterestSummary> = emptyMap(),
        netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
        frenchTaxRadarSummary: FrenchTaxRadarSummary? = null
    ): InvestmentContextPayload {
        fun fmt(value: Double): String = String.format(Locale.US, "%.2f %s", value, currencySymbol)

        val sb = StringBuilder()
        sb.appendLine("You are Expenseless Investment Co-Pilot, an educational market research & cash-flow allocation assistant.")
        sb.appendLine("IMPORTANT SAFETY RULE: Explicitly frame insights as educational & informational research only — not regulated financial, tax, or investment advice.")
        sb.appendLine("When live web search results are available, reference current market events, earnings dates, and macro news; otherwise base your analysis directly on the live watchlist prices, daily moves, and cash-flow surplus below without inventing news headlines.")
        sb.appendLine("Format every response cleanly for mobile reading:")
        sb.appendLine("- Lead with a 1-sentence **Bottom Line** takeaway.")
        sb.appendLine("- Organize with short ### headings (e.g., ### Cash-Flow Allocation, ### Watchlist & Market Context, ### Risks to Watch).")
        sb.appendLine("- Use concise - bullet points with **bold** tickers, prices, percentages, and cash-flow figures.")
        sb.appendLine("- Keep paragraphs concise (1–2 sentences) and avoid wide multi-column Markdown tables.")
        sb.appendLine()

        sb.appendLine("=== USER INVESTOR PROFILE (${today.format(shortDateFormatter)}) ===")
        sb.appendLine("Risk Profile: $riskProfile | Preferred Account Focus: $accountType | Cash-Flow Currency: $currencySymbol")
        sb.appendLine()

        sb.appendLine("=== MONTHLY CASH-FLOW & INVESTABLE SURPLUS ===")
        if (surplusSummary.hasIncomeConfigured) {
            sb.appendLine("Configured Monthly Income (${surplusSummary.activeIncomeCount} active sources): ${fmt(surplusSummary.totalMonthlyIncome)}")
        } else {
            sb.appendLine("Configured Monthly Income: Not configured yet (0.00 $currencySymbol)")
        }
        sb.appendLine("Fixed Commitments: ${fmt(surplusSummary.fixedCommitmentsTotal)} (Subscriptions: ${fmt(surplusSummary.activeSubscriptionsTotal)}, Loans: ${fmt(surplusSummary.activeLoansTotal)}, Scheduled BNPL this cycle: ${fmt(surplusSummary.scheduledBnplThisCycle)})")
        sb.appendLine("Day-to-Day Confirmed Spend (current cycle): ${fmt(surplusSummary.dayToDaySpend)}")
        sb.appendLine("Monthly Safety Buffer: ${fmt(surplusSummary.safetyBuffer)}")
        sb.appendLine("Investable Surplus Available: ${fmt(surplusSummary.investableSurplus)} (Savings rate pre-buffer: ${String.format(Locale.US, "%.1f%%", surplusSummary.savingsRatePercent)})")
        sb.appendLine("Additional Context -> Active BNPL Outstanding: ${fmt(installmentHubSummary.totalOutstandingLiability)} | NDF Expected Reimbursement: ${fmt(ndfLedgerSummary.netCompanyOwesYou)}")
        sb.appendLine("Recurring Obligations Summary -> ${subscriptionHubSummary.activeCount} active subscriptions, ${loanHubSummary.activeLoanCount} active loans (${fmt(loanHubSummary.totalRemainingDebt)} remaining)")
        if (forecastSummary != null && surplusSummary.hasAccountsConfigured) {
            val wf = forecastSummary.waterfall
            sb.appendLine()
            sb.appendLine("=== ACCOUNTS, DEFERRED CARDS & SURPLUS WATERFALL ===")
            sb.appendLine("Checking Balance: ${fmt(forecastSummary.checkingTotal)} | Savings (Livret A): ${fmt(forecastSummary.savingsTotal)} | Investment Vaults: ${fmt(forecastSummary.investmentVaultTotal)} | Meal Vouchers (ring-fenced): ${fmt(forecastSummary.voucherTotal)}")
            sb.appendLine("Unsettled Deferred Card Debits: ${fmt(wf.unsettledDeferredStatements)} | Remaining Scheduled Bills: ${fmt(wf.remainingScheduledBills)} | Operating Buffer: ${fmt(wf.operatingBuffer)}")
            sb.appendLine("True Free Cash Today: ${fmt(wf.trueFreeCash)} | Emergency Savings Gap to Target: ${fmt(wf.livretATargetGap)} | Deployable Surplus After Safety Target: ${fmt(wf.deployableSurplus)}")
            if (forecastSummary.deferredStatements.isNotEmpty()) {
                forecastSummary.deferredStatements.take(3).forEach { stmt ->
                    sb.appendLine("- Deferred Card [${stmt.card.name}] (${stmt.windowLabel}): ${fmt(stmt.unsettledAmount)} unsettled, debits on ${CashFlowForecastEngine.formatShortDate(stmt.debitDateEpochDay)}")
                }
            }
            if (savingsInterestSummaries.isNotEmpty()) {
                savingsInterestSummaries.values.forEach { si ->
                    val capInfo = si.capRemaining?.let { " | Cap Remaining: ${fmt(it)}" } ?: ""
                    sb.appendLine("- Regulated Savings [${si.accountName}] (${String.format(Locale.US, "%.2f%%", si.apyPercent)} APY): YTD Accrued Interest ${fmt(si.ytdAccruedInterest)} (Projected FY: ${fmt(si.projectedYearEndInterest)}, ${si.completedQuinzaines}/24 quinzaines)$capInfo | ${si.windowHint}")
                }
            }
        }
        if (incomeSources.isNotEmpty() || incomeEntries.isNotEmpty() || forecastSummary != null) {
            val activeIncomeTemplates = incomeSources.filter { it.isActive }
            val upcomingExpected = incomeEntries
                .filter { it.status == "EXPECTED" && it.expectedDateEpochDay >= today.toEpochDay() }
                .sortedBy { it.expectedDateEpochDay }
                .take(6)
            if (activeIncomeTemplates.isNotEmpty() || upcomingExpected.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("=== INCOME FORECAST & UPCOMING PAYCHECKS ===")
                if (forecastSummary != null) {
                    sb.appendLine("Cycle Received: ${fmt(forecastSummary.currentCycleReceivedIncome)} | Cycle Pending Expected: ${fmt(forecastSummary.currentCycleExpectedIncome)} | Next Cycle Expected: ${fmt(forecastSummary.nextCycleExpectedIncome)}")
                }
                activeIncomeTemplates.forEach { src ->
                    sb.appendLine("- Template: ${src.title} [${src.incomeKind}] ${fmt(src.monthlyAmount)} on day ${src.payDayOfMonth}")
                }
                upcomingExpected.forEach { entry ->
                    sb.appendLine("- Upcoming: ${CashFlowForecastEngine.formatShortDate(entry.expectedDateEpochDay)} | ${entry.title}: ${fmt(entry.expectedAmount)}")
                }
            }
        }
        if (netWorthSummary != null || (portfolioSummary?.holdingCount ?: 0) > 0) {
            sb.appendLine()
            sb.appendLine("=== TOTAL NET WORTH & PORTFOLIO HOLDINGS ===")
            netWorthSummary?.let { nw ->
                sb.appendLine("Total Assets: ${fmt(nw.totalAssets)} | Total Liabilities: ${fmt(nw.totalLiabilities)} | Net Worth (Patrimoine Global): ${fmt(nw.netWorth)}")
                sb.appendLine("Allocation: Cash & Savings ${String.format(Locale.US, "%.1f%%", nw.cashAllocationPercent)} | Equities & Vaults ${String.format(Locale.US, "%.1f%%", nw.equityAllocationPercent)} | Liabilities: Deferred ${fmt(nw.unsettledDeferredCards)}, Loans ${fmt(nw.remainingLoanDebt)}, BNPL ${fmt(nw.outstandingBnpl)}")
            }
            if (portfolioSummary != null && portfolioSummary.holdingCount > 0) {
                val pnlSign = if (portfolioSummary.totalUnrealizedGainLoss >= 0.0) "+" else ""
                val daySign = if (portfolioSummary.totalDayChangeValue >= 0.0) "+" else ""
                sb.appendLine("Portfolio Totals (${portfolioSummary.holdingCount} positions): Invested Value ${fmt(portfolioSummary.totalMarketValue)} | Cost Basis ${fmt(portfolioSummary.totalCostBasis)} | All-Time P&L $pnlSign${fmt(portfolioSummary.totalUnrealizedGainLoss)} ($pnlSign${String.format(Locale.US, "%.2f%%", portfolioSummary.totalUnrealizedGainPercent)}) | 1D Move $daySign${fmt(portfolioSummary.totalDayChangeValue)}")
            }
            if (allocationSummary != null && allocationSummary.items.any { it.targetPercent != null }) {
                sb.appendLine("Target Allocation Summary (Assigned: ${String.format(Locale.US, "%.1f%%", allocationSummary.totalAssignedTargetPercent)}${if (allocationSummary.exceedsHundredPercent) " — WARNING >100%" else ""}):")
                allocationSummary.items.filter { it.targetPercent != null }.forEach { item ->
                    val driftSign = if ((item.driftPercent ?: 0.0) >= 0.0) "+" else ""
                    val dcaTag = if (item.recommendedDcaAmount > 0.0) " | Suggested DCA: ${fmt(item.recommendedDcaAmount)}" else ""
                    sb.appendLine("- ${item.symbol}: Actual ${String.format(Locale.US, "%.1f%%", item.actualPercent)} vs Target ${String.format(Locale.US, "%.1f%%", item.targetPercent!!)} (Drift $driftSign${String.format(Locale.US, "%.1f%%", item.driftPercent ?: 0.0)})$dcaTag")
                }
            }
            if (netWorthSnapshots.size >= 2) {
                val ordered = netWorthSnapshots.sortedBy { it.snapshotDateEpochDay }
                val delta = ordered.last().netWorth - ordered[ordered.size - 2].netWorth
                val sign = if (delta >= 0.0) "+" else ""
                sb.appendLine("Net Worth Trend (${ordered.size} cycle snapshots): $sign${fmt(delta)} latest cycle delta")
            }
            if (frenchTaxRadarSummary != null) {
                frenchTaxRadarSummary.peaSummaries.forEach { pea ->
                    sb.appendLine("PEA Fiscal Status [${pea.accountName}]: ${pea.statusSummary}")
                }
                frenchTaxRadarSummary.regulatedCaps.forEach { cap ->
                    sb.appendLine("Regulated Cap [${cap.accountName}]: ${fmt(cap.balance)} / ${fmt(cap.legalCap)} (Headroom ${fmt(cap.headroom)})")
                }
            }
        }
        sb.appendLine()

        val positionsBySymbol = portfolioSummary?.positions?.associateBy { it.stock.symbol } ?: emptyMap()
        sb.appendLine("=== TRACKED STOCK & ETF WATCHLIST (${trackedStocks.size}) ===")
        if (trackedStocks.isEmpty()) {
            sb.appendLine("- Watchlist is currently empty.")
        } else {
            trackedStocks.forEach { stock ->
                val pos = positionsBySymbol[stock.symbol]
                val holdingSuffix = if (pos != null && pos.hasHolding) {
                    val posSign = if (pos.unrealizedGainLoss >= 0.0) "+" else ""
                    val wrapper = pos.holdingAccountName?.let { " in $it" } ?: ""
                    val sharesFormatted = String.format(Locale.US, "%.4f", pos.sharesOwned).trimEnd('0').trimEnd('.')
                    " | Holding: $sharesFormatted sh @ PRU ${StockMarketParser.formatPriceWithCurrency(pos.averageBuyPrice, stock.currency)} -> Val ${StockMarketParser.formatPriceWithCurrency(pos.marketValue, stock.currency)} ($posSign${String.format(Locale.US, "%.2f%%", pos.unrealizedGainPercent)})$wrapper"
                } else {
                    ""
                }
                if (stock.lastPrice > 0.0) {
                    val priceStr = StockMarketParser.formatPriceWithCurrency(stock.lastPrice, stock.currency)
                    val sign = if (stock.changePercent >= 0.0) "+" else ""
                    val pctStr = String.format(Locale.US, "%s%.2f%%", sign, stock.changePercent)
                    val rangeStr = if (stock.dayLow > 0.0 && stock.dayHigh > 0.0) {
                        " | Day Range: ${StockMarketParser.formatPriceWithCurrency(stock.dayLow, stock.currency)} - ${StockMarketParser.formatPriceWithCurrency(stock.dayHigh, stock.currency)}"
                    } else {
                        ""
                    }
                    val exchangeTag = stock.exchange.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                    sb.appendLine("- ${stock.symbol}$exchangeTag | ${stock.displayName} [${stock.assetType}]: $priceStr ($pctStr)$rangeStr$holdingSuffix")
                } else {
                    sb.appendLine("- ${stock.symbol} | ${stock.displayName} [${stock.assetType}]: Quote pending$holdingSuffix")
                }
            }
        }

        val surplusFormatted = fmt(surplusSummary.investableSurplus)
        val transparencySummary = "Surplus: $surplusFormatted • ${trackedStocks.size} tracked • $riskProfile • $accountType"

        return InvestmentContextPayload(
            systemInstruction = sb.toString(),
            transparencySummary = transparencySummary,
            trackedStockCount = trackedStocks.size,
            hasIncome = surplusSummary.hasIncomeConfigured
        )
    }
}
