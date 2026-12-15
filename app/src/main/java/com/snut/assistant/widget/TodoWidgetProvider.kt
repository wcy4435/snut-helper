package com.snut.assistant.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.snut.assistant.MainActivity
import com.snut.assistant.R
import com.snut.assistant.data.TodoStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Standalone Todo Desktop Widget:
 * Shows up to 4 pending todos; each row has a right-side circle button (○).
 * Tapping the circle flashes a green ✓ for 420ms, marks the todo completed,
 * and removes it from the home-screen widget.
 */
class TodoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        renderAll(context.applicationContext, appWidgetManager, appWidgetIds, checkedFlashId = null)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appCtx = context.applicationContext
        val mgr = AppWidgetManager.getInstance(appCtx)
        val ids = mgr.getAppWidgetIds(ComponentName(appCtx, TodoWidgetProvider::class.java))
        if (ids.isEmpty()) return

        when (intent.action) {
            ACTION_TODO_REFRESH -> {
                renderAll(appCtx, mgr, ids, checkedFlashId = null)
            }
            ACTION_TODO_TOGGLE -> {
                val todoId = intent.getStringExtra(EXTRA_TODO_ID) ?: return
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        // Step 1: Immediately flash green ✓ on the tapped circle
                        renderAll(appCtx, mgr, ids, checkedFlashId = todoId)
                        delay(420L)
                        // Step 2: Persist completion and remove from desktop widget
                        TodoStore.markDone(appCtx, todoId)
                        renderAll(appCtx, mgr, ids, checkedFlashId = null)
                        com.snut.assistant.notification.PersistentNextClassNotifier.syncFromDb(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun renderAll(
        appCtx: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        checkedFlashId: String?
    ) {
        val pending = TodoStore.getPending(appCtx)
        val rows = listOf(
            Triple(R.id.widget_todo_r0, R.id.widget_todo_t0, R.id.widget_todo_c0),
            Triple(R.id.widget_todo_r1, R.id.widget_todo_t1, R.id.widget_todo_c1),
            Triple(R.id.widget_todo_r2, R.id.widget_todo_t2, R.id.widget_todo_c2),
            Triple(R.id.widget_todo_r3, R.id.widget_todo_t3, R.id.widget_todo_c3)
        )

        val openTodoPi = PendingIntent.getActivity(
            appCtx,
            501,
            Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TODO_TAB, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val addTodoPi = PendingIntent.getActivity(
            appCtx,
            502,
            Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TODO_TAB, true)
                putExtra(EXTRA_OPEN_TODO_ADD, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(appCtx.packageName, R.layout.widget_todo_list).apply {
                setTextViewText(R.id.widget_todo_badge, "剩${pending.size}项")
                setOnClickPendingIntent(R.id.widget_todo_root, openTodoPi)
                setOnClickPendingIntent(R.id.widget_todo_add, addTodoPi)

                if (pending.isEmpty()) {
                    setViewVisibility(R.id.widget_todo_empty, View.VISIBLE)
                    for ((rowId, _, _) in rows) {
                        setViewVisibility(rowId, View.GONE)
                    }
                } else {
                    setViewVisibility(R.id.widget_todo_empty, View.GONE)
                    for (i in rows.indices) {
                        val (rowId, textId, circleId) = rows[i]
                        val item = pending.getOrNull(i)
                        if (item == null) {
                            setViewVisibility(rowId, View.GONE)
                        } else {
                            setViewVisibility(rowId, View.VISIBLE)
                            val isFlashing = item.id == checkedFlashId
                            val dueSuffix = item.remindAtMillis?.takeIf { it > 0L }?.let { ts ->
                                val nowCal = java.util.Calendar.getInstance()
                                val dueCal = java.util.Calendar.getInstance().apply { timeInMillis = ts }
                                val sameDay = nowCal.get(java.util.Calendar.YEAR) == dueCal.get(java.util.Calendar.YEAR) &&
                                    nowCal.get(java.util.Calendar.DAY_OF_YEAR) == dueCal.get(java.util.Calendar.DAY_OF_YEAR)
                                val fmt = if (sameDay) "HH:mm" else "MM-dd"
                                " · " + java.text.SimpleDateFormat(fmt, java.util.Locale.CHINA).format(java.util.Date(ts))
                            } ?: ""
                            val noteSuffix = if (item.note.isNotBlank()) " (${item.note})" else ""
                            val displayText = "${item.title}$noteSuffix$dueSuffix"
                            setTextViewText(textId, displayText)
                            WidgetDataHelper.setAdaptiveTextColor(
                                appCtx,
                                this,
                                textId,
                                if (isFlashing) R.color.widget_text_secondary else R.color.widget_text_primary
                            )
                            if (isFlashing) {
                                setInt(circleId, "setBackgroundResource", R.drawable.widget_todo_circle_checked)
                                setTextViewText(circleId, "✓")
                            } else {
                                setInt(circleId, "setBackgroundResource", R.drawable.widget_todo_circle)
                                setTextViewText(circleId, "")
                            }

                            val toggleIntent = Intent(appCtx, TodoWidgetProvider::class.java).apply {
                                action = ACTION_TODO_TOGGLE
                                putExtra(EXTRA_TODO_ID, item.id)
                            }
                            val togglePi = PendingIntent.getBroadcast(
                                appCtx,
                                ("todo_toggle_${widgetId}_${i}_${item.id}").hashCode(),
                                toggleIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            setOnClickPendingIntent(circleId, togglePi)
                        }
                    }
                }
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        const val ACTION_TODO_TOGGLE = "com.snut.assistant.widget.ACTION_TODO_TOGGLE"
        const val ACTION_TODO_REFRESH = "com.snut.assistant.widget.ACTION_TODO_REFRESH"
        const val EXTRA_TODO_ID = "extra_todo_id"
        const val EXTRA_OPEN_TODO_TAB = "extra_open_todo_tab"
        const val EXTRA_OPEN_TODO_ADD = "extra_open_todo_add"

        fun updateAllWidgets(context: Context) {
            val appCtx = context.applicationContext
            val mgr = AppWidgetManager.getInstance(appCtx)
            val ids = mgr.getAppWidgetIds(ComponentName(appCtx, TodoWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(appCtx, TodoWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appCtx.sendBroadcast(intent)
            }
        }
    }
}
