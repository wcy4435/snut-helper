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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * 2x2 Compact Homework-Only Widget: Displays up to 4 individual pastel course-tinted assignment cards.
 */
class HomeworkReminderWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgetsAsync(context, appWidgetManager, appWidgetIds, syncChaoxing = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_HOMEWORK) {
            if (!tryAcquireRefreshSlot()) return
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, HomeworkReminderWidgetProvider::class.java))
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
        val title = "📝 作业"
        val badge = when {
            data.urgent24hCount > 0 -> "急${data.urgent24hCount}/共${data.activeAssignments.size}"
            data.activeAssignments.isNotEmpty() -> "待交${data.activeAssignments.size}项"
            else -> "已清零"
        }

        val slots = listOf(
            Triple(R.id.widget_hw_c0_card, R.id.widget_hw_c0_head, R.id.widget_hw_c0_body),
            Triple(R.id.widget_hw_c1_card, R.id.widget_hw_c1_head, R.id.widget_hw_c1_body),
            Triple(R.id.widget_hw_c2_card, R.id.widget_hw_c2_head, R.id.widget_hw_c2_body),
            Triple(R.id.widget_hw_c3_card, R.id.widget_hw_c3_head, R.id.widget_hw_c3_body)
        )

        val openPi = PendingIntent.getActivity(
            appCtx, 20,
            Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val refreshPi = PendingIntent.getBroadcast(
            appCtx, 21,
            Intent(appCtx, HomeworkReminderWidgetProvider::class.java).apply { action = ACTION_REFRESH_HOMEWORK },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (id in appWidgetIds) {
            val views = RemoteViews(appCtx.packageName, R.layout.widget_homework_reminder).apply {
                setTextViewText(R.id.widget_hw_title, title)
                setTextViewText(R.id.widget_hw_badge, badge)

                when {
                    data.allAssignmentsEmpty && !data.hasChaoxingSession -> {
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, slots[0].first, slots[0].second, slots[0].third, "暂未登录学习通", "点此打开 App 同步")
                        for (i in 1 until slots.size) WidgetDataHelper.hideSlot(this, slots[i].first)
                    }
                    data.allAssignmentsEmpty -> {
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, slots[0].first, slots[0].second, slots[0].third, "暂无作业记录", "点右上角 ↻ 刷新")
                        for (i in 1 until slots.size) WidgetDataHelper.hideSlot(this, slots[i].first)
                    }
                    data.activeAssignments.isEmpty() && data.notStartedCount > 0 -> {
                        WidgetDataHelper.bindNeutralTwoLineSlot(appCtx, this, slots[0].first, slots[0].second, slots[0].third, "暂无进行中作业", "另有 ${data.notStartedCount} 项尚未开始")
                        for (i in 1 until slots.size) WidgetDataHelper.hideSlot(this, slots[i].first)
                    }
                    data.activeAssignments.isEmpty() -> {
                        WidgetDataHelper.bindTwoLineSlot(
                            appCtx, this, slots[0].first, slots[0].second, slots[0].third,
                            R.drawable.widget_tile_6, R.color.widget_accent_green,
                            "待交作业已全部清零 🎉",
                            "继续保持好状态"
                        )
                        for (i in 1 until slots.size) WidgetDataHelper.hideSlot(this, slots[i].first)
                    }
                    else -> {
                        for (i in slots.indices) {
                            val hw = data.activeAssignments.getOrNull(i)
                            if (hw == null) {
                                WidgetDataHelper.hideSlot(this, slots[i].first)
                            } else {
                                val rawCourse = hw.courseName.ifBlank { "学习通" }
                                val courseShort = WidgetDataHelper.cleanShortCourseName(rawCourse, 10)
                                val (bg, fg) = WidgetDataHelper.tileStyleFor(rawCourse)
                                val cd = WidgetDataHelper.formatCompactCountdown(hw, data.nowMillis)
                                val d = WidgetDataHelper.formatShortDate(hw)
                                val dTail = if (d.isNotBlank()) " · $d" else ""
                                val hwTitle = hw.title.ifBlank { "待交作业" }
                                WidgetDataHelper.bindTwoLineSlot(
                                    appCtx, this, slots[i].first, slots[i].second, slots[i].third, bg, fg,
                                    "$cd · $courseShort$dTail",
                                    hwTitle
                                )
                            }
                        }
                    }
                }

                setOnClickPendingIntent(R.id.widget_hw_root, openPi)
                setOnClickPendingIntent(R.id.widget_hw_refresh, refreshPi)
            }
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    companion object {
        private const val ACTION_REFRESH_HOMEWORK = "com.snut.assistant.widget.ACTION_REFRESH_HOMEWORK"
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
            val ids = mgr.getAppWidgetIds(ComponentName(appCtx, HomeworkReminderWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(appCtx, HomeworkReminderWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appCtx.sendBroadcast(intent)
            }
        }
    }
}
