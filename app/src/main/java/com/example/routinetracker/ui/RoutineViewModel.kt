package com.example.routinetracker.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.routinetracker.BuildConfig
import com.example.routinetracker.data.RoutineRepository
import com.example.routinetracker.data.TaskEntity
import com.example.routinetracker.data.WeeklyPlanEntity
import com.example.routinetracker.domain.RoutineRules
import com.example.routinetracker.worker.BacklogScheduler
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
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
    private val selectedDate = MutableStateFlow(RoutineRules.clampToRange(LocalDate.now()))

    val uiState: StateFlow<RoutineUiState> = selectedDate
        .flatMapLatest { date ->
            flow {
                repository.ensureTasksForDate(date)
                val weekStart = RoutineRules.weekStart(date)
                emitAll(
                    combine(
                        repository.observeTasksForDate(date),
                        repository.observeWeeklyPlan(weekStart)
                    ) { tasks, weeklyPlan ->
                        RoutineUiState.from(
                            selectedDate = date,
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
            initialValue = RoutineUiState.from(selectedDate.value, emptyList(), null)
        )

    init {
        viewModelScope.launch {
            repository.runBacklogRolloverIfDue()
            repository.ensureTasksForDate(selectedDate.value)
        }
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
        viewModelScope.launch {
            repository.updateTaskCompletion(taskId, isCompleted)
        }
    }

    fun saveWeeklyPlan(selectedDayValues: Set<Int>) {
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

        val nextDate = RoutineRules.clampToRange(selectedDate.value.plusDays(1))
        viewModelScope.launch {
            repository.runBacklogRolloverIfDue(
                currentDate = nextDate,
                currentTime = LocalTime.of(7, 0)
            )
            repository.ensureTasksForDate(nextDate)
            selectedDate.value = nextDate
            Log.d(TAG, "Simulated next day: $nextDate")
        }
    }

    fun forceRunBacklogWorkerForDebug() {
        if (!BuildConfig.DEBUG) return

        BacklogScheduler.runOnce(getApplication())
        Log.d(TAG, "Requested one-time backlog worker run")
    }

    companion object {
        private const val TAG = "RoutineViewModel"
    }
}

data class RoutineUiState(
    val selectedDate: LocalDate,
    val weekStart: LocalDate,
    val tasks: List<TaskEntity>,
    val weeklyPlan: WeeklyPlanEntity?,
    val completedCount: Int,
    val pendingCount: Int,
    val canGoPrevious: Boolean,
    val canGoNext: Boolean,
    val showWeeklySelector: Boolean
) {
    val backlogTasks: List<TaskEntity> = tasks.filter { it.isBacklog }
    val todayTasks: List<TaskEntity> = tasks.filterNot { it.isBacklog }

    companion object {
        fun from(
            selectedDate: LocalDate,
            tasks: List<TaskEntity>,
            weeklyPlan: WeeklyPlanEntity?
        ): RoutineUiState {
            val completedCount = tasks.count { it.isCompleted }
            val pendingCount = tasks.size - completedCount

            return RoutineUiState(
                selectedDate = selectedDate,
                weekStart = RoutineRules.weekStart(selectedDate),
                tasks = tasks,
                weeklyPlan = weeklyPlan,
                completedCount = completedCount,
                pendingCount = pendingCount,
                canGoPrevious = selectedDate.isAfter(RoutineRules.startDate),
                canGoNext = selectedDate.isBefore(RoutineRules.endDate),
                showWeeklySelector = selectedDate.dayOfWeek == DayOfWeek.MONDAY &&
                    RoutineRules.isInRange(selectedDate)
            )
        }
    }
}
