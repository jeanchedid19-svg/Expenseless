package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StatementImportDao {
    @Query("SELECT * FROM statement_import_batches ORDER BY importedAtEpochMs DESC")
    fun observeBatches(): Flow<List<StatementImportBatchEntity>>

    @Query("SELECT * FROM statement_import_batches ORDER BY importedAtEpochMs DESC")
    suspend fun getBatchesOnce(): List<StatementImportBatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatch(batch: StatementImportBatchEntity)

    @Query("DELETE FROM statement_import_batches WHERE id = :batchId")
    suspend fun deleteBatchById(batchId: String)

    @Query("DELETE FROM transactions WHERE importBatchId = :batchId")
    suspend fun deleteTransactionsByBatchId(batchId: String)

    @Query("SELECT * FROM account_reconciliations WHERE accountId = :accountId ORDER BY reconciledAtEpochMs DESC")
    suspend fun getReconciliationsForAccount(accountId: String): List<AccountReconciliationEntity>

    @Query("SELECT * FROM account_reconciliations ORDER BY reconciledAtEpochMs DESC")
    suspend fun getAllReconciliationsOnce(): List<AccountReconciliationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReconciliation(reconciliation: AccountReconciliationEntity)

    @Query("UPDATE transactions SET isReconciled = 1, reconciliationId = :reconciliationId WHERE id IN (:transactionIds)")
    suspend fun markTransactionsReconciled(transactionIds: List<String>, reconciliationId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBatches(batches: List<StatementImportBatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReconciliations(reconciliations: List<AccountReconciliationEntity>)

    @Query("DELETE FROM statement_import_batches")
    suspend fun clearAllBatches()

    @Query("DELETE FROM account_reconciliations")
    suspend fun clearAllReconciliations()
}
