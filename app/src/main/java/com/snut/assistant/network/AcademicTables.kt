package com.snut.assistant.network

import com.snut.assistant.data.ExamEntity
import com.snut.assistant.data.GradeEntity
import org.jsoup.Jsoup

internal fun parseExamTableHtml(html: String): List<ExamEntity> {
    if (html.isBlank()) return emptyList()
    val doc = Jsoup.parse(html)
    val out = mutableListOf<ExamEntity>()
    for (table in doc.select("table.gridtable, table")) {
        val rows = table.select("tr")
        if (rows.size < 2) continue
        val headers = rows.firstOrNull()?.select("th, td")?.map { it.text().trim() } ?: continue
        val nameIdx = headers.indexOfFirst { it.contains("课程名") }
            .takeIf { it >= 0 }
            ?: headers.indexOfFirst { it == "课程" }
                .takeIf { it >= 0 }
            ?: headers.indexOfFirst {
                it.contains("课程") && !it.contains("号") && !it.contains("代码") && !it.contains("编号")
            }
        val dateIdx = headers.indexOfFirst { it.contains("日期") }
        val timeIdx = headers.indexOfFirst {
            it.contains("考试时间") || it.contains("考试安排") || it.contains("时间段") ||
                it.contains("时段") || it.contains("节次") || it.contains("安排") || it.contains("时间")
        }.takeIf { it >= 0 && it != dateIdx } ?: -1
        if (nameIdx < 0 || (dateIdx < 0 && timeIdx < 0)) continue

        val roomIdx = headers.indexOfFirst { it.contains("地点") || it.contains("考场") || it.contains("教室") }
        val seatIdx = headers.indexOfFirst { it.contains("座") }
        val typeIdx = headers.indexOfFirst { it.contains("类别") || it.contains("类型") || it.contains("性质") }
        val clockRegex = Regex("""\d{1,2}[:：]\d{2}""")

        for (tr in rows.drop(1)) {
            val cols = tr.select("td").map { it.text().trim() }
            val courseName = cols.getOrNull(nameIdx).orEmpty()
            val dateStr = if (dateIdx >= 0) cols.getOrNull(dateIdx).orEmpty() else ""
            val timeStr = if (timeIdx >= 0) cols.getOrNull(timeIdx).orEmpty() else ""
            val extraClock = if (!clockRegex.containsMatchIn(dateStr) && !clockRegex.containsMatchIn(timeStr)) {
                cols.withIndex().firstOrNull { (idx, v) ->
                    idx != nameIdx && idx != roomIdx && idx != seatIdx && clockRegex.containsMatchIn(v)
                }?.value.orEmpty()
            } else ""
            val combinedTime = listOf(dateStr, timeStr, extraClock)
                .filter { it.isNotBlank() && !it.contains("未安排") }
                .distinct()
                .joinToString(" ")
                .ifBlank { listOf(dateStr, timeStr).firstOrNull { it.isNotBlank() }.orEmpty() }
            if (courseName.isBlank() || combinedTime.isBlank()) continue
            val room = if (roomIdx >= 0) cols.getOrNull(roomIdx).orEmpty() else ""
            val seat = if (seatIdx >= 0) cols.getOrNull(seatIdx).orEmpty() else ""
            val type = if (typeIdx >= 0) cols.getOrNull(typeIdx).orEmpty().ifBlank { "期末考试" } else "期末考试"
            out.add(
                ExamEntity(
                    id = "${courseName}_${combinedTime}".hashCode().toString(),
                    courseName = courseName,
                    examTime = combinedTime,
                    location = room.ifBlank { "待定" },
                    seatNumber = seat,
                    examType = type
                )
            )
        }
        if (out.isNotEmpty()) break
    }
    return out.distinctBy { it.id }
}

/**
 * Extracts course-name -> credit pairs from any EAMS table containing both 课程名称 and 学分 columns
 * (e.g. the task list table below courseTableForStd or exam tables).
 */
