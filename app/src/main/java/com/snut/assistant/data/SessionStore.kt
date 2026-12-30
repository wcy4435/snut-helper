package com.snut.assistant.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore

class SessionStore(context: Context) {
    private val prefs: SharedPreferences = getOrCreatePrefs(context.applicationContext)

    var snutCookies: String
        get() = prefs.getString(KEY_SNUT_COOKIES, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SNUT_COOKIES, value).apply()

    var casCookies: String
        get() = prefs.getString(KEY_CAS_COOKIES, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CAS_COOKIES, value).apply()

    var snutDirectMode: Boolean
        get() = prefs.getBoolean(KEY_SNUT_DIRECT_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_SNUT_DIRECT_MODE, value).apply()

    fun hasCasSession(): Boolean = casCookies.contains("CASTGC") || casCookies.trim().length > 10

    var snutScheduleUrl: String
        get() = prefs.getString(KEY_SNUT_SCHEDULE_URL, DEFAULT_SNUT_SCHEDULE_URL) ?: DEFAULT_SNUT_SCHEDULE_URL
        set(value) = prefs.edit().putString(KEY_SNUT_SCHEDULE_URL, value).apply()

    var chaoxingCookies: String
        get() = prefs.getString(KEY_CHAOXING_COOKIES, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CHAOXING_COOKIES, value).apply()

    var lastSnutSyncAt: Long
        get() = prefs.getLong(KEY_LAST_SNUT_SYNC, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SNUT_SYNC, value).apply()

    var lastChaoxingSyncAt: Long
        get() = prefs.getLong(KEY_LAST_CHAOXING_SYNC, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_CHAOXING_SYNC, value).apply()

    var classRemindMinutesBefore: Int
        get() = prefs.getInt(KEY_CLASS_REMIND_MIN, 20)
        set(value) = prefs.edit().putInt(KEY_CLASS_REMIND_MIN, value).apply()

    var notifyHomework24h: Boolean
        get() = prefs.getBoolean(KEY_HW_NOTIFY_24H, true)
        set(value) = prefs.edit().putBoolean(KEY_HW_NOTIFY_24H, value).apply()

    var notifyHomework2h: Boolean
        get() = prefs.getBoolean(KEY_HW_NOTIFY_2H, true)
        set(value) = prefs.edit().putBoolean(KEY_HW_NOTIFY_2H, value).apply()

    var notifyTodoReminders: Boolean
        get() = prefs.getBoolean(KEY_NOTIFY_TODO_REMINDERS, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFY_TODO_REMINDERS, value).apply()

    var todoRemindMinutesBefore: Int
        get() = prefs.getInt(KEY_TODO_REMIND_MIN_BEFORE, 0).coerceIn(0, 10080)
        set(value) = prefs.edit().putInt(KEY_TODO_REMIND_MIN_BEFORE, value.coerceIn(0, 10080)).apply()

    var homeworkRemindHours1: Int
        get() = prefs.getInt(KEY_HW_HOURS_1, 24)
        set(value) = prefs.edit().putInt(KEY_HW_HOURS_1, value).apply()

    var homeworkRemindHours2: Int
        get() = prefs.getInt(KEY_HW_HOURS_2, 2)
        set(value) = prefs.edit().putInt(KEY_HW_HOURS_2, value).apply()

    var semesterStartMondayMillis: Long
        get() = prefs.getLong(KEY_SEMESTER_START_MONDAY_MILLIS, 0L)
        set(value) = prefs.edit().putLong(KEY_SEMESTER_START_MONDAY_MILLIS, value.coerceAtLeast(0L)).apply()

    var currentTeachingWeek: Int
        get() {
            val start = semesterStartMondayMillis
            if (start > 0L) {
                val diff = System.currentTimeMillis() - start
                val week = (Math.floorDiv(diff, WEEK_MILLIS) + 1L).toInt()
                return week.coerceIn(1, 25)
            }
            return prefs.getInt(KEY_CURRENT_WEEK, 13).coerceIn(1, 25)
        }
        set(value) {
            val clamped = value.coerceIn(1, 25)
            val week1Monday = currentWeekMondayStartMillis() - (clamped - 1L) * WEEK_MILLIS
            prefs.edit()
                .putInt(KEY_CURRENT_WEEK, clamped)
                .putLong(KEY_SEMESTER_START_MONDAY_MILLIS, week1Monday)
                .apply()
        }

