package com.expenseless.app.data.repository

import com.expenseless.app.data.ExpenseDao
import java.util.UUID

class NdfRepository(private val dao: ExpenseDao) {

    suspend fun reconcileReceipts(receiptIds: List<String>, refundTransactionId: String?): Int {
        if (receiptIds.isEmpty()) return 0
        val batchId = "batch_" + UUID.randomUUID().toString().take(8)
        dao.updateNdfStatusForIds(receiptIds, "SETTLED", batchId)
        if (refundTransactionId != null) {
            dao.updateNdfStatusForIds(listOf(refundTransactionId), "SETTLED", batchId)
        }
        return receiptIds.size
    }

    suspend fun markReceiptsStatus(receiptIds: List<String>, status: String): Int {
        if (receiptIds.isEmpty()) return 0
        val batchId = if (status == "SETTLED") "batch_" + UUID.randomUUID().toString().take(8) else null
        dao.updateNdfStatusForIds(receiptIds, status, batchId)
        return receiptIds.size
    }
}
