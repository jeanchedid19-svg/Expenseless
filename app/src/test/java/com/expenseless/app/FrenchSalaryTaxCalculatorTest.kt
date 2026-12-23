package com.expenseless.app

import com.expenseless.app.data.SalaryProfileEntity
import com.expenseless.app.domain.FrenchSalaryTaxCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrenchSalaryTaxCalculatorTest {

    @Test
    fun simpleNetMode_returnsManualNetAndZeroTax() {
        val profile = SalaryProfileEntity(
            mode = SalaryProfileEntity.MODE_SIMPLE_NET,
            simpleNetMonthly = 2850.0,
            annualGrossSalary = 60_000.0
        )
        val summary = FrenchSalaryTaxCalculator.compute(profile, annualMileageAllowanceEur = 1200.0)
        assertFalse(summary.isDetailedMode)
        assertEquals(2850.0, summary.monthlyNetAPayer, 0.01)
        assertEquals(0.0, summary.annualIncomeTaxNet, 0.01)
        assertEquals(1200.0, summary.annualMileageAllowanceEur, 0.01)
    }

    @Test
    fun detailedMode_cadreVsNonCadreVsPublicRates() {
        val cadre = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 48_000.0,
                employmentStatus = SalaryProfileEntity.STATUS_CADRE
            )
        )
        val nonCadre = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 48_000.0,
                employmentStatus = SalaryProfileEntity.STATUS_NON_CADRE
            )
        )
        val fp = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 48_000.0,
                employmentStatus = SalaryProfileEntity.STATUS_FONCTION_PUBLIQUE
            )
        )
        assertTrue(cadre.monthlyNetBeforeTax < nonCadre.monthlyNetBeforeTax)
        assertTrue(nonCadre.monthlyNetBeforeTax < fp.monthlyNetBeforeTax)
        assertEquals(4000.0, cadre.monthlyGross, 0.01)
        assertEquals(3000.0, cadre.monthlyNetBeforeTax, 0.01)
    }

    @Test
    fun thirteenMonths_dividesAnnualGrossByThirteen() {
        val profile = SalaryProfileEntity(
            mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
            annualGrossSalary = 52_000.0,
            monthsPaidPerYear = 13
        )
        val summary = FrenchSalaryTaxCalculator.compute(profile)
        assertEquals(4000.0, summary.monthlyGross, 0.01)
    }

    @Test
    fun perksAndDeductions_adjustMonthlyNetAPayer() {
        val base = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 48_000.0,
                useAutomaticPasEstimate = false,
                pasRatePercent = 10.0
            )
        )
        val adjusted = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 48_000.0,
                useAutomaticPasEstimate = false,
                pasRatePercent = 10.0,
                monthlyMutuelleEmployee = 45.0,
                monthlyTitresRestoEmployee = 80.0,
                monthlyTransportReimbursed = 43.20
            )
        )
        val expectedDelta = -45.0 - 80.0 + 43.20
        assertEquals(expectedDelta, adjusted.monthlyNetAPayer - base.monthlyNetAPayer, 0.02)
    }

    @Test
    fun progressiveBracketsAndTmi_behaveAccurately() {
        assertEquals(0.0, FrenchSalaryTaxCalculator.computeScaleTax(10_000.0), 0.01)
        assertEquals(0, FrenchSalaryTaxCalculator.marginalTaxRate(10_000.0))
        assertEquals(11, FrenchSalaryTaxCalculator.marginalTaxRate(25_000.0))
        assertEquals(30, FrenchSalaryTaxCalculator.marginalTaxRate(50_000.0))
        assertEquals(41, FrenchSalaryTaxCalculator.marginalTaxRate(100_000.0))
        assertEquals(45, FrenchSalaryTaxCalculator.marginalTaxRate(250_000.0))

        // At 29_315 €, tax = (29_315 - 11_497) * 0.11 = 1_959.98
        assertEquals(1_959.98, FrenchSalaryTaxCalculator.computeScaleTax(29_315.0), 0.05)
    }

    @Test
    fun fraisReelsVsAbattementAndPer_reduceTax() {
        val standard = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 60_000.0,
                useFraisReels = false
            ),
            annualMileageAllowanceEur = 6_000.0
        )
        val fraisReels = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 60_000.0,
                useFraisReels = true,
                manualFraisReelsAnnual = 1_000.0
            ),
            annualMileageAllowanceEur = 6_000.0
        )
        assertTrue(fraisReels.fraisReelsAdvantageEur > 0.0)
        assertTrue(fraisReels.annualIncomeTaxNet < standard.annualIncomeTaxNet)

        val withPer = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 60_000.0,
                perAnnualContribution = 4_000.0
            )
        )
        assertTrue(withPer.annualIncomeTaxNet < standard.annualIncomeTaxNet)
    }

    @Test
    fun reductionsFloorAtZero_whileCreditsCanCreateRefund() {
        val summary = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 25_000.0,
                dons75Annual = 5_000.0,
                emploiDomicileAnnual = 2_000.0, // 1 000 € refundable credit
                useAutomaticPasEstimate = false,
                pasRatePercent = 0.0
            )
        )
        // Tax after reductions floored at 0, minus 1 000 € credit => -1 000 € refund
        assertEquals(-1_000.0, summary.annualIncomeTaxNet, 0.01)
        assertEquals(-1_000.0, summary.estimatedSeptemberBalance, 0.01)
    }

    @Test
    fun decoteAndQuotientFamilialCeiling_applyCorrectly() {
        val decoteSingle = FrenchSalaryTaxCalculator.computeDecote(1_000.0, isCouple = false)
        assertEquals(889.0 - 452.5, decoteSingle, 0.01)
        assertEquals(0.0, FrenchSalaryTaxCalculator.computeDecote(2_500.0, isCouple = false), 0.01)

        val single = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 150_000.0,
                taxParts = 1.0,
                isCoupleDeclaration = false
            )
        )
        val singleWithChild = FrenchSalaryTaxCalculator.compute(
            SalaryProfileEntity(
                mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                annualGrossSalary = 150_000.0,
                taxParts = 1.5,
                isCoupleDeclaration = false
            )
        )
        // Half-part advantage must be capped at 1 791 €
        val saved = single.grossIncomeTaxBeforeDecote - singleWithChild.grossIncomeTaxBeforeDecote
        assertEquals(FrenchSalaryTaxCalculator.HALF_PART_CEILING, saved, 0.05)
    }
}
