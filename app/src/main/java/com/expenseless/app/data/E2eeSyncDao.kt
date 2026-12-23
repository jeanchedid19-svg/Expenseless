package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface E2eeSyncDao {
    @Query("SELECT * FROM e2ee_sync_spaces")
    fun observeAllSpaces(): Flow<List<E2eeSyncSpaceEntity>>

    @Query("SELECT * FROM e2ee_sync_spaces")
    suspend fun getAllSpacesOnce(): List<E2eeSyncSpaceEntity>

    @Query("SELECT * FROM e2ee_sync_spaces WHERE groupId = :groupId LIMIT 1")
    suspend fun getSpaceForGroup(groupId: String): E2eeSyncSpaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpace(space: E2eeSyncSpaceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSpaces(spaces: List<E2eeSyncSpaceEntity>)

    @Query("DELETE FROM e2ee_sync_spaces WHERE groupId = :groupId")
    suspend fun deleteSpace(groupId: String)

    @Query("DELETE FROM e2ee_sync_spaces")
    suspend fun clearAllSpaces()
}
