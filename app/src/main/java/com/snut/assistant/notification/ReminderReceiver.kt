package com.snut.assistant.notification

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.SessionStore
import com.snut.assistant.data.SnutScheduleClock
import com.snut.assistant.data.WeekUtils
import com.snut.assistant.widget.TodayCourseWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val autoMuteAction = intent.getStringExtra(EXTRA_AUTO_MUTE_ACTION)
        if (!autoMuteAction.isNullOrBlank()) {
            val pending = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    handleAutoMuteAction(appCtx, autoMuteAction)
                } finally {
                    pending.finish()
                }
            }
            return
        }

        val markPickedId = intent.getStringExtra(EXTRA_MARK_PICKED_ID)
        if (!markPickedId.isNullOrBlank()) {
            val pending = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    com.snut.assistant.data.PickupCodeHelper.markPickedUp(appCtx, markPickedId)
                    val courses = AppDatabase.getInstance(appCtx).courseDao().getAll()
                    PersistentNextClassNotifier.sync(appCtx, courses)
                } finally {
                    pending.finish()
                }
            }
            return
        }

        if (intent.getBooleanExtra(EXTRA_DISABLE_LIVE, false)) {
            val appCtx = context.applicationContext
            val store = SessionStore(appCtx)
            val islandOnly = intent.getBooleanExtra(EXTRA_DISABLE_ISLAND_ONLY, false)
            if (islandOnly) {
                store.liveIslandEnabled = false
            } else {
                store.persistentNextClassNotice = false
            }
            if (!store.liveIslandEnabled && !store.persistentNextClassNotice) {
                PersistentNextClassNotifier.cancel(appCtx)
            } else {
                PersistentNextClassNotifier.syncFromDb(appCtx)
            }
            return
        }

        if (intent.getBooleanExtra(EXTRA_LIVE_TICK, false)) {
            val pending = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    PersistentNextClassNotifier.advancePickupCycle(appCtx)
                    val courses = AppDatabase.getInstance(appCtx).courseDao().getAll()
                    PersistentNextClassNotifier.sync(appCtx, courses)
                } finally {
                    pending.finish()
                }
            }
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

        val isCourseReminder = !intent.getStringExtra(EXTRA_COURSE_NAME).isNullOrBlank() ||
            title.startsWith("上课提醒：")
        if (isCourseReminder && assignmentId.isNullOrBlank()) {
            val expectedCourseName = intent.getStringExtra(EXTRA_COURSE_NAME)?.trim()
                ?: title.removePrefix("上课提醒：").trim()
            val expectedStartSec = intent.getIntExtra(EXTRA_COURSE_START_SECTION, 0)
            val pending = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val store = SessionStore(appCtx)
                    val curWeek = store.currentTeachingWeek
                    val todayIso = todayIsoDayOfWeek()
                    val courses = AppDatabase.getInstance(appCtx).courseDao().getAll()
                    val stillActiveToday = courses.any { c ->
                        c.dayOfWeek == todayIso &&
                            WeekUtils.isCourseActiveInWeek(c.weeksText, curWeek) &&
                            c.name.trim() == expectedCourseName &&
                            (expectedStartSec <= 0 || c.startSection == expectedStartSec)
                    }
                    if (!stillActiveToday) return@launch
                    markNotified(appCtx, dedupKey)
                    NotificationHelper.showNotification(appCtx, channelId, title.hashCode(), title, content)
                } finally {
                    pending.finish()
                }
            }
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
        const val EXTRA_LIVE_TICK = "extra_live_tick"
        const val EXTRA_DISABLE_LIVE = "extra_disable_live"
        const val EXTRA_DISABLE_ISLAND_ONLY = "extra_disable_island_only"
        const val EXTRA_MARK_PICKED_ID = "extra_mark_picked_id"
        const val EXTRA_AUTO_MUTE_ACTION = "extra_auto_mute_action"
        const val EXTRA_COURSE_NAME = "extra_course_name"
        const val EXTRA_COURSE_DAY = "extra_course_day"
        const val EXTRA_COURSE_START_SECTION = "extra_course_start_section"
        const val ACTION_MUTE = "mute"
        const val ACTION_RESTORE = "restore"
    }

    private fun todayIsoDayOfWeek(): Int = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        else -> 7
    }

    private suspend fun handleAutoMuteAction(context: Context, action: String) {
        val store = SessionStore(context)
        if (!store.autoMuteInClass && action == ACTION_MUTE) return
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val hasDndPolicy = nm == null || nm.isNotificationPolicyAccessGranted

        val cal = Calendar.getInstance()
        val todayIso = todayIsoDayOfWeek()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val curWeek = store.currentTeachingWeek
        val isSummer = store.isSummerSchedule
        val todayActiveCourses = runCatching {
            AppDatabase.getInstance(context).courseDao().getAll()
                .filter { it.dayOfWeek == todayIso && WeekUtils.isCourseActiveInWeek(it.weeksText, curWeek) }
        }.getOrDefault(emptyList())

        try {
            when (action) {
                ACTION_MUTE -> {
                    // Only mute if an active class today is starting soon (within 15 min) or currently in session
                    val hasClassNow = todayActiveCourses.any { c ->
                        val sMin = SnutScheduleClock.slot(c.startSection, isSummer).startMinutesOfDay
                        val eMin = SnutScheduleClock.slot(c.endSection, isSummer).endMinutesOfDay
                        nowMin in (sMin - 15) until eMin
                    }
                    if (!hasClassNow) return
                    if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                        store.autoMuteSavedRingerMode = AudioManager.RINGER_MODE_NORMAL
                        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                        if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL && hasDndPolicy) {
                            audio.ringerMode = AudioManager.RINGER_MODE_SILENT
                        }
                    }
                }
                ACTION_RESTORE -> {
                    // Skip restoring if another active class is in progress or starting within 3 min
                    val stillInOrStartingClass = todayActiveCourses.any { c ->
                        val sMin = SnutScheduleClock.slot(c.startSection, isSummer).startMinutesOfDay
                        val eMin = SnutScheduleClock.slot(c.endSection, isSummer).endMinutesOfDay
                        nowMin in (sMin - 3) until (eMin - 2)
                    }
                    if (stillInOrStartingClass) return
                    val saved = store.autoMuteSavedRingerMode
                    if (saved == AudioManager.RINGER_MODE_NORMAL) {
                        val isMutedOrVibrate = audio.ringerMode == AudioManager.RINGER_MODE_VIBRATE ||
                            audio.ringerMode == AudioManager.RINGER_MODE_SILENT
                        if (isMutedOrVibrate || hasDndPolicy) {
                            audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
                        }
                        store.autoMuteSavedRingerMode = -1
                    }
                    // Keep upcoming 14-day auto-mute alarms topped up automatically
                    if (store.autoMuteInClass) {
                        val allCourses = runCatching { AppDatabase.getInstance(context).courseDao().getAll() }.getOrDefault(emptyList())
                        if (allCourses.isNotEmpty()) {
                            ReminderScheduler.scheduleAutoMuteAlarms(context, allCourses, store)
                        }
                    }
                }
            }
        } catch (_: SecurityException) {
            // Device policy denied ringer change; ignore safely without crashing
        }
    }
}
