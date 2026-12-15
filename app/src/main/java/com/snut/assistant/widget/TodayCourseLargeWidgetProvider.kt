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
 * 4x2 Large Dual-Column Widget: Left 3 pastel course cards + Right 3 pastel homework cards.
 */
class TodayCourseLargeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds, syncChaoxing = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_LARGE) {
            if (!tryAcquireRefreshSlot()) return
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TodayCourseLargeWidgetProvider::class.java))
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
                        TodayCourseWidgetProvider.updateAllWidgets(appCtx)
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
        val seasonText = if (data.isSummer) "夏季" else "冬季"
        val title = if (data.showingTomorrow) {
            "明日${data.tomorrowName} · 第${data.tomorrowWeek}周 · $seasonText"
        } else {
            "${data.todayName} · 第${data.week}周 · $seasonText"
        }
        val courseCountBadge = if (data.showingTomorrow) {
            "明${data.tomorrowCourses.size}课"
        } else {
            "剩${data.remainingCourses.size}课"
        }
        val badge = if (data.urgent24hCount > 0) {
            "$courseCountBadge · 24h急${data.urgent24hCount}"
        } else {
            "$courseCountBadge · 待交${data.activeAssignments.size}"
        }
        val leftHeader = if (data.showingTomorrow) {
            "🌅 明日课程（${data.tomorrowCourses.size}节）"
        } else {
            "📚 今日课程（剩${data.remainingCourses.size}节）"
        }
        val rightHeader = if (data.urgent24hCount > 0) {
            "📝 待交作业（24h急${data.urgent24hCount}）"
        } else {
            "📝 待交作业（${data.activeAssignments.size}项）"
        }

        val leftSlots = listOf(
            Triple(R.id.widget_large_l0_card, R.id.widget_large_l0_head, R.id.widget_large_l0_body),
            Triple(R.id.widget_large_l1_card, R.id.widget_large_l1_head, R.id.widget_large_l1_body),
            Triple(R.id.widget_large_l2_card, R.id.widget_large_l2_head, R.id.widget_large_l2_body)
        )
        val rightSlots = listOf(
            Triple(R.id.widget_large_r0_card, R.id.widget_large_r0_head, R.id.widget_large_r0_body),
            Triple(R.id.widget_large_r1_card, R.id.widget_large_r1_head, R.id.widget_large_r1_body),
            Triple(R.id.widget_large_r2_card, R.id.widget_large_r2_head, R.id.widget_large_r2_body)
        )

        val openPi = PendingIntent.getActivity(
            appCtx, 10,
            Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val refreshPi = PendingIntent.getBroadcast(
            appCtx, 11,
            Intent(appCtx, TodayCourseLargeWidgetProvider::class.java).apply { action = ACTION_REFRESH_LARGE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (id in appWidgetIds) {
            val views = RemoteViews(appCtx.packageName, R.layout.widget_today_courses_large).apply {
                setTextViewText(R.id.widget_large_title, title)
                setTextViewText(R.id.widget_large_badge, badge)
                setTextViewText(R.id.widget_large_left_title, leftHeader)
                setTextViewText(R.id.widget_large_tomorrow_title, rightHeader)

                when {
                    data.allCoursesEmpty -> {
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, leftSlots[0].first, leftSlots[0].second, leftSlots[0].third, "暂未导入课表", "点此打开同步")
                        WidgetDataHelper.hideSlot(this, leftSlots[1].first)
                        WidgetDataHelper.hideSlot(this, leftSlots[2].first)
                    }
                    data.displayCourses.isEmpty() && data.showingTomorrow -> {
                        WidgetDataHelper.bindTwoLineSlot(
                            appCtx, this, leftSlots[0].first, leftSlots[0].second, leftSlots[0].third,
                            R.drawable.widget_tile_6, R.color.widget_accent_green,
                            "今日课程已上完 🎉",
                            "明日无课 ✨"
                        )
                        WidgetDataHelper.hideSlot(this, leftSlots[1].first)
                        WidgetDataHelper.hideSlot(this, leftSlots[2].first)
                    }
                    data.displayCourses.isEmpty() -> {
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, leftSlots[0].first, leftSlots[0].second, leftSlots[0].third, "今天没有课 ✨", "自由安排时间")
                        WidgetDataHelper.hideSlot(this, leftSlots[1].first)
                        WidgetDataHelper.hideSlot(this, leftSlots[2].first)
                    }
                    else -> {
                        for (i in leftSlots.indices) {
                            val c = data.displayCourses.getOrNull(i)
                            if (c == null) {
                                WidgetDataHelper.hideSlot(this, leftSlots[i].first)
                            } else {
                                val (bg, fg) = WidgetDataHelper.tileStyleFor(c.name)
                                val startStr = SnutScheduleClock.slot(c.startSection, data.isSummer).startText
                                val loc = c.location.ifBlank { "地点待定" }
                                WidgetDataHelper.bindTwoLineSlot(
                                    appCtx, this, leftSlots[i].first, leftSlots[i].second, leftSlots[i].third, bg, fg,
                                    "$startStr ${c.name}",
                                    "$loc · ${c.startSection}-${c.endSection}节"
                                )
                            }
                        }
                    }
                }

                when {
                    data.allAssignmentsEmpty && !data.hasChaoxingSession -> {
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, rightSlots[0].first, rightSlots[0].second, rightSlots[0].third, "暂未登录学习通", "点此同步作业")
                        WidgetDataHelper.hideSlot(this, rightSlots[1].first)
                        WidgetDataHelper.hideSlot(this, rightSlots[2].first)
                    }
                    data.activeAssignments.isEmpty() && data.notStartedCount > 0 -> {
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, rightSlots[0].first, rightSlots[0].second, rightSlots[0].third, "暂无进行中作业", "另有${data.notStartedCount}项未开始")
                        WidgetDataHelper.hideSlot(this, rightSlots[1].first)
                        WidgetDataHelper.hideSlot(this, rightSlots[2].first)
                    }
                    data.activeAssignments.isEmpty() -> {
                        WidgetDataHelper.bindTwoLineSlot(
                            appCtx, this, rightSlots[0].first, rightSlots[0].second, rightSlots[0].third,
                            R.drawable.widget_tile_6, R.color.widget_accent_green,
                            "待交作业已清零 🎉",
                            "暂无未交任务"
                        )
                        WidgetDataHelper.hideSlot(this, rightSlots[1].first)
                        WidgetDataHelper.hideSlot(this, rightSlots[2].first)
                    }
                    else -> {
                        for (i in rightSlots.indices) {
                            val hw = data.activeAssignments.getOrNull(i)
                            if (hw == null) {
                                WidgetDataHelper.hideSlot(this, rightSlots[i].first)
                            } else {
                                val rawCourse = hw.courseName.ifBlank { "学习通" }
                                val courseShort = WidgetDataHelper.cleanShortCourseName(rawCourse, 10)
                                val (bg, fg) = WidgetDataHelper.tileStyleFor(rawCourse)
                                val cd = WidgetDataHelper.formatCompactCountdown(hw, data.nowMillis)
                                val d = WidgetDataHelper.formatShortDate(hw)
                                val dTail = if (d.isNotBlank()) " · $d" else ""
                                val hwTitle = hw.title.ifBlank { "待交作业" }
                                WidgetDataHelper.bindTwoLineSlot(
                                    appCtx, this, rightSlots[i].first, rightSlots[i].second, rightSlots[i].third, bg, fg,
                                    "$cd · $courseShort$dTail",
                                    hwTitle
                                )
                            }
                        }
                    }
                }

                setOnClickPendingIntent(R.id.widget_large_root, openPi)
                setOnClickPendingIntent(R.id.widget_large_refresh, refreshPi)
            }
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    companion object {
        private const val ACTION_REFRESH_LARGE = "com.snut.assistant.widget.ACTION_REFRESH_LARGE"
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
            val ids = mgr.getAppWidgetIds(ComponentName(appCtx, TodayCourseLargeWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(appCtx, TodayCourseLargeWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appCtx.sendBroadcast(intent)
            }
        }
    }
}
