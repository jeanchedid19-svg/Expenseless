package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DividendDao {

    @Query("SELECT * FROM dividend_entries ORDER BY payDateEpochDay DESC, createdAtEpochMs DESC")
    fun observeAllDividends(): Flow<List<DividendEntryEntity>>

    @Query("SELECT * FROM dividend_entries ORDER BY payDateEpochDay DESC, createdAtEpochMs DESC")
    suspend fun getAllDividendsOnce(): List<DividendEntryEntity>

    @Query(
        """
        SELECT * FROM dividend_entries
        WHERE payDateEpochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY payDateEpochDay ASC, id ASC
        """
    )
    suspend fun getDividendsInRangeOnce(
        startEpochDay: Long,
        endEpochDay: Long
    ): List<DividendEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDividend(entry: DividendEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDividends(entries: List<DividendEntryEntity>)

    @Update
    suspend fun updateDividend(entry: DividendEntryEntity)

    @Delete
    suspend fun deleteDividend(entry: DividendEntryEntity)

    @Query("DELETE FROM dividend_entries")
    suspend fun deleteAllDividends()
}
