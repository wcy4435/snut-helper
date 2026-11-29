package com.snut.assistant

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.snut.assistant.data.AssignmentEntity
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.ui.LoginTarget
import com.snut.assistant.ui.MainViewModel
import com.snut.assistant.ui.WebLoginScreen
import java.util.Calendar

private val AppColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF0EA5E9),
    background = Color(0xFFEFF4FC),
    surface = Color(0xCCFFFFFF),
    surfaceVariant = Color(0xFFEEF2F6),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContent {
            MaterialTheme(colorScheme = AppColorScheme) {
                SnutAssistantRoot()
            }
        }
    }
}

@Composable
private fun LiquidGlassBackdrop(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFEAF2FF),
                        Color(0xFFF6F9FF),
                        Color(0xFFE7F5FA)
                    )
                )
            )
    ) {
        // Smooth radial-gradient glow orbs (no rectangular blur clipping seams)
        Box(
            modifier = Modifier
                .size(340.dp)
                .offset(x = (-80).dp, y = (-60).dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x6693C5FD), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .size(320.dp)
                .align(Alignment.TopEnd)
                .offset(x = 80.dp, y = 70.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x5567E8F9), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .size(360.dp)
                .align(Alignment.BottomCenter)
                .offset(x = (-20).dp, y = 90.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x4DA5B4FC), Color.Transparent)
                    )
                )
        )
        content()
    }
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    alpha: Float = 0.72f,
    content: @Composable () -> Unit
) {
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.95f),
            Color.White.copy(alpha = 0.45f)
        )
    )
    // Use Box instead of Surface(shadowElevation) so translucent fill doesn't show a muddy gray shadow box behind it
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = alpha))
            .border(1.dp, borderBrush, shape)
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnutAssistantRoot(vm: MainViewModel = viewModel()) {
    val courses by vm.courses.collectAsState()
    val assignments by vm.assignments.collectAsState()
    val uiState by vm.uiState.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeLogin by remember { mutableStateOf<LoginTarget?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val loginTarget = activeLogin
    if (loginTarget != null) {
        WebLoginScreen(
            target = loginTarget,
            onBack = { activeLogin = null },
            onCaptured = { cookies, url ->
                activeLogin = null
                when (loginTarget) {
                    LoginTarget.SNUT -> vm.saveSnutSession(cookies, url)
                    LoginTarget.CHAOXING -> vm.saveChaoxingSession(cookies)
                }
            }
        )
        return
    }

    val tabTitles = listOf("课程表", "学习通作业", "账号与提醒")

    LiquidGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color(0xFF0F172A)
                    ),
                    title = {
                        Column {
                            Text(
                                text = tabTitles[selectedTab],
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "陕西理工大学 · 课表与学习通助手",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                if (selectedTab != 2) {
                    FloatingActionButton(
                        onClick = { vm.syncAll() },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                        contentColor = Color.White
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "立即同步")
                    }
                }
            },
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    GlassCard(
                        shape = RoundedCornerShape(28.dp),
                        alpha = 0.78f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            tonalElevation = 0.dp
                        ) {
                            val itemColors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary
                            )
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                colors = itemColors,
                                icon = { Icon(Icons.Default.CalendarMonth, null) },
                                label = { Text("课表") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                colors = itemColors,
                                icon = { Icon(Icons.AutoMirrored.Filled.Assignment, null) },
                                label = { Text("作业") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                colors = itemColors,
                                icon = { Icon(Icons.Default.Settings, null) },
                                label = { Text("设置") }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (uiState.isSyncing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (!uiState.statusMessage.isNullOrBlank()) {
                    Surface(
                        color = Color(0xCCEFF6FF),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF1E40AF),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                when (selectedTab) {
                    0 -> ScheduleTab(
                        courses = courses,
                        onGoLogin = { activeLogin = LoginTarget.SNUT },
                        onSaveCourse = vm::saveCourse,
                        onDeleteCourse = vm::deleteCourse
                    )
                    1 -> AssignmentsTab(
                        assignments = assignments,
                        onGoLogin = { activeLogin = LoginTarget.CHAOXING }
                    )
                    2 -> SettingsTab(
                        snutLoggedIn = uiState.snutLoggedIn,
                        chaoxingLoggedIn = uiState.chaoxingLoggedIn,
                        notify24h = uiState.notify24h,
                        notify2h = uiState.notify2h,
                        classRemindMinutes = uiState.classRemindMinutes,
                        homeworkHours1 = uiState.homeworkHours1,
                        homeworkHours2 = uiState.homeworkHours2,
                        onLoginSnut = { activeLogin = LoginTarget.SNUT },
                        onLoginChaoxing = { activeLogin = LoginTarget.CHAOXING },
                        onSyncNow = { vm.syncAll() },
                        onTestNotify = { vm.sendTestNotification() },
                        onToggle24h = vm::toggleNotify24h,
                        onToggle2h = vm::toggleNotify2h,
                        onSetClassRemindMinutes = vm::setClassRemindMinutes,
                        onSetHomeworkHours1 = vm::setHomeworkHours1,
                        onSetHomeworkHours2 = vm::setHomeworkHours2,
                        onClearSessions = { vm.clearSessions() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleTab(
    courses: List<CourseEntity>,
    onGoLogin: () -> Unit,
    onSaveCourse: (CourseEntity) -> Unit,
    onDeleteCourse: (Long) -> Unit
) {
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
    var selectedDay by remember { mutableIntStateOf(todayIso) }
    var editingCourse by remember { mutableStateOf<CourseEntity?>(null) }
    val shortDays = listOf("一", "二", "三", "四", "五", "六", "日")
    val fullDays = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val accentPalette = listOf(
        Color(0xFF2563EB),
        Color(0xFF0EA5E9),
        Color(0xFF8B5CF6),
        Color(0xFF10B981),
        Color(0xFFF59E0B)
    )

    editingCourse?.let { target ->
        CourseEditorDialog(
            initial = target,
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
            } else null
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassCard(
            shape = RoundedCornerShape(18.dp),
            alpha = 0.72f,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                shortDays.forEachIndexed { index, label ->
                    val day = index + 1
                    val isSelected = selectedDay == day
                    val isToday = todayIso == day
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                            .clickable { selectedDay = day }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isSelected -> Color.White
                                isToday -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                        if (isToday) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) Color.White else MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${fullDays[selectedDay - 1]}课程（点击卡片可调课）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = {
                editingCourse = CourseEntity(
                    id = 0L,
                    name = "",
                    teacher = "",
                    location = "",
                    dayOfWeek = selectedDay,
                    startSection = 1,
                    endSection = 2,
                    weeksText = "第1-16周"
                )
            }) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("手动添课")
            }
        }

        val dayCourses = courses.filter { it.dayOfWeek == selectedDay }
        if (dayCourses.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.CalendarMonth,
                title = if (courses.isEmpty()) "暂未导入教务课表" else "${fullDays[selectedDay - 1]}没有安排课程",
                subtitle = if (courses.isEmpty()) "可登录教务系统同步，或点击上方「手动添课」本地添加课程" else "点击上方「手动添课」可添加调课/补课安排",
                actionLabel = if (courses.isEmpty()) "去登录教务系统" else null,
                onAction = onGoLogin
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(dayCourses) { course ->
                    val accent = accentPalette[(course.name.hashCode().let { if (it < 0) -it else it }) % accentPalette.size]
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingCourse = course }
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(104.dp)
                                    .background(accent)
                            )
                            Column(
                                modifier = Modifier
                                    .padding(14.dp)
                                    .weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = accent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "第 ${course.startSection}-${course.endSection} 节 · ${sectionTimeRange(course.startSection, course.endSection)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = course.weeksText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = course.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.LocationOn,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = course.location.ifBlank { "地点待定" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Person,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = course.teacher.ifBlank { "教师未知" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
}

@Composable
private fun AssignmentsTab(
    assignments: List<AssignmentEntity>,
    onGoLogin: () -> Unit
) {
    var filterMode by remember { mutableIntStateOf(0) }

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
    fun isExpired(hw: AssignmentEntity): Boolean =
        (hw.deadlineEpochMillis != null && hw.deadlineEpochMillis <= now) ||
            hw.statusText.contains("已过期") ||
            hw.statusText.contains("已截止")

    val pendingCount = assignments.count { !it.isSubmitted && !isExpired(it) }
    val urgentCount = assignments.count {
        !it.isSubmitted && it.deadlineEpochMillis != null &&
            it.deadlineEpochMillis > now &&
            it.deadlineEpochMillis - now <= 24 * 3600_000L
    }

    val filtered = when (filterMode) {
        0 -> assignments.filter { !it.isSubmitted && !isExpired(it) }
        1 -> assignments.filter { it.isSubmitted }
        2 -> assignments.filter { !it.isSubmitted && isExpired(it) }
        else -> assignments
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryMiniCard(
                label = "待完成",
                value = "${pendingCount} 项",
                accent = Color(0xFF2563EB),
                modifier = Modifier.weight(1f)
            )
            SummaryMiniCard(
                label = "24h 内截止",
                value = "${urgentCount} 项",
                accent = if (urgentCount > 0) Color(0xFFDC2626) else Color(0xFF10B981),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("待完成", "已提交", "已截止", "全部").forEachIndexed { idx, label ->
                FilterChip(
                    selected = filterMode == idx,
                    onClick = { filterMode = idx },
                    label = { Text(label) }
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { hw ->
                val remainingMs = hw.deadlineEpochMillis?.minus(System.currentTimeMillis())
                val urgencyColor = when {
                    hw.isSubmitted -> Color(0xFF10B981)
                    remainingMs == null -> Color(0xFF2563EB)
                    remainingMs <= 0 -> Color(0xFF64748B)
                    remainingMs <= 24 * 3600_000L -> Color(0xFFDC2626)
                    remainingMs <= 72 * 3600_000L -> Color(0xFFF59E0B)
                    else -> Color(0xFF2563EB)
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color(0x99F1F5F9),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = hw.courseName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF334155),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = urgencyColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    text = formatCountdownBadge(hw),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = urgencyColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = hw.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "截止：${hw.deadlineText}  ·  ${hw.statusText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    snutLoggedIn: Boolean,
    chaoxingLoggedIn: Boolean,
    notify24h: Boolean,
    notify2h: Boolean,
    classRemindMinutes: Int,
    homeworkHours1: Int,
    homeworkHours2: Int,
    onLoginSnut: () -> Unit,
    onLoginChaoxing: () -> Unit,
    onSyncNow: () -> Unit,
    onTestNotify: () -> Unit,
    onToggle24h: (Boolean) -> Unit,
    onToggle2h: (Boolean) -> Unit,
    onSetClassRemindMinutes: (Int) -> Unit,
    onSetHomeworkHours1: (Int) -> Unit,
    onSetHomeworkHours2: (Int) -> Unit,
    onClearSessions: () -> Unit
) {
    var customInputTitle by remember { mutableStateOf<String?>(null) }
    var customInputUnit by remember { mutableStateOf("") }
    var customInputInitial by remember { mutableStateOf("") }
    var customInputCallback by remember { mutableStateOf<(Int) -> Unit>({}) }

    customInputTitle?.let { title ->
        var text by remember(title) { mutableStateOf(customInputInitial) }
        AlertDialog(
            onDismissRequest = { customInputTitle = null },
            title = { Text(title) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { s -> text = s.filter { it.isDigit() } },
                    label = { Text("请输入数字（单位：$customInputUnit）") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    text.toIntOrNull()?.let { customInputCallback(it) }
                    customInputTitle = null
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { customInputTitle = null }) { Text("取消") }
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AccountCard(
                icon = Icons.Default.School,
                title = "陕西理工大学教务系统",
                subtitle = "用于同步本学期课程表与上课教室",
                connected = snutLoggedIn,
                buttonText = if (snutLoggedIn) "重新登录教务" else "登录教务系统",
                onClick = onLoginSnut
            )
        }

        item {
            AccountCard(
                icon = Icons.AutoMirrored.Filled.Assignment,
                title = "超星学习通",
                subtitle = "支持手机号+密码或手机验证码登录",
                connected = chaoxingLoggedIn,
                buttonText = if (chaoxingLoggedIn) "重新登录学习通" else "登录学习通",
                onClick = onLoginChaoxing
            )
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "自定义通知与同步设置",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text("上课前提醒：提前 $classRemindMinutes 分钟", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 15, 20, 30).forEach { mins ->
                            FilterChip(
                                selected = classRemindMinutes == mins,
                                onClick = { onSetClassRemindMinutes(mins) },
                                label = { Text("${mins}分") }
                            )
                        }
                        FilterChip(
                            selected = classRemindMinutes !in listOf(10, 15, 20, 30),
                            onClick = {
                                customInputTitle = "自定义上课提醒时间"
                                customInputUnit = "分钟"
                                customInputInitial = classRemindMinutes.toString()
                                customInputCallback = onSetClassRemindMinutes
                            },
                            label = { Text("自定义") }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("作业第一次提醒（提前 ${homeworkHours1} 小时）", style = MaterialTheme.typography.bodyMedium)
                            Text("支持自定义提前小时数", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = notify24h, onCheckedChange = onToggle24h)
                    }
                    if (notify24h) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(12, 24, 48).forEach { h ->
                                FilterChip(
                                    selected = homeworkHours1 == h,
                                    onClick = { onSetHomeworkHours1(h) },
                                    label = { Text("${h}h") }
                                )
                            }
                            FilterChip(
                                selected = homeworkHours1 !in listOf(12, 24, 48),
                                onClick = {
                                    customInputTitle = "自定义作业第一次提醒"
                                    customInputUnit = "小时"
                                    customInputInitial = homeworkHours1.toString()
                                    customInputCallback = onSetHomeworkHours1
                                },
                                label = { Text("自定义") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("作业紧急提醒（提前 ${homeworkHours2} 小时）", style = MaterialTheme.typography.bodyMedium)
                            Text("临近截止强提醒避免漏交", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = notify2h, onCheckedChange = onToggle2h)
                    }
                    if (notify2h) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2, 4, 6).forEach { h ->
                                FilterChip(
                                    selected = homeworkHours2 == h,
                                    onClick = { onSetHomeworkHours2(h) },
                                    label = { Text("${h}h") }
                                )
                            }
                            FilterChip(
                                selected = homeworkHours2 !in listOf(1, 2, 4, 6),
                                onClick = {
                                    customInputTitle = "自定义作业紧急提醒"
                                    customInputUnit = "小时"
                                    customInputInitial = homeworkHours2.toString()
                                    customInputCallback = onSetHomeworkHours2
                                },
                                label = { Text("自定义") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onSyncNow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("立即同步")
                        }
                        OutlinedButton(
                            onClick = onTestNotify,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("测试通知")
                        }
                    }
                    OutlinedButton(
                        onClick = onClearSessions,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                        border = BorderStroke(1.dp, Color(0xFFFECACA)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("清除本地登录会话")
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    connected: Boolean,
    buttonText: String,
    onClick: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    color = if (connected) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (connected) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF16A34A),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (connected) "已连接" else "未登录",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (connected) Color(0xFF16A34A) else Color(0xFF64748B)
                        )
                    }
                }
            }
            Button(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(buttonText)
            }
        }
    }
}

@Composable
private fun SummaryMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(shape = RoundedCornerShape(24.dp)) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    shape = CircleShape,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!actionLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onAction, shape = RoundedCornerShape(12.dp)) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}

private fun sectionTimeRange(start: Int, end: Int): String {
    val starts = mapOf(
        1 to "08:00", 2 to "08:55", 3 to "10:00", 4 to "10:55",
        5 to "14:00", 6 to "14:55", 7 to "16:00", 8 to "16:55",
        9 to "19:00", 10 to "19:55", 11 to "20:50", 12 to "21:40"
    )
    val ends = mapOf(
        1 to "08:45", 2 to "09:40", 3 to "10:45", 4 to "11:40",
        5 to "14:45", 6 to "15:40", 7 to "16:45", 8 to "17:40",
        9 to "19:45", 10 to "20:40", 11 to "21:35", 12 to "22:25"
    )
    val s = starts[start] ?: return ""
    val e = ends[end] ?: return s
    return "$s-$e"
}

private fun formatCountdownBadge(hw: AssignmentEntity): String {
    if (hw.isSubmitted) return "已完成"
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

@Composable
private fun CourseEditorDialog(
    initial: CourseEntity,
    onDismiss: () -> Unit,
    onSave: (CourseEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(initial.name) }
    var teacher by remember { mutableStateOf(initial.teacher) }
    var location by remember { mutableStateOf(initial.location) }
    var dayOfWeek by remember { mutableIntStateOf(initial.dayOfWeek) }
    var startSec by remember { mutableStateOf(initial.startSection.toString()) }
    var endSec by remember { mutableStateOf(initial.endSection.toString()) }
    var weeksText by remember { mutableStateOf(initial.weeksText) }
    val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id > 0L) "本地调课 / 编辑课程" else "手动添加课程") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("课程名称") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayNames.forEachIndexed { idx, d ->
                        val day = idx + 1
                        FilterChip(
                            selected = dayOfWeek == day,
                            onClick = { dayOfWeek = day },
                            label = { Text(d) }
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
