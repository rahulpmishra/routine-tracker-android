package com.example.routinetracker.ui

import android.app.Application
import android.app.Activity
import android.os.Bundle
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.routinetracker.BuildConfig
import com.example.routinetracker.data.RoutineRepository
import com.example.routinetracker.data.TaskEntity
import com.example.routinetracker.data.WeeklyPlanEntity
import com.example.routinetracker.domain.RoutineRules
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RoutineViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RoutineRepository.getInstance(application)
    private val app = application
    private val initialAppDate = RoutineRules.clampToRange(repository.getAppCurrentDate())
    private val appCurrentDate = MutableStateFlow(initialAppDate)
    private val selectedDate = MutableStateFlow(initialAppDate)
    private val refreshSignal = MutableStateFlow(0)
    private val activityLifecycleCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityResumed(activity: Activity) {
            syncAppCurrentDateFromClock()
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    val uiState: StateFlow<RoutineUiState> = combine(
        selectedDate,
        appCurrentDate,
        refreshSignal
    ) { date, currentDate, _ ->
        SelectedDateState(
            selectedDate = date,
            appCurrentDate = currentDate
        )
    }
        .flatMapLatest { dateState ->
            flow {
                val date = dateState.selectedDate
                repository.ensureTasksForDate(date)
                val weekStart = RoutineRules.weekStart(date)
                emitAll(
                    combine(
                        repository.observeTasksForDate(date),
                        repository.observeWeeklyPlan(weekStart)
                    ) { tasks, weeklyPlan ->
                        RoutineUiState.from(
                            selectedDate = date,
                            appCurrentDate = dateState.appCurrentDate,
                            tasks = tasks,
                            weeklyPlan = weeklyPlan
                        )
                    }
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RoutineUiState.from(
                selectedDate = selectedDate.value,
                appCurrentDate = appCurrentDate.value,
                tasks = emptyList(),
                weeklyPlan = null
            )
        )

    init {
        app.registerActivityLifecycleCallbacks(activityLifecycleCallbacks)
        syncAppCurrentDateFromClock(navigateToCurrent = true)
    }

    fun showPreviousDay() {
        val previousDate = selectedDate.value.minusDays(1)
        selectedDate.value = RoutineRules.clampToRange(previousDate)
    }

    fun showNextDay() {
        val nextDate = selectedDate.value.plusDays(1)
        selectedDate.value = RoutineRules.clampToRange(nextDate)
    }

    fun toggleTask(taskId: String, isCompleted: Boolean) {
        if (selectedDate.value != appCurrentDate.value) return

        viewModelScope.launch {
            repository.updateTaskCompletion(taskId, isCompleted)
        }
    }

    fun saveWeeklyPlan(selectedDayValues: Set<Int>) {
        if (selectedDate.value != appCurrentDate.value) return

        viewModelScope.launch {
            repository.saveWeeklyPlan(
                weekStart = RoutineRules.weekStart(selectedDate.value),
                selectedDayValues = selectedDayValues
            )
            repository.ensureTasksForDate(selectedDate.value)
        }
    }

    fun simulateNextDayForDebug() {
        if (!BuildConfig.DEBUG) return

        val nextDate = RoutineRules.clampToRange(appCurrentDate.value.plusDays(1))
        viewModelScope.launch {
            applyAppCurrentDate(nextDate, navigateToCurrent = true)
            Log.d(TAG, "Simulated next day: $nextDate")
        }
    }

    fun forceRunBacklogWorkerForDebug() {
        if (!BuildConfig.DEBUG) return

        viewModelScope.launch {
            val currentDate = appCurrentDate.value
            repository.forceRunBacklogForDate(currentDate)
            refreshSelectedDate()
            Log.d(TAG, "Forced backlog run for app date: $currentDate")
        }
    }

    private fun syncAppCurrentDateFromClock(navigateToCurrent: Boolean = false) {
        val currentDate = RoutineRules.clampToRange(repository.getAppCurrentDate())
        val appDateChanged = currentDate != appCurrentDate.value

        viewModelScope.launch {
            applyAppCurrentDate(
                currentDate = currentDate,
                navigateToCurrent = navigateToCurrent || appDateChanged
            )
        }
    }

    private suspend fun applyAppCurrentDate(
        currentDate: LocalDate,
        navigateToCurrent: Boolean
    ) {
        repository.processAppDayIfNeeded(currentDate)
        appCurrentDate.value = currentDate
        if (navigateToCurrent) {
            selectedDate.value = currentDate
        }
        refreshSelectedDate()
    }

    private fun refreshSelectedDate() {
        refreshSignal.value = refreshSignal.value + 1
    }

    override fun onCleared() {
        app.unregisterActivityLifecycleCallbacks(activityLifecycleCallbacks)
        super.onCleared()
    }

    companion object {
        private const val TAG = "RoutineViewModel"
    }
}

private data class SelectedDateState(
    val selectedDate: LocalDate,
    val appCurrentDate: LocalDate
)

data class RoutineUiState(
    val selectedDate: LocalDate,
    val appCurrentDate: LocalDate,
    val weekStart: LocalDate,
    val tasks: List<TaskEntity>,
    val weeklyPlan: WeeklyPlanEntity?,
    val completedCount: Int,
    val pendingCount: Int,
    val canGoPrevious: Boolean,
    val canGoNext: Boolean,
    val showWeeklySelector: Boolean,
    val isEditable: Boolean
) {
    val backlogTasks: List<TaskEntity> = tasks.filter { it.isBacklog }
    val todayTasks: List<TaskEntity> = tasks.filterNot { it.isBacklog }

    companion object {
        fun from(
            selectedDate: LocalDate,
            appCurrentDate: LocalDate,
            tasks: List<TaskEntity>,
            weeklyPlan: WeeklyPlanEntity?
        ): RoutineUiState {
            val completedCount = tasks.count { it.isCompleted }
            val pendingCount = tasks.size - completedCount
            val isEditable = selectedDate == appCurrentDate

            return RoutineUiState(
                selectedDate = selectedDate,
                appCurrentDate = appCurrentDate,
                weekStart = RoutineRules.weekStart(selectedDate),
                tasks = tasks,
                weeklyPlan = weeklyPlan,
                completedCount = completedCount,
                pendingCount = pendingCount,
                canGoPrevious = selectedDate.isAfter(RoutineRules.startDate),
                canGoNext = selectedDate.isBefore(RoutineRules.endDate),
                showWeeklySelector = selectedDate.dayOfWeek == DayOfWeek.MONDAY &&
                    RoutineRules.isInRange(selectedDate) &&
                    isEditable,
                isEditable = isEditable
            )
        }
    }
}
