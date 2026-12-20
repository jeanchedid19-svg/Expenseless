package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals WHERE isArchived = 0 ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    fun observeActiveGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY isArchived ASC, sortOrder ASC, createdAtEpochMs ASC")
    suspend fun getAllGoalsOnce(): List<SavingsGoalEntity>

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
}
