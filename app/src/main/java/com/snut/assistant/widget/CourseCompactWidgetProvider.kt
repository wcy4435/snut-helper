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
class FriendCourseWidgetProvider : CourseCompactWidgetProvider()

open class CourseCompactWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_COURSE_COMPACT) {
            if (!tryAcquireRefreshSlot()) return
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, javaClass))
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
                val friendMode = this@CourseCompactWidgetProvider is FriendCourseWidgetProvider
                val friend = if (friendMode) {
                    val active = com.snut.assistant.data.SessionStore(appCtx).activeFriendScheduleId
                    val friends = com.snut.assistant.data.FriendScheduleStore.getAll(appCtx)
                    friends.firstOrNull { it.id == active } ?: friends.firstOrNull()
                } else null
                val data = WidgetDataHelper.load(appCtx, if (friendMode) friend?.courses.orEmpty() else null)

                val title = if (data.showingTomorrow) {
                    "🌅 明日${data.tomorrowName}·${data.tomorrowWeek}周"
                } else {
                    "📅 ${data.todayName}·${data.week}周"
                }
                val badge = if (data.showingTomorrow) "明${data.tomorrowCourses.size}节" else "剩${data.remainingCourses.size}节"
                val slots = listOf(
                    Triple(R.id.widget_cc_c0_card, R.id.widget_cc_c0_head, R.id.widget_cc_c0_body),
                    Triple(R.id.widget_cc_c1_card, R.id.widget_cc_c1_head, R.id.widget_cc_c1_body),
                    Triple(R.id.widget_cc_c2_card, R.id.widget_cc_c2_head, R.id.widget_cc_c2_body)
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
                    Intent(appCtx, this@CourseCompactWidgetProvider.javaClass).apply { action = ACTION_REFRESH_COURSE_COMPACT },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (id in appWidgetIds) {
                    val views = RemoteViews(appCtx.packageName, R.layout.widget_course_compact).apply {
                        setTextViewText(R.id.widget_course_compact_title, if (friendMode) (friend?.name ?: "好友课表") + if (data.showingTomorrow) " · 明日" else " · 今日" else title)
                        setTextViewText(R.id.widget_course_compact_badge, badge)

                        when {
                            data.allCoursesEmpty -> {
                                WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, slots[0].first, slots[0].second, slots[0].third, "暂未导入课表", if (friendMode) "请先导入好友课表" else "点此打开 App 同步")
                                WidgetDataHelper.hideSlot(this, slots[1].first)
                                WidgetDataHelper.hideSlot(this, slots[2].first)
                            }
                            data.displayCourses.isEmpty() && data.showingTomorrow -> {
                                WidgetDataHelper.bindTwoLineSlot(
                                    appCtx, this, slots[0].first, slots[0].second, slots[0].third,
                                    R.drawable.widget_tile_6, R.color.widget_accent_green,
                                    "今日课程已上完 🎉",
                                    "明日无课 ✨"
                                )
                                WidgetDataHelper.hideSlot(this, slots[1].first)
                                WidgetDataHelper.hideSlot(this, slots[2].first)
                            }
                            data.displayCourses.isEmpty() -> {
                                WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, slots[0].first, slots[0].second, slots[0].third, "今天没有课 ✨", "好好放松或自习吧")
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
                                        WidgetDataHelper.bindTwoLineSlot(
                                            appCtx, this, slots[i].first, slots[i].second, slots[i].third, bg, fg,
                                            "$startStr ${c.name}",
                                            "$loc · ${c.startSection}-${c.endSection}节"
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
            refresh(context, CourseCompactWidgetProvider::class.java)
            refresh(context, FriendCourseWidgetProvider::class.java)
        }

        private fun refresh(context: Context, provider: Class<out CourseCompactWidgetProvider>) {
            val appCtx = context.applicationContext
            val mgr = AppWidgetManager.getInstance(appCtx)
            val ids = mgr.getAppWidgetIds(ComponentName(appCtx, provider))
            if (ids.isNotEmpty()) {
                val intent = Intent(appCtx, provider).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appCtx.sendBroadcast(intent)
            }
        }
    }
}
