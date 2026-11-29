package com.snut.assistant.network

import com.snut.assistant.data.AssignmentEntity
import com.snut.assistant.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.jsoup.Jsoup
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ChaoxingSyncService(private val sessionStore: SessionStore) {

    sealed interface SyncResult {
        data class Success(
            val courseCount: Int,
            val assignments: List<AssignmentEntity>
        ) : SyncResult
        data class AuthExpired(val reason: String) : SyncResult
        data class Error(val message: String) : SyncResult
    }

    private data class CourseRef(
        val courseId: String,
        val classId: String,
        val cpi: String,
        val name: String
    )

    private data class MiddleParams(
        val workEnc: String,
        val examEnc: String,
        val stuEnc: String,
        val openc: String
    )

    suspend fun fetchAssignments(): SyncResult = withContext(Dispatchers.IO) {
        val cookies = sessionStore.chaoxingCookies
        if (!sessionStore.hasChaoxingSession()) {
            return@withContext SyncResult.AuthExpired("尚未登录学习通")
        }

        try {
            val courses = fetchCourses(cookies)
                ?: return@withContext SyncResult.AuthExpired("学习通登录已失效，请重新登录")

            val collected = mutableListOf<AssignmentEntity>()
            for (course in courses) {
                delay(300)
                val params = fetchMiddleParams(cookies, course) ?: continue

                if (params.workEnc.isNotBlank()) {
                    delay(200)
                    collected.addAll(fetchWorkList(cookies, course, params))
                }
                if (params.examEnc.isNotBlank()) {
                    delay(200)
                    collected.addAll(fetchExamList(cookies, course, params))
                }
            }

            sessionStore.lastChaoxingSyncAt = System.currentTimeMillis()
            SyncResult.Success(
                courseCount = courses.size,
                assignments = collected.distinctBy { it.id }
            )
        } catch (e: Exception) {
            SyncResult.Error("学习通同步异常: ${e.message ?: "网络错误"}")
        }
    }

    private fun fetchCourses(cookies: String): List<CourseRef>? {
        // Primary endpoint used by mooc2-ans course list (POST courselistdata)
        val form = FormBody.Builder()
            .add("courseType", "1")
            .add("courseFolderId", "0")
            .add("query", "")
            .add("superstarClass", "")
            .add("pageHeader", "0")
            .build()

        val postReq = Request.Builder()
            .url("https://mooc2-ans.chaoxing.com/mooc2-ans/visit/courselistdata")
            .header("Cookie", cookies)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .header("Referer", "https://mooc2-ans.chaoxing.com/mooc2-ans/visit/interaction")
            .post(form)
            .build()

        HttpClients.shared.newCall(postReq).execute().use { resp ->
            val finalUrl = resp.request.url.toString()
            val html = resp.body?.string().orEmpty()
            if (finalUrl.contains("passport2.chaoxing.com/login")) {
                return null
            }
            val parsed = parseCourseListHtml(html)
            if (parsed.isNotEmpty()) return parsed
        }

        // Fallback: GET visit/interaction directly
        val fallbackReq = Request.Builder()
            .url("https://mooc2-ans.chaoxing.com/mooc2-ans/visit/interaction")
            .header("Cookie", cookies)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .get()
            .build()

        HttpClients.shared.newCall(fallbackReq).execute().use { resp ->
            val finalUrl = resp.request.url.toString()
            val html = resp.body?.string().orEmpty()
            if (finalUrl.contains("passport2.chaoxing.com/login")) {
                return null
            }
            return parseCourseListHtml(html)
        }
    }

    private fun parseCourseListHtml(html: String): List<CourseRef> {
        val doc = Jsoup.parse(html)
        val refs = mutableListOf<CourseRef>()

        for (el in doc.select("li.course, div.course-info, li[courseid]")) {
            val innerHtml = el.html()
            val courseId = el.attr("courseid").ifBlank {
                el.selectFirst("input[name=courseId], input.courseId")?.attr("value").orEmpty()
            }.ifBlank {
                Regex("""courseid=(\d+)""", RegexOption.IGNORE_CASE).find(innerHtml)?.groupValues?.getOrNull(1).orEmpty()
            }

            val classId = el.attr("clazzid").ifBlank {
                el.selectFirst("input[name=clazzId], input.clazzId, input[name=classId]")?.attr("value").orEmpty()
            }.ifBlank {
                Regex("""clazzid=(\d+)""", RegexOption.IGNORE_CASE).find(innerHtml)?.groupValues?.getOrNull(1).orEmpty()
            }

            val cpi = el.attr("cpi").ifBlank {
                el.selectFirst("input[name=cpi]")?.attr("value").orEmpty()
            }.ifBlank {
                Regex("""cpi=(\d+)""", RegexOption.IGNORE_CASE).find(innerHtml)?.groupValues?.getOrNull(1).orEmpty()
            }

            val name = el.selectFirst(".course-name, h3, .name, span.course-name")?.text()?.trim().orEmpty()
                .ifBlank { "未知课程" }

            if (courseId.isNotBlank() && classId.isNotBlank()) {
                refs.add(CourseRef(courseId, classId, cpi, name))
            }
        }
        return refs.distinctBy { "${it.courseId}_${it.classId}" }
    }

    private fun fetchMiddleParams(cookies: String, course: CourseRef): MiddleParams? {
        val middleUrl = buildString {
            append("https://mooc1.chaoxing.com/visit/stucoursemiddle")
            append("?courseid=").append(course.courseId)
            append("&clazzid=").append(course.classId)
            if (course.cpi.isNotBlank()) append("&cpi=").append(course.cpi)
            append("&ismooc2=1&v=2")
        }
        val req = Request.Builder()
            .url(middleUrl)
            .header("Cookie", cookies)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .get()
            .build()

        return HttpClients.shared.newCall(req).execute().use { resp ->
            val html = resp.body?.string().orEmpty()
            val doc = Jsoup.parse(html)

            val workEnc = doc.selectFirst("#workEnc, input[name=workEnc]")?.attr("value").orEmpty()
                .ifBlank { Regex("""workEnc["']?\s*[:=]\s*["']([a-fA-F0-9]{16,})["']""").find(html)?.groupValues?.getOrNull(1).orEmpty() }

            val examEnc = doc.selectFirst("#examEnc, input[name=examEnc]")?.attr("value").orEmpty()
                .ifBlank { Regex("""examEnc["']?\s*[:=]\s*["']([a-fA-F0-9]{16,})["']""").find(html)?.groupValues?.getOrNull(1).orEmpty() }

            val stuEnc = doc.selectFirst("#enc, input[name=enc]")?.attr("value").orEmpty()
                .ifBlank { Regex("""stuenc["']?\s*[:=]\s*["']([a-fA-F0-9]{16,})["']""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.getOrNull(1).orEmpty() }

            val openc = doc.selectFirst("#openc, input[name=openc]")?.attr("value").orEmpty()

            if (workEnc.isBlank() && examEnc.isBlank()) null
            else MiddleParams(workEnc, examEnc, stuEnc, openc)
        }
    }

    private fun fetchWorkList(
        cookies: String,
        course: CourseRef,
        params: MiddleParams
    ): List<AssignmentEntity> {
        val listUrl = buildString {
            append("https://mooc1.chaoxing.com/mooc2/work/list")
            append("?courseId=").append(course.courseId)
            append("&classId=").append(course.classId)
            if (course.cpi.isNotBlank()) append("&cpi=").append(course.cpi)
            append("&ut=s")
            if (params.openc.isNotBlank()) append("&openc=").append(params.openc)
            append("&enc=").append(params.workEnc)
            append("&t=").append(System.currentTimeMillis())
            if (params.stuEnc.isNotBlank()) append("&stuenc=").append(params.stuEnc)
            append("&isdisplaytable=2")
        }

        val req = Request.Builder()
            .url(listUrl)
            .header("Cookie", cookies)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .get()
            .build()

        val html = HttpClients.shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            resp.body?.string().orEmpty()
        }

        val doc = Jsoup.parse(html)
        val items = mutableListOf<AssignmentEntity>()

        for (li in doc.select(".bottomList ul li, .bottomList li, ul.list li, li[data]")) {
            val title = li.selectFirst(".overHidden2, .tit, p.overHidden2, a")?.text()?.trim().orEmpty()
            if (title.isBlank()) continue

            val statusText = li.selectFirst(".status, .fr, span.status")?.text()?.trim().orEmpty()
                .ifBlank { "未知状态" }
            val isSubmitted = statusText.contains("已交") ||
                statusText.contains("已提交") ||
                statusText.contains("已完成") ||
                statusText.contains("待批阅")

            val detailUrl = li.attr("data").ifBlank {
                li.selectFirst("a[href]")?.attr("abs:href").orEmpty()
            }

            val timeHint = li.selectFirst(".time, .endTime, p.time, p:contains(剩余), p:contains(截止), span.time")
                ?.text()?.trim().orEmpty()

            val (deadlineMillis, deadlineLabel) = if (timeHint.isNotBlank()) {
                parseDeadlineText(timeHint)
            } else if (!isSubmitted && detailUrl.startsWith("http")) {
                fetchDeadlineFromDetail(cookies, detailUrl)
            } else {
                null to "未提供截止时间"
            }

            items.add(
                AssignmentEntity(
                    id = "work_${course.courseId}_${title.hashCode()}",
                    title = title,
                    courseName = course.name,
                    statusText = statusText,
                    deadlineEpochMillis = deadlineMillis,
                    deadlineText = deadlineLabel,
                    detailUrl = detailUrl,
                    isSubmitted = isSubmitted
                )
            )
        }
        return items
    }

    private fun fetchExamList(
        cookies: String,
        course: CourseRef,
        params: MiddleParams
    ): List<AssignmentEntity> {
        val listUrl = buildString {
            append("https://mooc1.chaoxing.com/mooc2/exam/list")
            append("?courseId=").append(course.courseId)
            append("&classId=").append(course.classId)
            if (course.cpi.isNotBlank()) append("&cpi=").append(course.cpi)
            append("&ut=s")
            if (params.openc.isNotBlank()) append("&openc=").append(params.openc)
            append("&enc=").append(params.examEnc)
            append("&t=").append(System.currentTimeMillis())
            if (params.stuEnc.isNotBlank()) append("&stuenc=").append(params.stuEnc)
        }

        val req = Request.Builder()
            .url(listUrl)
            .header("Cookie", cookies)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .get()
            .build()

        val html = HttpClients.shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            resp.body?.string().orEmpty()
        }

        val doc = Jsoup.parse(html)
        val items = mutableListOf<AssignmentEntity>()

        for (li in doc.select(".bottomList ul li, .bottomList li, ul.list li, li[data]")) {
            val title = li.selectFirst(".overHidden2, .tit, p.overHidden2, a")?.text()?.trim().orEmpty()
            if (title.isBlank()) continue

            val statusText = li.selectFirst(".status, .fr, span.status")?.text()?.trim().orEmpty()
                .ifBlank { "考试" }
            val isSubmitted = statusText.contains("已交") ||
                statusText.contains("已完成") ||
                statusText.contains("已结束") ||
                statusText.contains("待批阅")

            val timeHint = li.selectFirst(".time, .endTime, p.time, p:contains(剩余), p:contains(截止), p:contains(时间)")
                ?.text()?.trim().orEmpty()
            val (deadlineMillis, deadlineLabel) = if (timeHint.isNotBlank()) {
                parseDeadlineText(timeHint)
            } else {
                null to "详见学习通考试页面"
            }

            items.add(
                AssignmentEntity(
                    id = "exam_${course.courseId}_${title.hashCode()}",
                    title = "[考试] $title",
                    courseName = course.name,
                    statusText = statusText,
                    deadlineEpochMillis = deadlineMillis,
                    deadlineText = deadlineLabel,
                    detailUrl = li.attr("data"),
                    isSubmitted = isSubmitted
                )
            )
        }
        return items
    }

    private fun fetchDeadlineFromDetail(cookies: String, detailUrl: String): Pair<Long?, String> {
        return try {
            val req = Request.Builder()
                .url(detailUrl)
                .header("Cookie", cookies)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .get()
                .build()
            val html = HttpClients.shared.newCall(req).execute().use { it.body?.string().orEmpty() }
            val text = Jsoup.parse(html).text()
            parseDeadlineText(text)
        } catch (_: Exception) {
            null to "未解析到截止时间"
        }
    }

    internal fun parseDeadlineText(text: String): Pair<Long?, String> {
        val fullMatch = Regex("""(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2})""").findAll(text).lastOrNull()
        if (fullMatch != null) {
            val raw = fullMatch.groupValues[1]
            val millis = tryParseDate(raw, "yyyy-MM-dd HH:mm")
            return millis to raw
        }

        val shortMatch = Regex("""(\d{2}-\d{2}\s+\d{2}:\d{2})""").findAll(text).lastOrNull()
        if (shortMatch != null) {
            val raw = shortMatch.groupValues[1]
            val year = Calendar.getInstance().get(Calendar.YEAR)
            val millis = tryParseDate("$year-$raw", "yyyy-MM-dd HH:mm")
            return millis to "$year-$raw"
        }

        val remainDaysHours = Regex("""剩余\s*(\d+)\s*天(?:\s*(\d+)\s*小时)?""").find(text)
        if (remainDaysHours != null) {
            val days = remainDaysHours.groupValues[1].toLongOrNull() ?: 0L
            val hours = remainDaysHours.groupValues[2].toLongOrNull() ?: 0L
            val target = System.currentTimeMillis() + (days * 24 + hours) * 3600_000L
            val label = if (hours > 0) "约 ${days} 天 ${hours} 小时后截止" else "约 ${days} 天后截止"
            return target to label
        }

        val remainHours = Regex("""剩余\s*(\d+)\s*小时""").find(text)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (remainHours != null) {
            val target = System.currentTimeMillis() + remainHours * 3600_000L
            return target to "约 ${remainHours} 小时后截止"
        }

        val remainMins = Regex("""剩余\s*(\d+)\s*分钟""").find(text)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (remainMins != null) {
            val target = System.currentTimeMillis() + remainMins * 60_000L
            return target to "约 ${remainMins} 分钟后截止"
        }

        return null to "未提供截止时间"
    }

    private fun tryParseDate(input: String, pattern: String): Long? {
        return try {
            SimpleDateFormat(pattern, Locale.CHINA).parse(input)?.time
        } catch (_: Exception) {
            null
        }
    }
}
