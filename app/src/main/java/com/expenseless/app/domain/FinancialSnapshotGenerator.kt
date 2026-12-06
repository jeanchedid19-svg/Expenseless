package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.NetWorthSnapshotEntity
import com.expenseless.app.data.TransactionWithDetails
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

data class FinancialSnapshotResult(
    val fileName: String,
    val markdown: String,
    val contentFingerprint: String,
    val generatedAtEpochMs: Long
)

object FinancialSnapshotGenerator {

    const val SNAPSHOT_FILE_NAME = GoogleDriveProtocol.SNAPSHOT_FILE_NAME

    private const val GENERATED_PREFIX = "Generated (UTC): "
    private val isoDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)
    private val utcTimestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT)
        .withZone(ZoneOffset.UTC)

    fun generate(
        dashboardSummary: DashboardSummary,
        dailySummaryReport: DailySummaryReport,
        forecastSummary: CashFlowForecastSummary,
        portfolioSummary: PortfolioSummary,
        netWorthSummary: NetWorthSummary,
        installmentHubSummary: InstallmentHubSummary,
        subscriptionHubSummary: SubscriptionHubSummary,
        loanHubSummary: LoanHubSummary,
        ndfLedgerSummary: NdfLedgerSummary,
        accounts: List<AccountEntity>,
        cards: List<CardEntity>,
        incomeSources: List<IncomeSourceEntity>,
        incomeEntries: List<IncomeEntryEntity>,
        cycleTransactions: List<TransactionWithDetails>,
        allTransactions: List<TransactionWithDetails>,
        currencySymbol: String = "€",
        today: LocalDate = LocalDate.now(),
        generatedAtEpochMs: Long = System.currentTimeMillis(),
        allocationSummary: PortfolioAllocationSummary? = null,
        savingsInterestSummaries: Map<String, SavingsInterestSummary> = emptyMap(),
        netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
        frenchTaxRadarSummary: FrenchTaxRadarSummary? = null,
        rentalHubSummary: RentalHubSummary? = null,
        cardRewardsSummary: CardRewardsSummary? = null
    ): FinancialSnapshotResult {
        fun fmt(value: Double): String = String.format(Locale.US, "%.2f %s", value, currencySymbol)
        fun fmtSigned(value: Double): String =
            if (value >= 0.0) "+${fmt(value)}" else "-${fmt(abs(value))}"
        fun fmtPct(value: Double): String = String.format(Locale.US, "%.1f%%", value)
        fun fmtEpochDay(epochDay: Long?): String =
            epochDay?.let { LocalDate.ofEpochDay(it).format(isoDateFormatter) } ?: "N/A"

        val activeAccounts = accounts.filter { !it.isArchived }
        val accountMap = activeAccounts.associateBy { it.id }
        val cycleWindow = dashboardSummary.cycleWindow
        val waterfall = forecastSummary.waterfall

        val checkingHint = activeAccounts
            .firstOrNull { it.type == "CHECKING" }
            ?.name ?: "Checking Account"
        val savingsHint = activeAccounts
            .firstOrNull { it.type == "SAVINGS" }
            ?.name ?: "Savings / Livret A"
        val deferredCard = cards.firstOrNull { it.settlementMode == "DEFERRED_MONTHLY" }
        val deferredCardLabel = if (deferredCard != null) {
            "${deferredCard.name} (cutoff ${deferredCard.billingCutoffDay} -> debit ${deferredCard.debitDayOfMonth})"
        } else {
            "Deferred Monthly Card (e.g. AMEX debit on 2nd/3rd)"
        }

        val generatedUtc = utcTimestampFormatter.format(Instant.ofEpochMilli(generatedAtEpochMs))

        val sb = StringBuilder()
        sb.appendLine("# Expenseless Financial Snapshot")
        sb.appendLine()
        sb.appendLine("- $GENERATED_PREFIX$generatedUtc")
        sb.appendLine("- Snapshot Date: ${today.format(isoDateFormatter)}")
        sb.appendLine(
            "- Billing Cycle: ${cycleWindow.label} (Start Day ${cycleWindow.startDaySetting}, " +
                "${cycleWindow.daysElapsed}/${cycleWindow.totalDays} days elapsed, ${cycleWindow.daysRemaining} days remaining)"
        )
        sb.appendLine("- Currency: $currencySymbol")
        sb.appendLine()

        // 1. Embedded Gemini CFO Instructions
        sb.appendLine("## Gemini CFO Instructions")
        sb.appendLine(
            "- **Operational Cash vs. Reserve**: Treat **$checkingHint** as operational day-to-day cash and **$savingsHint** as emergency reserve (respecting French Livret A *quinzaine* rules — deposit before the 15th or end of month, withdraw right after the 1st or 16th)."
        )
        sb.appendLine(
            "- **Earmarked Funds Protection**: **NEVER** advise spending cash already committed to **$deferredCardLabel**, upcoming scheduled bills before payday, or the checking operating buffer."
        )
        sb.appendLine(
            "- **Spend vs. Invest Metrics**: Use **True Free Cash Today** (`${fmt(waterfall.trueFreeCash)}`) for safe immediate discretionary spending decisions, and **Deployable Surplus** (`${fmt(waterfall.deployableSurplus)}`) for new savings or investment allocations after closing emergency reserve gaps."
        )
        sb.appendLine(
            "- **Ring-Fenced Vouchers**: Meal/transit vouchers (`${fmt(waterfall.voucherBalance)}`) cannot pay general bills or investments and must be excluded from liquid cash capacity."
        )
        sb.appendLine(
            "- **No Duplicate Counting**: Unsettled deferred card statements (`${fmt(waterfall.unsettledDeferredStatements)}`) are deducted cleanly from checking liquidity — do not double-count confirmed card swipes on top of statement liabilities."
        )
        sb.appendLine()

        // 2. True Free Cash Today & Liquidity Waterfall
        sb.appendLine("## True Free Cash Today & Cycle Budget")
        sb.appendLine("- Liquid Checking Balance: **${fmt(waterfall.checkingBalance)}**")
        sb.appendLine("- Less Unsettled Deferred Card Statements: -${fmt(waterfall.unsettledDeferredStatements)}")
        sb.appendLine("- Less Remaining Scheduled Immediate Bills (this cycle): -${fmt(waterfall.remainingScheduledBills)}")
        sb.appendLine("- Less Operating Cushion (minimum buffers): -${fmt(waterfall.operatingBuffer)}")
        sb.appendLine("- **True Free Cash Today**: **${fmt(waterfall.trueFreeCash)}**")
        sb.appendLine("- Less Emergency / Savings Target Gap: -${fmt(waterfall.livretATargetGap)}")
        sb.appendLine("- **Deployable Surplus (for Investing / Extra Saving)**: **${fmt(waterfall.deployableSurplus)}**")
        sb.appendLine("- Ring-Fenced Meal Vouchers Balance: ${fmt(waterfall.voucherBalance)}")
        sb.appendLine("- Cycle Target Budget: ${fmt(dashboardSummary.monthlyBudget)} | Confirmed Spend: ${fmt(dashboardSummary.netSpend)} (${fmtPct(dashboardSummary.budgetProgress * 100.0)}) | Projected Cycle Spend: ${fmt(dashboardSummary.projectedCycleSpend)}")
        sb.appendLine("- Remaining Cycle Budget: ${fmt(dashboardSummary.remainingBudget)} | Today's Spend: ${fmt(dailySummaryReport.todayTotalSpend)} | Safe Daily Limit After Today: ${fmt(dailySummaryReport.updatedDailyLimit)}/day (${dailySummaryReport.verdict})")
        sb.appendLine()

        // 3. Accounts & Balances
        sb.appendLine("## Accounts & Balances")
        if (forecastSummary.accountSummaries.isEmpty() && activeAccounts.isEmpty()) {
            sb.appendLine("- No active accounts configured.")
        } else {
            val summariesByAccountId = forecastSummary.accountSummaries.associateBy { it.account.id }
            activeAccounts.forEach { acc ->
                val liq = summariesByAccountId[acc.id]
                val parts = mutableListOf(
                    "Type: ${acc.type}",
                    "Balance: **${fmt(acc.balance)}**"
                )
                if (acc.minimumBuffer > 0.0) {
                    parts += "Buffer: ${fmt(acc.minimumBuffer)}"
                }
                if (acc.targetBalance != null && acc.targetBalance > 0.0) {
                    val progress = liq?.targetProgressFraction?.times(100f)?.toDouble()
                        ?: (acc.balance / acc.targetBalance * 100.0).coerceIn(0.0, 100.0)
                    val gap = liq?.targetGap ?: (acc.targetBalance - acc.balance).coerceAtLeast(0.0)
                    parts += "Goal: ${fmt(acc.targetBalance)} (${fmtPct(progress)}, gap ${fmt(gap)})"
                }
                if (acc.apyPercent != null && acc.apyPercent > 0.0) {
                    val estInterest = liq?.estimatedAnnualInterest ?: (acc.balance * acc.apyPercent / 100.0)
                    parts += "APY: ${String.format(Locale.US, "%.2f%%", acc.apyPercent)} (~${fmt(estInterest)}/yr)"
                }
                val savingsInterest = savingsInterestSummaries[acc.id]
                if (savingsInterest != null) {
                    parts += "YTD Accrued Interest: ${fmt(savingsInterest.ytdAccruedInterest)} (${savingsInterest.completedQuinzaines}/24 quinzaines, proj FY ${fmt(savingsInterest.projectedYearEndInterest)})"
                    savingsInterest.capRemaining?.let { capRem ->
                        parts += "Cap Remaining: ${fmt(capRem)}"
                    }
                }
                if (liq != null && acc.type == "CHECKING") {
                    parts += "True Free Cash: **${fmt(liq.trueFreeCash)}**"
                    if (liq.unsettledDeferredCardTotal > 0.0) {
                        parts += "Earmarked Deferred: ${fmt(liq.unsettledDeferredCardTotal)}"
                    }
                    if (liq.remainingScheduledImmediateBills > 0.0) {
                        parts += "Scheduled Bills: ${fmt(liq.remainingScheduledImmediateBills)}"
                    }
                }
                sb.appendLine("- **${acc.name}**: ${parts.joinToString(" | ")}")
                if (!liq?.quinzaineHint.isNullOrBlank()) {
                    sb.appendLine("  - _${liq.quinzaineHint}_")
                }
            }
        }
        sb.appendLine()

        // 4. Upcoming Liabilities & Deferred Card Statements
        sb.appendLine("## Upcoming Liabilities & Deferred Card Statements")
        if (forecastSummary.deferredStatements.isEmpty()) {
            sb.appendLine("- No active deferred card statements.")
        } else {
            forecastSummary.deferredStatements.forEach { stmt ->
                val debitAccName = stmt.linkedAccountId?.let { accountMap[it]?.name } ?: "Unlinked"
                val statusTag = when {
                    stmt.isSettled -> "SETTLED"
                    stmt.isClosedStatement -> "CLOSED / PENDING DEBIT"
                    else -> "ACCRUING"
                }
                sb.appendLine(
                    "- **${stmt.card.name} Statement (${stmt.windowLabel})**: Total ${fmt(stmt.confirmedSpend + stmt.scheduledSpend)} " +
                        "(Confirmed ${fmt(stmt.confirmedSpend)}, Scheduled ${fmt(stmt.scheduledSpend)}, Settled ${fmt(stmt.settledAmount)}, " +
                        "**Unsettled ${fmt(stmt.unsettledAmount)}**) | Cutoff: Day ${stmt.card.billingCutoffDay} | " +
                        "Auto-Debit: **${fmtEpochDay(stmt.debitDateEpochDay)}** (Day ${stmt.card.debitDayOfMonth}) from $debitAccName [$statusTag]"
                )
            }
        }

        val activeSubscriptions = subscriptionHubSummary.subscriptions.filter { it.isEffectiveActive }
        sb.appendLine("- **Recurring Subscriptions**: ${subscriptionHubSummary.activeCount} active (${fmt(subscriptionHubSummary.activeMonthlyCommitment)}/mo)")
        activeSubscriptions.take(10).forEach { subUi ->
            val sub = subUi.subscription
            val nextDate = subUi.nextBillingDate?.format(isoDateFormatter) ?: "N/A"
            sb.appendLine("  - ${sub.title}: ${fmt(sub.amount)}/mo (Day ${sub.billingDayOfMonth}, next: $nextDate, card: ${subUi.card?.name ?: "Card"})")
        }

        sb.appendLine(
            "- **Active Loans**: ${loanHubSummary.activeLoanCount} active (Monthly Total: ${fmt(loanHubSummary.totalMonthlyLoanPayments)}, Remaining Debt: ${fmt(loanHubSummary.totalRemainingDebt)})"
        )
        loanHubSummary.loans.filter { it.remainingBalance > 0.01 }.forEach { loanUi ->
            val nextDate = loanUi.nextPaymentDate?.format(isoDateFormatter) ?: "N/A"
            val endDate = loanUi.endDate?.format(isoDateFormatter) ?: "N/A"
            sb.appendLine(
                "  - ${loanUi.loan.title}: ${fmt(loanUi.loan.monthlyInstallment)}/mo | Remaining: ${fmt(loanUi.remainingBalance)} | Next: $nextDate | Ends: $endDate"
            )
        }

        sb.appendLine(
            "- **BNPL Pay-in-X Plans**: ${installmentHubSummary.activePlans.size} active (Outstanding Liability: ${fmt(installmentHubSummary.totalOutstandingLiability)})"
        )
        installmentHubSummary.activePlans.forEach { planUi ->
            val nextDate = planUi.nextDebitDate?.format(isoDateFormatter) ?: "N/A"
            sb.appendLine(
                "  - ${planUi.plan.title} (${planUi.cardName}): ${planUi.paidInstallmentsCount}/${planUi.totalInstallments} paid | Remaining: ${fmt(planUi.remainingAmount)} | Next Debit: ${fmt(planUi.nextDebitAmount)} on $nextDate"
            )
        }

        sb.appendLine(
            "- **Work Expenses (NDF) Reimbursement Owed**: ${fmt(ndfLedgerSummary.netCompanyOwesYou)} (${ndfLedgerSummary.openReceiptsCount} open receipts, Out-of-Pocket ${fmt(ndfLedgerSummary.totalOutOfPocket)}, Reimbursed ${fmt(ndfLedgerSummary.totalReimbursed)})"
        )
        sb.appendLine()

        // 5. Income Forecast & Cash-Flow Timeline
        sb.appendLine("## Income Forecast & Cash-Flow Timeline")
        sb.appendLine(
            "- Current Cycle Income: Received **${fmt(forecastSummary.currentCycleReceivedIncome)}** vs Expected Remaining **${fmt(forecastSummary.currentCycleExpectedIncome)}**"
        )
        sb.appendLine("- Next Cycle Expected Total Inflows: **${fmt(forecastSummary.nextCycleExpectedIncome)}**")

        val activeSources = incomeSources.filter { it.isActive }
        if (activeSources.isNotEmpty()) {
            sb.appendLine("- Recurring Income Streams:")
            activeSources.forEach { src ->
                val targetName = src.targetAccountId?.let { accountMap[it]?.name } ?: "Unassigned Account"
                sb.appendLine("  - ${src.title} [${src.incomeKind}]: ${fmt(src.monthlyAmount)}/mo on Day ${src.payDayOfMonth} -> $targetName")
            }
        }

        val relevantEntries = incomeEntries
            .filter { entry ->
                val date = LocalDate.ofEpochDay(entry.expectedDateEpochDay)
                !date.isBefore(today.minusDays(35)) && !date.isAfter(today.plusDays(45))
            }
            .sortedBy { it.expectedDateEpochDay }
            .take(12)
        if (relevantEntries.isNotEmpty()) {
            sb.appendLine("- Concrete Income Schedule (-35d to +45d):")
            relevantEntries.forEach { entry ->
                val dateStr = fmtEpochDay(entry.expectedDateEpochDay)
                val targetName = entry.targetAccountId?.let { accountMap[it]?.name } ?: "Account"
                val amountShown = entry.actualAmount ?: entry.expectedAmount
                sb.appendLine("  - [$dateStr] ${entry.title}: ${fmt(amountShown)} (${entry.status}) -> $targetName")
            }
        }

        if (forecastSummary.timelineItems.isNotEmpty()) {
            sb.appendLine("- Upcoming Cash-Flow Milestones:")
            forecastSummary.timelineItems.take(15).forEach { item ->
                val dateStr = fmtEpochDay(item.dateEpochDay)
                val accTag = item.accountId?.let { accountMap[it]?.name }?.let { " [$it]" }.orEmpty()
                val projectedTag = if (item.isProjected) " (projected)" else ""
                sb.appendLine("  - $dateStr | ${item.title}: **${fmtSigned(item.amountDelta)}**$accTag — ${item.subtitle}$projectedTag")
            }
        }
        sb.appendLine()

        // 6. Investment Portfolio & Total Net Worth
        sb.appendLine("## Investment Portfolio & Total Net Worth (Patrimoine Global)")
        sb.appendLine("- **Total Net Worth**: **${fmt(netWorthSummary.netWorth)}**")
        sb.appendLine(
            "- Total Assets: ${fmt(netWorthSummary.totalAssets)} (Cash & Savings: ${fmt(netWorthSummary.cashAndSavingsTotal)}, Portfolio Holdings: ${fmt(netWorthSummary.portfolioValue)}, Unlinked Investment Vaults: ${fmt(netWorthSummary.unlinkedInvestmentVaultsTotal)}, Vouchers ${if (netWorthSummary.includeVouchers) "INCLUDED" else "excluded"}: ${fmt(netWorthSummary.voucherTotal)})"
        )
        sb.appendLine(
            "- Total Liabilities: ${fmt(netWorthSummary.totalLiabilities)} (Deferred Cards: ${fmt(netWorthSummary.unsettledDeferredCards)}, Loans: ${fmt(netWorthSummary.remainingLoanDebt)}, BNPL: ${fmt(netWorthSummary.outstandingBnpl)}) | Debt-to-Asset Ratio: ${fmtPct(netWorthSummary.debtToAssetPercent)}"
        )
        sb.appendLine(
            "- Asset Allocation: ${fmtPct(netWorthSummary.cashAllocationPercent)} Cash & Savings | ${fmtPct(netWorthSummary.equityAllocationPercent)} Equities & Investment Vaults"
        )
        sb.appendLine(
            "- Portfolio Summary: ${portfolioSummary.holdingCount} holdings | Market Value **${fmt(portfolioSummary.totalMarketValue)}** | Cost Basis ${fmt(portfolioSummary.totalCostBasis)} | Unrealized P&L **${fmtSigned(portfolioSummary.totalUnrealizedGainLoss)}** (${fmtSignedPercent(portfolioSummary.totalUnrealizedGainPercent)}) | 1D Move ${fmtSigned(portfolioSummary.totalDayChangeValue)}"
        )

        val ownedPositions = portfolioSummary.positions.filter { it.hasHolding }
        if (ownedPositions.isNotEmpty()) {
            sb.appendLine("- Held Positions:")
            ownedPositions.forEach { pos ->
                val accTag = pos.holdingAccountName?.let { " | Account: $it" }.orEmpty()
                val allocItem = allocationSummary?.items?.firstOrNull { it.symbol == pos.stock.symbol }
                val allocTag = if (allocItem?.targetPercent != null) {
                    val driftSign = if ((allocItem.driftPercent ?: 0.0) >= 0.0) "+" else ""
                    " | Weight ${fmtPct(allocItem.actualPercent)} vs Target ${fmtPct(allocItem.targetPercent)} (Drift $driftSign${fmtPct(allocItem.driftPercent ?: 0.0)})"
                } else {
                    ""
                }
                sb.appendLine(
                    "  - **${pos.stock.symbol}** (${pos.stock.displayName}): ${formatShares(pos.sharesOwned)} shares | PRU ${fmtNative(pos.averageBuyPrice, pos.stock.currency)} | Price ${fmtNative(pos.effectivePrice, pos.stock.currency)} | Value **${fmtNative(pos.marketValue, pos.stock.currency)}** | P&L ${fmtNativeSigned(pos.unrealizedGainLoss, pos.stock.currency)} (${fmtSignedPercent(pos.unrealizedGainPercent)})$accTag$allocTag"
                )
            }
        }
        if (allocationSummary != null && allocationSummary.recommendedSplitTotal > 0.0) {
            val splitItems = allocationSummary.items.filter { it.recommendedDcaAmount > 0.0 }
            if (splitItems.isNotEmpty()) {
                sb.appendLine("- Suggested Monthly Surplus DCA Split (${fmt(allocationSummary.recommendedSplitTotal)}):")
                splitItems.forEach { item ->
                    sb.appendLine("  - **${item.symbol}**: ${fmt(item.recommendedDcaAmount)}")
                }
            }
        }
        if (netWorthSnapshots.isNotEmpty()) {
            val ordered = netWorthSnapshots.sortedBy { it.snapshotDateEpochDay }
            val recent = ordered.takeLast(6)
            val deltaText = if (ordered.size >= 2) {
                val prev = ordered[ordered.size - 2].netWorth
                val curr = ordered.last().netWorth
                " | Latest Cycle Delta: ${fmtSigned(curr - prev)}"
            } else {
                ""
            }
            sb.appendLine("- Historical Net Worth Snapshots (${ordered.size} recorded$deltaText):")
            recent.forEach { snap ->
                sb.appendLine("  - [${fmtEpochDay(snap.snapshotDateEpochDay)}] (${snap.cycleLabel}): **${fmt(snap.netWorth)}**")
            }
        }
        if (frenchTaxRadarSummary != null) {
            val hasPea = frenchTaxRadarSummary.peaSummaries.isNotEmpty()
            val hasCaps = frenchTaxRadarSummary.regulatedCaps.isNotEmpty()
            val hasMilestones = frenchTaxRadarSummary.upcomingMilestones.isNotEmpty()
            if (hasPea || hasCaps || hasMilestones) {
                sb.appendLine("- French Tax & Regulated-Account Radar:")
                frenchTaxRadarSummary.peaSummaries.forEach { pea ->
                    sb.appendLine("  - **${pea.accountName}**: ${pea.statusSummary}")
                }
                frenchTaxRadarSummary.regulatedCaps.forEach { cap ->
                    sb.appendLine("  - **${cap.accountName} Cap**: ${fmt(cap.balance)} / ${fmt(cap.legalCap)} (${(cap.fillFraction * 100).toInt()}%, Room: ${fmt(cap.headroom)})")
                }
                frenchTaxRadarSummary.upcomingMilestones.filter { !it.milestone.isCompleted }.take(4).forEach { ms ->
                    sb.appendLine("  - Milestone [${fmtEpochDay(ms.effectiveDueDate.toEpochDay())}]: ${ms.milestone.title} (${ms.daysUntilDue}d)")
                }
            }
        }

        val watchlistOnly = portfolioSummary.positions.filter { !it.hasHolding }
        if (watchlistOnly.isNotEmpty()) {
            sb.appendLine("- Watchlist Only (0 shares held):")
            watchlistOnly.take(10).forEach { pos ->
                val s = pos.stock
                sb.appendLine(
                    "  - **${s.symbol}** (${s.displayName}, ${s.assetType}): ${fmtNative(s.lastPrice, s.currency)} (${fmtSignedPercent(s.changePercent)} 1D)"
                )
            }
        }
        sb.appendLine()

        // 7. Current Cycle Spending & Recent Activity
        sb.appendLine("## Current Cycle Spending & Recent Activity")
        if (dashboardSummary.categoryBreakdowns.isEmpty()) {
            sb.appendLine("- No confirmed category spend recorded yet this cycle.")
        } else {
            sb.appendLine("- Spend by Category:")
            dashboardSummary.categoryBreakdowns.take(10).forEach { cat ->
                val fixedTag = if (cat.isFixed) " [Fixed]" else ""
                sb.appendLine("  - ${cat.categoryName}$fixedTag: ${fmt(cat.amount)} (${fmtPct(cat.percentage.toDouble())}, ${cat.transactionCount} tx)")
            }
        }
        if (dashboardSummary.cardBreakdowns.isNotEmpty()) {
            sb.appendLine("- Spend by Card:")
            dashboardSummary.cardBreakdowns.forEach { card ->
                sb.appendLine("  - ${card.cardName}: ${fmt(card.netAmount)} (${card.transactionCount} tx)")
            }
        }
        if (subscriptionHubSummary.activeCount > 0) {
            sb.appendLine(
                "- Subscriptions Guard: ${subscriptionHubSummary.activeCount} active | Annualized Spend **${fmt(subscriptionHubSummary.activeAnnualizedSpend)}/yr** (${fmt(subscriptionHubSummary.activeMonthlyCommitment)}/mo avg) | Price Hikes: ${subscriptionHubSummary.priceHikeCount} | Renewing Soon (<=7d): ${subscriptionHubSummary.upcomingRenewalCount}"
            )
            subscriptionHubSummary.subscriptions.filter { it.hasPriceHike || it.isRenewalSoon }.take(5).forEach { sub ->
                val tags = buildList {
                    if (sub.hasPriceHike) add("Price Hike +${fmt(sub.priceHikeDelta)}")
                    if (sub.isRenewalSoon) add("Renews in ${sub.daysUntilNextRenewal}d")
                }.joinToString(", ")
                sb.appendLine("  - **${sub.subscription.title}** (${fmt(sub.subscription.amount)}/${sub.subscription.billingPeriod.lowercase(Locale.ROOT)}): $tags")
            }
        }
        if (rentalHubSummary != null && rentalHubSummary.properties.isNotEmpty()) {
            sb.appendLine("- Rental Properties (*Suivi Locatif* — ${rentalHubSummary.activeCount} active, Total Net Cash Flow **${fmtSigned(rentalHubSummary.totalMonthlyNetCashFlow)}/mo**, Avg Net Yield ${fmtPct(rentalHubSummary.averageNetYieldPercent)}):")
            rentalHubSummary.properties.forEach { rp ->
                sb.appendLine("  - **${rp.property.name}**: Rent ${fmt(rp.monthlyGrossRent)}/mo | Outflow ${fmt(rp.monthlyMortgage + rp.monthlyCondoFees + rp.monthlyAmortizedTax + rp.monthlyAmortizedInsurance + rp.monthlyAmortizedRepairs)}/mo | Net **${fmtSigned(rp.monthlyNetCashFlow)}/mo** | Net Yield ${fmtPct(rp.netYieldPercent)}")
            }
        }
        if (cardRewardsSummary != null && cardRewardsSummary.rewardCards.isNotEmpty()) {
            sb.appendLine("- Card Rewards & Break-Even:")
            cardRewardsSummary.rewardCards.forEach { rc ->
                val feeState = if (rc.isFeeCovered) "FEE COVERED (+${fmt(rc.netValueVsFeeEur)})" else "${(rc.breakEvenProgressFraction * 100).toInt()}% of ${fmt(rc.annualFeeEur)} fee"
                sb.appendLine("  - **${rc.card.name}** (${rc.programName}): ${rc.ytdPointsEarned.toInt()} pts (${fmt(rc.ytdRewardValueEur)} value YTD) — $feeState")
            }
            if (cardRewardsSummary.optimizationCandidates.isNotEmpty()) {
                sb.appendLine("  - Subscription Optimization Candidates (+${fmt(cardRewardsSummary.totalPotentialGainEur)}/yr potential): " +
                    cardRewardsSummary.optimizationCandidates.take(4).joinToString(", ") { "${it.subscription.title} -> ${it.recommendedCard.name}" })
            }
        }

        val windowStartDate = today.minusDays(6)
        val windowStartEpoch = windowStartDate.toEpochDay()
        val todayEpoch = today.toEpochDay()
        val last7DaysConfirmed = allTransactions
            .filter {
                it.transaction.transactionStatus != "SCHEDULED" &&
                    it.transaction.dateEpochDay in windowStartEpoch..todayEpoch
            }
            .sortedByDescending { it.transaction.dateEpochDay }
        val sevenDayTotal = last7DaysConfirmed.sumOf { it.transaction.amount }
        sb.appendLine(
            "- Confirmed Transactions — Last 7 Days (${windowStartDate.format(isoDateFormatter)} to ${today.format(isoDateFormatter)}, ${last7DaysConfirmed.size} tx, Total ${fmt(sevenDayTotal)}):"
        )
        if (last7DaysConfirmed.isNotEmpty()) {
            last7DaysConfirmed.forEach { item ->
                val tx = item.transaction
                val cardName = item.card?.name ?: "Card"
                val catName = item.category?.name ?: "Other"
                sb.appendLine("  - [${tx.localDate.format(isoDateFormatter)}] ${tx.place}: ${fmt(tx.amount)} ($cardName • $catName)")
            }
        } else {
            sb.appendLine("  - No confirmed transactions recorded in the last 7 days.")
        }

        val markdown = sb.toString()
        val fingerprint = contentFingerprint(markdown)
        return FinancialSnapshotResult(
            fileName = SNAPSHOT_FILE_NAME,
            markdown = markdown,
            contentFingerprint = fingerprint,
            generatedAtEpochMs = generatedAtEpochMs
        )
    }

    fun contentFingerprint(markdown: String): String {
        val normalized = markdown
            .lineSequence()
            .filterNot { it.trimStart().startsWith("- $GENERATED_PREFIX") || it.startsWith(GENERATED_PREFIX) }
            .joinToString("\n")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(Locale.ROOT, byte) }
    }

    fun buildGeminiGemPrompt(
        currencySymbol: String = "€",
        accounts: List<AccountEntity> = emptyList(),
        cards: List<CardEntity> = emptyList()
    ): String {
        val activeAccounts = accounts.filter { !it.isArchived }
        val checkingName = activeAccounts.firstOrNull { it.type == "CHECKING" }?.name ?: "SG Checking"
        val savingsName = activeAccounts.firstOrNull { it.type == "SAVINGS" }?.name ?: "Livret A"
        val deferredCard = cards.firstOrNull { it.settlementMode == "DEFERRED_MONTHLY" }
        val deferredLabel = deferredCard?.let {
            "${it.name} (cutoff day ${it.billingCutoffDay}, debited day ${it.debitDayOfMonth})"
        } ?: "AMEX deferred card debited on the 2nd/3rd"

        return buildString {
            appendLine("You are \"My CFO\", my personal chief financial officer powered by my live Expenseless snapshot stored in Google Drive (`$SNAPSHOT_FILE_NAME`).")
            appendLine()
            appendLine("Before answering any financial question:")
            appendLine("1. Always read the latest attached/linked Google Drive file `$SNAPSHOT_FILE_NAME` in full first.")
            appendLine("2. Always express amounts in `$currencySymbol` (or original stock ticker currency alongside `$currencySymbol` totals when reviewing equities).")
            appendLine()
            appendLine("Strict Accounting Rules:")
            appendLine("- Treat **$checkingName** as operational cash and **$savingsName** as my emergency reserve (apply French Livret A *quinzaine* timing when suggesting transfers).")
            appendLine("- **NEVER** recommend spending funds already earmarked for **$deferredLabel**, upcoming scheduled bills, or checking buffers.")
            appendLine("- Use **True Free Cash Today** to answer \"Can I afford X right now?\" and **Deployable Surplus** to size investments or extra savings.")
            appendLine("- Keep meal/transit vouchers strictly separate from liquid cash and investing capacity.")
            appendLine("- Factor in my upcoming salary/rent inflows, NDF reimbursements owed to me, loans, BNPL installments, and portfolio PRU / unrealized P&L before recommending actions.")
            appendLine()
            appendLine("Response Format (optimized for mobile):")
            appendLine("- Lead with a crisp **Bottom Line** answer (1–2 sentences with exact numbers).")
            appendLine("- Follow with short `###` sections and bullet points highlighting dates, exact `$currencySymbol` numbers, and concrete next steps.")
        }.trimEnd()
    }

    private fun fmtSignedPercent(value: Double): String {
        val prefix = if (value >= 0.0) "+" else ""
        return "$prefix${String.format(Locale.US, "%.2f%%", value)}"
    }

    private fun formatShares(shares: Double): String {
        return if (abs(shares - shares.toLong()) < 0.0001) {
            shares.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", shares).trimEnd('0').trimEnd('.')
        }
    }

    private fun fmtNative(amount: Double, currencyCode: String): String {
        val suffix = when (currencyCode.uppercase(Locale.ROOT)) {
            "EUR" -> "€"
            "USD" -> "$"
            "GBP" -> "£"
            else -> currencyCode
        }
        return String.format(Locale.US, "%.2f %s", amount, suffix)
    }

    private fun fmtNativeSigned(amount: Double, currencyCode: String): String {
        val prefix = if (amount >= 0.0) "+" else "-"
        return "$prefix${fmtNative(abs(amount), currencyCode)}"
    }
}
