package com.snut.assistant.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.AssignmentEntity
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.SessionStore
import com.snut.assistant.network.ChaoxingSyncService
import com.snut.assistant.network.SnutSyncService
import com.snut.assistant.notification.NotificationHelper
import com.snut.assistant.notification.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountUiState(
    val snutLoggedIn: Boolean = false,
    val chaoxingLoggedIn: Boolean = false,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val notify24h: Boolean = true,
    val notify2h: Boolean = true,
    val classRemindMinutes: Int = 20,
    val homeworkHours1: Int = 24,
    val homeworkHours2: Int = 2
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val store = SessionStore(application)
    private val snutService = SnutSyncService(store)
    private val chaoxingService = ChaoxingSyncService(store)

    val courses: StateFlow<List<CourseEntity>> = db.courseDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val assignments: StateFlow<List<AssignmentEntity>> = db.assignmentDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(
        AccountUiState(
            snutLoggedIn = store.hasSnutSession(),
            chaoxingLoggedIn = store.hasChaoxingSession(),
            notify24h = store.notifyHomework24h,
            notify2h = store.notifyHomework2h,
            classRemindMinutes = store.classRemindMinutesBefore,
            homeworkHours1 = store.homeworkRemindHours1,
            homeworkHours2 = store.homeworkRemindHours2
        )
    )
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    fun saveSnutSession(cookies: String, currentUrl: String) {
        store.snutCookies = cookies
        if (currentUrl.contains("courseTableForStd")) {
            store.snutScheduleUrl = currentUrl
        }
        _uiState.value = _uiState.value.copy(
            snutLoggedIn = store.hasSnutSession(),
            statusMessage = "教务系统会话已保存，正在同步课表..."
        )
        syncSnutOnly()
    }

    fun saveChaoxingSession(cookies: String) {
        store.chaoxingCookies = cookies
        _uiState.value = _uiState.value.copy(
            chaoxingLoggedIn = store.hasChaoxingSession(),
            statusMessage = "学习通会话已保存，正在同步作业..."
        )
        syncChaoxingOnly()
    }

    fun syncAll() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSyncing = true, statusMessage = "正在同步教务课表与学习通作业...")
            val messages = mutableListOf<String>()

            if (store.hasSnutSession()) {
                when (val r = snutService.fetchSchedule()) {
                    is SnutSyncService.SyncResult.Success -> {
                        db.courseDao().replaceAll(r.courses)
                        messages.add("课表同步成功(${r.courses.size}节)")
                    }
                    is SnutSyncService.SyncResult.AuthExpired -> messages.add(r.reason)
                    is SnutSyncService.SyncResult.Error -> messages.add(r.message)
                }
            } else {
                messages.add("教务未登录")
            }

            if (store.hasChaoxingSession()) {
                when (val r = chaoxingService.fetchAssignments()) {
                    is ChaoxingSyncService.SyncResult.Success -> {
                        val merged = r.assignments.map { incoming ->
                            val old = db.assignmentDao().getById(incoming.id)
                            if (old != null) incoming.copy(notified24h = old.notified24h, notified2h = old.notified2h)
                            else incoming
                        }
                        db.assignmentDao().upsertAll(merged)
                        messages.add("学习通(${r.courseCount}门课/${merged.size}项作业考试)")
                    }
                    is ChaoxingSyncService.SyncResult.AuthExpired -> messages.add(r.reason)
                    is ChaoxingSyncService.SyncResult.Error -> messages.add(r.message)
                }
            } else {
                messages.add("学习通未登录")
            }

            ReminderScheduler.rescheduleAll(getApplication())
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                snutLoggedIn = store.hasSnutSession(),
                chaoxingLoggedIn = store.hasChaoxingSession(),
                statusMessage = messages.joinToString("；")
            )
        }
    }

    private fun syncSnutOnly() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSyncing = true)
            val msg = when (val r = snutService.fetchSchedule()) {
                is SnutSyncService.SyncResult.Success -> {
                    db.courseDao().replaceAll(r.courses)
                    ReminderScheduler.rescheduleAll(getApplication())
                    "课表同步成功，共 ${r.courses.size} 个课程时段"
                }
                is SnutSyncService.SyncResult.AuthExpired -> r.reason
                is SnutSyncService.SyncResult.Error -> r.message
            }
            _uiState.value = _uiState.value.copy(isSyncing = false, statusMessage = msg)
        }
    }

    private fun syncChaoxingOnly() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSyncing = true)
            val msg = when (val r = chaoxingService.fetchAssignments()) {
                is ChaoxingSyncService.SyncResult.Success -> {
                    db.assignmentDao().upsertAll(r.assignments)
                    ReminderScheduler.rescheduleAll(getApplication())
                    "已扫描 ${r.courseCount} 门课程，同步到 ${r.assignments.size} 项作业/考试"
                }
                is ChaoxingSyncService.SyncResult.AuthExpired -> r.reason
                is ChaoxingSyncService.SyncResult.Error -> r.message
            }
            _uiState.value = _uiState.value.copy(isSyncing = false, statusMessage = msg)
        }
    }

    fun toggleNotify24h(enabled: Boolean) {
        store.notifyHomework24h = enabled
        _uiState.value = _uiState.value.copy(notify24h = enabled)
        viewModelScope.launch { ReminderScheduler.rescheduleAll(getApplication()) }
    }

    fun toggleNotify2h(enabled: Boolean) {
        store.notifyHomework2h = enabled
        _uiState.value = _uiState.value.copy(notify2h = enabled)
        viewModelScope.launch { ReminderScheduler.rescheduleAll(getApplication()) }
    }

    fun setClassRemindMinutes(minutes: Int) {
        val safe = minutes.coerceIn(1, 180)
        store.classRemindMinutesBefore = safe
        _uiState.value = _uiState.value.copy(classRemindMinutes = safe)
        viewModelScope.launch { ReminderScheduler.rescheduleAll(getApplication()) }
    }

    fun setHomeworkHours1(hours: Int) {
        val safe = hours.coerceIn(1, 168)
        store.homeworkRemindHours1 = safe
        _uiState.value = _uiState.value.copy(homeworkHours1 = safe)
        viewModelScope.launch { ReminderScheduler.rescheduleAll(getApplication()) }
    }

    fun setHomeworkHours2(hours: Int) {
        val safe = hours.coerceIn(1, 72)
        store.homeworkRemindHours2 = safe
        _uiState.value = _uiState.value.copy(homeworkHours2 = safe)
        viewModelScope.launch { ReminderScheduler.rescheduleAll(getApplication()) }
    }

    fun saveCourse(course: CourseEntity) {
        viewModelScope.launch {
            db.courseDao().upsert(course)
            ReminderScheduler.rescheduleAll(getApplication())
            _uiState.value = _uiState.value.copy(statusMessage = "已保存本地调课：${course.name}")
        }
    }

    fun deleteCourse(courseId: Long) {
        viewModelScope.launch {
            db.courseDao().deleteById(courseId)
            ReminderScheduler.rescheduleAll(getApplication())
            _uiState.value = _uiState.value.copy(statusMessage = "已删除该课程安排")
        }
    }

    fun sendTestNotification() {
        NotificationHelper.showNotification(
            getApplication(),
            NotificationHelper.CHANNEL_HOMEWORK,
            7777,
            "陕理工课表作业助手 - 测试通知",
            "系统通知通道工作正常，课前与作业截止提醒将按设定准时推送。"
        )
    }

    fun clearSessions() {
        store.snutCookies = ""
        store.chaoxingCookies = ""
        _uiState.value = _uiState.value.copy(
            snutLoggedIn = false,
            chaoxingLoggedIn = false,
            statusMessage = "已清除本地登录会话"
        )
    }
}
