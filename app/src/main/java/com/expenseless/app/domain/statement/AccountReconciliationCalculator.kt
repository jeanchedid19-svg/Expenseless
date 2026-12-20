package com.expenseless.app.domain.statement

import com.expenseless.app.data.TransactionEntity
import kotlin.math.abs

/**
 * Pure Kotlin calculator for account balance reconciliation.
 */
object AccountReconciliationCalculator {

    data class ReconciliationSummary(
        val statementClosingBalance: Double,
        val trackedBalance: Double,
        val clearedNetDelta: Double,
        val pendingUnclearedTotal: Double,
        val remainingDiscrepancy: Double,
        val isBalanced: Boolean
    )

    fun calculate(
        trackedBalance: Double,
        statementClosingBalance: Double,
        unreconciledTransactions: List<TransactionEntity>,
        selectedClearedIds: Set<String>
    ): ReconciliationSummary {
        var clearedNetDelta = 0.0
        var pendingUnclearedTotal = 0.0

        unreconciledTransactions.forEach { tx ->
            if (tx.id in selectedClearedIds) {
                clearedNetDelta += -tx.amount
            } else {
                pendingUnclearedTotal += -tx.amount
            }
        }

        val discrepancy = statementClosingBalance - trackedBalance
        return ReconciliationSummary(
            statementClosingBalance = statementClosingBalance,
            trackedBalance = trackedBalance,
            clearedNetDelta = clearedNetDelta,
            pendingUnclearedTotal = pendingUnclearedTotal,
            remainingDiscrepancy = discrepancy,
            isBalanced = abs(discrepancy) < 0.01
        )
    }
}
