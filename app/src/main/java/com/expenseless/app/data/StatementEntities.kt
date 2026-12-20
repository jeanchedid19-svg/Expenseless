package com.expenseless.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "statement_import_batches")
data class StatementImportBatchEntity(
    @PrimaryKey val id: String,
    val accountId: String? = null,
    val cardId: String? = null,
    val sourceFormat: String,          // 'CSV', 'OFX', 'QIF', 'PDF'
    val bankPreset: String = "AUTO",   // 'AUTO', 'BOURSOBANK', 'SG', 'REVOLUT', 'AMEX', 'CUSTOM'
    val fileName: String,
    val importedAtEpochMs: Long = System.currentTimeMillis(),
    val rowCount: Int = 0,
    val importedCount: Int = 0,
    val mergedCount: Int = 0,
    val skippedCount: Int = 0,
    val statementStartEpochDay: Long? = null,
    val statementEndEpochDay: Long? = null,
    val statementClosingBalance: Double? = null
)

@Entity(
    tableName = "account_reconciliations",
    indices = [Index(value = ["accountId"])]
)
data class AccountReconciliationEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val statementDateEpochDay: Long,
    val statementClosingBalance: Double,
    val trackedBalanceAtClose: Double,
    val differenceAmount: Double,
    val adjustmentTransactionId: String? = null,
    val reconciledAtEpochMs: Long = System.currentTimeMillis(),
    val status: String = "BALANCED" // 'BALANCED', 'ADJUSTED'
)
