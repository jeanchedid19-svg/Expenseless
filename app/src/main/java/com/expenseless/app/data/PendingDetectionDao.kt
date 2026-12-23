package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingDetectionDao {
    @Query("SELECT * FROM pending_bank_detections WHERE status = 'PENDING' ORDER BY detectedAtEpochMs DESC")
    fun observePending(): Flow<List<PendingBankDetectionEntity>>

    @Query("SELECT * FROM pending_bank_detections WHERE status = 'PENDING' ORDER BY detectedAtEpochMs DESC")
    suspend fun getPendingOnce(): List<PendingBankDetectionEntity>

    @Query("SELECT * FROM pending_bank_detections WHERE dedupKey = :dedupKey AND detectedAtEpochMs >= :sinceEpochMs ORDER BY detectedAtEpochMs DESC LIMIT 1")
    suspend fun findRecentByDedupKey(dedupKey: String, sinceEpochMs: Long): PendingBankDetectionEntity?

    @Query("SELECT * FROM pending_bank_detections WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PendingBankDetectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(detection: PendingBankDetectionEntity)

    @Update
    suspend fun update(detection: PendingBankDetectionEntity)

    @Query("UPDATE pending_bank_detections SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)

    @Query("DELETE FROM pending_bank_detections WHERE status IN ('CONFIRMED', 'DISMISSED') AND detectedAtEpochMs < :olderThanEpochMs")
    suspend fun purgeOldResolved(olderThanEpochMs: Long)

    @Query("SELECT * FROM pending_bank_detections ORDER BY detectedAtEpochMs DESC")
    suspend fun getAllOnce(): List<PendingBankDetectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(detections: List<PendingBankDetectionEntity>)

    @Query("DELETE FROM pending_bank_detections")
    suspend fun clearAll()
}
