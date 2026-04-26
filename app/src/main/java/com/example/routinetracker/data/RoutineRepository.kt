package com.example.routinetracker.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.routinetracker.BuildConfig
import com.example.routinetracker.domain.RoutineRules
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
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

    fun getAppCurrentDate(): LocalDate =
        getAppCurrentDate(LocalDateTime.now())

    internal fun getAppCurrentDate(now: LocalDateTime): LocalDate {
        val today = now.toLocalDate()

        return if (now.hour < APP_DAY_START_HOUR) {
            today.minusDays(1)
        } else {
            today
        }
    }

    suspend fun ensureTasksForDate(date: LocalDate) {
        if (!RoutineRules.isInRange(date)) return

        if (taskDao.activeTaskCountForDate(date.toString()) > 0) {
            debugLog("Task generation skipped for $date: active tasks already exist")
            return
        }

        insertMissingRoutineTasksForDate(date)
    }

    private suspend fun insertMissingRoutineTasksForDate(date: LocalDate) {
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

    suspend fun processAppDayIfNeeded(appDate: LocalDate = getAppCurrentDate()) {
        val currentDate = RoutineRules.clampToRange(appDate)
        if (!RoutineRules.isInRange(currentDate)) return

        val lastProcessedDate = getLastProcessedAppDate()
        if (lastProcessedDate == currentDate) {
            ensureTasksForDate(currentDate)
            return
        }

        val firstDateToProcess = when {
            lastProcessedDate == null -> currentDate
            lastProcessedDate.isBefore(currentDate) -> lastProcessedDate.plusDays(1)
            else -> currentDate
        }

        var dateToProcess = firstDateToProcess
        while (!dateToProcess.isAfter(currentDate)) {
            val previousDate = dateToProcess.minusDays(1)
            if (RoutineRules.isInRange(previousDate)) {
                moveIncompleteTasksToBacklog(previousDate, dateToProcess)
            }
            ensureTasksForDate(dateToProcess)
            dateToProcess = dateToProcess.plusDays(1)
        }

        saveLastProcessedAppDate(currentDate)
        debugLog("Processed app day change: $lastProcessedDate -> $currentDate")
    }

    suspend fun forceRunBacklogForDate(appDate: LocalDate) {
        val currentDate = RoutineRules.clampToRange(appDate)
        val previousDate = currentDate.minusDays(1)

        if (!RoutineRules.isInRange(currentDate) || !RoutineRules.isInRange(previousDate)) return

        moveIncompleteTasksToBacklog(previousDate, currentDate)
        debugLog("Force-ran backlog for app date: $currentDate")
    }

    suspend fun runBacklogRolloverIfDue(
        currentDate: LocalDate = getAppCurrentDate(),
        @Suppress("UNUSED_PARAMETER") currentTime: LocalTime? = null
    ) {
        val appDate = RoutineRules.clampToRange(currentDate)
        if (!RoutineRules.isInRange(appDate)) return

        val lastProcessedDate = getLastProcessedAppDate()
        if (lastProcessedDate == appDate) return

        val previousDate = appDate.minusDays(1)
        if (RoutineRules.isInRange(previousDate)) {
            moveIncompleteTasksToBacklog(previousDate, appDate)
        }
        saveLastProcessedAppDate(appDate)
    }

    private suspend fun reconcileWeeklyTasks(weekStart: LocalDate) {
        (0L..6L).forEach { offset ->
            insertMissingRoutineTasksForDate(weekStart.plusDays(offset))
        }
    }

    private suspend fun moveIncompleteTasksToBacklog(fromDate: LocalDate, toDate: LocalDate) {
        val activeBacklogCopies = taskDao.incompleteActiveTasksForDate(fromDate.toString())
            .map { task -> task.toBacklogCopy(toDate, originalDate = fromDate.toString()) }
        val carriedBacklogCopies = taskDao.incompleteBacklogTasksForDate(fromDate.toString())
            .map { task -> task.toBacklogCopy(toDate, originalDate = task.originalDate) }
        val backlogTasks = activeBacklogCopies + carriedBacklogCopies

        if (backlogTasks.isEmpty()) return

        taskDao.insertTasks(backlogTasks)
        debugLog(
            "Backlog movement: copied ${backlogTasks.size} incomplete tasks " +
                "from $fromDate to $toDate"
        )
    }

    private fun TaskEntity.toBacklogCopy(toDate: LocalDate, originalDate: String): TaskEntity =
        copy(
            id = "backlog:$toDate:$id",
            date = toDate.toString(),
            isCompleted = false,
            isBacklog = true,
            originalDate = originalDate
        )

    private fun getLastProcessedAppDate(): LocalDate? {
        val storedDate = preferences.getString(KEY_LAST_PROCESSED_APP_DATE, null)
            ?: preferences.getString(KEY_LAST_BACKLOG_DATE, null)
            ?: return null

        return runCatching { LocalDate.parse(storedDate) }.getOrNull()
    }

    private fun saveLastProcessedAppDate(date: LocalDate) {
        preferences.edit()
            .putString(KEY_LAST_PROCESSED_APP_DATE, date.toString())
            .putString(KEY_LAST_BACKLOG_DATE, date.toString())
            .apply()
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
        private const val KEY_LAST_PROCESSED_APP_DATE = "last_processed_app_date"
        private const val REQUIRED_WEEKLY_SELECTIONS = 3
        private const val APP_DAY_START_HOUR = 8

        @Volatile
        private var instance: RoutineRepository? = null

        fun getInstance(context: Context): RoutineRepository =
            instance ?: synchronized(this) {
                instance ?: RoutineRepository(context).also { instance = it }
            }
    }
}
