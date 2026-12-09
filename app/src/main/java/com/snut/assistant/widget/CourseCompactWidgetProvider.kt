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
 * 2x2 Compact Courses-Only Widget: Displays up to 3 individual timetable-colored course cards.
 */
class CourseCompactWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_COURSE_COMPACT) {
            if (!tryAcquireRefreshSlot()) return
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, CourseCompactWidgetProvider::class.java))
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
                val data = WidgetDataHelper.load(appCtx)

                val title = if (data.showingTomorrow) {
                    "🌅 明日${data.tomorrowName}·${data.tomorrowWeek}周"
                } else {
                    "📅 ${data.todayName}·${data.week}周"
                }
                val badge = if (data.showingTomorrow) "明${data.tomorrowCourses.size}节" else "剩${data.remainingCourses.size}节"
                val slots = listOf(
                    R.id.widget_cc_c0_card to R.id.widget_cc_c0_text,
                    R.id.widget_cc_c1_card to R.id.widget_cc_c1_text,
                    R.id.widget_cc_c2_card to R.id.widget_cc_c2_text
                )

                val openPi = PendingIntent.getActivity(
                    appCtx, 30,
                    Intent(appCtx, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val refreshPi = PendingIntent.getBroadcast(
                    appCtx, 31,
                    Intent(appCtx, CourseCompactWidgetProvider::class.java).apply { action = ACTION_REFRESH_COURSE_COMPACT },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (id in appWidgetIds) {
                    val views = RemoteViews(appCtx.packageName, R.layout.widget_course_compact).apply {
                        setTextViewText(R.id.widget_course_compact_title, title)
                        setTextViewText(R.id.widget_course_compact_badge, badge)

                        when {
                            data.allCoursesEmpty -> {
                                WidgetDataHelper.bindNeutralSlot(this, slots[0].first, slots[0].second, "暂未导入课表\n点此打开 App 同步")
                                WidgetDataHelper.hideSlot(this, slots[1].first)
                                WidgetDataHelper.hideSlot(this, slots[2].first)
                            }
                            data.displayCourses.isEmpty() && data.showingTomorrow -> {
                                WidgetDataHelper.bindSlot(
                                    this, slots[0].first, slots[0].second,
                                    R.drawable.widget_tile_6, 0xFF15803D.toInt(),
                                    "今日课程已上完 🎉\n明日无课 ✨"
                                )
                                WidgetDataHelper.hideSlot(this, slots[1].first)
                                WidgetDataHelper.hideSlot(this, slots[2].first)
                            }
                            data.displayCourses.isEmpty() -> {
                                WidgetDataHelper.bindNeutralSlot(this, slots[0].first, slots[0].second, "今天没有课 ✨\n好好放松或自习吧")
                                WidgetDataHelper.hideSlot(this, slots[1].first)
                                WidgetDataHelper.hideSlot(this, slots[2].first)
                            }
                            else -> {
                                for (i in slots.indices) {
                                    val c = data.displayCourses.getOrNull(i)
                                    if (c == null) {
                                        WidgetDataHelper.hideSlot(this, slots[i].first)
                                    } else {
                                        val (bg, fg) = WidgetDataHelper.tileStyleFor(c.name)
                                        val startStr = SnutScheduleClock.slot(c.startSection, data.isSummer).startText
                                        val loc = c.location.ifBlank { "地点待定" }
                                        WidgetDataHelper.bindSlot(
                                            this, slots[i].first, slots[i].second, bg, fg,
                                            "$startStr ${c.name}\n📍$loc (${c.startSection}-${c.endSection}节)"
                                        )
                                    }
                                }
                            }
                        }

                        setOnClickPendingIntent(R.id.widget_course_compact_root, openPi)
                        setOnClickPendingIntent(R.id.widget_course_compact_refresh, refreshPi)
                    }
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val ACTION_REFRESH_COURSE_COMPACT = "com.snut.assistant.widget.ACTION_REFRESH_COURSE_COMPACT"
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
            val ids = mgr.getAppWidgetIds(ComponentName(appCtx, CourseCompactWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(appCtx, CourseCompactWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appCtx.sendBroadcast(intent)
            }
        }
    }
}
