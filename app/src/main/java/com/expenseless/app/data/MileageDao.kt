package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MileageDao {
    @Query("SELECT * FROM mileage_entries ORDER BY dateEpochDay DESC, id DESC")
    fun observeAll(): Flow<List<MileageEntryEntity>>

    @Query("SELECT * FROM mileage_entries ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getAllOnce(): List<MileageEntryEntity>

    @Query("SELECT * FROM mileage_entries WHERE fiscalYear = :fiscalYear ORDER BY dateEpochDay ASC, id ASC")
    suspend fun getByFiscalYear(fiscalYear: Int): List<MileageEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MileageEntryEntity)

    @Update
    suspend fun update(entry: MileageEntryEntity)

    @Delete
    suspend fun delete(entry: MileageEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<MileageEntryEntity>)

    @Query("DELETE FROM mileage_entries")
    suspend fun clearAll()
}
