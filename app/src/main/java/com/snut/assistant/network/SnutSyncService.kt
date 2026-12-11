package com.snut.assistant.network

import android.util.Base64
import android.util.Log
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.ExamEntity
import com.snut.assistant.data.GradeEntity
import com.snut.assistant.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.jsoup.Jsoup
import java.security.MessageDigest

class SnutSyncService(private val sessionStore: SessionStore) {

    sealed interface LoginResult {
        data object Success : LoginResult
        data class CaptchaRequired(val message: String) : LoginResult
        data class Error(val message: String) : LoginResult
    }

    sealed interface SyncResult {
        data class Success(val courses: List<CourseEntity>) : SyncResult
        data class AuthExpired(val reason: String) : SyncResult
        data class Error(val message: String) : SyncResult
    }

    data class CapturedPageData(
        val courses: List<CourseEntity> = emptyList(),
        val exams: List<ExamEntity> = emptyList(),
        val grades: List<GradeEntity> = emptyList()
    )

    suspend fun loginWithPassword(studentId: String, password: String): LoginResult = withContext(Dispatchers.IO) {
        val cleanId = studentId.trim()
        if (cleanId.isBlank() || password.isBlank()) {
            return@withContext LoginResult.Error("请输入陕理工学号和教务系统密码")
        }

        try {
            val jar = MemoryCookieJar()
            val client = HttpClients.newSessionClient(jar)

            val loginUrl = "http://jwgl.snut.edu.cn/eams/loginExt.action"
            val getReq = Request.Builder()
                .url(loginUrl)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .get()
                .build()

            val (pageUrl, loginHtml) = client.newCall(getReq).execute().use { resp ->
                resp.request.url to resp.body?.string().orEmpty()
            }

            if (loginHtml.contains("ORA-00257")) {
                return@withContext LoginResult.Error("陕理工教务服务器数据库归档异常（ORA-00257），请待学校修复后再试")
            }

            val doc = Jsoup.parse(loginHtml, pageUrl.toString())
            val hasVisibleCaptcha = doc.selectFirst("input[name=captcha_response]:not([type=hidden])") != null
            if (hasVisibleCaptcha) {
                return@withContext LoginResult.CaptchaRequired(
                    "教务系统当前要求输入验证码，请点击下方「验证码网页登录」手动完成验证"
                )
            }

            // Extract dynamic UUID salt from: CryptoJS.SHA1('xxxxxxxx-...-' + form['password'].value)
            val saltPrefix = Regex("""CryptoJS\.SHA1\(\s*['"]([^'"]+)['"]\s*\+\s*form\['password'\]\.value\s*\)""")
                .find(loginHtml)?.groupValues?.getOrNull(1).orEmpty()

            val hashedPassword = if (saltPrefix.isNotBlank()) {
                sha1Hex(saltPrefix + password)
            } else {
                password
            }

            // Shuwei EAMS enforces a ~1.5s anti-fast-click cooldown between requests
            delay(1600)

            val form = FormBody.Builder()
                .add("username", cleanId)
                .add("password", hashedPassword)
                .add("encodedPassword", "")
                .add("session_locale", "zh_CN")
                .build()

            val postReq = Request.Builder()
                .url(loginUrl)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .header("Origin", "http://jwgl.snut.edu.cn")
                .header("Referer", loginUrl)
                .post(form)
                .build()

            var (finalUrl, finalBody) = client.newCall(postReq).execute().use { resp ->
                resp.request.url.toString() to resp.body?.string().orEmpty()
            }

            if (finalBody.contains("请不要过快点击") || finalBody.contains("过快")) {
                delay(2600)
                val retryRes = client.newCall(postReq).execute().use { resp ->
                    resp.request.url.toString() to resp.body?.string().orEmpty()
                }
                finalUrl = retryRes.first
                finalBody = retryRes.second
            }

            if (finalBody.contains("ORA-00257")) {
                return@withContext LoginResult.Error("教务服务器数据库异常（ORA-00257），请稍后重试")
            }

            if (finalUrl.contains("loginExt.action") || isLoginPage(finalUrl, finalBody)) {
                val errDoc = Jsoup.parse(finalBody)
                val errMsg = errDoc.selectFirst(".actionError, div.ui-state-error, span.error, font[color=red], #message")
                    ?.text()?.trim().orEmpty()
                if (errMsg.contains("验证码") || finalBody.contains("captcha_response")) {
                    return@withContext LoginResult.CaptchaRequired(
                        "教务系统要求输入验证码，请点击下方「验证码网页登录」完成验证"
                    )
                }
                return@withContext LoginResult.Error(
                    errMsg.ifBlank {
                        "学号或教务直连密码错误（默认走教务直连而非统一认证；如密码无误请点下方「统一身份认证网页登录」）"
                    }
                )
            }

            val jwglCookies = jar.cookieHeaderForDomain("jwgl.snut.edu.cn")
                .ifBlank { jar.cookieHeaderForDomain("snut.edu.cn") }
            if (jwglCookies.isBlank()) {
                return@withContext LoginResult.Error("未能获取教务系统登录 Cookie，请重试")
            }

            sessionStore.snutUsername = cleanId
            sessionStore.snutPassword = password
            sessionStore.snutCookies = jwglCookies
            sessionStore.snutDirectMode = true
            sessionStore.snutSessionExpired = false
            delay(1500)
            LoginResult.Success
        } catch (e: Exception) {
            LoginResult.Error("教务登录异常: ${e.message ?: "网络连接失败"}")
        }
    }

