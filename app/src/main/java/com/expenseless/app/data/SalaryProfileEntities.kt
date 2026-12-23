package com.expenseless.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Singleton user salary & French income tax configuration (`id = 1`).
 *
 * Supports two modes:
 * - `"SIMPLE_NET"`: Manual monthly net salary or estimate synced to Cash Flow.
 * - `"DETAILED_FR_TAX"`: Annual gross, employment status, 12/13 months, bonus,
 *   payslip deductions/perks, PAS withholding, quotient familial, défiscalisation,
 *   and frais réels vs. 10% abattement comparison.
 *
 * Raw uploaded payslips and tax notices are processed strictly on-device and never
 * stored inside SQLite or backups.
 */
@Entity(tableName = "salary_profiles")
data class SalaryProfileEntity(
    @PrimaryKey val id: Int = 1,
    val mode: String = MODE_SIMPLE_NET,
    val simpleNetMonthly: Double = 0.0,
    val simplePayDayOfMonth: Int = 28,
    val annualGrossSalary: Double = 0.0,
    val employmentStatus: String = STATUS_CADRE,
    val monthsPaidPerYear: Int = 12,
    val annualBonusGross: Double = 0.0,
    val customSocialRatePercent: Double? = null,
    val monthlyMutuelleEmployee: Double = 0.0,
    val monthlyTitresRestoEmployee: Double = 0.0,
    val monthlyTransportReimbursed: Double = 0.0,
    val pasRatePercent: Double = 0.0,
    val useAutomaticPasEstimate: Boolean = true,
    val taxParts: Double = 1.0,
    val isCoupleDeclaration: Boolean = false,
    val useFraisReels: Boolean = false,
    val manualFraisReelsAnnual: Double = 0.0,
    val perAnnualContribution: Double = 0.0,
    val dons66Annual: Double = 0.0,
    val dons75Annual: Double = 0.0,
    val emploiDomicileAnnual: Double = 0.0,
    val fraisGardeAnnual: Double = 0.0,
    val pinelAnnualReduction: Double = 0.0,
    val otherTaxReductionAnnual: Double = 0.0,
    val otherTaxCreditAnnual: Double = 0.0,
    val manualNetImposableMonthlyOverride: Double? = null,
    val importedPayslipCount: Int = 0,
    val importedTaxNoticeYear: Int? = null,
    val lastDocumentImportEpochMs: Long? = null,
    val linkedIncomeSourceId: String? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val MODE_SIMPLE_NET = "SIMPLE_NET"
        const val MODE_DETAILED_FR_TAX = "DETAILED_FR_TAX"

        const val STATUS_CADRE = "CADRE"
        const val STATUS_NON_CADRE = "NON_CADRE"
        const val STATUS_FONCTION_PUBLIQUE = "FONCTION_PUBLIQUE"
    }
}
