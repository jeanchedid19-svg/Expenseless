package com.expenseless.app.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class WealthProjectionInput(
    val initialSavingsBalance: Double,
    val savingsLegalCapTotal: Double,
    val savingsAnnualYieldPercent: Double,
    val initialEquityAndCashBalance: Double,
    val monthlyContribution: Double,
    val expectedEquityCagrPercent: Double,
    val annualInflationPercent: Double = 0.0,
    val horizonYears: Int = 10
)

data class WealthProjectionPoint(
    val year: Int,
    val nominalNetWorth: Double,
    val realNetWorth: Double,
    val totalPrincipal: Double,
    val compoundedGrowth: Double,
    val savingsBalance: Double,
    val equityBalance: Double
)

data class WealthProjectionResult(
    val horizonYears: Int,
    val points: List<WealthProjectionPoint>,
    val finalNominalNetWorth: Double,
    val finalRealNetWorth: Double,
    val finalPrincipal: Double,
    val finalCompoundedGrowth: Double,
    val overflowYear: Int?
)

object WealthProjector {

    fun simulate(input: WealthProjectionInput): WealthProjectionResult {
        val safeHorizon = input.horizonYears.coerceIn(1, 40)
        val safeMonthly = input.monthlyContribution.coerceAtLeast(0.0)
        val safeSavingsApy = input.savingsAnnualYieldPercent.coerceIn(0.0, 25.0)
        val safeEquityCagr = input.expectedEquityCagrPercent.coerceIn(-10.0, 30.0)
        val safeInflation = input.annualInflationPercent.coerceIn(0.0, 15.0)
        val cap = input.savingsLegalCapTotal.coerceAtLeast(0.0)

        var savings = input.initialSavingsBalance.coerceAtLeast(0.0)
        var equity = input.initialEquityAndCashBalance
        val startingTotal = savings + equity

        val monthlySavingsRate = safeSavingsApy / 100.0 / 12.0
        val monthlyEquityRate = (1.0 + safeEquityCagr / 100.0).pow(1.0 / 12.0) - 1.0
        val annualInflationFactor = 1.0 + safeInflation / 100.0

        val points = mutableListOf(
            WealthProjectionPoint(
                year = 0,
                nominalNetWorth = startingTotal,
                realNetWorth = startingTotal,
                totalPrincipal = startingTotal,
                compoundedGrowth = 0.0,
                savingsBalance = savings,
                equityBalance = equity
            )
        )

        var overflowYear: Int? = if (cap > 0.0 && savings >= cap && safeMonthly > 0.0) 0 else null
        var cumulativeContributions = 0.0

        val totalMonths = safeHorizon * 12
        for (month in 1..totalMonths) {
            // Regulated savings earn interest each month; new deposits spill over into equities once cap is reached
            val savingsInterest = savings * monthlySavingsRate
            val contributionToSavings = if (cap > 0.0) {
                min(safeMonthly, max(0.0, cap - savings))
            } else {
                0.0
            }
            val overflowToEquity = safeMonthly - contributionToSavings
            if (overflowToEquity > 0.0 && overflowYear == null) {
                overflowYear = ((month - 1) / 12) + 1
            }

            savings += savingsInterest + contributionToSavings
            equity = equity * (1.0 + monthlyEquityRate) + overflowToEquity
            cumulativeContributions += safeMonthly

            if (month % 12 == 0) {
                val year = month / 12
                val nominal = savings + equity
                val real = if (safeInflation > 0.0) {
                    nominal / annualInflationFactor.pow(year.toDouble())
                } else {
                    nominal
                }
                val principal = startingTotal + cumulativeContributions
                val growth = nominal - principal
                points += WealthProjectionPoint(
                    year = year,
                    nominalNetWorth = nominal,
                    realNetWorth = real,
                    totalPrincipal = principal,
                    compoundedGrowth = growth,
                    savingsBalance = savings,
                    equityBalance = equity
                )
            }
        }

        val last = points.last()
        return WealthProjectionResult(
            horizonYears = safeHorizon,
            points = points,
            finalNominalNetWorth = last.nominalNetWorth,
            finalRealNetWorth = last.realNetWorth,
            finalPrincipal = last.totalPrincipal,
            finalCompoundedGrowth = last.compoundedGrowth,
            overflowYear = overflowYear
        )
    }
}
