package com.example.routinetracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query(
        """
        SELECT * FROM tasks
        WHERE date = :date
        ORDER BY isBacklog DESC, originalDate ASC, sortOrder ASC, title ASC
        """
    )
    fun observeTasksForDate(date: String): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE date = :date AND isCompleted = 0
        ORDER BY isBacklog DESC, originalDate ASC, sortOrder ASC, title ASC
        """
    )
    suspend fun incompleteTasksForDate(date: String): List<TaskEntity>

    @Query(
        """
        SELECT * FROM tasks
        WHERE date = :date AND isCompleted = 0 AND isBacklog = 0
        ORDER BY sortOrder ASC, title ASC
        """
    )
    suspend fun incompleteActiveTasksForDate(date: String): List<TaskEntity>

    @Query(
        """
        SELECT * FROM tasks
        WHERE date = :date AND isCompleted = 0 AND isBacklog = 1
        ORDER BY originalDate ASC, sortOrder ASC, title ASC
        """
    )
    suspend fun incompleteBacklogTasksForDate(date: String): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTasks(tasks: List<TaskEntity>): List<Long>

    @Query("SELECT id FROM tasks WHERE date = :date AND isBacklog = 0")
    suspend fun activeTaskIdsForDate(date: String): List<String>

    @Query("SELECT COUNT(*) FROM tasks WHERE date = :date AND isBacklog = 0")
    suspend fun activeTaskCountForDate(date: String): Int

    @Query("UPDATE tasks SET isCompleted = :isCompleted WHERE id = :taskId")
    suspend fun updateCompletion(taskId: String, isCompleted: Boolean)

    @Update
    suspend fun updateTasks(tasks: List<TaskEntity>)

    @Query(
        """
        DELETE FROM tasks
        WHERE date BETWEEN :startDate AND :endDate
            AND isBacklog = 0
            AND id IN (:taskIds)
        """
    )
    suspend fun deleteActiveTasksByIdsBetween(
        startDate: String,
        endDate: String,
        taskIds: List<String>
    )
}