    /**
     * Returns the absolute timestamp (local 00:00:00.000) of Monday in the given teaching week (1..25).
     */
    fun weekMondayStartMillis(week: Int): Long {
        val clamped = week.coerceIn(1, 25)
        val savedStart = semesterStartMondayMillis
        val week1Monday = if (savedStart > 0L) {
            savedStart
        } else {
            val manualWeek = prefs.getInt(KEY_CURRENT_WEEK, 13).coerceIn(1, 25)
            currentWeekMondayStartMillis() - (manualWeek - 1L) * WEEK_MILLIS
        }
        return week1Monday + (clamped - 1L) * WEEK_MILLIS
    }

    private fun currentWeekMondayStartMillis(): Long {
        val cal = java.util.Calendar.getInstance().apply {
            firstDayOfWeek = java.util.Calendar.MONDAY
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val dow = cal.get(java.util.Calendar.DAY_OF_WEEK)
        val daysFromMonday = when (dow) {
            java.util.Calendar.MONDAY -> 0
            java.util.Calendar.TUESDAY -> 1
            java.util.Calendar.WEDNESDAY -> 2
            java.util.Calendar.THURSDAY -> 3
            java.util.Calendar.FRIDAY -> 4
            java.util.Calendar.SATURDAY -> 5
            else -> 6
        }
        cal.add(java.util.Calendar.DAY_OF_YEAR, -daysFromMonday)
        return cal.timeInMillis
    }

    var snutUsername: String
        get() = prefs.getString(KEY_SNUT_USERNAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SNUT_USERNAME, value).apply()

    var snutPassword: String
        get() = prefs.getString(KEY_SNUT_PASSWORD, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SNUT_PASSWORD, value).apply()

    var casPassword: String
        get() = prefs.getString(KEY_CAS_PASSWORD, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CAS_PASSWORD, value).apply()

    fun hasCasCredentials(): Boolean = snutUsername.isNotBlank() && casPassword.isNotBlank()

    var chaoxingPhone: String
        get() = prefs.getString(KEY_CHAOXING_PHONE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CHAOXING_PHONE, value).apply()

    var chaoxingPassword: String
        get() = prefs.getString(KEY_CHAOXING_PASSWORD, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CHAOXING_PASSWORD, value).apply()

    var dismissedNoticeId: String
        get() = prefs.getString(KEY_DISMISSED_NOTICE_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_DISMISSED_NOTICE_ID, value).apply()

    var electricOpenId: String
        get() = prefs.getString(KEY_ELECTRIC_OPEN_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_ELECTRIC_OPEN_ID, value).apply()

    // 0 = manual only; default 48 hours (2 days) for SNUT EAMS
    var snutSyncIntervalHours: Int
        get() = prefs.getInt(KEY_SNUT_SYNC_INTERVAL_HOURS, 48)
        set(value) = prefs.edit().putInt(KEY_SNUT_SYNC_INTERVAL_HOURS, value.coerceAtLeast(0)).apply()

    // 0 = manual only; default 4 hours for Chaoxing assignments
    var chaoxingSyncIntervalHours: Int
        get() = prefs.getInt(KEY_CHAOXING_SYNC_INTERVAL_HOURS, 4)
        set(value) = prefs.edit().putInt(KEY_CHAOXING_SYNC_INTERVAL_HOURS, value.coerceAtLeast(0)).apply()

    var studentName: String
        get() = prefs.getString(KEY_STUDENT_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STUDENT_NAME, value).apply()

    var studentMajor: String
        get() = prefs.getString(KEY_STUDENT_MAJOR, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STUDENT_MAJOR, value).apply()

    var studentEnrollDate: String
        get() = prefs.getString(KEY_STUDENT_ENROLL_DATE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STUDENT_ENROLL_DATE, value).apply()

    var studentExpectedGradDate: String
        get() = prefs.getString(KEY_STUDENT_GRAD_DATE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STUDENT_GRAD_DATE, value).apply()

    var campusNetPassword: String
        get() = prefs.getString(KEY_CAMPUS_NET_PASSWORD, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CAMPUS_NET_PASSWORD, value).apply()

    var campusNetToken: String
        get() = prefs.getString(KEY_CAMPUS_NET_TOKEN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CAMPUS_NET_TOKEN, value).apply()

    var isSummerSchedule: Boolean
        get() = prefs.getBoolean(KEY_IS_SUMMER_SCHEDULE, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_SUMMER_SCHEDULE, value).apply()

    var showWeekendCourses: Boolean
        get() = prefs.getBoolean(KEY_SHOW_WEEKEND, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_WEEKEND, value).apply()

    var pinnedHolidayKey: String
        get() = prefs.getString(KEY_PINNED_HOLIDAY, "") ?: ""
        set(value) = prefs.edit().putString(KEY_PINNED_HOLIDAY, value).apply()

    var scheduleBgImagePath: String
        get() = prefs.getString(KEY_SCHEDULE_BG_IMAGE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SCHEDULE_BG_IMAGE, value).apply()

    var scheduleCardAlpha: Float
        get() = prefs.getFloat(KEY_SCHEDULE_CARD_ALPHA, 0.90f).coerceIn(0.35f, 1.0f)
        set(value) = prefs.edit().putFloat(KEY_SCHEDULE_CARD_ALPHA, value.coerceIn(0.35f, 1.0f)).apply()

    var persistentNextClassNotice: Boolean
        get() = prefs.getBoolean(KEY_PERSISTENT_NEXT_CLASS, false)
        set(value) = prefs.edit().putBoolean(KEY_PERSISTENT_NEXT_CLASS, value).apply()

    var liveExams: Boolean
        get() = prefs.getBoolean("live_exams", true)
        set(value) = prefs.edit().putBoolean("live_exams", value).apply()
    var liveHomework: Boolean
        get() = prefs.getBoolean("live_homework", true)
        set(value) = prefs.edit().putBoolean("live_homework", value).apply()
    var liveDeadlineFirst: Boolean
        get() = prefs.getBoolean("live_deadline_first", true)
        set(value) = prefs.edit().putBoolean("live_deadline_first", value).apply()

    var liveIslandEnabled: Boolean
        get() = prefs.getBoolean(KEY_LIVE_ISLAND_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_LIVE_ISLAND_ENABLED, value).apply()

    var customVacationDate: String
        get() = prefs.getString(KEY_CUSTOM_VACATION_DATE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_VACATION_DATE, value).apply()

    var permissionOnboardingDone: Boolean
        get() = prefs.getBoolean(KEY_PERMISSION_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_PERMISSION_ONBOARDING_DONE, value).apply()

    var featureOnboardingDone: Boolean
        get() = prefs.getBoolean(KEY_FEATURE_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_FEATURE_ONBOARDING_DONE, value).apply()

    // 0 = Follow System, 1 = Light (Theme A), 2 = Dark Liquid Glass (Theme B)
    var themeMode: Int
        get() = prefs.getInt(KEY_THEME_MODE, 1).coerceIn(0, 2)
        set(value) = prefs.edit().putInt(KEY_THEME_MODE, value.coerceIn(0, 2)).apply()

    // 0 = Glacier Blue, 1 = Porcelain Macaron, 2 = Sakura Peach, 3 = Matcha Forest, 4 = Warm Morandi, 5 = Violet Nebula
    var appSkin: Int
        get() = prefs.getInt(KEY_APP_SKIN, 0).coerceIn(0, 5)
        set(value) = prefs.edit().putInt(KEY_APP_SKIN, value.coerceIn(0, 5)).apply()

    var navBarWidthDp: Int
        get() = prefs.getInt(KEY_NAV_BAR_WIDTH_DP, 228).coerceIn(180, 280)
        set(value) = prefs.edit().putInt(KEY_NAV_BAR_WIDTH_DP, value.coerceIn(180, 280)).apply()

    var navBarHeightDp: Int
        get() = prefs.getInt(KEY_NAV_BAR_HEIGHT_DP, 52).coerceIn(44, 64)
        set(value) = prefs.edit().putInt(KEY_NAV_BAR_HEIGHT_DP, value.coerceIn(44, 64)).apply()

    var navBarBottomOffsetDp: Int
        get() = prefs.getInt(KEY_NAV_BAR_BOTTOM_OFFSET_DP, 28).coerceIn(8, 56)
        set(value) = prefs.edit().putInt(KEY_NAV_BAR_BOTTOM_OFFSET_DP, value.coerceIn(8, 56)).apply()

    var ignoredAssignmentIds: Set<String>
        get() = prefs.getStringSet(KEY_IGNORED_ASSIGNMENT_IDS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_IGNORED_ASSIGNMENT_IDS, value.toSet()).apply()

    // User's custom hidden Chaoxing course names (empty = no custom exclusion; takes highest priority over auto-matching)
    var hiddenAssignmentCourses: Set<String>
        get() = prefs.getStringSet(KEY_HIDDEN_ASSIGNMENT_COURSES, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_HIDDEN_ASSIGNMENT_COURSES, value.toSet()).apply()

    // Whether the user has explicitly configured custom course selection
    var customCourseFilterActive: Boolean
        get() = prefs.getBoolean(KEY_CUSTOM_COURSE_FILTER_ACTIVE, false)
        set(value) = prefs.edit().putBoolean(KEY_CUSTOM_COURSE_FILTER_ACTIVE, value).apply()

    // Pinned exam IDs, custom exam order, exam sort mode (0=default/custom, 1=credit desc, 2=credit asc), and course credit map
    var pinnedExamIds: Set<String>
        get() = prefs.getStringSet(KEY_PINNED_EXAM_IDS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_PINNED_EXAM_IDS, value.toSet()).apply()

    var examOrderIds: List<String>
        get() = prefs.getString(KEY_EXAM_ORDER_IDS, "").orEmpty()
            .split(',').map { it.trim() }.filter { it.isNotBlank() }
        set(value) = prefs.edit().putString(KEY_EXAM_ORDER_IDS, value.joinToString(",")).apply()

    var examSortMode: Int
        get() = prefs.getInt(KEY_EXAM_SORT_MODE, 0).coerceIn(0, 2)
        set(value) = prefs.edit().putInt(KEY_EXAM_SORT_MODE, value.coerceIn(0, 2)).apply()

    var courseCreditsMap: Map<String, Float>
        get() {
            val raw = prefs.getString(KEY_COURSE_CREDITS_JSON, "").orEmpty()
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                val obj = org.json.JSONObject(raw)
                val out = mutableMapOf<String, Float>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optDouble(k, -1.0).toFloat()
                    if (k.isNotBlank() && v > 0f) out[k] = v
                }
                out
            }.getOrDefault(emptyMap())
        }
        set(value) {
            val obj = org.json.JSONObject()
            value.forEach { (k, v) -> if (k.isNotBlank() && v > 0f) obj.put(k, v.toDouble()) }
            prefs.edit().putString(KEY_COURSE_CREDITS_JSON, obj.toString()).apply()
        }

    var snutMaxPerHour: Int
        get() = prefs.getInt(KEY_SNUT_MAX_PER_HOUR, DEFAULT_SNUT_MAX_PER_HOUR).coerceIn(1, 10)
        set(value) = prefs.edit().putInt(KEY_SNUT_MAX_PER_HOUR, value.coerceIn(1, 10)).apply()

    var cxMaxPerHour: Int
        get() = prefs.getInt(KEY_CX_MAX_PER_HOUR, DEFAULT_CX_MAX_PER_HOUR).coerceIn(1, 15)
        set(value) = prefs.edit().putInt(KEY_CX_MAX_PER_HOUR, value.coerceIn(1, 15)).apply()

    var snutSessionExpired: Boolean
        get() = prefs.getBoolean(KEY_SNUT_SESSION_EXPIRED, false)
        set(value) = prefs.edit().putBoolean(KEY_SNUT_SESSION_EXPIRED, value).apply()

    var dismissedFloatingNoticeId: String
        get() = prefs.getString(KEY_DISMISSED_FLOATING_NOTICE_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_DISMISSED_FLOATING_NOTICE_ID, value).apply()

    var lastFreeRoomCampusId: String
        get() = prefs.getString(KEY_LAST_FREE_ROOM_CAMPUS, "2") ?: "2"
        set(value) = prefs.edit().putString(KEY_LAST_FREE_ROOM_CAMPUS, value).apply()

    var lastFreeRoomBuildingId: String
        get() = prefs.getString(KEY_LAST_FREE_ROOM_BUILDING, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_FREE_ROOM_BUILDING, value).apply()

    var autoMuteInClass: Boolean
        get() = prefs.getBoolean(KEY_AUTO_MUTE_IN_CLASS, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_MUTE_IN_CLASS, value).apply()

    var autoMuteSavedRingerMode: Int
        get() = prefs.getInt(KEY_AUTO_MUTE_SAVED_RINGER, -1)
        set(value) = prefs.edit().putInt(KEY_AUTO_MUTE_SAVED_RINGER, value).apply()

    var activeFriendScheduleId: String
        get() = prefs.getString(KEY_ACTIVE_FRIEND_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_ACTIVE_FRIEND_ID, value).apply()

    var friendOverlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_FRIEND_OVERLAY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_FRIEND_OVERLAY_ENABLED, value).apply()

    /** true = 简洁模式（收纳至「菜单」悬浮按钮），false = 原模式（顶部4快捷按钮 + 右侧悬浮按钮） */
    var scheduleCompactMode: Boolean
        get() = prefs.getBoolean(KEY_SCHEDULE_COMPACT_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_SCHEDULE_COMPACT_MODE, value).apply()

    var completedExamIds: Set<String>
        get() = prefs.getStringSet("completed_exam_ids", emptySet())?.toSet().orEmpty()
        set(value) = prefs.edit().putStringSet("completed_exam_ids", value.toSet()).apply()

    var focusSchedule: Boolean
        get() = prefs.getBoolean("focus_schedule", false)
        set(value) = prefs.edit().putBoolean("focus_schedule", value).apply()

    var cachedCloudBanner: String
        get() = prefs.getString("cached_cloud_banner", "") ?: ""
        set(value) = prefs.edit().putString("cached_cloud_banner", value).apply()

    var ignoredExamIds: Set<String>
        get() = prefs.getStringSet(KEY_IGNORED_EXAM_IDS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_IGNORED_EXAM_IDS, value.toSet()).apply()

    /** Per-exam local overrides (time, location, seat) keyed by ExamEntity.id — preserved across EAMS syncs. */
    var examOverrides: Map<String, Triple<String, String, String>>
        get() {
            val raw = prefs.getString(KEY_EXAM_OVERRIDES_JSON, "").orEmpty()
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                val obj = org.json.JSONObject(raw)
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val item = obj.optJSONObject(k) ?: continue
                        put(k, Triple(item.optString("time"), item.optString("loc"), item.optString("seat")))
                    }
                }
            }.getOrDefault(emptyMap())
        }
        set(value) {
            val obj = org.json.JSONObject()
            for ((k, v) in value) {
                obj.put(
                    k,
                    org.json.JSONObject().apply {
                        put("time", v.first)
                        put("loc", v.second)
                        put("seat", v.third)
                    }
                )
            }
            prefs.edit().putString(KEY_EXAM_OVERRIDES_JSON, obj.toString()).apply()
        }

    var customExams: List<ExamEntity>
        get() {
            val raw = prefs.getString(KEY_CUSTOM_EXAMS_JSON, "").orEmpty()
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = org.json.JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = o.optString("name").takeIf { it.isNotBlank() } ?: continue
                        add(
                            ExamEntity(
                                id = id,
                                courseName = name,
                                examTime = o.optString("time"),
                                location = o.optString("loc"),
                                seatNumber = o.optString("seat"),
                                examType = o.optString("type").ifBlank { "自定义" }
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
        set(value) {
            val arr = org.json.JSONArray()
            for (e in value) {
                arr.put(
                    org.json.JSONObject().apply {
                        put("id", e.id)
                        put("name", e.courseName)
                        put("time", e.examTime)
                        put("loc", e.location)
                        put("seat", e.seatNumber)
                        put("type", e.examType.ifBlank { "自定义" })
                    }
                )
            }
            prefs.edit().putString(KEY_CUSTOM_EXAMS_JSON, arr.toString()).apply()
        }

    // Random anonymous install ID (UUID v4, zero PII) for minimal user-count statistics
    val anonymousInstallId: String
        get() {
            val existing = prefs.getString(KEY_ANON_INSTALL_ID, "") ?: ""
            if (existing.isNotBlank()) return existing
            val created = java.util.UUID.randomUUID().toString()
            prefs.edit().putString(KEY_ANON_INSTALL_ID, created).apply()
            return created
        }

    fun hasSnutSession(): Boolean = snutCookies.isNotBlank()
    fun hasChaoxingSession(): Boolean = chaoxingCookies.contains("UID") || chaoxingCookies.contains("_uid")
    fun hasSnutCredentials(): Boolean = snutUsername.isNotBlank() && snutPassword.isNotBlank()
    fun hasChaoxingCredentials(): Boolean = chaoxingPhone.isNotBlank() && chaoxingPassword.isNotBlank()

    // Strict persisted sliding-window rate limiters to protect school EAMS & Chaoxing accounts
    private fun loadRecentTimestamps(key: String, nowMs: Long): List<Long> {
        val raw = prefs.getString(key, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        val cutoff = nowMs - RATE_WINDOW_MS
        return raw.split(',')
            .mapNotNull { it.toLongOrNull() }
            .filter { it in cutoff..nowMs }
            .sorted()
    }

    private fun saveRecentTimestamps(key: String, list: List<Long>) {
        prefs.edit().putString(key, list.joinToString(",")).apply()
    }

    fun checkSnutRateLimit(nowMs: Long = System.currentTimeMillis()): String? {
        val recent = loadRecentTimestamps(KEY_SNUT_SYNC_TIMESTAMPS, nowMs)
        val last = recent.lastOrNull() ?: 0L
        val elapsed = nowMs - last
        if (last > 0L && elapsed < SNUT_MIN_INTERVAL_MS) {
            val waitSec = ((SNUT_MIN_INTERVAL_MS - elapsed + 999L) / 1000L).coerceAtLeast(1L)
            return "⏳ 为保护教务账号安全，请 ${waitSec} 秒后再刷新（可在设置最底部调整限流）"
        }
        val cap = snutMaxPerHour
        if (recent.size >= cap) {
            val oldest = recent.first()
            val waitMin = (((oldest + RATE_WINDOW_MS - nowMs) + 59_999L) / 60_000L).coerceAtLeast(1L)
            return "⏳ 教务刷新已达每小时上限（${cap}次），请约 ${waitMin} 分钟后再试或前往设置调整"
        }
        return null
    }

    fun recordSnutSyncAttempt(nowMs: Long = System.currentTimeMillis()) {
        val updated = (loadRecentTimestamps(KEY_SNUT_SYNC_TIMESTAMPS, nowMs) + nowMs).takeLast(12)
        saveRecentTimestamps(KEY_SNUT_SYNC_TIMESTAMPS, updated)
    }

    fun checkChaoxingRateLimit(nowMs: Long = System.currentTimeMillis()): String? {
        val recent = loadRecentTimestamps(KEY_CX_SYNC_TIMESTAMPS, nowMs)
        val last = recent.lastOrNull() ?: 0L
        val elapsed = nowMs - last
        if (last > 0L && elapsed < CX_MIN_INTERVAL_MS) {
            val waitSec = ((CX_MIN_INTERVAL_MS - elapsed + 999L) / 1000L).coerceAtLeast(1L)
            return "⏳ 为防止学习通风控，请 ${waitSec} 秒后再刷新（可在设置最底部调整限流）"
        }
        val cap = cxMaxPerHour
        if (recent.size >= cap) {
            val oldest = recent.first()
            val waitMin = (((oldest + RATE_WINDOW_MS - nowMs) + 59_999L) / 60_000L).coerceAtLeast(1L)
            return "⏳ 学习通刷新已达每小时上限（${cap}次），请约 ${waitMin} 分钟后再试或前往设置调整"
        }
        return null
    }

    fun recordChaoxingSyncAttempt(nowMs: Long = System.currentTimeMillis()) {
        val updated = (loadRecentTimestamps(KEY_CX_SYNC_TIMESTAMPS, nowMs) + nowMs).takeLast(18)
        saveRecentTimestamps(KEY_CX_SYNC_TIMESTAMPS, updated)
    }

    companion object {
        @Volatile
        private var cachedPrefs: SharedPreferences? = null

        private fun getOrCreatePrefs(appContext: Context): SharedPreferences {
            cachedPrefs?.let { return it }
            return synchronized(this) {
                cachedPrefs ?: createResilientPrefs(appContext).also { cachedPrefs = it }
            }
        }

        private fun createResilientPrefs(appContext: Context): SharedPreferences {
            // 1. 首选标准硬件 Keystore + AES-256 加密存储
            runCatching { return openEncryptedPrefs(appContext) }
                .onFailure { firstErr ->
                    Log.w("SessionStore", "EncryptedSharedPreferences init failed, retrying after key reset", firstErr)
                }

            // 2. LineageOS / 刷机更新 / 密钥损坏场景：清理受损密钥与加密文件后重建一次
            runCatching {
                appContext.deleteSharedPreferences(ENCRYPTED_PREFS_NAME)
                val ks = KeyStore.getInstance("AndroidKeyStore")
                ks.load(null)
                if (ks.containsAlias(MasterKey.DEFAULT_MASTER_KEY_ALIAS)) {
                    ks.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
                }
                return openEncryptedPrefs(appContext)
            }.onFailure { secondErr ->
                Log.e("SessionStore", "Keystore unavailable on this ROM, falling back to private SharedPreferences", secondErr)
            }

            // 3. 最终兜底：仅本应用私有的沙盒 SharedPreferences，彻底避免类原生/解锁 BL 设备启动闪退
            return appContext.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
        }

        private fun openEncryptedPrefs(appContext: Context): SharedPreferences {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            return EncryptedSharedPreferences.create(
                appContext,
                ENCRYPTED_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }

        private const val KEY_SNUT_COOKIES = "snut_cookies"
        private const val KEY_CAS_COOKIES = "snut_cas_cookies"
        private const val KEY_SNUT_DIRECT_MODE = "snut_direct_mode"
        private const val KEY_SNUT_SCHEDULE_URL = "snut_schedule_url"
        private const val KEY_CHAOXING_COOKIES = "chaoxing_cookies"
        private const val KEY_SNUT_USERNAME = "snut_username"
        private const val KEY_SNUT_PASSWORD = "snut_password"
        private const val KEY_CAS_PASSWORD = "snut_cas_password"
        private const val KEY_CHAOXING_PHONE = "chaoxing_phone"
        private const val ENCRYPTED_PREFS_NAME = "snut_secure_session"
        private const val FALLBACK_PREFS_NAME = "snut_session_fallback"
        private const val KEY_CHAOXING_PASSWORD = "chaoxing_password"
        private const val KEY_LAST_SNUT_SYNC = "last_snut_sync"
        private const val KEY_LAST_CHAOXING_SYNC = "last_chaoxing_sync"
        private const val KEY_CLASS_REMIND_MIN = "class_remind_min"
        private const val KEY_HW_NOTIFY_24H = "hw_notify_24h"
        private const val KEY_HW_NOTIFY_2H = "hw_notify_2h"
        private const val KEY_HW_HOURS_1 = "hw_hours_1"
        private const val KEY_HW_HOURS_2 = "hw_hours_2"
        private const val KEY_CURRENT_WEEK = "current_teaching_week"
        private const val KEY_SEMESTER_START_MONDAY_MILLIS = "semester_start_monday_millis"
        private const val WEEK_MILLIS = 7L * 24L * 60L * 60L * 1000L
        private const val KEY_DISMISSED_NOTICE_ID = "dismissed_notice_id"
        private const val KEY_ELECTRIC_OPEN_ID = "electric_open_id"
        private const val KEY_SNUT_SYNC_INTERVAL_HOURS = "snut_sync_interval_hours"
        private const val KEY_CHAOXING_SYNC_INTERVAL_HOURS = "chaoxing_sync_interval_hours"
        private const val KEY_STUDENT_NAME = "student_name"
        private const val KEY_STUDENT_MAJOR = "student_major"
        private const val KEY_STUDENT_ENROLL_DATE = "student_enroll_date"
        private const val KEY_STUDENT_GRAD_DATE = "student_grad_date"
        private const val KEY_CAMPUS_NET_PASSWORD = "campus_net_password"
        private const val KEY_CAMPUS_NET_TOKEN = "campus_net_token"
        private const val KEY_ANON_INSTALL_ID = "anon_install_id"
        private const val KEY_IS_SUMMER_SCHEDULE = "is_summer_schedule"
        private const val KEY_SHOW_WEEKEND = "show_weekend_courses"
        private const val KEY_PINNED_HOLIDAY = "pinned_holiday_key"
        private const val KEY_SCHEDULE_BG_IMAGE = "schedule_bg_image_path"
        private const val KEY_SCHEDULE_CARD_ALPHA = "schedule_card_alpha"
        private const val KEY_PERSISTENT_NEXT_CLASS = "persistent_next_class_notice"
        private const val KEY_LIVE_ISLAND_ENABLED = "live_island_enabled"
        private const val KEY_NOTIFY_TODO_REMINDERS = "notify_todo_reminders"
        private const val KEY_TODO_REMIND_MIN_BEFORE = "todo_remind_minutes_before"
        private const val KEY_CUSTOM_VACATION_DATE = "custom_vacation_date"
        private const val KEY_PERMISSION_ONBOARDING_DONE = "permission_onboarding_done"
        private const val KEY_FEATURE_ONBOARDING_DONE = "feature_onboarding_done_v2"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_APP_SKIN = "app_skin_id"
        private const val KEY_NAV_BAR_WIDTH_DP = "nav_bar_width_dp"
        private const val KEY_NAV_BAR_HEIGHT_DP = "nav_bar_height_dp"
        private const val KEY_NAV_BAR_BOTTOM_OFFSET_DP = "nav_bar_bottom_offset_dp"
        private const val KEY_IGNORED_ASSIGNMENT_IDS = "ignored_assignment_ids"
        private const val KEY_HIDDEN_ASSIGNMENT_COURSES = "hidden_assignment_courses"
        private const val KEY_CUSTOM_COURSE_FILTER_ACTIVE = "custom_course_filter_active"
        private const val KEY_PINNED_EXAM_IDS = "pinned_exam_ids"
        private const val KEY_EXAM_ORDER_IDS = "exam_order_ids"
        private const val KEY_EXAM_SORT_MODE = "exam_sort_mode"
        private const val KEY_COURSE_CREDITS_JSON = "course_credits_json"
        private const val KEY_SNUT_SYNC_TIMESTAMPS = "snut_sync_rate_timestamps"
        private const val KEY_CX_SYNC_TIMESTAMPS = "chaoxing_sync_rate_timestamps"
        private const val KEY_SNUT_MAX_PER_HOUR = "snut_max_per_hour"
        private const val KEY_CX_MAX_PER_HOUR = "cx_max_per_hour"
        private const val KEY_SNUT_SESSION_EXPIRED = "snut_session_expired"
        private const val KEY_DISMISSED_FLOATING_NOTICE_ID = "dismissed_floating_notice_id"
        private const val KEY_LAST_FREE_ROOM_CAMPUS = "last_free_room_campus_id"
        private const val KEY_LAST_FREE_ROOM_BUILDING = "last_free_room_building_id"
        private const val KEY_AUTO_MUTE_IN_CLASS = "auto_mute_in_class_enabled"
        private const val KEY_AUTO_MUTE_SAVED_RINGER = "auto_mute_saved_ringer_mode"
        private const val KEY_ACTIVE_FRIEND_ID = "active_friend_schedule_id"
        private const val KEY_FRIEND_OVERLAY_ENABLED = "friend_overlay_enabled"
        private const val KEY_SCHEDULE_COMPACT_MODE = "schedule_compact_mode"
        private const val KEY_IGNORED_EXAM_IDS = "ignored_exam_ids"
        private const val KEY_CUSTOM_EXAMS_JSON = "custom_exams_json"
        private const val KEY_EXAM_OVERRIDES_JSON = "exam_overrides_json"
        private const val RATE_WINDOW_MS = 60L * 60L * 1000L
        private const val SNUT_MIN_INTERVAL_MS = 60_000L
        private const val DEFAULT_SNUT_MAX_PER_HOUR = 2
        private const val CX_MIN_INTERVAL_MS = 45_000L
        private const val DEFAULT_CX_MAX_PER_HOUR = 5

        const val SNUT_LOGIN_URL = "http://jwgl.snut.edu.cn/eams/loginExt.action"
        const val DEFAULT_SNUT_SCHEDULE_URL = "http://jwgl.snut.edu.cn/eams/courseTableForStd.action"
        const val CHAOXING_LOGIN_URL = "https://passport2.chaoxing.com/login?fid=&newversion=true"
    }
}
