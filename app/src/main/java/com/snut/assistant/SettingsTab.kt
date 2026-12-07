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


@Composable
internal fun SettingsTab(
    snutLoggedIn: Boolean,
    chaoxingLoggedIn: Boolean,
    savedSnutUsername: String,
    savedChaoxingPhone: String,
    isSyncing: Boolean,
    notify24h: Boolean,
    notify2h: Boolean,
    classRemindMinutes: Int,
    homeworkHours1: Int,
    homeworkHours2: Int,
    snutSyncIntervalHours: Int,
    chaoxingSyncIntervalHours: Int,
    isSummerSchedule: Boolean,
    persistentNextClassNotice: Boolean,
    themeMode: Int,
    appSkin: Int = 0,
    navBarWidthDp: Int,
    navBarHeightDp: Int,
    navBarBottomOffsetDp: Int,
    snutMaxPerHour: Int = 2,
    cxMaxPerHour: Int = 5,
    usageStats: AppUsageStats?,
    courses: List<CourseEntity>,
    currentTeachingWeek: Int,
    onLoginSnutPassword: (String, String) -> Unit,
    onLoginChaoxingPassword: (String, String) -> Unit,
    onWebLoginSnut: () -> Unit,
    onWebLoginChaoxing: () -> Unit,
    onSyncSnut: () -> Unit,
    onSyncChaoxing: () -> Unit,
    onCheckUpdate: () -> Unit,
    isCheckingUpdate: Boolean,
    onCheckNotice: () -> Unit,
    isCheckingNotice: Boolean,
    onTestNotify: () -> Unit,
    onToggle24h: (Boolean) -> Unit,
    onToggle2h: (Boolean) -> Unit,
    onSetClassRemindMinutes: (Int) -> Unit,
    onSetHomeworkHours1: (Int) -> Unit,
    onSetHomeworkHours2: (Int) -> Unit,
    onSetSnutSyncIntervalHours: (Int) -> Unit,
    onSetChaoxingSyncIntervalHours: (Int) -> Unit,
    onSetSummerSchedule: (Boolean) -> Unit,
    onTogglePersistentNextClass: (Boolean) -> Unit,
    onSetThemeMode: (Int) -> Unit,
    onSetAppSkin: (Int) -> Unit = {},
    onSetNavBarWidthDp: (Int) -> Unit,
    onSetNavBarHeightDp: (Int) -> Unit,
    onSetNavBarBottomOffsetDp: (Int) -> Unit,
    onResetNavBarLayout: () -> Unit,
    onSetSnutMaxPerHour: (Int) -> Unit = {},
    onSetCxMaxPerHour: (Int) -> Unit = {},
    onResetRateLimits: () -> Unit = {},
    onImportSharedCourses: (List<CourseEntity>, Boolean) -> Unit,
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

    var activeLoginDialog by remember { mutableStateOf<LoginTarget?>(null) }

    activeLoginDialog?.let { target ->
        val isSnut = target == LoginTarget.SNUT
        NativeLoginDialog(
            title = if (isSnut) "登录陕西理工大学教务系统" else "登录超星学习通",
            accountLabel = if (isSnut) "学号" else "学习通手机号",
            passwordLabel = if (isSnut) "教务直连密码（非统一认证）" else "学习通密码",
            initialAccount = if (isSnut) savedSnutUsername else savedChaoxingPhone,
            keyboardType = if (isSnut) KeyboardType.Text else KeyboardType.Phone,
            isSyncing = isSyncing,
            isSnut = isSnut,
            onDismiss = { activeLoginDialog = null },
            onSubmit = { acc, pwd ->
                activeLoginDialog = null
                if (isSnut) onLoginSnutPassword(acc, pwd) else onLoginChaoxingPassword(acc, pwd)
            },
            onWebFallback = {
                activeLoginDialog = null
                if (isSnut) onWebLoginSnut() else onWebLoginChaoxing()
            }
        )
    }

    val settingsTokens = LocalSnutColors.current
    val settingsListState = rememberLazyListState()
    val dynamicBottomPad = (navBarHeightDp + navBarBottomOffsetDp + 24).dp
    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        state = settingsListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = dynamicBottomPad),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. 最顶部：上课作息时间切换（冬季/北校区 vs 夏季/南校区）
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⏰ 上课作息时间",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = settingsTokens.textPrimary
                        )
                        Text(
                            text = "北校区全年按冬季执行",
                            fontSize = 10.5.sp,
                            color = settingsTokens.textSecondary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (!isSummerSchedule) settingsTokens.accentSoft else settingsTokens.surfaceMuted,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (!isSummerSchedule) 1.3.dp else 0.7.dp,
                                color = if (!isSummerSchedule) settingsTokens.accent else settingsTokens.cardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSetSummerSchedule(false) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "❄️ 冬季 / 北校区",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!isSummerSchedule) settingsTokens.accent else settingsTokens.textPrimary
                                )
                                Text(
                                    text = "下午 14:00 · 16:00\n晚上 19:00 - 20:50",
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    color = settingsTokens.textSecondary
                                )
                            }
                        }
                        Surface(
                            color = if (isSummerSchedule) (if (settingsTokens.isDark) Color(0x30F59E0B) else Color(0xFFFFFBEB)) else settingsTokens.surfaceMuted,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isSummerSchedule) 1.3.dp else 0.7.dp,
                                color = if (isSummerSchedule) Color(0xFFF59E0B) else settingsTokens.cardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSetSummerSchedule(true) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "☀️ 夏季 / 南校区",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSummerSchedule) (if (settingsTokens.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)) else settingsTokens.textPrimary
                                )
                                Text(
                                    text = "下午 14:30 · 16:30\n晚上 19:30 - 21:20",
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    color = settingsTokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            var showAdvancedRemindSync by remember { mutableStateOf(false) }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdvancedRemindSync = !showAdvancedRemindSync },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "⚙️ 提醒时间与后台同步设置",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "课前 ${classRemindMinutes} 分 · 作业 ${homeworkHours1}h/${homeworkHours2}h · 点此展开自定义",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                        Text(
                            text = if (showAdvancedRemindSync) "收起 ▲" else "展开 ▾",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2563EB)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("通知栏常驻「下一节课」（静音）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "下拉通知栏随时看下节教室，顺便提升后台存活率",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = persistentNextClassNotice,
                            onCheckedChange = onTogglePersistentNextClass
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSyncSnut,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("刷新教务", fontSize = 12.sp)
                        }
                        Button(
                            onClick = onSyncChaoxing,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("刷新学习通", fontSize = 12.sp)
                        }
                    }

                    AnimatedVisibility(visible = showAdvancedRemindSync) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(Color(0xFFF1F5F9)))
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
                    AnimatedVisibility(visible = notify24h) {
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
                    AnimatedVisibility(visible = notify2h) {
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

                    Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(Color(0xFFF1F5F9)))

                    val snutFreqText = when {
                        snutSyncIntervalHours <= 0 -> "仅手动"
                        snutSyncIntervalHours >= 24 && snutSyncIntervalHours % 24 == 0 -> "每 ${snutSyncIntervalHours / 24} 天"
                        else -> "每 ${snutSyncIntervalHours} 小时"
                    }
                    Text("教务后台自动同步：$snutFreqText", style = MaterialTheme.typography.bodyMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val snutOptions = listOf(0 to "关闭", 24 to "1天", 48 to "2天(默认)", 72 to "3天", 168 to "7天")
                        items(snutOptions) { (hrs, label) ->
                            FilterChip(
                                selected = snutSyncIntervalHours == hrs,
                                onClick = { onSetSnutSyncIntervalHours(hrs) },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }

                    val cxFreqText = when {
                        chaoxingSyncIntervalHours <= 0 -> "仅手动"
                        chaoxingSyncIntervalHours >= 24 && chaoxingSyncIntervalHours % 24 == 0 -> "每 ${chaoxingSyncIntervalHours / 24} 天"
                        else -> "每 ${chaoxingSyncIntervalHours} 小时"
                    }
                    Text("学习通后台自动同步：$cxFreqText", style = MaterialTheme.typography.bodyMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val cxOptions = listOf(0 to "关闭", 2 to "2小时", 4 to "4小时", 6 to "6小时", 12 to "12小时", 24 to "1天")
                        items(cxOptions) { (hrs, label) ->
                            FilterChip(
                                selected = chaoxingSyncIntervalHours == hrs,
                                onClick = { onSetChaoxingSyncIntervalHours(hrs) },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onTestNotify,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("测试通知", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onClearSessions,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                            border = BorderStroke(1.dp, Color(0xFFFECACA)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("清除会话", fontSize = 12.sp)
                        }
                    }
                        }
                    }
                }
            }
        }
        // Top: About, Updates, Anonymous User Stats, Feedback & Friendly Links Card
        item {
            val settingsContext = LocalContext.current
            val settingsScope = rememberCoroutineScope()
            var showFeedbackDialog by remember { mutableStateOf(false) }
            var showShareCalDialog by remember { mutableStateOf(false) }

            if (showShareCalDialog) {
                ScheduleShareAndCalendarDialog(
                    courses = courses,
                    currentTeachingWeek = currentTeachingWeek,
                    isSummerSchedule = isSummerSchedule,
                    onImportCourses = onImportSharedCourses,
                    onDismiss = { showShareCalDialog = false }
                )
            }

            if (showFeedbackDialog) {
                var feedbackCategory by remember { mutableStateOf("bug") }
                var feedbackContent by remember { mutableStateOf("") }
                var feedbackContactType by remember { mutableStateOf("QQ") }
                var feedbackContact by remember { mutableStateOf("") }
                var showNoContactWarning by remember { mutableStateOf(false) }
                var isSubmitting by remember { mutableStateOf(false) }
                var submitResultMsg by remember { mutableStateOf<String?>(null) }
                var submitSuccess by remember { mutableStateOf(false) }
                val contactTypes = listOf("QQ", "微信", "邮箱", "手机号")
                val contactPlaceholder = when (feedbackContactType) {
                    "QQ" -> "请输入 QQ 号"
                    "微信" -> "请输入微信号"
                    "邮箱" -> "请输入邮箱地址"
                    else -> "请输入手机号"
                }

                val doSubmitFeedback: () -> Unit = {
                    val formattedContact = if (feedbackContact.isBlank()) {
                        ""
                    } else {
                        "[$feedbackContactType] ${feedbackContact.trim()}"
                    }
                    settingsScope.launch {
                        isSubmitting = true
                        submitResultMsg = null
                        val res = AppStatsService.submitFeedback(
                            category = feedbackCategory,
                            content = feedbackContent,
                            contact = formattedContact
                        )
                        isSubmitting = false
                        res.fold(
                            onSuccess = {
                                submitSuccess = true
                                submitResultMsg = "提交成功，感谢你的反馈！"
                                delay(900)
                                showFeedbackDialog = false
                            },
                            onFailure = {
                                submitResultMsg = it.message ?: "提交失败，请稍后重试"
                            }
                        )
                    }
                }

                if (showNoContactWarning) {
                    AlertDialog(
                        onDismissRequest = { showNoContactWarning = false },
                        title = { Text("⚠️ 未填写联系方式", fontWeight = FontWeight.Bold) },
                        text = {
                            Text(
                                text = "本软件本着本地运行无后端的方式，没有详细细节作者可能无法准确定位修复问题，你确定要提交吗？",
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp
                            )
                        },
                        confirmButton = {
                            Button(onClick = { showNoContactWarning = false }) {
                                Text("返回补充")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    showNoContactWarning = false
                                    doSubmitFeedback()
                                }
                            ) {
                                Text("确定提交", color = Color(0xFFDC2626))
                            }
                        }
                    )
                }

                AlertDialog(
                    onDismissRequest = { if (!isSubmitting) showFeedbackDialog = false },
                    title = { Text("Bug 与意见反馈", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = feedbackCategory == "bug",
                                    onClick = { feedbackCategory = "bug" },
                                    label = { Text("🐛 Bug 反馈", fontSize = 12.sp) }
                                )
                                FilterChip(
                                    selected = feedbackCategory == "suggestion",
                                    onClick = { feedbackCategory = "suggestion" },
                                    label = { Text("💡 功能建议", fontSize = 12.sp) }
                                )
                            }
                            OutlinedTextField(
                                value = feedbackContent,
                                onValueChange = {
                                    feedbackContent = it.take(1000)
                                    submitResultMsg = null
                                },
                                label = { Text(if (feedbackCategory == "bug") "请描述遇到的问题与复现步骤" else "请写下你的想法或想要的新功能") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "联系方式（选填，便于作者联系复现问题）",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF475569),
                                    fontWeight = FontWeight.Medium
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    contactTypes.forEach { type ->
                                        val selected = feedbackContactType == type
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selected) Color(0xFF2563EB) else Color(0xFFF1F5F9),
                                            modifier = Modifier.clickable { feedbackContactType = type }
                                        ) {
                                            Text(
                                                text = type,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) Color.White else Color(0xFF475569),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = feedbackContact,
                                    onValueChange = { feedbackContact = it.take(100) },
                                    label = { Text("$feedbackContactType（选填）") },
                                    placeholder = { Text(contactPlaceholder, fontSize = 13.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text(
                                text = "提交时仅附带版本号（v${BuildConfig.VERSION_NAME}）与系统版本，不收集任何个人身份信息。",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                            if (!submitResultMsg.isNullOrBlank()) {
                                Text(
                                    text = submitResultMsg!!,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (submitSuccess) Color(0xFF15803D) else Color(0xFFDC2626)
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            enabled = !isSubmitting && !submitSuccess && feedbackContent.trim().length >= 2,
                            onClick = {
                                if (feedbackContact.isBlank()) {
                                    showNoContactWarning = true
                                } else {
                                    doSubmitFeedback()
                                }
                            }
                        ) {
                            Text(if (isSubmitting) "提交中..." else if (submitSuccess) "已提交" else "提交反馈")
                        }
                    },
                    dismissButton = {
                        TextButton(enabled = !isSubmitting, onClick = { showFeedbackDialog = false }) {
                            Text("关闭", color = Color(0xFF64748B))
                        }
                    }
                )
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                text = "关于与版本更新",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = settingsTokens.textPrimary
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = settingsTokens.textSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = settingsTokens.surfaceMuted,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.clickable {
                                    runCatching {
                                        settingsContext.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://qm.qq.com/q/sPRggnHjfW"))
                                        )
                                    }
                                }
                            ) {
                                Text(
                                    text = "💬 交流群",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = settingsTokens.textPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                color = settingsTokens.surfaceMuted,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.clickable {
                                    val openedApp = runCatching {
                                        settingsContext.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("snssdk1128://user/profile/286330093316013?sec_uid=MS4wLjABAAAA_ZDYAnpQ-4lSoPQx0OqysiO0xjj18dboJzKhLHaSk5k")
                                            )
                                        )
                                        true
                                    }.getOrDefault(false)
                                    if (!openedApp) {
                                        runCatching {
                                            settingsContext.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://v.douyin.com/9bi7HQVeNqY/"))
                                            )
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    text = "🎵 抖音",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = settingsTokens.textPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "个人开源学习项目（非官方），账号密码与课表仅加密存于本机，不上传第三方服务器。",
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        color = settingsTokens.textSecondary.copy(alpha = 0.85f)
                    )

                    // Minimal anonymous user count bar (zero PII)
                    Surface(
                        color = settingsTokens.surfaceMuted,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.6.dp, settingsTokens.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val statsText = usageStats?.let {
                                "👥 累计服务 ${it.totalUsers} 位同学 · 今日活跃 ${it.activeToday} 人"
                            } ?: "👥 匿名使用人数统计加载中..."
                            Text(
                                text = statsText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = settingsTokens.textPrimary
                            )
                            Text(
                                text = "零隐私计数",
                                fontSize = 10.sp,
                                color = settingsTokens.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = settingsTokens.surfaceMuted,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !isCheckingNotice) { onCheckNotice() }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isCheckingNotice) "拉取中..." else "📢 公告",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = settingsTokens.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            color = settingsTokens.surfaceMuted,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !isCheckingUpdate) { onCheckUpdate() }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isCheckingUpdate) "检查中..." else "↻ 检查更新",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = settingsTokens.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            color = settingsTokens.surfaceMuted,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showFeedbackDialog = true }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "📝 反馈建议",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = settingsTokens.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    // 折叠交流群、抖音、GitHub 与友情链接，保持设置页清爽
                    var showLinksSection by remember { mutableStateOf(false) }
                    Surface(
                        color = settingsTokens.surfaceMuted,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showLinksSection = !showLinksSection }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🔗 交流群、作者抖音、GitHub 与友情链接",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = settingsTokens.textPrimary
                            )
                            Text(
                                text = if (showLinksSection) "收起 ▲" else "展开 ▾",
                                fontSize = 11.sp,
                                color = settingsTokens.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    AnimatedVisibility(visible = showLinksSection) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    runCatching {
                                        settingsContext.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://qm.qq.com/q/sPRggnHjfW"))
                                        )
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "💬 QQ交流群",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF334155),
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            color = Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    val openedApp = runCatching {
                                        settingsContext.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("snssdk1128://user/profile/286330093316013?sec_uid=MS4wLjABAAAA_ZDYAnpQ-4lSoPQx0OqysiO0xjj18dboJzKhLHaSk5k")
                                            )
                                        )
                                        true
                                    }.getOrDefault(false)
                                    if (!openedApp) {
                                        runCatching {
                                            settingsContext.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://v.douyin.com/9bi7HQVeNqY/"))
                                            )
                                        }
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🎵 作者抖音",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF334155),
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            color = Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    runCatching {
                                        settingsContext.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/wcy4435/snut-helper"))
                                        )
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "⌘ GitHub",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF334155),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // 友情链接
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    runCatching {
                                        settingsContext.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.snut.edu.cn/"))
                                        )
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🏛️ 陕理工官网",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF334155),
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            color = Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    runCatching {
                                        settingsContext.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://pd.qq.com/s/guaw6qsins?b=9"))
                                        )
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🔥 陕理工校园论坛",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF334155),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                        }
                    }
                }
            }
        }

        // Compact 1-card Account Management (replaces two huge inline password forms)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "账号管理",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    CompactAccountRow(
                        icon = Icons.Default.School,
                        title = "陕西理工大学教务",
                        subtitle = if (snutLoggedIn) savedSnutUsername.ifBlank { "已保存会话" } else "点击输入学号密码同步课表/考试/成绩",
                        connected = snutLoggedIn,
                        onClick = { activeLoginDialog = LoginTarget.SNUT }
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(Color(0xFFF1F5F9)))
                    CompactAccountRow(
                        icon = Icons.AutoMirrored.Filled.Assignment,
                        title = "超星学习通",
                        subtitle = if (chaoxingLoggedIn) savedChaoxingPhone.ifBlank { "已保存会话" } else "点击输入手机号密码同步待交作业",
                        connected = chaoxingLoggedIn,
                        onClick = { activeLoginDialog = LoginTarget.CHAOXING }
                    )
                }
            }
        }

        // Prominent Top Card: 1-Tap Home Widget + OEM Permission Guide + Onboarding Guide
        item {
            var showSettingsWidgetDialog by remember { mutableStateOf(false) }
            var showSettingsPermDialog by remember { mutableStateOf(false) }
            var showSettingsOnboardingDialog by remember { mutableStateOf(false) }

            if (showSettingsWidgetDialog) {
                WidgetPinDialog(onDismiss = { showSettingsWidgetDialog = false })
            }
            if (showSettingsPermDialog) {
                PermissionGuideDialog(onDismiss = { showSettingsPermDialog = false })
            }
            if (showSettingsOnboardingDialog) {
                OnboardingGuideDialog(
                    mandatory = false,
                    onDismiss = { showSettingsOnboardingDialog = false },
                    onOpenPermissionGuide = {
                        showSettingsOnboardingDialog = false
                        showSettingsPermDialog = true
                    }
                )
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "📌 桌面小部件 · 权限与新手指引",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showSettingsWidgetDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("📌 小部件", fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showSettingsPermDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("🛡️ 权限引导", fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showSettingsOnboardingDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("✨ 新手指引", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 主题皮肤选择器（6 套精选配色，支持深浅色模式叠加）
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🎨 外观主题与课表皮肤",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = settingsTokens.textPrimary
                            )
                            Text(
                                text = "深浅模式 + 6 套柔雾皮肤色卡自由组合，实时生效",
                                fontSize = 11.sp,
                                color = settingsTokens.textSecondary
                            )
                        }
                    }
                    // Light / Dark / Follow System segmented pills right inside the Theme & Skin card
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            1 to "☀️ 极简浅色",
                            2 to "🌙 深空暗黑",
                            0 to "🔄 跟随系统"
                        ).forEach { (mode, label) ->
                            val active = themeMode == mode
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) settingsTokens.accent else settingsTokens.surfaceMuted,
                                border = if (active) null else BorderStroke(0.7.dp, settingsTokens.cardBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSetThemeMode(mode) }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) Color.White else settingsTokens.textPrimary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }
                    val skinRows = remember { com.snut.assistant.ui.AppSkins.chunked(3) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        skinRows.forEach { rowSkins ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowSkins.forEach { skin ->
                                    val selected = appSkin == skin.id
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (settingsTokens.isDark) {
                                            if (selected) skin.accent.copy(alpha = 0.20f) else settingsTokens.surfaceMuted
                                        } else {
                                            skin.previewBg
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.6.dp else 0.8.dp,
                                            color = if (selected) skin.accent else settingsTokens.cardBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onSetAppSkin(skin.id) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(skin.accent)
                                                )
                                                skin.swatchDots.take(3).forEach { dot ->
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(dot)
                                                            .border(0.5.dp, Color(0x28000000), CircleShape)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (selected) "✓ ${skin.name}" else skin.name,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (selected) skin.accent else settingsTokens.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = skin.subtitle,
                                                fontSize = 9.5.sp,
                                                color = settingsTokens.textSecondary,
                                                maxLines = 1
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

        // 最底部：可展开/收起的底部浮岛菜单栏长宽与浮起高度自定义（实时生效）
        item {
            var showNavBarCustomize by remember { mutableStateOf(false) }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showNavBarCustomize = !showNavBarCustomize },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🏝️ 底部浮岛菜单栏尺寸",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = settingsTokens.textPrimary
                            )
                            Text(
                                text = "长 ${navBarWidthDp}dp · 高 ${navBarHeightDp}dp · 浮起 ${navBarBottomOffsetDp}dp",
                                fontSize = 11.sp,
                                color = settingsTokens.textSecondary
                            )
                        }
                        Text(
                            text = if (showNavBarCustomize) "收起 ▲" else "展开 ▾",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = settingsTokens.accent
                        )
                    }

                    AnimatedVisibility(visible = showNavBarCustomize) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("主胶囊长度", fontSize = 12.sp, color = settingsTokens.textPrimary)
                                Text("${navBarWidthDp} dp", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = settingsTokens.accent)
                            }
                            Slider(
                                value = navBarWidthDp.toFloat(),
                                onValueChange = { onSetNavBarWidthDp(it.roundToInt()) },
                                valueRange = 180f..280f
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("胶囊粗细与设置圆直径", fontSize = 12.sp, color = settingsTokens.textPrimary)
                                Text("${navBarHeightDp} dp", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = settingsTokens.accent)
                            }
                            Slider(
                                value = navBarHeightDp.toFloat(),
                                onValueChange = { onSetNavBarHeightDp(it.roundToInt()) },
                                valueRange = 44f..64f
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("距屏幕底部浮起高度", fontSize = 12.sp, color = settingsTokens.textPrimary)
                                Text("${navBarBottomOffsetDp} dp", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = settingsTokens.accent)
                            }
                            Slider(
                                value = navBarBottomOffsetDp.toFloat(),
                                onValueChange = { onSetNavBarBottomOffsetDp(it.roundToInt()) },
                                valueRange = 8f..56f
                            )

                            OutlinedButton(
                                onClick = { onResetNavBarLayout() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("恢复默认尺寸", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Collapsible Rate-Limit Customization card at the very bottom of Settings
        item {
            var rateLimitExpanded by remember { mutableStateOf(false) }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { rateLimitExpanded = !rateLimitExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🛡️ 同步频率限流自定义",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = settingsTokens.textPrimary
                            )
                            Text(
                                text = "教务 ${snutMaxPerHour}次/小时 · 学习通 ${cxMaxPerHour}次/小时",
                                fontSize = 11.sp,
                                color = settingsTokens.textSecondary
                            )
                        }
                        Surface(
                            color = settingsTokens.surfaceMuted,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (rateLimitExpanded) "收起 ▲" else "展开 ▼",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = settingsTokens.accent,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = rateLimitExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = Color(0xFFFFFBEB),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "⚠️ 风险说明：默认限流（教务 2 次/小时、学习通 5 次/小时）可最大程度保护你的校园账号安全。调高每小时上限虽方便期末查分或频繁刷新，但短时间内高频请求教务系统或超星学习通可能触发平台验证码、临时限制访问或账号风控，请按需适度调整并自行承担频繁刷新带来的风险。",
                                    fontSize = 11.sp,
                                    lineHeight = 15.5.sp,
                                    color = Color(0xFF92400E),
                                    modifier = Modifier.padding(9.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("教务系统每小时上限", fontSize = 12.sp, color = settingsTokens.textPrimary)
                                Text(
                                    text = "${snutMaxPerHour} 次/小时" + if (snutMaxPerHour > 4) "（偏高）" else "",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (snutMaxPerHour > 4) Color(0xFFD97706) else settingsTokens.accent
                                )
                            }
                            Slider(
                                value = snutMaxPerHour.toFloat(),
                                onValueChange = { onSetSnutMaxPerHour(it.roundToInt()) },
                                valueRange = 1f..10f,
                                steps = 8
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("超星学习通每小时上限", fontSize = 12.sp, color = settingsTokens.textPrimary)
                                Text(
                                    text = "${cxMaxPerHour} 次/小时" + if (cxMaxPerHour > 8) "（偏高）" else "",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (cxMaxPerHour > 8) Color(0xFFD97706) else settingsTokens.accent
                                )
                            }
                            Slider(
                                value = cxMaxPerHour.toFloat(),
                                onValueChange = { onSetCxMaxPerHour(it.roundToInt()) },
                                valueRange = 1f..15f,
                                steps = 13
                            )

                            OutlinedButton(
                                onClick = { onResetRateLimits() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("恢复默认安全限流（教务 2 / 学习通 5）", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

    }
    LazyListVerticalScrollbar(
        listState = settingsListState,
        bottomPadding = dynamicBottomPad,
        modifier = Modifier.align(Alignment.TopEnd)
    )
    }
}

@Composable
private fun CompactAccountRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    connected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Surface(
                color = if (connected) Color(0xFFDCFCE7) else Color(0xFFEFF6FF),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (connected) Color(0xFF15803D) else Color(0xFF1E5EFF),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF64748B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            color = if (connected) Color(0xFFF1F5F9) else Color(0xFF1E5EFF),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                text = if (connected) "已连 · 切换" else "去登录",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (connected) Color(0xFF334155) else Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}


@Composable
private fun PermissionAndWidgetGuideCard(
    isCheckingUpdate: Boolean,
    onCheckUpdate: () -> Unit,
    isCheckingNotice: Boolean,
    onCheckNotice: () -> Unit
) {
    val context = LocalContext.current
    val notifEnabled = remember { NotificationManagerCompat.from(context).areNotificationsEnabled() }
    var showWidgetSteps by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "通知权限与桌面小部件",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                PermissionActionRow(
                    title = "1. 开启通知与悬浮（横幅）通知",
                    subtitle = "确保锁屏和亮屏时都能弹出上课/作业/考试提醒",
                    granted = notifEnabled,
                    onClick = {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )

                PermissionActionRow(
                    title = "2. 开启自启动与后台运行",
                    subtitle = "进入应用详情 → 允许自启动，并将省电策略设为「无限制」",
                    granted = null,
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )

                PermissionActionRow(
                    title = "3. 添加「今日课表」桌面小部件",
                    subtitle = if (showWidgetSteps) {
                        "长按桌面空白处（或双指捏合）→ 添加小部件 → 搜索「陕理工课表助手」→ 拖出「今日课表」"
                    } else {
                        "点击查看通用桌面小部件添加步骤"
                    },
                    granted = null,
                    onClick = { showWidgetSteps = !showWidgetSteps }
                )
            }
        }
    }
}

@Composable
private fun PermissionActionRow(
    title: String,
    subtitle: String,
    granted: Boolean?,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0x99F8FAFC),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = when (granted) {
                    true -> Color(0xFFDCFCE7)
                    false -> Color(0xFFFEF3C7)
                    null -> Color(0xFFDBEAFE)
                },
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = when (granted) {
                        true -> "已开启"
                        false -> "去开启"
                        null -> "去设置"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = when (granted) {
                        true -> Color(0xFF15803D)
                        false -> Color(0xFFB45309)
                        null -> Color(0xFF1D4ED8)
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}


@Composable
private fun NativeLoginCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    connected: Boolean,
    accountLabel: String,
    passwordLabel: String,
    initialAccount: String,
    isSyncing: Boolean,
    keyboardType: KeyboardType,
    onSubmit: (String, String) -> Unit,
    onWebFallback: () -> Unit
) {
    var account by remember(initialAccount) { mutableStateOf(initialAccount) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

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

            OutlinedTextField(
                value = account,
                onValueChange = { account = it },
                label = { Text(accountLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(passwordLabel) },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    TextButton(onClick = { passwordVisible = !passwordVisible }) {
                        Text(if (passwordVisible) "隐藏" else "显示", style = MaterialTheme.typography.labelMedium)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                enabled = !isSyncing && account.isNotBlank() && password.isNotBlank(),
                onClick = { onSubmit(account.trim(), password) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (connected) "重新登录并同步" else "登录并自动同步")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "账号密码仅本地加密存储，用于自动续期同步",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onWebFallback,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text("验证码网页登录", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

