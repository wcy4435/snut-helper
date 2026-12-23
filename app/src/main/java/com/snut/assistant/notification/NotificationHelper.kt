package com.snut.assistant.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.snut.assistant.MainActivity
import com.snut.assistant.R

object NotificationHelper {
    const val CHANNEL_COURSE = "channel_course_reminder"
    // Merged with CHANNEL_COURSE so enabling floating/banner notifications once covers class, homework, AND todo reminders!
    const val CHANNEL_HOMEWORK = CHANNEL_COURSE
    const val CHANNEL_TODO = CHANNEL_COURSE
    const val CHANNEL_AUTH = "channel_auth_status"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Remove legacy separate channels so users only configure floating/banner permissions once
        runCatching { nm.deleteNotificationChannel("channel_homework_deadline") }
        runCatching { nm.deleteNotificationChannel("channel_todo_reminder") }

        val courseAndHwChannel = NotificationChannel(
            CHANNEL_COURSE,
            "上课、作业与待办提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "在上课前、学习通作业及个人待办截止前发送横幅提醒（一次开启全部生效）"
        }

        val authChannel = NotificationChannel(
            CHANNEL_AUTH,
            "登录态与同步状态",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "当教务或学习通会话过期时提醒重新登录"
        }

        nm.createNotificationChannels(listOf(courseAndHwChannel, authChannel))
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        content: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_snut)
            .setColor(0xFF2563EB.toInt())
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    /**
     * Compares newly fetched grades against previously cached grades and fires a high-priority
     * notification when one or more brand-new final grades appear (skips initial empty cache).
     */
    fun notifyNewGradesIfAny(
        context: Context,
        oldGrades: List<com.snut.assistant.data.GradeEntity>,
        newGrades: List<com.snut.assistant.data.GradeEntity>
    ) {
        if (oldGrades.isEmpty() || newGrades.isEmpty()) return
        val oldIds = oldGrades.map { it.id }.toHashSet()
        val added = newGrades.filter { it.id !in oldIds }
        if (added.isEmpty()) return

        val (title, content) = if (added.size == 1) {
            val g = added.first()
            val extra = buildList {
                if (g.credit.isNotBlank()) add("学分 ${g.credit}")
                if (g.gpa.isNotBlank()) add("绩点 ${g.gpa}")
                if (g.semester.isNotBlank()) add(g.semester)
            }.joinToString(" · ")
            "🎉 期末出分：《${g.courseName}》${g.score}" to extra.ifBlank { "点击打开「考试 → 期末成绩」查看详情" }
        } else {
            val preview = added.take(3).joinToString("、") { "${it.courseName} ${it.score}" }
            val suffix = if (added.size > 3) " 等 ${added.size} 门" else ""
            "🎉 期末新出 ${added.size} 门成绩" to "$preview$suffix，点击查看最新均分与绩点"
        }

        showNotification(
            context = context,
            channelId = CHANNEL_COURSE,
            notificationId = 9105,
            title = title,
            content = content
        )
    }
}
