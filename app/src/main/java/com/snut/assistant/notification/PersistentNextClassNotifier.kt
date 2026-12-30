package com.snut.assistant.notification

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.snut.assistant.MainActivity
import com.snut.assistant.R
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.withExamOverride
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.PickupCodeHelper
import com.snut.assistant.data.SessionStore
import com.snut.assistant.data.SnutScheduleClock
import com.snut.assistant.data.TodoStore
import com.snut.assistant.data.WeekUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Silent ongoing notification / Android 16+ Live Updates capsule.
 * - Calm collapsed chip: "上课剩X分" / "X分后上课" / "HH:mm有课" / "待取快递X" (no rapid flickering).
 * - Rich expanded view: full class details + all pending express pickup codes + pending todo summary,
 *   with one-tap "✓ 已取" and "关闭实况" actions.
 * - Auto-hides when today has no remaining classes AND no pending pickups; wakes up next morning at 07:00.
 */
object PersistentNextClassNotifier {
    private const val CHANNEL_ID_LEGACY = "snut_ongoing_next_class"
    private const val CHANNEL_ID_LIVE = "snut_live_updates_v2"
    private const val NOTIF_ID = 9527
    private const val LIVE_TICK_REQ_CODE = 9528

    fun isLiveUpdatesSupported(): Boolean = Build.VERSION.SDK_INT >= 36

