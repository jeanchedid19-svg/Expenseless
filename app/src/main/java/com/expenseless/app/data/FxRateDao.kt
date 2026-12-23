package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FxRateDao {
    @Query("SELECT * FROM fx_rates_cache WHERE pairKey = :pairKey LIMIT 1")
    suspend fun getByPair(pairKey: String): FxRateCacheEntity?

    @Query("SELECT * FROM fx_rates_cache ORDER BY pairKey ASC")
    fun observeAll(): Flow<List<FxRateCacheEntity>>

    @Query("SELECT * FROM fx_rates_cache ORDER BY pairKey ASC")
    suspend fun getAllOnce(): List<FxRateCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: FxRateCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<FxRateCacheEntity>)

    @Query("DELETE FROM fx_rates_cache")
    suspend fun clearAll()
}
