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
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}
