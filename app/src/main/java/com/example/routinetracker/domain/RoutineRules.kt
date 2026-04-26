package com.example.routinetracker.domain

import com.example.routinetracker.data.TaskEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.temporal.TemporalAdjusters

object RoutineRules {
    val startDate: LocalDate = LocalDate.of(2026, Month.APRIL, 15)
    val endDate: LocalDate = LocalDate.of(2026, Month.MAY, 13)

    private val everyTenthDayDates = setOf(
        LocalDate.of(2026, Month.APRIL, 24),
        LocalDate.of(2026, Month.MAY, 4),
        LocalDate.of(2026, Month.MAY, 13)
    )

    private val dailyTasks = listOf(
        TaskTemplate("study", "Study (5 hours fixed)", 10),
        TaskTemplate("dsa", "DSA (2 problems)", 20),
        TaskTemplate("sql", "SQL (2-4 questions)", 30),
        TaskTemplate("job_applications", "Job applications", 40),
        TaskTemplate("reading", "Reading (30 min)", 50),
        TaskTemplate("typing", "Typing (10 min)", 60),
        TaskTemplate("reflection", "Reflection (log + video)", 70),
        TaskTemplate("spoken_english_practice", "Spoken English practice (1 hour)", 75)
    )

    private val sundayTasks = listOf(
        TaskTemplate("ml_interview_practice", "ML interview practice", 110),
        TaskTemplate("mock_interview", "Mock interview", 120),
        TaskTemplate("weekly_planning", "Weekly planning", 130),
        TaskTemplate("revision_hours", "Revision (3-4 hours)", 140),
        TaskTemplate("revision_completed", "Revision completed", 150),
        TaskTemplate("next_week_targets", "Next week targets planned", 160)
    )

    private val saturdayTasks = listOf(
        TaskTemplate("saturday_ml_interview_practice", "ML interview practice", 110)
    )

    private val mondayFridayTasks = listOf(
        TaskTemplate("apply_hair_oil", "Apply Hair Oil", 80)
    )

    private val tuesdaySaturdayTasks = listOf(
        TaskTemplate("do_pooja", "Do Pooja", 85)
    )

    private val socialTasks = listOf(
        TaskTemplate("update_linkedin", "Update LinkedIn & job platforms", 210),
        TaskTemplate("engage_recruiters", "Engage with recruiters", 220),
        TaskTemplate("improve_profile_visibility", "Improve profile visibility", 230)
    )

    private val firstSelectedDayAnalysis = listOf(
        TaskTemplate(
            "analyze_saturday_ml_practice",
            "Analyze Saturday ML interview practice (previous week)",
            240
        ),
        TaskTemplate("improve_day_1_weak_areas", "Identify weak areas and improve", 250)
    )

    private val secondSelectedDayAnalysis = listOf(
        TaskTemplate(
            "analyze_sunday_ml_practice",
            "Analyze Sunday ML interview practice (previous week)",
            240
        ),
        TaskTemplate("improve_day_2_weak_areas", "Identify weak areas and improve", 250)
    )

    private val thirdSelectedDayAnalysis = listOf(
        TaskTemplate(
            "analyze_sunday_mock_interview",
            "Analyze Sunday Mock Interview (previous week)",
            240
        ),
        TaskTemplate("improve_day_3_weak_areas", "Identify weak areas and improve", 250)
    )

    private val callTask = TaskTemplate("call_one_person", "Call one person", 300)

    private val weeklyTaskKeys = (
        socialTasks +
            firstSelectedDayAnalysis +
            secondSelectedDayAnalysis +
            thirdSelectedDayAnalysis
        ).map { it.key }.distinct()

    fun isInRange(date: LocalDate): Boolean =
        !date.isBefore(startDate) && !date.isAfter(endDate)

    fun clampToRange(date: LocalDate): LocalDate = when {
        date.isBefore(startDate) -> startDate
        date.isAfter(endDate) -> endDate
        else -> date
    }

    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun selectableWeekDays(): List<DayOfWeek> = listOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
        DayOfWeek.SATURDAY,
        DayOfWeek.SUNDAY
    )

    fun templatesFor(date: LocalDate, selectedDayValues: List<Int>): List<TaskTemplate> {
        if (!isInRange(date)) return emptyList()

        val templates = mutableListOf<TaskTemplate>()
        templates += dailyTasks

        if (date.dayOfWeek == DayOfWeek.MONDAY || date.dayOfWeek == DayOfWeek.FRIDAY) {
            templates += mondayFridayTasks
        }

        if (date.dayOfWeek == DayOfWeek.TUESDAY || date.dayOfWeek == DayOfWeek.SATURDAY) {
            templates += tuesdaySaturdayTasks
        }

        if (date.dayOfWeek == DayOfWeek.SATURDAY) {
            templates += saturdayTasks
        }

        if (date.dayOfWeek == DayOfWeek.SUNDAY) {
            templates += sundayTasks
        }

        val orderedSelectedDays = selectedDayValues
            .distinct()
            .filter { it in DayOfWeek.MONDAY.value..DayOfWeek.SUNDAY.value }
            .sorted()
        val selectedIndex = orderedSelectedDays.indexOf(date.dayOfWeek.value)

        if (selectedIndex >= 0) {
            templates += socialTasks
            templates += when (selectedIndex) {
                0 -> firstSelectedDayAnalysis
                1 -> secondSelectedDayAnalysis
                else -> thirdSelectedDayAnalysis
            }
        }

        if (date in everyTenthDayDates) {
            templates += callTask
        }

        return templates.sortedBy { it.sortOrder }
    }

    fun taskEntityFor(date: LocalDate, template: TaskTemplate): TaskEntity =
        TaskEntity(
            id = taskId(date, template.key),
            title = template.title,
            date = date.toString(),
            isCompleted = false,
            isBacklog = false,
            originalDate = date.toString(),
            sortOrder = template.sortOrder
        )

    fun weeklyTaskIdsForWeek(weekStart: LocalDate): List<String> =
        (0L..6L).flatMap { offset ->
            val date = weekStart.plusDays(offset)
            weeklyTaskKeys.map { taskId(date, it) }
        }

    private fun taskId(date: LocalDate, key: String): String = "task:$date:$key"
}

data class TaskTemplate(
    val key: String,
    val title: String,
    val sortOrder: Int
)
