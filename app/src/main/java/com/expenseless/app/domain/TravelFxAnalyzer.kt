package com.expenseless.app.domain

import kotlin.math.round

data class FxConversionResult(
    val originalAmount: Double,
    val originalCurrency: String,
    val rateToBase: Double,
    val baseBeforeFeeEur: Double,
    val feePercentApplied: Double,
    val feeEur: Double,
    val totalSettledEur: Double
)

data class FxCardComparison(
    val amexNetCostEur: Double,
    val revolutNetCostEur: Double,
    val recommendedCard: String,
    val savingsEur: Double
)

/**
 * Pure Kotlin multi-currency FX conversion & card-fee counterfactual analyzer (v3.2.0).
 */
object TravelFxAnalyzer {

    fun convert(
        originalAmount: Double,
        originalCurrency: String,
        rateToBase: Double,
        feePercent: Double = 0.0
    ): FxConversionResult {
        val base = round2(originalAmount * rateToBase)
        val fee = round2(base * (feePercent.coerceAtLeast(0.0) / 100.0))
        return FxConversionResult(
            originalAmount = round2(originalAmount),
            originalCurrency = originalCurrency.uppercase(),
            rateToBase = rateToBase,
            baseBeforeFeeEur = base,
            feePercentApplied = feePercent,
            feeEur = fee,
            totalSettledEur = round2(base + fee)
        )
    }

    fun compareCards(
        baseAmountEur: Double,
        isWeekend: Boolean,
        amexFxFeePercent: Double = 2.8,
        amexRewardsRatePercent: Double = 0.5,
        revolutWeekdayFeePercent: Double = 0.0,
        revolutWeekendFeePercent: Double = 1.0
    ): FxCardComparison {
        val amexNet = round2(baseAmountEur * (1.0 + (amexFxFeePercent - amexRewardsRatePercent) / 100.0))
        val revFee = if (isWeekend) revolutWeekendFeePercent else revolutWeekdayFeePercent
        val revolutNet = round2(baseAmountEur * (1.0 + revFee / 100.0))
        val recommended = if (revolutNet <= amexNet) "Revolut" else "AMEX"
        val savings = round2(kotlin.math.abs(amexNet - revolutNet))
        return FxCardComparison(
            amexNetCostEur = amexNet,
            revolutNetCostEur = revolutNet,
            recommendedCard = recommended,
            savingsEur = savings
        )
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
}
