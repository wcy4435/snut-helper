package com.snut.assistant.data

object WeekUtils {
    fun expandWeeks(weeksText: String): Set<Int> {
        val text = weeksText.trim()
        if (text.isBlank() || text.contains("全学期") || text.contains("全周")) {
            return (1..20).toSet()
        }

        val isOddOnly = text.contains("单")
        val isEvenOnly = text.contains("双")

        val cleaned = text
            .replace(Regex("""[\[【][^\]】]*[\]】]"""), "")
            .replace("第", "")
            .replace("周", "")
            .replace(Regex("""[（(].*?[)）]"""), "")
            .trim()

        val activeWeeks = mutableSetOf<Int>()
        for (part in cleaned.split(",", "，", "、", " ")) {
            val token = part.trim()
            if (token.isBlank()) continue
            val rangeMatch = Regex("""^(\d{1,2})\s*[-~至]\s*(\d{1,2})$""").find(token)
            if (rangeMatch != null) {
                val start = rangeMatch.groupValues[1].toIntOrNull() ?: continue
                val end = rangeMatch.groupValues[2].toIntOrNull() ?: continue
                for (w in start..end) {
                    if (isOddOnly && w % 2 == 0) continue
                    if (isEvenOnly && w % 2 != 0) continue
                    activeWeeks.add(w)
                }
            } else {
                token.toIntOrNull()?.let { w ->
                    if ((!isOddOnly || w % 2 != 0) && (!isEvenOnly || w % 2 == 0)) {
                        activeWeeks.add(w)
                    }
                }
            }
        }
        return activeWeeks
    }

    fun isCourseActiveInWeek(weeksText: String, targetWeek: Int): Boolean {
        val text = weeksText.trim()
        if (text.isBlank() || text.contains("全学期") || text.contains("全周")) return true
        val active = expandWeeks(text)
        if (active.isEmpty()) return true
        return targetWeek in active
    }

    fun formatWeeksSet(weeks: Set<Int>): String {
        val sorted = weeks.filter { it in 1..25 }.sorted()
        if (sorted.isEmpty()) return ""
        val parts = mutableListOf<String>()
        var start = sorted.first()
        var prev = start
        for (i in 1 until sorted.size) {
            val cur = sorted[i]
            if (cur == prev + 1) {
                prev = cur
            } else {
                parts.add(if (start == prev) "$start" else "$start-$prev")
                start = cur
                prev = cur
            }
        }
        parts.add(if (start == prev) "$start" else "$start-$prev")
        return "第${parts.joinToString(",")}周"
    }

    fun removeWeek(weeksText: String, weekToRemove: Int): String {
        val remaining = expandWeeks(weeksText).toMutableSet().apply { remove(weekToRemove) }
        return formatWeeksSet(remaining)
    }
}
