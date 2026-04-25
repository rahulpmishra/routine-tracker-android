package com.example.routinetracker.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["date"]),
        Index(value = ["originalDate"]),
        Index(value = ["date", "title", "isBacklog", "originalDate"], unique = true)
    ]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val date: String,
    val isCompleted: Boolean,
    val isBacklog: Boolean,
    val originalDate: String,
    val sortOrder: Int
)
