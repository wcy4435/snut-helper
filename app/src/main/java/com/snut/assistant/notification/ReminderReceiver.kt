package com.snut.assistant.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val content = intent.getStringExtra(EXTRA_CONTENT) ?: return
        val channelId = intent.getStringExtra(EXTRA_CHANNEL) ?: NotificationHelper.CHANNEL_HOMEWORK
        val id = intent.getIntExtra(EXTRA_ID, title.hashCode())
        NotificationHelper.showNotification(context, channelId, id, title, content)
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_CONTENT = "extra_content"
        const val EXTRA_CHANNEL = "extra_channel"
        const val EXTRA_ID = "extra_id"
    }
}
