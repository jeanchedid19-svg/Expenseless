package com.expenseless.app.domain

import com.expenseless.app.data.MileageEntryEntity
import com.expenseless.app.data.TransactionEntity
import kotlin.math.round

data class NdfClaimSummary(
    val batchId: String,
    val expenseCount: Int,
    val mileageCount: Int,
    val totalTtcEur: Double,
    val totalVatEur: Double,
    val totalHtEur: Double,
    val totalMileageEur: Double,
    val grandTotalReimbursableEur: Double,
    val missingVatCount: Int
)

/**
 * Pure Kotlin builder for audit-ready French NDF expense claims (v3.2.0).
 */
object NdfClaimPackageBuilder {

    fun buildSummary(
        batchId: String,
        transactions: List<TransactionEntity>,
        mileageEntries: List<MileageEntryEntity>
    ): NdfClaimSummary {
        val ttc = round2(transactions.sumOf { it.amount })
        val vat = round2(transactions.sumOf { it.vatAmount ?: 0.0 })
        val ht = round2((ttc - vat).coerceAtLeast(0.0))
        val mileage = round2(mileageEntries.sumOf { it.calculatedAmountEur })
        val missingVat = transactions.count { it.vatAmount == null && it.amount > 0.0 }

        return NdfClaimSummary(
            batchId = batchId,
            expenseCount = transactions.size,
            mileageCount = mileageEntries.size,
            totalTtcEur = ttc,
            totalVatEur = vat,
            totalHtEur = ht,
            totalMileageEur = mileage,
            grandTotalReimbursableEur = round2(ttc + mileage),
            missingVatCount = missingVat
        )
    }

    private fun round2(v: Double): Double = round(v * 100.0) / 100.0
}
