package com.example.routinetracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TaskEntity::class, WeeklyPlanEntity::class],
    version = 1,
    exportSchema = false
)
abstract class RoutineDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun weeklyPlanDao(): WeeklyPlanDao

    companion object {
        @Volatile
        private var instance: RoutineDatabase? = null

        fun getInstance(context: Context): RoutineDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RoutineDatabase::class.java,
                    "routine_tracker.db"
                ).build().also { instance = it }
            }
    }
}
