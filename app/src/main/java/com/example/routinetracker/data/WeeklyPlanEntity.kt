package com.example.routinetracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.LocalDate

@Entity(tableName = "weekly_plans")
data class WeeklyPlanEntity(
    @PrimaryKey val weekStartDate: String,
    val selectedDaysCsv: String
) {
    fun selectedDayValues(): List<Int> =
        selectedDaysCsv.split(",")
            .mapNotNull { it.toIntOrNull() }
            .filter { it in DayOfWeek.MONDAY.value..DayOfWeek.SUNDAY.value }

    companion object {
        fun from(weekStartDate: LocalDate, selectedDayValues: List<Int>): WeeklyPlanEntity =
            WeeklyPlanEntity(
                weekStartDate = weekStartDate.toString(),
                selectedDaysCsv = selectedDayValues.joinToString(",")
            )
    }
}
