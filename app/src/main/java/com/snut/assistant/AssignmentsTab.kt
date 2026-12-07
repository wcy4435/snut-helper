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
import com.snut.assistant.data.WeekUtils
import com.snut.assistant.ui.LoginTarget
import com.snut.assistant.ui.MainViewModel
import com.snut.assistant.ui.WebLoginScreen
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

    if (assignments.isEmpty()) {
        EmptyStateCard(
            icon = Icons.AutoMirrored.Filled.Assignment,
            title = "暂无学习通作业",
            subtitle = "登录超星学习通后将自动拉取各课程待交作业、考试及截止时间，并提前推送通知",
            actionLabel = "去登录学习通",
            onAction = onGoLogin
        )
        return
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
        // Compact single-row stats + filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xFFEFF6FF),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("待完成", fontSize = 11.5.sp, color = Color(0xFF475569))
                    Text("$animatedPending 项", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                }
            }
            Surface(
                color = if (urgentCount > 0) Color(0xFFFEF2F2) else Color(0xFFECFDF5),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("24h 内截止", fontSize = 11.5.sp, color = Color(0xFF475569))
                    Text(
                        "$animatedUrgent 项",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (urgentCount > 0) Color(0xFFDC2626) else Color(0xFF10B981)
                    )
                }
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
                                        color = if (isIgnored) Color(0xFFECFDF5) else Color(0xFFF1F5F9),
                                        shape = RoundedCornerShape(7.dp),
                                        modifier = Modifier.clickable { onToggleIgnore(hw.id) }
                                    ) {
                                        Text(
                                            text = if (isIgnored) "↺ 恢复" else "忽略",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isIgnored) Color(0xFF047857) else Color(0xFF64748B),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (!isIgnored) {
                                        Surface(
                                            color = Color(0xFFEFF6FF),
                                            shape = RoundedCornerShape(7.dp),
                                            modifier = Modifier.clickable {
                                                CalendarExportHelper.addHomeworkToSystemCalendar(hwCtx, hw)
                                            }
                                        ) {
                                            Text(
                                                text = "📅 加日历",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color(0xFF1D4ED8),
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

