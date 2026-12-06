package com.expenseless.app.data.repository

import com.expenseless.app.data.AccountBalanceCoordinator
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AccountTransferEntity
import com.expenseless.app.data.ExpenseDao
import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.RentalPropertyEntity
import java.time.LocalDate

class CashFlowRepository(private val dao: ExpenseDao) {

    suspend fun upsertAccount(account: AccountEntity) = dao.insertAccount(account)

    suspend fun reconcileAccountBalance(accountId: String, newBalance: Double) {
        dao.reconcileAccountBalance(accountId, newBalance, System.currentTimeMillis())
    }

    suspend fun deleteAccount(account: AccountEntity) = dao.deleteAccountSafely(account)

    suspend fun recordTransfer(
        fromAccountId: String,
        toAccountId: String,
        amount: Double,
        date: LocalDate,
        note: String,
        kind: String
    ): AccountTransferEntity? {
        return AccountBalanceCoordinator.executeInternalTransfer(
            dao = dao,
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            amount = amount,
            dateEpochDay = date.toEpochDay(),
            note = note,
            kind = kind
        )
    }

    suspend fun deleteTransferWithReversal(transfer: AccountTransferEntity) {
        AccountBalanceCoordinator.deleteTransferWithReversal(dao, transfer)
    }

    suspend fun upsertIncomeSource(source: IncomeSourceEntity) = dao.insertIncomeSource(source)

    suspend fun deleteIncomeSource(source: IncomeSourceEntity) {
        dao.deleteExpectedEntriesBySourceId(source.id)
        dao.deleteIncomeSource(source)
    }

    suspend fun insertIncomeEntry(entry: IncomeEntryEntity) = dao.insertIncomeEntry(entry)

    suspend fun updateIncomeEntry(entry: IncomeEntryEntity) = dao.updateIncomeEntry(entry)

    suspend fun deleteIncomeEntry(entry: IncomeEntryEntity) = dao.deleteIncomeEntry(entry)

    suspend fun markIncomeEntryReceived(
        entry: IncomeEntryEntity,
        actualAmount: Double,
        receivedDate: LocalDate
    ) {
        AccountBalanceCoordinator.markIncomeEntryReceived(
            dao = dao,
            entry = entry,
            actualAmount = actualAmount,
            receivedDateEpochDay = receivedDate.toEpochDay()
        )
    }

    suspend fun revertIncomeEntryToExpected(entry: IncomeEntryEntity) {
        AccountBalanceCoordinator.revertIncomeEntryToExpected(dao, entry)
    }

    suspend fun upsertRentalProperty(property: RentalPropertyEntity) = dao.insertRentalProperty(property)

    suspend fun deleteRentalProperty(property: RentalPropertyEntity) {
        dao.unlinkTransactionsFromProperty(property.id)
        dao.deleteRentalProperty(property)
    }
}
