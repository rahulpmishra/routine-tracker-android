package com.example.routinetracker.testutil

import com.example.routinetracker.data.TaskEntity
import java.time.LocalDate

fun taskFixture(
    id: String,
    title: String = "Task $id",
    date: LocalDate,
    isCompleted: Boolean = false,
    isBacklog: Boolean = false,
    originalDate: LocalDate = date,
    sortOrder: Int = 10
): TaskEntity =
    TaskEntity(
        id = id,
        title = title,
        date = date.toString(),
        isCompleted = isCompleted,
        isBacklog = isBacklog,
        originalDate = originalDate.toString(),
        sortOrder = sortOrder
    )
