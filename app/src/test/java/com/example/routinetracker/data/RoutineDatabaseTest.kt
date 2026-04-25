package com.example.routinetracker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.routinetracker.testutil.taskFixture
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class RoutineDatabaseTest {
    private lateinit var database: RoutineDatabase
    private lateinit var taskDao: TaskDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, RoutineDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        taskDao = database.taskDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertTasks_fetchesOnlyTasksForRequestedDate() = runTest {
        val date = LocalDate.of(2026, 4, 21)
        val otherDate = date.plusDays(1)

        taskDao.insertTasks(
            listOf(
                taskFixture(id = "study", title = "Study", date = date),
                taskFixture(id = "dsa", title = "DSA", date = date, sortOrder = 20),
                taskFixture(id = "reading", title = "Reading", date = otherDate)
            )
        )

        val tasks = taskDao.observeTasksForDate(date.toString()).first()

        assertThat(tasks.map { it.title }).containsExactly("Study", "DSA").inOrder()
    }

    @Test
    fun insertDuplicateTasks_ignoresDuplicatePrimaryKeys() = runTest {
        val date = LocalDate.of(2026, 4, 22)
        val task = taskFixture(id = "same-task", title = "Study", date = date)

        taskDao.insertTasks(listOf(task))
        taskDao.insertTasks(listOf(task.copy(title = "Changed title")))

        val tasks = taskDao.observeTasksForDate(date.toString()).first()

        assertThat(tasks).hasSize(1)
        assertThat(tasks.single().title).isEqualTo("Study")
    }

    @Test
    fun fetchByDate_returnsBacklogTasksForThatDate() = runTest {
        val originalDate = LocalDate.of(2026, 4, 21)
        val date = originalDate.plusDays(1)

        taskDao.insertTasks(
            listOf(
                taskFixture(id = "backlog", title = "Reading", date = date, isBacklog = true, originalDate = originalDate),
                taskFixture(id = "today", title = "Study", date = date, isBacklog = false)
            )
        )

        val tasks = taskDao.observeTasksForDate(date.toString()).first()
        val backlogTasks = tasks.filter { it.isBacklog }

        assertThat(backlogTasks).hasSize(1)
        assertThat(backlogTasks.single().originalDate).isEqualTo(originalDate.toString())
        assertThat(backlogTasks.single().title).isEqualTo("Reading")
    }

    @Test
    fun updateCompletion_togglesTaskCompletionState() = runTest {
        val date = LocalDate.of(2026, 4, 23)
        val task = taskFixture(id = "typing", title = "Typing", date = date)

        taskDao.insertTasks(listOf(task))
        taskDao.updateCompletion(task.id, isCompleted = true)

        val updatedTask = taskDao.observeTasksForDate(date.toString()).first().single()

        assertThat(updatedTask.isCompleted).isTrue()
    }
}
