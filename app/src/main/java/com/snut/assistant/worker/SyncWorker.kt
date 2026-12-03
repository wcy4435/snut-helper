package com.snut.assistant.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.SessionStore
import com.snut.assistant.network.ChaoxingSyncService
import com.snut.assistant.network.SnutSyncService
import com.snut.assistant.notification.NotificationHelper
import com.snut.assistant.notification.ReminderScheduler
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val store = SessionStore(ctx)
        val db = AppDatabase.getInstance(ctx)

        if (store.hasSnutSession() || store.hasSnutCredentials()) {
            when (val res = SnutSyncService(store).fetchSchedule()) {
                is SnutSyncService.SyncResult.Success -> {
                    db.courseDao().replaceAll(res.courses)
                }
                is SnutSyncService.SyncResult.AuthExpired -> {
                    NotificationHelper.showNotification(
                        ctx,
                        NotificationHelper.CHANNEL_AUTH,
                        9001,
                        "教务系统会话已过期",
                        "请打开「陕理工课表作业助手」重新登录一次以继续自动同步课表。"
                    )
                }
                is SnutSyncService.SyncResult.Error -> Unit
            }
            val (ex, gr) = SnutSyncService(store).fetchExamsAndGrades()
            if (ex.isNotEmpty()) db.examDao().replaceAll(ex)
            if (gr.isNotEmpty()) db.gradeDao().replaceAll(gr)
        }

        if (store.hasChaoxingSession() || store.hasChaoxingCredentials()) {
            when (val res = ChaoxingSyncService(store).fetchAssignments()) {
                is ChaoxingSyncService.SyncResult.Success -> {
                    // Preserve existing notification flags
                    val merged = res.assignments.map { incoming ->
                        val old = db.assignmentDao().getById(incoming.id)
                        if (old != null) {
                            incoming.copy(
                                notified24h = old.notified24h,
                                notified2h = old.notified2h
                            )
                        } else {
                            incoming
                        }
                    }
                    db.assignmentDao().upsertAll(merged)
                }
                is ChaoxingSyncService.SyncResult.AuthExpired -> {
                    NotificationHelper.showNotification(
                        ctx,
                        NotificationHelper.CHANNEL_AUTH,
                        9002,
                        "学习通会话已过期",
                        "请打开「陕理工课表作业助手」重新登录学习通以继续监控作业截止日期。"
                    )
                }
                is ChaoxingSyncService.SyncResult.Error -> Unit
            }
        }

        ReminderScheduler.rescheduleAll(ctx)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "snut_chaoxing_periodic_sync"

        fun enqueuePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<SyncWorker>(4, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
