package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface SplitLedgerDao {
    @Query("SELECT * FROM split_groups WHERE isDeleted = 0 ORDER BY updatedAtEpochMs DESC")
    suspend fun getGroupsOnce(): List<SplitGroupEntity>

    @Query("SELECT * FROM split_groups WHERE id = :groupId LIMIT 1")
    suspend fun getGroupByIdIncludingDeleted(groupId: String): SplitGroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: SplitGroupEntity)

    @Query("SELECT * FROM split_participants WHERE groupId = :groupId AND isDeleted = 0")
    suspend fun getParticipantsForGroup(groupId: String): List<SplitParticipantEntity>

    @Query("SELECT * FROM split_participants WHERE groupId = :groupId")
    suspend fun getParticipantsForGroupIncludingDeleted(groupId: String): List<SplitParticipantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParticipant(participant: SplitParticipantEntity)

    @Query("SELECT * FROM split_ledger_entries WHERE groupId = :groupId AND isDeleted = 0 ORDER BY dateEpochDay DESC")
    suspend fun getEntriesForGroup(groupId: String): List<SplitLedgerEntryEntity>

    @Query("SELECT * FROM split_ledger_entries WHERE groupId = :groupId")
    suspend fun getEntriesForGroupIncludingDeleted(groupId: String): List<SplitLedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: SplitLedgerEntryEntity)

    @Update
    suspend fun updateEntry(entry: SplitLedgerEntryEntity)
}
