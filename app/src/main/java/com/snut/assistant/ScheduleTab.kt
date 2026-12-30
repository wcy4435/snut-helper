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
import com.snut.assistant.data.FriendSchedule
import com.snut.assistant.data.FriendScheduleStore
import com.snut.assistant.data.HolidayUtils
import com.snut.assistant.data.SessionStore
import com.snut.assistant.data.SnutScheduleClock
import com.snut.assistant.ui.FriendScheduleSheet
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
import com.snut.assistant.ui.SnutPrimaryButton
import com.snut.assistant.ui.SnutSecondaryButton
import com.snut.assistant.ui.SnutSheetDialog
import com.snut.assistant.ui.SnutSheetGroup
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
import com.snut.assistant.data.withExamOverride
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
    updatingWeather: Boolean,
    weatherUnavailable: Boolean,
    today: java.time.LocalDate,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onRefreshWeather: () -> Unit,
    onSetTeachingWeek: (Int) -> Unit,
    onSelectPinnedHoliday: (String) -> Unit,
    onPickBgImage: () -> Unit,
    onClearBgImage: () -> Unit,
    onUpdateCardAlpha: (Float) -> Unit,
    navClearance: androidx.compose.ui.unit.Dp,
    onBoardTab: (Int) -> Unit,
    onGoLogin: () -> Unit,
    onSaveCourse: (CourseEntity) -> Unit,
    onDeleteCourse: (Long) -> Unit,
    onMoveCourse: (course: CourseEntity, newDay: Int, newStartSection: Int, onlyThisWeek: Boolean, targetWeek: Int) -> Unit,
    onImportSharedCourses: (List<CourseEntity>, Boolean) -> Unit,
    snutSessionExpired: Boolean = false,
    cloudBannerText: String = "",
    parentPagerState: PagerState? = null
) {
    val scheduleContext = LocalContext.current
    val scheduleStore = remember { SessionStore(scheduleContext) }
    val customVacDate = remember { scheduleStore.customVacationDate }
    val cachedIgnoredExamIds = remember(exams) { scheduleStore.ignoredExamIds }
    val cachedExamOverrides = remember(exams) { scheduleStore.examOverrides }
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
    var showFriendSheet by remember { mutableStateOf(false) }
    var friends by remember { mutableStateOf(FriendScheduleStore.getAll(scheduleContext)) }
    var activeFriendId by remember { mutableStateOf(scheduleStore.activeFriendScheduleId) }
    var friendOverlayEnabled by remember { mutableStateOf(scheduleStore.friendOverlayEnabled) }
    var viewingFriendOnly by remember { mutableStateOf(false) }
    var showExamSeatDialog by remember { mutableStateOf<ExamEntity?>(null) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val activeFriend = remember(friends, activeFriendId) {
        friends.firstOrNull { it.id == activeFriendId } ?: friends.firstOrNull()
    }
    val displayCourses = remember(courses, activeFriend, viewingFriendOnly) {
        if (viewingFriendOnly && activeFriend != null) activeFriend.courses else courses
    }

    val customBgBitmap by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = scheduleBgImagePath
    ) {
        value = if (scheduleBgImagePath.isBlank()) null else {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val f = java.io.File(scheduleBgImagePath)
                    if (!f.exists()) return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.absolutePath, bounds)
                    var sample = 1
                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                    while (maxDim / sample > 1440) sample *= 2
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
                }.getOrNull()
            }
        }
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
    val todayIso = today.dayOfWeek.value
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
        SnutSheetDialog(
            title = "选择教学周",
            subtitle = "当前第 $currentTeachingWeek 周 · 正在查看第 $viewWeek 周",
            iconEmoji = "📅",
            onDismiss = { showWeekPickerDialog = false },
            footer = {
                if (viewWeek != currentTeachingWeek) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SnutSecondaryButton(
                            text = "回到本周",
                            onClick = {
                                showWeekPickerDialog = false
                                pagerScope.launch { pagerState.animateScrollToPage((currentTeachingWeek - 1).coerceIn(0, 24)) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SnutPrimaryButton(
                            text = "设第${viewWeek}周为本周",
                            onClick = {
                                onSetTeachingWeek(viewWeek)
                                showWeekPickerDialog = false
                            },
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }
            }
        ) {
            SnutSheetGroup {
                (1..25).chunked(5).forEach { rowWeeks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        rowWeeks.forEach { w ->
                            val isSelected = w == viewWeek
                            val isCur = w == currentTeachingWeek
                            Surface(
                                color = when {
                                    isSelected -> wpTokens.accent
                                    isCur -> wpTokens.accentSoft
                                    else -> wpTokens.cardBg
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    if (isCur && !isSelected) 1.dp else 0.6.dp,
                                    if (isCur || isSelected) wpTokens.accent.copy(alpha = 0.6f) else wpTokens.cardBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp)).clickable {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        showWeekPickerDialog = false
                                        pagerScope.launch { pagerState.animateScrollToPage((w - 1).coerceIn(0, 24)) }
                                    }
                            ) {
                                Text(
                                    text = if (isCur) "${w}*" else "$w",
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected || isCur) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = when {
                                        isSelected -> if (wpTokens.isDark) Color(0xFF082F49) else Color.White
                                        isCur -> wpTokens.accent
                                        else -> wpTokens.textPrimary
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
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
                            color = LocalSnutColors.current.accent
                        )
                        Text(
                            text = "最低 ${w.lowC}°C  /  最高 ${w.highC}°C",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalSnutColors.current.textPrimary
                        )
                        Text(
                            text = "相对湿度：${w.humidity}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalSnutColors.current.textSecondary
                        )
                        val time = remember(w.fetchedAt) {
                            java.text.SimpleDateFormat("M月d日 HH:mm", java.util.Locale.CHINA)
                                .format(java.util.Date(w.fetchedAt))
                        }
                        Text(
                            when {
                                updatingWeather -> "正在更新…"
                                weatherUnavailable -> "暂时无法更新 · 显示 $time 的天气"
                                else -> "$time 更新"
                            },
                            color = LocalSnutColors.current.textSecondary, fontSize = 12.sp
                        )
                    }
                } else {
                    Text(if (weatherUnavailable && !updatingWeather) "天气暂时不可用，请稍后重试" else "正在获取汉中·汉台区实时天气…", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                Button(enabled = !updatingWeather, onClick = onRefreshWeather) { Text(if (updatingWeather) "更新中…" else "刷新天气") }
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

    if (showFriendSheet) {
        FriendScheduleSheet(
            myCourses = courses,
            friends = friends,
            activeFriendId = activeFriendId,
            overlayEnabled = friendOverlayEnabled,
            viewingFriendOnly = viewingFriendOnly,
            currentWeek = currentTeachingWeek,
            isSummerSchedule = isSummerSchedule,
            onSelectFriend = { id ->
                activeFriendId = id
                scheduleStore.activeFriendScheduleId = id
                com.snut.assistant.widget.CourseCompactWidgetProvider.updateAllWidgets(scheduleContext)
            },
            onToggleOverlay = { enabled ->
                friendOverlayEnabled = enabled
                scheduleStore.friendOverlayEnabled = enabled
            },
            onToggleViewFriendOnly = { enabled ->
                viewingFriendOnly = enabled
            },
            onFriendsChanged = { updated ->
                friends = updated
                com.snut.assistant.widget.CourseCompactWidgetProvider.updateAllWidgets(scheduleContext)
            },
            onOpenLunchPicker = { showLunchPickerDialog = true },
            onDismiss = { showFriendSheet = false }
        )
    }

    showExamSeatDialog?.let { exam ->
        AlertDialog(
            onDismissRequest = { showExamSeatDialog = null },
            title = { Text("🎯 考场座位速查卡", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = exam.courseName,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = LocalSnutColors.current.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = exam.examTime.ifBlank { "时间待定" },
                        fontSize = 13.sp,
                        color = LocalSnutColors.current.textSecondary
                    )
                    Surface(
                        color = LocalSnutColors.current.accentSoft,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = exam.location.ifBlank { "考场待公布" },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = LocalSnutColors.current.accent
                            )
                            if (exam.seatNumber.isNotBlank()) {
                                Text(
                                    text = "${exam.seatNumber} 号座",
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Black,
                                    color = LocalSnutColors.current.accent,
                                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showExamSeatDialog = null }) { Text("知道了，祝考神附体") }
            }
        )
    }

    var nowMinutes by remember {
        val cal = Calendar.getInstance()
        mutableIntStateOf(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE))
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            val cal = Calendar.getInstance()
            nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        }
    }
    val todayCourses = remember(courses, currentTeachingWeek, todayIso) {
        courses
            .filter { it.dayOfWeek == todayIso && WeekUtils.isCourseActiveInWeek(it.weeksText, currentTeachingWeek) }
            .sortedBy { it.startSection }
    }
    val inProgressCourse = remember(todayCourses, nowMinutes, isSummerSchedule) {
        todayCourses.firstOrNull { c ->
            val s = SnutScheduleClock.slot(c.startSection, isSummerSchedule).startMinutesOfDay
            val e = SnutScheduleClock.slot(c.endSection, isSummerSchedule).endMinutesOfDay
            nowMinutes in s until e
        }
    }
    val todayRemaining = remember(todayCourses, nowMinutes, isSummerSchedule) {
        todayCourses.filter { SnutScheduleClock.slot(it.endSection, isSummerSchedule).endMinutesOfDay > nowMinutes }
    }
    val tomorrowFirstCourse = remember(courses, currentTeachingWeek, todayIso) {
        val tomorrowIso = if (todayIso == 7) 1 else todayIso + 1
        val tomorrowWeek = if (todayIso == 7) (currentTeachingWeek + 1).coerceAtMost(25) else currentTeachingWeek
        courses
            .filter { it.dayOfWeek == tomorrowIso && WeekUtils.isCourseActiveInWeek(it.weeksText, tomorrowWeek) }
            .minByOrNull { it.startSection }
    }
    val upcomingExamWithin14Days = remember(exams, today, nowMinutes, cachedIgnoredExamIds, cachedExamOverrides) {
        val now = System.currentTimeMillis()
        val ignored = cachedIgnoredExamIds
        val edits = cachedExamOverrides
        exams.filterNot { it.id in ignored }.mapNotNull {
            val exam = it.withExamOverride(edits)
            val time = com.snut.assistant.notification.ReminderScheduler.parseExamStartMillis(exam.examTime)
                ?: return@mapNotNull null
            if (time >= now) exam to time else null
        }.minByOrNull { it.second }?.let { (exam, time) ->
            val date = java.time.Instant.ofEpochMilli(time).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
            val days = java.time.temporal.ChronoUnit.DAYS.between(today, date).toInt()
            if (days in 0..14) exam to days else null
        }
    }

    var showScheduleRemindDialog by remember { mutableStateOf(false) }

    if (showScheduleRemindDialog) {
        val remStore = remember { SessionStore(scheduleContext) }
        val remScope = rememberCoroutineScope()
        val remTokens = LocalSnutColors.current
        var classMin by remember { mutableIntStateOf(remStore.classRemindMinutesBefore) }
        var persistentOn by remember { mutableStateOf(remStore.persistentNextClassNotice) }
        var liveIslandOn by remember { mutableStateOf(remStore.liveIslandEnabled) }
        var autoMuteOn by remember { mutableStateOf(remStore.autoMuteInClass) }
        var showCustomMin by remember { mutableStateOf(false) }
        var customMinText by remember { mutableStateOf(classMin.toString()) }

        SnutSheetDialog(
            title = "课表提醒与静音",
            subtitle = "全本地精准调度 · 课前提醒、常驻通知与自动静音",
            iconEmoji = "🔔",
            onDismiss = { showScheduleRemindDialog = false },
            footer = {
                SnutPrimaryButton(
                    text = "完成",
                    onClick = { showScheduleRemindDialog = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        ) {
            SnutSheetGroup(title = "课前提前提醒") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("当前提前时间", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = remTokens.textPrimary)
                    Text("提前 $classMin 分钟", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = remTokens.accent)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(10, 15, 20, 30).forEach { mins ->
                        val sel = classMin == mins
                        Surface(
                            color = if (sel) remTokens.accentSoft else remTokens.cardBg,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(if (sel) 1.dp else 0.6.dp, if (sel) remTokens.accent else remTokens.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp)).clickable {
                                    classMin = mins
                                    remStore.classRemindMinutesBefore = mins
                                    remScope.launch { com.snut.assistant.notification.ReminderScheduler.rescheduleAll(scheduleContext) }
                                }
                        ) {
                            Text(
                                text = "${mins}分",
                                fontSize = 12.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                color = if (sel) remTokens.accent else remTokens.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 7.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showCustomMin = !showCustomMin }) {
                        Text(if (showCustomMin) "收起自定义" else "自定义分钟数", fontSize = 12.sp)
                    }
                    if (showCustomMin) {
                        OutlinedTextField(
                            value = customMinText,
                            onValueChange = { customMinText = it.filter { ch -> ch.isDigit() }.take(3) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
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
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text("应用", fontSize = 12.sp) }
                    }
                }
            }

            SnutSheetGroup(title = "智能辅助") {
                if (com.snut.assistant.notification.PersistentNextClassNotifier.isLiveUpdatesSupported()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🏝️ 实况胶囊 / 灵动岛",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = remTokens.textPrimary
                            )
                            Text(
                                text = "课程、课间与快递动态显示，可优先提醒考试和作业",
                                fontSize = 11.sp,
                                color = remTokens.textSecondary
                            )
                        }
                        Switch(
                            checked = liveIslandOn,
                            onCheckedChange = { enabled ->
                                liveIslandOn = enabled
                                remStore.liveIslandEnabled = enabled
                                com.snut.assistant.notification.PersistentNextClassNotifier.syncFromDb(scheduleContext)
                            }
                        )
                    }
                    if (liveIslandOn) {
                        LiveOptions(remStore) { com.snut.assistant.notification.PersistentNextClassNotifier.syncFromDb(scheduleContext) }
                        val liveAllowed = com.snut.assistant.notification.PersistentNextClassNotifier.canPostLiveUpdates(scheduleContext)
                        Surface(
                            color = if (liveAllowed) Color(0x1A16A34A) else remTokens.accentSoft,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    com.snut.assistant.notification.PersistentNextClassNotifier.openLiveUpdatesSettings(scheduleContext)
                                }
                        ) {
                            Text(
                                text = if (liveAllowed) {
                                    "🏝️ 实况胶囊（Live Updates）权限已就绪 · 点击管理 ›"
                                } else {
                                    "🏝️ 点此开启「实况更新 / 灵动胶囊」权限，让课程与快递直接上岛 ›"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (liveAllowed) Color(0xFF15803D) else remTokens.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(remTokens.divider))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "📌 通知栏常驻「下一节课 + 快递」",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = remTokens.textPrimary
                        )
                        Text(
                            text = "下拉通知栏静音常驻查看下节教室、待办与取件码（不上岛）",
                            fontSize = 11.sp,
                            color = remTokens.textSecondary
                        )
                    }
                    Switch(
                        checked = persistentOn,
                        onCheckedChange = { enabled ->
                            persistentOn = enabled
                            remStore.persistentNextClassNotice = enabled
                            com.snut.assistant.notification.PersistentNextClassNotifier.syncFromDb(scheduleContext)
                        }
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(remTokens.divider))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🔇 上课自动静音 · 下课自动恢复", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = remTokens.textPrimary)
                        Text("课前 2 分钟自动切震动防社死，下课铃响自动恢复", fontSize = 11.sp, color = remTokens.textSecondary)
                    }
                    Switch(
                        checked = autoMuteOn,
                        onCheckedChange = { enabled ->
                            autoMuteOn = enabled
                            remStore.autoMuteInClass = enabled
                            remScope.launch {
                                com.snut.assistant.notification.ReminderScheduler.scheduleAutoMuteAlarms(scheduleContext, courses, remStore)
                            }
                            if (enabled) {
                                val nm = scheduleContext.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
                                if (nm != null && !nm.isNotificationPolicyAccessGranted) {
                                    runCatching {
                                        scheduleContext.startActivity(
                                            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    val tokens = LocalSnutColors.current
    val shortDays = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val tileTextColors = tokens.courseAccentPalette
    val tileBgColors = tokens.courseBgPalette
    var showQuickActionsSheet by remember { mutableStateOf(false) }
    var focusGrid by remember { mutableStateOf(scheduleStore.focusSchedule) }
    var scheduleCompactMode by remember { mutableStateOf(SessionStore(scheduleContext).scheduleCompactMode) }
    // Aggregate total & completed class sessions (节/次) across all rooms/time slots sharing the same course name
    val unifiedCourseSessionsByName = remember(displayCourses, currentTeachingWeek, todayIso, nowMinutes, isSummerSchedule) {
        displayCourses.groupBy { it.name.trim() }.mapValues { (_, list) ->
            // Deduplicate by (week, dayOfWeek, startSection) -> endMinutes
            val sessions = linkedMapOf<Triple<Int, Int, Int>, Int>()
            for (c in list) {
                val endMin = SnutScheduleClock.slot(c.endSection, isSummerSchedule).endMinutesOfDay
                for (w in 1..25) {
                    if (WeekUtils.isCourseActiveInWeek(c.weeksText, w)) {
                        val key = Triple(w, c.dayOfWeek, c.startSection)
                        val prev = sessions[key]
                        if (prev == null || endMin > prev) sessions[key] = endMin
                    }
                }
            }
            val total = sessions.size
            val done = sessions.entries.count { (k, endMin) ->
                val (w, d, _) = k
                w < currentTeachingWeek ||
                    (w == currentTeachingWeek && (d < todayIso || (d == todayIso && nowMinutes >= endMin)))
            }
            done to total
        }
    }

    if (showQuickActionsSheet) {
        val friendLiveForSheet = remember(activeFriend, currentTeachingWeek, isSummerSchedule, nowMinutes) {
            activeFriend?.let { FriendScheduleStore.computeLiveStatus(it, currentTeachingWeek, isSummerSchedule) }
        }
        com.snut.assistant.ui.SnutSheetDialog(
            title = "课表菜单",
            subtitle = "切换页面布局模式与常用课表工具",
            onDismiss = { showQuickActionsSheet = false }
        ) {
            // Mode Switcher: Compact Mode vs Classic Mode
            com.snut.assistant.ui.SnutSheetGroup(title = "课表界面模式") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = if (scheduleCompactMode) tokens.accent else tokens.cardBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, if (scheduleCompactMode) tokens.accent else tokens.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp)).clickable {
                                scheduleCompactMode = true
                                SessionStore(scheduleContext).scheduleCompactMode = true
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "✨ 简洁模式",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (scheduleCompactMode) Color.White else tokens.textPrimary
                            )
                            Text(
                                text = "功能折叠，视野最大",
                                fontSize = 10.sp,
                                color = if (scheduleCompactMode) Color.White.copy(alpha = 0.85f) else tokens.textSecondary
                            )
                        }
                    }
                    Surface(
                        color = if (!scheduleCompactMode) tokens.accent else tokens.cardBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.8.dp, if (!scheduleCompactMode) tokens.accent else tokens.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp)).clickable {
                                scheduleCompactMode = false
                                SessionStore(scheduleContext).scheduleCompactMode = false
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "📋 原模式",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (!scheduleCompactMode) Color.White else tokens.textPrimary
                            )
                            Text(
                                text = "常驻快捷栏与悬浮按钮",
                                fontSize = 10.sp,
                                color = if (!scheduleCompactMode) Color.White.copy(alpha = 0.85f) else tokens.textSecondary
                            )
                        }
                    }
                }
            }

            val quickItems = listOf(
                Triple("💕", "TA 课表", when {
                    activeFriend == null -> "扫码互传 · 同屏叠加"
                    friendLiveForSheet?.isFreeNow == true -> "${activeFriend.emoji}${activeFriend.name} 此刻没课"
                    else -> "${activeFriend.emoji}${activeFriend.name} 正在上课"
                }) to { showQuickActionsSheet = false; showFriendSheet = true },
                Triple("🔔", "提醒与静音", "课前提醒 · 上课自动静音") to { showQuickActionsSheet = false; showScheduleRemindDialog = true },
                Triple("🎨", "壁纸与外观", "自定义背景 · 透明度") to { showQuickActionsSheet = false; showAppearanceDialog = true },
                Triple("📤", "导入/出", "二维码 · 高清长图 · 日历") to { showQuickActionsSheet = false; showShareCalendarDialog = true },
                Triple("📌", "桌面小部件", "5 款深浅色小部件一键加") to { showQuickActionsSheet = false; showWidgetPinDialog = true },
                Triple("🍜", "今天吃什么", "随机转盘解决选择困难") to { showQuickActionsSheet = false; showLunchPickerDialog = true },
                Triple("🪙", "幸运硬币", "犹豫不决抛一枚硬币") to { showQuickActionsSheet = false; showCoinFlipDialog = true }
            )
            quickItems.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { (meta, action) ->
                        val (emoji, title, sub) = meta
                        Surface(
                            color = tokens.surfaceMuted,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.7.dp, tokens.cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp)).clickable {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    action()
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(emoji, fontSize = 15.sp)
                                    Text(
                                        text = title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = sub,
                                    fontSize = 10.5.sp,
                                    color = tokens.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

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
            unifiedSessionProgress = unifiedCourseSessionsByName[target.name.trim()],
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

    val visibleCourses = remember(displayCourses, viewWeek, filterByWeek) {
        if (!filterByWeek) displayCourses
        else displayCourses.filter { WeekUtils.isCourseActiveInWeek(it.weeksText, viewWeek) }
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
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onSetTeachingWeek(viewWeek) }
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
                // Current conditions; daily highs are in the weekday header
                Surface(
                    color = tokens.cardBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.7.dp, tokens.cardBorder),
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                        showWeatherDialog = true
                    }
                ) {
                    Text(
                        text = if (weather != null) {
                            "${weather.temperatureC}° · ${weather.conditionText}"
                        } else {
                            "汉台天气"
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
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { showWeekPickerDialog = true }
                ) {
                    Text(
                        text = "选周",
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
                Surface(
                    color = tokens.accentSoft,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.7.dp, tokens.accent.copy(alpha = 0.4f)),
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable(enabled = !isSyncing) { onSyncNow() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "刷新课表",
                            modifier = Modifier.size(13.dp),
                            tint = tokens.accent
                        )
                        Text(
                            text = if (isSyncing) "刷新中" else "刷新",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = tokens.accent
                        )
                    }
                }
            }
        }

        // 2. Cloud resident banner (configured in version.json, supports emoji) + Daily Quote right below
        val effectiveCloudBanner = cloudBannerText.ifBlank {
            if (BuildConfig.DEBUG) "✨ 期末复习加油！祝各位同学逢考必过 💯" else ""
        }
        if (!focusGrid && effectiveCloudBanner.isNotBlank()) {
            Text(
                text = effectiveCloudBanner,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = tokens.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 1.dp)
            )
        }
        if (!scheduleCompactMode && !focusGrid) DailyQuoteStrip()

        // 3. Context-Aware Dynamic Hero Card (In-Class Progress / Countdown / Early-8 Alert / Exam Seat)
        val nextCourse = todayRemaining.firstOrNull { it != inProgressCourse }
        val restDay = courses.isNotEmpty() && todayCourses.isEmpty()
        if (!focusGrid || courses.isEmpty()) Surface(
            color = if (!restDay) tokens.cardBg else if (tokens.isDark) Color(0xFF123937) else Color(0xFFE5F8F1),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                width = if (inProgressCourse != null) 1.dp else 0.7.dp,
                color = if (inProgressCourse != null) tokens.accent.copy(alpha = 0.5f) else tokens.cardBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp)).clickable {
                    if (inProgressCourse == null && todayRemaining.isEmpty() && upcomingExamWithin14Days != null) {
                        showExamSeatDialog = upcomingExamWithin14Days.first
                    } else {
                        showScheduleRemindDialog = true
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when {
                            inProgressCourse != null -> {
                                val sMin = SnutScheduleClock.slot(inProgressCourse.startSection, isSummerSchedule).startMinutesOfDay
                                val eSlot = SnutScheduleClock.slot(inProgressCourse.endSection, isSummerSchedule)
                                val leftMin = (eSlot.endMinutesOfDay - nowMinutes).coerceAtLeast(1)
                                Surface(
                                    color = tokens.accent,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "上课中",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (tokens.isDark) Color(0xFF082F49) else Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${inProgressCourse.name} · 距下课 ${leftMin} 分钟",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subtitle = if (nextCourse != null && nextCourse.location.isNotBlank() && nextCourse.location != inProgressCourse.location) {
                                        "下节转场 → ${nextCourse.location}（${SnutScheduleClock.slot(nextCourse.startSection, isSummerSchedule).startText}）"
                                    } else {
                                        "当前教室：${inProgressCourse.location.ifBlank { "未标" }}（${eSlot.endText} 下课）"
                                    }
                                    Text(
                                        text = subtitle,
                                        fontSize = 10.sp,
                                        color = tokens.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            nextCourse != null -> {
                                val sSlot = SnutScheduleClock.slot(nextCourse.startSection, isSummerSchedule)
                                val waitMin = (sSlot.startMinutesOfDay - nowMinutes).coerceAtLeast(1)
                                Surface(
                                    color = tokens.accentSoft,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (waitMin <= 60) "${waitMin}分钟后" else "下一节",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.accent,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = nextCourse.name,
                                        fontSize = 15.sp,
                                        lineHeight = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOf(sSlot.startText, nextCourse.location,
                                            "第${nextCourse.startSection}–${nextCourse.endSection}节")
                                            .filter { it.isNotBlank() }.joinToString(" · "),
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = tokens.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            else -> {
                                val hasTomorrowEarly8 = tomorrowFirstCourse != null && tomorrowFirstCourse.startSection <= 2
                                Surface(
                                    color = if (hasTomorrowEarly8) Color(0xFFF59E0B).copy(alpha = 0.16f)
                                    else if (tokens.isDark) Color(0x2810B981) else Color(0xFFECFDF5),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (restDay) "无课日" else if (hasTomorrowEarly8) "早八预警" else "已完结",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasTomorrowEarly8) Color(0xFFD97706)
                                        else if (tokens.isDark) Color(0xFF6EE7B7) else Color(0xFF059669),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    val headline = when {
                                        restDay -> if (hasTomorrowEarly8) "今天休息，明早有课" else "今天没有排课，自由安排"
                                        hasTomorrowEarly8 -> "明早 08:00 有早八 · 别忘定闹钟"
                                        tomorrowFirstCourse != null -> "今日已完结 · 明早无早八"
                                        todayCourses.isNotEmpty() -> "今日 ${todayCourses.size} 节课已完结 🎉"
                                        else -> "今日无课 🎉 · 长按课程可拖动调课"
                                    }
                                    Text(
                                        text = headline,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (upcomingExamWithin14Days != null) {
                                        val (ex, daysLeft) = upcomingExamWithin14Days
                                        val clockRange = Regex("""\d{1,2}[:：]\d{2}(?:\s*[-~～至]\s*\d{1,2}[:：]\d{2})?""")
                                            .find(ex.examTime)?.value
                                            ?.replace('：', ':')
                                            ?.replace(Regex("""\s+"""), "")
                                            .orEmpty()
                                        val dayLabel = when (daysLeft) {
                                            0 -> "今天"
                                            1 -> "明天"
                                            2 -> "后天"
                                            else -> "${daysLeft}天后"
                                        }
                                        val timeHint = if (clockRange.isNotBlank()) " $clockRange" else ""
                                        val cleanSeat = ex.seatNumber.trim().takeIf { it.isNotBlank() && !it.contains("未安排") }
                                        val seatHint = if (cleanSeat != null) " · ${cleanSeat}号座" else ""
                                        Text(
                                            text = "🎯 ${dayLabel}${timeHint} 考《${ex.courseName}》$seatHint",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFE11D48),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else if (tomorrowFirstCourse != null) {
                                        val startStr = SnutScheduleClock.slot(tomorrowFirstCourse.startSection, isSummerSchedule).startText
                                        val locStr = if (tomorrowFirstCourse.location.isNotBlank()) " · ${tomorrowFirstCourse.location}" else ""
                                        Text(
                                            text = "明早首节 $startStr《${tomorrowFirstCourse.name}》$locStr",
                                            fontSize = 10.5.sp,
                                            color = if (hasTomorrowEarly8) Color(0xFFD97706) else tokens.accent,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else if (todayCourses.isNotEmpty()) {
                                        Text(
                                            text = "明天全天无课，安心睡懒觉",
                                            fontSize = 10.5.sp,
                                            color = tokens.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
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
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            filterByWeek = !filterByWeek
                        }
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

                // Live progress bar while a class is currently in progress
                if (inProgressCourse != null) {
                    val sMin = SnutScheduleClock.slot(inProgressCourse.startSection, isSummerSchedule).startMinutesOfDay
                    val eMin = SnutScheduleClock.slot(inProgressCourse.endSection, isSummerSchedule).endMinutesOfDay
                    val progress = ((nowMinutes - sMin).toFloat() / (eMin - sMin).coerceAtLeast(1)).coerceIn(0.03f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        color = tokens.accent,
                        trackColor = tokens.surfaceMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        // Classic mode: show 4-button top quick-action row; Compact mode: only show thin TA live strip if a friend is saved
        val friendLive = remember(activeFriend, currentTeachingWeek, isSummerSchedule, nowMinutes) {
            activeFriend?.let { FriendScheduleStore.computeLiveStatus(it, currentTeachingWeek, isSummerSchedule) }
        }
        if (!scheduleCompactMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val isFree = activeFriend != null && friendLive?.isFreeNow == true
                Surface(
                    color = if (isFree) {
                        if (tokens.isDark) Color(0x2810B981) else Color(0xFFECFDF5)
                    } else {
                        if (tokens.isDark) Color(0x28F43F5E) else Color(0xFFFFF1F2)
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        0.8.dp,
                        if (isFree) Color(0xFF10B981).copy(alpha = 0.45f) else Color(0xFFF43F5E).copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .weight(1.25f)
                        .clip(RoundedCornerShape(10.dp)).clickable {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            showFriendSheet = true
                        }
                ) {
                    val label = when {
                        activeFriend == null -> "💕 TA课表"
                        friendLive?.isFreeNow == true -> "${activeFriend.emoji}${activeFriend.name} 没课"
                        else -> "${activeFriend.emoji}${activeFriend.name} 上课中"
                    }
                    Text(
                        text = label,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isFree) Color(0xFF059669) else Color(0xFFE11D48),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp)
                    )
                }
                Surface(
                    color = if (tokens.isDark) Color(0x2838BDF8) else Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, if (tokens.isDark) Color(0x5538BDF8) else Color(0xFFBFDBFE)),
                    modifier = Modifier
                        .weight(0.95f)
                        .clip(RoundedCornerShape(10.dp)).clickable { showWidgetPinDialog = true }
                ) {
                    Text(
                        text = "📌 小部件",
                        fontSize = 10.5.sp,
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
                        .weight(1.0f)
                        .clip(RoundedCornerShape(10.dp)).clickable { showLunchPickerDialog = true }
                ) {
                    Text(
                        text = "🍜 吃什么",
                        fontSize = 10.5.sp,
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
                        .weight(0.85f)
                        .clip(RoundedCornerShape(10.dp)).clickable { showCoinFlipDialog = true }
                ) {
                    Text(
                        text = "🪙 硬币",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (tokens.isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp)
                    )
                }
            }
        } else if (activeFriend != null && !viewingFriendOnly) {
            val isFree = friendLive?.isFreeNow == true
            Surface(
                color = if (isFree) {
                    if (tokens.isDark) Color(0x2410B981) else Color(0xFFECFDF5)
                } else {
                    if (tokens.isDark) Color(0x24F43F5E) else Color(0xFFFFF1F2)
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    0.7.dp,
                    if (isFree) Color(0xFF10B981).copy(alpha = 0.4f) else Color(0xFFF43F5E).copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(10.dp)).clickable { showFriendSheet = true }
            ) {
                Text(
                    text = if (isFree) "${activeFriend.emoji} ${activeFriend.name} 此刻没课 · 点此查看共同空档或叠加" else "${activeFriend.emoji} ${activeFriend.name} 正在上课 · 点此查看 TA 课表",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isFree) Color(0xFF059669) else Color(0xFFE11D48),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 4.5.dp, horizontal = 8.dp)
                )
            }
        }

        if (viewingFriendOnly && activeFriend != null) {
            Surface(
                color = Color(0xFFF43F5E).copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(10.dp)).clickable { viewingFriendOnly = false }
            ) {
                Text(
                    text = "👀 正在浏览 ${activeFriend.emoji} ${activeFriend.name} 的课表 · 点此切回我的课表",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE11D48),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 8.dp)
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
                customBgBitmap?.let { bgBmp ->
                    Image(
                        bitmap = bgBmp,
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
            val tileShape = remember { RoundedCornerShape(9.dp) }
            @Suppress("DEPRECATION")
            @OptIn(ExperimentalFoundationApi::class)
            CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scheduleBoundaryConn)
            ) { pageIdx ->
            val animatedWeek = pageIdx + 1
            val animatedVisibleCourses = remember(displayCourses, animatedWeek, filterByWeek) {
                if (filterByWeek) displayCourses.filter { WeekUtils.isCourseActiveInWeek(it.weeksText, animatedWeek) }
                else displayCourses
            }
            val animatedFriendOverlayCourses = remember(activeFriend, friendOverlayEnabled, viewingFriendOnly, animatedWeek, filterByWeek) {
                if (!friendOverlayEnabled || viewingFriendOnly || activeFriend == null) emptyList()
                else if (filterByWeek) activeFriend.courses.filter { WeekUtils.isCourseActiveInWeek(it.weeksText, animatedWeek) }
                else activeFriend.courses
            }
            val maxSections = maxOf(10, animatedVisibleCourses.maxOfOrNull { it.endSection } ?: 0,
                animatedFriendOverlayCourses.maxOfOrNull { it.endSection } ?: 0).coerceAtMost(12)
            Column(modifier = Modifier.fillMaxSize()) {
                // Weekday header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tokens.gridHeaderBg)
                        .padding(horizontal = 2.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.width(timeColWidth),
                        horizontalAlignment = Alignment.CenterHorizontally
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
                        Text(if (focusGrid) "还原" else "放大", color = tokens.accent, fontSize = 10.sp,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .background(tokens.accentSoft).clickable {
                                    focusGrid = !focusGrid
                                    scheduleStore.focusSchedule = focusGrid
                                }.padding(vertical = 6.dp))
                    }
                    shortDays.forEachIndexed { idx, label ->
                        val date = CalendarExportHelper.dateForWeekAndDay(currentTeachingWeek, animatedWeek, idx + 1, today)
                        ScheduleDayHeader(
                            label, date, date == today, weather?.daily?.get(date),
                            displayCourses, animatedWeek, isSummerSchedule, nowMinutes,
                            if (viewingFriendOnly) activeFriend?.name else null
                        )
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
                    val progressStyle = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.8.sp, lineHeight = 11.5.sp, letterSpacing = 0.sp,
                        fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"
                    )
                    val rowHeight = maxOf(46.dp, (maxHeight - navClearance) / maxSections) * gridZoom
                    val colWidthPx = with(density) { colWidth.toPx() }
                    val rowHeightPx = with(density) { rowHeight.toPx() }
                    val totalHeight = rowHeight * maxSections + navClearance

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
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = tokens.textSecondary.copy(alpha = 0.82f)
                                    )
                                    Text(
                                        text = "$sec",
                                        fontSize = 12.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = slot.endText,
                                        fontSize = 7.5.sp,
                                        lineHeight = 9.sp,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = tokens.textSecondary.copy(alpha = 0.82f)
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

                        // Friend overlay ghost tiles (only in slots not occupied by my courses, matching main tile layout)
                        val myOccupiedSlots = remember(animatedVisibleCourses) {
                            val set = mutableSetOf<Pair<Int, Int>>()
                            animatedVisibleCourses.forEach { c ->
                                for (s in c.startSection..c.endSection) set.add(c.dayOfWeek to s)
                            }
                            set
                        }
                        if (animatedFriendOverlayCourses.isNotEmpty() && activeFriend != null) {
                            val roseAccent = friendTint(scheduleContext, activeFriend.id, tokens.isDark)
                            val roseFill = androidx.compose.ui.graphics.lerp(tokens.cardBg, roseAccent, 0.15f)
                            for (fc in animatedFriendOverlayCourses) {
                                val overlapsMine = (fc.startSection..fc.endSection).any { (fc.dayOfWeek to it) in myOccupiedSlots }
                                if (overlapsMine) continue
                                val fDayIdx = (fc.dayOfWeek - 1).coerceIn(0, 6)
                                val fStartIdx = (fc.startSection - 1).coerceIn(0, maxSections - 1)
                                val fSpan = (fc.endSection - fc.startSection + 1).coerceIn(1, maxSections - fStartIdx)
                                Box(
                                    modifier = Modifier
                                        .zIndex(0.5f)
                                        .offset(x = timeColWidth + colWidth * fDayIdx, y = rowHeight * fStartIdx)
                                        .width(colWidth)
                                        .height(rowHeight * fSpan)
                                        .padding(1.5.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(roseFill.copy(alpha = (scheduleCardAlpha * 0.92f).coerceIn(0.45f, 0.95f)))
                                        .border(0.85.dp, roseAccent.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                                        .clickable { showFriendSheet = true }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .fillMaxHeight()
                                            .width(2.5.dp)
                                            .background(roseAccent.copy(alpha = 0.7f))
                                    )
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(start = 5.dp, end = 3.dp, top = 3.dp, bottom = 3.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = "${activeFriend.emoji}${fc.name}",
                                                fontSize = 9.sp,
                                                lineHeight = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (tokens.isDark) Color(0xFFFFE4E6) else Color(0xFF881337),
                                                maxLines = if (fSpan >= 2) 3 else 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (fc.teacher.isNotBlank() && fSpan >= 2) {
                                                Text(
                                                    text = fc.teacher,
                                                    fontSize = 8.sp,
                                                    lineHeight = 9.5.sp,
                                                    color = roseAccent.copy(alpha = 0.78f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (fc.location.isNotBlank()) {
                                            Surface(
                                                color = if (tokens.isDark) Color(0x550A0F1E) else Color.White.copy(alpha = 0.88f),
                                                shape = RoundedCornerShape(5.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = fc.location,
                                                    fontSize = 8.5.sp,
                                                    lineHeight = 10.sp,
                                                    color = roseAccent,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Course tiles (tap to edit, long-press + drag to reschedule!)
                        val slotGroups = remember(animatedVisibleCourses) {
                            animatedVisibleCourses.groupBy { it.dayOfWeek to it.startSection }
                        }
                        for ((_, slotCourses) in slotGroups) {
                            val course = slotCourses.first()
                            val extraCount = slotCourses.size - 1
                            val dayIdx = (course.dayOfWeek - 1).coerceIn(0, 6)
                            val startIdx = (course.startSection - 1).coerceIn(0, maxSections - 1)
                            val span = (course.endSection - course.startSection + 1).coerceIn(1, maxSections - startIdx)
                            val colorIdx = kotlin.math.abs(course.name.hashCode() % tileTextColors.size)
                            val accent = tileTextColors[colorIdx]
                            val fill = androidx.compose.ui.graphics.lerp(tileBgColors[colorIdx], tokens.cardBg, 0.12f)
                            val isBeingDragged = draggingCourse?.id == course.id &&
                                draggingCourse?.dayOfWeek == course.dayOfWeek &&
                                draggingCourse?.startSection == course.startSection
                            val isTodayTile = isCurrentWeekPage && course.dayOfWeek == todayIso && !viewingFriendOnly
                            val cStartMin = SnutScheduleClock.slot(course.startSection, isSummerSchedule).startMinutesOfDay
                            val cEndMin = SnutScheduleClock.slot(course.endSection, isSummerSchedule).endMinutesOfDay
                            val isLiveNow = isTodayTile && nowMinutes in cStartMin until cEndMin
                            val isFinishedToday = isTodayTile && nowMinutes >= cEndMin
                            val liveProgress = if (isLiveNow) {
                                ((nowMinutes - cStartMin).toFloat() / (cEndMin - cStartMin).coerceAtLeast(1)).coerceIn(0.05f, 1f)
                            } else 0f
                            val tileBgColor = fill.copy(alpha = scheduleCardAlpha.coerceIn(0.35f, 1f))

                            Box(
                                modifier = Modifier
                                    .zIndex(if (isBeingDragged) 10f else if (isLiveNow) 3f else 1f)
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
                                        } else if (isFinishedToday) {
                                            alpha = 0.72f
                                        }
                                    }
                                    .clip(tileShape)
                                    .background(tileBgColor)
                                    .border(
                                        width = when {
                                            isBeingDragged -> 1.6.dp
                                            isLiveNow -> 1.6.dp
                                            else -> 0.7.dp
                                        },
                                        color = when {
                                            isBeingDragged -> tokens.accent
                                            isLiveNow -> tokens.accent
                                            else -> accent.copy(alpha = 0.16f)
                                        },
                                        shape = tileShape
                                    )
                                    .clickable {
                                        if (!viewingFriendOnly) editingCourse = course
                                    }
                                    .pointerInput(course.id, course.dayOfWeek, course.startSection, colWidthPx, rowHeightPx, viewingFriendOnly) {
                                        if (viewingFriendOnly) return@pointerInput
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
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
                                val (sessionsDone, sessionsTotal) = unifiedCourseSessionsByName[course.name.trim()] ?: (0 to 0)
                                // Sleek left accent bar (micro-gloss card depth, zero blur cost)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .fillMaxHeight()
                                        .width(2.5.dp)
                                        .background(accent.copy(alpha = if (isLiveNow) 0.95f else 0.40f))
                                )
                                // Bottom progress bar ONLY for the live class currently in session (semester progress shown as text inside card)
                                if (isLiveNow) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth(liveProgress)
                                            .height(2.5.dp)
                                            .background(tokens.accent)
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 5.dp, end = 3.dp, top = 3.dp, bottom = 3.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val tight = rowHeight * span < 84.dp
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = course.name,
                                            fontSize = 9.5.sp,
                                            lineHeight = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (tokens.isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                                            maxLines = if (tight) 2 else 3,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = if (hwBadgeCount > 0) Modifier.padding(end = 13.dp) else Modifier
                                        )
                                        if (course.teacher.isNotBlank() && span >= 2 && !tight) {
                                            Text(
                                                text = course.teacher,
                                                fontSize = 8.5.sp,
                                                lineHeight = 9.5.sp,
                                                color = if (tokens.isDark) Color(0xFFCBD5E1) else Color(0xFF475569),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (sessionsTotal > 0 && span >= 2) {
                                        val complete = sessionsDone >= sessionsTotal
                                        val label = if (complete) "结课" else "$sessionsDone/${sessionsTotal}节"
                                        Text(
                                            text = label,
                                            style = progressStyle,
                                            fontSize = if (label.length >= 6) 8.sp else 8.8.sp,
                                            color = if (!complete) accent else if (tokens.isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 1.dp)
                                        )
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
                                                        maxLines = if (tight) 1 else 2,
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
            // Three stacked circular floating buttons; automatically lift above the session-expired banner!
            val fabBottomOffset by animateDpAsState(
                targetValue = navClearance + if (snutSessionExpired) 62.dp else 0.dp,
                label = "scheduleFabOffset"
            )
            // Floating bottom-right controls: Compact mode shows single "☰ 菜单", Classic mode shows 提醒/壁纸/导出 + 菜单
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = fabBottomOffset),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!scheduleCompactMode) {
                    Surface(
                        color = if (tokens.isDark) Color(0xE61A2640) else Color.White.copy(alpha = 0.94f),
                        shape = CircleShape,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, if (tokens.isDark) Color(0x55F59E0B) else Color(0xFFFDE68A)),
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape).clickable { showScheduleRemindDialog = true }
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
                            .clip(CircleShape).clickable { showAppearanceDialog = true }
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
                            .clip(CircleShape).clickable { showShareCalendarDialog = true }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("📤", fontSize = 15.sp, lineHeight = 16.sp)
                            Text(
                                text = "导入/出",
                                fontSize = 8.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = tokens.accent
                            )
                        }
                    }
                }
                Surface(
                    color = if (tokens.isDark) Color(0xEB1A2640) else Color.White.copy(alpha = 0.95f),
                    shape = CircleShape,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape).clickable {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            showQuickActionsSheet = true
                        }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("☰", fontSize = 14.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, color = tokens.accent)
                        Text(
                            text = "菜单",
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
    unifiedSessionProgress: Pair<Int, Int>? = null,
    onDismiss: () -> Unit,
    onSave: (CourseEntity) -> Unit,
    onDelete: (() -> Unit)?,
    onAddToCalendar: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(initial.name) }
    var teacher by remember { mutableStateOf(initial.teacher) }
    var location by remember { mutableStateOf(initial.location) }
    var dayOfWeek by remember { mutableIntStateOf(initial.dayOfWeek) }
    var startSec by remember { mutableIntStateOf(initial.startSection.coerceIn(1, 12)) }
    var endSec by remember { mutableIntStateOf(initial.endSection.coerceIn(startSec, 12)) }
    val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")
    val editorContext = LocalContext.current
    val editorTokens = LocalSnutColors.current
    val currentWeek = remember { SessionStore(editorContext).currentTeachingWeek }
    var selectedWeeks by remember {
        val parsed = (1..20).filter { w -> WeekUtils.isCourseActiveInWeek(initial.weeksText, w) }.toSet()
        mutableStateOf(parsed.ifEmpty { (1..16).toSet() })
    }
    val formattedWeeksText = remember(selectedWeeks) {
        formatWeeksSetCompact(selectedWeeks)
    }
    val (doneSessions, totalSessions) = remember(selectedWeeks, unifiedSessionProgress, initial.id, currentWeek) {
        if (initial.id > 0L && unifiedSessionProgress != null && unifiedSessionProgress.second > 0) {
            unifiedSessionProgress
        } else {
            selectedWeeks.count { it < currentWeek } to selectedWeeks.size
        }
    }

    com.snut.assistant.ui.SnutSheetDialog(
        title = if (initial.id > 0L) "编辑课程" else "添加课程",
        subtitle = if (initial.id > 0L) "调整上课时间、地点与教学周次" else "手动添加一门自定义课程到课表",
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onDelete != null) {
                    Surface(
                        color = if (editorTokens.isDark) Color(0x33EF4444) else Color(0xFFFEE2E2),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp)).clickable { onDelete() }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "删除",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (editorTokens.isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                            )
                        }
                    }
                }
                if (onAddToCalendar != null) {
                    Surface(
                        color = editorTokens.surfaceMuted,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.7.dp, editorTokens.cardBorder),
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp)).clickable { onAddToCalendar() }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "📅 日历",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = editorTokens.textPrimary
                            )
                        }
                    }
                }
                com.snut.assistant.ui.SnutPrimaryButton(
                    text = "保存课程",
                    enabled = name.isNotBlank() && selectedWeeks.isNotEmpty(),
                    onClick = {
                        val s = startSec.coerceIn(1, 12)
                        val e = endSec.coerceIn(s, 12)
                        onSave(
                            initial.copy(
                                name = name.trim(),
                                teacher = teacher.trim(),
                                location = location.trim(),
                                dayOfWeek = dayOfWeek,
                                startSection = s,
                                endSection = e,
                                weeksText = formattedWeeksText.ifBlank { "1-16周" }
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    ) {
        if (initial.id > 0L && totalSessions > 0) {
            val remainS = (totalSessions - doneSessions).coerceAtLeast(0)
            val pct = (doneSessions.toFloat() / totalSessions.toFloat()).coerceIn(0f, 1f)
            Surface(
                color = if (remainS == 0) {
                    if (editorTokens.isDark) Color(0x2810B981) else Color(0xFFECFDF5)
                } else {
                    editorTokens.accentSoft
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    0.7.dp,
                    if (remainS == 0) Color(0xFF10B981).copy(alpha = 0.45f) else editorTokens.accent.copy(alpha = 0.3f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "结课进度  $doneSessions / $totalSessions 节",
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = editorTokens.textPrimary
                        )
                        Text(
                            text = if (remainS == 0) "🎉 已结课" else "剩 $remainS 节",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (remainS == 0) {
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
                        color = if (remainS == 0) Color(0xFF10B981) else editorTokens.accent,
                        trackColor = if (editorTokens.isDark) Color(0x33FFFFFF) else Color(0x22000000)
                    )
                }
            }
        }
        if (pendingAssignments.isNotEmpty()) {
            Surface(
                color = if (editorTokens.isDark) Color(0x29EF4444) else Color(0xFFFEF2F2),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.7.dp, Color(0xFFEF4444).copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        text = "🔴 该课有 ${pendingAssignments.size} 项待交学习通作业",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (editorTokens.isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    pendingAssignments.take(3).forEach { hw ->
                        val dlHint = hw.deadlineText.ifBlank { "见作业页" }
                        Text(
                            text = "• ${hw.title}（$dlHint）",
                            fontSize = 11.sp,
                            color = if (editorTokens.isDark) Color(0xFFFECACA) else Color(0xFF7F1D1D),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Group 1: Course Info
        com.snut.assistant.ui.SnutSheetGroup(title = "基本信息") {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("课程名称（必填）") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("上课地点") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("任课教师") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Group 2: Day & Section
        com.snut.assistant.ui.SnutSheetGroup(title = "上课时间") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                dayNames.forEachIndexed { idx, d ->
                    val day = idx + 1
                    val selected = dayOfWeek == day
                    Surface(
                        color = if (selected) editorTokens.accent else editorTokens.surfaceMuted,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp)).clickable { dayOfWeek = day }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "周$d",
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else editorTokens.textPrimary
                            )
                        }
                    }
                }
            }
            // Quick 2-section presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8, 9 to 10).forEach { (s, e) ->
                    val active = startSec == s && endSec == e
                    Surface(
                        color = if (active) editorTokens.accentSoft else editorTokens.surfaceMuted,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(0.7.dp, if (active) editorTokens.accent else editorTokens.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp)).clickable {
                                startSec = s
                                endSec = e
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$s-${e}节",
                                fontSize = 10.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) editorTokens.accent else editorTokens.textSecondary
                            )
                        }
                    }
                }
            }
            // Fine-grained Start / End section steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = editorTokens.surfaceMuted,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("开始", fontSize = 11.5.sp, color = editorTokens.textSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = editorTokens.cardBg,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape).clickable {
                                        if (startSec > 1) startSec -= 1
                                    }
                            ) { Box(contentAlignment = Alignment.Center) { Text("−", fontWeight = FontWeight.Bold) } }
                            Text("第${startSec}节", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = editorTokens.textPrimary)
                            Surface(
                                color = editorTokens.cardBg,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape).clickable {
                                        if (startSec < 12) {
                                            startSec += 1
                                            if (endSec < startSec) endSec = startSec
                                        }
                                    }
                            ) { Box(contentAlignment = Alignment.Center) { Text("+", fontWeight = FontWeight.Bold) } }
                        }
                    }
                }
                Surface(
                    color = editorTokens.surfaceMuted,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("结束", fontSize = 11.5.sp, color = editorTokens.textSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = editorTokens.cardBg,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape).clickable {
                                        if (endSec > startSec) endSec -= 1
                                    }
                            ) { Box(contentAlignment = Alignment.Center) { Text("−", fontWeight = FontWeight.Bold) } }
                            Text("第${endSec}节", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = editorTokens.textPrimary)
                            Surface(
                                color = editorTokens.cardBg,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape).clickable {
                                        if (endSec < 12) endSec += 1
                                    }
                            ) { Box(contentAlignment = Alignment.Center) { Text("+", fontWeight = FontWeight.Bold) } }
                        }
                    }
                }
            }
        }

        // Group 3: Super-easy Teaching Week Picker
        com.snut.assistant.ui.SnutSheetGroup(
            title = "教学周次 · ${formattedWeeksText.ifBlank { "请选择" }}（共 ${selectedWeeks.size} 周）"
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val presets = listOf(
                    "1-16周" to (1..16).toSet(),
                    "1-18周" to (1..18).toSet(),
                    "单周" to (1..16 step 2).toSet(),
                    "双周" to (2..16 step 2).toSet(),
                    "前半" to (1..8).toSet(),
                    "后半" to (9..16).toSet(),
                    "仅本周" to setOf(currentWeek.coerceIn(1, 20))
                )
                presets.forEach { (label, set) ->
                    val matched = selectedWeeks == set
                    Surface(
                        color = if (matched) editorTokens.accent else editorTokens.surfaceMuted,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(0.7.dp, if (matched) editorTokens.accent else editorTokens.cardBorder),
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { selectedWeeks = set }
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (matched) Color.White else editorTokens.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            // 5x4 tap-to-toggle grid for weeks 1..20
            (1..20).chunked(5).forEach { rowWeeks ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowWeeks.forEach { w ->
                        val picked = w in selectedWeeks
                        val isCur = w == currentWeek
                        Surface(
                            color = if (picked) editorTokens.accent else editorTokens.surfaceMuted,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (isCur) 1.2.dp else 0.6.dp,
                                color = if (isCur && !picked) editorTokens.accent else if (picked) editorTokens.accent else editorTokens.cardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp)).clickable {
                                    selectedWeeks = if (picked) selectedWeeks - w else selectedWeeks + w
                                }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$w",
                                    fontSize = 12.sp,
                                    fontWeight = if (picked || isCur) FontWeight.Bold else FontWeight.Medium,
                                    color = if (picked) Color.White else if (isCur) editorTokens.accent else editorTokens.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatWeeksSetCompact(weeks: Set<Int>): String {
    if (weeks.isEmpty()) return ""
    val sorted = weeks.sorted()
    val minW = sorted.first()
    val maxW = sorted.last()
    if (sorted.size >= 3 && sorted.all { it % 2 == 1 } && sorted == (minW..maxW step 2).toList()) {
        return "$minW-${maxW}周(单)"
    }
    if (sorted.size >= 3 && sorted.all { it % 2 == 0 } && sorted == (minW..maxW step 2).toList()) {
        return "$minW-${maxW}周(双)"
    }
    val parts = mutableListOf<String>()
    var runStart = sorted.first()
    var prev = runStart
    for (i in 1 until sorted.size) {
        val cur = sorted[i]
        if (cur == prev + 1) {
            prev = cur
        } else {
            parts += if (runStart == prev) "$runStart" else "$runStart-$prev"
            runStart = cur
            prev = cur
        }
    }
    parts += if (runStart == prev) "$runStart" else "$runStart-$prev"
    return parts.joinToString(",") + "周"
}

