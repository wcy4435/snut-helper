package com.snut.assistant.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.SessionStore
import com.snut.assistant.widget.TodayCourseWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_WIDGET_REFRESH, false)) {
            val pending = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    TodayCourseWidgetProvider.updateAllWidgets(appCtx)
                    val courses = AppDatabase.getInstance(appCtx).courseDao().getAll()
                    PersistentNextClassNotifier.sync(appCtx, courses)
                } finally {
                    pending.finish()
                }
            }
            return
        }

        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val content = intent.getStringExtra(EXTRA_CONTENT) ?: return
        val channelId = intent.getStringExtra(EXTRA_CHANNEL) ?: NotificationHelper.CHANNEL_HOMEWORK
        val id = intent.getIntExtra(EXTRA_ID, title.hashCode())
        val assignmentId = intent.getStringExtra(EXTRA_ASSIGNMENT_ID)

        if (assignmentId.isNullOrBlank()) {
            NotificationHelper.showNotification(context, channelId, id, title, content)
            return
        }

        // Double-check live DB & ignored list so completed/ignored homework NEVER fires stale alarms
        val pending = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = SessionStore(appCtx)
                if (assignmentId in store.ignoredAssignmentIds) return@launch
                val hw = AppDatabase.getInstance(appCtx).assignmentDao().getById(assignmentId)
                if (hw == null || hw.isSubmitted) return@launch
                NotificationHelper.showNotification(appCtx, channelId, id, title, content)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_CONTENT = "extra_content"
        const val EXTRA_CHANNEL = "extra_channel"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_ASSIGNMENT_ID = "extra_assignment_id"
        const val EXTRA_WIDGET_REFRESH = "extra_widget_refresh"
    }
}