    private fun sha1Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun fetchExamsAndGrades(): Pair<List<ExamEntity>, List<GradeEntity>> = withContext(Dispatchers.IO) {
        val cookies = sessionStore.snutCookies
        if (cookies.isBlank()) return@withContext emptyList<ExamEntity>() to emptyList<GradeEntity>()

        // 1. Shuwei EAMS Exam Schedule
        var exams = emptyList<ExamEntity>()
        val examEntryHtml = safeGet("http://jwgl.snut.edu.cn/eams/stdExamTable.action", cookies).orEmpty()
        if (examEntryHtml.isNotBlank()) {
            exams = parseExamTableHtml(examEntryHtml)
            if (exams.isEmpty()) {
                val doc = Jsoup.parse(examEntryHtml)
                val batchIds = doc.select("select#examBatch option, select[name=examBatch.id] option")
                    .mapNotNull { it.attr("value").takeIf(String::isNotBlank) }
                    .distinct()
                    .take(3)
                for (bid in batchIds) {
                    val h = safeGet("http://jwgl.snut.edu.cn/eams/stdExamTable!examTable.action?examBatch.id=$bid", cookies).orEmpty()
                    val parsed = parseExamTableHtml(h)
                    if (parsed.isNotEmpty()) {
                        exams = parsed
                        break
                    }
                }
            }
        }
        if (exams.isEmpty()) {
            val directExamHtml = safeGet("http://jwgl.snut.edu.cn/eams/stdExamTable!examTable.action", cookies).orEmpty()
            exams = parseExamTableHtml(directExamHtml)
            val examCredits = extractCourseCreditsFromHtml(directExamHtml)
            if (examCredits.isNotEmpty()) {
                sessionStore.courseCreditsMap = sessionStore.courseCreditsMap + examCredits
            }
        } else {
            val examCredits = extractCourseCreditsFromHtml(examEntryHtml)
            if (examCredits.isNotEmpty()) {
                sessionStore.courseCreditsMap = sessionStore.courseCreditsMap + examCredits
            }
        }

        // 2. Shuwei EAMS Final Grades ("所有学期成绩" toolbar action -> historyCourseGrade.action)
        // Warm up person.action first in case EAMS initializes grade session context
        safeGet("http://jwgl.snut.edu.cn/eams/teach/grade/course/person.action", cookies)
        val gradeUrls = listOf(
            "http://jwgl.snut.edu.cn/eams/teach/grade/course/person!historyCourseGrade.action?projectType=MAJOR",
            "http://jwgl.snut.edu.cn/eams/teach/grade/course/person!historyCourseGrade.action",
            "http://jwgl.snut.edu.cn/eams/teach/grade/course/person!search.action?semesterId=&projectType="
        )
        var grades = emptyList<GradeEntity>()
        for (url in gradeUrls) {
            val h = safeGet(url, cookies).orEmpty()
            val parsed = parseGradeTableHtml(h)
            if (parsed.isNotEmpty()) {
                grades = parsed
                break
            }
        }

        exams to grades
    }

