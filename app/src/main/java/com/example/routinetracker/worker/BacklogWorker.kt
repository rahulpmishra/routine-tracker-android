package com.example.routinetracker.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.routinetracker.BuildConfig
import com.example.routinetracker.data.RoutineRepository

class BacklogWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result =
        runCatching {
            debugLog("Backlog worker started")
            val repository = RoutineRepository.getInstance(applicationContext)
            if (inputData.getBoolean(KEY_FORCE_CURRENT_DAY, false)) {
                repository.forceRunBacklogForDate(repository.getAppCurrentDate())
            } else {
                repository.processAppDayIfNeeded()
            }
        }.fold(
            onSuccess = {
                debugLog("Backlog worker completed")
                Result.success()
            },
            onFailure = { throwable ->
                debugLog("Backlog worker failed: ${throwable.message}", throwable)
                Result.retry()
            }
        )

    private fun debugLog(message: String, throwable: Throwable? = null) {
        if (!BuildConfig.DEBUG) return

        if (throwable == null) {
            Log.d(TAG, message)
        } else {
            Log.e(TAG, message, throwable)
        }
    }

    companion object {
        const val KEY_FORCE_CURRENT_DAY = "force_current_day"
        private const val TAG = "BacklogWorker"
    }
}
