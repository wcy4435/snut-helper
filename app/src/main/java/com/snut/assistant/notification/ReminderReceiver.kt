package com.snut.assistant.notification

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.SessionStore
import com.snut.assistant.widget.TodayCourseWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val autoMuteAction = intent.getStringExtra(EXTRA_AUTO_MUTE_ACTION)
        if (!autoMuteAction.isNullOrBlank()) {
            handleAutoMuteAction(context.applicationContext, autoMuteAction)
            return
        }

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
        val todoId = intent.getStringExtra(EXTRA_TODO_ID)

        // 30-minute receiver-side deduplication guard: suppresses stale alarms from older versions
        // or accidental duplicate triggers for the exact same class/homework notification.
        val dedupKey = "$channelId|$title|$content"
        if (isRecentlyNotified(context, dedupKey)) return

        if (!todoId.isNullOrBlank()) {
            val store = SessionStore(context)
            if (!store.notifyTodoReminders) return
            val item = com.snut.assistant.data.TodoStore.getById(context, todoId)
            if (item == null || item.isDone) return
            markNotified(context, dedupKey)
            NotificationHelper.showNotification(context, NotificationHelper.CHANNEL_TODO, id, title, content)
            return
        }

        if (assignmentId.isNullOrBlank()) {
            markNotified(context, dedupKey)
            NotificationHelper.showNotification(context, channelId, title.hashCode(), title, content)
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
                markNotified(appCtx, dedupKey)
                NotificationHelper.showNotification(appCtx, channelId, id, title, content)
            } finally {
                pending.finish()
            }
        }
    }

    private fun isRecentlyNotified(context: Context, key: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREF_DEDUP, Context.MODE_PRIVATE)
        val lastAt = prefs.getLong("dedup_${key.hashCode()}", 0L)
        return lastAt > 0L && (System.currentTimeMillis() - lastAt) < DEDUP_WINDOW_MS
    }

    private fun markNotified(context: Context, key: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREF_DEDUP, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val editor = prefs.edit()
        // Prune expired dedup keys (> 6h old)
        for ((k, v) in prefs.all) {
            if (k.startsWith("dedup_") && v is Long && (now - v) > 6L * 3600_000L) {
                editor.remove(k)
            }
        }
        editor.putLong("dedup_${key.hashCode()}", now).apply()
    }

    companion object {
        private const val PREF_DEDUP = "snut_alarm_registry"
        private const val DEDUP_WINDOW_MS = 30L * 60_000L
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_CONTENT = "extra_content"
        const val EXTRA_CHANNEL = "extra_channel"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_ASSIGNMENT_ID = "extra_assignment_id"
        const val EXTRA_TODO_ID = "extra_todo_id"
        const val EXTRA_WIDGET_REFRESH = "extra_widget_refresh"
        const val EXTRA_AUTO_MUTE_ACTION = "extra_auto_mute_action"
        const val ACTION_MUTE = "mute"
        const val ACTION_RESTORE = "restore"
    }

    private fun handleAutoMuteAction(context: Context, action: String) {
        val store = SessionStore(context)
        if (!store.autoMuteInClass && action == ACTION_MUTE) return
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val hasDndPolicy = nm == null || nm.isNotificationPolicyAccessGranted
        try {
            when (action) {
                ACTION_MUTE -> {
                    if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                        store.autoMuteSavedRingerMode = AudioManager.RINGER_MODE_NORMAL
                        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                    }
                }
                ACTION_RESTORE -> {
                    val saved = store.autoMuteSavedRingerMode
                    if (saved == AudioManager.RINGER_MODE_NORMAL) {
                        if (audio.ringerMode == AudioManager.RINGER_MODE_VIBRATE || hasDndPolicy) {
                            audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
                        }
                        store.autoMuteSavedRingerMode = -1
                    }
                }
            }
        } catch (_: SecurityException) {
            // Device policy denied ringer change; ignore safely without crashing
        }
    }
}
