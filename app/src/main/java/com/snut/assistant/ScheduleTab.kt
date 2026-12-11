package com.snut.assistant

import android.Manifest
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.NotificationManagerCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.snut.assistant.data.CalendarExportHelper
import com.snut.assistant.data.HolidayUtils
import com.snut.assistant.data.SessionStore
import com.snut.assistant.data.SnutScheduleClock
import com.snut.assistant.ui.GpaSimulatorDialog
import com.snut.assistant.ui.HolidayCountdownRing
import com.snut.assistant.ui.HolidayPickerDialog
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import com.snut.assistant.ui.LazyListVerticalScrollbar
import com.snut.assistant.ui.LiquidGlassCanvasBackground
import com.snut.assistant.ui.LiquidGlassCard
import com.snut.assistant.ui.LocalSnutColors
import com.snut.assistant.ui.OnboardingGuideDialog
import com.snut.assistant.ui.PermissionGuideDialog
import com.snut.assistant.ui.RefractiveLiquidBottomBar
import com.snut.assistant.ui.ScheduleAppearanceDialog
import com.snut.assistant.ui.ScheduleShareAndCalendarDialog
import com.snut.assistant.ui.VerticalScrollStateBar
import com.snut.assistant.ui.WidgetPinDialog
import com.snut.assistant.ui.copyApkDownloadLink
import com.snut.assistant.network.AppStatsService
import com.snut.assistant.network.AppUsageStats
import com.snut.assistant.network.CampusDevice
import com.snut.assistant.network.CampusNetInfo
import com.snut.assistant.network.CampusNetService
import com.snut.assistant.network.CampusNetState
import com.snut.assistant.network.ElectricMeterBalance
import com.snut.assistant.network.ElectricMeterService
import com.snut.assistant.network.FreeRoomItem
import com.snut.assistant.network.FreeRoomQueryParams
import com.snut.assistant.network.FreeRoomService
import com.snut.assistant.network.RemoteNotice
import com.snut.assistant.network.UpdateChecker
import com.snut.assistant.network.WeatherInfo
import com.snut.assistant.widget.TodayCourseWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.style.TextAlign
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.snut.assistant.data.AssignmentEntity
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.ExamEntity
import com.snut.assistant.data.GradeEntity
import com.snut.assistant.data.WeekUtils
import com.snut.assistant.ui.LoginTarget
import com.snut.assistant.ui.MainViewModel
import com.snut.assistant.ui.WebLoginScreen
import java.util.Calendar


private data class PendingDragMove(
    val course: CourseEntity,
    val targetDay: Int,
    val targetStartSection: Int
)

