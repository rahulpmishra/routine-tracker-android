package com.example.routinetracker.domain

import com.google.common.truth.Truth.assertThat
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Test

class RoutineRulesTest {
    @Test
    fun dailyTasks_areGeneratedForEveryDateInRoutineRange() {
        val dailyTaskKeys = listOf(
            "study",
            "dsa",
            "sql",
            "job_applications",
            "reading",
            "typing",
            "reflection"
        )

        eachRoutineDate().forEach { date ->
            val keys = RoutineRules.templatesFor(date, selectedDayValues = emptyList()).map { it.key }

            assertThat(keys).containsAtLeastElementsIn(dailyTaskKeys)
        }
    }

    @Test
    fun sundayTasks_appearOnlyOnSunday() {
        val sundayTaskKeys = listOf(
            "ml_interview_practice",
            "mock_interview",
            "weekly_planning",
            "revision_hours",
            "revision_completed",
            "next_week_targets"
        )

        eachRoutineDate().forEach { date ->
            val keys = RoutineRules.templatesFor(date, selectedDayValues = emptyList()).map { it.key }

            if (date.dayOfWeek == DayOfWeek.SUNDAY) {
                assertThat(keys).containsAtLeastElementsIn(sundayTaskKeys)
            } else {
                assertThat(keys).containsNoneIn(sundayTaskKeys)
            }
        }
    }

    @Test
    fun tenthDayTasks_areGeneratedOnlyForConfiguredDates() {
        val configuredDates = setOf(
            LocalDate.of(2026, 4, 24),
            LocalDate.of(2026, 5, 4),
            LocalDate.of(2026, 5, 13)
        )

        eachRoutineDate().forEach { date ->
            val keys = RoutineRules.templatesFor(date, selectedDayValues = emptyList()).map { it.key }

            if (date in configuredDates) {
                assertThat(keys).contains("call_one_person")
            } else {
                assertThat(keys).doesNotContain("call_one_person")
            }
        }
    }

    @Test
    fun selectedDays_mapDayOneDayTwoAndDayThreeAnalysisTasksBySelectedOrder() {
        val selectedDays = listOf(
            DayOfWeek.TUESDAY.value,
            DayOfWeek.THURSDAY.value,
            DayOfWeek.SATURDAY.value
        )

        val dayOneKeys = RoutineRules.templatesFor(
            date = LocalDate.of(2026, 4, 21),
            selectedDayValues = selectedDays
        ).map { it.key }
        val dayTwoKeys = RoutineRules.templatesFor(
            date = LocalDate.of(2026, 4, 23),
            selectedDayValues = selectedDays
        ).map { it.key }
        val dayThreeKeys = RoutineRules.templatesFor(
            date = LocalDate.of(2026, 4, 25),
            selectedDayValues = selectedDays
        ).map { it.key }
        val unselectedDayKeys = RoutineRules.templatesFor(
            date = LocalDate.of(2026, 4, 22),
            selectedDayValues = selectedDays
        ).map { it.key }

        val socialTaskKeys = listOf(
            "update_linkedin",
            "engage_recruiters",
            "improve_profile_visibility"
        )

        assertThat(dayOneKeys).containsAtLeastElementsIn(socialTaskKeys)
        assertThat(dayOneKeys).contains("analyze_saturday_ml_practice")
        assertThat(dayOneKeys).contains("improve_day_1_weak_areas")

        assertThat(dayTwoKeys).containsAtLeastElementsIn(socialTaskKeys)
        assertThat(dayTwoKeys).contains("analyze_sunday_ml_practice")
        assertThat(dayTwoKeys).contains("improve_day_2_weak_areas")

        assertThat(dayThreeKeys).containsAtLeastElementsIn(socialTaskKeys)
        assertThat(dayThreeKeys).contains("analyze_sunday_mock_interview")
        assertThat(dayThreeKeys).contains("improve_day_3_weak_areas")

        assertThat(unselectedDayKeys).containsNoneIn(socialTaskKeys)
        assertThat(unselectedDayKeys).containsNoneOf(
            "analyze_saturday_ml_practice",
            "analyze_sunday_ml_practice",
            "analyze_sunday_mock_interview"
        )
    }

    private fun eachRoutineDate(): List<LocalDate> =
        generateSequence(RoutineRules.startDate) { date ->
            date.plusDays(1).takeIf { !it.isAfter(RoutineRules.endDate) }
        }.toList()
}
