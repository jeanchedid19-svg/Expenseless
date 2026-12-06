package com.expenseless.app.domain

import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.LoanEntity
import com.expenseless.app.data.RentalPropertyEntity
import com.expenseless.app.data.TransactionEntity
import java.time.LocalDate
import java.util.Locale

data class RentalPropertyAnalytics(
    val property: RentalPropertyEntity,
    val linkedIncomeSourceName: String?,
    val linkedLoanTitle: String?,
    val monthlyGrossRent: Double,
    val monthlyMortgage: Double,
    val monthlyCondoFees: Double,
    val monthlyAmortizedTax: Double,
    val monthlyAmortizedInsurance: Double,
    val repairsYtd: Double,
    val monthlyAmortizedRepairs: Double,
    val monthlyNetCashFlow: Double,
    val annualGrossRent: Double,
    val annualDeductibleExpenses: Double,
    val grossYieldPercent: Double,
    val netYieldPercent: Double,
    val repairTransactions: List<TransactionEntity>,
    val taxPrepSummary: String
)

data class RentalHubSummary(
    val properties: List<RentalPropertyAnalytics> = emptyList(),
    val activeCount: Int = 0,
    val totalMonthlyNetCashFlow: Double = 0.0,
    val totalAnnualGrossRent: Double = 0.0,
    val totalAnnualDeductibleExpenses: Double = 0.0,
    val averageNetYieldPercent: Double = 0.0
)

object RentalPropertyCalculator {

    fun computeSummary(
        properties: List<RentalPropertyEntity>,
        incomeSources: List<IncomeSourceEntity>,
        incomeEntries: List<IncomeEntryEntity>,
        loans: List<LoanEntity>,
        transactions: List<TransactionEntity>,
        currencySymbol: String = "€",
        today: LocalDate = LocalDate.now()
    ): RentalHubSummary {
        val sourceMap = incomeSources.associateBy { it.id }
        val loanMap = loans.associateBy { it.id }
        val yearStartEpoch = LocalDate.of(today.year, 1, 1).toEpochDay()
        val yearEndEpoch = LocalDate.of(today.year, 12, 31).toEpochDay()

        val analyticsList = properties.map { prop ->
            val incomeSource = prop.linkedIncomeSourceId?.let { sourceMap[it] }
            val loan = prop.linkedLoanId?.let { loanMap[it] }

            val ytdReceivedRentEntries = if (incomeSource != null) {
                incomeEntries.filter { entry ->
                    entry.sourceId == incomeSource.id &&
                        entry.status == "RECEIVED" &&
                        (entry.receivedDateEpochDay ?: entry.expectedDateEpochDay) in yearStartEpoch..yearEndEpoch
                }
            } else {
                emptyList()
            }

            val monthlyGrossRent = when {
                incomeSource != null && incomeSource.monthlyAmount > 0.0 -> incomeSource.monthlyAmount
                ytdReceivedRentEntries.isNotEmpty() -> {
                    ytdReceivedRentEntries.sumOf { it.actualAmount ?: it.expectedAmount } /
                        today.monthValue.coerceAtLeast(1)
                }
                else -> 0.0
            }

            val ytdReceivedSum = ytdReceivedRentEntries.sumOf { it.actualAmount ?: it.expectedAmount }
            val annualGrossRent = if (ytdReceivedSum > 0.0 && ytdReceivedRentEntries.size >= today.monthValue) {
                ytdReceivedSum
            } else {
                monthlyGrossRent * 12.0
            }

            val monthlyMortgage = if (loan != null && loan.status == "ACTIVE") {
                loan.monthlyInstallment.coerceAtLeast(0.0)
            } else {
                0.0
            }
            val monthlyCondo = prop.monthlyCondoFees.coerceAtLeast(0.0)
            val monthlyTax = prop.annualPropertyTax.coerceAtLeast(0.0) / 12.0
            val monthlyInsurance = prop.annualInsurance.coerceAtLeast(0.0) / 12.0

            val propertyTxs = transactions.filter { tx ->
                tx.propertyId == prop.id &&
                    tx.transactionStatus != "SCHEDULED" &&
                    tx.amount > 0.0
            }.sortedByDescending { it.dateEpochDay }

            val ytdRepairs = propertyTxs
                .filter { it.dateEpochDay in yearStartEpoch..yearEndEpoch }
                .sumOf { it.amount }
            val monthlyRepairs = ytdRepairs / 12.0

            val monthlyTotalOutflow = monthlyMortgage + monthlyCondo + monthlyTax + monthlyInsurance + monthlyRepairs
            val monthlyNetCashFlow = monthlyGrossRent - monthlyTotalOutflow

            val annualDeductible = (monthlyCondo * 12.0) +
                prop.annualPropertyTax.coerceAtLeast(0.0) +
                prop.annualInsurance.coerceAtLeast(0.0) +
                ytdRepairs

            val price = prop.purchasePrice.coerceAtLeast(0.0)
            val grossYield = if (price > 0.0) (annualGrossRent / price) * 100.0 else 0.0
            val netOperatingAnnual = annualGrossRent - annualDeductible
            val netYield = if (price > 0.0) (netOperatingAnnual / price) * 100.0 else 0.0

            fun fmt(v: Double): String = String.format(Locale.US, "%.2f %s", v, currencySymbol)
            val taxPrep = buildString {
                appendLine("${prop.name} (${today.year} Tax Prep)")
                appendLine("- Annual Gross Rent: ${fmt(annualGrossRent)}")
                appendLine("- Condo Fees (12m): ${fmt(monthlyCondo * 12.0)}")
                appendLine("- Property Tax (Taxe foncière): ${fmt(prop.annualPropertyTax)}")
                appendLine("- Landlord Insurance: ${fmt(prop.annualInsurance)}")
                appendLine("- Tagged Repairs YTD: ${fmt(ytdRepairs)}")
                appendLine("- Total Deductible Operating Costs: ${fmt(annualDeductible)}")
                append("- Net Operating Result (pre-loan/amortization): ${fmt(netOperatingAnnual)}")
            }

            RentalPropertyAnalytics(
                property = prop,
                linkedIncomeSourceName = incomeSource?.title,
                linkedLoanTitle = loan?.title,
                monthlyGrossRent = monthlyGrossRent,
                monthlyMortgage = monthlyMortgage,
                monthlyCondoFees = monthlyCondo,
                monthlyAmortizedTax = monthlyTax,
                monthlyAmortizedInsurance = monthlyInsurance,
                repairsYtd = ytdRepairs,
                monthlyAmortizedRepairs = monthlyRepairs,
                monthlyNetCashFlow = monthlyNetCashFlow,
                annualGrossRent = annualGrossRent,
                annualDeductibleExpenses = annualDeductible,
                grossYieldPercent = grossYield,
                netYieldPercent = netYield,
                repairTransactions = propertyTxs,
                taxPrepSummary = taxPrep
            )
        }

        val activeOnes = analyticsList.filter { it.property.isActive }
        val avgNetYield = activeOnes
            .filter { it.property.purchasePrice > 0.0 }
            .map { it.netYieldPercent }
            .average()
            .takeIf { !it.isNaN() } ?: 0.0

        return RentalHubSummary(
            properties = analyticsList,
            activeCount = activeOnes.size,
            totalMonthlyNetCashFlow = activeOnes.sumOf { it.monthlyNetCashFlow },
            totalAnnualGrossRent = activeOnes.sumOf { it.annualGrossRent },
            totalAnnualDeductibleExpenses = activeOnes.sumOf { it.annualDeductibleExpenses },
            averageNetYieldPercent = avgNetYield
        )
    }
}
