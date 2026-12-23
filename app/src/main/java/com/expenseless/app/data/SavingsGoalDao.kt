package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals WHERE isArchived = 0 AND isDeleted = 0 ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    fun observeActiveGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY isArchived ASC, sortOrder ASC, createdAtEpochMs ASC")
    suspend fun getAllGoalsOnce(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE syncSpaceId = :spaceId ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    suspend fun getGoalsForSpaceOnce(spaceId: String): List<SavingsGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: List<SavingsGoalEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: SavingsGoalEntity)

    @Delete
    suspend fun deleteGoal(goal: SavingsGoalEntity)

    @Query("SELECT * FROM savings_goal_contributions WHERE goalId = :goalId ORDER BY dateEpochDay DESC")
    suspend fun getContributionsForGoal(goalId: String): List<SavingsGoalContributionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContribution(contribution: SavingsGoalContributionEntity)

    @Query("UPDATE savings_goals SET currentAmount = currentAmount + :delta WHERE id = :goalId")
    suspend fun addContributionAmount(goalId: String, delta: Double)

    @Query("SELECT * FROM savings_goal_contributions ORDER BY dateEpochDay DESC")
    suspend fun getAllContributionsOnce(): List<SavingsGoalContributionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGoals(goals: List<SavingsGoalEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllContributions(contributions: List<SavingsGoalContributionEntity>)

    @Query("DELETE FROM savings_goals")
    suspend fun clearAllGoals()

    @Query("DELETE FROM savings_goal_contributions")
    suspend fun clearAllContributions()
}
