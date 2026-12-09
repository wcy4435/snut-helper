package com.snut.assistant.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.snut.assistant.MainActivity
import com.snut.assistant.R
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.SessionStore
import com.snut.assistant.data.SnutScheduleClock
import com.snut.assistant.data.TodoStore
import com.snut.assistant.data.WeekUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Optional low-priority silent ongoing notification showing the next class + pending todo summary in the status bar.
 */
object PersistentNextClassNotifier {
    private const val CHANNEL_ID = "snut_ongoing_next_class"
    private const val NOTIF_ID = 9527

    fun syncFromDb(context: Context) {
        val appCtx = context.applicationContext
        val store = SessionStore(appCtx)
        if (!store.persistentNextClassNotice) {
            cancel(appCtx)
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val courses = AppDatabase.getInstance(appCtx).courseDao().getAll()
                sync(appCtx, courses)
            }
        }
    }

    fun sync(context: Context, courses: List<CourseEntity>) {
        val store = SessionStore(context)
        if (!store.persistentNextClassNotice) {
            cancel(context)
            return
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        ensureChannel(context)
        val cal = Calendar.getInstance()
        val todayIso = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
        val week = store.currentTeachingWeek
        val isSummer = store.isSummerSchedule
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val todayRemaining = courses
            .filter { it.dayOfWeek == todayIso && WeekUtils.isCourseActiveInWeek(it.weeksText, week) }
            .sortedBy { it.startSection }
            .filter { SnutScheduleClock.slot(it.endSection, isSummer).endMinutesOfDay > nowMin }

        val (baseTitle, baseText) = if (todayRemaining.isNotEmpty()) {
            val next = todayRemaining.first()
            val startSlot = SnutScheduleClock.slot(next.startSection, isSummer)
            val endSlot = SnutScheduleClock.slot(next.endSection, isSummer)
            val loc = next.location.ifBlank { "地点待定" }
            val teacher = if (next.teacher.isNotBlank()) " · ${next.teacher}" else ""
            "下一节：${next.name}" to "${startSlot.startText}-${endSlot.endText} · @$loc$teacher（今日剩${todayRemaining.size}节）"
        } else {
            val tomorrowIso = if (todayIso == 7) 1 else todayIso + 1
            val tomorrowWeek = if (todayIso == 7) (week + 1).coerceAtMost(25) else week
            val tomorrowFirst = courses
                .filter { it.dayOfWeek == tomorrowIso && WeekUtils.isCourseActiveInWeek(it.weeksText, tomorrowWeek) }
                .minByOrNull { it.startSection }
            if (tomorrowFirst != null) {
                val startSlot = SnutScheduleClock.slot(tomorrowFirst.startSection, isSummer)
                "今日课程已结束 🎉" to "明日首节：${startSlot.startText} ${tomorrowFirst.name} @${tomorrowFirst.location.ifBlank { "待定" }}"
            } else {
                "今日与明日均无课 ✨" to "第 $week 周 · 好好休息或安排自习吧"
            }
        }

        // Append pending Todo count to title and first Todo item right after course info
        val pendingTodos = TodoStore.getPending(context)
        val title = if (pendingTodos.isNotEmpty()) {
            "$baseTitle · 待办${pendingTodos.size}"
        } else {
            baseTitle
        }
        val text = if (pendingTodos.isNotEmpty()) {
            val firstTodo = pendingTodos.first()
            val notePart = if (firstTodo.note.isNotBlank()) "（${firstTodo.note}）" else ""
            "$baseText ｜ 待办：${firstTodo.title}$notePart"
        } else {
            baseText
        }

        val pi = PendingIntent.getActivity(
            context, 9527, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID, notif) }
    }

    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIF_ID) }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "常驻下一节课（静音）",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "在状态栏静音常驻显示下一节课时间与教室"
                    setShowBadge(false)
                }
                mgr.createNotificationChannel(ch)
            }
        }
    }
}
