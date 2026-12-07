package com.snut.assistant.network

import android.util.Base64
import com.snut.assistant.data.AssignmentEntity
import com.snut.assistant.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class ChaoxingSyncService(private val sessionStore: SessionStore) {

    sealed interface LoginResult {
        data object Success : LoginResult
        data class CaptchaRequired(val message: String) : LoginResult
        data class Error(val message: String) : LoginResult
    }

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

    suspend fun loginWithPassword(phone: String, password: String): LoginResult = withContext(Dispatchers.IO) {
        val cleanPhone = phone.trim()
        if (cleanPhone.isBlank() || password.isBlank()) {
            return@withContext LoginResult.Error("请输入学习通手机号和密码")
        }
        try {
            val jar = MemoryCookieJar()
            val client = HttpClients.newSessionClient(jar)

            val encPhone = aesEncryptChaoxing(cleanPhone)
            val encPwd = aesEncryptChaoxing(password)

            val form = FormBody.Builder()
                .add("fid", "-1")
                .add("uname", encPhone)
                .add("password", encPwd)
                .add("refer", "https%3A%2F%2Fi.chaoxing.com")
                .add("t", "true")
                .add("forbidotherlogin", "0")
                .add("validate", "")
                .add("doubleFactorLogin", "0")
                .add("independentId", "0")
                .build()

            val req = Request.Builder()
                .url("https://passport2.chaoxing.com/fanyalogin")
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Origin", "https://passport2.chaoxing.com")
                .header("Referer", SessionStore.CHAOXING_LOGIN_URL)
                .post(form)
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                if (json == null) {
                    return@withContext LoginResult.Error("学习通返回异常响应（HTTP ${resp.code}）")
                }
                val ok = json.optBoolean("status", false)
                if (!ok) {
                    val msg = json.optString("msg2").ifBlank {
                        json.optString("msg").ifBlank { "学习通账号或密码错误" }
                    }
                    return@withContext if (msg.contains("验证") || msg.contains("滑块") || msg.contains("安全")) {
                        LoginResult.CaptchaRequired("学习通触发安全验证：$msg，请点击下方「网页辅助登录」完成验证")
                    } else {
                        LoginResult.Error(msg)
                    }
                }
            }

            val cookieHeader = jar.cookieHeaderForDomain("chaoxing.com")
            if (!cookieHeader.contains("UID") && !cookieHeader.contains("_uid")) {
                return@withContext LoginResult.Error("登录成功但未获取到学习通会话 Cookie，请稍后重试")
            }

            sessionStore.chaoxingPhone = cleanPhone
            sessionStore.chaoxingPassword = password
            sessionStore.chaoxingCookies = cookieHeader
            LoginResult.Success
        } catch (e: Exception) {
            LoginResult.Error("学习通登录失败: ${e.message ?: "网络连接异常"}")
        }
    }

    private fun aesEncryptChaoxing(plainText: String): String {
        val keyBytes = CHAOXING_AES_KEY.toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(keyBytes))
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    suspend fun fetchAssignments(): SyncResult = withContext(Dispatchers.IO) {
        if (!sessionStore.hasChaoxingSession() && sessionStore.hasChaoxingCredentials()) {
            when (val login = loginWithPassword(sessionStore.chaoxingPhone, sessionStore.chaoxingPassword)) {
                is LoginResult.Success -> Unit
                is LoginResult.CaptchaRequired -> return@withContext SyncResult.AuthExpired(login.message)
                is LoginResult.Error -> return@withContext SyncResult.AuthExpired(login.message)
            }
        }
        var cookies = sessionStore.chaoxingCookies
        if (!sessionStore.hasChaoxingSession()) {
            return@withContext SyncResult.AuthExpired("尚未登录学习通")
        }

        try {
            var courses = fetchCourses(cookies)
            if (courses == null && sessionStore.hasChaoxingCredentials()) {
                val reLogin = loginWithPassword(sessionStore.chaoxingPhone, sessionStore.chaoxingPassword)
                if (reLogin is LoginResult.Success) {
                    cookies = sessionStore.chaoxingCookies
                    courses = fetchCourses(cookies)
                }
            }
            if (courses == null) {
                return@withContext SyncResult.AuthExpired("学习通登录已失效，请重新登录")
            }

            // Parallelize course scanning with bounded concurrency (4x-6x faster than sequential!)
            val semaphore = Semaphore(4)
            val collected = coroutineScope {
                courses.map { course ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            val params = fetchMiddleParams(cookies, course) ?: return@withPermit emptyList()
                            val worksDeferred = if (params.workEnc.isNotBlank()) {
                                async<List<AssignmentEntity>> {
                                    runCatching { fetchWorkList(cookies, course, params) }.getOrDefault(emptyList())
                                }
                            } else {
                                null
                            }
                            val examsDeferred = if (params.examEnc.isNotBlank()) {
                                async<List<AssignmentEntity>> {
                                    runCatching { fetchExamList(cookies, course, params) }.getOrDefault(emptyList())
                                }
                            } else {
                                null
                            }
                            buildList {
                                worksDeferred?.await()?.let { addAll(it) }
                                examsDeferred?.await()?.let { addAll(it) }
                            }
                        }
                    }
                }.awaitAll().flatten()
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
                parseDeadlineText(timeHint, allowBareTimestamp = true)
            } else if (!isSubmitted && detailUrl.startsWith("http")) {
                fetchDeadlineFromDetail(cookies, detailUrl)
            } else {
                null to "无截止时间"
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
            // Detail pages always contain "开始时间" / "发布时间"; never fall back to bare timestamps!
            parseDeadlineText(text, allowBareTimestamp = false)
        } catch (_: Exception) {
            null to "无截止时间"
        }
    }

    internal fun parseDeadlineText(
        text: String,
        allowBareTimestamp: Boolean = true
    ): Pair<Long?, String> {
        val clean = text.replace('\u00A0', ' ').trim()
        if (clean.isBlank()) return null to "无截止时间"

        // 1. Explicit "no deadline" markers (e.g. 截止时间：无 / 不限 / 暂无)
        val noDeadlineRegex = Regex("""(?:截止时间|结束时间|提交截止|作答截止|截止日期)\s*[:：]?\s*(?:无|不限|无限制|暂无|永久|长期|—|-{2,})""")
        if (noDeadlineRegex.containsMatchIn(clean)) {
            return null to "无截止时间"
        }

        // 2. Explicit deadline timestamp labeled with 截止/结束/至
        val labeledFull = Regex("""(?:截止时间|结束时间|提交截止|作答截止|截止日期|截止|结束|至)\s*[:：]?\s*(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2})""")
            .findAll(clean).lastOrNull()
        if (labeledFull != null) {
            val raw = labeledFull.groupValues[1]
            return tryParseDate(raw, "yyyy-MM-dd HH:mm") to raw
        }

        val labeledShort = Regex("""(?:截止时间|结束时间|提交截止|作答截止|截止日期|截止|结束|至)\s*[:：]?\s*(\d{2}-\d{2}\s+\d{2}:\d{2})""")
            .findAll(clean).lastOrNull()
        if (labeledShort != null) {
            val raw = labeledShort.groupValues[1]
            val year = Calendar.getInstance().get(Calendar.YEAR)
            return tryParseDate("$year-$raw", "yyyy-MM-dd HH:mm") to "$year-$raw"
        }

        // 3. Explicit start~end time range -> take the END timestamp
        val rangeFull = Regex("""\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}\s*[~～至—-]+\s*(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2})""")
            .find(clean)
        if (rangeFull != null) {
            val raw = rangeFull.groupValues[1]
            return tryParseDate(raw, "yyyy-MM-dd HH:mm") to raw
        }

        val rangeShort = Regex("""\d{2}-\d{2}\s+\d{2}:\d{2}\s*[~～至—-]+\s*(\d{2}-\d{2}\s+\d{2}:\d{2})""")
            .find(clean)
        if (rangeShort != null) {
            val raw = rangeShort.groupValues[1]
            val year = Calendar.getInstance().get(Calendar.YEAR)
            return tryParseDate("$year-$raw", "yyyy-MM-dd HH:mm") to "$year-$raw"
        }

        // 4. Relative remaining countdown ("剩余 X 天 Y 小时")
        val remainDaysHours = Regex("""剩余\s*(\d+)\s*天(?:\s*(\d+)\s*小时)?""").find(clean)
        if (remainDaysHours != null) {
            val days = remainDaysHours.groupValues[1].toLongOrNull() ?: 0L
            val hours = remainDaysHours.groupValues[2].toLongOrNull() ?: 0L
            val target = System.currentTimeMillis() + (days * 24 + hours) * 3600_000L
            val label = if (hours > 0) "约 ${days} 天 ${hours} 小时后截止" else "约 ${days} 天后截止"
            return target to label
        }

        val remainHours = Regex("""剩余\s*(\d+)\s*小时""").find(clean)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (remainHours != null) {
            val target = System.currentTimeMillis() + remainHours * 3600_000L
            return target to "约 ${remainHours} 小时后截止"
        }

        val remainMins = Regex("""剩余\s*(\d+)\s*分钟""").find(clean)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (remainMins != null) {
            val target = System.currentTimeMillis() + remainMins * 60_000L
            return target to "约 ${remainMins} 分钟后截止"
        }

        // 5. Bare timestamp fallback ONLY on compact list card hints and NEVER if labeled as start/publish time
        if (allowBareTimestamp) {
            val isStartOnly = Regex("""(?:开始时间|开始于|开放时间|发布时间|创建时间|提交时间|开始\s*[:：]|发布\s*[:：])""").containsMatchIn(clean) &&
                !Regex("""(?:截止|结束|到期)""").containsMatchIn(clean)
            if (!isStartOnly) {
                val fullMatch = Regex("""(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2})""").findAll(clean).lastOrNull()
                if (fullMatch != null) {
                    val raw = fullMatch.groupValues[1]
                    val before = clean.substring(0, fullMatch.range.first).takeLast(12)
                    if (!Regex("""(?:开始|开放|发布|创建|提交)""").containsMatchIn(before)) {
                        return tryParseDate(raw, "yyyy-MM-dd HH:mm") to raw
                    }
                }
                val shortMatch = Regex("""(\d{2}-\d{2}\s+\d{2}:\d{2})""").findAll(clean).lastOrNull()
                if (shortMatch != null) {
                    val raw = shortMatch.groupValues[1]
                    val before = clean.substring(0, shortMatch.range.first).takeLast(12)
                    if (!Regex("""(?:开始|开放|发布|创建|提交)""").containsMatchIn(before)) {
                        val year = Calendar.getInstance().get(Calendar.YEAR)
                        return tryParseDate("$year-$raw", "yyyy-MM-dd HH:mm") to "$year-$raw"
                    }
                }
            }
        }

        return null to "无截止时间"
    }

    private fun tryParseDate(input: String, pattern: String): Long? {
        return try {
            SimpleDateFormat(pattern, Locale.CHINA).parse(input)?.time
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val CHAOXING_AES_KEY = "u2oh6Vu^HWe4_AES"
    }
}
