package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ImpulseDao {
    @Query("SELECT * FROM impulse_items ORDER BY unlockAtEpochDay ASC, id DESC")
    fun observeAll(): Flow<List<ImpulseItemEntity>>

    @Query("SELECT * FROM impulse_items ORDER BY unlockAtEpochDay ASC, id DESC")
    suspend fun getAllOnce(): List<ImpulseItemEntity>

    @Query("SELECT * FROM impulse_items WHERE status IN ('COOLING', 'READY') ORDER BY unlockAtEpochDay ASC")
    suspend fun getActiveOnce(): List<ImpulseItemEntity>

    @Query("SELECT * FROM impulse_items WHERE unlockAtEpochDay = :epochDay AND status = 'COOLING'")
    suspend fun getUnlockingOn(epochDay: Long): List<ImpulseItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ImpulseItemEntity)

    @Update
    suspend fun update(item: ImpulseItemEntity)

    @Delete
    suspend fun delete(item: ImpulseItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ImpulseItemEntity>)

    @Query("DELETE FROM impulse_items")
    suspend fun clearAll()
}
