package com.example.routinetracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WeeklyPlanDao {
    @Query("SELECT * FROM weekly_plans WHERE weekStartDate = :weekStartDate")
    fun observePlan(weekStartDate: String): Flow<WeeklyPlanEntity?>

    @Query("SELECT * FROM weekly_plans WHERE weekStartDate = :weekStartDate")
    suspend fun getPlan(weekStartDate: String): WeeklyPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePlan(plan: WeeklyPlanEntity)
}
