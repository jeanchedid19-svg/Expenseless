package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EnvelopeDao {
    @Query("SELECT * FROM category_envelopes WHERE isDeleted = 0 ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEnvelopeEntity>>

    @Query("SELECT * FROM category_envelopes WHERE isDeleted = 0 ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllOnce(): List<CategoryEnvelopeEntity>

    @Query("SELECT * FROM category_envelopes WHERE syncSpaceId = :spaceId ORDER BY sortOrder ASC, id ASC")
    suspend fun getEnvelopesForSpaceOnce(spaceId: String): List<CategoryEnvelopeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEnvelopes(envelopes: List<CategoryEnvelopeEntity>)

    @Query("SELECT * FROM category_envelopes WHERE categoryId = :categoryId LIMIT 1")
    suspend fun getByCategoryId(categoryId: String): CategoryEnvelopeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(envelope: CategoryEnvelopeEntity)

    @Update
    suspend fun update(envelope: CategoryEnvelopeEntity)

    @Delete
    suspend fun delete(envelope: CategoryEnvelopeEntity)

    @Query("SELECT * FROM envelope_cycle_snapshots WHERE envelopeId = :envelopeId ORDER BY cycleStartEpochDay DESC")
    suspend fun getSnapshotsForEnvelope(envelopeId: String): List<EnvelopeCycleSnapshotEntity>

    @Query("SELECT * FROM envelope_cycle_snapshots WHERE cycleStartEpochDay = :cycleStartEpochDay")
    suspend fun getSnapshotsForCycle(cycleStartEpochDay: Long): List<EnvelopeCycleSnapshotEntity>

    @Query("SELECT * FROM envelope_cycle_snapshots ORDER BY cycleStartEpochDay DESC")
    suspend fun getAllSnapshotsOnce(): List<EnvelopeCycleSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(envelopes: List<CategoryEnvelopeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSnapshots(snapshots: List<EnvelopeCycleSnapshotEntity>)

    @Query("DELETE FROM category_envelopes")
    suspend fun clearAll()

    @Query("DELETE FROM envelope_cycle_snapshots")
    suspend fun clearAllSnapshots()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSnapshotIgnore(snapshot: EnvelopeCycleSnapshotEntity)
}
