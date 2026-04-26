package com.example.routinetracker.worker

import android.content.Context
import android.util.Log
import androidx.work.ExistingWorkPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.workDataOf
import androidx.work.WorkManager
import com.example.routinetracker.BuildConfig
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object BacklogScheduler {
    internal const val WORK_NAME = "daily_backlog_rollover"
    private const val DEBUG_WORK_NAME = "debug_backlog_rollover"
    private const val TAG = "BacklogScheduler"
    private val runTime = LocalTime.of(7, 0)

    fun schedule(context: Context) {
        val initialDelayMillis = calculateInitialDelayMillis()
        val request = PeriodicWorkRequestBuilder<BacklogWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .addTag(WORK_NAME)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )

        debugLog("Scheduled $WORK_NAME with initial delay ${initialDelayMillis}ms")
    }

    fun runOnce(context: Context) {
        val request = OneTimeWorkRequestBuilder<BacklogWorker>()
            .setInputData(workDataOf(BacklogWorker.KEY_FORCE_CURRENT_DAY to true))
            .addTag(DEBUG_WORK_NAME)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            DEBUG_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )

        debugLog("Enqueued one-time $DEBUG_WORK_NAME")
    }

    internal fun calculateInitialDelayMillis(now: LocalDateTime = LocalDateTime.now()): Long {
        var nextRun = now.toLocalDate().atTime(runTime)
        if (!now.isBefore(nextRun)) {
            nextRun = nextRun.plusDays(1)
        }
        return Duration.between(now, nextRun).toMillis().coerceAtLeast(0L)
    }

    private fun debugLog(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message)
        }
    }
}
