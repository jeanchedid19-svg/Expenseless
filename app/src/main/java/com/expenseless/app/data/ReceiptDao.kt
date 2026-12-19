package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReceiptDao {
    @Query("SELECT * FROM receipt_attachments ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<ReceiptAttachmentEntity>>

    @Query("SELECT * FROM receipt_attachments ORDER BY createdAtEpochMs DESC")
    suspend fun getAllOnce(): List<ReceiptAttachmentEntity>

    @Query("SELECT * FROM receipt_attachments WHERE transactionId = :transactionId ORDER BY createdAtEpochMs DESC")
    suspend fun getByTransactionId(transactionId: String): List<ReceiptAttachmentEntity>

    @Query("SELECT * FROM receipt_attachments WHERE splitGroupId = :splitGroupId ORDER BY createdAtEpochMs DESC")
    suspend fun getBySplitGroupId(splitGroupId: String): List<ReceiptAttachmentEntity>

    @Query("SELECT * FROM receipt_attachments WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReceiptAttachmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(attachment: ReceiptAttachmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(attachments: List<ReceiptAttachmentEntity>)

    @Update
    suspend fun update(attachment: ReceiptAttachmentEntity)

    @Delete
    suspend fun delete(attachment: ReceiptAttachmentEntity)

    @Query("DELETE FROM receipt_attachments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM receipt_attachments")
    suspend fun clearAll()
}