internal fun extractCourseCreditsFromHtml(html: String): Map<String, Float> {
    if (html.isBlank()) return emptyMap()
    val doc = runCatching { Jsoup.parse(html) }.getOrNull() ?: return emptyMap()
    val out = mutableMapOf<String, Float>()
    for (table in doc.select("table.gridtable, table")) {
        val rows = table.select("tr")
        if (rows.size < 2) continue
        val headers = rows.firstOrNull()?.select("th, td")?.map { it.text().trim() } ?: continue
        val nameIdx = headers.indexOfFirst { it.contains("课程名") }
            .takeIf { it >= 0 }
            ?: headers.indexOfFirst { it == "课程" }
                .takeIf { it >= 0 }
            ?: headers.indexOfFirst {
                it.contains("课程") && !it.contains("号") && !it.contains("代码") && !it.contains("编号")
            }
        val creditIdx = headers.indexOfFirst { it.contains("学分") }
        if (nameIdx < 0 || creditIdx < 0) continue
        for (tr in rows.drop(1)) {
            val cols = tr.select("td").map { it.text().trim() }
            val rawName = cols.getOrNull(nameIdx).orEmpty().trim()
            val creditVal = cols.getOrNull(creditIdx)?.toFloatOrNull()
            if (rawName.isNotBlank() && creditVal != null && creditVal > 0f) {
                val cleanName = rawName.replace(Regex("""\s*[（(][A-Za-z0-9._-]{4,}[）)]\s*$"""), "").trim()
                if (cleanName.isNotBlank()) {
                    out[cleanName] = creditVal
                }
            }
        }
    }
    return out
}

internal fun parseGradeTableHtml(html: String): List<GradeEntity> {
    if (html.isBlank()) return emptyList()
    val doc = Jsoup.parse(html)
    val out = mutableListOf<GradeEntity>()
    for (table in doc.select("table.gridtable, table")) {
        val rows = table.select("tr")
        if (rows.size < 2) continue
        val headers = rows.firstOrNull()?.select("th, td")?.map { it.text().trim() } ?: continue
        val nameIdx = headers.indexOfFirst { it.contains("课程名") }
            .takeIf { it >= 0 }
            ?: headers.indexOfFirst { it == "课程" }
                .takeIf { it >= 0 }
            ?: headers.indexOfFirst {
                it.contains("课程") && !it.contains("号") && !it.contains("代码") && !it.contains("编号")
            }
        val scoreIdx = headers.indexOfFirst { it == "最终" || it.contains("总评") || it.contains("成绩") }
        if (nameIdx < 0 || scoreIdx < 0) continue

        val termIdx = headers.indexOfFirst { it.contains("学期") }
        val creditIdx = headers.indexOfFirst { it.contains("学分") }
        val gpaIdx = headers.indexOfFirst { it.contains("绩点") || it.equals("GPA", ignoreCase = true) }

        for (tr in rows.drop(1)) {
            val cols = tr.select("td").map { it.text().trim() }
            val courseName = cols.getOrNull(nameIdx).orEmpty()
            val score = cols.getOrNull(scoreIdx).orEmpty()
            if (courseName.isBlank() || score.isBlank()) continue
            val semester = if (termIdx >= 0) cols.getOrNull(termIdx).orEmpty().ifBlank { "历史学期" } else "历史学期"
            val credit = if (creditIdx >= 0) cols.getOrNull(creditIdx).orEmpty() else ""
            val gpa = if (gpaIdx >= 0) cols.getOrNull(gpaIdx).orEmpty() else ""
            out.add(
                GradeEntity(
                    id = "${semester}_${courseName}".hashCode().toString(),
                    semester = semester,
                    courseName = courseName,
                    credit = credit,
                    score = score,
                    gpa = gpa
                )
            )
        }
        if (out.isNotEmpty()) break
    }
    return out.distinctBy { it.id }
}
