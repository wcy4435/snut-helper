package com.snut.assistant.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.snut.assistant.data.AppDatabase
import com.snut.assistant.data.AssignmentEntity
import com.snut.assistant.data.asLocalEdit
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.ExamEntity
import com.snut.assistant.data.GradeEntity
import com.snut.assistant.data.SessionStore
import com.snut.assistant.network.AppStatsService
import com.snut.assistant.network.AppUpdateInfo
import com.snut.assistant.network.AppUsageStats
import com.snut.assistant.network.ChaoxingSyncService
import com.snut.assistant.network.FloatingNotice
import com.snut.assistant.network.RemoteNotice
import com.snut.assistant.network.AcademicIssue
import com.snut.assistant.network.SnutSyncService
import com.snut.assistant.network.UpdateChecker
import com.snut.assistant.network.WeatherCache
import com.snut.assistant.network.WeatherTiming
import com.snut.assistant.network.WeatherInfo
import com.snut.assistant.network.WeatherService
import com.snut.assistant.notification.NotificationHelper
import com.snut.assistant.notification.PersistentNextClassNotifier
import com.snut.assistant.notification.ReminderScheduler
import com.snut.assistant.widget.TodayCourseWidgetProvider
import com.snut.assistant.worker.SyncWorker
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountUiState(
    val snutLoggedIn: Boolean = false,
    val chaoxingLoggedIn: Boolean = false,
    val savedSnutUsername: String = "",
    val savedChaoxingPhone: String = "",
    val isSyncing: Boolean = false,
    val isSyncingSnut: Boolean = false,
    val isSyncingChaoxing: Boolean = false,
    val snutSyncStatus: String? = null,
    val chaoxingSyncStatus: String? = null,
    val statusMessage: String? = null,
    val weather: WeatherInfo? = null,
    val updatingWeather: Boolean = false,
    val weatherUnavailable: Boolean = false,
    val calendarDay: java.time.LocalDate = java.time.LocalDate.now(),
    val availableUpdate: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val remoteNotice: RemoteNotice? = null,
    val activeNoticeDialog: RemoteNotice? = null,
    val activeNoticeList: List<RemoteNotice> = emptyList(),
    val activeFloatingNotice: FloatingNotice? = null,
    val cloudBannerText: String = "",
    val isCheckingNotice: Boolean = false,
    val notify24h: Boolean = true,
    val notify2h: Boolean = true,
    val classRemindMinutes: Int = 20,
    val homeworkHours1: Int = 24,
    val homeworkHours2: Int = 2,
    val snutSyncIntervalHours: Int = 48,
    val chaoxingSyncIntervalHours: Int = 4,
    val currentTeachingWeek: Int = 13,
    val studentName: String = "",
    val studentMajor: String = "",
    val studentEnrollDate: String = "",
    val studentExpectedGradDate: String = "",
    val isSummerSchedule: Boolean = false,
    val showWeekendCourses: Boolean = false,
    val pinnedHolidayKey: String = "",
    val scheduleBgImagePath: String = "",
    val scheduleCardAlpha: Float = 0.90f,
    val persistentNextClassNotice: Boolean = false,
    val themeMode: Int = 1,
    val appSkin: Int = 0,
    val navBarWidthDp: Int = 228,
    val navBarHeightDp: Int = 52,
    val navBarBottomOffsetDp: Int = 28,
    val snutMaxPerHour: Int = 2,
    val cxMaxPerHour: Int = 5,
    val snutSessionExpired: Boolean = false,
    val snutDirectMode: Boolean = false,
    val snutHasCasSession: Boolean = false,
    val snutHasSavedPassword: Boolean = false,
    val snutReauthPromptTrigger: Int = 0,
    val ignoredAssignmentIds: Set<String> = emptySet(),
    val hiddenAssignmentCourses: Set<String> = emptySet(),
    val customCourseFilterActive: Boolean = false,
    val usageStats: AppUsageStats? = null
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

    val exams: StateFlow<List<ExamEntity>> = db.examDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val grades: StateFlow<List<GradeEntity>> = db.gradeDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(
        AccountUiState(
            snutLoggedIn = store.hasSnutSession(),
            chaoxingLoggedIn = store.hasChaoxingSession(),
            savedSnutUsername = store.snutUsername,
            savedChaoxingPhone = store.chaoxingPhone,
            notify24h = store.notifyHomework24h,
            notify2h = store.notifyHomework2h,
            classRemindMinutes = store.classRemindMinutesBefore,
            homeworkHours1 = store.homeworkRemindHours1,
            homeworkHours2 = store.homeworkRemindHours2,
            snutSyncIntervalHours = store.snutSyncIntervalHours,
            chaoxingSyncIntervalHours = store.chaoxingSyncIntervalHours,
            currentTeachingWeek = store.currentTeachingWeek,
            studentName = store.studentName,
            studentMajor = store.studentMajor,
            studentEnrollDate = store.studentEnrollDate,
            studentExpectedGradDate = store.studentExpectedGradDate,
            isSummerSchedule = store.isSummerSchedule,
            showWeekendCourses = store.showWeekendCourses,
            pinnedHolidayKey = store.pinnedHolidayKey,
            scheduleBgImagePath = store.scheduleBgImagePath,
            scheduleCardAlpha = store.scheduleCardAlpha,
            persistentNextClassNotice = store.persistentNextClassNotice,
            themeMode = store.themeMode,
            appSkin = store.appSkin,
            navBarWidthDp = store.navBarWidthDp,
            navBarHeightDp = store.navBarHeightDp,
            navBarBottomOffsetDp = store.navBarBottomOffsetDp,
            snutMaxPerHour = store.snutMaxPerHour,
            cxMaxPerHour = store.cxMaxPerHour,
            snutSessionExpired = store.snutSessionExpired,
            cloudBannerText = store.cachedCloudBanner,
            snutDirectMode = store.snutDirectMode,
            snutHasCasSession = store.hasCasSession(),
            snutHasSavedPassword = store.hasCasCredentials(),
            ignoredAssignmentIds = store.ignoredAssignmentIds,
            hiddenAssignmentCourses = store.hiddenAssignmentCourses,
            customCourseFilterActive = store.customCourseFilterActive
        )
    )
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    init {
        refreshUsageStats()
        checkForUpdate(silent = true)
        checkRemoteNotice(forceShow = false)
        PersistentNextClassNotifier.syncFromDb(getApplication())
    }

    fun refreshUsageStats() {
        viewModelScope.launch {
            val stats = AppStatsService.pingAndFetchStats(store)
            if (stats != null) {
                _uiState.value = _uiState.value.copy(usageStats = stats)
            }
        }
    }

    fun updateScheduleSeason(isSummer: Boolean) {
        store.isSummerSchedule = isSummer
        _uiState.value = _uiState.value.copy(
            isSummerSchedule = isSummer,
            statusMessage = if (isSummer) "已切换为夏季作息（南校区）" else "已切换为冬季作息（北校区全年适用）"
        )
        viewModelScope.launch {
            ReminderScheduler.rescheduleAll(getApplication())
            TodayCourseWidgetProvider.updateAllWidgets(getApplication())
        }
    }

    fun updateShowWeekend(show: Boolean) {
        store.showWeekendCourses = show
        _uiState.value = _uiState.value.copy(showWeekendCourses = show)
    }

    fun updatePinnedHoliday(key: String) {
        store.pinnedHolidayKey = key
        _uiState.value = _uiState.value.copy(pinnedHolidayKey = key)
    }

    fun importSharedCourses(incoming: List<CourseEntity>, replaceAll: Boolean) {
        if (incoming.isEmpty()) return
        viewModelScope.launch {
            if (replaceAll) {
                db.courseDao().replaceAll(incoming)
            } else {
                for (c in incoming) {
                    db.courseDao().upsert(c)
                }
            }
            if (incoming.any { it.dayOfWeek >= 6 }) {
                store.showWeekendCourses = true
                _uiState.value = _uiState.value.copy(showWeekendCourses = true)
            }
            ReminderScheduler.rescheduleAll(getApplication())
            TodayCourseWidgetProvider.updateAllWidgets(getApplication())
            _uiState.value = _uiState.value.copy(
                currentTeachingWeek = store.currentTeachingWeek,
                statusMessage = if (replaceAll) "已导入 ${incoming.size} 门课程（当前第 ${store.currentTeachingWeek} 周）" else "已追加导入 ${incoming.size} 门课程"
            )
        }
    }

    fun checkRemoteNotice(forceShow: Boolean = false) {
        viewModelScope.launch {
            if (forceShow) {
                _uiState.value = _uiState.value.copy(isCheckingNotice = true)
                store.dismissedFloatingNoticeId = ""
                checkFloatingNotice()
            }
            val notices = UpdateChecker.fetchRemoteNotices()
            val primary = notices.firstOrNull()
            if (primary != null) {
                val combinedId = notices.joinToString("|") { it.id }
                val hasBlocking = notices.any { it.blocking }
                val shouldShow = forceShow || hasBlocking || combinedId != store.dismissedNoticeId
                _uiState.value = _uiState.value.copy(
                    isCheckingNotice = false,
                    remoteNotice = primary,
                    activeNoticeDialog = if (shouldShow) primary else _uiState.value.activeNoticeDialog,
                    activeNoticeList = if (shouldShow) notices else _uiState.value.activeNoticeList
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isCheckingNotice = false,
                    remoteNotice = null,
                    activeNoticeDialog = null,
                    activeNoticeList = emptyList(),
                    statusMessage = if (forceShow) "当前暂无新公告" else _uiState.value.statusMessage
                )
            }
        }
    }

    fun dismissNoticeDialog() {
        val list = _uiState.value.activeNoticeList
        val current = _uiState.value.activeNoticeDialog ?: return
        if (current.blocking || list.any { it.blocking }) return
        store.dismissedNoticeId = if (list.isNotEmpty()) list.joinToString("|") { it.id } else current.id
        _uiState.value = _uiState.value.copy(activeNoticeDialog = null, activeNoticeList = emptyList())
    }

    fun checkFloatingNotice() {
        viewModelScope.launch {
            val snap = UpdateChecker.fetchCloudConfig()
            val notice = snap.floatingNotice
            val visible = if (notice != null && notice.enabled && notice.id != store.dismissedFloatingNoticeId) {
                notice
            } else {
                null
            }
            if (snap.cloudBannerText != store.cachedCloudBanner) {
                store.cachedCloudBanner = snap.cloudBannerText
            }
            _uiState.value = _uiState.value.copy(
                activeFloatingNotice = visible,
                cloudBannerText = snap.cloudBannerText
            )
        }
    }

    fun dismissFloatingNotice(id: String) {
        if (id.isNotBlank()) {
            store.dismissedFloatingNoticeId = id
        }
        _uiState.value = _uiState.value.copy(activeFloatingNotice = null)
    }

    fun updateCustomCourseFilter(active: Boolean, hiddenCourses: Set<String>) {
        store.customCourseFilterActive = active
        store.hiddenAssignmentCourses = hiddenCourses
        _uiState.value = _uiState.value.copy(
            customCourseFilterActive = active,
            hiddenAssignmentCourses = hiddenCourses
        )
        TodayCourseWidgetProvider.updateAllWidgets(getApplication())
    }

    fun checkForUpdate(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.value = _uiState.value.copy(isCheckingUpdate = true, statusMessage = "正在检查最新版本...")
            }
            when (val res = UpdateChecker.checkForUpdate()) {
                is UpdateChecker.CheckResult.UpdateAvailable -> {
                    _uiState.value = _uiState.value.copy(
                        isCheckingUpdate = false,
                        availableUpdate = res.info,
                        statusMessage = if (silent) _uiState.value.statusMessage else "发现新版本 v${res.info.latestVersion}"
                    )
                }
                is UpdateChecker.CheckResult.UpToDate -> {
                    _uiState.value = _uiState.value.copy(
                        isCheckingUpdate = false,
                        statusMessage = if (silent) _uiState.value.statusMessage else "当前已是最新版本 v${res.currentVersion}"
                    )
                }
                is UpdateChecker.CheckResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isCheckingUpdate = false,
                        statusMessage = if (silent) _uiState.value.statusMessage else res.message
                    )
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.value = _uiState.value.copy(availableUpdate = null)
    }

    private val weatherCache = WeatherCache(application)
    private var weatherJob: kotlinx.coroutines.Job? = null
    private var cacheLoaded = false

    // Only run the timer while the activity is visible. Resume rechecks the clock immediately.
    suspend fun watchWeather() {
        while (true) {
            val day = java.time.LocalDate.now()
            if (day != _uiState.value.calendarDay) {
                _uiState.value = _uiState.value.copy(calendarDay = day, currentTeachingWeek = store.currentTeachingWeek)
            }
            refreshWeather()
            weatherJob?.join()
            val left = WeatherTiming.remaining(_uiState.value.weather?.fetchedAt ?: 0L, System.currentTimeMillis())
            kotlinx.coroutines.delay(if (left > 0) left else 120_000L)
        }
    }

    fun refreshWeather(force: Boolean = false) {
        if (weatherJob?.isActive == true) return
        weatherJob = viewModelScope.launch {
            if (!cacheLoaded) {
                val saved = weatherCache.read()
                cacheLoaded = true
                if (saved != null) _uiState.value = _uiState.value.copy(weather = saved)
            }
            val cached = _uiState.value.weather
            if (!force && cached != null && WeatherTiming.remaining(cached.fetchedAt, System.currentTimeMillis()) > 0) {
                return@launch
            }
            _uiState.value = _uiState.value.copy(updatingWeather = true)
            try {
                val fresh = WeatherService.fetchHantaiWeather()
                _uiState.value = _uiState.value.copy(weather = fresh ?: cached, weatherUnavailable = fresh == null)
                if (fresh != null) weatherCache.write(fresh)
            } finally {
                _uiState.value = _uiState.value.copy(updatingWeather = false)
            }
        }
    }

    fun refreshStudentProfile() {
        viewModelScope.launch {
            if (!store.hasSnutSession()) {
                if (store.snutDirectMode && store.hasSnutCredentials()) {
                    snutService.loginWithPassword(store.snutUsername, store.snutPassword)
                } else if (store.hasCasSession()) {
                    com.snut.assistant.network.SnutCasAuthService.silentSsoToEams(store)
                }
            }
            snutService.fetchStudentProfile()
            _uiState.value = _uiState.value.copy(
                studentName = store.studentName,
                studentMajor = store.studentMajor,
                studentEnrollDate = store.studentEnrollDate,
                studentExpectedGradDate = store.studentExpectedGradDate
            )
        }
    }

    fun onCasLoginSuccess() {
        store.snutSessionExpired = false
        _uiState.value = _uiState.value.copy(
            snutLoggedIn = store.hasSnutSession(),
            snutDirectMode = store.snutDirectMode,
            snutHasCasSession = store.hasCasSession(),
            snutHasSavedPassword = store.hasCasCredentials(),
            savedSnutUsername = store.snutUsername,
            snutSessionExpired = false
        )
        syncSnutOnly()
    }

    fun loginSnutWithPassword(studentId: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                isSyncingSnut = true,
                snutSyncStatus = "正在登录教务系统..."
            )
            when (val res = snutService.loginWithPassword(studentId, password)) {
                is SnutSyncService.LoginResult.Success -> {
                    store.snutSessionExpired = false
                    _uiState.value = _uiState.value.copy(
                        snutLoggedIn = true,
                        snutDirectMode = true,
                        snutHasCasSession = store.hasCasSession(),
                        snutHasSavedPassword = store.hasCasCredentials(),
                        snutSessionExpired = false,
                        savedSnutUsername = store.snutUsername,
                        snutSyncStatus = "登录成功，正在同步课表、考试与成绩..."
                    )
                    val msgs = mutableListOf<String>()
                    when (val r = snutService.fetchSchedule()) {
                        is SnutSyncService.SyncResult.Success -> {
                            db.courseDao().mergeRemote(r.courses)
                            msgs.add("课表 ${r.courses.size} 节")
                        }
                        is SnutSyncService.SyncResult.AuthExpired -> msgs.add(r.reason)
                        is SnutSyncService.SyncResult.Error -> msgs.add(r.message)
                    }
                    val ex = snutService.fetchAcademic(false).exams
                    if (ex.isNotEmpty()) {
                        db.examDao().replaceAll(ex)
                        msgs.add("考试 ${ex.size} 门")
                    }
                    val gr = snutService.fetchAcademic(true).grades
                    if (gr.isNotEmpty()) {
                        db.gradeDao().replaceAll(gr)
                        msgs.add("成绩 ${gr.size} 门")
                    }
                    ReminderScheduler.rescheduleAll(getApplication())
                    TodayCourseWidgetProvider.updateAllWidgets(getApplication())
                    _uiState.value = _uiState.value.copy(
                        isSyncing = _uiState.value.isSyncingChaoxing,
                        isSyncingSnut = false,
                        currentTeachingWeek = store.currentTeachingWeek,
                        snutSyncStatus = if (msgs.isNotEmpty()) msgs.joinToString(" · ") else "已连接教务"
                    )
                }
                is SnutSyncService.LoginResult.CaptchaRequired -> {
                    _uiState.value = _uiState.value.copy(
                        isSyncing = _uiState.value.isSyncingChaoxing,
                        isSyncingSnut = false,
                        snutSyncStatus = res.message
                    )
                }
                is SnutSyncService.LoginResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isSyncing = _uiState.value.isSyncingChaoxing,
                        isSyncingSnut = false,
                        savedSnutUsername = store.snutUsername,
                        snutSyncStatus = res.message
                    )
                }
            }
        }
    }

    fun loginChaoxingWithPassword(phone: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                isSyncingChaoxing = true,
                chaoxingSyncStatus = "正在登录超星学习通..."
            )
            when (val res = chaoxingService.loginWithPassword(phone, password)) {
                is ChaoxingSyncService.LoginResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        chaoxingLoggedIn = true,
                        savedChaoxingPhone = store.chaoxingPhone,
                        chaoxingSyncStatus = "登录成功，正在并发拉取课程作业..."
                    )
                    val msg = when (val r = chaoxingService.fetchAssignments()) {
                        is ChaoxingSyncService.SyncResult.Success -> {
                            val merged = r.assignments.map { incoming ->
                                val old = db.assignmentDao().getById(incoming.id)
                                if (old != null) incoming.copy(notified24h = old.notified24h, notified2h = old.notified2h)
                                else incoming
                            }
                            db.assignmentDao().upsertAll(merged)
                            ReminderScheduler.rescheduleAll(getApplication())
                            TodayCourseWidgetProvider.updateAllWidgets(getApplication())
                            "${r.courseCount} 门课 · ${merged.size} 项作业考试"
                        }
                        is ChaoxingSyncService.SyncResult.AuthExpired -> r.reason
                        is ChaoxingSyncService.SyncResult.Error -> r.message
                    }
                    _uiState.value = _uiState.value.copy(
                        isSyncing = _uiState.value.isSyncingSnut,
                        isSyncingChaoxing = false,
                        chaoxingSyncStatus = msg
                    )
                }
                is ChaoxingSyncService.LoginResult.CaptchaRequired -> {
                    _uiState.value = _uiState.value.copy(
                        isSyncing = _uiState.value.isSyncingSnut,
                        isSyncingChaoxing = false,
                        chaoxingSyncStatus = res.message
                    )
                }
                is ChaoxingSyncService.LoginResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isSyncing = _uiState.value.isSyncingSnut,
                        isSyncingChaoxing = false,
                        chaoxingSyncStatus = res.message
                    )
                }
            }
        }
    }

    fun saveSnutSession(cookies: String, currentUrl: String, capturedHtml: String = "") {
        store.snutCookies = cookies
        store.snutDirectMode = false
        com.snut.assistant.network.SnutCasAuthService.captureCookiesFromWebView(store)
        if (currentUrl.contains("courseTableForStd")) {
            store.snutScheduleUrl = currentUrl
        }
        _uiState.value = _uiState.value.copy(
            snutLoggedIn = store.hasSnutSession(),
            snutDirectMode = false,
            snutHasCasSession = store.hasCasSession(),
            snutHasSavedPassword = store.hasCasCredentials(),
            snutSessionExpired = false,
            statusMessage = "统一身份认证会话已保存，正在自动同步课表、考试与成绩..."
        )
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSyncing = true)
            val msgs = mutableListOf<String>()
            var gotCourses = false
            var gotExams = false
            var gotGrades = false

            if (capturedHtml.isNotBlank()) {
                val captured = snutService.parseCapturedPage(capturedHtml)
                if (captured.courses.isNotEmpty()) {
                    db.courseDao().mergeRemote(captured.courses)
                    ReminderScheduler.rescheduleAll(getApplication())
                    msgs.add("课表(${captured.courses.size}节)")
                    gotCourses = true
                }
                if (captured.exams.isNotEmpty()) {
                    db.examDao().replaceAll(captured.exams)
                    msgs.add("考试(${captured.exams.size}门)")
                    gotExams = true
                }
                if (captured.grades.isNotEmpty()) {
                    db.gradeDao().replaceAll(captured.grades)
                    msgs.add("成绩(${captured.grades.size}门)")
                    gotGrades = true
                }
            }

            if (!gotCourses) {
                when (val r = snutService.fetchSchedule()) {
                    is SnutSyncService.SyncResult.Success -> {
                        db.courseDao().mergeRemote(r.courses)
                        ReminderScheduler.rescheduleAll(getApplication())
                        msgs.add("课表(${r.courses.size}节)")
                    }
                    is SnutSyncService.SyncResult.AuthExpired -> msgs.add(r.reason)
                    is SnutSyncService.SyncResult.Error -> msgs.add(r.message)
                }
            }

            if (!gotExams || !gotGrades) {
                val ex = if (gotExams) emptyList() else snutService.fetchAcademic(false).exams
                if (!gotExams && ex.isNotEmpty()) {
                    db.examDao().replaceAll(ex)
                    msgs.add("考试(${ex.size}门)")
                }
                val gr = if (gotGrades) emptyList() else snutService.fetchAcademic(true).grades
                if (!gotGrades && gr.isNotEmpty()) {
                    db.gradeDao().replaceAll(gr)
                    msgs.add("成绩(${gr.size}门)")
                }
            }

            store.snutSessionExpired = false
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                snutSessionExpired = false,
                currentTeachingWeek = store.currentTeachingWeek,
                statusMessage = if (msgs.isNotEmpty()) "同步完成：${msgs.joinToString("、")}" else "会话已保存"
            )
        }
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
        if (_uiState.value.isSyncing) return
        val canSnut = store.hasSnutSession() || store.hasSnutCredentials()
        val canCx = store.hasChaoxingSession() || store.hasChaoxingCredentials()
        val snutLimit = if (canSnut) store.checkSnutRateLimit() else null
        val cxLimit = if (canCx) store.checkChaoxingRateLimit() else null
        val runSnut = canSnut && snutLimit == null
        val runCx = canCx && cxLimit == null
        if (!runSnut && !runCx) {
            val reason = snutLimit ?: cxLimit ?: "请先登录教务或学习通"
            _uiState.value = _uiState.value.copy(statusMessage = reason)
            return
        }
        if (runSnut) store.recordSnutSyncAttempt()
        if (runCx) store.recordChaoxingSyncAttempt()
        refreshWeather()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                isSyncingSnut = runSnut,
                isSyncingChaoxing = runCx,
                snutSyncStatus = when {
                    runSnut -> "同步中..."
                    snutLimit != null -> snutLimit
                    else -> "未登录"
                },
                chaoxingSyncStatus = when {
                    runCx -> "拉取中..."
                    cxLimit != null -> cxLimit
                    else -> "未登录"
                },
                statusMessage = snutLimit ?: cxLimit
            )

            // Run SNUT sync and Chaoxing sync IN PARALLEL so each updates immediately when done!
            coroutineScope {
                val snutJob = async {
                    if (runSnut) {
                        val msgs = mutableListOf<String>()
                        var snutExpired = false
                        when (val r = snutService.fetchSchedule()) {
                            is SnutSyncService.SyncResult.Success -> {
                                store.snutSessionExpired = false
                                db.courseDao().mergeRemote(r.courses)
                                msgs.add("课表 ${r.courses.size} 节")
                            }
                            is SnutSyncService.SyncResult.AuthExpired -> {
                                snutExpired = true
                                store.snutSessionExpired = true
                                msgs.add(r.reason)
                            }
                            is SnutSyncService.SyncResult.Error -> msgs.add(r.message)
                        }
                        val ex = snutService.fetchAcademic(false).exams
                        if (ex.isNotEmpty()) {
                            db.examDao().replaceAll(ex)
                            msgs.add("考试 ${ex.size} 门")
                        }
                        val gr = snutService.fetchAcademic(true).grades
                        if (gr.isNotEmpty()) {
                            val oldGrades = db.gradeDao().getAll()
                            db.gradeDao().replaceAll(gr)
                            NotificationHelper.notifyNewGradesIfAny(getApplication(), oldGrades, gr)
                            msgs.add("成绩 ${gr.size} 门")
                        }
                        TodayCourseWidgetProvider.updateAllWidgets(getApplication())
                        _uiState.value = _uiState.value.copy(
                            isSyncingSnut = false,
                            snutLoggedIn = store.hasSnutSession(),
                            snutDirectMode = store.snutDirectMode,
                            snutHasCasSession = store.hasCasSession(),
                            snutHasSavedPassword = store.hasCasCredentials(),
                            snutSessionExpired = snutExpired,
                            snutReauthPromptTrigger = if (snutExpired) _uiState.value.snutReauthPromptTrigger + 1 else _uiState.value.snutReauthPromptTrigger,
                            currentTeachingWeek = store.currentTeachingWeek,
                            snutSyncStatus = msgs.joinToString(" · ")
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isSyncingSnut = false,
                            snutSyncStatus = snutLimit ?: "未登录"
                        )
                    }
                }

                val cxJob = async {
                    if (runCx) {
                        val cxMsg = when (val r = chaoxingService.fetchAssignments()) {
                            is ChaoxingSyncService.SyncResult.Success -> {
                                val merged = r.assignments.map { incoming ->
                                    val old = db.assignmentDao().getById(incoming.id)
                                    if (old != null) incoming.copy(notified24h = old.notified24h, notified2h = old.notified2h)
                                    else incoming
                                }
                                db.assignmentDao().upsertAll(merged)
                                "${r.courseCount} 门课 · ${merged.size} 项作业考试"
                            }
                            is ChaoxingSyncService.SyncResult.AuthExpired -> r.reason
                            is ChaoxingSyncService.SyncResult.Error -> r.message
                        }
                        _uiState.value = _uiState.value.copy(
                            isSyncingChaoxing = false,
                            chaoxingLoggedIn = store.hasChaoxingSession(),
                            chaoxingSyncStatus = cxMsg
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isSyncingChaoxing = false,
                            chaoxingSyncStatus = cxLimit ?: "未登录"
                        )
                    }
                }

                snutJob.await()
                cxJob.await()
            }

            ReminderScheduler.rescheduleAll(getApplication())
            TodayCourseWidgetProvider.updateAllWidgets(getApplication())
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                snutLoggedIn = store.hasSnutSession(),
                chaoxingLoggedIn = store.hasChaoxingSession()
            )
        }
    }

    fun syncSnutOnly() {
        if (_uiState.value.isSyncingSnut) return
        viewModelScope.launch {
            if (!store.hasSnutSession() && !store.hasSnutCredentials()) {
                _uiState.value = _uiState.value.copy(snutSyncStatus = "尚未登录教务系统")
                return@launch
            }
            val limitMsg = store.checkSnutRateLimit()
            if (limitMsg != null) {
                _uiState.value = _uiState.value.copy(
                    snutSyncStatus = limitMsg,
                    statusMessage = limitMsg
                )
                return@launch
            }
            store.recordSnutSyncAttempt()
            refreshWeather()
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                isSyncingSnut = true,
                snutSyncStatus = "正在同步教务课表、考试与成绩..."
            )
            val msgs = mutableListOf<String>()
            var snutExpired = false
            when (val r = snutService.fetchSchedule()) {
                is SnutSyncService.SyncResult.Success -> {
                    store.snutSessionExpired = false
                    db.courseDao().mergeRemote(r.courses)
                    msgs.add("课表 ${r.courses.size} 节")
                }
                is SnutSyncService.SyncResult.AuthExpired -> {
                    snutExpired = true
                    store.snutSessionExpired = true
                    msgs.add(r.reason)
                }
                is SnutSyncService.SyncResult.Error -> msgs.add(r.message)
            }
            val ex = snutService.fetchAcademic(false).exams
            if (ex.isNotEmpty()) {
                db.examDao().replaceAll(ex)
                msgs.add("考试 ${ex.size} 门")
            }
            val gr = snutService.fetchAcademic(true).grades
            if (gr.isNotEmpty()) {
                val oldGrades = db.gradeDao().getAll()
                db.gradeDao().replaceAll(gr)
                NotificationHelper.notifyNewGradesIfAny(getApplication(), oldGrades, gr)
                msgs.add("成绩 ${gr.size} 门")
            }
            snutService.fetchStudentProfile()
            ReminderScheduler.rescheduleAll(getApplication())
            TodayCourseWidgetProvider.updateAllWidgets(getApplication())
            _uiState.value = _uiState.value.copy(
                isSyncing = _uiState.value.isSyncingChaoxing,
                isSyncingSnut = false,
                snutLoggedIn = store.hasSnutSession(),
                snutDirectMode = store.snutDirectMode,
                snutHasCasSession = store.hasCasSession(),
                snutHasSavedPassword = store.hasCasCredentials(),
                snutSessionExpired = snutExpired,
                snutReauthPromptTrigger = if (snutExpired) _uiState.value.snutReauthPromptTrigger + 1 else _uiState.value.snutReauthPromptTrigger,
                currentTeachingWeek = store.currentTeachingWeek,
                studentName = store.studentName,
                studentMajor = store.studentMajor,
                studentEnrollDate = store.studentEnrollDate,
                studentExpectedGradDate = store.studentExpectedGradDate,
                snutSyncStatus = if (msgs.isNotEmpty()) msgs.joinToString(" · ") else "教务同步完成"
            )
        }
    }

    /**
     * Fast schedule-only sync for the Schedule tab: ONLY refreshes courses + teaching week + weather,
     * skipping exams, grades, and student profile for faster response.
     */
    fun syncScheduleOnly() {
        if (_uiState.value.isSyncingSnut) return
        viewModelScope.launch {
            if (!store.hasSnutSession() && !store.hasSnutCredentials()) {
                _uiState.value = _uiState.value.copy(snutSyncStatus = "尚未登录教务系统")
                return@launch
            }
            val limitMsg = store.checkSnutRateLimit()
            if (limitMsg != null) {
                _uiState.value = _uiState.value.copy(
                    snutSyncStatus = limitMsg,
                    statusMessage = limitMsg
                )
                return@launch
            }
            store.recordSnutSyncAttempt()
            refreshWeather()
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                isSyncingSnut = true,
                snutSyncStatus = "正在快速刷新课表..."
            )
            var snutExpired = false
            val summary = when (val r = snutService.fetchSchedule()) {
                is SnutSyncService.SyncResult.Success -> {
                    store.snutSessionExpired = false
                    db.courseDao().mergeRemote(r.courses)
                    ReminderScheduler.rescheduleAll(getApplication())
                    TodayCourseWidgetProvider.updateAllWidgets(getApplication())
                    "课表已更新 · 共 ${r.courses.size} 节"
                }
                is SnutSyncService.SyncResult.AuthExpired -> {
                    snutExpired = true
                    store.snutSessionExpired = true
                    r.reason
                }
                is SnutSyncService.SyncResult.Error -> r.message
            }
            _uiState.value = _uiState.value.copy(
                isSyncing = _uiState.value.isSyncingChaoxing,
                isSyncingSnut = false,
                snutLoggedIn = store.hasSnutSession(),
                snutDirectMode = store.snutDirectMode,
                snutHasCasSession = store.hasCasSession(),
                snutHasSavedPassword = store.hasCasCredentials(),
                snutSessionExpired = snutExpired,
                snutReauthPromptTrigger = if (snutExpired) _uiState.value.snutReauthPromptTrigger + 1 else _uiState.value.snutReauthPromptTrigger,
                currentTeachingWeek = store.currentTeachingWeek,
                snutSyncStatus = summary,
                statusMessage = summary
            )
        }
    }

    fun refreshExamReminders() {
        viewModelScope.launch {
            ReminderScheduler.refreshExams(getApplication())
            PersistentNextClassNotifier.syncFromDb(getApplication())
        }
    }

    fun syncAcademicOnly(gradesOnly: Boolean) {
        if (_uiState.value.isSyncingSnut) return
        viewModelScope.launch {
            if (!store.hasSnutSession() && !store.hasSnutCredentials()) {
                _uiState.value = _uiState.value.copy(snutSyncStatus = "尚未登录教务系统")
                return@launch
            }
            val limitMsg = store.checkSnutRateLimit()
            if (limitMsg != null) {
                _uiState.value = _uiState.value.copy(
                    snutSyncStatus = limitMsg,
                    statusMessage = limitMsg
                )
                return@launch
            }
            store.recordSnutSyncAttempt()
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                isSyncingSnut = true,
                snutSyncStatus = if (gradesOnly) "正在获取成绩…" else "正在获取考试安排…"
            )
            var result = snutService.fetchAcademic(gradesOnly)
            if (result.issue == AcademicIssue.EXPIRED && store.snutDirectMode && store.hasSnutCredentials()) {
                if (snutService.loginWithPassword(store.snutUsername, store.snutPassword) is SnutSyncService.LoginResult.Success) {
                    result = snutService.fetchAcademic(gradesOnly)
                }
            }
            val (ex, gr) = result
            if (result.issue == AcademicIssue.EXPIRED) store.snutSessionExpired = true
            if (result.issue == null) store.snutSessionExpired = false
            val snutExpired = store.snutSessionExpired
            val msgs = mutableListOf<String>()
            if (ex.isNotEmpty()) {
                store.snutSessionExpired = false
                db.examDao().replaceAll(ex)
                msgs.add("考试 ${ex.size} 门")
            }
            if (gr.isNotEmpty()) {
                store.snutSessionExpired = false
                val oldGrades = db.gradeDao().getAll()
                db.gradeDao().replaceAll(gr)
                NotificationHelper.notifyNewGradesIfAny(getApplication(), oldGrades, gr)
                msgs.add("成绩 ${gr.size} 门")
            }
            if (ex.isNotEmpty()) {
                ReminderScheduler.refreshExams(getApplication())
                PersistentNextClassNotifier.syncFromDb(getApplication())
            }
            val summary = when {
                msgs.isNotEmpty() -> msgs.joinToString(" · ")
                else -> result.issue?.message ?: if (gradesOnly) "暂无成绩，保留上次记录" else "暂无考试安排，保留上次记录"
            }
            _uiState.value = _uiState.value.copy(
                isSyncing = _uiState.value.isSyncingChaoxing,
                isSyncingSnut = false,
                snutLoggedIn = store.hasSnutSession(),
                snutDirectMode = store.snutDirectMode,
                snutHasCasSession = store.hasCasSession(),
                snutHasSavedPassword = store.hasCasCredentials(),
                snutSessionExpired = snutExpired,
                snutReauthPromptTrigger = if (result.issue == AcademicIssue.EXPIRED) _uiState.value.snutReauthPromptTrigger + 1 else _uiState.value.snutReauthPromptTrigger,
                snutSyncStatus = summary,
                statusMessage = summary
            )
        }
    }

    fun syncChaoxingOnly() {
        if (_uiState.value.isSyncingChaoxing) return
        viewModelScope.launch {
            if (!store.hasChaoxingSession() && !store.hasChaoxingCredentials()) {
                _uiState.value = _uiState.value.copy(chaoxingSyncStatus = "尚未登录学习通")
                return@launch
            }
            val limitMsg = store.checkChaoxingRateLimit()
            if (limitMsg != null) {
                _uiState.value = _uiState.value.copy(
                    chaoxingSyncStatus = limitMsg,
                    statusMessage = limitMsg
                )
                return@launch
            }
            store.recordChaoxingSyncAttempt()
            _uiState.value = _uiState.value.copy(
                isSyncing = true,
                isSyncingChaoxing = true,
                chaoxingSyncStatus = "正在并发拉取学习通作业..."
            )
            val msg = when (val r = chaoxingService.fetchAssignments()) {
                is ChaoxingSyncService.SyncResult.Success -> {
                    val merged = r.assignments.map { incoming ->
                        val old = db.assignmentDao().getById(incoming.id)
                        if (old != null) incoming.copy(notified24h = old.notified24h, notified2h = old.notified2h)
                        else incoming
                    }
                    db.assignmentDao().upsertAll(merged)
                    ReminderScheduler.rescheduleAll(getApplication())
                    TodayCourseWidgetProvider.updateAllWidgets(getApplication())
                    "${r.courseCount} 门课 · ${merged.size} 项作业考试"
                }
                is ChaoxingSyncService.SyncResult.AuthExpired -> r.reason
                is ChaoxingSyncService.SyncResult.Error -> r.message
            }
            _uiState.value = _uiState.value.copy(
                isSyncing = _uiState.value.isSyncingSnut,
                isSyncingChaoxing = false,
                chaoxingLoggedIn = store.hasChaoxingSession(),
                chaoxingSyncStatus = msg
            )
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

    fun setSnutSyncIntervalHours(hours: Int) {
        val safe = hours.coerceIn(0, 24 * 30)
        store.snutSyncIntervalHours = safe
        _uiState.value = _uiState.value.copy(
            snutSyncIntervalHours = safe,
            statusMessage = if (safe == 0) "已关闭教务自动同步（仅手动刷新）" else "教务后台同步已设为每 ${formatSyncIntervalLabel(safe)} 一次"
        )
        SyncWorker.enqueuePeriodic(getApplication(), replaceExisting = true)
    }

    fun setChaoxingSyncIntervalHours(hours: Int) {
        val safe = hours.coerceIn(0, 24 * 7)
        store.chaoxingSyncIntervalHours = safe
        _uiState.value = _uiState.value.copy(
            chaoxingSyncIntervalHours = safe,
            statusMessage = if (safe == 0) "已关闭学习通自动同步（仅手动刷新）" else "学习通后台同步已设为每 ${formatSyncIntervalLabel(safe)} 一次"
        )
        SyncWorker.enqueuePeriodic(getApplication(), replaceExisting = true)
    }

    private fun formatSyncIntervalLabel(hours: Int): String =
        if (hours >= 24 && hours % 24 == 0) "${hours / 24} 天" else "$hours 小时"

    fun setCurrentTeachingWeek(week: Int) {
        val safe = week.coerceIn(1, 25)
        store.currentTeachingWeek = safe
        _uiState.value = _uiState.value.copy(
            currentTeachingWeek = safe,
            statusMessage = "已将第 $safe 周设为当前教学周"
        )
        viewModelScope.launch {
            ReminderScheduler.rescheduleAll(getApplication())
            TodayCourseWidgetProvider.updateAllWidgets(getApplication())
        }
    }

    fun moveCourse(
        course: CourseEntity,
        newDay: Int,
        newStartSection: Int,
        onlyThisWeek: Boolean,
        targetWeek: Int
    ) {
        viewModelScope.launch {
            val span = (course.endSection - course.startSection).coerceAtLeast(0)
            val safeStart = newStartSection.coerceIn(1, (12 - span).coerceAtLeast(1))
            val safeEnd = (safeStart + span).coerceAtMost(12)
            val safeDay = newDay.coerceIn(1, 7)

            if (onlyThisWeek) {
                val remainingWeeks = com.snut.assistant.data.WeekUtils.removeWeek(course.weeksText, targetWeek)
                if (remainingWeeks.isBlank()) {
                    db.courseDao().upsert(
                        course.asLocalEdit().copy(
                            dayOfWeek = safeDay,
                            startSection = safeStart,
                            endSection = safeEnd,
                            weeksText = "第${targetWeek}周"
                        )
                    )
                } else {
                    db.courseDao().upsert(course.asLocalEdit().copy(weeksText = remainingWeeks))
                    db.courseDao().upsert(
                        course.asLocalEdit().copy(
                            id = 0L,
                            dayOfWeek = safeDay,
                            startSection = safeStart,
                            endSection = safeEnd,
                            weeksText = "第${targetWeek}周"
                        )
                    )
                }
            } else {
                db.courseDao().upsert(
                    course.asLocalEdit().copy(
                        dayOfWeek = safeDay,
                        startSection = safeStart,
                        endSection = safeEnd
                    )
                )
            }

            ReminderScheduler.rescheduleAll(getApplication())
            TodayCourseWidgetProvider.updateAllWidgets(getApplication())
            val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
            val scopeLabel = if (onlyThisWeek) "仅第${targetWeek}周" else "全部周次"
            _uiState.value = _uiState.value.copy(
                statusMessage = "已调课（$scopeLabel）：${course.name} → ${dayNames[safeDay - 1]} 第$safeStart-${safeEnd}节"
            )
        }
    }

    fun dismissStatusBanners() {
        _uiState.value = _uiState.value.copy(
            snutSyncStatus = null,
            chaoxingSyncStatus = null,
            statusMessage = null
        )
    }

    fun saveCourse(course: CourseEntity) {
        viewModelScope.launch {
            db.courseDao().upsert(course.asLocalEdit())
            ReminderScheduler.rescheduleAll(getApplication())
            TodayCourseWidgetProvider.updateAllWidgets(getApplication())
            _uiState.value = _uiState.value.copy(statusMessage = "已保存本地调课：${course.name}")
        }
    }

    fun deleteCourse(courseId: Long) {
        viewModelScope.launch {
            db.courseDao().deleteById(courseId)
            ReminderScheduler.rescheduleAll(getApplication())
            TodayCourseWidgetProvider.updateAllWidgets(getApplication())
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

    fun saveCustomScheduleBg(uri: android.net.Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val app = getApplication<Application>()
                val outFile = java.io.File(app.filesDir, "custom_schedule_bg_${System.currentTimeMillis()}.jpg")
                // Remove old background files
                app.filesDir.listFiles { f -> f.name.startsWith("custom_schedule_bg_") }?.forEach { it.delete() }
                app.contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                } ?: error("无法读取所选图片")
                store.scheduleBgImagePath = outFile.absolutePath
                _uiState.value = _uiState.value.copy(
                    scheduleBgImagePath = outFile.absolutePath,
                    statusMessage = "已更新自定义课表背景图"
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(statusMessage = "设置背景图失败：${it.message}")
            }
        }
    }

    fun clearCustomScheduleBg() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val app = getApplication<Application>()
            app.filesDir.listFiles { f -> f.name.startsWith("custom_schedule_bg_") }?.forEach { it.delete() }
            store.scheduleBgImagePath = ""
            _uiState.value = _uiState.value.copy(
                scheduleBgImagePath = "",
                statusMessage = "已恢复默认素雅背景"
            )
        }
    }

    fun updateScheduleCardAlpha(alpha: Float) {
        val safe = alpha.coerceIn(0.35f, 1.0f)
        store.scheduleCardAlpha = safe
        _uiState.value = _uiState.value.copy(scheduleCardAlpha = safe)
    }

    fun updateSnutMaxPerHour(limit: Int) {
        val safe = limit.coerceIn(1, 10)
        store.snutMaxPerHour = safe
        _uiState.value = _uiState.value.copy(snutMaxPerHour = safe)
    }

    fun updateCxMaxPerHour(limit: Int) {
        val safe = limit.coerceIn(1, 15)
        store.cxMaxPerHour = safe
        _uiState.value = _uiState.value.copy(cxMaxPerHour = safe)
    }

    fun resetRateLimits() {
        store.snutMaxPerHour = 2
        store.cxMaxPerHour = 5
        _uiState.value = _uiState.value.copy(
            snutMaxPerHour = 2,
            cxMaxPerHour = 5,
            statusMessage = "已恢复默认安全限流（教务 2 次/h · 学习通 5 次/h）"
        )
    }

    fun toggleIgnoreAssignment(id: String) {
        val cur = store.ignoredAssignmentIds.toMutableSet()
        val nowIgnored = if (cur.contains(id)) {
            cur.remove(id)
            false
        } else {
            cur.add(id)
            true
        }
        store.ignoredAssignmentIds = cur
        _uiState.value = _uiState.value.copy(
            ignoredAssignmentIds = cur.toSet(),
            statusMessage = if (nowIgnored) "已本地忽略该作业（课表红点与小部件已同步隐藏，可随时恢复）" else "已恢复该作业提醒"
        )
        viewModelScope.launch {
            if (nowIgnored) {
                ReminderScheduler.cancelHomeworkAlarms(getApplication(), id)
            } else {
                ReminderScheduler.rescheduleAll(getApplication())
            }
            TodayCourseWidgetProvider.updateAllWidgets(getApplication())
        }
    }

    fun updatePersistentNextClassNotice(enabled: Boolean) {
        store.persistentNextClassNotice = enabled
        _uiState.value = _uiState.value.copy(persistentNextClassNotice = enabled)
        PersistentNextClassNotifier.syncFromDb(getApplication())
    }

    fun updateThemeMode(mode: Int) {
        val safe = mode.coerceIn(0, 2)
        store.themeMode = safe
        _uiState.value = _uiState.value.copy(themeMode = safe)
    }

    fun updateAppSkin(skin: Int) {
        val safe = skin.coerceIn(0, 5)
        store.appSkin = safe
        _uiState.value = _uiState.value.copy(appSkin = safe)
    }

    fun updateNavBarWidthDp(dp: Int) {
        val safe = dp.coerceIn(180, 280)
        store.navBarWidthDp = safe
        _uiState.value = _uiState.value.copy(navBarWidthDp = safe)
    }

    fun updateNavBarHeightDp(dp: Int) {
        val safe = dp.coerceIn(44, 64)
        store.navBarHeightDp = safe
        _uiState.value = _uiState.value.copy(navBarHeightDp = safe)
    }

    fun updateNavBarBottomOffsetDp(dp: Int) {
        val safe = dp.coerceIn(8, 56)
        store.navBarBottomOffsetDp = safe
        _uiState.value = _uiState.value.copy(navBarBottomOffsetDp = safe)
    }

    fun resetNavBarLayout() {
        store.navBarWidthDp = 228
        store.navBarHeightDp = 52
        store.navBarBottomOffsetDp = 28
        _uiState.value = _uiState.value.copy(
            navBarWidthDp = 228,
            navBarHeightDp = 52,
            navBarBottomOffsetDp = 28
        )
    }

    fun clearSessions() {
        store.snutCookies = ""
        store.casCookies = ""
        store.snutDirectMode = false
        store.snutSessionExpired = false
        store.chaoxingCookies = ""
        store.snutUsername = ""
        store.snutPassword = ""
        store.casPassword = ""
        store.chaoxingPhone = ""
        store.chaoxingPassword = ""
        runCatching { android.webkit.CookieManager.getInstance().removeAllCookies(null) }
        _uiState.value = _uiState.value.copy(
            snutLoggedIn = false,
            snutDirectMode = false,
            snutHasCasSession = false,
            snutHasSavedPassword = false,
            snutSessionExpired = false,
            chaoxingLoggedIn = false,
            savedSnutUsername = "",
            savedChaoxingPhone = "",
            statusMessage = "已清除本地账号密码与登录会话"
        )
    }
}
