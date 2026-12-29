package com.batterypilot.app

import android.app.Application
import com.batterypilot.app.di.AppContainer

class BatteryPilotApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.ensureChannels()
        container.scheduleMaintenanceWork()
    }
}
