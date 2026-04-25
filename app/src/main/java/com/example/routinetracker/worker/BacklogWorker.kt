package com.example.routinetracker.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.routinetracker.data.RoutineRepository

class BacklogWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result =
        runCatching {
            RoutineRepository.getInstance(applicationContext).runBacklogRolloverIfDue()
        }.fold(
            onSuccess = { Result.success() },
            onFailure = { Result.retry() }
        )
}
