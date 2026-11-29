package com.snut.assistant.network

import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.jsoup.Jsoup

class SnutSyncService(private val sessionStore: SessionStore) {

    sealed interface SyncResult {
        data class Success(val courses: List<CourseEntity>) : SyncResult
        data class AuthExpired(val reason: String) : SyncResult
        data class Error(val message: String) : SyncResult
    }

    suspend fun fetchSchedule(): SyncResult = withContext(Dispatchers.IO) {
        val cookies = sessionStore.snutCookies
        if (cookies.isBlank()) {
            return@withContext SyncResult.AuthExpired("尚未登录陕西理工大学教务系统")
        }

        try {
            // 1. Load courseTableForStd.action to obtain student `ids` & `semester.id`
            val entryReq = Request.Builder()
                .url(sessionStore.snutScheduleUrl)
                .header("Cookie", cookies)
                .header("User-Agent", HttpClients.USER_AGENT)
                .get()
                .build()

            val entryHtml = HttpClients.shared.newCall(entryReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext SyncResult.Error("教务系统请求失败: HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                if (isLoginPage(resp.request.url.toString(), body)) {
                    return@withContext SyncResult.AuthExpired("教务登录已过期，请重新登录")
                }
                body
            }

            // If the page already contains TaskActivity, parse directly
            val directParsed = parseShuweiScheduleHtml(entryHtml)
            if (directParsed.isNotEmpty()) {
                sessionStore.lastSnutSyncAt = System.currentTimeMillis()
                return@withContext SyncResult.Success(directParsed)
            }

            val ids = extractIds(entryHtml)
                ?: return@withContext SyncResult.Error("未解析到教务课表学生 ID（可能尚未进入课表页面）")
            val semesterId = extractSemesterId(entryHtml)

            // 2. POST courseTableForStd!courseTable.action
            val formBuilder = FormBody.Builder()
                .add("ignoreHead", "1")
                .add("setting.kind", "std")
                .add("startWeek", "")
                .add("ids", ids)
            if (!semesterId.isNullOrBlank()) {
                formBuilder.add("semester.id", semesterId)
            }

            val tableReq = Request.Builder()
                .url("http://jwgl.snut.edu.cn/eams/courseTableForStd!courseTable.action")
                .header("Cookie", cookies)
                .header("User-Agent", HttpClients.USER_AGENT)
                .header("Referer", sessionStore.snutScheduleUrl)
                .post(formBuilder.build())
                .build()

            val tableHtml = HttpClients.shared.newCall(tableReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext SyncResult.Error("获取课表数据失败: HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                if (isLoginPage(resp.request.url.toString(), body)) {
                    return@withContext SyncResult.AuthExpired("教务登录已过期，请重新登录")
                }
                body
            }

            val courses = parseShuweiScheduleHtml(tableHtml)
            if (courses.isEmpty()) {
                return@withContext SyncResult.Error("已连接教务系统，但当前学期未解析到课程数据")
            }
            sessionStore.lastSnutSyncAt = System.currentTimeMillis()
            SyncResult.Success(courses)
        } catch (e: Exception) {
            SyncResult.Error("教务同步异常: ${e.message ?: "网络错误"}")
        }
    }

    private fun isLoginPage(url: String, html: String): Boolean {
        return url.contains("authserver.snut.edu.cn") ||
            url.contains("loginExt.action") ||
            html.contains("统一身份认证") && html.contains("password")
    }

    private fun extractIds(html: String): String? {
        val regex = Regex("""bg\.form\.addInput\(\s*form\s*,\s*["']ids["']\s*,\s*["'](\d+)["']\s*\)""")
        return regex.find(html)?.groupValues?.getOrNull(1)
            ?: Regex("""ids\s*[:=]\s*["']?(\d{4,})["']?""").find(html)?.groupValues?.getOrNull(1)
    }

    private fun extractSemesterId(html: String): String? {
        val doc = Jsoup.parse(html)
        val selected = doc.selectFirst("select[name=semester.id] option[selected]")?.attr("value")
        if (!selected.isNullOrBlank()) return selected
        return Regex("""semester\.id["']?\s*[:=]\s*["']?(\d+)["']?""")
            .find(html)?.groupValues?.getOrNull(1)
    }

