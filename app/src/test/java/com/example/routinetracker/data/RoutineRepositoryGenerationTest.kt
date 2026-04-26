package com.example.routinetracker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
class RoutineRepositoryGenerationTest {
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
                "generation-test-${System.nanoTime()}",
                Context.MODE_PRIVATE
            )
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun ensureTasksForDate_generatesTasksOnlyOnceForTheSameDate() = runTest {
        val date = LocalDate.of(2026, 4, 21)

        repository.ensureTasksForDate(date)
        repository.ensureTasksForDate(date)

        val tasks = taskDao.observeTasksForDate(date.toString()).first()

        assertThat(tasks.map { it.title }).containsAtLeast(
            "Spoken English practice (1 hour)",
            "Do Pooja"
        )
        assertThat(tasks).hasSize(9)
        assertThat(tasks.map { it.id }.distinct()).hasSize(tasks.size)
    }
}
