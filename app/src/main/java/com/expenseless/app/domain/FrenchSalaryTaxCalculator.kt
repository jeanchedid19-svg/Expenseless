package com.expenseless.app.domain

import com.expenseless.app.data.SalaryProfileEntity
import kotlin.math.max
import kotlin.math.roundToLong

data class SalaryTaxSummary(
    val isDetailedMode: Boolean,
    val monthlyGross: Double = 0.0,
    val annualTotalGross: Double = 0.0,
    val socialContributionRatePercent: Double = 0.0,
    val monthlyNetBeforeTax: Double = 0.0,
    val monthlyNetImposable: Double = 0.0,
    val annualNetImposableBeforeAbattement: Double = 0.0,
    val standardAbattement10: Double = 0.0,
    val annualMileageAllowanceEur: Double = 0.0,
    val fraisReelsTotal: Double = 0.0,
    val fraisReelsAdvantageEur: Double = 0.0,
    val appliedDeduction: Double = 0.0,
    val taxableIncomeAfterPer: Double = 0.0,
    val grossIncomeTaxBeforeDecote: Double = 0.0,
    val decoteAmount: Double = 0.0,
    val totalTaxReductions: Double = 0.0,
    val totalTaxCredits: Double = 0.0,
    val annualIncomeTaxNet: Double = 0.0,
    val marginalTaxRatePercent: Int = 0,
    val effectiveTaxRatePercent: Double = 0.0,
    val appliedPasRatePercent: Double = 0.0,
    val monthlyPasWithheld: Double = 0.0,
    val annualPasWithheld: Double = 0.0,
    val estimatedSeptemberBalance: Double = 0.0,
    val monthlyNetAPayer: Double = 0.0
)

/**
 * Pure Kotlin French Gross-to-Net salary & progressive Income Tax (IR) calculator.
 * Zero `android.*` imports — 100% JVM-testable.
 *
 * Uses 2025/2026 French progressive income tax brackets, quotient familial half-part
 * ceiling (`1 791 €`), décote, 10% abattement (`495 €` – `14 171 €`) vs. frais réels,
 * PER deduction, non-refundable tax reductions, and refundable tax credits.
 */
object FrenchSalaryTaxCalculator {

    const val SOCIAL_RATE_CADRE = 25.0
    const val SOCIAL_RATE_NON_CADRE = 22.0
    const val SOCIAL_RATE_FONCTION_PUBLIQUE = 17.0

    const val ABATTEMENT_MIN = 495.0
    const val ABATTEMENT_MAX = 14_171.0
    const val HALF_PART_CEILING = 1_791.0

    const val DECOTE_SINGLE_THRESHOLD = 1_964.0
    const val DECOTE_SINGLE_BASE = 889.0
    const val DECOTE_COUPLE_THRESHOLD = 3_248.0
    const val DECOTE_COUPLE_BASE = 1_470.0
    const val DECOTE_FACTOR = 0.4525

    // Non-deductible CSG/CRDS ratio on 98.25% of gross salary
    private const val CSG_NON_DEDUCTIBLE_FACTOR = 0.9825 * 0.029

    fun defaultSocialRatePercent(status: String): Double = when (status.uppercase()) {
        SalaryProfileEntity.STATUS_NON_CADRE -> SOCIAL_RATE_NON_CADRE
        SalaryProfileEntity.STATUS_FONCTION_PUBLIQUE -> SOCIAL_RATE_FONCTION_PUBLIQUE
        else -> SOCIAL_RATE_CADRE
    }