    /**
     * Parses Shuwei (树维) EAMS TaskActivity blocks + grid slot assignments.
     * Typical JS:
     *   activity = new TaskActivity(actTeacherId, actTeacherName, courseId, courseName, roomId, roomName, validWeeks, ...);
     *   index = 0*unitCount+0;
     *   table0.activities[index][table0.activities[index].length]=activity;
     */
    fun parseShuweiScheduleHtml(html: String): List<CourseEntity> {
        val results = mutableListOf<CourseEntity>()
        val unitCount = Regex("""var\s+unitCount\s*=\s*(\d+)""").find(html)
            ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 12

        val activityRegex = Regex(
            """new\s+TaskActivity\(\s*[^,]*,\s*"([^"]*)"\s*,\s*[^,]*,\s*"([^"]*)"\s*,\s*[^,]*,\s*"([^"]*)"\s*,\s*"([01]+)"\s*\)"""
        )
        val indexRegex = Regex("""index\s*=\s*(\d+)\s*\*\s*unitCount\s*\+\s*(\d+)""")

        val lines = html.lines()
        var currentTeacher = ""
        var currentCourse = ""
        var currentRoom = ""
        var currentWeeks = ""
        val slots = mutableListOf<Pair<Int, Int>>()

        fun flushCurrent() {
            if (currentCourse.isBlank() || slots.isEmpty()) return
            val weeksLabel = formatValidWeeks(currentWeeks)
            // Group contiguous sections on the same day
            val groupedByDay = slots.groupBy({ it.first }, { it.second })
            for ((dayZeroBased, sectionList) in groupedByDay) {
                val sorted = sectionList.distinct().sorted()
                if (sorted.isEmpty()) continue
                var start = sorted.first()
                var prev = start
                for (i in 1 until sorted.size) {
                    val cur = sorted[i]
                    if (cur == prev + 1) {
                        prev = cur
                    } else {
                        results.add(
                            CourseEntity(
                                name = currentCourse.substringBefore("("),
                                teacher = currentTeacher,
                                location = currentRoom,
                                dayOfWeek = (dayZeroBased + 1).coerceIn(1, 7),
                                startSection = start + 1,
                                endSection = prev + 1,
                                weeksText = weeksLabel
                            )
                        )
                        start = cur
                        prev = cur
                    }
                }
                results.add(
                    CourseEntity(
                        name = currentCourse.substringBefore("("),
                        teacher = currentTeacher,
                        location = currentRoom,
                        dayOfWeek = (dayZeroBased + 1).coerceIn(1, 7),
                        startSection = start + 1,
                        endSection = prev + 1,
                        weeksText = weeksLabel
                    )
                )
            }
            slots.clear()
        }

        for (line in lines) {
            val actMatch = activityRegex.find(line)
            if (actMatch != null) {
                flushCurrent()
                currentTeacher = actMatch.groupValues[1].trim()
                currentCourse = actMatch.groupValues[2].trim()
                currentRoom = actMatch.groupValues[3].trim()
                currentWeeks = actMatch.groupValues[4].trim()
                continue
            }
            val idxMatch = indexRegex.find(line)
            if (idxMatch != null) {
                val day = idxMatch.groupValues[1].toIntOrNull() ?: continue
                val sec = idxMatch.groupValues[2].toIntOrNull() ?: continue
                if (sec < unitCount) {
                    slots.add(day to sec)
                }
            }
        }
        flushCurrent()

        return results.distinctBy {
            "${it.name}|${it.dayOfWeek}|${it.startSection}|${it.endSection}|${it.location}"
        }
    }

    private fun formatValidWeeks(bits: String): String {
        val activeWeeks = bits.mapIndexedNotNull { idx, c -> if (c == '1' && idx > 0) idx else null }
        if (activeWeeks.isEmpty()) return "全学期"
        val minW = activeWeeks.first()
        val maxW = activeWeeks.last()
        return if (activeWeeks.size == maxW - minW + 1) {
            "第${minW}-${maxW}周"
        } else {
            "第${activeWeeks.joinToString(",")}周"
        }
    }
}
