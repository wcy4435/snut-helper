package com.snut.assistant

import androidx.compose.ui.draw.alpha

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
import com.snut.assistant.data.withExamOverride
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


@Composable
internal fun AcademicTab(
    academicPagerState: PagerState,
    completedIds: Set<String>,
    onCompletedChange: (Set<String>) -> Unit,
    exams: List<ExamEntity>,
    grades: List<GradeEntity>,
    snutSessionExpired: Boolean = false,
    onGoLogin: () -> Unit,
    parentPagerState: PagerState? = null
) {
    val academicScope = rememberCoroutineScope()
    val academicBoundaryConn = rememberInnerPagerBoundaryConnection(parentPagerState, academicPagerState)
    val mode = academicPagerState.targetPage
    val tokens = LocalSnutColors.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Flagship iOS/HyperOS Segmented Pill Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.surfaceMuted)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                0 to "本学期考试 (${exams.size})",
                1 to "历年成绩 (${grades.size})"
            ).forEach { (idx, label) ->
                val selected = mode == idx
                Surface(
                    color = if (selected) tokens.cardBg else Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    shadowElevation = if (selected) 2.dp else 0.dp,
                    border = if (selected && tokens.isDark) BorderStroke(0.6.dp, tokens.cardBorder) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp)).clickable {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            academicScope.launch { academicPagerState.animateScrollToPage(idx) }
                        }
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) tokens.accent else tokens.textSecondary,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }

        @Suppress("DEPRECATION")
        @OptIn(ExperimentalFoundationApi::class)
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        HorizontalPager(
            state = academicPagerState,
            beyondViewportPageCount = 0,
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(academicBoundaryConn)
        ) { activeMode ->
            if (activeMode == 0) {
                val academicCtx = LocalContext.current
                val academicStore = remember { SessionStore(academicCtx) }
                fun updateExamAlarms() {
                    academicScope.launch {
                        com.snut.assistant.notification.ReminderScheduler.refreshExams(academicCtx.applicationContext)
                    }
                }
                var customVacDate by remember { mutableStateOf(academicStore.customVacationDate) }
                var showSetDateDialog by remember { mutableStateOf(false) }
                val lastExamRing = remember(exams, customVacDate, completedIds) {
                    HolidayUtils.computeLastExamHolidayInfo(exams.filterNot { it.id in completedIds }, customVacDate)
                }

                if (showSetDateDialog) {
                    var dateInput by remember(customVacDate) { mutableStateOf(customVacDate) }
                    AlertDialog(
                        onDismissRequest = { showSetDateDialog = false },
                        title = { Text("自定义最后一科考试日期", fontWeight = FontWeight.Bold) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "教务公布期末考表前可手动设置，保存后将在考场页与首页节假日圆环选项中同步显示倒计时。",
                                    fontSize = 12.sp,
                                    color = Color(0xFF475569)
                                )
                                OutlinedTextField(
                                    value = dateInput,
                                    onValueChange = { dateInput = it },
                                    label = { Text("日期（如 2027-01-16）") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                if (HolidayUtils.parseLocalDate(dateInput) != null) {
                                    customVacDate = dateInput.trim()
                                    academicStore.customVacationDate = customVacDate
                                    showSetDateDialog = false
                                } else {
                                    android.widget.Toast.makeText(academicCtx, "请按 YYYY-MM-DD 格式输入，如 2027-01-16", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }) { Text("保存") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showSetDateDialog = false }) { Text("取消") }
                        }
                    )
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Compact Last-exam / Vacation Countdown Banner at top of Exams tab
                    GlassCard(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            ) {
                                if (lastExamRing != null) {
                                    HolidayCountdownRing(info = lastExamRing)
                                    Column {
                                        Text(
                                            text = "距${lastExamRing.name}还有 ${lastExamRing.daysRemaining} 天",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "目标 ${lastExamRing.date} · 首页圆环可置顶",
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Column {
                                        Text(
                                            text = "🎓 考完放假倒计时",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "点右侧自定义放假日期",
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = tokens.accentSoft,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(0.6.dp, tokens.accent.copy(alpha = 0.28f)),
                                modifier = Modifier.clip(RoundedCornerShape(9.dp)).clickable { showSetDateDialog = true }
                            ) {
                                Text(
                                    text = if (lastExamRing != null) "改日期" else "设日期",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.accent,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    var ignoredExamIds by remember { mutableStateOf(academicStore.ignoredExamIds) }
                    var examOverrides by remember { mutableStateOf(academicStore.examOverrides) }
                    var editingExam by remember { mutableStateOf<ExamEntity?>(null) }
                    var showIgnoredExamsDialog by remember { mutableStateOf(false) }

                    editingExam?.let { target ->
                        var exTime by remember(target.id) { mutableStateOf(target.examTime) }
                        var exLoc by remember(target.id) { mutableStateOf(target.location) }
                        var exSeat by remember(target.id) { mutableStateOf(target.seatNumber) }
                        val hasOverride = target.id in examOverrides
                        com.snut.assistant.ui.SnutSheetDialog(
                            title = "编辑考场与时间",
                            subtitle = "${target.courseName} · 自定义修改本地持久保存，教务刷新不会被覆盖",
                            onDismiss = { editingExam = null },
                            footer = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (hasOverride) {
                                        com.snut.assistant.ui.SnutSecondaryButton(
                                            text = "恢复默认",
                                            onClick = {
                                                val updated = examOverrides - target.id
                                                examOverrides = updated
                                                academicStore.examOverrides = updated
                                                updateExamAlarms()
                                                editingExam = null
                                            },
                                            modifier = Modifier.weight(0.4f)
                                        )
                                    } else {
                                        com.snut.assistant.ui.SnutSecondaryButton(
                                            text = "取消",
                                            onClick = { editingExam = null },
                                            modifier = Modifier.weight(0.35f)
                                        )
                                    }
                                    com.snut.assistant.ui.SnutPrimaryButton(
                                        text = "保存修改",
                                        enabled = exTime.isNotBlank(),
                                        onClick = {
                                            val updated = examOverrides + (target.id to Triple(exTime.trim(), exLoc.trim(), exSeat.trim()))
                                            examOverrides = updated
                                            academicStore.examOverrides = updated
                                            updateExamAlarms()
                                            editingExam = null
                                        },
                                        modifier = Modifier.weight(0.65f)
                                    )
                                }
                            }
                        ) {
                            com.snut.assistant.ui.SnutSheetGroup(title = "自定义考场信息") {
                                OutlinedTextField(
                                    value = exTime,
                                    onValueChange = { exTime = it },
                                    label = { Text("考试时间（如 2026-12-28 09:00-11:00）") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = exLoc,
                                        onValueChange = { exLoc = it },
                                        label = { Text("考场地点") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1.2f)
                                    )
                                    OutlinedTextField(
                                        value = exSeat,
                                        onValueChange = { exSeat = it },
                                        label = { Text("座位号") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }
                            }
                        }
                    }

                    val allMergedExams = remember(exams, examOverrides) {
                        exams.map { it.withExamOverride(examOverrides) }
                    }
                    val visibleExams = remember(allMergedExams, ignoredExamIds) {
                        allMergedExams.filter { it.id !in ignoredExamIds }
                    }
                    val ignoredExamsList = remember(allMergedExams, ignoredExamIds) {
                        allMergedExams.filter { it.id in ignoredExamIds }
                    }

                    if (showIgnoredExamsDialog) {
                        com.snut.assistant.ui.SnutSheetDialog(
                            title = "已忽略的考试",
                            subtitle = "点击右侧「恢复」即可重新显示在考试列表中",
                            onDismiss = { showIgnoredExamsDialog = false }
                        ) {
                            if (ignoredExamsList.isEmpty()) {
                                Text(
                                    text = "当前没有已忽略的考试",
                                    fontSize = 12.sp,
                                    color = tokens.textSecondary
                                )
                            } else {
                                ignoredExamsList.forEach { ig ->
                                    Surface(
                                        color = tokens.surfaceMuted,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(0.6.dp, tokens.cardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ig.courseName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tokens.textPrimary)
                                                Text(ig.examTime, fontSize = 11.sp, color = tokens.textSecondary)
                                            }
                                            Surface(
                                                color = tokens.accentSoft,
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                                    val next = ignoredExamIds - ig.id
                                                    ignoredExamIds = next
                                                    academicStore.ignoredExamIds = next
                                                    updateExamAlarms()
                                                }
                                            ) {
                                                Text(
                                                    text = "恢复",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tokens.accent,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (visibleExams.isEmpty() && ignoredExamsList.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.Schedule,
                            title = "暂无期末考试安排",
                            subtitle = "登录陕西理工大学教务系统后将自动同步期末考试时间、考场与座位号",
                            actionLabel = "去登录教务",
                            onAction = onGoLogin
                        )
                    } else {
                        var pinnedIds by remember { mutableStateOf(academicStore.pinnedExamIds) }
                        var customOrderIds by remember { mutableStateOf(academicStore.examOrderIds) }
                        var examSortMode by remember { mutableIntStateOf(academicStore.examSortMode) }
                        var reorderMode by remember { mutableStateOf(false) }

                        fun normExamCreditKey(raw: String): String = raw.trim()
                            .replace('（', '(')
                            .replace('）', ')')
                            .replace(Regex("""\s+"""), "")
                            .lowercase(Locale.ROOT)

                        val creditLookup = remember(exams, grades) {
                            val map = mutableMapOf<String, Float>()
                            grades.forEach { g ->
                                val c = g.credit.toFloatOrNull()
                                if (c != null && c > 0f) map[normExamCreditKey(g.courseName)] = c
                            }
                            academicStore.courseCreditsMap.forEach { (k, v) ->
                                if (v > 0f) map[normExamCreditKey(k)] = v
                            }
                            map
                        }

                        fun creditOf(exam: ExamEntity): Float? = creditLookup[normExamCreditKey(exam.courseName)]

                        data class ExamTimingInfo(
                            val isFinished: Boolean,
                            val daysUntil: Int?, // 0 = today, 1 = tomorrow, 2 = day after, null = unparsed
                            val badgeText: String,
                            val isUrgent: Boolean, // <= 3 days & not finished
                            val startMillis: Long?
                        )

                        fun parseExamTiming(examTime: String, nowMs: Long): ExamTimingInfo {
                            val dateMatch = Regex("""(\d{4})[-/年.](\d{1,2})[-/月.](\d{1,2})""").find(examTime)
                                ?: return ExamTimingInfo(false, null, "", false, null)
                            val y = dateMatch.groupValues[1].toIntOrNull() ?: return ExamTimingInfo(false, null, "", false, null)
                            val m = dateMatch.groupValues[2].toIntOrNull() ?: return ExamTimingInfo(false, null, "", false, null)
                            val d = dateMatch.groupValues[3].toIntOrNull() ?: return ExamTimingInfo(false, null, "", false, null)
                            val times = Regex("""(\d{1,2})[:：](\d{2})""").findAll(examTime).toList()
                            val startH = times.getOrNull(0)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 8
                            val startM = times.getOrNull(0)?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
                            val endH = times.getOrNull(1)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: (startH + 2).coerceAtMost(23)
                            val endM = times.getOrNull(1)?.groupValues?.getOrNull(2)?.toIntOrNull() ?: startM

                            val startCal = Calendar.getInstance().apply {
                                set(y, m - 1, d, startH, startM, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            val endCal = Calendar.getInstance().apply {
                                set(y, m - 1, d, endH, endM, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            val startMs = startCal.timeInMillis
                            val endMs = endCal.timeInMillis
                            if (endMs < nowMs) {
                                return ExamTimingInfo(true, -1, "已考完", false, startMs)
                            }
                            val todayStart = Calendar.getInstance().apply {
                                timeInMillis = nowMs
                                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                            }.timeInMillis
                            val examDayStart = Calendar.getInstance().apply {
                                set(y, m - 1, d, 0, 0, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.timeInMillis
                            val days = ((examDayStart - todayStart) / 86_400_000L).toInt()
                            val badge = when {
                                days <= 0 -> "今天考"
                                days == 1 -> "明天考"
                                days == 2 -> "后天考"
                                else -> "${days}天后"
                            }
                            return ExamTimingInfo(
                                isFinished = false,
                                daysUntil = days,
                                badgeText = badge,
                                isUrgent = days in 0..3,
                                startMillis = startMs
                            )
                        }

                        var nowExamMs by remember { mutableStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(Unit) {
                            while (true) {
                                kotlinx.coroutines.delay(30_000)
                                nowExamMs = System.currentTimeMillis()
                            }
                        }
                        val latestSemesterGradeLookup = remember(grades) {
                            val latestSem = grades.map { it.semester.trim() }
                                .filter { it.isNotBlank() && it != "历史学期" }
                                .maxOrNull()
                            if (latestSem == null) emptyMap()
                            else grades
                                .filter { it.semester.trim() == latestSem && it.score.isNotBlank() }
                                .associateBy { normExamCreditKey(it.courseName) }
                        }

                        val timingLookup = remember(visibleExams, nowExamMs, completedIds, latestSemesterGradeLookup) {
                            visibleExams.associate {
                                val timing = parseExamTiming(it.examTime, nowExamMs)
                                val publishedGrade = latestSemesterGradeLookup[normExamCreditKey(it.courseName)]
                                it.id to when {
                                    publishedGrade != null && (timing.startMillis == null || timing.isFinished) ->
                                        timing.copy(
                                            isFinished = true,
                                            isUrgent = false,
                                            badgeText = "已考 · ${publishedGrade.score}"
                                        )
                                    it.id in completedIds ->
                                        timing.copy(isFinished = true, isUrgent = false, badgeText = "已考 · 手动")
                                    else -> timing
                                }
                            }
                        }
                        var pendingMark by remember { mutableStateOf<ExamEntity?>(null) }
                        pendingMark?.let { exam ->
                            val undo = exam.id in completedIds
                            AlertDialog(
                                onDismissRequest = { pendingMark = null },
                                title = { Text(if (undo) "撤销已考标记？" else "确认标记为已考？") },
                                text = { Text("《${exam.courseName}》\n${exam.examTime}\n\n" +
                                    if (undo) "恢复按考试时间判断进度，并重新安排尚未到期的提醒。"
                                    else "计入已考进度，停止本场考试提醒。仅在本机生效，随时可撤销。") },
                                confirmButton = {
                                    TextButton(onClick = {
                                        onCompletedChange(if (undo) completedIds - exam.id else completedIds + exam.id)
                                        pendingMark = null
                                    }) { Text(if (undo) "确认撤销" else "确认已考") }
                                },
                                dismissButton = { TextButton(onClick = { pendingMark = null }) { Text("取消") } }
                            )
                        }

                        val orderedExams = remember(visibleExams, pinnedIds, customOrderIds, examSortMode, creditLookup, timingLookup) {
                            val orderMap = customOrderIds.withIndex().associate { (idx, id) -> id to idx }
                            val baseIndexMap = visibleExams.withIndex().associate { (idx, e) -> e.id to idx }

                            fun hasArrangedExam(e: ExamEntity): Boolean {
                                val loc = e.location.trim()
                                val hasRoom = loc.isNotBlank() && !loc.contains("未安排") && !loc.contains("待定")
                                val hasTime = timingLookup[e.id]?.startMillis != null
                                return hasRoom || hasTime
                            }

                            fun sortGroup(list: List<ExamEntity>): List<ExamEntity> = when (examSortMode) {
                                1 -> list.sortedWith(
                                    compareBy<ExamEntity> { if (hasArrangedExam(it)) 0 else 1 }
                                        .thenByDescending { creditOf(it) ?: -1f }
                                        .thenBy { timingLookup[it.id]?.startMillis ?: Long.MAX_VALUE }
                                )
                                2 -> list.sortedWith(
                                    compareBy<ExamEntity> { if (hasArrangedExam(it)) 0 else 1 }
                                        .thenBy { creditOf(it) ?: Float.MAX_VALUE }
                                        .thenBy { timingLookup[it.id]?.startMillis ?: Long.MAX_VALUE }
                                )
                                else -> list.sortedWith(
                                    compareBy<ExamEntity> { if (hasArrangedExam(it)) 0 else 1 }
                                        .thenBy { timingLookup[it.id]?.startMillis ?: Long.MAX_VALUE }
                                        .thenBy { orderMap[it.id] ?: Int.MAX_VALUE }
                                        .thenBy { baseIndexMap[it.id] ?: Int.MAX_VALUE }
                                )
                            }

                            val pinned = visibleExams.filter { it.id in pinnedIds }
                            val upcoming = visibleExams.filter { it.id !in pinnedIds && timingLookup[it.id]?.isFinished != true }
                            val finished = visibleExams.filter { it.id !in pinnedIds && timingLookup[it.id]?.isFinished == true }
                            sortGroup(pinned) + sortGroup(upcoming) + sortGroup(finished)
                        }

                        fun moveExamBy(examId: String, delta: Int) {
                            val currentIds = orderedExams.map { it.id }.toMutableList()
                            val idx = currentIds.indexOf(examId)
                            if (idx < 0) return
                            val target = (idx + delta).coerceIn(0, currentIds.lastIndex)
                            if (target == idx) return
                            val item = currentIds.removeAt(idx)
                            currentIds.add(target, item)
                            customOrderIds = currentIds
                            academicStore.examOrderIds = currentIds
                            if (examSortMode != 0) {
                                examSortMode = 0
                                academicStore.examSortMode = 0
                            }
                        }

                        val done = timingLookup.values.count { it.isFinished }
                        val total = visibleExams.size
                        val ratio = if (total == 0) 0f else done.toFloat() / total
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("考试进度  $done / $total", fontSize = 12.sp,
                                    color = tokens.textPrimary, fontWeight = FontWeight.Bold)
                                Text(if (total == 0) "暂无考试" else if (done == total) "全部考完 · 100%"
                                    else "剩余 ${total - done} 门 · ${kotlin.math.round(ratio * 100).toInt()}%",
                                    fontSize = 11.5.sp, color = tokens.accent)
                            }
                            LinearProgressIndicator(progress = { ratio }, color = tokens.accent,
                                trackColor = tokens.accentSoft,
                                modifier = Modifier.fillMaxWidth().height(4.5.dp).clip(RoundedCornerShape(6.dp)))
                        }

                        // Refined Pill Sort & Reorder Toolbar above exam cards (Ignored Exams placed prominently upfront)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (ignoredExamsList.isNotEmpty()) {
                                    if (tokens.isDark) Color(0x2CF59E0B) else Color(0xFFFEF3C7)
                                } else {
                                    tokens.cardBg
                                },
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(
                                    if (ignoredExamsList.isNotEmpty()) 1.dp else 0.7.dp,
                                    if (ignoredExamsList.isNotEmpty()) Color(0xFFD97706).copy(alpha = 0.55f) else tokens.cardBorder
                                ),
                                modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    showIgnoredExamsDialog = true
                                }
                            ) {
                                Text(
                                    text = if (ignoredExamsList.isNotEmpty()) "🙈 已忽略(${ignoredExamsList.size})" else "🙈 已忽略",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (ignoredExamsList.isNotEmpty()) {
                                        if (tokens.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                    } else {
                                        tokens.textSecondary
                                    },
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                            listOf(
                                0 to "按时间(默认)",
                                1 to "学分 ↓",
                                2 to "学分 ↑"
                            ).forEach { (m, label) ->
                                val selected = examSortMode == m && !reorderMode
                                Surface(
                                    color = if (selected) tokens.accentSoft else tokens.cardBg,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(
                                        if (selected) 1.dp else 0.6.dp,
                                        if (selected) tokens.accent.copy(alpha = 0.55f) else tokens.cardBorder
                                    ),
                                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        reorderMode = false
                                        examSortMode = m
                                        academicStore.examSortMode = m
                                    }
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) tokens.accent else tokens.textSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            Surface(
                                color = if (reorderMode) tokens.accent else tokens.cardBg,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(
                                    if (reorderMode) 1.dp else 0.6.dp,
                                    if (reorderMode) tokens.accent else tokens.cardBorder
                                ),
                                modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    reorderMode = !reorderMode
                                }
                            ) {
                                Text(
                                    text = if (reorderMode) "✓ 完成排序" else "↕ 调整顺序",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (reorderMode) (if (tokens.isDark) Color(0xFF082F49) else Color.White) else tokens.textSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            if (pinnedIds.isNotEmpty() || customOrderIds.isNotEmpty()) {
                                Surface(
                                    color = tokens.surfaceMuted,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                        pinnedIds = emptySet()
                                        customOrderIds = emptyList()
                                        examSortMode = 0
                                        reorderMode = false
                                        academicStore.pinnedExamIds = emptySet()
                                        academicStore.examOrderIds = emptyList()
                                        academicStore.examSortMode = 0
                                    }
                                ) {
                                    Text(
                                        text = "重置",
                                        fontSize = 11.5.sp,
                                        color = tokens.textSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        if (reorderMode) {
                            Text(
                                text = "↕ 排序模式：点击 ◀ / ▶ 调整顺序，点 📌 可置顶",
                                fontSize = 11.sp,
                                color = Color(0xFF2563EB),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                            )
                        }

                        val examCtx = LocalContext.current
                        val examListState = rememberLazyListState()

                        val examRows = remember(orderedExams) { orderedExams.withIndex().toList().chunked(2) }
                        Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = examListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                        items(examRows, key = { row -> row.joinToString("_") { it.value.id } }) { rowExams ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowExams.forEach { (globalIdx, exam) ->
                                    val isPinned = exam.id in pinnedIds
                                    val examCredit = creditOf(exam)
                                    val timing = timingLookup[exam.id]
                                    val publishedGrade = latestSemesterGradeLookup[normExamCreditKey(exam.courseName)]
                                        ?.takeIf { timing?.isFinished == true }
                                    val isFinished = timing?.isFinished == true
                                    val isUrgent = timing?.isUrgent == true
                                    val isTodayExam = timing?.daysUntil == 0

                                    GlassCard(
                                        shape = RoundedCornerShape(15.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 118.dp)
                                            .alpha(if (isFinished && !isPinned) 0.72f else 1f)
                                            .then(
                                                when {
                                                    isTodayExam && !isFinished -> Modifier.border(1.dp, Color(0x99EF4444), RoundedCornerShape(15.dp))
                                                    isUrgent -> Modifier.border(1.2.dp, Color(0xFFF59E0B), RoundedCornerShape(15.dp))
                                                    isPinned -> Modifier.border(1.1.dp, Color(0xFFF59E0B), RoundedCornerShape(15.dp))
                                                    else -> Modifier
                                                }
                                            )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 118.dp)
                                                .padding(9.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                val exTokens = LocalSnutColors.current
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Text(
                                                        text = exam.courseName,
                                                        fontSize = 13.5.sp,
                                                        lineHeight = 17.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                                                    )
                                                    Surface(
                                                        color = if (isPinned) {
                                                            if (exTokens.isDark) Color(0x2CF59E0B) else Color(0xFFFEF3C7)
                                                        } else {
                                                            exTokens.surfaceMuted
                                                        },
                                                        shape = RoundedCornerShape(999.dp),
                                                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                                            val next = if (isPinned) pinnedIds - exam.id else pinnedIds + exam.id
                                                            pinnedIds = next
                                                            academicStore.pinnedExamIds = next
                                                        }
                                                    ) {
                                                        Text(
                                                            text = if (isPinned) "📌顶" else "📌",
                                                            fontSize = 9.sp,
                                                            fontWeight = if (isPinned) FontWeight.Bold else FontWeight.Normal,
                                                            color = if (isPinned) {
                                                                if (exTokens.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                                            } else {
                                                                exTokens.textSecondary
                                                            },
                                                            modifier = Modifier.padding(horizontal = 4.5.dp, vertical = 1.5.dp)
                                                        )
                                                    }
                                                }
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (examCredit != null) {
                                                        val creditLabel = if (examCredit % 1f == 0f) "${examCredit.toInt()}分" else "${examCredit}分"
                                                        Surface(
                                                            color = if (exTokens.isDark) Color(0x2810B981) else Color(0xFFECFDF5),
                                                            shape = RoundedCornerShape(999.dp)
                                                        ) {
                                                            Text(
                                                                text = creditLabel,
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (exTokens.isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                            )
                                                        }
                                                    }
                                                    if (!timing?.badgeText.isNullOrBlank()) {
                                                        val (badgeBg, badgeFg) = when {
                                                            publishedGrade != null -> (if (exTokens.isDark) Color(0x2810B981) else Color(0xFFECFDF5)) to (if (exTokens.isDark) Color(0xFF6EE7B7) else Color(0xFF047857))
                                                            isFinished -> exTokens.surfaceMuted to exTokens.textSecondary
                                                            isTodayExam -> (if (exTokens.isDark) Color(0x2CEF4444) else Color(0xFFFEE2E2)) to (if (exTokens.isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626))
                                                            isUrgent -> (if (exTokens.isDark) Color(0x2CF59E0B) else Color(0xFFFEF3C7)) to (if (exTokens.isDark) Color(0xFFFCD34D) else Color(0xFFD97706))
                                                            else -> (if (exTokens.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF)) to exTokens.accent
                                                        }
                                                        Surface(
                                                            color = badgeBg,
                                                            shape = RoundedCornerShape(999.dp)
                                                        ) {
                                                            Text(
                                                                text = timing!!.badgeText,
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = badgeFg,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                modifier = Modifier.padding(horizontal = 5.5.dp, vertical = 1.5.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                val displayExamTime = if (publishedGrade != null) {
                                                    val gpaPart = if (publishedGrade.gpa.isNotBlank()) " · 绩点 ${publishedGrade.gpa}" else ""
                                                    "🏆 成绩 ${publishedGrade.score}$gpaPart"
                                                } else {
                                                    exam.examTime.replace(Regex("""^\d{4}[-/.]"""), "")
                                                }
                                                Text(
                                                    text = displayExamTime,
                                                    fontSize = 11.5.sp,
                                                    lineHeight = 14.5.sp,
                                                    color = when {
                                                        publishedGrade != null -> if (exTokens.isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                                        isFinished -> tokens.textSecondary
                                                        else -> tokens.accent
                                                    },
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val cleanSeat = exam.seatNumber.trim()
                                                val showSeat = cleanSeat.isNotBlank() &&
                                                    !cleanSeat.contains("未安排") &&
                                                    cleanSeat != exam.location.trim()
                                                Text(
                                                    text = buildString {
                                                        append(exam.location.ifBlank { "待定考场" })
                                                        if (showSeat) append(" · ${cleanSeat}座")
                                                    },
                                                    fontSize = 11.5.sp,
                                                    lineHeight = 15.sp,
                                                    color = tokens.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            if (reorderMode) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    val mvTokens = LocalSnutColors.current
                                                    Surface(
                                                        color = if (globalIdx > 0) (if (mvTokens.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF)) else mvTokens.surfaceMuted,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp)).clickable(enabled = globalIdx > 0) { moveExamBy(exam.id, -1) }
                                                    ) {
                                                        Text(
                                                            text = "◀ 前移",
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (globalIdx > 0) mvTokens.accent else mvTokens.textSecondary,
                                                            textAlign = TextAlign.Center,
                                                            modifier = Modifier.padding(vertical = 5.dp)
                                                        )
                                                    }
                                                    Surface(
                                                        color = if (globalIdx in 0 until orderedExams.lastIndex) (if (mvTokens.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF)) else mvTokens.surfaceMuted,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp)).clickable(enabled = globalIdx in 0 until orderedExams.lastIndex) { moveExamBy(exam.id, +1) }
                                                    ) {
                                                        Text(
                                                            text = "后移 ▶",
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (globalIdx in 0 until orderedExams.lastIndex) mvTokens.accent else mvTokens.textSecondary,
                                                            textAlign = TextAlign.Center,
                                                            modifier = Modifier.padding(vertical = 5.dp)
                                                        )
                                                    }
                                                }
                                            } else {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (!isFinished || exam.id in completedIds) {
                                                        Surface(
                                                            color = if (exam.id in completedIds) tokens.surfaceMuted else tokens.accentSoft,
                                                            shape = RoundedCornerShape(7.dp),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(7.dp)).clickable { pendingMark = exam }
                                                        ) {
                                                            Text(
                                                                text = if (exam.id in completedIds) "撤销" else "已考",
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (exam.id in completedIds) tokens.textSecondary else tokens.accent,
                                                                textAlign = TextAlign.Center,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                modifier = Modifier.padding(vertical = 5.dp)
                                                            )
                                                        }
                                                    }
                                                    Surface(
                                                        color = tokens.accentSoft,
                                                        shape = RoundedCornerShape(7.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(7.dp)).clickable { editingExam = exam }
                                                    ) {
                                                        Text(
                                                            text = "编辑",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = tokens.accent,
                                                            textAlign = TextAlign.Center,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(vertical = 5.dp)
                                                        )
                                                    }
                                                    Surface(
                                                        color = tokens.surfaceMuted,
                                                        shape = RoundedCornerShape(7.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(7.dp)).clickable {
                                                                val updated = ignoredExamIds + exam.id
                                                                ignoredExamIds = updated
                                                                academicStore.ignoredExamIds = updated
                                                                updateExamAlarms()
                                                            }
                                                    ) {
                                                        Text(
                                                            text = "忽略",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = tokens.textSecondary,
                                                            textAlign = TextAlign.Center,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(vertical = 5.dp)
                                                        )
                                                    }
                                                    Surface(
                                                        color = if (tokens.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF),
                                                        shape = RoundedCornerShape(7.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(7.dp)).clickable {
                                                                CalendarExportHelper.addExamToSystemCalendar(examCtx, exam)
                                                            }
                                                    ) {
                                                        Text(
                                                            text = "日历",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            color = if (tokens.isDark) Color(0xFF7DD3FC) else Color(0xFF1D4ED8),
                                                            textAlign = TextAlign.Center,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(vertical = 5.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (rowExams.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        }
                        LazyListVerticalScrollbar(
                            listState = examListState,
                            bottomPadding = 96.dp,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }
                }
                }
            } else {
                if (grades.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.School,
                        title = "暂无期末成绩数据",
                        subtitle = "登录陕西理工大学教务系统后将自动拉取所有学期课程期末成绩、学分与绩点",
                        actionLabel = "去登录教务",
                        onAction = onGoLogin
                    )
                } else {
                    val currentDateTermKey = remember { currentSemesterKeyByDate() }
                    val semesters = remember(grades) {
                        grades.map { it.semester.trim().ifBlank { "未知学期" } }
                            .distinct()
                            .sortedByDescending { semesterSortOrder(it) }
                    }
                    var selectedSemester by remember(semesters) {
                        mutableStateOf(
                            semesters.firstOrNull { semesterSortOrder(it) == currentDateTermKey }
                                ?: "ALL"
                        )
                    }
                    val filteredGrades = remember(grades, selectedSemester) {
                        if (selectedSemester == "ALL") grades
                        else grades.filter { it.semester.trim().ifBlank { "未知学期" } == selectedSemester }
                    }
                    val totalCredits = remember(filteredGrades) {
                        filteredGrades.sumOf { it.credit.toDoubleOrNull() ?: 0.0 }
                    }
                    val weightedGpa = remember(filteredGrades) {
                        var sumCredit = 0.0
                        var sumGpaCredit = 0.0
                        for (g in filteredGrades) {
                            val c = g.credit.toDoubleOrNull() ?: continue
                            val gp = g.gpa.toDoubleOrNull() ?: continue
                            sumCredit += c
                            sumGpaCredit += c * gp
                        }
                        if (sumCredit > 0.0) sumGpaCredit / sumCredit else null
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        var showSemesterPicker by remember { mutableStateOf(false) }
                        val currentSemLabel = if (selectedSemester == "ALL") {
                            "全部学期（共 ${grades.size} 门）"
                        } else {
                            val isCur = semesterSortOrder(selectedSemester) == currentDateTermKey
                            if (isCur) "${formatSemesterLabel(selectedSemester)} · 本学期" else formatSemesterLabel(selectedSemester)
                        }
                        if (showSemesterPicker) {
                            com.snut.assistant.ui.SnutSheetDialog(
                                title = "选择学期",
                                subtitle = "点击即可切换查看对应学期的成绩与加权绩点",
                                onDismiss = { showSemesterPicker = false }
                            ) {
                                val options = listOf("ALL" to "全部学期（共 ${grades.size} 门）") + semesters.map { sem ->
                                    val cnt = grades.count { it.semester == sem }
                                    val isCur = semesterSortOrder(sem) == currentDateTermKey
                                    val label = if (isCur) "${formatSemesterLabel(sem)} · 本学期（${cnt}门）" else "${formatSemesterLabel(sem)}（${cnt}门）"
                                    sem to label
                                }
                                options.forEach { (key, label) ->
                                    val picked = selectedSemester == key
                                    Surface(
                                        color = if (picked) tokens.accentSoft else tokens.surfaceMuted,
                                        shape = RoundedCornerShape(13.dp),
                                        border = BorderStroke(
                                            if (picked) 1.dp else 0.6.dp,
                                            if (picked) tokens.accent else tokens.cardBorder
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(13.dp)).clickable {
                                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                                selectedSemester = key
                                                showSemesterPicker = false
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 11.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 13.sp,
                                                fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
                                                color = if (picked) tokens.accent else tokens.textPrimary
                                            )
                                            if (picked) {
                                                Text("✓", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = tokens.accent)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Clean tap-to-open semester selector (no horizontal scrolling)
                        Surface(
                            color = tokens.cardBg,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(0.8.dp, tokens.accent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 4.dp, bottom = 2.dp)
                                .clip(RoundedCornerShape(13.dp)).clickable { showSemesterPicker = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 13.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("📅", fontSize = 13.sp)
                                    Text(
                                        text = currentSemLabel,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.textPrimary
                                    )
                                }
                                Text(
                                    text = "切换学期 ▾",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.accent
                                )
                            }
                        }

                        var showGpaSimulator by remember { mutableStateOf(false) }
                        if (showGpaSimulator) {
                            GpaSimulatorDialog(
                                grades = grades,
                                onDismiss = { showGpaSimulator = false }
                            )
                        }
                        GlassCard(
                            shape = RoundedCornerShape(14.dp),
                            alpha = 0.78f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "共 ${filteredGrades.size} 门 · 学分 ${"%.1f".format(totalCredits)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF334155)
                                    )
                                    if (weightedGpa != null) {
                                        Text(
                                            text = "加权绩点 ${"%.2f".format(weightedGpa)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF2563EB)
                                        )
                                    }
                                }
                                Surface(
                                    color = Color(0xFFDBEAFE),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { showGpaSimulator = true }
                                ) {
                                    Text(
                                        text = "🧮 绩点模拟",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1D4ED8),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        val gradeRows = remember(filteredGrades) { filteredGrades.chunked(2) }
                        val gradeListState = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = gradeListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            items(gradeRows, key = { row -> row.joinToString("_") { it.id.toString() } }) { rowGrades ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    rowGrades.forEach { grade ->
                                        val numericScore = grade.score.toDoubleOrNull()
                                        val isFail = (numericScore != null && numericScore < 60.0) ||
                                            grade.score.contains("不及格")
                                        val badgeBg = if (isFail) Color(0xFFFEE2E2) else Color(0xFFDCFCE7)
                                        val badgeFg = if (isFail) Color(0xFFB91C1C) else Color(0xFF15803D)

                                        GlassCard(
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .bouncePress { }
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(11.dp),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Text(
                                                        text = grade.courseName,
                                                        fontSize = 13.sp,
                                                        lineHeight = 17.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .padding(end = 6.dp)
                                                    )
                                                    Surface(
                                                        color = badgeBg,
                                                        shape = RoundedCornerShape(10.dp)
                                                    ) {
                                                        Text(
                                                            text = grade.score,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = badgeFg,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    if (grade.credit.isNotBlank() || grade.gpa.isNotBlank()) {
                                                        Text(
                                                            text = buildString {
                                                                if (grade.credit.isNotBlank()) append("学分 ${grade.credit}")
                                                                if (grade.credit.isNotBlank() && grade.gpa.isNotBlank()) append(" · ")
                                                                if (grade.gpa.isNotBlank()) append("绩点 ${grade.gpa}")
                                                            },
                                                            fontSize = 11.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    if (selectedSemester == "ALL") {
                                                        Text(
                                                            text = formatSemesterLabel(grade.semester),
                                                            fontSize = 10.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (rowGrades.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        LazyListVerticalScrollbar(
                            listState = gradeListState,
                            bottomPadding = 96.dp,
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                        }
                    }
                }
            }
        }
        }
    }
}


private fun currentSemesterKeyByDate(): Int {
    val cal = Calendar.getInstance()
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1 // 1..12
    return when {
        month >= 9 -> year * 10 + 1
        month == 1 -> (year - 1) * 10 + 1
        else -> (year - 1) * 10 + 2
    }
}

private fun semesterSortOrder(raw: String): Int {
    val years = Regex("""(20\d{2})""").findAll(raw).map { it.groupValues[1].toInt() }.toList()
    val startYear = years.firstOrNull() ?: return 0
    val term = when {
        raw.contains("第二") || raw.contains("春") || Regex("""[-\s]2\b""").containsMatchIn(raw) -> 2
        raw.contains("第三") || raw.contains("夏") || Regex("""[-\s]3\b""").containsMatchIn(raw) -> 3
        else -> 1
    }
    return startYear * 10 + term
}

private fun formatSemesterLabel(raw: String): String {
    val trimmed = raw.trim()
    val m = Regex("""(20\d{2})\s*[-~]\s*(20\d{2})\s*[-\s]?\s*([123])""").find(trimmed)
    if (m != null) {
        return "${m.groupValues[1]}-${m.groupValues[2]} 第${m.groupValues[3]}学期"
    }
    return trimmed.ifBlank { "历史学期" }
}

