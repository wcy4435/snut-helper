package com.snut.assistant.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import com.snut.assistant.MainActivity
import com.snut.assistant.R
import com.snut.assistant.data.SnutScheduleClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * 2x2 Four-Grid Combo Widget: Top 2 square course cards + horizontal divider + Bottom 2 square homework cards.
 */
class TodayCourseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds, syncChaoxing = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            if (!tryAcquireRefreshSlot()) return
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TodayCourseWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateWidgetsAsync(context, mgr, ids, syncChaoxing = true)
            }
        }
    }

    private fun updateWidgetsAsync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        syncChaoxing: Boolean
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appCtx = context.applicationContext
                if (syncChaoxing) {
                    renderWidgets(appCtx, appWidgetManager, appWidgetIds)
                    if (WidgetDataHelper.syncChaoxingOnManualTap(appCtx)) {
                        updateAllWidgets(appCtx)
                        return@launch
                    }
                }
                renderWidgets(appCtx, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun renderWidgets(
        appCtx: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val data = WidgetDataHelper.load(appCtx)
        val title = if (data.showingTomorrow) {
            "明·${data.tomorrowName}·${data.tomorrowWeek}周"
        } else {
            "${data.todayName}·${data.week}周"
        }
        val courseTag = if (data.showingTomorrow) "明${data.tomorrowCourses.size}课" else "剩${data.remainingCourses.size}课"
        val remainBadge = if (data.urgent24hCount > 0) {
            "$courseTag·24h急${data.urgent24hCount}"
        } else {
            "$courseTag·待${data.activeAssignments.size}"
        }

        val c0 = data.displayCourses.getOrNull(0)
        val c1 = data.displayCourses.getOrNull(1)
        val h0 = data.activeAssignments.getOrNull(0)
        val h1 = data.activeAssignments.getOrNull(1)

        val openPi = PendingIntent.getActivity(
            appCtx, 0,
            Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val refreshPi = PendingIntent.getBroadcast(
            appCtx, 1,
            Intent(appCtx, TodayCourseWidgetProvider::class.java).apply { action = ACTION_REFRESH },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (id in appWidgetIds) {
            val views = RemoteViews(appCtx.packageName, R.layout.widget_today_courses).apply {
                setTextViewText(R.id.widget_title, title)
                setTextViewText(R.id.widget_remaining, remainBadge)

                // Top-left course card
                when {
                    data.allCoursesEmpty ->
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, R.id.widget_combo_c0_card, R.id.widget_combo_c0_head, R.id.widget_combo_c0_body, "今日课程", "未导课表\n点此打开同步")
                    c0 == null && data.showingTomorrow ->
                        WidgetDataHelper.bindTwoLineSlot(appCtx, this, R.id.widget_combo_c0_card, R.id.widget_combo_c0_head, R.id.widget_combo_c0_body, R.drawable.widget_tile_6, R.color.widget_accent_green, "明日课程", "今日已上完\n明日无课 ✨")
                    c0 == null ->
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, R.id.widget_combo_c0_card, R.id.widget_combo_c0_head, R.id.widget_combo_c0_body, "今日课程", "今日无课\n自由安排 ✨")
                    else -> {
                        val (bg, fg) = WidgetDataHelper.tileStyleFor(c0.name)
                        val t = SnutScheduleClock.slot(c0.startSection, data.isSummer).startText
                        val loc = c0.location.ifBlank { "待定" }
                        val shortName = WidgetDataHelper.cleanShortCourseName(c0.name, 14)
                        WidgetDataHelper.bindTwoLineSlot(
                            appCtx, this, R.id.widget_combo_c0_card, R.id.widget_combo_c0_head, R.id.widget_combo_c0_body, bg, fg,
                            shortName,
                            "$loc\n$t (${c0.startSection}-${c0.endSection}节)"
                        )
                    }
                }

                // Top-right course card
                when {
                    c1 != null -> {
                        val (bg, fg) = WidgetDataHelper.tileStyleFor(c1.name)
                        val t = SnutScheduleClock.slot(c1.startSection, data.isSummer).startText
                        val loc = c1.location.ifBlank { "待定" }
                        val tail = if (data.displayCourses.size > 2) " +${data.displayCourses.size - 2}" else ""
                        val shortName = WidgetDataHelper.cleanShortCourseName(c1.name, 14)
                        WidgetDataHelper.bindTwoLineSlot(
                            appCtx, this, R.id.widget_combo_c1_card, R.id.widget_combo_c1_head, R.id.widget_combo_c1_body, bg, fg,
                            shortName,
                            "$loc\n$t (${c1.startSection}-${c1.endSection}节)$tail"
                        )
                    }
                    c0 != null ->
                        WidgetDataHelper.bindNeutralTwoLineSlot(
                            appCtx, this, R.id.widget_combo_c1_card, R.id.widget_combo_c1_head, R.id.widget_combo_c1_body,
                            "后续课程",
                            if (data.showingTomorrow) "明日仅有\n左侧这一节" else "今日仅余\n左侧这一节"
                        )
                    else ->
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, R.id.widget_combo_c1_card, R.id.widget_combo_c1_head, R.id.widget_combo_c1_body, "休息时间", "好好休息\n准备下一天 🌙")
                }

                // Bottom-left homework card
                when {
                    data.allAssignmentsEmpty && !data.hasChaoxingSession ->
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, R.id.widget_combo_h0_card, R.id.widget_combo_h0_head, R.id.widget_combo_h0_body, "待交作业", "未登学习通\n点此同步")
                    h0 == null && data.notStartedCount > 0 ->
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, R.id.widget_combo_h0_card, R.id.widget_combo_h0_head, R.id.widget_combo_h0_body, "待交作业", "进行中 0 项\n${data.notStartedCount}项未开始")
                    h0 == null ->
                        WidgetDataHelper.bindTwoLineSlot(appCtx, this, R.id.widget_combo_h0_card, R.id.widget_combo_h0_head, R.id.widget_combo_h0_body, R.drawable.widget_tile_6, R.color.widget_accent_green, "待交作业", "作业全清 🎉\n待交 0 项")
                    else -> {
                        val rawCourse = h0.courseName.ifBlank { "学习通" }
                        val courseShort = WidgetDataHelper.cleanShortCourseName(rawCourse, 10)
                        val (bg, fg) = WidgetDataHelper.tileStyleFor(rawCourse)
                        val cd = WidgetDataHelper.formatCompactCountdown(h0, data.nowMillis)
                        val d = WidgetDataHelper.formatShortDate(h0)
                        val dTail = if (d.isNotBlank()) " ($d)" else ""
                        val hwTitle = h0.title.ifBlank { "待交作业" }
                        WidgetDataHelper.bindTwoLineSlot(
                            appCtx, this, R.id.widget_combo_h0_card, R.id.widget_combo_h0_head, R.id.widget_combo_h0_body, bg, fg,
                            "$cd $courseShort",
                            "$hwTitle$dTail"
                        )
                    }
                }

                // Bottom-right homework card
                when {
                    h1 != null -> {
                        val rawCourse = h1.courseName.ifBlank { "学习通" }
                        val courseShort = WidgetDataHelper.cleanShortCourseName(rawCourse, 10)
                        val (bg, fg) = WidgetDataHelper.tileStyleFor(rawCourse)
                        val cd = WidgetDataHelper.formatCompactCountdown(h1, data.nowMillis)
                        val d = WidgetDataHelper.formatShortDate(h1)
                        val dTail = if (d.isNotBlank()) " ($d)" else ""
                        val hwTitle = h1.title.ifBlank { "待交作业" }
                        WidgetDataHelper.bindTwoLineSlot(
                            appCtx, this, R.id.widget_combo_h1_card, R.id.widget_combo_h1_head, R.id.widget_combo_h1_body, bg, fg,
                            "$cd $courseShort",
                            "$hwTitle$dTail"
                        )
                    }
                    h0 != null ->
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, R.id.widget_combo_h1_card, R.id.widget_combo_h1_head, R.id.widget_combo_h1_body, "作业概览", "24h急${data.urgent24hCount}项\n仅此1项待交 ✨")
                    else ->
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, R.id.widget_combo_h1_card, R.id.widget_combo_h1_head, R.id.widget_combo_h1_body, "手动刷新", "点右上角 ↻\n随时刷新作业")
                }

                setOnClickPendingIntent(R.id.widget_root, openPi)
                setOnClickPendingIntent(R.id.widget_refresh, refreshPi)
            }
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    companion object {
        private const val ACTION_REFRESH = "com.snut.assistant.widget.ACTION_REFRESH"
        private const val REFRESH_THROTTLE_MS = 5_000L
        private val lastRefreshElapsedMs = AtomicLong(0L)

        private fun tryAcquireRefreshSlot(): Boolean {
            val now = SystemClock.elapsedRealtime()
            val prev = lastRefreshElapsedMs.get()
            if (prev != 0L && now - prev < REFRESH_THROTTLE_MS) return false
            return lastRefreshElapsedMs.compareAndSet(prev, now)
        }

        fun updateAllWidgets(context: Context) {
            val appCtx = context.applicationContext
            val mgr = AppWidgetManager.getInstance(appCtx)
            val ids = mgr.getAppWidgetIds(ComponentName(appCtx, TodayCourseWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(appCtx, TodayCourseWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appCtx.sendBroadcast(intent)
            }
            TodayCourseLargeWidgetProvider.updateAllWidgets(appCtx)
            HomeworkReminderWidgetProvider.updateAllWidgets(appCtx)
            CourseCompactWidgetProvider.updateAllWidgets(appCtx)
            TodoWidgetProvider.updateAllWidgets(appCtx)
        }
    }
}
