package com.expenseless.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val iconName: String = "savings",
    val colorHex: String = "#10B981",
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val monthlyContributionTarget: Double? = null,
    val targetDateEpochDay: Long? = null,
    val linkedAccountId: String? = null,
    val assumedAnnualYieldPercent: Double = 0.0,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val syncSpaceId: String? = null,
    val updatedAtEpochMs: Long = 0L,
    val originDeviceId: String = "local",
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "savings_goal_contributions",
    indices = [Index(value = ["goalId"])]
)
data class SavingsGoalContributionEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val amount: Double, // Positive deposit or negative withdrawal
    val dateEpochDay: Long,
    val note: String = "",
    val linkedTransferId: String? = null
)
