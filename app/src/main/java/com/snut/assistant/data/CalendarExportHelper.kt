package com.snut.assistant.data

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.core.content.FileProvider
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object CalendarExportHelper {

    fun mondayOfCurrentWeek(today: LocalDate = LocalDate.now()): LocalDate =
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun dateForWeekAndDay(
        currentTeachingWeek: Int,
        targetWeek: Int,
        dayOfWeek: Int,
        today: LocalDate = LocalDate.now()
    ): LocalDate {
        val monday = mondayOfCurrentWeek(today)
        return monday
            .plusWeeks((targetWeek - currentTeachingWeek).toLong())
            .plusDays((dayOfWeek.coerceIn(1, 7) - 1).toLong())
    }

    /**
     * Opens system Calendar app pre-filled with a single event (no WRITE_CALENDAR permission needed).
     */
    fun addSingleEventToSystemCalendar(
        context: Context,
        title: String,
        startMillis: Long,
        endMillis: Long,
        location: String = "",
        description: String = ""
    ) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis.coerceAtLeast(startMillis + 30 * 60_000L))
            if (location.isNotBlank()) putExtra(CalendarContract.Events.EVENT_LOCATION, location)
            if (description.isNotBlank()) putExtra(CalendarContract.Events.DESCRIPTION, description)
        }
        runCatching { context.startActivity(intent) }
    }

    fun addCourseToSystemCalendar(
        context: Context,
        course: CourseEntity,
        currentTeachingWeek: Int,
        targetWeek: Int,
        isSummerSchedule: Boolean
    ) {
        val date = dateForWeekAndDay(currentTeachingWeek, targetWeek, course.dayOfWeek)
        val startSlot = SnutScheduleClock.slot(course.startSection, isSummerSchedule)
        val endSlot = SnutScheduleClock.slot(course.endSection, isSummerSchedule)
        val zone = ZoneId.systemDefault()
        val startMs = LocalDateTime.of(date.year, date.month, date.dayOfMonth, startSlot.startHour, startSlot.startMinute)
            .atZone(zone).toInstant().toEpochMilli()
        val endMs = LocalDateTime.of(date.year, date.month, date.dayOfMonth, endSlot.endHour, endSlot.endMinute)
            .atZone(zone).toInstant().toEpochMilli()
        val desc = buildString {
            if (course.teacher.isNotBlank()) append("教师：${course.teacher}\n")
            append("节次：第${course.startSection}-${course.endSection}节\n")
            if (course.weeksText.isNotBlank()) append("周次：${course.weeksText}")
        }
        addSingleEventToSystemCalendar(
            context = context,
            title = "上课：${course.name}",
            startMillis = startMs,
            endMillis = endMs,
            location = course.location,
            description = desc
        )
    }

    fun addHomeworkToSystemCalendar(context: Context, hw: AssignmentEntity) {
        val endMs = hw.deadlineEpochMillis ?: (System.currentTimeMillis() + 2 * 3600_000L)
        val startMs = (endMs - 30 * 60_000L).coerceAtLeast(System.currentTimeMillis())
        addSingleEventToSystemCalendar(
            context = context,
            title = "作业截止：${hw.title}",
            startMillis = startMs,
            endMillis = endMs,
            description = "课程：${hw.courseName}\n截止时间：${hw.deadlineText}"
        )
    }

    fun addTodoToSystemCalendar(context: Context, todo: TodoItem) {
        val endMs = todo.remindAtMillis?.takeIf { it > 0L } ?: (System.currentTimeMillis() + 60 * 60_000L)
        val startMs = (endMs - 30 * 60_000L).coerceAtLeast(System.currentTimeMillis())
        val desc = buildString {
            if (todo.note.isNotBlank()) append("备注：${todo.note}\n")
            append("由「陕理工助手」个人待办一键添加")
        }
        addSingleEventToSystemCalendar(
            context = context,
            title = "待办：${todo.title}",
            startMillis = startMs,
            endMillis = endMs,
            description = desc
        )
    }

    fun addExamToSystemCalendar(context: Context, exam: ExamEntity) {
        val zone = ZoneId.systemDefault()
        val parsed = parseExamStartEndMillis(exam.examTime, zone)
        val startMs = parsed?.first ?: (System.currentTimeMillis() + 24 * 3600_000L)
        val endMs = parsed?.second ?: (startMs + 2 * 3600_000L)
        val desc = buildString {
            append("考试时间：${exam.examTime}\n")
            if (exam.location.isNotBlank()) append("考场：${exam.location}\n")
            if (exam.seatNumber.isNotBlank()) append("座位号：${exam.seatNumber}")
        }
        addSingleEventToSystemCalendar(
            context = context,
            title = "考试：${exam.courseName}",
            startMillis = startMs,
            endMillis = endMs,
            location = exam.location,
            description = desc
        )
    }

    private fun parseExamStartEndMillis(timeText: String, zone: ZoneId): Pair<Long, Long>? {
        val m = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})\D+(\d{1,2}):(\d{2})\s*[~-]\s*(\d{1,2}):(\d{2})""").find(timeText)
            ?: return null
        return runCatching {
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            val sh = m.groupValues[4].toInt()
            val sm = m.groupValues[5].toInt()
            val eh = m.groupValues[6].toInt()
            val em = m.groupValues[7].toInt()
            val s = LocalDateTime.of(y, mo, d, sh, sm).atZone(zone).toInstant().toEpochMilli()
            val e = LocalDateTime.of(y, mo, d, eh, em).atZone(zone).toInstant().toEpochMilli()
            s to e
        }.getOrNull()
    }

    /**
     * Generates a standard RFC 5545 .ics calendar file for the entire semester schedule
     * and opens it directly with the Android system Calendar / chooser.
     */
    fun exportFullScheduleToSystemCalendar(
        context: Context,
        courses: List<CourseEntity>,
        currentTeachingWeek: Int,
        isSummerSchedule: Boolean
    ): Result<Int> = runCatching {
        if (courses.isEmpty()) throw IllegalStateException("当前暂无课程可导出")
        val dtFmt = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//SNUT Helper//Android Schedule//CN")
        sb.appendLine("CALSCALE:GREGORIAN")
        sb.appendLine("METHOD:PUBLISH")
        sb.appendLine("X-WR-CALNAME:陕理工课程表")
        sb.appendLine("X-WR-TIMEZONE:Asia/Shanghai")

        var eventCount = 0
        for (course in courses) {
            val startSlot = SnutScheduleClock.slot(course.startSection, isSummerSchedule)
            val endSlot = SnutScheduleClock.slot(course.endSection, isSummerSchedule)
            for (week in 1..22) {
                if (!WeekUtils.isCourseActiveInWeek(course.weeksText, week)) continue
                val date = dateForWeekAndDay(currentTeachingWeek, week, course.dayOfWeek)
                val startDt = LocalDateTime.of(date.year, date.month, date.dayOfMonth, startSlot.startHour, startSlot.startMinute)
                val endDt = LocalDateTime.of(date.year, date.month, date.dayOfMonth, endSlot.endHour, endSlot.endMinute)
                val uid = "snut-${course.id}-w$week-d${course.dayOfWeek}-s${course.startSection}@snut.assistant"
                val desc = buildString {
                    if (course.teacher.isNotBlank()) append("教师：${course.teacher} ")
                    append("第${week}周 第${course.startSection}-${course.endSection}节")
                }
                sb.appendLine("BEGIN:VEVENT")
                sb.appendLine("UID:$uid")
                sb.appendLine("DTSTART;TZID=Asia/Shanghai:${startDt.format(dtFmt)}")
                sb.appendLine("DTEND;TZID=Asia/Shanghai:${endDt.format(dtFmt)}")
                sb.appendLine("SUMMARY:${escapeIcs(course.name)}")
                if (course.location.isNotBlank()) {
                    sb.appendLine("LOCATION:${escapeIcs(course.location)}")
                }
                sb.appendLine("DESCRIPTION:${escapeIcs(desc)}")
                sb.appendLine("BEGIN:VALARM")
                sb.appendLine("TRIGGER:-PT15M")
                sb.appendLine("ACTION:DISPLAY")
                sb.appendLine("DESCRIPTION:${escapeIcs("即将上课：${course.name}")}")
                sb.appendLine("END:VALARM")
                sb.appendLine("END:VEVENT")
                eventCount++
            }
        }
        sb.appendLine("END:VCALENDAR")

        val icsFile = File(context.cacheDir, "SnutSchedule.ics")
        icsFile.writeText(sb.toString(), Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", icsFile)

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/calendar")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val opened = runCatching {
            context.startActivity(Intent.createChooser(viewIntent, "选择系统日历导入课表"))
            true
        }.getOrDefault(false)
        if (!opened) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/calendar"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "导出课表 .ics 至日历"))
        }
        eventCount
    }

    private fun escapeIcs(text: String): String =
        text.replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\n", "\\n")
}
