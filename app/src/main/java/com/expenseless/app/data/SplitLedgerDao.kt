package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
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

    @Query("SELECT * FROM split_groups ORDER BY updatedAtEpochMs DESC")
    suspend fun getAllGroupsOnce(): List<SplitGroupEntity>

    @Query("SELECT * FROM split_participants")
    suspend fun getAllParticipantsOnce(): List<SplitParticipantEntity>

    @Query("SELECT * FROM split_ledger_entries ORDER BY dateEpochDay DESC")
    suspend fun getAllEntriesOnce(): List<SplitLedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGroups(groups: List<SplitGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllParticipants(participants: List<SplitParticipantEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllEntries(entries: List<SplitLedgerEntryEntity>)

    @Query("DELETE FROM split_groups")
    suspend fun clearAllGroups()

    @Query("DELETE FROM split_participants")
    suspend fun clearAllParticipants()

    @Query("DELETE FROM split_ledger_entries")
    suspend fun clearAllEntries()

    @Query("UPDATE split_groups SET isDeleted = 1, updatedAtEpochMs = :deletedAtEpochMs WHERE id = :groupId")
    suspend fun softDeleteGroup(groupId: String, deletedAtEpochMs: Long)

    @Query("UPDATE split_participants SET isDeleted = 1, updatedAtEpochMs = :deletedAtEpochMs WHERE groupId = :groupId AND isDeleted = 0")
    suspend fun softDeleteParticipantsForGroup(groupId: String, deletedAtEpochMs: Long)

    @Query("UPDATE split_ledger_entries SET isDeleted = 1, updatedAtEpochMs = :deletedAtEpochMs WHERE groupId = :groupId AND isDeleted = 0")
    suspend fun softDeleteEntriesForGroup(groupId: String, deletedAtEpochMs: Long)

    @Transaction
    suspend fun softDeleteGroupCascade(groupId: String, deletedAtEpochMs: Long) {
        softDeleteGroup(groupId, deletedAtEpochMs)
        softDeleteParticipantsForGroup(groupId, deletedAtEpochMs)
        softDeleteEntriesForGroup(groupId, deletedAtEpochMs)
    }
}
