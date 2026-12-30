package com.snut.assistant.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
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
import com.snut.assistant.widget.TodayCourseWidgetProvider
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val store = SessionStore(ctx)
        val db = AppDatabase.getInstance(ctx)
        val target = inputData.getString(KEY_TARGET) ?: TARGET_ALL

        if ((target == TARGET_SNUT || target == TARGET_ALL) &&
            (store.hasSnutSession() || store.hasSnutCredentials()) &&
            store.checkSnutRateLimit() == null
        ) {
            store.recordSnutSyncAttempt()
            when (val res = SnutSyncService(store).fetchSchedule()) {
                is SnutSyncService.SyncResult.Success -> {
                    store.snutSessionExpired = false
                    db.courseDao().mergeRemote(res.courses)
                }
                is SnutSyncService.SyncResult.AuthExpired -> {
                    store.snutSessionExpired = true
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
            val academic = SnutSyncService(store)
            val ex = academic.fetchAcademic(false).exams
            if (ex.isNotEmpty()) db.examDao().replaceAll(ex)
            val gr = academic.fetchAcademic(true).grades
            if (gr.isNotEmpty()) {
                val oldGrades = db.gradeDao().getAll()
                db.gradeDao().replaceAll(gr)
                NotificationHelper.notifyNewGradesIfAny(ctx, oldGrades, gr)
            }
            TodayCourseWidgetProvider.updateAllWidgets(ctx)
        }

        if ((target == TARGET_CHAOXING || target == TARGET_ALL) &&
            (store.hasChaoxingSession() || store.hasChaoxingCredentials()) &&
            store.checkChaoxingRateLimit() == null
        ) {
            store.recordChaoxingSyncAttempt()
            when (val res = ChaoxingSyncService(store).fetchAssignments()) {
                is ChaoxingSyncService.SyncResult.Success -> {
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
                    TodayCourseWidgetProvider.updateAllWidgets(ctx)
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
        private const val LEGACY_WORK_NAME = "snut_chaoxing_periodic_sync"
        private const val WORK_NAME_SNUT = "snut_only_periodic_sync"
        private const val WORK_NAME_CHAOXING = "chaoxing_only_periodic_sync"
        private const val KEY_TARGET = "sync_target"
        private const val TARGET_SNUT = "SNUT"
        private const val TARGET_CHAOXING = "CHAOXING"
        private const val TARGET_ALL = "ALL"

        fun enqueuePeriodic(context: Context, replaceExisting: Boolean = false) {
            val wm = WorkManager.getInstance(context)
            // Cancel legacy combined 4h worker so SNUT doesn't run every 4h
            wm.cancelUniqueWork(LEGACY_WORK_NAME)

            val store = SessionStore(context)
            val policy = if (replaceExisting) {
                ExistingPeriodicWorkPolicy.UPDATE
            } else {
                ExistingPeriodicWorkPolicy.KEEP
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val snutHours = store.snutSyncIntervalHours
            if (snutHours <= 0) {
                wm.cancelUniqueWork(WORK_NAME_SNUT)
            } else {
                val req = PeriodicWorkRequestBuilder<SyncWorker>(snutHours.toLong(), TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .setInputData(Data.Builder().putString(KEY_TARGET, TARGET_SNUT).build())
                    .build()
                wm.enqueueUniquePeriodicWork(WORK_NAME_SNUT, policy, req)
            }

            val cxHours = store.chaoxingSyncIntervalHours
            if (cxHours <= 0) {
                wm.cancelUniqueWork(WORK_NAME_CHAOXING)
            } else {
                val req = PeriodicWorkRequestBuilder<SyncWorker>(cxHours.toLong(), TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .setInputData(Data.Builder().putString(KEY_TARGET, TARGET_CHAOXING).build())
                    .build()
                wm.enqueueUniquePeriodicWork(WORK_NAME_CHAOXING, policy, req)
            }
        }
    }
}
