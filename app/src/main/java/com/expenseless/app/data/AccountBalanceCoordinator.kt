package com.expenseless.app.data

import com.expenseless.app.domain.CashFlowForecastEngine
import java.util.UUID

object AccountBalanceCoordinator {

    /**
     * Adjusts the linked account balance when a confirmed non-scheduled immediate or
     * ring-fenced transaction is created (+1.0), deleted (-1.0), confirmed, or edited.
     *
     * Deferred monthly cards (e.g., AMEX) do NOT touch checking balances per purchase;
     * they accumulate in their cycle statement and settle once via [settleDeferredCardStatement].
     */
    suspend fun applyTransactionBalanceDelta(
        dao: ExpenseDao,
        transaction: TransactionEntity,
        multiplier: Double
    ) {
        if (transaction.transactionStatus == "SCHEDULED") return
        val cardId = transaction.cardId?.takeIf { it.isNotBlank() } ?: return
        val card = dao.getCardByIdOnce(cardId) ?: return
        val linkedAccountId = card.linkedAccountId?.takeIf { it.isNotBlank() } ?: return
        if (card.settlementMode == "IMMEDIATE" || card.settlementMode == "RINGFENCED") {
            val delta = -transaction.amount * multiplier
            if (delta != 0.0) {
                dao.adjustAccountBalance(linkedAccountId, delta)
            }
        }
    }

    suspend fun settleDeferredCardStatement(
        dao: ExpenseDao,
        cardId: String,
        fromAccountId: String,
        statementEndEpochDay: Long,
        amount: Double,
        settlementDateEpochDay: Long,
        note: String
    ): Boolean {
        val cleanAmount = amount.coerceAtLeast(0.0)
        if (cleanAmount <= 0.0 || fromAccountId.isBlank()) return false
        val transferId = CashFlowForecastEngine.settlementTransferId(cardId, statementEndEpochDay)
        if (dao.getAccountTransferByIdOnce(transferId) != null) {
            return false
        }
        dao.insertAccountTransfer(
            AccountTransferEntity(
                id = transferId,
                dateEpochDay = settlementDateEpochDay,
                fromAccountId = fromAccountId,
                toAccountId = "card_settlement:$cardId",
                amount = cleanAmount,
                note = note.trim(),
                kind = "CARD_SETTLEMENT"
            )
        )
        dao.adjustAccountBalance(fromAccountId, -cleanAmount)
        return true
    }

    suspend fun executeInternalTransfer(
        dao: ExpenseDao,
        fromAccountId: String,
        toAccountId: String,
        amount: Double,
        dateEpochDay: Long,
        note: String,
        kind: String = "TRANSFER"
    ): AccountTransferEntity? {
        val cleanAmount = amount.coerceAtLeast(0.0)
        if (cleanAmount <= 0.0 || fromAccountId.isBlank() || toAccountId.isBlank() || fromAccountId == toAccountId) {
            return null
        }
        val transfer = AccountTransferEntity(
            id = "tr_" + UUID.randomUUID().toString().take(8),
            dateEpochDay = dateEpochDay,
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            amount = cleanAmount,
            note = note.trim(),
            kind = kind
        )
        dao.insertAccountTransfer(transfer)
        dao.adjustAccountBalance(fromAccountId, -cleanAmount)
        dao.adjustAccountBalance(toAccountId, +cleanAmount)
        return transfer
    }

    suspend fun deleteTransferWithReversal(
        dao: ExpenseDao,
        transfer: AccountTransferEntity
    ) {
        dao.deleteAccountTransfer(transfer)
        if (transfer.fromAccountId.isNotBlank()) {
            dao.adjustAccountBalance(transfer.fromAccountId, +transfer.amount)
        }
        if (
            transfer.kind != "CARD_SETTLEMENT" &&
            transfer.toAccountId.isNotBlank() &&
            !transfer.toAccountId.startsWith("card_settlement:")
        ) {
            dao.adjustAccountBalance(transfer.toAccountId, -transfer.amount)
        }
    }

    suspend fun markIncomeEntryReceived(
        dao: ExpenseDao,
        entry: IncomeEntryEntity,
        actualAmount: Double,
        receivedDateEpochDay: Long
    ) {
        val cleanActual = actualAmount.coerceAtLeast(0.0)
        val delta = if (entry.status == "RECEIVED") {
            cleanActual - (entry.actualAmount ?: entry.expectedAmount)
        } else {
            cleanActual
        }
        dao.updateIncomeEntry(
            entry.copy(
                status = "RECEIVED",
                actualAmount = cleanActual,
                receivedDateEpochDay = receivedDateEpochDay
            )
        )
        val targetAccId = entry.targetAccountId?.takeIf { it.isNotBlank() }
        if (targetAccId != null && delta != 0.0) {
            dao.adjustAccountBalance(targetAccId, delta)
        }
    }

    suspend fun revertIncomeEntryToExpected(
        dao: ExpenseDao,
        entry: IncomeEntryEntity
    ) {
        if (entry.status == "RECEIVED") {
            val prevAmount = entry.actualAmount ?: entry.expectedAmount
            val targetAccId = entry.targetAccountId?.takeIf { it.isNotBlank() }
            if (targetAccId != null && prevAmount != 0.0) {
                dao.adjustAccountBalance(targetAccId, -prevAmount)
            }
        }
        dao.updateIncomeEntry(
            entry.copy(
                status = "EXPECTED",
                actualAmount = null,
                receivedDateEpochDay = null
            )
        )
    }
}
