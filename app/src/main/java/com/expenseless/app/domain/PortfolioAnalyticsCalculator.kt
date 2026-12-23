package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.TrackedStockEntity

data class PositionValuation(
    val stock: TrackedStockEntity,
    val sharesOwned: Double,
    val averageBuyPrice: Double,
    val effectivePrice: Double,
    val marketValue: Double,
    val costBasis: Double,
    val unrealizedGainLoss: Double,
    val unrealizedGainPercent: Double,
    val dayChangeValue: Double,
    val holdingAccountName: String?,
    val hasHolding: Boolean
)

data class PortfolioSummary(
    val totalMarketValue: Double = 0.0,
    val totalCostBasis: Double = 0.0,
    val totalUnrealizedGainLoss: Double = 0.0,
    val totalUnrealizedGainPercent: Double = 0.0,
    val totalDayChangeValue: Double = 0.0,
    val totalDayChangePercent: Double = 0.0,
    val holdingCount: Int = 0,
    val positions: List<PositionValuation> = emptyList()
)

data class NetWorthSummary(
    val cashAndSavingsTotal: Double = 0.0,
    val portfolioValue: Double = 0.0,
    val unlinkedInvestmentVaultsTotal: Double = 0.0,
    val voucherTotal: Double = 0.0,
    val includeVouchers: Boolean = false,
    val totalAssets: Double = 0.0,
    val unsettledDeferredCards: Double = 0.0,
    val remainingLoanDebt: Double = 0.0,
    val outstandingBnpl: Double = 0.0,
    val totalLiabilities: Double = 0.0,
    val netWorth: Double = 0.0,
    val cashAllocationPercent: Double = 0.0,
    val equityAllocationPercent: Double = 0.0,
    val debtToAssetPercent: Double = 0.0,
    val realEstateTotal: Double = 0.0,
    val scpiTotal: Double = 0.0,
    val retirementTotal: Double = 0.0,
    val cryptoTotal: Double = 0.0,
    val totalHomeEquity: Double = 0.0,
    val includeHomeEquityInNetWorth: Boolean = true
)

data class HoldingAllocationInsight(
    val symbol: String,
    val displayName: String,
    val currency: String,
    val actualValue: Double,
    val actualPercent: Double,
    val targetPercent: Double?,
    val driftPercent: Double?,
    val recommendedDcaAmount: Double
)

data class PortfolioAllocationSummary(
    val totalAssignedTargetPercent: Double = 0.0,
    val exceedsHundredPercent: Boolean = false,
    val unallocatedTargetPercent: Double = 100.0,
    val recommendedSplitTotal: Double = 0.0,
    val items: List<HoldingAllocationInsight> = emptyList()
)

object PortfolioAnalyticsCalculator {

    fun computeWeightedPru(
        existingShares: Double,
        existingAveragePrice: Double,
        addedShares: Double,
        executionPrice: Double
    ): Pair<Double, Double> {
        val cleanOldShares = existingShares.coerceAtLeast(0.0)
        val cleanOldPru = existingAveragePrice.coerceAtLeast(0.0)
        val cleanAddedShares = addedShares.coerceAtLeast(0.0)
        val cleanPrice = executionPrice.coerceAtLeast(0.0)
        val totalShares = cleanOldShares + cleanAddedShares
        if (totalShares <= 0.0) return 0.0 to 0.0
        val newPru = ((cleanOldShares * cleanOldPru) + (cleanAddedShares * cleanPrice)) / totalShares
        return totalShares to newPru
    }

    fun computeAllocationAndDcaSplit(
        portfolioSummary: PortfolioSummary,
        deployableSurplus: Double
    ): PortfolioAllocationSummary {
        val totalValue = portfolioSummary.totalMarketValue.coerceAtLeast(0.0)
        val positions = portfolioSummary.positions
        val totalAssigned = positions.mapNotNull { it.stock.targetAllocationPercent }.sum()
        val exceeds = totalAssigned > 100.001
        val unallocated = (100.0 - totalAssigned).coerceAtLeast(0.0)

        val cleanSurplus = deployableSurplus.coerceAtLeast(0.0)
        val targetedPositions = positions.filter { (it.stock.targetAllocationPercent ?: 0.0) > 0.0 }
        val projectedTotal = totalValue + cleanSurplus

        val rawDeficits = targetedPositions.associate { pos ->
            val targetPct = pos.stock.targetAllocationPercent!!.coerceIn(0.0, 100.0)
            val targetValue = projectedTotal * (targetPct / 100.0)
            val deficit = (targetValue - pos.marketValue).coerceAtLeast(0.0)
            pos.stock.symbol to deficit
        }
        val totalDeficit = rawDeficits.values.sum()

        val splitBySymbol: Map<String, Double> = if (cleanSurplus <= 0.0 || targetedPositions.isEmpty()) {
            emptyMap()
        } else if (totalDeficit > 0.0) {
            rawDeficits.mapValues { (_, deficit) ->
                (cleanSurplus * (deficit / totalDeficit))
            }
        } else {
            val targetSum = targetedPositions.sumOf { it.stock.targetAllocationPercent ?: 0.0 }
            if (targetSum > 0.0) {
                targetedPositions.associate { pos ->
                    pos.stock.symbol to (cleanSurplus * ((pos.stock.targetAllocationPercent ?: 0.0) / targetSum))
                }
            } else {
                emptyMap()
            }
        }

        val items = positions.map { pos ->
            val actualPct = if (totalValue > 0.0 && pos.marketValue > 0.0) {
                (pos.marketValue / totalValue) * 100.0
            } else {
                0.0
            }
            val targetPct = pos.stock.targetAllocationPercent
            val driftPct = targetPct?.let { actualPct - it }
            HoldingAllocationInsight(
                symbol = pos.stock.symbol,
                displayName = pos.stock.displayName,
                currency = pos.stock.currency,
                actualValue = pos.marketValue,
                actualPercent = actualPct,
                targetPercent = targetPct,
                driftPercent = driftPct,
                recommendedDcaAmount = splitBySymbol[pos.stock.symbol] ?: 0.0
            )
        }

        return PortfolioAllocationSummary(
            totalAssignedTargetPercent = totalAssigned,
            exceedsHundredPercent = exceeds,
            unallocatedTargetPercent = unallocated,
            recommendedSplitTotal = splitBySymbol.values.sum(),
            items = items
        )
    }

