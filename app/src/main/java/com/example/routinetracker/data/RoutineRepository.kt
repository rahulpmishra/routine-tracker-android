package com.example.routinetracker.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.routinetracker.BuildConfig
import com.example.routinetracker.domain.RoutineRules
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

class RoutineRepository internal constructor(
    private val database: RoutineDatabase,
    private val preferences: SharedPreferences
) {
    private val taskDao = database.taskDao()
    private val weeklyPlanDao = database.weeklyPlanDao()

    private constructor(context: Context) : this(
        database = RoutineDatabase.getInstance(context.applicationContext),
        preferences = context.applicationContext.getSharedPreferences(
            PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )
    )

    fun observeTasksForDate(date: LocalDate): Flow<List<TaskEntity>> =
        taskDao.observeTasksForDate(date.toString())

    fun observeWeeklyPlan(weekStart: LocalDate): Flow<WeeklyPlanEntity?> =
        weeklyPlanDao.observePlan(weekStart.toString())

    suspend fun ensureTasksForDate(date: LocalDate) {
        if (!RoutineRules.isInRange(date)) return

        val weekStart = RoutineRules.weekStart(date)
        val plan = weeklyPlanDao.getPlan(weekStart.toString())
        val templates = RoutineRules.templatesFor(date, plan?.selectedDayValues().orEmpty())
        val existingTaskIds = taskDao.activeTaskIdsForDate(date.toString()).toSet()
        val missingTasks = templates
            .map { RoutineRules.taskEntityFor(date, it) }
            .filterNot { it.id in existingTaskIds }

        if (missingTasks.isNotEmpty()) {
            taskDao.insertTasks(missingTasks)
        }

        debugLog(
            "Task generation for $date: ${missingTasks.size} inserted, " +
                "${templates.size} expected, ${existingTaskIds.size} already present"
        )
    }

    suspend fun saveWeeklyPlan(weekStart: LocalDate, selectedDayValues: Set<Int>) {
        val normalized = selectedDayValues
            .filter { it in DayOfWeek.MONDAY.value..DayOfWeek.SUNDAY.value }
            .distinct()
            .sorted()

        require(normalized.size == REQUIRED_WEEKLY_SELECTIONS) {
            "Exactly $REQUIRED_WEEKLY_SELECTIONS days must be selected."
        }

        weeklyPlanDao.savePlan(WeeklyPlanEntity.from(weekStart, normalized))
        reconcileWeeklyTasks(weekStart)
    }

    suspend fun updateTaskCompletion(taskId: String, isCompleted: Boolean) {
        taskDao.updateCompletion(taskId, isCompleted)
    }

    suspend fun runBacklogRolloverIfDue(
        currentDate: LocalDate = LocalDate.now(),
        currentTime: LocalTime = LocalTime.now()
    ) {
        if (currentTime.isBefore(BACKLOG_CHECK_TIME)) return
        if (currentDate.isBefore(RoutineRules.startDate.plusDays(1))) return
        if (currentDate.isAfter(RoutineRules.endDate)) return

        val lastProcessedDate = preferences.getString(KEY_LAST_BACKLOG_DATE, null)
        if (lastProcessedDate == currentDate.toString()) return

        val previousDate = currentDate.minusDays(1)
        if (RoutineRules.isInRange(previousDate)) {
            moveIncompleteTasksToBacklog(previousDate, currentDate)
        }

        preferences.edit()
            .putString(KEY_LAST_BACKLOG_DATE, currentDate.toString())
            .apply()
    }

    private suspend fun reconcileWeeklyTasks(weekStart: LocalDate) {
        val weekEnd = weekStart.plusDays(6)
        val weeklyTaskIds = RoutineRules.weeklyTaskIdsForWeek(weekStart)

        if (weeklyTaskIds.isNotEmpty()) {
            taskDao.deleteActiveTasksByIdsBetween(
                startDate = weekStart.toString(),
                endDate = weekEnd.toString(),
                taskIds = weeklyTaskIds
            )
        }

        (0L..6L).forEach { offset ->
            ensureTasksForDate(weekStart.plusDays(offset))
        }
    }

    private suspend fun moveIncompleteTasksToBacklog(fromDate: LocalDate, toDate: LocalDate) {
        val incompleteTasks = taskDao.incompleteTasksForDate(fromDate.toString())
        if (incompleteTasks.isEmpty()) return

        val backlogTasks = incompleteTasks.map { task ->
            task.copy(
                date = toDate.toString(),
                isBacklog = true,
                originalDate = if (task.isBacklog) task.originalDate else task.date
            )
        }

        taskDao.updateTasks(backlogTasks)
        debugLog(
            "Backlog movement: moved ${backlogTasks.size} incomplete tasks " +
                "from $fromDate to $toDate"
        )
    }

    private fun debugLog(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message)
        }
    }

    companion object {
        private const val TAG = "RoutineRepository"
        private const val PREFERENCES_NAME = "routine_tracker_preferences"
        private const val KEY_LAST_BACKLOG_DATE = "last_backlog_date"
        private const val REQUIRED_WEEKLY_SELECTIONS = 3
        private val BACKLOG_CHECK_TIME: LocalTime = LocalTime.of(7, 0)

        @Volatile
        private var instance: RoutineRepository? = null

        fun getInstance(context: Context): RoutineRepository =
            instance ?: synchronized(this) {
                instance ?: RoutineRepository(context).also { instance = it }
            }
    }
}
