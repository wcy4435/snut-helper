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
import androidx.compose.material3.Checkbox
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
import com.snut.assistant.data.TodoItem
import com.snut.assistant.data.TodoStore
import com.snut.assistant.data.WeekUtils
import com.snut.assistant.data.WidgetPinHelper
import com.snut.assistant.data.WidgetSizeOption
import com.snut.assistant.ui.LoginTarget
import com.snut.assistant.ui.MainViewModel
import com.snut.assistant.ui.WebLoginScreen
import com.snut.assistant.widget.TodoWidgetProvider
import androidx.compose.ui.text.style.TextDecoration
import java.util.Calendar


private data class ParsedCourseIdentity(
    val core: String,
    val part: String // e.g. "1", "2", "3", "上", "下", or ""
)

private fun parseCourseIdentity(raw: String): ParsedCourseIdentity {
    var s = raw.trim()
        .replace('（', '(')
        .replace('）', ')')
        .replace('【', '[')
        .replace('】', ']')
        .replace("Ⅰ", "(1)")
        .replace("Ⅱ", "(2)")
        .replace("Ⅲ", "(3)")
        .replace("Ⅳ", "(4)")
        .replace(Regex("""\s+"""), "")

    // 1. Strip academic year/term prefixes & suffixes BEFORE extracting course part numbers
    //    e.g. "26-27-1概率论（闫）", "马克思主义基本原理2026-2027(1)", "统计25级--高等代数(二)-ysp"
    s = s.replace(Regex("""^\d{2,4}[-–]\d{2,4}[-–]\d"""), "")
    s = s.replace(Regex("""\d{4}[-–]\d{4}\(\d\)"""), "")
    s = s.replace(Regex("""[\[(]\d{2,4}[-–年][^)\]]*[\])]"""), "")
    s = s.replace(Regex("""^[\u4e00-\u9fa5]{1,4}\d{2}级[-–—_]+"""), "")
    // Strip trailing ASCII teacher initials like "-ysp" or "_abc" and EAMS codes like "(012345.01)"
    s = s.replace(Regex("""[-–—_][A-Za-z]{2,12}$"""), "")
    s = s.replace(Regex("""\([A-Za-z0-9._-]{4,}\)$"""), "")

    // 2. Extract explicit semester part number (一/二/三/四/1/2/3/4/上/下)
    val partMap = mapOf(
        "一" to "1", "二" to "2", "三" to "3", "四" to "4",
        "1" to "1", "2" to "2", "3" to "3", "4" to "4",
        "上" to "上", "下" to "下"
    )
    var part = ""
    val partMatch = Regex("""\(([一二三四1234上下])\)""").find(s)
    if (partMatch != null) {
        part = partMap[partMatch.groupValues[1]] ?: ""
        s = s.removeRange(partMatch.range)
    }

    // 3. Strip trailing single-character teacher surname or sub-sport parentheses e.g. "(闫)", "(足球)"
    s = s.replace(Regex("""\([^()]{1,4}\)$"""), "")
    s = s.replace(Regex("""[()\[\]\-_—–]"""), "").lowercase(Locale.ROOT)
    return ParsedCourseIdentity(core = s, part = part)
}

private fun matchesCurrentSemesterCourses(
    assignmentCourseName: String,
    scheduleIdentities: List<ParsedCourseIdentity>,
    allAssignmentIdentities: Map<String, ParsedCourseIdentity>
): Boolean {
    if (scheduleIdentities.isEmpty()) return true
    val target = allAssignmentIdentities[assignmentCourseName] ?: parseCourseIdentity(assignmentCourseName)
    if (target.core.length < 2) return false

    val matchedSchedule = scheduleIdentities.filter { sc ->
        sc.core.length >= 2 && (sc.core == target.core || sc.core.contains(target.core) || target.core.contains(sc.core))
    }
    if (matchedSchedule.isEmpty()) return false

    // If any matched schedule course carries an explicit part (e.g. 数学分析(三)), require exact part match
    val scheduleParts = matchedSchedule.map { it.part }.filter { it.isNotBlank() }.toSet()
    if (scheduleParts.isNotEmpty() && target.part.isNotBlank()) {
        return target.part in scheduleParts
    }

    // If schedule name had no part number, but Chaoxing has multiple parts of the same course (e.g. 一/二/三),
    // keep only the highest numeric part so older semesters don't pollute expired history
    if (scheduleParts.isEmpty() && target.part.isNotBlank()) {
        val siblingNumericParts = allAssignmentIdentities.values
            .filter { it.core == target.core && it.part.toIntOrNull() != null }
            .mapNotNull { it.part.toIntOrNull() }
        val targetNum = target.part.toIntOrNull()
        if (targetNum != null && siblingNumericParts.size > 1) {
            return targetNum == siblingNumericParts.max()
        }
    }
    return true
}