    fun canPostLiveUpdates(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 36) return false
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return runCatching { mgr.canPostPromotedNotifications() }.getOrDefault(false)
    }

    fun openLiveUpdatesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= 36) {
            runCatching {
                Toast.makeText(
                    context.applicationContext,
                    "👉 请开启「实况更新 / 实时通知」，上课进度与取件码将直接上岛展示",
                    Toast.LENGTH_LONG
                ).show()
            }
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) return
        }
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }

    fun advancePickupCycle(context: Context) {
        // Kept as no-op for broadcast receiver compatibility (collapsed chip stays calm & steady)
    }

    fun syncFromDb(context: Context) {
        val appCtx = context.applicationContext
        val store = SessionStore(appCtx)
        val anyEnabled = store.persistentNextClassNotice || (isLiveUpdatesSupported() && store.liveIslandEnabled)
        if (!anyEnabled) {
            cancel(appCtx)
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val courses = AppDatabase.getInstance(appCtx).courseDao().getAll()
                sync(appCtx, courses)
            }
        }
    }

    private data class Deadline(val at: Long, val window: Int, val kind: String, val name: String, val detail: String)

    suspend fun sync(context: Context, courses: List<CourseEntity>) {
        val appCtx = context.applicationContext
        val store = SessionStore(appCtx)
        val useLiveIsland = isLiveUpdatesSupported() && store.liveIslandEnabled
        val useOngoingShade = store.persistentNextClassNotice
        if (!useLiveIsland && !useOngoingShade) {
            cancel(appCtx)
            return
        }
        if (!NotificationManagerCompat.from(appCtx).areNotificationsEnabled()) return

        ensureChannels(appCtx)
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

        val todayRemaining = courses
            .filter { it.dayOfWeek == todayIso && WeekUtils.isCourseActiveInWeek(it.weeksText, week) }
            .sortedBy { it.startSection }
            .filter { SnutScheduleClock.slot(it.endSection, isSummer).endMinutesOfDay > nowMin }

        val pendingTodos = TodoStore.getPending(appCtx)
        val pendingPickups = runCatching { PickupCodeHelper.loadPendingPickups(appCtx) }.getOrDefault(emptyList())

        val now = System.currentTimeMillis()
        val deadlines = mutableListOf<Deadline>()
        if (useLiveIsland) {
            val db = AppDatabase.getInstance(appCtx)
            if (store.liveExams) {
                val edits = store.examOverrides
                val ignored = store.ignoredExamIds + store.completedExamIds
                db.examDao().getAll().filterNot { it.id in ignored }.forEach {
                    val exam = it.withExamOverride(edits)
                    val start = ReminderScheduler.parseExamStartMillis(exam.examTime) ?: return@forEach
                    if (start > now) deadlines += Deadline(start, 60, "开考", exam.courseName,
                        listOf(exam.location, exam.seatNumber).filter { text -> text.isNotBlank() }.joinToString(" · "))
                }
            }
            if (store.liveHomework) {
                val ignored = store.ignoredAssignmentIds
                val hidden = if (store.customCourseFilterActive) store.hiddenAssignmentCourses else emptySet()
                db.assignmentDao().getPending().forEach {
                    val end = it.deadlineEpochMillis ?: return@forEach
                    if (end > now && it.id !in ignored && it.courseName !in hidden)
                        deadlines += Deadline(end, 30, "截止", it.title, it.courseName)
                }
            }
        }
        val urgent = deadlines.filter { it.at - now <= it.window * 60_000L }.minByOrNull { it.at }
        val wake = deadlines.map { it.at - now - it.window * 60_000L }.filter { it > 0 }.minOrNull()
        if (todayRemaining.isEmpty() && pendingPickups.isEmpty() && urgent == null) {
            runCatching { NotificationManagerCompat.from(appCtx).cancel(NOTIF_ID) }
            scheduleNextLiveTick(appCtx, minOf(delayUntilNextMidnightMs(), wake ?: Long.MAX_VALUE))
            return
        }

        var shortChip: String
        var title: String
        var compactText: String
        var liveProgressPct: Int? = null
        var nextTickDelayMs: Long? = null
        val expandedLines = mutableListOf<String>()

        if (todayRemaining.isNotEmpty()) {
            val next = todayRemaining.first()
            val startSlot = SnutScheduleClock.slot(next.startSection, isSummer)
            val endSlot = SnutScheduleClock.slot(next.endSection, isSummer)
            val startMin = startSlot.startMinutesOfDay
            val endMin = endSlot.endMinutesOfDay
            val loc = next.location.ifBlank { "地点待定" }
            val pickupBadge = if (pendingPickups.isNotEmpty()) " · 快递${pendingPickups.size}件" else ""

            val pickupCount = pendingPickups.size
            if (nowMin in startMin until endMin) {
                val total = (endMin - startMin).coerceAtLeast(1)
                val elapsed = (nowMin - startMin).coerceIn(0, total)
                val remain = (endMin - nowMin).coerceAtLeast(1)
                liveProgressPct = ((elapsed * 100f) / total).toInt().coerceIn(5, 99)
                shortChip = if (pickupCount > 0) "${remain}m下·${pickupCount}件" else "${remain}m下"
                title = "上课中：${next.name}$pickupBadge"
                compactText = "@$loc · ${endSlot.endText}下课（剩${remain}分）"
                expandedLines.add("📍 @$loc · ${startSlot.startText}-${endSlot.endText}（剩${remain}分钟，今日剩${todayRemaining.size}节）")
                nextTickDelayMs = 60_000L
            } else {
                val minsUntil = (startMin - nowMin).coerceAtLeast(1)
                if (minsUntil <= 60) {
                    liveProgressPct = (((60 - minsUntil) * 100f) / 60f).toInt().coerceIn(5, 95)
                    shortChip = if (pickupCount > 0) "${minsUntil}m上·${pickupCount}件" else "${minsUntil}m上"
                    nextTickDelayMs = 60_000L
                } else {
                    shortChip = if (pickupCount > 0) "${startSlot.startText}上·${pickupCount}件" else "${startSlot.startText}上"
                    nextTickDelayMs = ((minsUntil - 60).coerceAtLeast(1)) * 60_000L
                }
                val between = minsUntil <= 30 && courses.any {
                    it.dayOfWeek == todayIso && WeekUtils.isCourseActiveInWeek(it.weeksText, week) &&
                        nowMin - SnutScheduleClock.slot(it.endSection, isSummer).endMinutesOfDay in 0..30
                }
                title = if (between) "课间 · ${minsUntil} 分钟后上 ${next.name}$pickupBadge" else "下节：${next.name}$pickupBadge"
                if (between && pickupCount == 0) shortChip = "课间${minsUntil}m"
                compactText = "${startSlot.startText}-${endSlot.endText} · @$loc（今日剩${todayRemaining.size}节）"
                expandedLines.add("📚 ${startSlot.startText}-${endSlot.endText} · @$loc（今日剩${todayRemaining.size}节）")
            }

            // Append all pending pickup codes into expanded view
            if (pendingPickups.isNotEmpty()) {
                val pickupInline = pendingPickups.joinToString(" · ") { "${it.code}(${it.station})" }
                compactText = "$compactText ｜ 📦 $pickupInline"
                pendingPickups.forEach { pkg ->
                    val locHint = if (pkg.locationHint.isNotBlank()) " · ${pkg.locationHint}" else ""
                    expandedLines.add("📦 ${pkg.code} · ${pkg.station}$locHint")
                }
            }
        } else {
            // No remaining classes today, resident express pickups only; wake at 00:00 tomorrow to pick up next day's classes immediately
            shortChip = "${pendingPickups.size}件快递"
            title = "📦 待取快递（共 ${pendingPickups.size} 件）"
            compactText = pendingPickups.joinToString(" ｜ ") { "${it.code} (${it.station})" }
            pendingPickups.forEach { pkg ->
                val locHint = if (pkg.locationHint.isNotBlank()) " · ${pkg.locationHint}" else ""
                expandedLines.add("📦 ${pkg.code} · ${pkg.station}$locHint")
            }
            nextTickDelayMs = delayUntilNextMidnightMs()
        }

        if (urgent != null) {
            val left = ((urgent.at - now + 59_999L) / 60_000L).coerceAtLeast(1)
            val message = "${left} 分钟后${urgent.kind} · ${urgent.name}"
            if (store.liveDeadlineFirst || todayRemaining.isEmpty()) {
                shortChip = "${left}m${urgent.kind}"
                title = message
                compactText = urgent.detail.ifBlank { urgent.name }
                liveProgressPct = null
            }
            expandedLines.add(0, "$message  ${urgent.detail}")
            nextTickDelayMs = minOf(60_000L, urgent.at - now)
        }
        if (wake != null) nextTickDelayMs = minOf(nextTickDelayMs ?: Long.MAX_VALUE, wake)
        if (pendingTodos.isNotEmpty()) {
            val firstTodo = pendingTodos.first()
            val notePart = if (firstTodo.note.isNotBlank()) "（${firstTodo.note}）" else ""
            expandedLines.add("✅ 待办(${pendingTodos.size})：${firstTodo.title}$notePart")
        }

        val expandedBody = expandedLines.joinToString("\n")

        val pi = PendingIntent.getActivity(
            appCtx, 9527, Intent(appCtx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val firstPickup = pendingPickups.firstOrNull()
        val markPickedPi = firstPickup?.let { pkg ->
            PendingIntent.getBroadcast(
                appCtx,
                9531,
                Intent(appCtx, ReminderReceiver::class.java).apply {
                    action = "com.snut.assistant.ACTION_MARK_PICKED_${pkg.id.hashCode()}"
                    putExtra(ReminderReceiver.EXTRA_MARK_PICKED_ID, pkg.id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val dismissPi = PendingIntent.getBroadcast(
            appCtx,
            9530,
            Intent(appCtx, ReminderReceiver::class.java).apply {
                action = if (useLiveIsland) "com.snut.assistant.ACTION_DISABLE_LIVE" else "com.snut.assistant.ACTION_DISABLE_ONGOING"
                putExtra(ReminderReceiver.EXTRA_DISABLE_LIVE, true)
                putExtra(ReminderReceiver.EXTRA_DISABLE_ISLAND_ONLY, useLiveIsland)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val manager = NotificationManagerCompat.from(appCtx)
        val postedLive = if (useLiveIsland && Build.VERSION.SDK_INT >= 36) runCatching {
            val builder = Notification.Builder(appCtx, CHANNEL_ID_LIVE)
                .setSmallIcon(R.drawable.ic_stat_snut)
                .setColor(0xFF2563EB.toInt())
                .setContentTitle(title)
                .setContentText(compactText)
                .setShortCriticalText(shortChip)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_STATUS)
                .setContentIntent(pi)
                .setExtras(Bundle().apply {
                    putBoolean("android.requestPromotedOngoing", true)
                })

            if (markPickedPi != null && firstPickup != null) {
                builder.addAction(
                    Notification.Action.Builder(null, "✓ 已取 ${firstPickup.code.take(8)}", markPickedPi).build()
                )
            }
            builder.addAction(Notification.Action.Builder(null, "关闭实况", dismissPi).build())

            if (liveProgressPct != null && pendingPickups.isEmpty()) {
                val progressStyle = Notification.ProgressStyle()
                    .setStyledByProgress(true)
                    .setProgress(liveProgressPct)
                    .addProgressSegment(
                        Notification.ProgressStyle.Segment(100).setColor(0xFF2563EB.toInt())
                    )
                builder.setStyle(progressStyle)
            } else {
                builder.setStyle(Notification.BigTextStyle().bigText(expandedBody))
            }
            manager.notify(NOTIF_ID, builder.build())
        }.isSuccess else false
        if (!postedLive) {
            val compatBuilder = NotificationCompat.Builder(appCtx, CHANNEL_ID_LEGACY)
                .setSmallIcon(R.drawable.ic_stat_snut)
                .setColor(0xFF2563EB.toInt())
                .setContentTitle(title)
                .setContentText(compactText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(pi)
            if (markPickedPi != null && firstPickup != null) {
                compatBuilder.addAction(0, "✓ 已取 ${firstPickup.code.take(8)}", markPickedPi)
            }
            compatBuilder.addAction(0, "关闭常驻", dismissPi)
            runCatching { manager.notify(NOTIF_ID, compatBuilder.build()) }
        }

        if (nextTickDelayMs != null) {
            scheduleNextLiveTick(appCtx, nextTickDelayMs)
        } else {
            cancelLiveTick(appCtx)
        }
    }

    fun cancel(context: Context) {
        cancelLiveTick(context)
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIF_ID) }
    }

    private fun delayUntilNextMidnightMs(): Long {
        val nextMidnight = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }
        return (nextMidnight.timeInMillis - System.currentTimeMillis()).coerceAtLeast(60_000L)
    }

    private fun scheduleNextLiveTick(context: Context, delayMs: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            LIVE_TICK_REQ_CODE,
            Intent(context, ReminderReceiver::class.java).apply {
                action = "com.snut.assistant.ACTION_LIVE_UPDATE_TICK"
                putExtra(ReminderReceiver.EXTRA_LIVE_TICK, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = System.currentTimeMillis() + delayMs.coerceAtLeast(30_000L)
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    private fun cancelLiveTick(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            LIVE_TICK_REQ_CODE,
            Intent(context, ReminderReceiver::class.java).apply {
                action = "com.snut.assistant.ACTION_LIVE_UPDATE_TICK"
                putExtra(ReminderReceiver.EXTRA_LIVE_TICK, true)
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        runCatching { am.cancel(pi) }
    }

    private fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= 36 && mgr.getNotificationChannel(CHANNEL_ID_LIVE) == null) {
                val liveCh = NotificationChannel(
                    CHANNEL_ID_LIVE,
                    "实况胶囊 / 下一节课（静音）",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "在状态栏实况胶囊与锁屏静音展示当前上课进度、下节教室与待取快递"
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
                mgr.createNotificationChannel(liveCh)
            }
            if (mgr.getNotificationChannel(CHANNEL_ID_LEGACY) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID_LEGACY,
                    "常驻下一节课（静音）",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "在状态栏静音常驻显示下一节课时间与教室"
                    setShowBadge(false)
                }
                mgr.createNotificationChannel(ch)
            }
        }
    }
}
