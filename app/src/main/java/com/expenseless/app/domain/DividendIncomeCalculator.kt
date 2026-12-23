package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.DividendEntryEntity
import com.expenseless.app.data.TrackedStockEntity
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

data class DividendTaxBreakdown(
    val grossAmount: Double,
    val taxAmount: Double,
    val netAmount: Double,
    val effectiveRatePercent: Double
)

data class MonthlyDividendBucket(
    val month: Int, // 1..12
    val label: String,
    val receivedNet: Double,
    val expectedNet: Double,
    val grossTotal: Double,
    val taxTotal: Double,
    val peaNet: Double,
    val ctoNet: Double,
    val scpiNet: Double,
    val entryCount: Int
)

data class PeaVsCtoDividendComparison(
    val peaGrossEur: Double = 0.0,
    val peaTaxEur: Double = 0.0,
    val peaNetEur: Double = 0.0,
    val ctoGrossEur: Double = 0.0,
    val ctoTaxEur: Double = 0.0,
    val ctoNetEur: Double = 0.0,
    val otherGrossEur: Double = 0.0,
    val otherNetEur: Double = 0.0,
    val taxSavedByPeaVsCtoEur: Double = 0.0
)

data class HoldingDividendStat(
    val symbol: String,
    val displayName: String,
    val wrapperType: String,
    val annualGrossEur: Double,
    val annualNetEur: Double,
    val costBasisEur: Double,
    val marketValueEur: Double,
    val yieldOnCostPercent: Double,
    val marketYieldPercent: Double,
    val paymentCount: Int,
    val nextExpectedPayDate: LocalDate?
)

data class DividendCalendarSummary(
    val year: Int,
    val monthlyBuckets: List<MonthlyDividendBucket> = emptyList(),
    val totalAnnualGross: Double = 0.0,
    val totalAnnualTax: Double = 0.0,
    val totalAnnualNet: Double = 0.0,
    val ytdReceivedNet: Double = 0.0,
    val upcomingExpectedNet: Double = 0.0,
    val monthlyAverageNet: Double = 0.0,
    val peaVsCtoBreakdown: PeaVsCtoDividendComparison = PeaVsCtoDividendComparison(),
    val perHoldingStats: List<HoldingDividendStat> = emptyList(),
    val upcomingExpected: List<DividendEntryEntity> = emptyList()
)

/**
 * Pure Kotlin dividend calendar & French wrapper tax engine (PEA 17.2% vs CTO 30% PFU).
 * Zero `android.*` imports.
 */
object DividendIncomeCalculator {

    const val PEA_TAX_RATE = 0.172
    const val CTO_PFU_RATE = 0.30
    const val ASSURANCE_VIE_DEFAULT_RATE = 0.172
    const val SCPI_DEFAULT_TAX_RATE = 0.30

    fun defaultTaxRateForWrapper(wrapperType: String): Double {
        return when (wrapperType.uppercase(Locale.ROOT)) {
            "PEA" -> PEA_TAX_RATE
            "ASSURANCE_VIE" -> ASSURANCE_VIE_DEFAULT_RATE
            "SCPI" -> SCPI_DEFAULT_TAX_RATE
            "CTO" -> CTO_PFU_RATE
            else -> CTO_PFU_RATE
        }
    }

    fun computeNetDividend(
        grossAmount: Double,
        wrapperType: String,
        manualTaxOverride: Double? = null
    ): DividendTaxBreakdown {
        val cleanGross = grossAmount.coerceAtLeast(0.0)
        val tax = (manualTaxOverride ?: (cleanGross * defaultTaxRateForWrapper(wrapperType)))
            .coerceIn(0.0, cleanGross)
        val net = (cleanGross - tax).coerceAtLeast(0.0)
        val ratePct = if (cleanGross > 0.0) (tax / cleanGross) * 100.0 else 0.0
        return DividendTaxBreakdown(
            grossAmount = cleanGross,
            taxAmount = tax,
            netAmount = net,
            effectiveRatePercent = ratePct
        )
    }

