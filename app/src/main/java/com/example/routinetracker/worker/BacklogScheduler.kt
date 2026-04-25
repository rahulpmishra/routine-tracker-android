package com.example.routinetracker.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object BacklogScheduler {
    private const val WORK_NAME = "daily_backlog_rollover"
    private val runTime = LocalTime.of(7, 0)

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<BacklogWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayUntilNextRun(), TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    private fun delayUntilNextRun(now: LocalDateTime = LocalDateTime.now()): Long {
        var nextRun = now.toLocalDate().atTime(runTime)
        if (!now.isBefore(nextRun)) {
            nextRun = nextRun.plusDays(1)
        }
        return Duration.between(now, nextRun).toMillis().coerceAtLeast(0L)
    }
}
