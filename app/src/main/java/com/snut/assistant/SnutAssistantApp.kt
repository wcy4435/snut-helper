package com.snut.assistant

import android.app.Application
import com.snut.assistant.notification.NotificationHelper
import com.snut.assistant.worker.SyncWorker

class SnutAssistantApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        SyncWorker.enqueuePeriodic(this)
    }
}
