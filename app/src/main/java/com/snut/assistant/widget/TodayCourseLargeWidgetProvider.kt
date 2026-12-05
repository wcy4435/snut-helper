package com.snut.assistant.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.snut.assistant.MainActivity
import com.snut.assistant.R
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.SessionStore
import com.snut.assistant.data.SnutScheduleClock
import com.snut.assistant.data.WeekUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * 4x2 Large Home Screen Widget: Left column shows Today's remaining schedule,
 * Right column previews Tomorrow's schedule.
 */
class TodayCourseLargeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_LARGE) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TodayCourseLargeWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateWidgetsAsync(context, mgr, ids)
            }
        }
    }

    private fun updateWidgetsAsync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appCtx = context.applicationContext
                val store = SessionStore(appCtx)
                val db = AppDatabase.getInstance(appCtx)
                val allCourses = db.courseDao().getAll()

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
                val tomorrowIso = if (todayIso == 7) 1 else todayIso + 1
                val week = store.currentTeachingWeek
                val tomorrowWeek = if (todayIso == 7) (week + 1).coerceAtMost(25) else week
                val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
                val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                val isSummer = store.isSummerSchedule

                val todayCourses = allCourses
                    .filter { it.dayOfWeek == todayIso && WeekUtils.isCourseActiveInWeek(it.weeksText, week) }
                    .sortedBy { it.startSection }
                val remaining = todayCourses.filter {
                    SnutScheduleClock.slot(it.endSection, isSummer).endMinutesOfDay > nowMin
                }
                val tomorrowCourses = allCourses
                    .filter { it.dayOfWeek == tomorrowIso && WeekUtils.isCourseActiveInWeek(it.weeksText, tomorrowWeek) }
                    .sortedBy { it.startSection }

                val seasonText = if (isSummer) "夏季" else "冬季"
                val title = "今日 ${dayNames[todayIso - 1]} · 第${week}周 · $seasonText"
                val badge = "今日剩${remaining.size}节"

                val todayBody = when {
                    allCourses.isEmpty() -> "暂未导入课表\n点此打开同步"
                    todayCourses.isEmpty() -> "今天没有课 ✨\n自由安排时间"
                    remaining.isEmpty() -> "今日 ${todayCourses.size} 节课\n已全部上完 🎉"
                    else -> remaining.take(4).joinToString("\n") { c ->
                        val startStr = SnutScheduleClock.slot(c.startSection, isSummer).startText
                        val loc = c.location.ifBlank { "地点待定" }
                        "$startStr ${c.name} · $loc"
                    }
                }

                val tomorrowHeader = "明日 ${dayNames[tomorrowIso - 1]}（${tomorrowCourses.size}节）"
                val tomorrowBody = when {
                    allCourses.isEmpty() -> "同步后自动预览明日课程"
                    tomorrowCourses.isEmpty() -> "明天没课 🎉\n可以睡个懒觉"
                    else -> tomorrowCourses.take(4).joinToString("\n") { c ->
                        val startStr = SnutScheduleClock.slot(c.startSection, isSummer).startText
                        val loc = c.location.ifBlank { "待定" }
                        "$startStr ${c.name} · $loc"
                    }
                }

                val openPi = PendingIntent.getActivity(
                    appCtx, 10, Intent(appCtx, MainActivity::class.java),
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
                        setTextViewText(R.id.widget_large_today_body, todayBody)
                        setTextViewText(R.id.widget_large_tomorrow_title, tomorrowHeader)
                        setTextViewText(R.id.widget_large_tomorrow_body, tomorrowBody)
                        setOnClickPendingIntent(R.id.widget_large_root, openPi)
                        setOnClickPendingIntent(R.id.widget_large_refresh, refreshPi)
                    }
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val ACTION_REFRESH_LARGE = "com.snut.assistant.widget.ACTION_REFRESH_LARGE"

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
