package com.expenseless.app.domain

import com.expenseless.app.data.TransactionWithDetails
import kotlin.math.abs
import kotlin.math.roundToLong

data class NdfLedgerSummary(
    val totalOutOfPocket: Double = 0.0,
    val totalReimbursed: Double = 0.0,
    val netCompanyOwesYou: Double = 0.0,
    val netBalanceSigned: Double = 0.0,
    val openReceipts: List<TransactionWithDetails> = emptyList(),
    val refundCredits: List<TransactionWithDetails> = emptyList(),
    val settledReceipts: List<TransactionWithDetails> = emptyList()
) {
    val openReceiptsCount: Int
        get() = openReceipts.size
}

object NdfLedgerCalculator {

    private fun roundCents(value: Double): Double {
        return (value * 100.0).roundToLong() / 100.0
    }

    fun computeLedger(ndfTransactions: List<TransactionWithDetails>): NdfLedgerSummary {
        val relevant = ndfTransactions.filter { item ->
            val tx = item.transaction
            tx.transactionStatus != "SCHEDULED" &&
                (tx.isNdf || item.category?.name.equals("NDF", ignoreCase = true) || tx.amount < 0.0)
        }

        val expenses = relevant.filter { it.transaction.amount > 0.0 }
        val refunds = relevant.filter { it.transaction.amount < 0.0 }

        val openReceipts = expenses.filter { it.transaction.ndfStatus != "SETTLED" }
        val settledReceipts = expenses.filter { it.transaction.ndfStatus == "SETTLED" }

        val totalOutOfPocket = roundCents(expenses.sumOf { it.transaction.amount })
        val totalReimbursed = roundCents(refunds.sumOf { abs(it.transaction.amount) })
        val netSigned = roundCents(totalOutOfPocket - totalReimbursed)

        return NdfLedgerSummary(
            totalOutOfPocket = totalOutOfPocket,
            totalReimbursed = totalReimbursed,
            netCompanyOwesYou = netSigned.coerceAtLeast(0.0),
            netBalanceSigned = netSigned,
            openReceipts = openReceipts,
            refundCredits = refunds,
            settledReceipts = settledReceipts
        )
    }

    /**
     * Finds a subset of open receipts whose amounts sum close to [refundAmountAbs]
     * (within 0.05 EUR) so incoming reimbursements can be matched in 1 tap.
     */
    fun suggestMatchingReceiptIds(
        openReceipts: List<TransactionWithDetails>,
        refundAmountAbs: Double,
        tolerance: Double = 0.05
    ): Set<String> {
        val target = abs(refundAmountAbs)
        if (target <= 0.0 || openReceipts.isEmpty()) return emptySet()

        val candidates = openReceipts
            .filter { it.transaction.amount > 0.0 && it.transaction.amount <= target + tolerance }
            .take(14)

        if (candidates.isEmpty()) return emptySet()

        var bestDiff = Double.MAX_VALUE
        var bestIds: Set<String> = emptySet()

        fun search(index: Int, currentSum: Double, chosen: MutableList<String>) {
            val diff = abs(currentSum - target)
            if (chosen.isNotEmpty() && diff <= tolerance) {
                if (diff < bestDiff - 1e-6 || (abs(diff - bestDiff) < 1e-6 && chosen.size < bestIds.size)) {
                    bestDiff = diff
                    bestIds = chosen.toSet()
                }
            }
            if (bestDiff <= 0.005 || index >= candidates.size || currentSum > target + tolerance) {
                return
            }

            // Branch 1: Include candidate[index]
            val item = candidates[index].transaction
            chosen.add(item.id)
            search(index + 1, currentSum + item.amount, chosen)
            chosen.removeAt(chosen.lastIndex)

            // Branch 2: Skip candidate[index]
            search(index + 1, currentSum, chosen)
        }

        search(0, 0.0, mutableListOf())
        return bestIds
    }
}