    fun buildCalendarSummary(
        year: Int,
        entries: List<DividendEntryEntity>,
        trackedStocks: List<TrackedStockEntity> = emptyList(),
        portfolioSummary: PortfolioSummary = PortfolioSummary(),
        accounts: List<AccountEntity> = emptyList(),
        fxRatesToBase: Map<String, Double> = emptyMap(),
        today: LocalDate = LocalDate.now()
    ): DividendCalendarSummary {
        val yearEntries = entries.filter { LocalDate.ofEpochDay(it.payDateEpochDay).year == year }

        val stockMap = trackedStocks.associateBy { it.symbol.uppercase(Locale.ROOT) }
        val positionMap = portfolioSummary.positions.associateBy { it.stock.symbol.uppercase(Locale.ROOT) }
        val accountMap = accounts.associateBy { it.id }

        fun toBaseEur(amount: Double, entry: DividendEntryEntity): Double {
            val cur = entry.currency.uppercase(Locale.ROOT)
            if (cur == "EUR") return amount
            val rate = entry.fxRateToBase.takeIf { it > 0.0 && it.isFinite() && it != 1.0 }
                ?: fxRatesToBase["${cur}_EUR"]
                ?: fxRatesToBase[cur]
                ?: entry.fxRateToBase.takeIf { it > 0.0 && it.isFinite() }
                ?: 1.0
            return amount * rate
        }

        val receivedByMonth = DoubleArray(12)
        val expectedByMonth = DoubleArray(12)
        val grossByMonth = DoubleArray(12)
        val taxByMonth = DoubleArray(12)
        val peaNetByMonth = DoubleArray(12)
        val ctoNetByMonth = DoubleArray(12)
        val scpiNetByMonth = DoubleArray(12)
        val countByMonth = IntArray(12)

        var peaGross = 0.0
        var peaTax = 0.0
        var peaNet = 0.0
        var ctoGross = 0.0
        var ctoTax = 0.0
        var ctoNet = 0.0
        var otherGross = 0.0
        var otherNet = 0.0
        var totalGross = 0.0
        var totalTax = 0.0
        var totalNet = 0.0
        var ytdReceived = 0.0
        var upcomingExpectedNet = 0.0

        val entriesBySymbol = LinkedHashMap<String, MutableList<DividendEntryEntity>>()

        for (entry in yearEntries) {
            val payDate = LocalDate.ofEpochDay(entry.payDateEpochDay)
            val mIdx = (payDate.monthValue - 1).coerceIn(0, 11)
            val grossEur = toBaseEur(entry.grossAmount.coerceAtLeast(0.0), entry)
            val taxEur = toBaseEur(entry.withholdingTaxAmount.coerceAtLeast(0.0), entry)
            val netEur = toBaseEur(entry.netAmount.coerceAtLeast(0.0), entry)
            val wrapper = entry.wrapperType.uppercase(Locale.ROOT)
            val isReceived = entry.status.equals("RECEIVED", ignoreCase = true)

            grossByMonth[mIdx] += grossEur
            taxByMonth[mIdx] += taxEur
            countByMonth[mIdx]++
            if (isReceived) {
                receivedByMonth[mIdx] += netEur
                if (!payDate.isAfter(today)) {
                    ytdReceived += netEur
                }
            } else {
                expectedByMonth[mIdx] += netEur
                upcomingExpectedNet += netEur
            }

            when (wrapper) {
                "PEA" -> {
                    peaNetByMonth[mIdx] += netEur
                    peaGross += grossEur
                    peaTax += taxEur
                    peaNet += netEur
                }
                "CTO" -> {
                    ctoNetByMonth[mIdx] += netEur
                    ctoGross += grossEur
                    ctoTax += taxEur
                    ctoNet += netEur
                }
                "SCPI" -> {
                    scpiNetByMonth[mIdx] += netEur
                    otherGross += grossEur
                    otherNet += netEur
                }
                else -> {
                    otherGross += grossEur
                    otherNet += netEur
                }
            }

            totalGross += grossEur
            totalTax += taxEur
            totalNet += netEur

            val sym = entry.symbol.uppercase(Locale.ROOT)
            entriesBySymbol.getOrPut(sym) { mutableListOf() }.add(entry)
        }

        val monthlyBuckets = (1..12).map { monthNum ->
            val idx = monthNum - 1
            MonthlyDividendBucket(
                month = monthNum,
                label = Month.of(monthNum).getDisplayName(TextStyle.SHORT, Locale.ENGLISH).take(3),
                receivedNet = receivedByMonth[idx],
                expectedNet = expectedByMonth[idx],
                grossTotal = grossByMonth[idx],
                taxTotal = taxByMonth[idx],
                peaNet = peaNetByMonth[idx],
                ctoNet = ctoNetByMonth[idx],
                scpiNet = scpiNetByMonth[idx],
                entryCount = countByMonth[idx]
            )
        }

        val hypotheticalCtoTaxOnPea = peaGross * CTO_PFU_RATE
        val actualOrPeaBaselineTax = if (peaTax > 0.0) peaTax else peaGross * PEA_TAX_RATE
        val taxSavedByPea = (hypotheticalCtoTaxOnPea - actualOrPeaBaselineTax).coerceAtLeast(0.0)

        val perHoldingStats = entriesBySymbol.map { (sym, symEntries) ->
            val symGross = symEntries.sumOf { toBaseEur(it.grossAmount.coerceAtLeast(0.0), it) }
            val symNet = symEntries.sumOf { toBaseEur(it.netAmount.coerceAtLeast(0.0), it) }
            val pos = positionMap[sym]
            val stock = stockMap[sym]
            val wrapper = symEntries.firstOrNull()?.wrapperType?.uppercase(Locale.ROOT)
                ?: stock?.holdingAccountId?.let { accountMap[it]?.assetClass }
                ?: "CTO"

            val costBasisEur = pos?.costBasis ?: 0.0
            val marketValueEur = pos?.marketValue ?: 0.0
            val yoc = if (costBasisEur > 0.0) (symGross / costBasisEur) * 100.0 else 0.0
            val mktYield = if (marketValueEur > 0.0) (symGross / marketValueEur) * 100.0 else 0.0
            val nextExpected = symEntries
                .filter { !it.status.equals("RECEIVED", ignoreCase = true) }
                .map { LocalDate.ofEpochDay(it.payDateEpochDay) }
                .filter { !it.isBefore(today) }
                .minOrNull()

            HoldingDividendStat(
                symbol = sym,
                displayName = stock?.displayName ?: sym,
                wrapperType = wrapper,
                annualGrossEur = symGross,
                annualNetEur = symNet,
                costBasisEur = costBasisEur,
                marketValueEur = marketValueEur,
                yieldOnCostPercent = yoc,
                marketYieldPercent = mktYield,
                paymentCount = symEntries.size,
                nextExpectedPayDate = nextExpected
            )
        }.sortedByDescending { it.annualNetEur }

        val upcomingExpected = yearEntries
            .filter { !it.status.equals("RECEIVED", ignoreCase = true) }
            .sortedBy { it.payDateEpochDay }

        return DividendCalendarSummary(
            year = year,
            monthlyBuckets = monthlyBuckets,
            totalAnnualGross = totalGross,
            totalAnnualTax = totalTax,
            totalAnnualNet = totalNet,
            ytdReceivedNet = ytdReceived,
            upcomingExpectedNet = upcomingExpectedNet,
            monthlyAverageNet = totalNet / 12.0,
            peaVsCtoBreakdown = PeaVsCtoDividendComparison(
                peaGrossEur = peaGross,
                peaTaxEur = peaTax,
                peaNetEur = peaNet,
                ctoGrossEur = ctoGross,
                ctoTaxEur = ctoTax,
                ctoNetEur = ctoNet,
                otherGrossEur = otherGross,
                otherNetEur = otherNet,
                taxSavedByPeaVsCtoEur = taxSavedByPea
            ),
            perHoldingStats = perHoldingStats,
            upcomingExpected = upcomingExpected
        )
    }
}