@Composable
internal fun ScheduleTab(
    courses: List<CourseEntity>,
    assignments: List<AssignmentEntity>,
    exams: List<ExamEntity>,
    currentTeachingWeek: Int,
    isSummerSchedule: Boolean,
    pinnedHolidayKey: String,
    scheduleBgImagePath: String,
    scheduleCardAlpha: Float,
    weather: WeatherInfo?,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onRefreshWeather: () -> Unit,
    onSetTeachingWeek: (Int) -> Unit,
    onSelectPinnedHoliday: (String) -> Unit,
    onPickBgImage: () -> Unit,
    onClearBgImage: () -> Unit,
    onUpdateCardAlpha: (Float) -> Unit,
    onGoLogin: () -> Unit,
    onSaveCourse: (CourseEntity) -> Unit,
    onDeleteCourse: (Long) -> Unit,
    onMoveCourse: (course: CourseEntity, newDay: Int, newStartSection: Int, onlyThisWeek: Boolean, targetWeek: Int) -> Unit,
    onImportSharedCourses: (List<CourseEntity>, Boolean) -> Unit,
    snutSessionExpired: Boolean = false,
    parentPagerState: PagerState? = null
) {
    val scheduleContext = LocalContext.current
    val scheduleStore = remember { SessionStore(scheduleContext) }
    val customVacDate = scheduleStore.customVacationDate
    val lastExamInfo = remember(exams, customVacDate) {
        HolidayUtils.computeLastExamHolidayInfo(exams, customVacDate)
    }
    val nextHoliday = remember(pinnedHolidayKey, exams, customVacDate) {
        HolidayUtils.getHolidayForKey(pinnedHolidayKey, exams, customVacDate)
    }
    var showShareCalendarDialog by remember { mutableStateOf(false) }
    var showHolidayPickerDialog by remember { mutableStateOf(false) }
    var showWidgetPinDialog by remember { mutableStateOf(false) }
    var showLunchPickerDialog by remember { mutableStateOf(false) }
    var showCoinFlipDialog by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showWeekPickerDialog by remember { mutableStateOf(false) }

    val customBgBitmap = remember(scheduleBgImagePath) {
        if (scheduleBgImagePath.isBlank()) null
        else runCatching {
            val f = java.io.File(scheduleBgImagePath)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
        }.getOrNull()
    }

    // Count unsubmitted Chaoxing assignments per course name for red badges on timetable tiles
    val pendingHwByCourse = remember(assignments) {
        assignments.filter { !it.isSubmitted }
            .groupBy { it.courseName.trim() }
            .mapValues { it.value.size }
    }

    if (showWidgetPinDialog) {
        WidgetPinDialog(onDismiss = { showWidgetPinDialog = false })
    }
    if (showLunchPickerDialog) {
        LunchPickerDialog(onDismiss = { showLunchPickerDialog = false })
    }
    if (showCoinFlipDialog) {
        CoinFlipDialog(onDismiss = { showCoinFlipDialog = false })
    }
    if (showHolidayPickerDialog) {
        HolidayPickerDialog(
            pinnedHolidayKey = pinnedHolidayKey,
            lastExamInfo = lastExamInfo,
            onSelectHoliday = onSelectPinnedHoliday,
            onDismiss = { showHolidayPickerDialog = false }
        )
    }
    val todayIso = remember {
        when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }
    val pagerScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = (currentTeachingWeek - 1).coerceIn(0, 24),
        pageCount = { 25 }
    )
    LaunchedEffect(currentTeachingWeek) {
        val target = (currentTeachingWeek - 1).coerceIn(0, 24)
        if (pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
    }
    val viewWeek = pagerState.currentPage + 1
    var filterByWeek by remember { mutableStateOf(true) }
    var editingCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var pendingDragMove by remember { mutableStateOf<PendingDragMove?>(null) }
    var showLunchDialog by remember { mutableStateOf(false) }
    var showWeatherDialog by remember { mutableStateOf(false) }
    var showFreeRoomDialog by remember { mutableStateOf(false) }
    var showElectricDialog by remember { mutableStateOf(false) }
    var showToolsDialog by remember { mutableStateOf(false) }

    if (showShareCalendarDialog) {
        ScheduleShareAndCalendarDialog(
            courses = courses,
            currentTeachingWeek = currentTeachingWeek,
            isSummerSchedule = isSummerSchedule,
            onImportCourses = onImportSharedCourses,
            onDismiss = { showShareCalendarDialog = false }
        )
    }

    if (showAppearanceDialog) {
        ScheduleAppearanceDialog(
            bgImagePath = scheduleBgImagePath,
            cardAlpha = scheduleCardAlpha,
            courses = courses,
            displayWeek = viewWeek,
            currentTeachingWeek = currentTeachingWeek,
            isSummerSchedule = isSummerSchedule,
            showWeekend = true,
            onPickBackgroundImage = onPickBgImage,
            onClearBackgroundImage = onClearBgImage,
            onCardAlphaChange = onUpdateCardAlpha,
            onDismiss = { showAppearanceDialog = false }
        )
    }

    if (showWeekPickerDialog) {
        val wpTokens = LocalSnutColors.current
        AlertDialog(
            onDismissRequest = { showWeekPickerDialog = false },
            title = { Text("📅 选择教学周", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "当前教学周：第 $currentTeachingWeek 周 · 正在查看：第 $viewWeek 周",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    (1..25).chunked(5).forEach { rowWeeks ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowWeeks.forEach { w ->
                                val isSelected = w == viewWeek
                                val isCur = w == currentTeachingWeek
                                Surface(
                                    color = when {
                                        isSelected -> wpTokens.accent
                                        isCur -> wpTokens.accentSoft
                                        else -> wpTokens.surfaceMuted
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            showWeekPickerDialog = false
                                            pagerScope.launch { pagerState.animateScrollToPage((w - 1).coerceIn(0, 24)) }
                                        }
                                ) {
                                    Text(
                                        text = if (isCur) "${w}周*" else "$w",
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected || isCur) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            isSelected -> if (wpTokens.isDark) Color(0xFF082F49) else Color.White
                                            isCur -> wpTokens.accent
                                            else -> wpTokens.textPrimary
                                        },
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (viewWeek != currentTeachingWeek) {
                    Button(onClick = {
                        onSetTeachingWeek(viewWeek)
                        showWeekPickerDialog = false
                    }) { Text("设第${viewWeek}周为本周") }
                } else {
                    TextButton(onClick = { showWeekPickerDialog = false }) { Text("关闭") }
                }
            },
            dismissButton = {
                if (viewWeek != currentTeachingWeek) {
                    TextButton(onClick = {
                        showWeekPickerDialog = false
                        pagerScope.launch { pagerState.animateScrollToPage((currentTeachingWeek - 1).coerceIn(0, 24)) }
                    }) { Text("回到本周") }
                }
            }
        )
    }

    if (showToolsDialog) {
        CampusToolsDialog(
            onDismiss = { showToolsDialog = false },
            onOpenFreeRoom = {
                showToolsDialog = false
                showFreeRoomDialog = true
            },
            onOpenElectric = {
                showToolsDialog = false
                showElectricDialog = true
            },
            onOpenLunch = {
                showToolsDialog = false
                showLunchDialog = true
            }
        )
    }

    if (showLunchDialog) {
        LunchPickerDialog(onDismiss = { showLunchDialog = false })
    }

    if (showFreeRoomDialog) {
        FreeRoomDialog(onDismiss = { showFreeRoomDialog = false })
    }

    if (showElectricDialog) {
        ElectricMeterDialog(onDismiss = { showElectricDialog = false })
    }

    if (showWeatherDialog) {
        val w = weather
        AlertDialog(
            onDismissRequest = { showWeatherDialog = false },
            title = {
                Text(
                    text = "${w?.emoji ?: "🌤️"} ${w?.location ?: "汉中·汉台区"}天气",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (w != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${w.temperatureC}°C  ·  ${w.conditionText}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1E5EFF)
                        )
                        Text(
                            text = "今日温度：最低 ${w.lowC}°C  /  最高 ${w.highC}°C",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            text = "相对湿度：${w.humidity}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B)
                        )
                    }
                } else {
                    Text("正在获取汉中·汉台区实时天气...", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRefreshWeather()
                    showWeatherDialog = false
                }) { Text("刷新天气") }
            },
            dismissButton = {
                TextButton(onClick = { showWeatherDialog = false }) { Text("关闭") }
            }
        )
    }

    pendingDragMove?.let { move ->
        val dayLabels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        val span = (move.course.endSection - move.course.startSection).coerceAtLeast(0)
        val endSec = (move.targetStartSection + span).coerceAtMost(12)
        AlertDialog(
            onDismissRequest = { pendingDragMove = null },
            title = { Text("确认拖动调课", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "《${move.course.name}》",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E5EFF)
                    )
                    Text(
                        text = "从 ${dayLabels[move.course.dayOfWeek - 1]} 第${move.course.startSection}-${move.course.endSection}节\n调整至 ${dayLabels[move.targetDay - 1]} 第${move.targetStartSection}-${endSec}节",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "请选择本次调课的生效范围：",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onMoveCourse(move.course, move.targetDay, move.targetStartSection, true, viewWeek)
                            pendingDragMove = null
                        }
                    ) { Text("仅本周(第${viewWeek}周)") }
                    Button(
                        onClick = {
                            onMoveCourse(move.course, move.targetDay, move.targetStartSection, false, viewWeek)
                            pendingDragMove = null
                        }
                    ) { Text("以后所有周") }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDragMove = null }) { Text("取消") }
            }
        )
    }

    val nowMinutes = remember(courses, currentTeachingWeek) {
        val cal = Calendar.getInstance()
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }
    val todayCourses = remember(courses, currentTeachingWeek, todayIso) {
        courses
            .filter { it.dayOfWeek == todayIso && WeekUtils.isCourseActiveInWeek(it.weeksText, currentTeachingWeek) }
            .sortedBy { it.startSection }
    }
    val todayRemaining = remember(todayCourses, nowMinutes) {
        todayCourses.filter { SnutScheduleClock.slot(it.endSection, isSummerSchedule).endMinutesOfDay > nowMinutes }
    }

    var showScheduleRemindDialog by remember { mutableStateOf(false) }

    if (showScheduleRemindDialog) {
        val remStore = remember { SessionStore(scheduleContext) }
        val remScope = rememberCoroutineScope()
        var classMin by remember { mutableIntStateOf(remStore.classRemindMinutesBefore) }
        var persistentOn by remember { mutableStateOf(remStore.persistentNextClassNotice) }
        var showCustomMin by remember { mutableStateOf(false) }
        var customMinText by remember { mutableStateOf(classMin.toString()) }

        AlertDialog(
            onDismissRequest = { showScheduleRemindDialog = false },
            title = { Text("🔔 课表提醒设置", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("上课前提醒：提前 $classMin 分钟", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(10, 15, 20, 30).forEach { mins ->
                            FilterChip(
                                selected = classMin == mins,
                                onClick = {
                                    classMin = mins
                                    remStore.classRemindMinutesBefore = mins
                                    remScope.launch { com.snut.assistant.notification.ReminderScheduler.rescheduleAll(scheduleContext) }
                                },
                                label = { Text("${mins}分", fontSize = 11.5.sp) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showCustomMin = !showCustomMin }) {
                            Text(if (showCustomMin) "收起自定义" else "自定义提前分钟数", fontSize = 12.sp)
                        }
                        if (showCustomMin) {
                            OutlinedTextField(
                                value = customMinText,
                                onValueChange = { customMinText = it.filter { ch -> ch.isDigit() }.take(3) },
                                singleLine = true,
                                modifier = Modifier.width(80.dp)
                            )
                            Button(
                                onClick = {
                                    val v = (customMinText.toIntOrNull() ?: 20).coerceIn(1, 180)
                                    classMin = v
                                    remStore.classRemindMinutesBefore = v
                                    showCustomMin = false
                                    remScope.launch { com.snut.assistant.notification.ReminderScheduler.rescheduleAll(scheduleContext) }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("应用", fontSize = 11.5.sp) }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("通知栏常驻「下一节课 + 待办」（静音）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "下拉通知栏随时看下节教室、标题待办数与首条待办",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = persistentOn,
                            onCheckedChange = { enabled ->
                                persistentOn = enabled
                                remStore.persistentNextClassNotice = enabled
                                if (enabled) {
                                    com.snut.assistant.notification.PersistentNextClassNotifier.sync(scheduleContext, courses)
                                } else {
                                    com.snut.assistant.notification.PersistentNextClassNotifier.cancel(scheduleContext)
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showScheduleRemindDialog = false }) { Text("完成") }
            }
        )
    }

    val tokens = LocalSnutColors.current
    val shortDays = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val tileTextColors = tokens.courseAccentPalette
    val tileBgColors = tokens.courseBgPalette

    editingCourse?.let { target ->
        val matchingPendingHw = remember(assignments, target.name) {
            val cNorm = target.name.trim()
            if (cNorm.isBlank()) emptyList()
            else assignments.filter { hw ->
                val hNorm = hw.courseName.trim()
                !hw.isSubmitted && hNorm.isNotBlank() && (hNorm.contains(cNorm) || cNorm.contains(hNorm))
            }
        }
        CourseEditorDialog(
            initial = target,
            pendingAssignments = matchingPendingHw,
            onDismiss = { editingCourse = null },
            onSave = {
                editingCourse = null
                onSaveCourse(it)
            },
            onDelete = if (target.id > 0L) {
                {
                    editingCourse = null
                    onDeleteCourse(target.id)
                }
            } else null,
            onAddToCalendar = if (target.id > 0L) {
                {
                    CalendarExportHelper.addCourseToSystemCalendar(
                        context = scheduleContext,
                        course = target,
                        currentTeachingWeek = currentTeachingWeek,
                        targetWeek = viewWeek,
                        isSummerSchedule = isSummerSchedule
                    )
                }
            } else null
        )
    }

    val visibleCourses = remember(courses, viewWeek, filterByWeek) {
        if (!filterByWeek) courses
        else courses.filter { WeekUtils.isCourseActiveInWeek(it.weeksText, viewWeek) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Ultra-compact WakeUp-style Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (pagerState.currentPage > 0) {
                            pagerScope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "上一周",
                        modifier = Modifier.size(18.dp),
                        tint = tokens.textSecondary
                    )
                }
                Text(
                    text = "第${viewWeek}周",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = tokens.textPrimary
                )
                IconButton(
                    onClick = {
                        if (pagerState.currentPage < 24) {
                            pagerScope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "下一周",
                        modifier = Modifier.size(18.dp),
                        tint = tokens.textSecondary
                    )
                }
                if (viewWeek != currentTeachingWeek) {
                    Surface(
                        color = tokens.accentSoft,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { onSetTeachingWeek(viewWeek) }
                    ) {
                        Text(
                            text = "设为本周",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = tokens.accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Compact Hantai Weather Pill with condition + low~high temp
                Surface(
                    color = tokens.cardBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.7.dp, tokens.cardBorder),
                    modifier = Modifier.clickable {
                        onRefreshWeather()
                        showWeatherDialog = true
                    }
                ) {
                    Text(
                        text = if (weather != null) {
                            "${weather.emoji} ${weather.temperatureC}°${weather.conditionText} ${weather.lowC}~${weather.highC}°"
                        } else {
                            "🌤️ 汉台"
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }

                // Quick Jump to Any Teaching Week (1..25)
                Surface(
                    color = tokens.accentSoft,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.7.dp, if (tokens.isDark) Color(0x4438BDF8) else Color(0xFFBFDBFE)),
                    modifier = Modifier.clickable { showWeekPickerDialog = true }
                ) {
                    Text(
                        text = "📅 选周",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }

                IconButton(
                    onClick = {
                        editingCourse = CourseEntity(
                            id = 0L,
                            name = "",
                            teacher = "",
                            location = "",
                            dayOfWeek = todayIso,
                            startSection = 1,
                            endSection = 2,
                            weeksText = "第1-16周"
                        )
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "添课", modifier = Modifier.size(19.dp), tint = tokens.textPrimary)
                }
                IconButton(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "同步", modifier = Modifier.size(18.dp), tint = tokens.accent)
                }
            }
        }

        // 2. Subtle single-line quote right under header
        DailyQuoteStrip()

        // 3. Dedicated Next-Class & Today-Remaining Strip
        val nextCourse = todayRemaining.firstOrNull()
        Surface(
            color = tokens.cardBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(0.7.dp, tokens.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (todayRemaining.isNotEmpty()) tokens.accentSoft else (if (tokens.isDark) Color(0x2810B981) else Color(0xFFECFDF5)),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "剩 ${todayRemaining.size} 节",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (todayRemaining.isNotEmpty()) tokens.accent else (if (tokens.isDark) Color(0xFF6EE7B7) else Color(0xFF059669)),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (nextCourse != null) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "下节 ${SnutScheduleClock.slot(nextCourse.startSection, isSummerSchedule).startText} · ${nextCourse.name}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (nextCourse.location.isNotBlank()) {
                                Text(
                                    text = "地点：${nextCourse.location}（第${nextCourse.startSection}-${nextCourse.endSection}节）",
                                    fontSize = 10.sp,
                                    color = tokens.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Text(
                            text = if (todayCourses.isNotEmpty()) "今日 ${todayCourses.size} 节课已全部上完 🎉" else "今日无课，长按任意课程可拖动调课",
                            fontSize = 12.sp,
                            color = tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
                HolidayCountdownRing(
                    info = nextHoliday,
                    onClick = { showHolidayPickerDialog = true }
                )
                Spacer(modifier = Modifier.width(5.dp))
                Surface(
                    color = if (filterByWeek) tokens.surfaceMuted else tokens.accentSoft,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { filterByWeek = !filterByWeek }
                ) {
                    Text(
                        text = if (filterByWeek) "仅本周" else "全部周",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (filterByWeek) tokens.textSecondary else tokens.accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Prominent Quick-Action Row: 1-tap Widget Pin, Lunch Picker & Coin Flip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = if (tokens.isDark) Color(0x2838BDF8) else Color(0xFFEFF6FF),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.8.dp, if (tokens.isDark) Color(0x5538BDF8) else Color(0xFFBFDBFE)),
                modifier = Modifier
                    .weight(1f)
                    .clickable { showWidgetPinDialog = true }
            ) {
                Text(
                    text = "📌 加小部件",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (tokens.isDark) Color(0xFF7DD3FC) else Color(0xFF1D4ED8),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp)
                )
            }
            Surface(
                color = if (tokens.isDark) Color(0x28F59E0B) else Color(0xFFFFFBEB),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.8.dp, if (tokens.isDark) Color(0x55FBBF24) else Color(0xFFFDE68A)),
                modifier = Modifier
                    .weight(1.1f)
                    .clickable { showLunchPickerDialog = true }
            ) {
                Text(
                    text = "🍜 中午吃什么",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (tokens.isDark) Color(0xFFFCD34D) else Color(0xFFB45309),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp)
                )
            }
            Surface(
                color = if (tokens.isDark) Color(0x288B5CF6) else Color(0xFFF5F3FF),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.8.dp, if (tokens.isDark) Color(0x55A78BFA) else Color(0xFFDDD6FE)),
                modifier = Modifier
                    .weight(0.9f)
                    .clickable { showCoinFlipDialog = true }
            ) {
                Text(
                    text = "🪙 掷硬币",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (tokens.isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp)
                )
            }
        }

        if (pendingHwByCourse.isNotEmpty()) {
            val totalPendingHw = pendingHwByCourse.values.sum()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFFEF4444), CircleShape)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (totalPendingHw > 9) "9+" else "$totalPendingHw",
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Text(
                    text = "课程右上角红点 = 该课程未交学习通作业数，点击课程可查看",
                    fontSize = 10.5.sp,
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (courses.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.CalendarMonth,
                title = "暂未导入教务课表",
                subtitle = "可登录陕西理工大学教务系统同步，也可直接从好友分享的课表口令导入，或点击右上角「+」本地添课",
                actionLabel = "去登录教务系统",
                onAction = onGoLogin,
                secondaryActionLabel = "📋 从课表口令导入",
                onSecondaryAction = { showShareCalendarDialog = true }
            )
            return
        }

        val timeColWidth = 32.dp
        val maxSections = (visibleCourses.maxOfOrNull { it.endSection } ?: 10).coerceIn(10, 12)
        var gridZoom by remember { mutableFloatStateOf(1f) }

        // 4. Full-Height Clean Commercial Timetable Grid with Animated Week Swipe, Pinch-Zoom & Long-Press Drag
        Surface(
            color = if (customBgBitmap != null) Color.Transparent else tokens.cardBg,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            border = BorderStroke(0.7.dp, tokens.cardBorder),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (customBgBitmap != null) {
                    Image(
                        bitmap = customBgBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (tokens.isDark) Color.Black.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.32f))
                    )
                }
            val scheduleBoundaryConn = rememberInnerPagerBoundaryConnection(parentPagerState, pagerState)
            @Suppress("DEPRECATION")
            @OptIn(ExperimentalFoundationApi::class)
            CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scheduleBoundaryConn)
            ) { pageIdx ->
            val animatedWeek = pageIdx + 1
            val animatedVisibleCourses = remember(courses, animatedWeek, filterByWeek) {
                if (filterByWeek) courses.filter { WeekUtils.isCourseActiveInWeek(it.weeksText, animatedWeek) }
                else courses
            }
            Column(modifier = Modifier.fillMaxSize()) {
                // Weekday header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tokens.gridHeaderBg)
                        .padding(horizontal = 2.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.width(timeColWidth),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (kotlin.math.abs(gridZoom - 1f) > 0.04f) "${(gridZoom * 100).toInt()}%" else "节次",
                            fontSize = if (kotlin.math.abs(gridZoom - 1f) > 0.04f) 9.sp else 10.sp,
                            fontWeight = if (kotlin.math.abs(gridZoom - 1f) > 0.04f) FontWeight.Bold else FontWeight.Normal,
                            color = if (kotlin.math.abs(gridZoom - 1f) > 0.04f) tokens.accent else tokens.textSecondary,
                            modifier = Modifier.clickable(enabled = kotlin.math.abs(gridZoom - 1f) > 0.04f) {
                                gridZoom = 1f
                            }
                        )
                    }
                    shortDays.forEachIndexed { idx, label ->
                        val day = idx + 1
                        val isToday = day == todayIso && animatedWeek == currentTeachingWeek
                        val cellDate = CalendarExportHelper.dateForWeekAndDay(currentTeachingWeek, animatedWeek, day)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 1.5.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isToday) tokens.accent else Color.Transparent)
                                .padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                fontSize = 10.5.sp,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                color = if (isToday) (if (tokens.isDark) Color(0xFF082F49) else Color.White) else tokens.textPrimary,
                                lineHeight = 12.sp
                            )
                            Text(
                                text = "${cellDate.monthValue}/${cellDate.dayOfMonth}",
                                fontSize = 8.5.sp,
                                color = if (isToday) (if (tokens.isDark) Color(0xFF082F49).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.88f)) else tokens.textSecondary,
                                lineHeight = 10.sp
                            )
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(tokens.divider))

                val scrollState = rememberScrollState()
                val density = LocalDensity.current
                var draggingCourse by remember { mutableStateOf<CourseEntity?>(null) }
                var dragOffsetX by remember { mutableStateOf(0f) }
                var dragOffsetY by remember { mutableStateOf(0f) }
                var hoverDay by remember { mutableIntStateOf(1) }
                var hoverStartSec by remember { mutableIntStateOf(1) }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 2.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 2) {
                                        val zoom = event.calculateZoom()
                                        if (zoom != 1f) {
                                            gridZoom = (gridZoom * zoom).coerceIn(0.72f, 1.85f)
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                ) {
                    val colWidth = (maxWidth - timeColWidth) / 7f
                    val rowHeight = maxOf(52.dp, maxHeight / maxSections) * gridZoom
                    val colWidthPx = with(density) { colWidth.toPx() }
                    val rowHeightPx = with(density) { rowHeight.toPx() }
                    val totalHeight = rowHeight * maxSections + 92.dp

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(totalHeight)
                        ) {
                        // Ultra-lightweight 1-Canvas grid (replaces 70 empty Box Composables for 120fps smooth paging!)
                        val timeColWidthPx = with(density) { timeColWidth.toPx() }
                        val gridLineColor = tokens.gridLine
                        val todayColHighlight = tokens.accent.copy(alpha = if (tokens.isDark) 0.14f else 0.075f)
                        val isCurrentWeekPage = animatedWeek == currentTeachingWeek
                        androidx.compose.foundation.Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(animatedWeek, colWidthPx, rowHeightPx, timeColWidthPx, maxSections) {
                                    detectTapGestures { pos ->
                                        if (pos.x >= timeColWidthPx) {
                                            val d = (((pos.x - timeColWidthPx) / colWidthPx).toInt() + 1).coerceIn(1, 7)
                                            val sec = ((pos.y / rowHeightPx).toInt() + 1).coerceIn(1, maxSections)
                                            editingCourse = CourseEntity(
                                                id = 0L,
                                                name = "",
                                                teacher = "",
                                                location = "",
                                                dayOfWeek = d,
                                                startSection = sec,
                                                endSection = (sec + 1).coerceAtMost(12),
                                                weeksText = "第1-16周"
                                            )
                                        }
                                    }
                                }
                        ) {
                            val gridHeightPx = rowHeightPx * maxSections
                            if (isCurrentWeekPage) {
                                val todayLeft = timeColWidthPx + colWidthPx * (todayIso - 1)
                                drawRect(
                                    color = todayColHighlight,
                                    topLeft = androidx.compose.ui.geometry.Offset(todayLeft, 0f),
                                    size = androidx.compose.ui.geometry.Size(colWidthPx, gridHeightPx)
                                )
                            }
                            for (sec in 0..maxSections) {
                                val y = sec * rowHeightPx
                                drawLine(
                                    color = gridLineColor,
                                    start = androidx.compose.ui.geometry.Offset(timeColWidthPx, y),
                                    end = androidx.compose.ui.geometry.Offset(size.width, y),
                                    strokeWidth = 1f
                                )
                            }
                            for (d in 0..7) {
                                val x = timeColWidthPx + d * colWidthPx
                                drawLine(
                                    color = gridLineColor,
                                    start = androidx.compose.ui.geometry.Offset(x, 0f),
                                    end = androidx.compose.ui.geometry.Offset(x, gridHeightPx),
                                    strokeWidth = 1f
                                )
                            }
                        }
                        // Left time axis column (start time + section number + end time)
                        Column(modifier = Modifier.width(timeColWidth)) {
                            for (sec in 1..maxSections) {
                                val slot = SnutScheduleClock.slot(sec, isSummerSchedule)
                                Column(
                                    modifier = Modifier
                                        .width(timeColWidth)
                                        .height(rowHeight)
                                        .padding(vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = slot.startText,
                                        fontSize = 7.5.sp,
                                        lineHeight = 9.sp,
                                        color = tokens.textSecondary.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = "$sec",
                                        fontSize = 11.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.textSecondary
                                    )
                                    Text(
                                        text = slot.endText,
                                        fontSize = 7.5.sp,
                                        lineHeight = 9.sp,
                                        color = tokens.textSecondary.copy(alpha = 0.54f)
                                    )
                                }
                            }
                        }

                        // Target drop highlight while dragging
                        draggingCourse?.let { dc ->
                            val span = (dc.endSection - dc.startSection + 1).coerceIn(1, maxSections - hoverStartSec + 1)
                            Box(
                                modifier = Modifier
                                    .offset(
                                        x = timeColWidth + colWidth * (hoverDay - 1),
                                        y = rowHeight * (hoverStartSec - 1)
                                    )
                                    .width(colWidth)
                                    .height(rowHeight * span)
                                    .padding(1.5.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(0x281E5EFF))
                                    .border(1.5.dp, Color(0xFF1E5EFF), RoundedCornerShape(9.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${shortDays[hoverDay - 1]}\n${hoverStartSec}-${hoverStartSec + span - 1}节",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E5EFF)
                                )
                            }
                        }

                        // Course tiles (tap to edit, long-press + drag to reschedule!)
                        val slotGroups = animatedVisibleCourses.groupBy { it.dayOfWeek to it.startSection }
                        for ((_, slotCourses) in slotGroups) {
                            val course = slotCourses.first()
                            val extraCount = slotCourses.size - 1
                            val dayIdx = (course.dayOfWeek - 1).coerceIn(0, 6)
                            val startIdx = (course.startSection - 1).coerceIn(0, maxSections - 1)
                            val span = (course.endSection - course.startSection + 1).coerceIn(1, maxSections - startIdx)
                            val colorIdx = (course.name.hashCode().let { if (it < 0) -it else it }) % tileTextColors.size
                            val accent = tileTextColors[colorIdx]
                            val fill = tileBgColors[colorIdx]
                            val isBeingDragged = draggingCourse?.id == course.id &&
                                draggingCourse?.dayOfWeek == course.dayOfWeek &&
                                draggingCourse?.startSection == course.startSection

                            Box(
                                modifier = Modifier
                                    .zIndex(if (isBeingDragged) 10f else 1f)
                                    .offset(
                                        x = timeColWidth + colWidth * dayIdx,
                                        y = rowHeight * startIdx
                                    )
                                    .offset {
                                        if (isBeingDragged) IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt())
                                        else IntOffset.Zero
                                    }
                                    .width(colWidth)
                                    .height(rowHeight * span)
                                    .padding(1.5.dp)
                                    .graphicsLayer {
                                        if (isBeingDragged) {
                                            scaleX = 1.05f
                                            scaleY = 1.05f
                                            alpha = 0.90f
                                        }
                                    }
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(fill.copy(alpha = scheduleCardAlpha))
                                    .border(
                                        width = if (isBeingDragged) 1.5.dp else 0.7.dp,
                                        color = if (isBeingDragged) Color(0xFF1E5EFF) else accent.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(9.dp)
                                    )
                                    .clickable { editingCourse = course }
                                    .pointerInput(course.id, course.dayOfWeek, course.startSection, colWidthPx, rowHeightPx) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                draggingCourse = course
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                                hoverDay = course.dayOfWeek
                                                hoverStartSec = course.startSection
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetX += dragAmount.x
                                                dragOffsetY += dragAmount.y
                                                val dCols = (dragOffsetX / colWidthPx).roundToInt()
                                                val dRows = (dragOffsetY / rowHeightPx).roundToInt()
                                                val maxStart = (maxSections - span + 1).coerceAtLeast(1)
                                                hoverDay = (course.dayOfWeek + dCols).coerceIn(1, 7)
                                                hoverStartSec = (course.startSection + dRows).coerceIn(1, maxStart)
                                            },
                                            onDragEnd = {
                                                val moved = draggingCourse
                                                val td = hoverDay
                                                val ts = hoverStartSec
                                                draggingCourse = null
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                                if (moved != null && (td != moved.dayOfWeek || ts != moved.startSection)) {
                                                    pendingDragMove = PendingDragMove(moved, td, ts)
                                                }
                                            },
                                            onDragCancel = {
                                                draggingCourse = null
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                            }
                                        )
                                    }
                            ) {
                                val hwBadgeCount = remember(pendingHwByCourse, course.name) {
                                    val cNorm = course.name.trim()
                                    pendingHwByCourse.entries.sumOf { (hwCourse, cnt) ->
                                        if (hwCourse.isNotBlank() && (hwCourse.contains(cNorm) || cNorm.contains(hwCourse))) cnt else 0
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 3.dp, vertical = 3.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = course.name,
                                            fontSize = 9.5.sp,
                                            lineHeight = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (tokens.isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                                            maxLines = if (span >= 2) 3 else 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = if (hwBadgeCount > 0) Modifier.padding(end = 13.dp) else Modifier
                                        )
                                        if (course.teacher.isNotBlank() && span >= 2) {
                                            Text(
                                                text = course.teacher,
                                                fontSize = 8.sp,
                                                lineHeight = 9.5.sp,
                                                color = if (tokens.isDark) Color(0xFFCBD5E1) else Color(0xFF475569),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (course.location.isNotBlank() || extraCount > 0) {
                                        Surface(
                                            color = if (tokens.isDark) Color(0x550A0F1E) else Color.White.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(5.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 3.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (course.location.isNotBlank()) {
                                                    Text(
                                                        text = course.location,
                                                        fontSize = 9.sp,
                                                        lineHeight = 10.5.sp,
                                                        color = accent,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                if (extraCount > 0) {
                                                    Text(
                                                        text = "+$extraCount",
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = accent
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                // Red homework badge if this course has unsubmitted Chaoxing assignments
                                if (hwBadgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .background(Color(0xFFEF4444), CircleShape)
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (hwBadgeCount > 9) "9+" else "$hwBadgeCount",
                                            fontSize = 7.5.sp,
                                            lineHeight = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Current time indicator line on current week
                        if (isCurrentWeekPage) {
                            var nowMinutes by remember {
                                mutableIntStateOf(
                                    Calendar.getInstance().let {
                                        it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
                                    }
                                )
                            }
                            LaunchedEffect(Unit) {
                                while (true) {
                                    kotlinx.coroutines.delay(60_000L)
                                    val c = Calendar.getInstance()
                                    nowMinutes = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
                                }
                            }
                            val firstSlot = SnutScheduleClock.slot(1, isSummerSchedule)
                            val lastSlot = SnutScheduleClock.slot(maxSections, isSummerSchedule)
                            val firstStartMin = firstSlot.startHour * 60 + firstSlot.startMinute
                            val lastEndMin = lastSlot.endHour * 60 + lastSlot.endMinute
                            if (nowMinutes in (firstStartMin - 20)..(lastEndMin + 20)) {
                                val timeYFraction = run {
                                    var pos = 0f
                                    if (nowMinutes <= firstStartMin) {
                                        pos = 0f
                                    } else if (nowMinutes >= lastEndMin) {
                                        pos = maxSections.toFloat()
                                    } else {
                                        for (sec in 1..maxSections) {
                                            val s = SnutScheduleClock.slot(sec, isSummerSchedule)
                                            val sStart = s.startHour * 60 + s.startMinute
                                            val sEnd = s.endHour * 60 + s.endMinute
                                            if (nowMinutes in sStart..sEnd) {
                                                pos = (sec - 1) + (nowMinutes - sStart).toFloat() / (sEnd - sStart).coerceAtLeast(1)
                                                break
                                            }
                                            if (sec < maxSections) {
                                                val nextS = SnutScheduleClock.slot(sec + 1, isSummerSchedule)
                                                val nextStart = nextS.startHour * 60 + nextS.startMinute
                                                if (nowMinutes in (sEnd + 1) until nextStart) {
                                                    pos = sec.toFloat()
                                                    break
                                                }
                                            }
                                        }
                                    }
                                    pos
                                }
                                val lineY = timeYFraction * rowHeightPx
                                val todayLeft = timeColWidthPx + colWidthPx * (todayIso - 1)
                                val todayRight = todayLeft + colWidthPx
                                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                                    // Subtle hairline across full week for visual alignment
                                    drawLine(
                                        color = Color(0x45EF4444),
                                        start = androidx.compose.ui.geometry.Offset(timeColWidthPx, lineY),
                                        end = androidx.compose.ui.geometry.Offset(size.width, lineY),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                    // Crisp active time line across today's column
                                    drawLine(
                                        color = Color(0xFFEF4444),
                                        start = androidx.compose.ui.geometry.Offset(todayLeft, lineY),
                                        end = androidx.compose.ui.geometry.Offset(todayRight, lineY),
                                        strokeWidth = 2.dp.toPx()
                                    )
                                    // Glowing dot at left edge of today's column
                                    drawCircle(
                                        color = Color(0x38EF4444),
                                        radius = 6.dp.toPx(),
                                        center = androidx.compose.ui.geometry.Offset(todayLeft, lineY)
                                    )
                                    drawCircle(
                                        color = Color(0xFFEF4444),
                                        radius = 3.2.dp.toPx(),
                                        center = androidx.compose.ui.geometry.Offset(todayLeft, lineY)
                                    )
                                }
                            }
                        }
                        }
                    }
                    VerticalScrollStateBar(
                        scrollState = scrollState,
                        bottomPadding = 84.dp,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }
            }
            }
            }
            // Two stacked circular floating buttons shifted cleanly left of the scrollbar: Wallpaper + Export
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = if (tokens.isDark) Color(0xE61A2640) else Color.White.copy(alpha = 0.94f),
                    shape = CircleShape,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, if (tokens.isDark) Color(0x55F59E0B) else Color(0xFFFDE68A)),
                    modifier = Modifier
                        .size(46.dp)
                        .clickable { showScheduleRemindDialog = true }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("🔔", fontSize = 14.sp, lineHeight = 15.sp)
                        Text(
                            text = "提醒设置",
                            fontSize = 7.5.sp,
                            lineHeight = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (tokens.isDark) Color(0xFFFCD34D) else Color(0xFFD97706),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Surface(
                    color = if (tokens.isDark) Color(0xE61A2640) else Color.White.copy(alpha = 0.94f),
                    shape = CircleShape,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, if (tokens.isDark) Color(0x55A78BFA) else Color(0xFFDDD6FE)),
                    modifier = Modifier
                        .size(44.dp)
                        .clickable { showAppearanceDialog = true }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("🎨", fontSize = 14.sp, lineHeight = 15.sp)
                        Text(
                            text = "壁纸",
                            fontSize = 8.5.sp,
                            lineHeight = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (tokens.isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
                        )
                    }
                }
                Surface(
                    color = if (tokens.isDark) Color(0xE61A2640) else Color.White.copy(alpha = 0.94f),
                    shape = CircleShape,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, if (tokens.isDark) Color(0x5538BDF8) else Color(0xFFBFDBFE)),
                    modifier = Modifier
                        .size(44.dp)
                        .clickable { showShareCalendarDialog = true }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("📤", fontSize = 15.sp, lineHeight = 16.sp)
                        Text(
                            text = "导出",
                            fontSize = 8.5.sp,
                            lineHeight = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = tokens.accent
                        )
                    }
                }
            }
            }
        }
    }
}