@Composable
internal fun AssignmentsTab(
    assignments: List<AssignmentEntity>,
    courses: List<CourseEntity> = emptyList(),
    ignoredIds: Set<String> = emptySet(),
    customCourseFilterActive: Boolean = false,
    hiddenCourses: Set<String> = emptySet(),
    showCourseFilterDialog: Boolean = false,
    onDismissCourseFilterDialog: () -> Unit = {},
    onUpdateCustomCourseFilter: (active: Boolean, hiddenCourses: Set<String>) -> Unit = { _, _ -> },
    onToggleIgnore: (String) -> Unit = {},
    onGoLogin: () -> Unit
) {
    val context = LocalContext.current
    var filterMode by remember { mutableIntStateOf(0) }
    var autoFilterExpiredBySchedule by remember { mutableStateOf(true) }

    val scheduleIdentities = remember(courses) {
        courses.map { parseCourseIdentity(it.name) }
            .filter { it.core.isNotBlank() }
            .distinct()
    }
    val allChaoxingCourses = remember(assignments) {
        assignments.groupBy { it.courseName }
            .mapValues { it.value.size }
            .toList()
            .sortedBy { it.first }
    }
    val allAssignmentIdentities = remember(allChaoxingCourses) {
        allChaoxingCourses.associate { (name, _) -> name to parseCourseIdentity(name) }
    }
    val hasScheduleCourses = scheduleIdentities.isNotEmpty()

    if (showCourseFilterDialog) {
        var draftHidden by remember(hiddenCourses, customCourseFilterActive) {
            mutableStateOf(if (customCourseFilterActive) hiddenCourses else emptySet())
        }
        AlertDialog(
            onDismissRequest = onDismissCourseFilterDialog,
            title = {
                Text("自定义课程筛选", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "勾选要显示的学习通课程（优先级高于自动匹配规则，对全部作业分类生效）。",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { draftHidden = emptySet() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("全选", fontSize = 11.5.sp)
                        }
                        if (hasScheduleCourses) {
                            OutlinedButton(
                                onClick = {
                                    draftHidden = allChaoxingCourses
                                        .map { it.first }
                                        .filterNot { name ->
                                            matchesCurrentSemesterCourses(name, scheduleIdentities, allAssignmentIdentities)
                                        }
                                        .toSet()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text("仅本学期课表", fontSize = 11.5.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onUpdateCustomCourseFilter(false, emptySet())
                                onDismissCourseFilterDialog()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("恢复默认", fontSize = 11.5.sp)
                        }
                    }
                    if (hasScheduleCourses) {
                        Surface(
                            color = Color(0xFFFFFBEB),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.6.dp, Color(0xFFFCD34D)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "💡 提示：「仅本学期课表」为自动匹配，由于各位老师在学习通的课程命名五花八门，结果不一定 100% 准确，点击后请务必核对下方勾选列表。",
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = Color(0xFF92400E),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(allChaoxingCourses, key = { it.first }) { (courseName, count) ->
                            val checked = courseName !in draftHidden
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        draftHidden = if (checked) draftHidden + courseName else draftHidden - courseName
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        draftHidden = if (isChecked) draftHidden - courseName else draftHidden + courseName
                                    }
                                )
                                Text(
                                    text = courseName,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${count}项",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateCustomCourseFilter(true, draftHidden)
                        onDismissCourseFilterDialog()
                    }
                ) {
                    Text("应用筛选")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCourseFilterDialog) {
                    Text("取消", color = Color(0xFF64748B))
                }
            }
        )
    }

    val now = System.currentTimeMillis()
    fun isNotStarted(hw: AssignmentEntity): Boolean =
        hw.statusText.contains("未开始")

    fun isExpired(hw: AssignmentEntity): Boolean =
        !isNotStarted(hw) && (
            (hw.deadlineEpochMillis != null && hw.deadlineEpochMillis <= now) ||
                hw.statusText.contains("已过期") ||
                hw.statusText.contains("已截止")
            )

    // Priority 1 (highest): Custom user course filter applies to ALL tabs when active.
    // Priority 2: Auto schedule matching applies ONLY to expired assignments when custom filter is NOT active.
    val baseAssignments = remember(assignments, customCourseFilterActive, hiddenCourses) {
        if (customCourseFilterActive) {
            assignments.filter { it.courseName !in hiddenCourses }
        } else {
            assignments
        }
    }

    fun matchesExpiredScope(hw: AssignmentEntity): Boolean {
        if (customCourseFilterActive) return true // Custom filter already applied with highest priority
        if (!autoFilterExpiredBySchedule || !hasScheduleCourses) return true
        return matchesCurrentSemesterCourses(hw.courseName, scheduleIdentities, allAssignmentIdentities)
    }

    val ignoredCount = baseAssignments.count { it.id in ignoredIds }
    val pendingCount = baseAssignments.count { !it.isSubmitted && !isExpired(it) && it.id !in ignoredIds }
    val urgentCount = baseAssignments.count {
        !it.isSubmitted && it.id !in ignoredIds && !isNotStarted(it) && it.deadlineEpochMillis != null &&
            it.deadlineEpochMillis > now &&
            it.deadlineEpochMillis - now <= 24 * 3600_000L
    }

    val animatedPending by animateIntAsState(targetValue = pendingCount, label = "pendingAnim")
    val animatedUrgent by animateIntAsState(targetValue = urgentCount, label = "urgentAnim")

    val filtered = when (filterMode) {
        0 -> baseAssignments.filter { !it.isSubmitted && !isExpired(it) && it.id !in ignoredIds }
        1 -> baseAssignments.filter { it.isSubmitted }
        2 -> baseAssignments.filter { !it.isSubmitted && isExpired(it) && it.id !in ignoredIds && matchesExpiredScope(it) }
        3 -> baseAssignments.filter { it.id in ignoredIds }
        else -> baseAssignments.filter { !isExpired(it) || it.isSubmitted || matchesExpiredScope(it) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        val snutColors = LocalSnutColors.current

        if (assignments.isEmpty()) {
            EmptyStateCard(
                icon = Icons.AutoMirrored.Filled.Assignment,
                title = "暂无学习通作业",
                subtitle = "登录超星学习通后将自动拉取各课程待交作业、考试及截止时间，并提前推送通知",
                actionLabel = "去登录学习通",
                onAction = onGoLogin
            )
            return@Column
        }

        // Compact single-row stats + homework reminder settings button
        var showHwRemindDialog by remember { mutableStateOf(false) }
        if (showHwRemindDialog) {
            val hwStore = remember { SessionStore(context) }
            val hwScope = rememberCoroutineScope()
            var n1 by remember { mutableStateOf(hwStore.notifyHomework24h) }
            var h1 by remember { mutableIntStateOf(hwStore.homeworkRemindHours1) }
            var n2 by remember { mutableStateOf(hwStore.notifyHomework2h) }
            var h2 by remember { mutableIntStateOf(hwStore.homeworkRemindHours2) }
            AlertDialog(
                onDismissRequest = { showHwRemindDialog = false },
                title = { Text("🔔 学习通作业提醒设置", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("第一次提醒（提前 ${h1} 小时）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("截止前提前准备", fontSize = 11.sp, color = snutColors.textSecondary)
                            }
                            Switch(
                                checked = n1,
                                onCheckedChange = {
                                    n1 = it
                                    hwStore.notifyHomework24h = it
                                    hwScope.launch { com.snut.assistant.notification.ReminderScheduler.rescheduleAll(context) }
                                }
                            )
                        }
                        if (n1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(12, 24, 48, 72).forEach { hrs ->
                                    FilterChip(
                                        selected = h1 == hrs,
                                        onClick = {
                                            h1 = hrs
                                            hwStore.homeworkRemindHours1 = hrs
                                            hwScope.launch { com.snut.assistant.notification.ReminderScheduler.rescheduleAll(context) }
                                        },
                                        label = { Text("${hrs}h", fontSize = 11.5.sp) }
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("紧急提醒（提前 ${h2} 小时）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("临近截止强提醒避免漏交", fontSize = 11.sp, color = snutColors.textSecondary)
                            }
                            Switch(
                                checked = n2,
                                onCheckedChange = {
                                    n2 = it
                                    hwStore.notifyHomework2h = it
                                    hwScope.launch { com.snut.assistant.notification.ReminderScheduler.rescheduleAll(context) }
                                }
                            )
                        }
                        if (n2) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 2, 4, 6).forEach { hrs ->
                                    FilterChip(
                                        selected = h2 == hrs,
                                        onClick = {
                                            h2 = hrs
                                            hwStore.homeworkRemindHours2 = hrs
                                            hwScope.launch { com.snut.assistant.notification.ReminderScheduler.rescheduleAll(context) }
                                        },
                                        label = { Text("${hrs}h", fontSize = 11.5.sp) }
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { showHwRemindDialog = false }) { Text("完成") }
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (snutColors.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("待完成", fontSize = 11.5.sp, color = snutColors.textSecondary)
                    Text("$animatedPending 项", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = snutColors.accent)
                }
            }
            Surface(
                color = if (urgentCount > 0) {
                    if (snutColors.isDark) Color(0x2CEF4444) else Color(0xFFFEF2F2)
                } else {
                    if (snutColors.isDark) Color(0x2810B981) else Color(0xFFECFDF5)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("24h 内截止", fontSize = 11.5.sp, color = snutColors.textSecondary)
                    Text(
                        "$animatedUrgent 项",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (urgentCount > 0) {
                            if (snutColors.isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                        } else {
                            if (snutColors.isDark) Color(0xFF6EE7B7) else Color(0xFF10B981)
                        }
                    )
                }
            }
            Surface(
                color = if (snutColors.isDark) Color(0x2CF59E0B) else Color(0xFFFFFBEB),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.7.dp, if (snutColors.isDark) Color(0x55F59E0B) else Color(0xFFFDE68A)),
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { showHwRemindDialog = true }
            ) {
                Text(
                    text = "🔔 提醒设置",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (snutColors.isDark) Color(0xFFFCD34D) else Color(0xFFD97706),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val ignoredTabLabel = if (ignoredCount > 0) "已忽略($ignoredCount)" else "已忽略"
            listOf("待完成", "已提交", "已截止", ignoredTabLabel, "全部").forEachIndexed { idx, label ->
                FilterChip(
                    selected = filterMode == idx,
                    onClick = { filterMode = idx },
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
            if (hasScheduleCourses && !customCourseFilterActive && (filterMode == 2 || filterMode == 4)) {
                FilterChip(
                    selected = autoFilterExpiredBySchedule,
                    onClick = { autoFilterExpiredBySchedule = !autoFilterExpiredBySchedule },
                    label = {
                        Text(
                            text = if (autoFilterExpiredBySchedule) "✓ 已截止仅本学期" else "已截止含旧学期",
                            fontSize = 12.sp
                        )
                    }
                )
            }
        }

        val hwCtx = LocalContext.current
        val hwListState = rememberLazyListState()
        Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = hwListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            items(filtered, key = { it.id }) { hw ->
                val notStarted = isNotStarted(hw)
                val remainingMs = hw.deadlineEpochMillis?.minus(System.currentTimeMillis())
                val urgencyColor = when {
                    hw.isSubmitted -> Color(0xFF10B981)
                    notStarted -> Color(0xFF6366F1)
                    remainingMs == null -> Color(0xFF2563EB)
                    remainingMs <= 0 -> Color(0xFF64748B)
                    remainingMs <= 24 * 3600_000L -> Color(0xFFDC2626)
                    remainingMs <= 72 * 3600_000L -> Color(0xFFF59E0B)
                    else -> Color(0xFF2563EB)
                }

                GlassCard(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncePress { }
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
                                text = hw.title,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Surface(
                                color = urgencyColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = formatCountdownBadge(hw),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = urgencyColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = Color(0x99F1F5F9),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = hw.courseName,
                                        fontSize = 10.sp,
                                        color = Color(0xFF334155),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = formatAbsoluteDeadline(hw, notStarted),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!hw.isSubmitted) {
                                val isIgnored = hw.id in ignoredIds
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Surface(
                                        color = if (isIgnored) {
                                            if (snutColors.isDark) Color(0x2810B981) else Color(0xFFECFDF5)
                                        } else {
                                            snutColors.surfaceMuted
                                        },
                                        shape = RoundedCornerShape(7.dp),
                                        modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable { onToggleIgnore(hw.id) }
                                    ) {
                                        Text(
                                            text = if (isIgnored) "↺ 恢复" else "忽略",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isIgnored) {
                                                if (snutColors.isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                            } else {
                                                snutColors.textSecondary
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (!isIgnored) {
                                        Surface(
                                            color = if (snutColors.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF),
                                            shape = RoundedCornerShape(7.dp),
                                            modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable {
                                                CalendarExportHelper.addHomeworkToSystemCalendar(hwCtx, hw)
                                            }
                                        ) {
                                            Text(
                                                text = "📅 加日历",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (snutColors.isDark) Color(0xFF7DD3FC) else Color(0xFF1D4ED8),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        LazyListVerticalScrollbar(
            listState = hwListState,
            bottomPadding = 96.dp,
            modifier = Modifier.align(Alignment.TopEnd)
        )
        }
    }
}


internal fun formatCountdownBadge(hw: AssignmentEntity): String {
    if (hw.isSubmitted) return "已完成"
    if (hw.statusText.contains("未开始")) return "未开始"
    val deadline = hw.deadlineEpochMillis ?: return hw.statusText
    val diff = deadline - System.currentTimeMillis()
    if (diff <= 0) return "已截止"
    val hours = diff / 3600_000L
    return when {
        hours < 1 -> "不足 1 小时"
        hours < 24 -> "剩 $hours 小时"
        else -> "剩 ${hours / 24} 天"
    }
}


internal fun formatAbsoluteDeadline(hw: AssignmentEntity, notStarted: Boolean): String {
    val prefix = if (notStarted) "开始" else "截止"
    val ts = hw.deadlineEpochMillis
    if (ts != null && ts > 0L) {
        val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
        return "$prefix ${fmt.format(Date(ts))}"
    }
    val raw = hw.deadlineText.trim()
    if (raw.isBlank() || raw.contains("无截止") || raw.contains("未提供") || raw.contains("未解析")) {
        return if (notStarted) "尚未开始" else "无截止时间"
    }
    return "$prefix $raw"
}

@Composable
internal fun TodoExpressTab(
    openTodoAddTrigger: Int = 0
) {
    val context = LocalContext.current
    val todoVersion by TodoStore.version.collectAsState()
    var todoItems by remember { mutableStateOf(TodoStore.getAll(context)) }
    LaunchedEffect(todoVersion) {
        todoItems = TodoStore.getAll(context)
    }
    val todoSyncScope = rememberCoroutineScope()
    PersonalTodoPane(
        todoItems = todoItems,
        openAddTrigger = openTodoAddTrigger,
        onRefresh = {
            todoItems = TodoStore.getAll(context)
            todoSyncScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                TodoWidgetProvider.updateAllWidgets(context)
                com.snut.assistant.notification.ReminderScheduler.scheduleTodoReminders(context)
                com.snut.assistant.notification.PersistentNextClassNotifier.syncFromDb(context)
            }
        }
    )
}

@Composable
private fun PersonalTodoPane(
    todoItems: List<TodoItem>,
    openAddTrigger: Int,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val snutColors = LocalSnutColors.current
    var draftTitle by remember { mutableStateOf("") }
    var draftNote by remember { mutableStateOf("") }
    var draftRemindAt by remember { mutableStateOf<Long?>(null) }
    var showNoteField by remember { mutableStateOf(false) }
    var reorderMode by remember { mutableStateOf(false) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var showCompleted by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var dialogTitle by remember { mutableStateOf("") }
    var dialogNote by remember { mutableStateOf("") }
    var dialogRemindAt by remember { mutableStateOf<Long?>(null) }
    var editingTodoItem by remember { mutableStateOf<TodoItem?>(null) }
    var showTodoRemindSettings by remember { mutableStateOf(false) }
    var showTodoWidgetPinDialog by remember { mutableStateOf(false) }
    var duePickerInitialMs by remember { mutableStateOf<Long?>(null) }
    var duePickerCallback by remember { mutableStateOf<((Long?) -> Unit)?>(null) }

    if (showTodoWidgetPinDialog) {
        WidgetPinDialog(onDismiss = { showTodoWidgetPinDialog = false })
    }

    duePickerCallback?.let { onPicked ->
        TodoDueTimePickerDialog(
            initialMillis = duePickerInitialMs,
            onDismiss = { duePickerCallback = null },
            onConfirm = { picked ->
                onPicked(picked)
                duePickerCallback = null
            }
        )
    }

    val ioScope = rememberCoroutineScope()
    var notifyTodoEnabled by remember { mutableStateOf(true) }
    var todoLeadMinutes by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val s = SessionStore(context)
            notifyTodoEnabled = s.notifyTodoReminders
            todoLeadMinutes = s.todoRemindMinutesBefore
        }
    }

    fun formatRemindShort(ts: Long?): String {
        if (ts == null || ts <= 0L) return ""
        return SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ts))
    }

    fun formatDueBadge(ts: Long): Triple<String, Boolean, Boolean> {
        val now = System.currentTimeMillis()
        val diff = ts - now
        val shortTime = formatRemindShort(ts)
        return when {
            diff <= 0L -> Triple("⚠️ 已过期 · $shortTime", true, false)
            diff <= 60L * 60_000L -> Triple("🔴 剩${(diff / 60_000L).coerceAtLeast(1)}分 · $shortTime", false, true)
            diff <= 24L * 3600_000L -> Triple("🟠 剩${diff / 3600_000L}小时 · $shortTime", false, true)
            else -> Triple("📅 截止 $shortTime", false, false)
        }
    }

    fun presetDueMillis(dayOffset: Int, hour: Int, minute: Int = 0): Long {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (dayOffset == 0 && cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun openDateTimePicker(initialMillis: Long?, onPicked: (Long) -> Unit) {
        duePickerInitialMs = initialMillis
        duePickerCallback = { ts -> if (ts != null) onPicked(ts) }
    }

    LaunchedEffect(openAddTrigger) {
        if (openAddTrigger > 0) {
            dialogTitle = ""
            dialogNote = ""
            dialogRemindAt = null
            showAddDialog = true
        }
    }

    val pending = remember(todoItems) {
        todoItems
            .filter { !it.isDone }
            .sortedWith(compareBy<TodoItem> { it.sortOrder }.thenByDescending { it.createdAt })
    }
    val completed = remember(todoItems) {
        todoItems.filter { it.isDone }.sortedByDescending { it.completedAt ?: it.createdAt }
    }

    // Express Pickup Codes (100% on-device offline SMS scan, last 5 days)
    val pickupVersion by com.snut.assistant.data.PickupCodeHelper.version.collectAsState()
    var smsGranted by remember { mutableStateOf(com.snut.assistant.data.PickupCodeHelper.hasSmsPermission(context)) }
    var scannedSmsCount by remember { mutableIntStateOf(0) }
    var pendingPickups by remember { mutableStateOf<List<com.snut.assistant.data.ExpressPickupItem>>(emptyList()) }
    var pickedUpList by remember { mutableStateOf<List<com.snut.assistant.data.ExpressPickupItem>>(emptyList()) }
    var showPickedUpHistory by remember { mutableStateOf(false) }
    var smsReloadTick by remember { mutableIntStateOf(0) }

    val smsPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        smsGranted = granted || com.snut.assistant.data.PickupCodeHelper.hasSmsPermission(context)
        if (smsGranted) {
            smsReloadTick++
            com.snut.assistant.widget.TodoWidgetProvider.updateAllWidgets(context)
        } else {
            com.snut.assistant.data.PermissionGuideHelper.openSmsSettings(context)
        }
    }

    LaunchedEffect(smsGranted, pickupVersion, smsReloadTick) {
        if (smsGranted) {
            val scan = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.snut.assistant.data.PickupCodeHelper.scanRecentPickups(context)
            }
            scannedSmsCount = scan.scannedSmsCount
            pendingPickups = scan.pending
            pickedUpList = scan.pickedUp
        } else {
            scannedSmsCount = 0
            pendingPickups = emptyList()
            pickedUpList = emptyList()
        }
    }

    if (showBatchDeleteConfirm && selectedIds.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = { Text("确认批量删除？", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = { Text("确定要删除已选中的 ${selectedIds.size} 条待办吗？删除后不可恢复。", fontSize = 13.sp) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    onClick = {
                        TodoStore.deleteBatch(context, selectedIds)
                        selectedIds = emptySet()
                        multiSelectMode = false
                        showBatchDeleteConfirm = false
                        onRefresh()
                    }
                ) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteConfirm = false }) { Text("取消") }
            }
        )
    }

    // Todo global reminder settings dialog (independent switch + unified lead time)
    if (showTodoRemindSettings) {
        AlertDialog(
            onDismissRequest = { showTodoRemindSettings = false },
            title = { Text("🔔 个人待办提醒设置", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("开启个人待办提醒", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("复用「上课、作业与待办提醒」横幅通道，无需重复授权", fontSize = 11.sp, color = snutColors.textSecondary)
                        }
                        Switch(
                            checked = notifyTodoEnabled,
                            onCheckedChange = { enabled ->
                                notifyTodoEnabled = enabled
                                ioScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                    val s = SessionStore(context)
                                    s.notifyTodoReminders = enabled
                                    com.snut.assistant.notification.ReminderScheduler.scheduleTodoReminders(context, s)
                                }
                            }
                        )
                    }
                    if (notifyTodoEnabled) {
                        val leadDisplay = when {
                            todoLeadMinutes <= 0 -> "准点提醒"
                            todoLeadMinutes % 1440 == 0 -> "提前 ${todoLeadMinutes / 1440} 天提醒"
                            todoLeadMinutes % 60 == 0 -> "提前 ${todoLeadMinutes / 60} 小时提醒"
                            else -> "提前 $todoLeadMinutes 分钟提醒"
                        }
                        Text(
                            text = "按待办截止时间：$leadDisplay",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = snutColors.textPrimary
                        )
                        Text(
                            text = "新建待办时设定截止时间，系统会自动按此提前量发送提醒。",
                            fontSize = 11.sp,
                            color = snutColors.textSecondary
                        )
                        fun applyLeadMinutes(mins: Int) {
                            val clamped = mins.coerceIn(0, 10080)
                            todoLeadMinutes = clamped
                            ioScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                val s = SessionStore(context)
                                s.todoRemindMinutesBefore = clamped
                                com.snut.assistant.notification.ReminderScheduler.scheduleTodoReminders(context, s)
                            }
                        }
                        val row1 = listOf(0 to "准点", 5 to "5分", 10 to "10分", 15 to "15分", 30 to "30分")
                        val row2 = listOf(60 to "1小时", 120 to "2小时", 360 to "6小时", 720 to "12小时", 1440 to "1天")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(row1) { (mins, lbl) ->
                                FilterChip(
                                    selected = todoLeadMinutes == mins,
                                    onClick = { applyLeadMinutes(mins) },
                                    label = { Text(lbl, fontSize = 11.5.sp) }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(row2) { (mins, lbl) ->
                                FilterChip(
                                    selected = todoLeadMinutes == mins,
                                    onClick = { applyLeadMinutes(mins) },
                                    label = { Text(lbl, fontSize = 11.5.sp) }
                                )
                            }
                        }
                        // Custom lead-time input (minutes or hours)
                        var customVal by remember { mutableStateOf("") }
                        var customIsHour by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customVal,
                                onValueChange = { customVal = it.filter { ch -> ch.isDigit() }.take(4) },
                                placeholder = { Text("自定义数值", fontSize = 11.5.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = snutColors.surfaceMuted,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { customIsHour = !customIsHour }
                            ) {
                                Text(
                                    text = if (customIsHour) "小时 ⇄" else "分钟 ⇄",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = snutColors.accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                )
                            }
                            Button(
                                enabled = customVal.isNotBlank(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                onClick = {
                                    val n = customVal.toIntOrNull() ?: return@Button
                                    val totalMins = if (customIsHour) n * 60 else n
                                    applyLeadMinutes(totalMins)
                                    customVal = ""
                                }
                            ) { Text("应用", fontSize = 11.5.sp) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showTodoRemindSettings = false }) { Text("完成") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        com.snut.assistant.notification.NotificationHelper.showNotification(
                            context = context,
                            channelId = com.snut.assistant.notification.NotificationHelper.CHANNEL_TODO,
                            notificationId = 88991,
                            title = "⏰ 待办提醒测试：去菜鸟驿站拿快递",
                            content = "这是「个人待办提醒」独立通知通道测试（与上课/作业通知分开）"
                        )
                        android.widget.Toast.makeText(
                            context,
                            "已发送测试待办通知，请查看顶部横幅",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text("🔔 测试通知", fontSize = 12.sp)
                }
            }
        )
    }

    // Full Edit Todo dialog (edit title, note, reminder time, or delete)
    editingTodoItem?.let { target ->
        var editTitle by remember(target.id) { mutableStateOf(target.title) }
        var editNote by remember(target.id) { mutableStateOf(target.note) }
        var pickedTs by remember(target.id) { mutableStateOf(target.remindAtMillis) }
        AlertDialog(
            onDismissRequest = { editingTodoItem = null },
            title = { Text("✏️ 编辑待办", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("待办内容", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNote,
                        onValueChange = { editNote = it },
                        label = { Text("备注（可选）", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (pickedTs != null) "计划时间：⏰ ${formatRemindShort(pickedTs)}" else "未设置提醒时间",
                        fontSize = 12.sp,
                        color = snutColors.accent
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { pickedTs = System.currentTimeMillis() + 30L * 60_000L },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("30分钟后", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = { pickedTs = System.currentTimeMillis() + 2L * 3600_000L },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("2小时后", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    add(Calendar.DAY_OF_YEAR, 1)
                                    set(Calendar.HOUR_OF_DAY, 9)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                pickedTs = cal.timeInMillis
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("明早9点", fontSize = 11.sp) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { openDateTimePicker(pickedTs) { pickedTs = it } },
                            modifier = Modifier.weight(1f)
                        ) { Text("📅 自选时间", fontSize = 12.sp) }
                        if (pickedTs != null) {
                            OutlinedButton(
                                onClick = { pickedTs = null }
                            ) { Text("清除时间", fontSize = 11.5.sp, color = Color(0xFFEF4444)) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editTitle.isNotBlank()) {
                            TodoStore.update(context, target.id, editTitle, editNote, pickedTs)
                            onRefresh()
                            editingTodoItem = null
                        }
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            TodoStore.delete(context, target.id)
                            onRefresh()
                            editingTodoItem = null
                        }
                    ) { Text("删除", color = Color(0xFFEF4444)) }
                    TextButton(onClick = { editingTodoItem = null }) { Text("取消") }
                }
            }
        )
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("新建待办", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dialogTitle,
                        onValueChange = { dialogTitle = it },
                        placeholder = { Text("比如：去菜鸟驿站拿快递", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dialogNote,
                        onValueChange = { dialogNote = it },
                        placeholder = { Text("备注（可选，如地点）", fontSize = 12.5.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { openDateTimePicker(dialogRemindAt) { dialogRemindAt = it } }
                        ) {
                            Text(
                                text = if (dialogRemindAt != null) "⏰ ${formatRemindShort(dialogRemindAt)}" else "⏰ 设定提醒时间（可选）",
                                fontSize = 11.5.sp
                            )
                        }
                        if (dialogRemindAt != null) {
                            TextButton(onClick = { dialogRemindAt = null }) {
                                Text("清除", fontSize = 11.5.sp, color = Color(0xFFEF4444))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (dialogTitle.isNotBlank()) {
                            TodoStore.add(context, dialogTitle, dialogNote, dialogRemindAt)
                            onRefresh()
                            showAddDialog = false
                        }
                    }
                ) { Text("添加") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("取消") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Express Pickup Codes card (local offline SMS scan, last 5 days)
        item(key = "express_pickup_section") {
            if (!smsGranted) {
                GlassCard(shape = RoundedCornerShape(15.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "📦 自动识别快递取件码",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = snutColors.textPrimary
                            )
                            Text(
                                text = "仅本机离线扫描近 5 天菜鸟/丰巢/妈妈驿站等短信，绝不上传",
                                fontSize = 10.5.sp,
                                color = snutColors.textSecondary
                            )
                        }
                        Surface(
                            color = snutColors.accentSoft,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(0.7.dp, snutColors.accent.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { smsPermLauncher.launch(android.Manifest.permission.READ_SMS) }
                        ) {
                            Text(
                                text = "开启识别",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = snutColors.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            } else {
                GlassCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "📦 待取快递（近5天）",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = snutColors.textPrimary
                                )
                                Surface(
                                    color = if (pendingPickups.isNotEmpty()) {
                                        if (snutColors.isDark) Color(0x2CF59E0B) else Color(0xFFFEF3C7)
                                    } else {
                                        snutColors.surfaceMuted
                                    },
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = when {
                                            pendingPickups.isNotEmpty() -> "${pendingPickups.size} 件待取"
                                            pickedUpList.isNotEmpty() -> "已全取"
                                            else -> "暂无"
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (pendingPickups.isNotEmpty()) {
                                            if (snutColors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                        } else {
                                            snutColors.textSecondary
                                        },
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (pickedUpList.isNotEmpty()) {
                                    Surface(
                                        color = snutColors.surfaceMuted,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { showPickedUpHistory = !showPickedUpHistory }
                                    ) {
                                        Text(
                                            text = if (showPickedUpHistory) "收起" else "已取(${pickedUpList.size})",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = snutColors.textSecondary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Surface(
                                    color = snutColors.accentSoft,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            smsGranted = com.snut.assistant.data.PickupCodeHelper.hasSmsPermission(context)
                                            smsReloadTick++
                                            com.snut.assistant.widget.TodoWidgetProvider.updateAllWidgets(context)
                                        }
                                ) {
                                    Text(
                                        text = "↻ 刷新",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = snutColors.accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        if (pendingPickups.isEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = if (scannedSmsCount == 0) {
                                        "近 5 天未读到短信（小米/澎湃 OS 需在系统设置开启「通知类短信」）"
                                    } else {
                                        "近 5 天已扫描 $scannedSmsCount 条短信，暂无未取快递"
                                    },
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    color = snutColors.textSecondary
                                )
                                if (scannedSmsCount == 0) {
                                    Surface(
                                        color = snutColors.surfaceMuted,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                com.snut.assistant.data.PermissionGuideHelper.openSmsSettings(context)
                                            }
                                    ) {
                                        Text(
                                            text = "⚙️ 去开启「通知类短信」›",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = snutColors.accent,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        pendingPickups.forEach { pkg ->
                            Surface(
                                color = if (snutColors.isDark) Color(0x1FF59E0B) else Color(0xFFFFFBEB),
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(0.7.dp, Color(0xFFF59E0B).copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 11.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = pkg.code,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (snutColors.isDark) Color(0xFFFDE68A) else Color(0xFFB45309)
                                            )
                                            Surface(
                                                color = if (snutColors.isDark) Color(0x28FFFFFF) else Color.White.copy(alpha = 0.85f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = pkg.station,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = snutColors.textPrimary,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                )
                                            }
                                        }
                                        val detail = buildString {
                                            if (pkg.locationHint.isNotBlank()) append(pkg.locationHint)
                                            else append(pkg.rawPreview)
                                        }
                                        Text(
                                            text = detail,
                                            fontSize = 10.5.sp,
                                            color = snutColors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                    Surface(
                                        color = Color(0xFF16A34A),
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                com.snut.assistant.data.PickupCodeHelper.markPickedUp(context, pkg.id)
                                            }
                                    ) {
                                        Text(
                                            text = "✓ 已取",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (showPickedUpHistory && pickedUpList.isNotEmpty()) {
                            pickedUpList.take(8).forEach { pkg ->
                                Surface(
                                    color = snutColors.surfaceMuted,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "✓ ${pkg.code} · ${pkg.station}",
                                            fontSize = 11.5.sp,
                                            color = snutColors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = snutColors.cardBg,
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    com.snut.assistant.data.PickupCodeHelper.unmarkPickedUp(context, pkg.id)
                                                }
                                        ) {
                                            Text(
                                                text = "恢复未取",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = snutColors.accent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick-add card
        item {
            GlassCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draftTitle,
                            onValueChange = { draftTitle = it },
                            placeholder = { Text("随手记一条待办...", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (draftTitle.isNotBlank()) {
                                    TodoStore.add(context, draftTitle, draftNote, draftRemindAt)
                                    draftTitle = ""
                                    draftNote = ""
                                    draftRemindAt = null
                                    showNoteField = false
                                    onRefresh()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text("添加", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    if (showNoteField) {
                        OutlinedTextField(
                            value = draftNote,
                            onValueChange = { draftNote = it },
                            placeholder = { Text("补充备注（如：下午5点前 / 东门驿站）", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    // Quick due-time preset row (TickTick / Apple Reminders style: set Deadline -> Reminder follows!)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            Text("截止：", fontSize = 11.sp, color = snutColors.textSecondary)
                        }
                        item {
                            Surface(
                                color = if (draftRemindAt != null) {
                                    if (snutColors.isDark) Color(0x2CF59E0B) else Color(0xFFFEF3C7)
                                } else {
                                    snutColors.surfaceMuted
                                },
                                shape = RoundedCornerShape(99.dp),
                                modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable {
                                    if (draftRemindAt != null) {
                                        draftRemindAt = null
                                    } else {
                                        openDateTimePicker(draftRemindAt) { draftRemindAt = it }
                                    }
                                }
                            ) {
                                Text(
                                    text = if (draftRemindAt != null) "📅 ${formatRemindShort(draftRemindAt)} ✕" else "📅 自选截止",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (draftRemindAt != null) {
                                        if (snutColors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                    } else {
                                        snutColors.textSecondary
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        item {
                            Surface(
                                color = snutColors.surfaceMuted,
                                shape = RoundedCornerShape(99.dp),
                                modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable { draftRemindAt = presetDueMillis(0, 18, 0) }
                            ) {
                                Text("今天18点", fontSize = 10.5.sp, color = snutColors.textSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        item {
                            Surface(
                                color = snutColors.surfaceMuted,
                                shape = RoundedCornerShape(99.dp),
                                modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable { draftRemindAt = presetDueMillis(0, 22, 0) }
                            ) {
                                Text("今晚22点", fontSize = 10.5.sp, color = snutColors.textSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        item {
                            Surface(
                                color = snutColors.surfaceMuted,
                                shape = RoundedCornerShape(99.dp),
                                modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable { draftRemindAt = presetDueMillis(1, 9, 0) }
                            ) {
                                Text("明天9点", fontSize = 10.5.sp, color = snutColors.textSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showNoteField) "收起备注" else "+ 备注",
                            fontSize = 11.5.sp,
                            color = snutColors.accent,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .padding(end = 2.dp)
                                .clickable { showNoteField = !showNoteField }
                        )
                        Surface(
                            color = if (snutColors.isDark) Color(0x2CF59E0B) else Color(0xFFFFFBEB),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(0.7.dp, if (snutColors.isDark) Color(0x55F59E0B) else Color(0xFFFDE68A)),
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable { showTodoRemindSettings = true }
                        ) {
                            Text(
                                text = "🔔 提醒设置",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (snutColors.isDark) Color(0xFFFCD34D) else Color(0xFFD97706),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        if (todoItems.isNotEmpty()) {
                            Surface(
                                color = if (multiSelectMode) Color(0xFFDC2626) else snutColors.surfaceMuted,
                                shape = RoundedCornerShape(99.dp),
                                modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable {
                                    multiSelectMode = !multiSelectMode
                                    if (multiSelectMode) {
                                        reorderMode = false
                                    } else {
                                        selectedIds = emptySet()
                                    }
                                }
                            ) {
                                Text(
                                    text = if (multiSelectMode) "退出多选" else "☑️ 多选",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (multiSelectMode) Color.White else snutColors.textSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (pending.size > 1 && !multiSelectMode) {
                            Surface(
                                color = if (reorderMode) snutColors.accent else snutColors.surfaceMuted,
                                shape = RoundedCornerShape(99.dp),
                                modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable { reorderMode = !reorderMode }
                            ) {
                                Text(
                                    text = if (reorderMode) "完成排序" else "↕ 排序",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (reorderMode) Color.White else snutColors.textSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (!multiSelectMode) {
                            Surface(
                                color = if (snutColors.isDark) Color(0x2810B981) else Color(0xFFECFDF5),
                                shape = RoundedCornerShape(99.dp),
                                border = BorderStroke(0.7.dp, if (snutColors.isDark) Color(0x5510B981) else Color(0xFFA7F3D0)),
                                modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable { showTodoWidgetPinDialog = true }
                            ) {
                                Text(
                                    text = "📌 一键添加小部件",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (snutColors.isDark) Color(0xFF6EE7B7) else Color(0xFF059669),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Batch Multi-Select Delete Action Bar
        if (multiSelectMode) {
            item {
                val visibleAllIds = remember(pending, completed, showCompleted) {
                    (pending.map { it.id } + if (showCompleted) completed.map { it.id } else emptyList()).toSet()
                }
                val allSelected = visibleAllIds.isNotEmpty() && selectedIds.containsAll(visibleAllIds)
                Surface(
                    color = if (snutColors.isDark) Color(0x2CEF4444) else Color(0xFFFEF2F2),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, if (snutColors.isDark) Color(0x55EF4444) else Color(0xFFFECACA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "已选 ${selectedIds.size} 项",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (snutColors.isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                selectedIds = if (allSelected) emptySet() else visibleAllIds
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(if (allSelected) "取消全选" else "全选", fontSize = 12.sp)
                        }
                        Button(
                            enabled = selectedIds.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(9.dp),
                            onClick = { showBatchDeleteConfirm = true }
                        ) {
                            Text("🗑️ 删除 (${selectedIds.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (pending.isEmpty()) {
            item {
                GlassCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 26.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("🎉", fontSize = 28.sp)
                        Text(
                            text = "暂无待办事项",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = snutColors.textPrimary
                        )
                        Text(
                            text = "添加后可同步显示在桌面「待办清单」小部件和常驻通知栏，点右侧圆圈 ✓ 一键划掉",
                            fontSize = 11.5.sp,
                            color = snutColors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(pending.size, key = { pending[it].id }) { idx ->
                val item = pending[idx]
                val isSelected = item.id in selectedIds
                val todoHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                val todoAnimScope = rememberCoroutineScope()
                var isCompleting by remember(item.id) { mutableStateOf(false) }
                val cardScale by animateFloatAsState(
                    targetValue = if (isCompleting) 0.96f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                    label = "todoCardScale"
                )
                val cardAlpha by animateFloatAsState(
                    targetValue = if (isCompleting) 0.35f else 1f,
                    animationSpec = tween(durationMillis = 220),
                    label = "todoCardAlpha"
                )
                val btnScale by animateFloatAsState(
                    targetValue = if (isCompleting) 1.12f else 1f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                    label = "todoBtnScale"
                )
                GlassCard(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .animateItem()
                        .graphicsLayer {
                            scaleX = cardScale
                            scaleY = cardScale
                            alpha = cardAlpha
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(item.id, multiSelectMode) {
                                detectTapGestures(
                                    onLongPress = {
                                        multiSelectMode = true
                                        reorderMode = false
                                        selectedIds = selectedIds + item.id
                                    },
                                    onTap = {
                                        if (multiSelectMode) {
                                            selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                                        } else {
                                            editingTodoItem = item
                                        }
                                    }
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = item.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = snutColors.textPrimary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = item.note,
                                        fontSize = 11.5.sp,
                                        color = snutColors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val dueTs = item.remindAtMillis?.takeIf { it > 0L }
                                if (dueTs != null) {
                                    val (badgeText, isOverdue, isUrgentDue) = formatDueBadge(dueTs)
                                    val badgeBg = when {
                                        isOverdue -> if (snutColors.isDark) Color(0x2CEF4444) else Color(0xFFFEF2F2)
                                        isUrgentDue -> if (snutColors.isDark) Color(0x2CF59E0B) else Color(0xFFFEF3C7)
                                        else -> if (snutColors.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF)
                                    }
                                    val badgeFg = when {
                                        isOverdue -> if (snutColors.isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                                        isUrgentDue -> if (snutColors.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                        else -> snutColors.accent
                                    }
                                    Surface(
                                        color = badgeBg,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = badgeFg,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        color = snutColors.surfaceMuted,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "✏️ 编辑 / 设截止",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = snutColors.textSecondary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (!multiSelectMode) {
                                    Surface(
                                        color = if (snutColors.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                            CalendarExportHelper.addTodoToSystemCalendar(context, item)
                                        }
                                    ) {
                                        Text(
                                            text = "📅 加日历",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (snutColors.isDark) Color(0xFF7DD3FC) else Color(0xFF1D4ED8),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (multiSelectMode) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (isSelected) Color(0xFFDC2626) else snutColors.surfaceMuted)
                                    .border(1.5.dp, if (isSelected) Color(0xFFDC2626) else Color(0xFF94A3B8), RoundedCornerShape(7.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Text("✓", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else if (reorderMode) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    color = if (idx > 0) (if (snutColors.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF)) else snutColors.surfaceMuted,
                                    shape = RoundedCornerShape(7.dp),
                                    modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable(enabled = idx > 0) {
                                        TodoStore.movePending(context, item.id, -1)
                                        onRefresh()
                                    }
                                ) {
                                    Text(
                                        text = "▲",
                                        fontSize = 11.sp,
                                        color = if (idx > 0) snutColors.accent else snutColors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    color = if (idx < pending.lastIndex) (if (snutColors.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF)) else snutColors.surfaceMuted,
                                    shape = RoundedCornerShape(7.dp),
                                    modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable(enabled = idx < pending.lastIndex) {
                                        TodoStore.movePending(context, item.id, +1)
                                        onRefresh()
                                    }
                                ) {
                                    Text(
                                        text = "▼",
                                        fontSize = 11.sp,
                                        color = if (idx < pending.lastIndex) snutColors.accent else snutColors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        } else {
                            // Clear action pill ("○ 完成" -> pops green "✓ 完成" with haptic & smooth glide out)
                            Surface(
                                color = if (isCompleting) Color(0xFF10B981)
                                else if (snutColors.isDark) Color(0x2210B981) else Color(0xFFF0FDF4),
                                shape = RoundedCornerShape(99.dp),
                                border = BorderStroke(
                                    width = if (isCompleting) 1.dp else 0.9.dp,
                                    color = if (isCompleting) Color(0xFF10B981)
                                    else if (snutColors.isDark) Color(0x5510B981) else Color(0xFF86EFAC)
                                ),
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = btnScale
                                        scaleY = btnScale
                                    }
                                    .clickable(enabled = !isCompleting) {
                                        isCompleting = true
                                        todoHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                        todoAnimScope.launch {
                                            delay(230L)
                                            TodoStore.toggleDone(context, item.id)
                                            onRefresh()
                                        }
                                    }
                            ) {
                                Text(
                                    text = if (isCompleting) "✓ 已划掉" else "○ 标为完成",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCompleting) Color.White
                                    else if (snutColors.isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (completed.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showCompleted) "▾ 已完成 (${completed.size})" else "▸ 已完成 (${completed.size})",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = snutColors.textSecondary,
                        modifier = Modifier.clickable { showCompleted = !showCompleted }
                    )
                    if (showCompleted) {
                        Text(
                            text = "清空已完成",
                            fontSize = 11.5.sp,
                            color = Color(0xFFEF4444),
                            modifier = Modifier.clickable {
                                TodoStore.clearCompleted(context)
                                onRefresh()
                            }
                        )
                    }
                }
            }
            if (showCompleted) {
                items(completed, key = { "done_${it.id}" }) { item ->
                    val isSelected = item.id in selectedIds
                    val doneHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                    Surface(
                        color = snutColors.surfaceMuted.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .clip(RoundedCornerShape(12.dp)).clickable(enabled = multiSelectMode) {
                                selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    fontSize = 13.sp,
                                    color = snutColors.textSecondary,
                                    textDecoration = TextDecoration.LineThrough
                                )
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = item.note,
                                        fontSize = 11.sp,
                                        color = snutColors.textSecondary.copy(alpha = 0.75f)
                                    )
                                }
                            }
                            if (multiSelectMode) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSelected) Color(0xFFDC2626) else snutColors.cardBg)
                                        .border(1.5.dp, if (isSelected) Color(0xFFDC2626) else Color(0xFF94A3B8), RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                Text(
                                    text = "删除",
                                    fontSize = 11.sp,
                                    color = Color(0xFFEF4444),
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .clickable {
                                            TodoStore.delete(context, item.id)
                                            onRefresh()
                                        }
                                )
                                Surface(
                                    color = snutColors.accentSoft,
                                    shape = RoundedCornerShape(99.dp),
                                    modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable {
                                        doneHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        TodoStore.toggleDone(context, item.id)
                                        onRefresh()
                                    }
                                ) {
                                    Text(
                                        text = "恢复待办",
                                        color = snutColors.accent,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Modern 1-tap Compose Due-Time Picker (TickTick / Apple Reminders style):
 * Day chips + Quick Time Grid + Instant +/- Hour/Minute Steppers + Optional Date Jump.
 */
@Composable
private fun TodoDueTimePickerDialog(
    initialMillis: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long?) -> Unit
) {
    val context = LocalContext.current
    val snutColors = LocalSnutColors.current
    val baseCal = remember(initialMillis) {
        Calendar.getInstance().apply {
            if (initialMillis != null && initialMillis > System.currentTimeMillis()) {
                timeInMillis = initialMillis
            } else {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
            }
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    var year by remember { mutableIntStateOf(baseCal.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(baseCal.get(Calendar.MONTH)) }
    var day by remember { mutableIntStateOf(baseCal.get(Calendar.DAY_OF_MONTH)) }
    var hour by remember { mutableIntStateOf(baseCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(baseCal.get(Calendar.MINUTE)) }

    fun currentMillis(): Long = Calendar.getInstance().apply {
        set(year, month, day, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun applyDayOffset(offsetDays: Int) {
        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offsetDays) }
        year = c.get(Calendar.YEAR)
        month = c.get(Calendar.MONTH)
        day = c.get(Calendar.DAY_OF_MONTH)
    }

    val previewText = remember(year, month, day, hour, minute) {
        SimpleDateFormat("MM月dd日 (E) HH:mm", Locale.CHINA).format(Date(currentMillis()))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("📅 选择截止时间", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    text = previewText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = snutColors.accent
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // 1. Quick Date Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val dayChips = listOf(0 to "今天", 1 to "明天", 2 to "后天", 3 to "3天后", 7 to "下周")
                    items(dayChips) { (offset, label) ->
                        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
                        val selected = year == c.get(Calendar.YEAR) &&
                            month == c.get(Calendar.MONTH) &&
                            day == c.get(Calendar.DAY_OF_MONTH)
                        Surface(
                            color = if (selected) snutColors.accent else snutColors.surfaceMuted,
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable { applyDayOffset(offset) }
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else snutColors.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    item {
                        Surface(
                            color = snutColors.surfaceMuted,
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable {
                                android.app.DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        year = y
                                        month = m
                                        day = d
                                    },
                                    year, month, day
                                ).show()
                            }
                        ) {
                            Text(
                                text = "其他日期 ▾",
                                fontSize = 11.5.sp,
                                color = snutColors.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // 2. Quick Time Grid (2 rows x 4 cols)
                val quickTimes = listOf(
                    listOf(8 to 0, 10 to 0, 12 to 0, 14 to 0),
                    listOf(18 to 0, 20 to 0, 22 to 0, 23 to 59)
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickTimes.forEach { rowTimes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowTimes.forEach { (h, m) ->
                                val selected = hour == h && minute == m
                                Surface(
                                    color = if (selected) snutColors.accent else snutColors.surfaceMuted,
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp)).clickable {
                                            hour = h
                                            minute = m
                                        }
                                ) {
                                    Text(
                                        text = String.format(Locale.CHINA, "%02d:%02d", h, m),
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else snutColors.textPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Precision Hour / Minute +/- Steppers (no clunky clock dial!)
                Surface(
                    color = snutColors.surfaceMuted,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = snutColors.cardBg,
                                shape = CircleShape,
                                modifier = Modifier.size(30.dp).clip(CircleShape).clickable { hour = (hour + 23) % 24 }
                            ) { Box(contentAlignment = Alignment.Center) { Text("−", fontWeight = FontWeight.Bold, color = snutColors.textPrimary) } }
                            Text(
                                text = String.format(Locale.CHINA, "%02d时", hour),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = snutColors.textPrimary
                            )
                            Surface(
                                color = snutColors.cardBg,
                                shape = CircleShape,
                                modifier = Modifier.size(30.dp).clip(CircleShape).clickable { hour = (hour + 1) % 24 }
                            ) { Box(contentAlignment = Alignment.Center) { Text("+", fontWeight = FontWeight.Bold, color = snutColors.textPrimary) } }
                        }
                        Text(":", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = snutColors.textSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = snutColors.cardBg,
                                shape = CircleShape,
                                modifier = Modifier.size(30.dp).clip(CircleShape).clickable { minute = (minute + 55) % 60 }
                            ) { Box(contentAlignment = Alignment.Center) { Text("−", fontWeight = FontWeight.Bold, color = snutColors.textPrimary) } }
                            Text(
                                text = String.format(Locale.CHINA, "%02d分", minute),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = snutColors.textPrimary
                            )
                            Surface(
                                color = snutColors.cardBg,
                                shape = CircleShape,
                                modifier = Modifier.size(30.dp).clip(CircleShape).clickable { minute = (minute + 5) % 60 }
                            ) { Box(contentAlignment = Alignment.Center) { Text("+", fontWeight = FontWeight.Bold, color = snutColors.textPrimary) } }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(currentMillis()) }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

