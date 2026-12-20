package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedFilterDao {
    @Query("SELECT * FROM saved_search_filters ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<SavedSearchFilterEntity>>

    @Query("SELECT * FROM saved_search_filters ORDER BY sortOrder ASC, name ASC")
    suspend fun getAll(): List<SavedSearchFilterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(filter: SavedSearchFilterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(filters: List<SavedSearchFilterEntity>)

    @Delete
    suspend fun delete(filter: SavedSearchFilterEntity)

    @Query("DELETE FROM saved_search_filters WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM saved_search_filters")
    suspend fun clearAll()
}
