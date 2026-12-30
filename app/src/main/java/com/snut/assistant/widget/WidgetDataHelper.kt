package com.snut.assistant.widget

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.snut.assistant.R
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.AssignmentEntity
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.SessionStore
import com.snut.assistant.data.SnutScheduleClock
import com.snut.assistant.data.WeekUtils
import com.snut.assistant.network.ChaoxingSyncService
import com.snut.assistant.notification.ReminderScheduler
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

internal data class WidgetDataSnapshot(
    val todayName: String,
    val week: Int,
    val tomorrowName: String,
    val tomorrowWeek: Int,
    val isSummer: Boolean,
    val allCoursesEmpty: Boolean,
    val todayCourses: List<CourseEntity>,
    val remainingCourses: List<CourseEntity>,
    val tomorrowCourses: List<CourseEntity>,
    val showingTomorrow: Boolean,
    val displayCourses: List<CourseEntity>,
    val hasChaoxingSession: Boolean,
    val allAssignmentsEmpty: Boolean,
    val activeAssignments: List<AssignmentEntity>,
    val urgent24hCount: Int,
    val notStartedCount: Int,
    val nowMillis: Long
)

internal object WidgetDataHelper {
    private val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    private const val CHAOXING_MANUAL_COOLDOWN_MS = 15_000L
    private val lastChaoxingRefreshMs = AtomicLong(0L)
    @Volatile
    private var lastNightMode: Boolean = false

