package com.diolog.tracker

import android.app.Application
import com.diolog.tracker.notifications.NotificationHelper
import com.diolog.tracker.notifications.ReminderWorker

class DioLogApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        ReminderWorker.scheduleDaily(this)
    }
}
