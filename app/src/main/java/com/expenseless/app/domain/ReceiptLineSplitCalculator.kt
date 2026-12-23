package com.expenseless.app.domain

import kotlin.math.max
import kotlin.math.roundToLong

enum class ReceiptSplitBucket {
    PERSONAL,
    NDF,
    SHARED_SPLIT
}

data class ReceiptSplitLine(
    val id: String,
    val label: String,
    val amount: Double,
    val bucket: ReceiptSplitBucket = ReceiptSplitBucket.PERSONAL,
    val categoryId: String? = null
)

data class ReceiptLineSplitSummary(
    val personalTotal: Double = 0.0,
    val ndfTotal: Double = 0.0,
    val sharedTotal: Double = 0.0,
    val assignedTotal: Double = 0.0,
    val unassignedRemainder: Double = 0.0
)

/**
 * Pure Kotlin calculator for itemized receipt line-splitting across Personal,
 * Business/NDF, and Shared Split buckets. Zero `android.*` imports.
 */
object ReceiptLineSplitCalculator {

    fun computeSummary(
        lines: List<ReceiptSplitLine>,
        receiptTotal: Double
    ): ReceiptLineSplitSummary {
        var personal = 0.0
        var ndf = 0.0
        var shared = 0.0
        lines.forEach { line ->
            val amt = max(0.0, line.amount)
            when (line.bucket) {
                ReceiptSplitBucket.PERSONAL -> personal += amt
                ReceiptSplitBucket.NDF -> ndf += amt
                ReceiptSplitBucket.SHARED_SPLIT -> shared += amt
            }
        }
        val assigned = personal + ndf + shared
        val remainder = max(0.0, receiptTotal) - assigned
        return ReceiptLineSplitSummary(
            personalTotal = round2(personal),
            ndfTotal = round2(ndf),
            sharedTotal = round2(shared),
            assignedTotal = round2(assigned),
            unassignedRemainder = round2(remainder)
        )
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