    fun isNightMode(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        return uiMode == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    /**
     * Triggered ONLY on manual widget refresh tap (never on 30-min periodic update and NEVER touches SNUT EAMS).
     * Strictly rate-limited via SessionStore (45s cooldown + 20/hour cap) to prevent Chaoxing anti-abuse triggers.
     */
    suspend fun syncChaoxingOnManualTap(context: Context): Boolean {
        val appCtx = context.applicationContext
        val store = SessionStore(appCtx)
        if (!store.hasChaoxingSession() && !store.hasChaoxingCredentials()) return false

        val now = SystemClock.elapsedRealtime()
        val prev = lastChaoxingRefreshMs.get()
        val limitMsg = store.checkChaoxingRateLimit()
        if (limitMsg != null || (prev != 0L && now - prev < CHAOXING_MANUAL_COOLDOWN_MS)) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                android.widget.Toast.makeText(
                    appCtx,
                    limitMsg ?: "⏳ 刚刚已刷新，请稍后再试",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
            return false
        }
        if (!lastChaoxingRefreshMs.compareAndSet(prev, now)) return false
        store.recordChaoxingSyncAttempt()

        return runCatching {
            val res = ChaoxingSyncService(store).fetchAssignments()
            if (res is ChaoxingSyncService.SyncResult.Success) {
                val db = AppDatabase.getInstance(appCtx)
                val merged = res.assignments.map { incoming ->
                    val old = db.assignmentDao().getById(incoming.id)
                    if (old != null) {
                        incoming.copy(notified24h = old.notified24h, notified2h = old.notified2h)
                    } else {
                        incoming
                    }
                }
                db.assignmentDao().upsertAll(merged)
                ReminderScheduler.rescheduleAll(appCtx)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    suspend fun load(context: Context, alternate: List<CourseEntity>? = null): WidgetDataSnapshot {
        val appCtx = context.applicationContext
        lastNightMode = isNightMode(appCtx)
        val store = SessionStore(appCtx)
        val db = AppDatabase.getInstance(appCtx)
        val allCourses = alternate ?: db.courseDao().getAll()
        val allAssignments = db.assignmentDao().getAll()

        val cal = Calendar.getInstance()
        val todayIso = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
        val week = store.currentTeachingWeek
        val isSummer = store.isSummerSchedule
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val nowMillis = System.currentTimeMillis()

        val todayCourses = allCourses
            .filter { it.dayOfWeek == todayIso && WeekUtils.isCourseActiveInWeek(it.weeksText, week) }
            .sortedBy { it.startSection }
        val remaining = todayCourses.filter { c ->
            SnutScheduleClock.slot(c.endSection, isSummer).endMinutesOfDay > nowMin
        }

        val tomorrowIso = if (todayIso == 7) 1 else todayIso + 1
        val tomorrowWeek = if (todayIso == 7) (week + 1).coerceAtMost(25) else week
        val tomorrowCourses = allCourses
            .filter { it.dayOfWeek == tomorrowIso && WeekUtils.isCourseActiveInWeek(it.weeksText, tomorrowWeek) }
            .sortedBy { it.startSection }

        // Immediately switch to tomorrow's schedule once today's last class finishes!
        // Also preview tomorrow's courses in the evening (>= 18:00) on a free day.
        val showingTomorrow = when {
            remaining.isNotEmpty() -> false
            todayCourses.isNotEmpty() -> true
            nowMin >= 18 * 60 && tomorrowCourses.isNotEmpty() -> true
            else -> false
        }
        val displayCourses = if (showingTomorrow) tomorrowCourses else remaining

        val ignoredIds = store.ignoredAssignmentIds
        val customFilterOn = store.customCourseFilterActive
        val hiddenCourses = if (customFilterOn) store.hiddenAssignmentCourses else emptySet()
        val pending = allAssignments.filter {
            !it.isSubmitted && it.id !in ignoredIds && (!customFilterOn || it.courseName !in hiddenCourses)
        }
        val notStarted = pending.count { it.statusText.contains("未开始") }
        val active = pending
            .filter { !it.statusText.contains("未开始") }
            .filter { it.deadlineEpochMillis == null || it.deadlineEpochMillis > nowMillis }
            .sortedBy { it.deadlineEpochMillis ?: Long.MAX_VALUE }
        val urgent24h = active.count {
            val dl = it.deadlineEpochMillis ?: return@count false
            dl - nowMillis <= 24L * 3600_000L
        }

        return WidgetDataSnapshot(
            todayName = dayNames[todayIso - 1],
            week = week,
            tomorrowName = dayNames[tomorrowIso - 1],
            tomorrowWeek = tomorrowWeek,
            isSummer = isSummer,
            allCoursesEmpty = allCourses.isEmpty(),
            todayCourses = todayCourses,
            remainingCourses = remaining,
            tomorrowCourses = tomorrowCourses,
            showingTomorrow = showingTomorrow,
            displayCourses = displayCourses,
            hasChaoxingSession = store.hasChaoxingSession(),
            allAssignmentsEmpty = allAssignments.isEmpty(),
            activeAssignments = active,
            urgent24hCount = urgent24h,
            notStartedCount = notStarted,
            nowMillis = nowMillis
        )
    }

    fun cleanShortCourseName(raw: String, maxChars: Int = 8): String {
        val cleaned = raw.trim()
            .replace(Regex("^\\d{2,4}[-–]\\d{2,4}[-–]\\d\\s*"), "")
            .replace("（", "(")
            .replace("）", ")")
            .trim()
        if (cleaned.isBlank()) return "学习通"
        return if (cleaned.length > maxChars) cleaned.take(maxChars - 1) + "…" else cleaned
    }

    fun formatCompactCountdown(hw: AssignmentEntity, nowMillis: Long): String {
        val dl = hw.deadlineEpochMillis ?: return "📌${hw.statusText.ifBlank { "待交" }}"
        val remainMin = ((dl - nowMillis) / 60_000L).coerceAtLeast(1L)
        val hours = remainMin / 60L
        return when {
            hours < 1L -> "🔴${remainMin}分"
            hours < 24L -> "🔴${hours}时"
            hours < 72L -> "🟠${hours / 24L}天"
            else -> "🟢${hours / 24L}天"
        }
    }

    fun formatShortDate(hw: AssignmentEntity): String {
        val dl = hw.deadlineEpochMillis
        return if (dl != null) {
            SimpleDateFormat("MM-dd", Locale.CHINA).format(Date(dl))
        } else {
            ""
        }
    }

    fun formatShortDateTime(hw: AssignmentEntity): String {
        val dl = hw.deadlineEpochMillis
        return if (dl != null) {
            SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(dl))
        } else {
            hw.deadlineText.ifBlank { "无截止时间" }
        }
    }

    private val tileDrawables = intArrayOf(
        R.drawable.widget_tile_0,
        R.drawable.widget_tile_1,
        R.drawable.widget_tile_2,
        R.drawable.widget_tile_3,
        R.drawable.widget_tile_4,
        R.drawable.widget_tile_5,
        R.drawable.widget_tile_6
    )

    private val tileAccentColorRes = intArrayOf(
        R.color.widget_tile_fg_0,
        R.color.widget_tile_fg_1,
        R.color.widget_tile_fg_2,
        R.color.widget_tile_fg_3,
        R.color.widget_tile_fg_4,
        R.color.widget_tile_fg_5,
        R.color.widget_tile_fg_6
    )

    /** Matches MainActivity timetable card palette (abs(courseName.hashCode()) % 7). Returns (bgDrawableRes, fgColorRes). */
    fun tileStyleFor(courseName: String): Pair<Int, Int> {
        val raw = courseName.trim().hashCode()
        val idx = (if (raw < 0) -raw else raw) % tileDrawables.size
        return tileDrawables[idx] to tileAccentColorRes[idx]
    }

    fun setAdaptiveTextColor(context: Context, views: RemoteViews, viewId: Int, colorRes: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorStateList(viewId, "setTextColor", colorRes)
        } else {
            views.setTextColor(viewId, ContextCompat.getColor(context, colorRes))
        }
    }

    fun bindSlot(
        context: Context,
        views: RemoteViews,
        cardId: Int,
        textId: Int,
        bgRes: Int,
        fgColorRes: Int,
        text: String
    ) {
        views.setViewVisibility(cardId, View.VISIBLE)
        views.setInt(cardId, "setBackgroundResource", bgRes)
        setAdaptiveTextColor(context, views, textId, fgColorRes)
        views.setTextViewText(textId, text)
    }

    fun bindNeutralSlot(context: Context, views: RemoteViews, cardId: Int, textId: Int, text: String) {
        bindSlot(context, views, cardId, textId, R.drawable.widget_tile_neutral, R.color.widget_text_neutral, text)
    }

    fun bindTwoLineSlot(
        context: Context,
        views: RemoteViews,
        cardId: Int,
        headId: Int,
        bodyId: Int,
        bgRes: Int,
        fgColorRes: Int,
        headText: String,
        bodyText: String
    ) {
        views.setViewVisibility(cardId, View.VISIBLE)
        views.setInt(cardId, "setBackgroundResource", bgRes)
        setAdaptiveTextColor(context, views, headId, fgColorRes)
        views.setTextViewText(headId, headText)
        if (bodyText.isNotBlank()) {
            views.setViewVisibility(bodyId, View.VISIBLE)
            setAdaptiveTextColor(context, views, bodyId, R.color.widget_text_primary)
            views.setTextViewText(bodyId, bodyText)
        } else {
            views.setViewVisibility(bodyId, View.GONE)
        }
    }

    fun bindNeutralTwoLineSlot(
        context: Context,
        views: RemoteViews,
        cardId: Int,
        headId: Int,
        bodyId: Int,
        headText: String,
        bodyText: String
    ) {
        bindTwoLineSlot(
            context, views, cardId, headId, bodyId,
            R.drawable.widget_tile_neutral, R.color.widget_text_neutral,
            headText, bodyText
        )
    }

    fun hideSlot(views: RemoteViews, cardId: Int) {
        views.setViewVisibility(cardId, View.GONE)
    }
}