    fun computePortfolio(
        trackedStocks: List<TrackedStockEntity>,
        accounts: List<AccountEntity>
    ): PortfolioSummary {
        val accountMap = accounts.filter { !it.isArchived }.associateBy { it.id }

        var totalMarketValue = 0.0
        var totalCostBasis = 0.0
        var totalDayChangeValue = 0.0
        var totalPreviousCloseBasis = 0.0
        var holdingCount = 0

        val positions = trackedStocks.map { stock ->
            val shares = stock.sharesOwned.coerceAtLeast(0.0)
            val pru = stock.averageBuyPrice.coerceAtLeast(0.0)
            val hasHolding = shares > 0.0
            val effectivePrice = if (stock.lastPrice > 0.0) stock.lastPrice else pru

            if (hasHolding) {
                holdingCount++
                val marketValue = shares * effectivePrice
                val costBasis = shares * pru
                val unrealizedGainLoss = marketValue - costBasis
                val unrealizedGainPercent = if (costBasis > 0.0) {
                    (unrealizedGainLoss / costBasis) * 100.0
                } else {
                    0.0
                }
                val dayChangeValue = if (stock.lastPrice > 0.0) shares * stock.changeAmount else 0.0
                val prevPrice = when {
                    stock.previousClose > 0.0 -> stock.previousClose
                    stock.lastPrice > 0.0 -> (stock.lastPrice - stock.changeAmount).coerceAtLeast(0.0)
                    else -> effectivePrice
                }

                totalMarketValue += marketValue
                totalCostBasis += costBasis
                totalDayChangeValue += dayChangeValue
                totalPreviousCloseBasis += shares * prevPrice

                PositionValuation(
                    stock = stock,
                    sharesOwned = shares,
                    averageBuyPrice = pru,
                    effectivePrice = effectivePrice,
                    marketValue = marketValue,
                    costBasis = costBasis,
                    unrealizedGainLoss = unrealizedGainLoss,
                    unrealizedGainPercent = unrealizedGainPercent,
                    dayChangeValue = dayChangeValue,
                    holdingAccountName = stock.holdingAccountId?.let { accountMap[it]?.name },
                    hasHolding = true
                )
            } else {
                PositionValuation(
                    stock = stock,
                    sharesOwned = 0.0,
                    averageBuyPrice = 0.0,
                    effectivePrice = effectivePrice,
                    marketValue = 0.0,
                    costBasis = 0.0,
                    unrealizedGainLoss = 0.0,
                    unrealizedGainPercent = 0.0,
                    dayChangeValue = 0.0,
                    holdingAccountName = stock.holdingAccountId?.let { accountMap[it]?.name },
                    hasHolding = false
                )
            }
        }

        val totalUnrealizedGainLoss = totalMarketValue - totalCostBasis
        val totalUnrealizedGainPercent = if (totalCostBasis > 0.0) {
            (totalUnrealizedGainLoss / totalCostBasis) * 100.0
        } else {
            0.0
        }
        val totalDayChangePercent = if (totalPreviousCloseBasis > 0.0) {
            (totalDayChangeValue / totalPreviousCloseBasis) * 100.0
        } else {
            0.0
        }

        return PortfolioSummary(
            totalMarketValue = totalMarketValue,
            totalCostBasis = totalCostBasis,
            totalUnrealizedGainLoss = totalUnrealizedGainLoss,
            totalUnrealizedGainPercent = totalUnrealizedGainPercent,
            totalDayChangeValue = totalDayChangeValue,
            totalDayChangePercent = totalDayChangePercent,
            holdingCount = holdingCount,
            positions = positions
        )
    }

