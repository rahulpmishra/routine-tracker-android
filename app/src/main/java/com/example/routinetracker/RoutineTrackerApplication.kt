package com.example.routinetracker

import android.app.Application
import com.example.routinetracker.worker.BacklogScheduler

class RoutineTrackerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        BacklogScheduler.schedule(this)
    }
}