private fun sectionStartOnly(sec: Int): String = mapOf(
    1 to "08:00", 2 to "09:00", 3 to "10:10", 4 to "11:10",
    5 to "14:00", 6 to "15:00", 7 to "16:10", 8 to "17:10",
    9 to "19:00", 10 to "20:00", 11 to "21:10", 12 to "22:10"
)[sec] ?: ""

private fun sectionEndMinutes(sec: Int): Int = mapOf(
    1 to 8 * 60 + 50, 2 to 9 * 60 + 50, 3 to 11 * 60, 4 to 12 * 60,
    5 to 14 * 60 + 50, 6 to 15 * 60 + 50, 7 to 17 * 60, 8 to 18 * 60,
    9 to 19 * 60 + 50, 10 to 20 * 60 + 50, 11 to 22 * 60, 12 to 23 * 60
)[sec] ?: (23 * 60)

@Composable
private fun HomeHeroDashboard(
    todayTotalCount: Int,
    todayRemaining: List<CourseEntity>,
    weather: WeatherInfo?,
    onRefreshWeather: () -> Unit,
    onOpenLunchPicker: () -> Unit
) {
    val nextCourse = todayRemaining.firstOrNull()
    val animatedRemain by animateIntAsState(targetValue = todayRemaining.size, label = "remainClasses")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Left Bento: Today Remaining Classes & Next Class
        GlassCard(
            shape = RoundedCornerShape(20.dp),
            alpha = 0.84f,
            modifier = Modifier.weight(1.15f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "今日剩余",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF475569)
                    )
                    Text(
                        text = "$animatedRemain",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (todayRemaining.isNotEmpty()) Color(0xFF2563EB) else Color(0xFF10B981)
                    )
                    Text(
                        text = "节课",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF475569)
                    )
                }
                Text(
                    text = when {
                        nextCourse != null -> {
                            val loc = if (nextCourse.location.isNotBlank()) " · ${nextCourse.location}" else ""
                            "下节 ${sectionStartOnly(nextCourse.startSection)} ${nextCourse.name}$loc"
                        }
                        todayTotalCount > 0 -> "今日 $todayTotalCount 节课已全部上完 🎉"
                        else -> "今日无课，自由安排 ✨"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF334155),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right Bento: Hantai District Weather + Lunch Picker Button
        GlassCard(
            shape = RoundedCornerShape(20.dp),
            alpha = 0.84f,
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRefreshWeather() },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = weather?.location ?: "汉中·汉台区",
                            fontSize = 10.sp,
                            color = Color(0xFF64748B)
                        )
                        Text(
                            text = if (weather != null) {
                                "${weather.temperatureC}°C ${weather.conditionText}"
                            } else {
                                "加载天气..."
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (weather != null) {
                            Text(
                                text = "${weather.lowC}° / ${weather.highC}°",
                                fontSize = 10.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                    Text(
                        text = weather?.emoji ?: "🌤️",
                        fontSize = 24.sp
                    )
                }

                Surface(
                    color = Color(0xFFFEF3C7),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncePress { onOpenLunchPicker() }
                ) {
                    Text(
                        text = "🍜 中午吃什么？",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB45309),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}


@Composable
internal fun CourseEditorDialog(
    initial: CourseEntity,
    pendingAssignments: List<AssignmentEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (CourseEntity) -> Unit,
    onDelete: (() -> Unit)?,
    onAddToCalendar: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(initial.name) }
    var teacher by remember { mutableStateOf(initial.teacher) }
    var location by remember { mutableStateOf(initial.location) }
    var dayOfWeek by remember { mutableIntStateOf(initial.dayOfWeek) }
    var startSec by remember { mutableStateOf(initial.startSection.toString()) }
    var endSec by remember { mutableStateOf(initial.endSection.toString()) }
    var weeksText by remember { mutableStateOf(initial.weeksText) }
    val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")
    val editorContext = LocalContext.current
    val editorTokens = LocalSnutColors.current
    val currentWeek = remember { SessionStore(editorContext).currentTeachingWeek }
    val activeWeeks = remember(weeksText) {
        (1..25).filter { w -> WeekUtils.isCourseActiveInWeek(weeksText, w) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id > 0L) "本地调课 / 编辑课程" else "手动添加课程") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (initial.id > 0L && activeWeeks.isNotEmpty()) {
                    val totalW = activeWeeks.size
                    val doneW = activeWeeks.count { it < currentWeek }
                    val remainW = activeWeeks.count { it >= currentWeek }
                    val pct = (doneW.toFloat() / totalW.toFloat()).coerceIn(0f, 1f)
                    Surface(
                        color = if (remainW == 0) {
                            if (editorTokens.isDark) Color(0x2810B981) else Color(0xFFECFDF5)
                        } else {
                            editorTokens.accentSoft
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            0.7.dp,
                            if (remainW == 0) Color(0xFF10B981).copy(alpha = 0.45f) else editorTokens.accent.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📚 课程进度：已上 $doneW / 共 $totalW 周",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = editorTokens.textPrimary
                                )
                                Text(
                                    text = if (remainW == 0) "🎉 已结课" else "还剩 $remainW 周结课",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (remainW == 0) {
                                        if (editorTokens.isDark) Color(0xFF6EE7B7) else Color(0xFF059669)
                                    } else {
                                        editorTokens.accent
                                    }
                                )
                            }
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = if (remainW == 0) Color(0xFF10B981) else editorTokens.accent,
                                trackColor = if (editorTokens.isDark) Color(0x33FFFFFF) else Color(0x22000000)
                            )
                        }
                    }
                }
                if (pendingAssignments.isNotEmpty()) {
                    Surface(
                        color = Color(0xFFFEF2F2),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.8.dp, Color(0xFFFECACA)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text(
                                text = "🔴 课表红点说明：该课有 ${pendingAssignments.size} 项待交学习通作业",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            pendingAssignments.take(3).forEach { hw ->
                                val dlHint = hw.deadlineText.ifBlank { "见作业页" }
                                Text(
                                    text = "• ${hw.title}（$dlHint）",
                                    fontSize = 11.sp,
                                    color = Color(0xFF7F1D1D),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (pendingAssignments.size > 3) {
                                Text(
                                    text = "…其余 ${pendingAssignments.size - 3} 项请前往「作业」页查看",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFFB91C1C)
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("课程名称") },
                    singleLine = true
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    dayNames.forEachIndexed { idx, d ->
                        val day = idx + 1
                        FilterChip(
                            selected = dayOfWeek == day,
                            onClick = { dayOfWeek = day },
                            label = { Text("周$d", fontSize = 12.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startSec,
                        onValueChange = { s -> startSec = s.filter { it.isDigit() } },
                        label = { Text("开始节次") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endSec,
                        onValueChange = { s -> endSec = s.filter { it.isDigit() } },
                        label = { Text("结束节次") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("上课地点") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("任课教师") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = weeksText,
                    onValueChange = { weeksText = it },
                    label = { Text("周次（如 第1-16周）") },
                    singleLine = true
                )
                if (onAddToCalendar != null) {
                    OutlinedButton(
                        onClick = onAddToCalendar,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("📅 加入系统日历提醒", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val s = (startSec.toIntOrNull() ?: initial.startSection).coerceIn(1, 12)
                    val e = (endSec.toIntOrNull() ?: initial.endSection).coerceIn(s, 12)
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            teacher = teacher.trim(),
                            location = location.trim(),
                            dayOfWeek = dayOfWeek,
                            startSection = s,
                            endSection = e,
                            weeksText = weeksText.ifBlank { "全学期" }
                        )
                    )
                }
            ) { Text("保存") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("删除", color = Color(0xFFDC2626))
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