    fun computeNetWorth(
        forecastSummary: CashFlowForecastSummary,
        portfolioSummary: PortfolioSummary,
        loanHubSummary: LoanHubSummary,
        installmentHubSummary: InstallmentHubSummary,
        accounts: List<AccountEntity>,
        includeVouchers: Boolean = false,
        realEstateTotal: Double = 0.0,
        scpiTotal: Double = 0.0,
        retirementTotal: Double = 0.0,
        cryptoTotal: Double = 0.0,
        includeHomeEquityInNetWorth: Boolean = true
    ): NetWorthSummary {
        val cashAndSavings = forecastSummary.checkingTotal + forecastSummary.savingsTotal
        // Avoid double-counting an INVESTMENT vault when tracked stock positions explicitly link into that vault.
        val linkedInvestmentAccountIds = portfolioSummary.positions
            .filter { it.hasHolding }
            .mapNotNull { it.stock.holdingAccountId }
            .toSet()
        val unlinkedInvestmentVaults = accounts
            .filter {
                !it.isArchived &&
                    it.type == "INVESTMENT" &&
                    it.id !in linkedInvestmentAccountIds &&
                    !WealthAssetBreakdownCalculator.isExtendedAssetClass(it)
            }
            .sumOf { it.balance }

        val voucherIncluded = if (includeVouchers) forecastSummary.voucherTotal else 0.0
        val equitiesAndVaultsTotal = portfolioSummary.totalMarketValue + unlinkedInvestmentVaults
        val extendedRealEstate = if (includeHomeEquityInNetWorth) realEstateTotal.coerceAtLeast(0.0) else 0.0
        val extendedNonRealEstate = scpiTotal.coerceAtLeast(0.0) +
            retirementTotal.coerceAtLeast(0.0) +
            cryptoTotal.coerceAtLeast(0.0)
        val totalAssets = cashAndSavings + equitiesAndVaultsTotal + voucherIncluded +
            extendedRealEstate + extendedNonRealEstate

        val unsettledDeferred = forecastSummary.totalUnsettledDeferred.coerceAtLeast(0.0)
        val remainingLoanDebt = loanHubSummary.totalRemainingDebt.coerceAtLeast(0.0)
        val outstandingBnpl = installmentHubSummary.totalOutstandingLiability.coerceAtLeast(0.0)
        val totalLiabilities = unsettledDeferred + remainingLoanDebt + outstandingBnpl

        val netWorth = totalAssets - totalLiabilities
        val linkedRealEstateDebt = accounts
            .filter { !it.isArchived && it.assetClass.equals("REAL_ESTATE", ignoreCase = true) && !it.linkedLoanId.isNullOrBlank() }
            .mapNotNull { it.linkedLoanId }
            .toSet()
            .sumOf { loanId ->
                val lm = loanHubSummary.loans.firstOrNull { it.loan.id == loanId }
                (lm?.loan?.remainingPrincipalOverride ?: lm?.remainingBalance ?: 0.0).coerceAtLeast(0.0)
            }
        val totalHomeEquity = (realEstateTotal - linkedRealEstateDebt)

        val positiveAssetBase = (
            cashAndSavings.coerceAtLeast(0.0) +
                equitiesAndVaultsTotal.coerceAtLeast(0.0) +
                voucherIncluded.coerceAtLeast(0.0) +
                extendedRealEstate +
                extendedNonRealEstate
            )
        val cashAllocationPercent = if (positiveAssetBase > 0.0) {
            ((cashAndSavings.coerceAtLeast(0.0) / positiveAssetBase) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }
        val equityAllocationPercent = if (positiveAssetBase > 0.0) {
            (((equitiesAndVaultsTotal + extendedNonRealEstate).coerceAtLeast(0.0) / positiveAssetBase) * 100.0)
                .coerceIn(0.0, 100.0)
        } else {
            0.0
        }
        val debtToAssetPercent = if (totalAssets > 0.0) {
            ((totalLiabilities / totalAssets) * 100.0).coerceAtLeast(0.0)
        } else {
            0.0
        }

        return NetWorthSummary(
            cashAndSavingsTotal = cashAndSavings,
            portfolioValue = portfolioSummary.totalMarketValue,
            unlinkedInvestmentVaultsTotal = unlinkedInvestmentVaults,
            voucherTotal = forecastSummary.voucherTotal,
            includeVouchers = includeVouchers,
            totalAssets = totalAssets,
            unsettledDeferredCards = unsettledDeferred,
            remainingLoanDebt = remainingLoanDebt,
            outstandingBnpl = outstandingBnpl,
            totalLiabilities = totalLiabilities,
            netWorth = netWorth,
            cashAllocationPercent = cashAllocationPercent,
            equityAllocationPercent = equityAllocationPercent,
            debtToAssetPercent = debtToAssetPercent,
            realEstateTotal = realEstateTotal,
            scpiTotal = scpiTotal,
            retirementTotal = retirementTotal,
            cryptoTotal = cryptoTotal,
            totalHomeEquity = totalHomeEquity,
            includeHomeEquityInNetWorth = includeHomeEquityInNetWorth
        )
    }
}
