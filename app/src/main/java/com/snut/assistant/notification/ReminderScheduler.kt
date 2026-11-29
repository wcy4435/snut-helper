package com.snut.assistant.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.AssignmentEntity
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

object ReminderScheduler {

    /**
     * SNUT standard class section start times (hour, minute) for sections 1..12.
     */
    private val sectionStartTimes = mapOf(
        1 to (8 to 0),
        2 to (8 to 55),
        3 to (10 to 0),
        4 to (10 to 55),
        5 to (14 to 0),
        6 to (14 to 55),
        7 to (16 to 0),
        8 to (16 to 55),
        9 to (19 to 0),
        10 to (19 to 55),
        11 to (20 to 50),
        12 to (21 to 40)
    )

    suspend fun rescheduleAll(context: Context) = withContext(Dispatchers.IO) {
        val db = AppDatabase.getInstance(context)
        val store = SessionStore(context)
        val courses = db.courseDao().getAll()
        val assignments = db.assignmentDao().getPending()

        scheduleCourseReminders(context, courses, store.classRemindMinutesBefore)
        scheduleHomeworkReminders(context, assignments, store)
    }

    private fun scheduleCourseReminders(
        context: Context,
        courses: List<CourseEntity>,
        minutesBefore: Int
    ) {
        val now = Calendar.getInstance()
        for (course in courses) {
            val (hour, minute) = sectionStartTimes[course.startSection] ?: continue
            val target = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_WEEK, mapIsoDayToCalendar(course.dayOfWeek))
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MINUTE, -minutesBefore)
                if (timeInMillis <= now.timeInMillis) {
                    add(Calendar.WEEK_OF_YEAR, 1)
                }
            }

            val reqCode = ("course_${course.id}_${course.dayOfWeek}_${course.startSection}").hashCode()
            scheduleAlarm(
                context = context,
                triggerAtMillis = target.timeInMillis,
                requestCode = reqCode,
                channelId = NotificationHelper.CHANNEL_COURSE,
                title = "上课提醒：${course.name}",
                content = "第${course.startSection}-${course.endSection}节 | 地点：${course.location.ifBlank { "待定" }} | ${minutesBefore}分钟后开始"
            )
        }
    }

    private fun scheduleHomeworkReminders(
        context: Context,
        assignments: List<AssignmentEntity>,
        store: SessionStore
    ) {
        val now = System.currentTimeMillis()
        for (hw in assignments) {
            val deadline = hw.deadlineEpochMillis ?: continue
            if (deadline <= now) continue

            if (store.notifyHomework24h && !hw.notified24h) {
                val h1 = store.homeworkRemindHours1.coerceAtLeast(1)
                val trigger1 = deadline - h1 * 3600_000L
                if (trigger1 > now) {
                    scheduleAlarm(
                        context = context,
                        triggerAtMillis = trigger1,
                        requestCode = ("hw24_${hw.id}").hashCode(),
                        channelId = NotificationHelper.CHANNEL_HOMEWORK,
                        title = "作业 ${h1} 小时后截止：${hw.title}",
                        content = "课程：${hw.courseName} | 截止时间：${hw.deadlineText}"
                    )
                }
            }

            if (store.notifyHomework2h && !hw.notified2h) {
                val h2 = store.homeworkRemindHours2.coerceAtLeast(1)
                val trigger2 = deadline - h2 * 3600_000L
                if (trigger2 > now) {
                    scheduleAlarm(
                        context = context,
                        triggerAtMillis = trigger2,
                        requestCode = ("hw2_${hw.id}").hashCode(),
                        channelId = NotificationHelper.CHANNEL_HOMEWORK,
                        title = "紧急提醒！作业 ${h2} 小时后截止",
                        content = "${hw.courseName} - ${hw.title}（截止：${hw.deadlineText}）"
                    )
                }
            }
        }
    }

    private fun scheduleAlarm(
        context: Context,
        triggerAtMillis: Long,
        requestCode: Int,
        channelId: String,
        title: String,
        content: String
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_CONTENT, content)
            putExtra(ReminderReceiver.EXTRA_CHANNEL, channelId)
            putExtra(ReminderReceiver.EXTRA_ID, requestCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun mapIsoDayToCalendar(isoDay: Int): Int = when (isoDay) {
        1 -> Calendar.MONDAY
        2 -> Calendar.TUESDAY
        3 -> Calendar.WEDNESDAY
        4 -> Calendar.THURSDAY
        5 -> Calendar.FRIDAY
        6 -> Calendar.SATURDAY
        else -> Calendar.SUNDAY
    }
}
