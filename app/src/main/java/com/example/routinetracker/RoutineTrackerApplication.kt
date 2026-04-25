package com.example.routinetracker

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.example.routinetracker.worker.BacklogScheduler

class RoutineTrackerApplication : Application(), Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) Log.DEBUG else Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        BacklogScheduler.schedule(this)
    }
}
