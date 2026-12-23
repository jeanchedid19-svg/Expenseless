package com.expenseless.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SalaryProfileDao {

    @Query("SELECT * FROM salary_profiles WHERE id = 1")
    fun observeProfile(): Flow<SalaryProfileEntity?>

    @Query("SELECT * FROM salary_profiles WHERE id = 1")
    suspend fun getProfileOnce(): SalaryProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: SalaryProfileEntity)

    @Query("DELETE FROM salary_profiles")
    suspend fun deleteAll()
}