    fun compute(
        profile: SalaryProfileEntity,
        annualMileageAllowanceEur: Double = 0.0
    ): SalaryTaxSummary {
        val safeMileage = max(0.0, annualMileageAllowanceEur)
        if (profile.mode != SalaryProfileEntity.MODE_DETAILED_FR_TAX) {
            return SalaryTaxSummary(
                isDetailedMode = false,
                annualMileageAllowanceEur = round2(safeMileage),
                monthlyNetAPayer = round2(max(0.0, profile.simpleNetMonthly))
            )
        }

        val months = profile.monthsPaidPerYear.coerceIn(12, 13)
        val annualGross = max(0.0, profile.annualGrossSalary)
        val annualBonus = max(0.0, profile.annualBonusGross)
        val annualTotalGross = annualGross + annualBonus
        val monthlyGross = annualGross / months.toDouble()

        val socialRatePct = (profile.customSocialRatePercent ?: defaultSocialRatePercent(profile.employmentStatus))
            .coerceIn(0.0, 60.0)
        val socialRate = socialRatePct / 100.0

        val monthlyNetBeforeTax = monthlyGross * (1.0 - socialRate)
        val computedMonthlyNetImposable = monthlyNetBeforeTax + (monthlyGross * CSG_NON_DEDUCTIBLE_FACTOR)
        val monthlyNetImposable = profile.manualNetImposableMonthlyOverride?.takeIf { it >= 0.0 }
            ?: computedMonthlyNetImposable

        val bonusNetImposable = annualBonus * (1.0 - socialRate) * 1.029
        val annualNetImposable = (monthlyNetImposable * months) + bonusNetImposable

        val standardAbattement10 = if (annualNetImposable > 0.0) {
            (annualNetImposable * 0.10).coerceIn(ABATTEMENT_MIN, minOf(ABATTEMENT_MAX, annualNetImposable))
        } else {
            0.0
        }

        val fraisReelsTotal = safeMileage + max(0.0, profile.manualFraisReelsAnnual)
        val fraisReelsAdvantage = fraisReelsTotal - standardAbattement10
        val appliedDeduction = if (profile.useFraisReels) fraisReelsTotal else standardAbattement10

        val perContribution = max(0.0, profile.perAnnualContribution)
        val taxableIncomeAfterPer = max(0.0, annualNetImposable - appliedDeduction - perContribution)

        val parts = profile.taxParts.coerceAtLeast(1.0)
        val baseParts = if (profile.isCoupleDeclaration) 2.0 else 1.0
        val effectiveParts = max(parts, if (profile.isCoupleDeclaration) 2.0 else 1.0)

        val rawTax = computeScaleTax(taxableIncomeAfterPer / effectiveParts) * effectiveParts
        val baseTax = computeScaleTax(taxableIncomeAfterPer / baseParts) * baseParts
        val extraHalfParts = max(0.0, effectiveParts - baseParts) / 0.5
        val maxQfAdvantage = extraHalfParts * HALF_PART_CEILING
        val grossTaxBeforeDecote = if (baseTax - rawTax > maxQfAdvantage) {
            max(0.0, baseTax - maxQfAdvantage)
        } else {
            max(0.0, rawTax)
        }

        val decote = computeDecote(grossTaxBeforeDecote, profile.isCoupleDeclaration)
        val taxAfterDecote = max(0.0, grossTaxBeforeDecote - decote)

        val totalReductions =
            max(0.0, profile.dons66Annual) * 0.66 +
                max(0.0, profile.dons75Annual) * 0.75 +
                max(0.0, profile.pinelAnnualReduction) +
                max(0.0, profile.otherTaxReductionAnnual)

        val totalCredits =
            max(0.0, profile.emploiDomicileAnnual) * 0.50 +
                max(0.0, profile.fraisGardeAnnual) * 0.50 +
                max(0.0, profile.otherTaxCreditAnnual)

        // Reductions cannot reduce tax below 0; refundable credits can produce a negative balance (refund)
        val annualIncomeTaxNet = max(0.0, taxAfterDecote - totalReductions) - totalCredits

        val effectiveTaxRatePct = if (annualNetImposable > 0.0) {
            (max(0.0, annualIncomeTaxNet) / annualNetImposable) * 100.0
        } else {
            0.0
        }

        val appliedPasRatePct = if (profile.useAutomaticPasEstimate) {
            effectiveTaxRatePct.coerceIn(0.0, 45.0)
        } else {
            profile.pasRatePercent.coerceIn(0.0, 45.0)
        }

        val monthlyPasWithheld = monthlyNetImposable * (appliedPasRatePct / 100.0)
        val annualPasWithheld = annualNetImposable * (appliedPasRatePct / 100.0)
        val septemberBalance = annualIncomeTaxNet - annualPasWithheld

        val monthlyNetAPayer = max(
            0.0,
            monthlyNetBeforeTax -
                monthlyPasWithheld -
                max(0.0, profile.monthlyMutuelleEmployee) -
                max(0.0, profile.monthlyTitresRestoEmployee) +
                max(0.0, profile.monthlyTransportReimbursed)
        )

        val tmi = marginalTaxRate(taxableIncomeAfterPer / effectiveParts)

        return SalaryTaxSummary(
            isDetailedMode = true,
            monthlyGross = round2(monthlyGross),
            annualTotalGross = round2(annualTotalGross),
            socialContributionRatePercent = round2(socialRatePct),
            monthlyNetBeforeTax = round2(monthlyNetBeforeTax),
            monthlyNetImposable = round2(monthlyNetImposable),
            annualNetImposableBeforeAbattement = round2(annualNetImposable),
            standardAbattement10 = round2(standardAbattement10),
            annualMileageAllowanceEur = round2(safeMileage),
            fraisReelsTotal = round2(fraisReelsTotal),
            fraisReelsAdvantageEur = round2(fraisReelsAdvantage),
            appliedDeduction = round2(appliedDeduction),
            taxableIncomeAfterPer = round2(taxableIncomeAfterPer),
            grossIncomeTaxBeforeDecote = round2(grossTaxBeforeDecote),
            decoteAmount = round2(decote),
            totalTaxReductions = round2(totalReductions),
            totalTaxCredits = round2(totalCredits),
            annualIncomeTaxNet = round2(annualIncomeTaxNet),
            marginalTaxRatePercent = tmi,
            effectiveTaxRatePercent = round2(effectiveTaxRatePct),
            appliedPasRatePercent = round2(appliedPasRatePct),
            monthlyPasWithheld = round2(monthlyPasWithheld),
            annualPasWithheld = round2(annualPasWithheld),
            estimatedSeptemberBalance = round2(septemberBalance),
            monthlyNetAPayer = round2(monthlyNetAPayer)
        )
    }

