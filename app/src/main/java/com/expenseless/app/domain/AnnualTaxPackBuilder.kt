package com.expenseless.app.domain

import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.MileageEntryEntity
import com.expenseless.app.data.TransactionEntity
import java.time.LocalDate

/**
 * Pure Kotlin builder aggregating a full calendar year's tax & financial summary.
 * Zero `android.*` imports.
 */
object AnnualTaxPackBuilder {

    data class AnnualSummary(
        val year: Int,
        val totalIncome: Double,
        val totalSpend: Double,
        val netSavings: Double,
        val savingsRatePercent: Double,
        val ndfTotal: Double,
        val ndfCount: Int,
        val mileageKm: Double,
        val mileageAmountEur: Double,
        val transactionCount: Int,
        val topCategories: List<Pair<String, Double>>
    )

    fun build(
        year: Int,
        transactions: List<TransactionEntity>,
        incomeEntries: List<IncomeEntryEntity>,
        mileageEntries: List<MileageEntryEntity>,
        categoryNamesById: Map<String, String> = emptyMap()
    ): AnnualSummary {
        val start = LocalDate.of(year, 1, 1).toEpochDay()
        val end = LocalDate.of(year, 12, 31).toEpochDay()

        val yearTxs = transactions.filter { it.dateEpochDay in start..end }
        val spendTxs = yearTxs.filter { it.amount > 0 }
        val totalSpend = spendTxs.sumOf { it.amount }
        val refunds = yearTxs.filter { it.amount < 0 }.sumOf { -it.amount }

        val yearIncomes = incomeEntries.filter { it.expectedDateEpochDay in start..end }
        val totalIncome = yearIncomes.sumOf { it.actualAmount ?: it.expectedAmount } + refunds

        val ndfTxs = spendTxs.filter { it.isNdf || it.ndfStatus != "NONE" }
        val yearMileage = mileageEntries.filter { it.fiscalYear == year }

        val netSavings = totalIncome - totalSpend
        val savingsRate = if (totalIncome > 0.0) (netSavings / totalIncome) * 100.0 else 0.0

        val topCategories = spendTxs
            .groupBy { categoryNamesById[it.categoryId] ?: "Uncategorized" }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        return AnnualSummary(
            year = year,
            totalIncome = totalIncome,
            totalSpend = totalSpend,
            netSavings = netSavings,
            savingsRatePercent = savingsRate,
            ndfTotal = ndfTxs.sumOf { it.amount },
            ndfCount = ndfTxs.size,
            mileageKm = yearMileage.sumOf { it.totalDistanceKm },
            mileageAmountEur = yearMileage.sumOf { it.calculatedAmountEur },
            transactionCount = yearTxs.size,
            topCategories = topCategories
        )
    }
}
