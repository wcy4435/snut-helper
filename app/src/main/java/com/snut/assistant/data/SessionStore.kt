package com.snut.assistant.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SessionStore(context: Context) {
    private val prefs: SharedPreferences

    init {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        prefs = EncryptedSharedPreferences.create(
            context,
            "snut_secure_session",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    var snutCookies: String
        get() = prefs.getString(KEY_SNUT_COOKIES, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SNUT_COOKIES, value).apply()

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

    var homeworkRemindHours1: Int
        get() = prefs.getInt(KEY_HW_HOURS_1, 24)
        set(value) = prefs.edit().putInt(KEY_HW_HOURS_1, value).apply()

    var homeworkRemindHours2: Int
        get() = prefs.getInt(KEY_HW_HOURS_2, 2)
        set(value) = prefs.edit().putInt(KEY_HW_HOURS_2, value).apply()

    var currentTeachingWeek: Int
        get() = prefs.getInt(KEY_CURRENT_WEEK, 13).coerceIn(1, 25)
        set(value) = prefs.edit().putInt(KEY_CURRENT_WEEK, value.coerceIn(1, 25)).apply()

    var snutUsername: String
        get() = prefs.getString(KEY_SNUT_USERNAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SNUT_USERNAME, value).apply()

    var snutPassword: String
        get() = prefs.getString(KEY_SNUT_PASSWORD, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SNUT_PASSWORD, value).apply()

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

    var customVacationDate: String
        get() = prefs.getString(KEY_CUSTOM_VACATION_DATE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_VACATION_DATE, value).apply()

    var permissionOnboardingDone: Boolean
        get() = prefs.getBoolean(KEY_PERMISSION_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_PERMISSION_ONBOARDING_DONE, value).apply()

    // 0 = Follow System, 1 = Light (Theme A), 2 = Dark Liquid Glass (Theme B)
    var themeMode: Int
        get() = prefs.getInt(KEY_THEME_MODE, 0).coerceIn(0, 2)
        set(value) = prefs.edit().putInt(KEY_THEME_MODE, value.coerceIn(0, 2)).apply()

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

    companion object {
        private const val KEY_SNUT_COOKIES = "snut_cookies"
        private const val KEY_SNUT_SCHEDULE_URL = "snut_schedule_url"
        private const val KEY_CHAOXING_COOKIES = "chaoxing_cookies"
        private const val KEY_SNUT_USERNAME = "snut_username"
        private const val KEY_SNUT_PASSWORD = "snut_password"
        private const val KEY_CHAOXING_PHONE = "chaoxing_phone"
        private const val KEY_CHAOXING_PASSWORD = "chaoxing_password"
        private const val KEY_LAST_SNUT_SYNC = "last_snut_sync"
        private const val KEY_LAST_CHAOXING_SYNC = "last_chaoxing_sync"
        private const val KEY_CLASS_REMIND_MIN = "class_remind_min"
        private const val KEY_HW_NOTIFY_24H = "hw_notify_24h"
        private const val KEY_HW_NOTIFY_2H = "hw_notify_2h"
        private const val KEY_HW_HOURS_1 = "hw_hours_1"
        private const val KEY_HW_HOURS_2 = "hw_hours_2"
        private const val KEY_CURRENT_WEEK = "current_teaching_week"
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
        private const val KEY_CUSTOM_VACATION_DATE = "custom_vacation_date"
        private const val KEY_PERMISSION_ONBOARDING_DONE = "permission_onboarding_done"
        private const val KEY_THEME_MODE = "app_theme_mode"

        const val SNUT_LOGIN_URL = "http://jwgl.snut.edu.cn/eams/loginExt.action"
        const val DEFAULT_SNUT_SCHEDULE_URL = "http://jwgl.snut.edu.cn/eams/courseTableForStd.action"
        const val CHAOXING_LOGIN_URL = "https://passport2.chaoxing.com/login?fid=&newversion=true"
    }
}