    internal fun computeScaleTax(incomePerPart: Double): Double {
        if (incomePerPart <= 11_497.0) return 0.0
        var tax = 0.0
        if (incomePerPart > 11_497.0) {
            tax += (minOf(incomePerPart, 29_315.0) - 11_497.0) * 0.11
        }
        if (incomePerPart > 29_315.0) {
            tax += (minOf(incomePerPart, 83_823.0) - 29_315.0) * 0.30
        }
        if (incomePerPart > 83_823.0) {
            tax += (minOf(incomePerPart, 180_294.0) - 83_823.0) * 0.41
        }
        if (incomePerPart > 180_294.0) {
            tax += (incomePerPart - 180_294.0) * 0.45
        }
        return tax
    }

    internal fun marginalTaxRate(incomePerPart: Double): Int = when {
        incomePerPart <= 11_497.0 -> 0
        incomePerPart <= 29_315.0 -> 11
        incomePerPart <= 83_823.0 -> 30
        incomePerPart <= 180_294.0 -> 41
        else -> 45
    }

    internal fun computeDecote(grossTax: Double, isCouple: Boolean): Double {
        if (grossTax <= 0.0) return 0.0
        return if (isCouple) {
            if (grossTax < DECOTE_COUPLE_THRESHOLD) {
                max(0.0, DECOTE_COUPLE_BASE - (grossTax * DECOTE_FACTOR))
            } else 0.0
        } else {
            if (grossTax < DECOTE_SINGLE_THRESHOLD) {
                max(0.0, DECOTE_SINGLE_BASE - (grossTax * DECOTE_FACTOR))
            } else 0.0
        }
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