    fun parseCapturedPage(html: String): CapturedPageData = CapturedPageData(
        courses = parseShuweiScheduleHtml(html),
        exams = parseExamTableHtml(html),
        grades = parseGradeTableHtml(html)
    )

    private suspend fun safeGet(url: String, cookies: String): String? = runCatching {
        delay(1200)
        val req = Request.Builder()
            .url(url)
            .header("Cookie", cookies)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .get()
            .build()
        var body = HttpClients.shared.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) ""
            else {
                val b = resp.body?.string().orEmpty()
                if (isLoginPage(resp.request.url.toString(), b)) return@runCatching null
                b
            }
        }
        if (body.contains("请不要过快点击")) {
            delay(2500)
            body = HttpClients.shared.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
            }
        }
        body
    }.getOrNull()

    fun parseExamTableHtml(html: String): List<ExamEntity> {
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
            val timeIdx = headers.indexOfFirst { it.contains("考试时间") || it.contains("时间") }
            if (nameIdx < 0 || (dateIdx < 0 && timeIdx < 0)) continue

            val roomIdx = headers.indexOfFirst { it.contains("地点") || it.contains("考场") || it.contains("教室") }
            val seatIdx = headers.indexOfFirst { it.contains("座") }
            val typeIdx = headers.indexOfFirst { it.contains("类别") || it.contains("类型") || it.contains("性质") }

            for (tr in rows.drop(1)) {
                val cols = tr.select("td").map { it.text().trim() }
                val courseName = cols.getOrNull(nameIdx).orEmpty()
                val dateStr = if (dateIdx >= 0) cols.getOrNull(dateIdx).orEmpty() else ""
                val timeStr = if (timeIdx >= 0) cols.getOrNull(timeIdx).orEmpty() else ""
                val combinedTime = listOf(dateStr, timeStr).filter { it.isNotBlank() }.distinct().joinToString(" ")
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

    fun parseGradeTableHtml(html: String): List<GradeEntity> {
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

    suspend fun fetchSchedule(): SyncResult = withContext(Dispatchers.IO) {
        if (!sessionStore.hasSnutSession()) {
            if (sessionStore.snutDirectMode && sessionStore.hasSnutCredentials()) {
                when (val login = loginWithPassword(sessionStore.snutUsername, sessionStore.snutPassword)) {
                    is LoginResult.Success -> Unit
                    is LoginResult.CaptchaRequired -> return@withContext SyncResult.AuthExpired(login.message)
                    is LoginResult.Error -> return@withContext SyncResult.Error(login.message)
                }
            } else if (sessionStore.hasCasSession()) {
                SnutCasAuthService.silentSsoToEams(sessionStore)
            }
        }
        var cookies = sessionStore.snutCookies
        if (cookies.isBlank()) {
            return@withContext SyncResult.AuthExpired("尚未登录陕西理工大学教务系统")
        }

        try {
            // 1. Always load canonical courseTableForStd.action to obtain student `ids` & `semester.id`
            val scheduleEntryUrl = SessionStore.DEFAULT_SNUT_SCHEDULE_URL
            fun fetchEntry(cookieStr: String): Pair<String, String>? {
                val entryReq = Request.Builder()
                    .url(scheduleEntryUrl)
                    .header("Cookie", cookieStr)
                    .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                    .get()
                    .build()
                return HttpClients.shared.newCall(entryReq).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    val body = resp.body?.string().orEmpty()
                    if (isLoginPage(finalUrl, body) || resp.code == 401 || resp.code == 403 || (resp.code == 404 && finalUrl.contains("authserver"))) {
                        null
                    } else if (!resp.isSuccessful) {
                        "HTTP_ERR_${resp.code}" to ""
                    } else if (body.contains("ORA-00257")) {
                        "ORA_ERR" to ""
                    } else {
                        "OK" to body
                    }
                }
            }

            var entryRes = fetchEntry(cookies)
            if (entryRes == null) {
                if (sessionStore.snutDirectMode && sessionStore.hasSnutCredentials()) {
                    // Direct EAMS mode: silent auto re-login without captcha!
                    val reLogin = loginWithPassword(sessionStore.snutUsername, sessionStore.snutPassword)
                    if (reLogin is LoginResult.Success) {
                        cookies = sessionStore.snutCookies
                        entryRes = fetchEntry(cookies)
                    } else if (reLogin is LoginResult.Error) {
                        return@withContext SyncResult.Error(reLogin.message)
                    } else if (reLogin is LoginResult.CaptchaRequired) {
                        return@withContext SyncResult.AuthExpired(reLogin.message)
                    }
                } else if (SnutCasAuthService.silentSsoToEams(sessionStore)) {
                    // CAS unified auth mode: silent SSO renewal using saved CASTGC
                    cookies = sessionStore.snutCookies
                    entryRes = fetchEntry(cookies)
                }
            }
            if (entryRes == null) {
                return@withContext SyncResult.AuthExpired("登录会话已过期，请点击重新登录")
            }
            if (entryRes.first == "ORA_ERR") {
                return@withContext SyncResult.Error("陕理工教务服务器数据库异常（ORA-00257），请待学校修复后再试")
            }
            if (entryRes.first.startsWith("HTTP_ERR_")) {
                return@withContext SyncResult.Error("教务系统请求失败: HTTP ${entryRes.first.removePrefix("HTTP_ERR_")}")
            }
            val entryHtml = entryRes.second

            // If the page already contains TaskActivity, parse directly
            val directParsed = parseShuweiScheduleHtml(entryHtml)
            if (directParsed.isNotEmpty()) {
                val detectedWeek = syncCurrentTeachingWeekFromHome(cookies)
                    ?: extractTeachingWeekFromHtml(entryHtml)
                if (detectedWeek != null) {
                    sessionStore.currentTeachingWeek = detectedWeek
                }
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

            // Respect Shuwei EAMS rate limit between courseTableForStd.action and courseTable.action
            delay(1500)

            val tableReq = Request.Builder()
                .url("http://jwgl.snut.edu.cn/eams/courseTableForStd!courseTable.action")
                .header("Cookie", cookies)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .header("Referer", sessionStore.snutScheduleUrl)
                .post(formBuilder.build())
                .build()

            var tableHtml = HttpClients.shared.newCall(tableReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext SyncResult.Error("获取课表数据失败: HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                if (isLoginPage(resp.request.url.toString(), body)) {
                    return@withContext SyncResult.AuthExpired("教务登录已过期，请重新登录")
                }
                body
            }
            if (tableHtml.contains("请不要过快点击")) {
                delay(2500)
                tableHtml = HttpClients.shared.newCall(tableReq).execute().use { resp ->
                    resp.body?.string().orEmpty()
                }
            }

            val courses = parseShuweiScheduleHtml(tableHtml)
            val firstAct = tableHtml.lines().firstOrNull { it.contains("TaskActivity") }?.trim()?.take(180).orEmpty()
            Log.d("SnutParse", "ids=$ids semesterId=$semesterId tableLen=${tableHtml.length} courses=${courses.size} firstAct=$firstAct")
            if (courses.isEmpty()) {
                return@withContext SyncResult.Error("已连接教务系统，但当前学期未解析到课程数据")
            }
            val parsedCredits = extractCourseCreditsFromHtml(tableHtml)
            if (parsedCredits.isNotEmpty()) {
                sessionStore.courseCreditsMap = sessionStore.courseCreditsMap + parsedCredits
            }
            val detectedWeek = syncCurrentTeachingWeekFromHome(cookies)
                ?: extractTeachingWeekFromHtml(entryHtml)
                ?: extractTeachingWeekFromHtml(tableHtml)
            if (detectedWeek != null) {
                sessionStore.currentTeachingWeek = detectedWeek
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
     * Reads current teaching week from Shuwei EAMS homepage (`homeExt!main.action` -> `homeExt.action` -> `home.action`).
     * Exact SNUT EAMS markup:
     *   <div class="calendar-box"><div class="title">2026-2027 第 1 学期 第 <strong>15</strong> 教学周</div></div>
     */
    private suspend fun syncCurrentTeachingWeekFromHome(cookies: String): Int? {
        val homeUrls = listOf(
            "http://jwgl.snut.edu.cn/eams/homeExt!main.action",
            "http://jwgl.snut.edu.cn/eams/homeExt.action",
            "http://jwgl.snut.edu.cn/eams/home.action"
        )
        for (url in homeUrls) {
            val html = safeGet(url, cookies).orEmpty()
            val week = extractTeachingWeekFromHtml(html)
            Log.d("SnutWeek", "url=$url len=${html.length} week=$week")
            if (week != null) return week
        }
        return null
    }

    internal fun extractTeachingWeekFromHtml(html: String): Int? {
        if (html.isBlank()) return null
        val doc = runCatching { Jsoup.parse(html) }.getOrNull()
        // 1. Exact SNUT EAMS .calendar-box .title strong selector
        val calBoxStrong = doc?.selectFirst(".calendar-box .title strong")?.text()?.trim()?.toIntOrNull()
        if (calBoxStrong != null && calBoxStrong in 1..25) return calBoxStrong

        val calBoxTitle = doc?.selectFirst(".calendar-box .title")?.text().orEmpty()
        if (calBoxTitle.isNotBlank()) {
            val w = Regex("""第\s*(\d{1,2})\s*(?:教学)?周""").find(calBoxTitle)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (w != null && w in 1..25) return w
        }

        // 2. Fallback regexes on full text/html
        val text = doc?.text() ?: html
        val patterns = listOf(
            Regex("""第\s*(\d{1,2})\s*教学周"""),
            Regex("""教学周\s*[:：]?\s*第?\s*(\d{1,2})\s*周?"""),
            Regex("""当前周(?:次)?\s*[:：]?\s*第?\s*(\d{1,2})\s*周?"""),
            Regex("""\d{4}-\d{4}[^\n]{0,20}?第\s*(\d{1,2})\s*(?:教学)?周"""),
            Regex("""第\s*(\d{1,2})\s*周\s*[(（]?(?:星期|周[一二三四五六日天])""")
        )
        for (re in patterns) {
            val w = re.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: re.find(html)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (w != null && w in 1..25) return w
        }
        return null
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

        val teacherObjRegex = Regex("""name\s*:\s*["']([^"']+)["']""")
        val pushTeacherRegex = Regex("""actTeacherName\.push\(\s*["']([^"']+)["']\s*\)""")
        val indexRegex = Regex("""index\s*=\s*(\d+)\s*\*\s*unitCount\s*\+\s*(\d+)""")

        val lines = html.lines()
        var currentTeacher = ""
        var currentCourse = ""
        var currentRoom = ""
        var currentWeeks = ""
        val pendingTeachers = mutableListOf<String>()
        val slots = mutableListOf<Pair<Int, Int>>()

        fun unquoteJs(raw: String): String {
            val t = raw.trim()
            return if ((t.startsWith("\"") && t.endsWith("\"") && t.length >= 2) ||
                (t.startsWith("'") && t.endsWith("'") && t.length >= 2)
            ) {
                t.substring(1, t.length - 1).trim()
            } else {
                t
            }
        }

        fun extractTaskActivityArgs(line: String): List<String>? {
            val marker = "new TaskActivity("
            val startIdx = line.indexOf(marker)
            if (startIdx < 0) return null
            var i = startIdx + marker.length
            var parenDepth = 1
            var inSingle = false
            var inDouble = false
            var escaped = false
            val args = mutableListOf<String>()
            val current = StringBuilder()

            while (i < line.length && parenDepth > 0) {
                val ch = line[i]
                if (escaped) {
                    current.append(ch)
                    escaped = false
                } else if (ch == '\\') {
                    current.append(ch)
                    escaped = true
                } else if (inSingle) {
                    current.append(ch)
                    if (ch == '\'') inSingle = false
                } else if (inDouble) {
                    current.append(ch)
                    if (ch == '"') inDouble = false
                } else {
                    when (ch) {
                        '\'' -> {
                            inSingle = true
                            current.append(ch)
                        }
                        '"' -> {
                            inDouble = true
                            current.append(ch)
                        }
                        '(' -> {
                            parenDepth++
                            current.append(ch)
                        }
                        ')' -> {
                            parenDepth--
                            if (parenDepth == 0) {
                                args.add(current.toString().trim())
                            } else {
                                current.append(ch)
                            }
                        }
                        ',' -> {
                            if (parenDepth == 1) {
                                args.add(current.toString().trim())
                                current.clear()
                            } else {
                                current.append(ch)
                            }
                        }
                        else -> current.append(ch)
                    }
                }
                i++
            }
            return if (args.size >= 7) args else null
        }

        fun cleanCourseName(raw: String): String {
            return raw
                .replace(Regex("""["']?\s*\+\s*periodInfo\s*\+\s*["']?""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""["']?\s*\+\s*[a-zA-Z_][a-zA-Z0-9_]*\s*\+\s*["']?"""), "")
                // Strip only trailing EAMS course-code parentheses like (2025-2026-2-012345.01) or (12345.01),
                // while preserving semester part numbers like (一)/(二)/(上)/(下)/(I)/(II)
                .replace(Regex("""\s*[（(][A-Za-z0-9._-]{4,}[）)]\s*$"""), "")
                .replace("\"", "")
                .replace("'", "")
                .trim()
        }

        fun cleanRoomName(raw: String): String {
            return raw
                .replace(Regex("""["']?\s*\+\s*[a-zA-Z_][a-zA-Z0-9_]*\s*\+\s*["']?"""), "")
                .replace(Regex("""[（(](?:北区|南区|东区|西区|多媒体|语音室|普通教室)[^)）]*[)）]"""), "")
                .replace("\"", "")
                .replace("'", "")
                .trim()
        }

        fun flushCurrent() {
            if (currentCourse.isBlank() || slots.isEmpty()) return
            val cleanedName = cleanCourseName(currentCourse)
            if (cleanedName.isBlank()) {
                slots.clear()
                return
            }
            val cleanedRoom = cleanRoomName(currentRoom)
            val weeksLabel = formatValidWeeks(currentWeeks)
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
                                name = cleanedName,
                                teacher = currentTeacher,
                                location = cleanedRoom,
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
                        name = cleanedName,
                        teacher = currentTeacher,
                        location = cleanedRoom,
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
            // Only replace pendingTeachers when the line actually declares teacher objects (NOT on `for (... actTeachers.length ...)` loops!)
            val objNames = teacherObjRegex.findAll(line)
                .map { it.groupValues[1].trim() }
                .filter { it.isNotBlank() }
                .toList()
            if (objNames.isNotEmpty() && (line.contains("teacher", ignoreCase = true) || line.contains("actTeachers"))) {
                pendingTeachers.clear()
                pendingTeachers.addAll(objNames)
            }
            val pushedNames = pushTeacherRegex.findAll(line)
                .map { it.groupValues[1].trim() }
                .filter { it.isNotBlank() }
                .toList()
            if (pushedNames.isNotEmpty()) {
                pendingTeachers.addAll(pushedNames)
            }
            val args = extractTaskActivityArgs(line)
            if (args != null) {
                flushCurrent()
                val rawTeacherArg = args[1].trim()
                currentTeacher = if (rawTeacherArg.startsWith("\"") || rawTeacherArg.startsWith("'")) {
                    unquoteJs(rawTeacherArg)
                } else {
                    pendingTeachers.distinct().joinToString(",")
                }
                pendingTeachers.clear()
                currentCourse = unquoteJs(args[3])
                currentRoom = unquoteJs(args[5])
                currentWeeks = unquoteJs(args[6])
                pendingTeachers.clear()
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
            "${it.name}|${it.dayOfWeek}|${it.startSection}|${it.endSection}|${it.weeksText}|${it.location}"
        }
    }

    /**
     * Fetches student basic academic profile (姓名、专业、入校时间、预计毕业时间)
     * from Shuwei EAMS stdDetail.action and caches it locally in SessionStore.
     */
    suspend fun fetchStudentProfile(): Boolean = withContext(Dispatchers.IO) {
        val cookies = sessionStore.snutCookies
        if (cookies.isBlank()) return@withContext false
        try {
            delay(1200)
            val req = Request.Builder()
                .url("http://jwgl.snut.edu.cn/eams/stdDetail.action")
                .header("Cookie", cookies)
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .header("Referer", "http://jwgl.snut.edu.cn/eams/home.action")
                .get()
                .build()
            var html = HttpClients.shared.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                val body = resp.body?.string().orEmpty()
                if (isLoginPage(resp.request.url.toString(), body)) return@withContext false
                body
            }
            if (html.contains("请不要过快点击")) {
                delay(2400)
                html = HttpClients.shared.newCall(req).execute().use { resp ->
                    resp.body?.string().orEmpty()
                }
            }
            val doc = Jsoup.parse(html)
            val kv = mutableMapOf<String, String>()
            for (tr in doc.select("table tr")) {
                val cells = tr.select("td, th")
                var i = 0
                while (i + 1 < cells.size) {
                    val k = cells[i].text().replace("：", "").replace(":", "").replace("\u00A0", "").trim()
                    val v = cells[i + 1].text().replace("\u00A0", "").trim()
                    if (k.isNotBlank() && v.isNotBlank() && k.length <= 12) {
                        kv.putIfAbsent(k, v)
                    }
                    i += 2
                }
            }

            val name = kv.entries.firstOrNull { it.key == "姓名" || it.key.endsWith("姓名") }?.value.orEmpty()
            val major = kv.entries.firstOrNull { it.key == "专业" || it.key.contains("专业名称") }?.value.orEmpty()
            val gradeStr = kv.entries.firstOrNull { it.key == "年级" }?.value.orEmpty()
            val durationYears = kv.entries.firstOrNull { it.key == "学制" }?.value
                ?.let { Regex("""\d+""").find(it)?.value?.toIntOrNull() }
                ?.coerceIn(2, 6) ?: 4

            val enrollRaw = kv.entries.firstOrNull { it.key.contains("入校") || it.key.contains("入学") }?.value.orEmpty()
            val gradRaw = kv.entries.firstOrNull { it.key.contains("预计毕业") || it.key.contains("毕业时间") || it.key.contains("毕业日期") }?.value.orEmpty()

            val enrollYear = Regex("""(20\d{2})""").find(enrollRaw)?.groupValues?.get(1)?.toIntOrNull()
                ?: Regex("""(20\d{2})""").find(gradeStr)?.groupValues?.get(1)?.toIntOrNull()
                ?: Regex("""^(20\d{2})""").find(sessionStore.snutUsername)?.groupValues?.get(1)?.toIntOrNull()

            val enrollDate = normalizeDateYmd(enrollRaw) ?: enrollYear?.let { "$it-09-01" }.orEmpty()
            val gradDate = normalizeDateYmd(gradRaw) ?: enrollYear?.let { "${it + durationYears}-06-30" }.orEmpty()

            if (name.isNotBlank()) sessionStore.studentName = name
            if (major.isNotBlank()) sessionStore.studentMajor = major
            if (enrollDate.isNotBlank()) sessionStore.studentEnrollDate = enrollDate
            if (gradDate.isNotBlank()) sessionStore.studentExpectedGradDate = gradDate
            name.isNotBlank() || major.isNotBlank() || gradDate.isNotBlank()
        } catch (_: Exception) {
            false
        }
    }

    private fun normalizeDateYmd(raw: String): String? {
        if (raw.isBlank()) return null
        val m = Regex("""(20\d{2})[-/.年](\d{1,2})[-/.月](\d{1,2})""").find(raw)
        if (m != null) {
            val y = m.groupValues[1]
            val mo = m.groupValues[2].padStart(2, '0')
            val d = m.groupValues[3].padStart(2, '0')
            return "$y-$mo-$d"
        }
        val ym = Regex("""(20\d{2})[-/.年](\d{1,2})""").find(raw)
        if (ym != null) {
            val y = ym.groupValues[1]
            val mo = ym.groupValues[2].padStart(2, '0')
            return "$y-$mo-30"
        }
        return null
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
