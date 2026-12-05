package com.snut.assistant.data

import java.util.Locale

data class SectionTimeRange(
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int
) {
    val startText: String get() = String.format(Locale.US, "%02d:%02d", startHour, startMinute)
    val endText: String get() = String.format(Locale.US, "%02d:%02d", endHour, endMinute)
    val startMinutesOfDay: Int get() = startHour * 60 + startMinute
    val endMinutesOfDay: Int get() = endHour * 60 + endMinute
}

/**
 * 陕西理工大学官方作息时间表：
 * - 冬季时间（北校区全年统一按冬季执行）：
 *   1-2节 08:00-09:50 | 3-4节 10:10-12:00 | 5-6节 14:00-15:50 | 7-8节 16:00-17:50 | 9-10节 19:00-20:50
 * - 夏季时间（南校区）：
 *   1-2节 08:00-09:50 | 3-4节 10:10-12:00 | 5-6节 14:30-16:20 | 7-8节 16:30-18:20 | 9-10节 19:30-21:20
 */
object SnutScheduleClock {
    private val winterSlots = mapOf(
        1 to SectionTimeRange(8, 0, 8, 50),
        2 to SectionTimeRange(9, 0, 9, 50),
        3 to SectionTimeRange(10, 10, 11, 0),
        4 to SectionTimeRange(11, 10, 12, 0),
        5 to SectionTimeRange(14, 0, 14, 50),
        6 to SectionTimeRange(15, 0, 15, 50),
        7 to SectionTimeRange(16, 0, 16, 50),
        8 to SectionTimeRange(17, 0, 17, 50),
        9 to SectionTimeRange(19, 0, 19, 50),
        10 to SectionTimeRange(20, 0, 20, 50),
        11 to SectionTimeRange(21, 0, 21, 50),
        12 to SectionTimeRange(22, 0, 22, 50)
    )

    private val summerSlots = mapOf(
        1 to SectionTimeRange(8, 0, 8, 50),
        2 to SectionTimeRange(9, 0, 9, 50),
        3 to SectionTimeRange(10, 10, 11, 0),
        4 to SectionTimeRange(11, 10, 12, 0),
        5 to SectionTimeRange(14, 30, 15, 20),
        6 to SectionTimeRange(15, 30, 16, 20),
        7 to SectionTimeRange(16, 30, 17, 20),
        8 to SectionTimeRange(17, 30, 18, 20),
        9 to SectionTimeRange(19, 30, 20, 20),
        10 to SectionTimeRange(20, 30, 21, 20),
        11 to SectionTimeRange(21, 30, 22, 20),
        12 to SectionTimeRange(22, 30, 23, 20)
    )

    fun slot(section: Int, isSummer: Boolean): SectionTimeRange {
        val map = if (isSummer) summerSlots else winterSlots
        return map[section.coerceIn(1, 12)] ?: SectionTimeRange(8, 0, 8, 50)
    }

    fun startHourMinute(section: Int, isSummer: Boolean): Pair<Int, Int> {
        val s = slot(section, isSummer)
        return s.startHour to s.startMinute
    }

    fun formatSectionRange(startSection: Int, endSection: Int, isSummer: Boolean): String {
        val s = slot(startSection, isSummer)
        val e = slot(endSection, isSummer)
        return "${s.startText}-${e.endText}"
    }
}
