package com.snut.assistant.data

import android.icu.util.ChineseCalendar
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class NextHolidayInfo(
    val key: String,
    val name: String,
    val date: LocalDate,
    val daysRemaining: Long,
    val progress: Float // 0f..1f progress from previous holiday to next holiday
)

/**
 * Fully adaptive Chinese statutory holiday calculator for ANY year (2000–2099+)
 * powered by Android's built-in ICU ChineseCalendar (zero hardcoded year tables).
 */
object HolidayUtils {
    const val KEY_LAST_EXAM = "LAST_EXAM"
    private val dateRegex = Regex("(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})")
    private val cnZone = ZoneId.of("Asia/Shanghai")

    fun parseLocalDate(raw: String): LocalDate? {
        val m = dateRegex.find(raw) ?: return null
        val y = m.groupValues[1].toIntOrNull() ?: return null
        val mo = m.groupValues[2].toIntOrNull() ?: return null
        val d = m.groupValues[3].toIntOrNull() ?: return null
        return runCatching { LocalDate.of(y, mo, d) }.getOrNull()
    }

    /**
     * Converts a Chinese lunar date (lunarYear, lunarMonth 1..12, lunarDay 1..30)
     * into the corresponding Gregorian LocalDate using Android ICU ChineseCalendar.
     */
    private fun lunarToSolar(lunarYear: Int, lunarMonth: Int, lunarDay: Int): LocalDate? {
        return runCatching {
            val cal = ChineseCalendar()
            cal.clear()
            cal.set(ChineseCalendar.EXTENDED_YEAR, lunarYear + 2637)
            cal.set(ChineseCalendar.MONTH, lunarMonth - 1)
            cal.set(ChineseCalendar.IS_LEAP_MONTH, 0)
            cal.set(ChineseCalendar.DAY_OF_MONTH, lunarDay)
            Instant.ofEpochMilli(cal.timeInMillis).atZone(cnZone).toLocalDate()
        }.getOrNull()
    }

    /**
     * Exact Qingming Festival day in April for 2000–2099 (4th or 5th).
     */
    private fun qingmingDate(year: Int): LocalDate {
        val y = year % 100
        val day = (y * 0.2422 + 4.81).toInt() - (y / 4)
        return LocalDate.of(year, 4, day.coerceIn(4, 6))
    }

    private fun holidaysForYear(year: Int): List<Pair<String, LocalDate>> {
        val list = mutableListOf<Pair<String, LocalDate>>()
        list.add("元旦" to LocalDate.of(year, 1, 1))
        lunarToSolar(year, 1, 1)?.let { list.add("春节" to it) }
        list.add("清明节" to qingmingDate(year))
        list.add("劳动节" to LocalDate.of(year, 5, 1))
        lunarToSolar(year, 5, 5)?.let { list.add("端午节" to it) }
        lunarToSolar(year, 8, 15)?.let { list.add("中秋节" to it) }
        list.add("国庆节" to LocalDate.of(year, 10, 1))
        return list
    }

    private fun dynamicHolidaysAround(today: LocalDate): List<Pair<String, LocalDate>> {
        return ((today.year - 1)..(today.year + 2))
            .flatMap { holidaysForYear(it) }
            .sortedBy { it.second }
    }

    /**
     * Computes countdown ring info for the last exam of the current semester,
     * falling back to the user's custom vacation/last-exam date if exams are not yet published.
     */
    fun computeLastExamHolidayInfo(
        exams: List<ExamEntity>,
        customDateStr: String,
        today: LocalDate = LocalDate.now()
    ): NextHolidayInfo? {
        val latestExam = exams.mapNotNull { exam ->
            val d = parseLocalDate(exam.examTime) ?: return@mapNotNull null
            if (d.isBefore(today)) return@mapNotNull null
            exam.courseName to d
        }.maxByOrNull { it.second }

        val targetDate = latestExam?.second
            ?: parseLocalDate(customDateStr)?.takeIf { !it.isBefore(today) }
            ?: return null

        val daysLeft = ChronoUnit.DAYS.between(today, targetDate).coerceAtLeast(0L)
        val totalSpan = 120L
        val progress = ((totalSpan - daysLeft).toFloat() / totalSpan.toFloat()).coerceIn(0.08f, 1f)
        val label = if (latestExam != null) "考完放假" else "最后一考"
        return NextHolidayInfo(
            key = KEY_LAST_EXAM,
            name = label,
            date = targetDate,
            daysRemaining = daysLeft,
            progress = progress
        )
    }

