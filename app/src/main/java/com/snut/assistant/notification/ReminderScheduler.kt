package com.snut.assistant.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.AssignmentEntity
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.ExamEntity
import com.snut.assistant.data.withExamOverride
import com.snut.assistant.data.SessionStore
import com.snut.assistant.data.SnutScheduleClock
import com.snut.assistant.data.WeekUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object ReminderScheduler {

    /**
     * SNUT exact class section start times (hour, minute) for sections 1..12:
     * Morning: 08:00 (50m) + 10m -> 09:00 (50m) + 20m -> 10:10 (50m) + 10m -> 11:10 (50m)
     * Afternoon: 14:00 (50m) + 10m -> 15:00 (50m) + 20m -> 16:10 (50m) + 10m -> 17:10 (50m)
     * Evening: 19:00 (50m) + 10m -> 20:00 (50m) + 20m -> 21:10 (50m) + 10m -> 22:10 (50m)
     */
    private val sectionStartTimes = mapOf(
        1 to (8 to 0),
        2 to (9 to 0),
        3 to (10 to 10),
        4 to (11 to 10),
        5 to (14 to 0),
        6 to (15 to 0),
        7 to (16 to 10),
        8 to (17 to 10),
        9 to (19 to 0),
        10 to (20 to 0),
        11 to (21 to 10),
        12 to (22 to 10)
    )

    suspend fun rescheduleAll(context: Context) = withContext(Dispatchers.IO) {
        val db = AppDatabase.getInstance(context)
        val store = SessionStore(context)
        val courses = db.courseDao().getAll()
        val allAssignments = db.assignmentDao().getAll()

        scheduleCourseReminders(context, courses, store.classRemindMinutesBefore)
        scheduleClassEndWidgetRefreshes(context, courses, store)
        scheduleAutoMuteAlarms(context, courses, store)
        scheduleHomeworkReminders(context, allAssignments, store)
        refreshExams(context)
        scheduleTodoReminders(context, store)
        PersistentNextClassNotifier.syncFromDb(context)
    }

    /**
     * Schedules personal Todo alarms on the separate CHANNEL_TODO channel.
     * Completely independent of course/homework alarms and tracks/cancels stale alarms cleanly.
     */
    fun scheduleTodoReminders(context: Context, store: SessionStore = SessionStore(context)) {
        val now = System.currentTimeMillis()
        val leadMin = store.todoRemindMinutesBefore.coerceIn(0, 10080)
        val newCodes = mutableSetOf<String>()
        if (store.notifyTodoReminders) {
            val pending = com.snut.assistant.data.TodoStore.getPending(context)
            for (item in pending) {
                val targetAt = item.remindAtMillis ?: continue
                val triggerAt = targetAt - leadMin * 60_000L
                if (triggerAt <= now) continue
                val reqCode = ("todo_remind_${item.id}").hashCode()
                newCodes.add(reqCode.toString())
                val timeStr = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(java.util.Date(targetAt))
                val leadLabel = when {
                    leadMin <= 0 -> ""
                    leadMin % 1440 == 0 -> "${leadMin / 1440}天"
                    leadMin % 60 == 0 -> "${leadMin / 60}小时"
                    else -> "${leadMin}分钟"
                }
                val title = if (leadMin > 0) {
                    "⏰ 待办还有${leadLabel}截止：${item.title}"
                } else {
                    "⏰ 待办已到截止时间：${item.title}"
                }
                val content = buildString {
                    if (item.note.isNotBlank()) append(item.note).append(" | ")
                    append("截止时间：").append(timeStr)
                }
                scheduleAlarm(
                    context = context,
                    triggerAtMillis = triggerAt,
                    requestCode = reqCode,
                    channelId = NotificationHelper.CHANNEL_TODO,
                    title = title,
                    content = content,
                    todoId = item.id
                )
            }
        }
        reconcileTrackedAlarms(context, KEY_TODO_CODES, newCodes)
    }

    /**
     * Schedules silent desktop widget refreshes right when each class ends (e.g. 09:50, 12:00, 15:50, 17:50, 20:50)
     * plus next midnight 00:01 so all 4 home-screen widgets always show up-to-date remaining classes.
     */
    private fun scheduleClassEndWidgetRefreshes(
        context: Context,
        courses: List<CourseEntity>,
        store: SessionStore
    ) {
        val nowMillis = System.currentTimeMillis()
        val currentWeek = store.currentTeachingWeek
        val isSummer = store.isSummerSchedule
        val scheduledTimes = mutableSetOf<Long>()

        for (weekOffset in 0..1) {
            val week = (currentWeek + weekOffset).coerceIn(1, 25)
            val weekMondayMillis = store.weekMondayStartMillis(week)
            for (course in courses) {
                if (!WeekUtils.isCourseActiveInWeek(course.weeksText, week)) continue
                val endSlot = SnutScheduleClock.slot(course.endSection, isSummer)
                val target = Calendar.getInstance().apply {
                    timeInMillis = weekMondayMillis
                    add(Calendar.DAY_OF_YEAR, (course.dayOfWeek - 1).coerceIn(0, 6))
                    set(Calendar.HOUR_OF_DAY, endSlot.endHour)
                    set(Calendar.MINUTE, endSlot.endMinute)
                    set(Calendar.SECOND, 10)
                    set(Calendar.MILLISECOND, 0)
                }
                val triggerAt = target.timeInMillis
                if (triggerAt > nowMillis && triggerAt - nowMillis <= 8L * 24L * 3600_000L) {
                    scheduledTimes.add(triggerAt)
                }
            }
        }

        // Also schedule tomorrow 00:01 so widgets roll over cleanly at midnight
        val tomorrow = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 1)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        scheduledTimes.add(tomorrow.timeInMillis)

        val newCodes = mutableSetOf<String>()
        for (triggerAt in scheduledTimes) {
            val reqCode = ("widget_end_$triggerAt").hashCode()
            newCodes.add(reqCode.toString())
            scheduleWidgetRefreshAlarm(context, triggerAt, reqCode)
        }
        reconcileTrackedAlarms(context, KEY_WIDGET_CODES, newCodes)
    }

    private fun scheduleWidgetRefreshAlarm(
        context: Context,
        triggerAtMillis: Long,
        requestCode: Int
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_WIDGET_REFRESH, true)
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

    /**
     * Schedules automatic vibrate/mute 2 minutes before each active class and automatic ringer restore
     * when the class ends (next 7 days). Cancels all tracked alarms when disabled.
     */
    fun scheduleAutoMuteAlarms(
        context: Context,
        courses: List<CourseEntity>,
        store: SessionStore = SessionStore(context)
    ) {
        val newCodes = mutableSetOf<String>()
        if (store.autoMuteInClass) {
            val nowMillis = System.currentTimeMillis()
            val currentWeek = store.currentTeachingWeek
            val isSummer = store.isSummerSchedule
            val muteTimes = mutableSetOf<Long>()
            val restoreTimes = mutableSetOf<Long>()

            for (weekOffset in 0..2) {
                val week = (currentWeek + weekOffset).coerceIn(1, 25)
                val weekMondayMillis = store.weekMondayStartMillis(week)
                for (course in courses) {
                    if (!WeekUtils.isCourseActiveInWeek(course.weeksText, week)) continue
                    val startSlot = SnutScheduleClock.slot(course.startSection, isSummer)
                    val endSlot = SnutScheduleClock.slot(course.endSection, isSummer)
                    val startCal = Calendar.getInstance().apply {
                        timeInMillis = weekMondayMillis
                        add(Calendar.DAY_OF_YEAR, (course.dayOfWeek - 1).coerceIn(0, 6))
                        set(Calendar.HOUR_OF_DAY, startSlot.startHour)
                        set(Calendar.MINUTE, startSlot.startMinute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        add(Calendar.MINUTE, -2)
                    }
                    val endCal = Calendar.getInstance().apply {
                        timeInMillis = weekMondayMillis
                        add(Calendar.DAY_OF_YEAR, (course.dayOfWeek - 1).coerceIn(0, 6))
                        set(Calendar.HOUR_OF_DAY, endSlot.endHour)
                        set(Calendar.MINUTE, endSlot.endMinute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val muteAt = startCal.timeInMillis
                    val restoreAt = endCal.timeInMillis
                    if (muteAt > nowMillis && muteAt - nowMillis <= 15L * 24L * 3600_000L) {
                        muteTimes.add(muteAt)
                    }
                    if (restoreAt > nowMillis && restoreAt - nowMillis <= 15L * 24L * 3600_000L) {
                        restoreTimes.add(restoreAt)
                    }
                }
            }
            // Drop restore alarms if another class starts within 5 minutes of that restore time
            val filteredRestores = restoreTimes.filter { r ->
                muteTimes.none { m -> kotlin.math.abs(m - r) <= 5L * 60_000L }
            }

            for (t in muteTimes) {
                val reqCode = ("auto_mute_$t").hashCode()
                newCodes.add(reqCode.toString())
                scheduleAutoMuteSingle(context, t, reqCode, ReminderReceiver.ACTION_MUTE)
            }
            for (t in filteredRestores) {
                val reqCode = ("auto_restore_$t").hashCode()
                newCodes.add(reqCode.toString())
                scheduleAutoMuteSingle(context, t, reqCode, ReminderReceiver.ACTION_RESTORE)
            }
        }
        reconcileTrackedAlarms(context, "auto_mute_alarm_codes", newCodes)
    }

    private fun scheduleAutoMuteSingle(
        context: Context,
        triggerAtMillis: Long,
        requestCode: Int,
        action: String
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = "com.snut.assistant.AUTO_MUTE_${action}_$requestCode"
            putExtra(ReminderReceiver.EXTRA_AUTO_MUTE_ACTION, action)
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

    fun cancelHomeworkAlarms(context: Context, assignmentId: String) {
        cancelAlarm(context, ("hw24_$assignmentId").hashCode())
        cancelAlarm(context, ("hw2_$assignmentId").hashCode())
    }

    private fun scheduleCourseReminders(
        context: Context,
        courses: List<CourseEntity>,
        minutesBefore: Int
    ) {
        val nowMillis = System.currentTimeMillis()
        val store = SessionStore(context)
        val currentWeek = store.currentTeachingWeek
        val endWeek = (currentWeek + 3).coerceAtMost(25)
        val isSummer = store.isSummerSchedule

        val newCodes = mutableSetOf<String>()
        for (week in currentWeek..endWeek) {
            val weekMondayMillis = store.weekMondayStartMillis(week)
            for (course in courses) {
                if (!WeekUtils.isCourseActiveInWeek(course.weeksText, week)) continue
                val (hour, minute) = SnutScheduleClock.startHourMinute(course.startSection, isSummer)
                val target = Calendar.getInstance().apply {
                    timeInMillis = weekMondayMillis
                    add(Calendar.DAY_OF_YEAR, (course.dayOfWeek - 1).coerceIn(0, 6))
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.MINUTE, -minutesBefore)
                }
                if (target.timeInMillis <= nowMillis) continue

                // Deterministic requestCode independent of Room auto-generated course.id,
                // preventing duplicate alarms across repeated EAMS replaceAll() syncs.
                val reqCode = ("course_w${week}_d${course.dayOfWeek}_s${course.startSection}_${course.name.trim()}").hashCode()
                if (!newCodes.add(reqCode.toString())) continue

                scheduleAlarm(
                    context = context,
                    triggerAtMillis = target.timeInMillis,
                    requestCode = reqCode,
                    channelId = NotificationHelper.CHANNEL_COURSE,
                    title = "上课提醒：${course.name}",
                    content = "第${course.startSection}-${course.endSection}节 | 地点：${course.location.ifBlank { "待定" }} | ${minutesBefore}分钟后开始",
                    courseName = course.name.trim(),
                    courseDay = course.dayOfWeek,
                    courseStartSection = course.startSection
                )
            }
        }
        reconcileTrackedAlarms(context, KEY_COURSE_CODES, newCodes)
    }

    private fun scheduleHomeworkReminders(
        context: Context,
        assignments: List<AssignmentEntity>,
        store: SessionStore
    ) {
        val now = System.currentTimeMillis()
        val ignoredIds = store.ignoredAssignmentIds
        for (hw in assignments) {
            val req24 = ("hw24_${hw.id}").hashCode()
            val req2 = ("hw2_${hw.id}").hashCode()
            val deadline = hw.deadlineEpochMillis
            val ineligible = hw.isSubmitted ||
                hw.id in ignoredIds ||
                hw.statusText.contains("未开始") ||
                deadline == null ||
                deadline <= now

            if (ineligible) {
                cancelAlarm(context, req24)
                cancelAlarm(context, req2)
                continue
            }

            if (store.notifyHomework24h && !hw.notified24h) {
                val h1 = store.homeworkRemindHours1.coerceAtLeast(1)
                val trigger1 = deadline!! - h1 * 3600_000L
                if (trigger1 > now) {
                    scheduleAlarm(
                        context = context,
                        triggerAtMillis = trigger1,
                        requestCode = req24,
                        channelId = NotificationHelper.CHANNEL_HOMEWORK,
                        title = "作业 ${h1} 小时后截止：${hw.title}",
                        content = "课程：${hw.courseName} | 截止时间：${hw.deadlineText}",
                        assignmentId = hw.id
                    )
                } else {
                    cancelAlarm(context, req24)
                }
            } else {
                cancelAlarm(context, req24)
            }

            if (store.notifyHomework2h && !hw.notified2h) {
                val h2 = store.homeworkRemindHours2.coerceAtLeast(1)
                val trigger2 = deadline!! - h2 * 3600_000L
                if (trigger2 > now) {
                    scheduleAlarm(
                        context = context,
                        triggerAtMillis = trigger2,
                        requestCode = req2,
                        channelId = NotificationHelper.CHANNEL_HOMEWORK,
                        title = "紧急提醒！作业 ${h2} 小时后截止",
                        content = "${hw.courseName} - ${hw.title}（截止：${hw.deadlineText}）",
                        assignmentId = hw.id
                    )
                } else {
                    cancelAlarm(context, req2)
                }
            } else {
                cancelAlarm(context, req2)
            }
        }
    }

    suspend fun refreshExams(context: Context) = withContext(Dispatchers.IO) {
        val store = SessionStore(context)
        val ignored = store.ignoredExamIds + store.completedExamIds
        val edits = store.examOverrides
        val exams = AppDatabase.getInstance(context).examDao().getAll()
        scheduleExamReminders(context, exams.filterNot { it.id in ignored }.map { it.withExamOverride(edits) })
    }

    @Synchronized
    private fun scheduleExamReminders(
        context: Context,
        exams: List<ExamEntity>
    ) {
        val now = System.currentTimeMillis()
        val active = mutableSetOf<String>()
        for (exam in exams) {
            val startMillis = parseExamStartMillis(exam.examTime) ?: continue
            if (startMillis <= now) continue
            val seatSuffix = if (exam.seatNumber.isNotBlank()) " · 座位号 ${exam.seatNumber}" else ""

            // 1 day before exam
            val trigger24h = startMillis - 24 * 3600_000L
            if (trigger24h > now) {
                scheduleAlarm(
                    context = context,
                    triggerAtMillis = trigger24h,
                    requestCode = ("exam24h_${exam.id}").hashCode().also { active.add(it.toString()) },
                    channelId = NotificationHelper.CHANNEL_COURSE,
                    title = "考试提醒（明天）：${exam.courseName}",
                    content = "时间：${exam.examTime} | 考场：${exam.location}$seatSuffix"
                )
            }

            // 2 hours before exam
            val trigger2h = startMillis - 2 * 3600_000L
            if (trigger2h > now) {
                scheduleAlarm(
                    context = context,
                    triggerAtMillis = trigger2h,
                    requestCode = ("exam2h_${exam.id}").hashCode().also { active.add(it.toString()) },
                    channelId = NotificationHelper.CHANNEL_HOMEWORK,
                    title = "即将开考（2小时后）：${exam.courseName}",
                    content = "考场：${exam.location}$seatSuffix | 请带好证件文具"
                )
            }
        }
        reconcileTrackedAlarms(context, "tracked_exam_alarm_codes", active)
    }

    internal fun parseExamStartMillis(examTime: String): Long? {
        val normalized = examTime
            .replace("：", ":").replace("/", "-").replace(".", "-")
            .replace("年", "-")
            .replace("月", "-")
            .replace("日", " ")
        val fullMatch = Regex("""(\d{4}-\d{1,2}-\d{1,2})\s+(\d{1,2}:\d{2})""").find(normalized)
        if (fullMatch != null) {
            val candidate = "${fullMatch.groupValues[1]} ${fullMatch.groupValues[2]}"
            return runCatching {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).parse(candidate)?.time
            }.getOrNull()
        }
        val dateOnly = Regex("""(\d{4}-\d{1,2}-\d{1,2})""").find(normalized)
        if (dateOnly != null) {
            return runCatching {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).parse("${dateOnly.groupValues[1]} 08:00")?.time
            }.getOrNull()
        }
        return null
    }

    private const val PREF_ALARM_REGISTRY = "snut_alarm_registry"
    private const val KEY_COURSE_CODES = "tracked_course_alarm_codes"
    private const val KEY_WIDGET_CODES = "tracked_widget_alarm_codes"
    private const val KEY_TODO_CODES = "tracked_todo_alarm_codes"

    private fun reconcileTrackedAlarms(context: Context, key: String, activeCodes: Set<String>) {
        val prefs = context.applicationContext.getSharedPreferences(PREF_ALARM_REGISTRY, Context.MODE_PRIVATE)
        val previous = prefs.getStringSet(key, emptySet()) ?: emptySet()
        for (oldStr in previous) {
            if (oldStr !in activeCodes) {
                oldStr.toIntOrNull()?.let { cancelAlarm(context, it) }
            }
        }
        prefs.edit().putStringSet(key, activeCodes.toSet()).apply()
    }

    private fun cancelAlarm(context: Context, requestCode: Int) {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ReminderReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun scheduleAlarm(
        context: Context,
        triggerAtMillis: Long,
        requestCode: Int,
        channelId: String,
        title: String,
        content: String,
        assignmentId: String? = null,
        todoId: String? = null,
        courseName: String? = null,
        courseDay: Int = 0,
        courseStartSection: Int = 0
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_CONTENT, content)
            putExtra(ReminderReceiver.EXTRA_CHANNEL, channelId)
            putExtra(ReminderReceiver.EXTRA_ID, requestCode)
            if (!assignmentId.isNullOrBlank()) {
                putExtra(ReminderReceiver.EXTRA_ASSIGNMENT_ID, assignmentId)
            }
            if (!todoId.isNullOrBlank()) {
                putExtra(ReminderReceiver.EXTRA_TODO_ID, todoId)
            }
            if (!courseName.isNullOrBlank()) {
                putExtra(ReminderReceiver.EXTRA_COURSE_NAME, courseName)
                putExtra(ReminderReceiver.EXTRA_COURSE_DAY, courseDay)
                putExtra(ReminderReceiver.EXTRA_COURSE_START_SECTION, courseStartSection)
            }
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
