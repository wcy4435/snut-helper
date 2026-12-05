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

class TodayCourseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TodayCourseWidgetProvider::class.java))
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
                val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
                val week = store.currentTeachingWeek
                val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

                val todayCourses = allCourses
                    .filter { it.dayOfWeek == todayIso && WeekUtils.isCourseActiveInWeek(it.weeksText, week) }
                    .sortedBy { it.startSection }

                val remaining = todayCourses.filter { c ->
                    val endMin = SnutScheduleClock.slot(c.endSection, store.isSummerSchedule).endMinutesOfDay
                    endMin > nowMin
                }

                val title = "${dayNames[todayIso - 1]} · 第${week}周"
                val remainBadge = "剩${remaining.size}节"
                val body = when {
                    allCourses.isEmpty() -> "暂未导入课表\n点此打开 App 同步"
                    todayCourses.isEmpty() -> "今天没有课 ✨\n好好放松或自习吧"
                    remaining.isEmpty() -> "今日 ${todayCourses.size} 节课\n已全部上完 🎉"
                    else -> remaining.take(3).joinToString("\n") { c ->
                        val startStr = SnutScheduleClock.slot(c.startSection, store.isSummerSchedule).startText
                        val loc = c.location.ifBlank { "地点待定" }
                        "$startStr ${c.name}\n📍$loc (${c.startSection}-${c.endSection}节)"
                    }
                }

                val openIntent = Intent(appCtx, MainActivity::class.java)
                val openPi = PendingIntent.getActivity(
                    appCtx, 0, openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val refreshIntent = Intent(appCtx, TodayCourseWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH
                }
                val refreshPi = PendingIntent.getBroadcast(
                    appCtx, 1, refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (id in appWidgetIds) {
                    val views = RemoteViews(appCtx.packageName, R.layout.widget_today_courses).apply {
                        setTextViewText(R.id.widget_title, title)
                        setTextViewText(R.id.widget_remaining, remainBadge)
                        setTextViewText(R.id.widget_courses_body, body)
                        setOnClickPendingIntent(R.id.widget_root, openPi)
                        setOnClickPendingIntent(R.id.widget_refresh, refreshPi)
                    }
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val ACTION_REFRESH = "com.snut.assistant.widget.ACTION_REFRESH"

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
        }

        private fun sectionStartText(sec: Int): String = mapOf(
            1 to "08:00", 2 to "09:00", 3 to "10:10", 4 to "11:10",
            5 to "14:00", 6 to "15:00", 7 to "16:10", 8 to "17:10",
            9 to "19:00", 10 to "20:00", 11 to "21:10", 12 to "22:10"
        )[sec] ?: "08:00"

        private fun sectionEndMinutes(sec: Int): Int = mapOf(
            1 to 8 * 60 + 50, 2 to 9 * 60 + 50, 3 to 11 * 60, 4 to 12 * 60,
            5 to 14 * 60 + 50, 6 to 15 * 60 + 50, 7 to 17 * 60, 8 to 18 * 60,
            9 to 19 * 60 + 50, 10 to 20 * 60 + 50, 11 to 22 * 60, 12 to 23 * 60
        )[sec] ?: (23 * 60)
    }
}