    private fun buildInfo(all: List<Pair<String, LocalDate>>, idx: Int, today: LocalDate): NextHolidayInfo {
        val (name, targetDate) = all[idx]
        val prevDate = if (idx > 0) all[idx - 1].second else targetDate.minusDays(60)
        val totalSpan = ChronoUnit.DAYS.between(prevDate, targetDate).coerceAtLeast(1L)
        val daysLeft = ChronoUnit.DAYS.between(today, targetDate).coerceAtLeast(0L)
        val progress = ((totalSpan - daysLeft).toFloat() / totalSpan.toFloat()).coerceIn(0.06f, 1f)
        return NextHolidayInfo(
            key = "${targetDate}_$name",
            name = name,
            date = targetDate,
            daysRemaining = daysLeft,
            progress = progress
        )
    }

    fun getUpcomingHolidays(limit: Int = 6, today: LocalDate = LocalDate.now()): List<NextHolidayInfo> {
        val all = dynamicHolidaysAround(today)
        val startIdx = all.indexOfFirst { !it.second.isBefore(today) }
        if (startIdx == -1) return listOf(getNextHoliday(today))
        val endIdx = (startIdx + limit).coerceAtMost(all.size)
        return (startIdx until endIdx).map { buildInfo(all, it, today) }
    }

    const val CUSTOM_PREFIX = "CUSTOM|"

    fun buildCustomCountdownKey(name: String, date: LocalDate): String {
        val cleanName = name.trim().replace("|", "").take(8).ifBlank { "目标日" }
        return "$CUSTOM_PREFIX$cleanName|$date"
    }

    fun parseCustomCountdown(
        pinnedKey: String,
        today: LocalDate = LocalDate.now()
    ): NextHolidayInfo? {
        if (!pinnedKey.startsWith(CUSTOM_PREFIX)) return null
        val rest = pinnedKey.removePrefix(CUSTOM_PREFIX)
        val sep = rest.lastIndexOf('|')
        if (sep <= 0 || sep >= rest.lastIndex) return null
        val name = rest.substring(0, sep).trim().ifBlank { "目标日" }
        val date = parseLocalDate(rest.substring(sep + 1)) ?: return null
        val left = ChronoUnit.DAYS.between(today, date).coerceAtLeast(0L)
        val progress = (1f - left.toFloat() / 90f).coerceIn(0.08f, 1f)
        return NextHolidayInfo(
            key = pinnedKey,
            name = name,
            date = date,
            daysRemaining = left,
            progress = progress
        )
    }

    fun getHolidayForKey(
        pinnedKey: String,
        exams: List<ExamEntity> = emptyList(),
        customVacationDate: String = "",
        today: LocalDate = LocalDate.now()
    ): NextHolidayInfo {
        if (pinnedKey.startsWith(CUSTOM_PREFIX)) {
            parseCustomCountdown(pinnedKey, today)?.let { return it }
        }
        if (pinnedKey == KEY_LAST_EXAM) {
            computeLastExamHolidayInfo(exams, customVacationDate, today)?.let { return it }
        }
        val upcoming = getUpcomingHolidays(limit = 10, today = today)
        if (pinnedKey.isNotBlank()) {
            upcoming.firstOrNull { it.key == pinnedKey }?.let { return it }
        }
        return upcoming.firstOrNull() ?: getNextHoliday(today)
    }

    fun getNextHoliday(today: LocalDate = LocalDate.now()): NextHolidayInfo {
        val all = dynamicHolidaysAround(today)
        val nextIdx = all.indexOfFirst { !it.second.isBefore(today) }
        if (nextIdx == -1) {
            val fallbackDate = LocalDate.of(today.year + 1, 1, 1)
            val left = ChronoUnit.DAYS.between(today, fallbackDate).coerceAtLeast(0L)
            return NextHolidayInfo("${fallbackDate}_元旦", "元旦", fallbackDate, left, (1f - left / 90f).coerceIn(0.08f, 1f))
        }
        return buildInfo(all, nextIdx, today)
    }
}
