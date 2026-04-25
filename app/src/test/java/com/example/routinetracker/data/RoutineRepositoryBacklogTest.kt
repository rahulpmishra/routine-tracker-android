package com.example.routinetracker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.routinetracker.testutil.taskFixture
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.LocalTime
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
class RoutineRepositoryBacklogTest {
    private lateinit var context: Context
    private lateinit var database: RoutineDatabase
    private lateinit var taskDao: TaskDao
    private lateinit var repository: RoutineRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, RoutineDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        taskDao = database.taskDao()
        repository = RoutineRepository(
            database = database,
            preferences = context.getSharedPreferences(
                "backlog-test-${System.nanoTime()}",
                Context.MODE_PRIVATE
            )
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun runBacklogRolloverIfDue_movesPreviousDayIncompleteTasksToCurrentDateBacklog() = runTest {
        val previousDate = LocalDate.of(2026, 4, 15)
        val currentDate = LocalDate.of(2026, 4, 16)

        taskDao.insertTasks(
            listOf(
                taskFixture(id = "incomplete", title = "Reading", date = previousDate),
                taskFixture(id = "complete", title = "Study", date = previousDate, isCompleted = true)
            )
        )

        repository.runBacklogRolloverIfDue(
            currentDate = currentDate,
            currentTime = LocalTime.of(7, 0)
        )

        val previousDateTasks = taskDao.observeTasksForDate(previousDate.toString()).first()
        val currentDateTasks = taskDao.observeTasksForDate(currentDate.toString()).first()

        assertThat(previousDateTasks.map { it.id }).containsExactly("complete")
        assertThat(currentDateTasks).hasSize(1)
        assertThat(currentDateTasks.single()).isEqualTo(
            taskFixture(
                id = "incomplete",
                title = "Reading",
                date = currentDate,
                isBacklog = true,
                originalDate = previousDate
            )
        )
    }

    @Test
    fun runBacklogRolloverIfDue_doesNotDuplicateWhenRunTwiceForSameDate() = runTest {
        val previousDate = LocalDate.of(2026, 4, 15)
        val currentDate = LocalDate.of(2026, 4, 16)

        taskDao.insertTasks(
            listOf(taskFixture(id = "incomplete", title = "Reading", date = previousDate))
        )

        repeat(2) {
            repository.runBacklogRolloverIfDue(
                currentDate = currentDate,
                currentTime = LocalTime.of(7, 0)
            )
        }

        val currentDateTasks = taskDao.observeTasksForDate(currentDate.toString()).first()

        assertThat(currentDateTasks.map { it.id }).containsExactly("incomplete")
        assertThat(currentDateTasks.single().isBacklog).isTrue()
    }
}
