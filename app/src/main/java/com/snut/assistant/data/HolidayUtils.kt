package com.snut.assistant.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class NextHolidayInfo(
    val key: String,
    val name: String,
    val date: LocalDate,
    val daysRemaining: Long,
    val progress: Float // 0f..1f progress from previous holiday to next holiday
)

object HolidayUtils {
    private val holidays: List<Pair<String, LocalDate>> = listOf(
        // 2026
        "元旦" to LocalDate.of(2026, 1, 1),
        "春节" to LocalDate.of(2026, 2, 17),
        "清明节" to LocalDate.of(2026, 4, 5),
        "劳动节" to LocalDate.of(2026, 5, 1),
        "端午节" to LocalDate.of(2026, 6, 19),
        "中秋节" to LocalDate.of(2026, 9, 25),
        "国庆节" to LocalDate.of(2026, 10, 1),
        // 2027
        "元旦" to LocalDate.of(2027, 1, 1),
        "春节" to LocalDate.of(2027, 2, 6),
        "清明节" to LocalDate.of(2027, 4, 5),
        "劳动节" to LocalDate.of(2027, 5, 1),
        "端午节" to LocalDate.of(2027, 6, 9),
        "中秋节" to LocalDate.of(2027, 9, 15),
        "国庆节" to LocalDate.of(2027, 10, 1),
        // 2028
        "元旦" to LocalDate.of(2028, 1, 1),
        "春节" to LocalDate.of(2028, 1, 26),
        "清明节" to LocalDate.of(2028, 4, 4),
        "劳动节" to LocalDate.of(2028, 5, 1),
        "端午节" to LocalDate.of(2028, 5, 28),
        "中秋节" to LocalDate.of(2028, 10, 3),
        "国庆节" to LocalDate.of(2028, 10, 1)
    ).sortedBy { it.second }

    private fun buildInfo(idx: Int, today: LocalDate): NextHolidayInfo {
        val (name, targetDate) = holidays[idx]
        val prevDate = if (idx > 0) holidays[idx - 1].second else targetDate.minusDays(60)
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
        val startIdx = holidays.indexOfFirst { !it.second.isBefore(today) }
        if (startIdx == -1) return listOf(getNextHoliday(today))
        val endIdx = (startIdx + limit).coerceAtMost(holidays.size)
        return (startIdx until endIdx).map { buildInfo(it, today) }
    }

    fun getHolidayForKey(pinnedKey: String, today: LocalDate = LocalDate.now()): NextHolidayInfo {
        val upcoming = getUpcomingHolidays(limit = 10, today = today)
        if (pinnedKey.isNotBlank()) {
            upcoming.firstOrNull { it.key == pinnedKey }?.let { return it }
        }
        return upcoming.firstOrNull() ?: getNextHoliday(today)
    }

    fun getNextHoliday(today: LocalDate = LocalDate.now()): NextHolidayInfo {
        val nextIdx = holidays.indexOfFirst { !it.second.isBefore(today) }
        if (nextIdx == -1) {
            val fallbackDate = LocalDate.of(today.year + 1, 1, 1)
            val left = ChronoUnit.DAYS.between(today, fallbackDate).coerceAtLeast(0L)
            return NextHolidayInfo("${fallbackDate}_元旦", "元旦", fallbackDate, left, (1f - left / 90f).coerceIn(0.08f, 1f))
        }
        return buildInfo(nextIdx, today)
    }
}
