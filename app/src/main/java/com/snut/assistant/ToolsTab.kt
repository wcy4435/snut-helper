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
import androidx.compose.foundation.gestures.detectDragGestures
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
internal fun ToolsTab(
    studentName: String,
    studentMajor: String,
    studentEnrollDate: String,
    studentExpectedGradDate: String,
    snutLoggedIn: Boolean,
    currentTeachingWeek: Int,
    exams: List<ExamEntity>,
    onRefreshProfile: () -> Unit,
    onGoLogin: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionStore = remember { SessionStore(context) }

    var showFreeRoomDialog by remember { mutableStateOf(false) }
    var showElectricDialog by remember { mutableStateOf(false) }
    var showLunchDialog by remember { mutableStateOf(false) }
    var inAppWebTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showToolsWidgetDialog by remember { mutableStateOf(false) }
    var showToolsPermDialog by remember { mutableStateOf(false) }
    var showCampusPwdDialog by remember { mutableStateOf(false) }
    var kickConfirmDevice by remember { mutableStateOf<CampusDevice?>(null) }

    var campusState by remember { mutableStateOf<CampusNetState>(CampusNetState.Loading) }
    var kickingSessionId by remember { mutableStateOf<String?>(null) }
    var campusActionMsg by remember { mutableStateOf<String?>(null) }

    fun refreshCampusNet() {
        scope.launch {
            campusState = CampusNetState.Loading
            campusState = CampusNetService.fetchStatus(context, sessionStore)
        }
    }

    LaunchedEffect(Unit) {
        refreshCampusNet()
        if (snutLoggedIn && studentName.isBlank()) {
            onRefreshProfile()
        }
    }

    if (showFreeRoomDialog) {
        FreeRoomDialog(onDismiss = { showFreeRoomDialog = false })
    }
    if (showElectricDialog) {
        ElectricMeterDialog(onDismiss = { showElectricDialog = false })
    }
    if (showLunchDialog) {
        LunchPickerDialog(onDismiss = { showLunchDialog = false })
    }
    inAppWebTarget?.let { (webTitle, webUrl) ->
        InAppWebBrowserDialog(
            title = webTitle,
            url = webUrl,
            onDismiss = { inAppWebTarget = null }
        )
    }
    if (showToolsWidgetDialog) {
        WidgetPinDialog(onDismiss = { showToolsWidgetDialog = false })
    }
    if (showToolsPermDialog) {
        PermissionGuideDialog(onDismiss = { showToolsPermDialog = false })
    }

    // 校园网密码验证弹窗（仅本机加密保存，用于读取套餐有效期）
    if (showCampusPwdDialog) {
        val currentUsername = (campusState as? CampusNetState.Connected)?.info?.username
            ?.takeIf { it != "未知" } ?: sessionStore.snutUsername
        var pwdInput by remember { mutableStateOf(sessionStore.campusNetPassword) }
        var isVerifying by remember { mutableStateOf(false) }
        var verifyError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!isVerifying) showCampusPwdDialog = false },
            title = { Text("验证校园网密码", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "账号：$currentUsername\n仅用于向 10.100.100.100 获取套餐有效期 Token，密码仅加密保存于本机。",
                        fontSize = 12.sp,
                        color = Color(0xFF475569)
                    )
                    OutlinedTextField(
                        value = pwdInput,
                        onValueChange = {
                            pwdInput = it
                            verifyError = null
                        },
                        label = { Text("校园统一身份认证密码") },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!verifyError.isNullOrBlank()) {
                        Text(verifyError!!, fontSize = 12.sp, color = Color(0xFFDC2626))
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isVerifying && pwdInput.isNotBlank() && currentUsername.isNotBlank(),
                    onClick = {
                        scope.launch {
                            isVerifying = true
                            verifyError = null
                            val res = CampusNetService.verifyAndSavePassword(sessionStore, currentUsername, pwdInput)
                            isVerifying = false
                            if (res.isSuccess) {
                                showCampusPwdDialog = false
                                campusActionMsg = "校园网密码验证成功，正在读取有效期..."
                                refreshCampusNet()
                            } else {
                                verifyError = res.exceptionOrNull()?.message ?: "验证失败"
                            }
                        }
                    }
                ) {
                    Text(if (isVerifying) "验证中..." else "验证并保存")
                }
            },
            dismissButton = {
                TextButton(enabled = !isVerifying, onClick = { showCampusPwdDialog = false }) {
                    Text("取消", color = Color(0xFF64748B))
                }
            }
        )
    }

    // 踢出设备二次确认弹窗
    kickConfirmDevice?.let { target ->
        val (icon, typeName) = CampusNetService.deviceLabel(target.device)
        AlertDialog(
            onDismissRequest = { kickConfirmDevice = null },
            title = { Text("确认踢出该设备？", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = buildString {
                        append("将删除该设备的 MAC 免认证绑定并强制断开校园网：\n\n")
                        append("$icon $typeName")
                        if (target.isCurrentDevice) append("（当前手机）")
                        append("\nIP：${target.framedIPAddress}\nMAC：${target.mac}")
                        if (target.isCurrentDevice) {
                            append("\n\n注意：踢出当前手机会导致本机立刻断网。")
                        }
                    },
                    fontSize = 13.sp,
                    color = Color(0xFF334155)
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    onClick = {
                        val dev = target
                        kickConfirmDevice = null
                        scope.launch {
                            kickingSessionId = dev.acctSessionId
                            val res = CampusNetService.kickDevice(dev, sessionStore)
                            kickingSessionId = null
                            campusActionMsg = res.fold(
                                onSuccess = { it },
                                onFailure = { it.message ?: "下线失败" }
                            )
                            delay(500)
                            refreshCampusNet()
                        }
                    }
                ) {
                    Text("确认下线")
                }
            },
            dismissButton = {
                TextButton(onClick = { kickConfirmDevice = null }) {
                    Text("取消", color = Color(0xFF64748B))
                }
            }
        )
    }

    val toolsListState = rememberLazyListState()
    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        state = toolsListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 0. 最顶部：学籍与毕业倒计时卡片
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (studentName.isNotBlank()) "🎓 $studentName" else "🎓 学籍与毕业倒计时",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = studentMajor.ifBlank {
                                    if (snutLoggedIn) "点击右侧刷新从教务读取专业与毕业时间" else "登录教务系统后自动读取姓名、专业与预计毕业时间"
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                if (snutLoggedIn) onRefreshProfile() else onGoLogin()
                            }
                        ) {
                            Text(
                                text = if (snutLoggedIn) "↻ 刷新学籍" else "去登录",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF334155),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.CHINA) }
                    val nowMs = System.currentTimeMillis()
                    val enrollMs = remember(studentEnrollDate) {
                        runCatching { fmt.parse(studentEnrollDate)?.time }.getOrNull()
                    }
                    val gradMs = remember(studentExpectedGradDate) {
                        runCatching { fmt.parse(studentExpectedGradDate)?.time }.getOrNull()
                    }

                    if (gradMs != null) {
                        val daysLeft = ((gradMs - nowMs) / 86_400_000L).coerceAtLeast(0L)
                        val progress = if (enrollMs != null && gradMs > enrollMs) {
                            ((nowMs - enrollMs).toFloat() / (gradMs - enrollMs).toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val pctText = String.format(Locale.CHINA, "%.1f%%", progress * 100f)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = if (studentName.isNotBlank()) "距离 $studentName 毕业还有" else "距离预计毕业还有",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF475569)
                                )
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "$daysLeft",
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF1E5EFF)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "天",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF475569),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "预计毕业：$studentExpectedGradDate",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF334155)
                                )
                                if (enrollMs != null) {
                                    Text(
                                        text = "大学进度 $pctText",
                                        fontSize = 11.sp,
                                        color = Color(0xFF1E5EFF),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (enrollMs != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = Color(0xFF1E5EFF),
                                trackColor = Color(0xFFE2E8F0)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("入学 $studentEnrollDate", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                Text("毕业 $studentExpectedGradDate", fontSize = 10.sp, color = Color(0xFF94A3B8))
                            }
                        }
                    }
                }
            }
        }

        // 1. 显眼直达：一键加桌面小部件 + 权限引导
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val toolsTokens = LocalSnutColors.current
                    Surface(
                        color = if (toolsTokens.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp)).clickable { showToolsWidgetDialog = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("📌 一键加桌面小部件", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (toolsTokens.isDark) Color(0xFF7DD3FC) else Color(0xFF1D4ED8), maxLines = 1)
                            Text("支持 2×2 轻量 / 4×2 双列", fontSize = 9.5.sp, color = toolsTokens.textSecondary, maxLines = 1)
                        }
                    }
                    Surface(
                        color = if (toolsTokens.isDark) Color(0x2810B981) else Color(0xFFF0FDF4),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp)).clickable { showToolsPermDialog = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("🛡️ 权限防杀后台引导", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (toolsTokens.isDark) Color(0xFF6EE7B7) else Color(0xFF15803D), maxLines = 1)
                            Text("通知 / 闹钟 / 电池优化", fontSize = 9.5.sp, color = toolsTokens.textSecondary, maxLines = 1)
                        }
                    }
                }
            }
        }
        // 1. 顶部：紧凑 6 宫格快捷工具栏（2×3 均衡排布）
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ToolGridTile(
                            emoji = "🏫",
                            title = "空教室",
                            accentBg = Color(0xFFEFF6FF),
                            modifier = Modifier.weight(1f),
                            onClick = { showFreeRoomDialog = true }
                        )
                        ToolGridTile(
                            emoji = "⚡",
                            title = "查电费",
                            accentBg = Color(0xFFECFDF5),
                            modifier = Modifier.weight(1f),
                            onClick = { showElectricDialog = true }
                        )
                        ToolGridTile(
                            emoji = "🏛️",
                            title = "一网通办",
                            accentBg = Color(0xFFEEF2FF),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                inAppWebTarget = "🏛️ 陕理工一网通办" to "https://newehall.snut.edu.cn/index.html#/"
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ToolGridTile(
                            emoji = "🍜",
                            title = "吃什么",
                            accentBg = Color(0xFFFEF3C7),
                            modifier = Modifier.weight(1f),
                            onClick = { showLunchDialog = true }
                        )
                        ToolGridTile(
                            emoji = "🔐",
                            title = "改密码",
                            accentBg = Color(0xFFF3E8FF),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                inAppWebTarget = "🔐 统一身份认证改密" to "https://authserver.snut.edu.cn/retrieve-password/retrievePassword/index.html?#/"
                            }
                        )
                        ToolGridTile(
                            emoji = "📚",
                            title = "图书馆",
                            accentBg = Color(0xFFE0F2FE),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                inAppWebTarget = "📚 陕理工图书馆" to "https://findsnut.libsp.com/#/login"
                            }
                        )
                    }
                }
            }
        }

        // 2. 紧凑可展开：校园网（SNUT-S）有效期 & 在线设备管理
        item {
            var campusExpanded by remember { mutableStateOf(false) }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { campusExpanded = !campusExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "📶 校园网（SNUT-S）",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val briefStatus = when (val st = campusState) {
                                is CampusNetState.Loading -> "正在检测校园网连接..."
                                is CampusNetState.Connected -> "已连接 · ${st.info.devices.size} 台在线（点此${if (campusExpanded) "收起" else "管理设备"}）"
                                is CampusNetState.NotOnCampusWifi -> "未连接校园网（点此查看详情）"
                            }
                            Text(
                                text = briefStatus,
                                fontSize = 11.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val isCampusBusy = campusState is CampusNetState.Loading
                            val cnTokens = LocalSnutColors.current
                            Surface(
                                color = cnTokens.surfaceMuted,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = !isCampusBusy) {
                                    campusActionMsg = null
                                    refreshCampusNet()
                                }
                            ) {
                                Text(
                                    text = if (isCampusBusy) "..." else "↻ 刷新",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = cnTokens.textPrimary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = if (campusExpanded) "▲" else "▾",
                                fontSize = 12.sp,
                                color = Color(0xFF2563EB),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    AnimatedVisibility(visible = campusExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {

                    if (!campusActionMsg.isNullOrBlank()) {
                        Surface(
                            color = Color(0xFFEFF6FF),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = campusActionMsg!!,
                                fontSize = 11.5.sp,
                                color = Color(0xFF1D4ED8),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    when (val st = campusState) {
                        is CampusNetState.Loading -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("正在连接校园网认证服务器...", fontSize = 12.sp, color = Color(0xFF64748B))
                            }
                        }
                        is CampusNetState.NotOnCampusWifi -> {
                            val cnOffTokens = LocalSnutColors.current
                            Surface(
                                color = cnOffTokens.surfaceMuted,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.7.dp, cnOffTokens.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = st.message,
                                    fontSize = 12.5.sp,
                                    color = cnOffTokens.textSecondary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                        is CampusNetState.Connected -> {
                            val cnOnTokens = LocalSnutColors.current
                            val info = st.info
                            val isExpiringSoon = (info.remainingDays ?: 99.0) < 5.0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = when {
                                        info.needsPasswordForPlans -> if (cnOnTokens.isDark) Color(0x2CF59E0B) else Color(0xFFFFFBEB)
                                        isExpiringSoon -> if (cnOnTokens.isDark) Color(0x2CEF4444) else Color(0xFFFEF2F2)
                                        else -> if (cnOnTokens.isDark) Color(0x2B38BDF8) else Color(0xFFEFF6FF)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp)).clickable { showCampusPwdDialog = true }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("剩余有效期", fontSize = 11.sp, color = cnOnTokens.textSecondary)
                                        Text(
                                            text = if (info.needsPasswordForPlans) "点此验证" else info.remainingTimeText,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = when {
                                                info.needsPasswordForPlans -> Color(0xFFD97706)
                                                isExpiringSoon -> Color(0xFFDC2626)
                                                else -> Color(0xFF1E5EFF)
                                            }
                                        )
                                        Text(
                                            text = when {
                                                info.needsPasswordForPlans -> "输入校园网密码读取"
                                                info.expireDateText.isNotBlank() -> "到期 ${info.expireDateText}"
                                                else -> "有效期内不限流量"
                                            },
                                            fontSize = 10.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                }
                                Surface(
                                    color = Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("待生效套餐 / 在线", fontSize = 11.sp, color = Color(0xFF475569))
                                        Text(
                                            text = "${info.pendingPlanCount} 个",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text("已在线 ${info.onlineDuration}", fontSize = 10.sp, color = Color(0xFF64748B))
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "账号 ${info.username} · IP ${info.ipAddress}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                                Text(
                                    text = if (info.needsPasswordForPlans) "验证密码" else "切换密码",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF1E5EFF),
                                    modifier = Modifier.clickable { showCampusPwdDialog = true }
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.7.dp)
                                    .background(Color(0xFFE2E8F0))
                            )

                            Text(
                                text = "在线设备（${info.devices.size} 台）",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF334155)
                            )

                            if (info.devices.isEmpty()) {
                                Text(
                                    text = "未查询到在线设备",
                                    fontSize = 12.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    info.devices.forEach { dev ->
                                        val (icon, label) = CampusNetService.deviceLabel(dev.device)
                                        val isKickingThis = kickingSessionId == dev.acctSessionId
                                        Surface(
                                            color = Color(0xFFF8FAFC),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        color = Color(0xFFEFF6FF),
                                                        shape = RoundedCornerShape(9.dp),
                                                        modifier = Modifier.size(34.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Text(icon, fontSize = 16.sp)
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(9.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Text(
                                                                text = label,
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = Color(0xFF0F172A)
                                                            )
                                                            if (dev.isCurrentDevice) {
                                                                Surface(
                                                                    color = Color(0xFFDCFCE7),
                                                                    shape = RoundedCornerShape(6.dp)
                                                                ) {
                                                                    Text(
                                                                        text = "本机",
                                                                        fontSize = 9.5.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = Color(0xFF15803D),
                                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        Text(
                                                            text = "${dev.framedIPAddress} · ${CampusNetService.formatStartTimeShort(dev.acctStartTime)}",
                                                            fontSize = 11.sp,
                                                            color = Color(0xFF475569),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (dev.mac.isNotBlank()) {
                                                            Text(
                                                                text = "MAC ${dev.mac}",
                                                                fontSize = 10.sp,
                                                                color = Color(0xFF94A3B8),
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Surface(
                                                    color = Color(0xFFFEF2F2),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = kickingSessionId == null) {
                                                        kickConfirmDevice = dev
                                                    }
                                                ) {
                                                    Text(
                                                        text = if (isKickingThis) "下线中" else "踢下线",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(0xFFDC2626),
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
                }
            }
        }
    }
    LazyListVerticalScrollbar(
        listState = toolsListState,
        bottomPadding = 96.dp,
        modifier = Modifier.align(Alignment.TopEnd)
    )
    }
}

@Composable
private fun ToolGridTile(
    emoji: String,
    title: String,
    accentBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalSnutColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            color = if (tokens.isDark) tokens.surfaceMuted else accentBg,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(emoji, fontSize = 15.sp)
            }
        }
        Text(
            text = title,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = tokens.textPrimary,
            maxLines = 1
        )
    }
}

private data class LunchDish(
    val emoji: String,
    val name: String,
    val category: String,
    val tip: String
)

private val SnutLunchDishes = listOf(
    LunchDish("🍜", "汉中热米皮", "汉中特色", "配一勺油泼辣子，汉中人的快乐老家！"),
    LunchDish("🍲", "汉中浆水面", "汉中特色", "酸香开胃，下午上课不犯困！"),
    LunchDish("🥙", "肉夹馍 + 凉皮", "汉中特色", "经典三秦组合，香脆顶饱不出差错。"),
    LunchDish("🍝", "油泼面 / 臊子面", "汉中特色", "滋啦一勺热油，碳水快乐直接拉满！"),
    LunchDish("🥘", "麻辣香锅", "食堂快餐", "自选荤素一锅炒，和室友拼着吃更香。"),
    LunchDish("🍗", "黄焖鸡米饭", "食堂快餐", "汤汁拌米饭，稳妥永不踩雷。"),
    LunchDish("🍖", "隆江猪脚饭", "食堂快餐", "软糯入味，加个卤蛋幸福感翻倍。"),
    LunchDish("🍛", "铁板烤肉拌饭", "食堂快餐", "脆皮烤肉配沙拉酱，干饭人首选。"),
    LunchDish("🍳", "盖浇饭 / 蛋炒饭", "食堂快餐", "出餐快、选择多，赶课中午首选。"),
    LunchDish("🍱", "食堂自选两荤一素", "食堂快餐", "营养均衡，省钱又省时间。"),
    LunchDish("🍜", "山西刀削面", "面食粉类", "劲道宽面配卤汤，热乎乎一碗超满足！"),
    LunchDish("🍲", "砂锅土豆粉 / 过桥米线", "面食粉类", "热汤咕嘟咕嘟，天冷吃着最舒服。"),
    LunchDish("🌶️", "川味麻辣烫 / 冒菜", "面食粉类", "自己挑菜，汤底选微辣或番茄都很香。"),
    LunchDish("🍜", "兰州牛肉拉面", "面食粉类", "二细多香菜多辣子，热乎乎超舒服。"),
    LunchDish("🍥", "螺蛳粉 / 酸辣粉", "面食粉类", "嗦一口瞬间解压，记得回宿舍前散散味！"),
    LunchDish("🍝", "重庆小面 / 豌杂面", "面食粉类", "麻辣鲜香出餐快，适合中午时间紧。"),
    LunchDish("🥟", "鲜肉大馄饨 / 水饺", "面食粉类", "清淡暖胃，换换口味很安逸。"),
    LunchDish("🍔", "汉堡炸鸡套餐", "轻食饮品", "偶尔放纵一下，快乐最重要！"),
    LunchDish("🥗", "鸡胸肉轻食沙拉", "轻食饮品", "低脂清爽，下午满血复活。")
)

@Composable
internal fun LunchPickerDialog(onDismiss: () -> Unit) {
    val categories = listOf("全部", "汉中特色", "食堂快餐", "面食粉类", "轻食饮品")
    var selectedCategory by remember { mutableStateOf("全部") }
    var isRolling by remember { mutableStateOf(false) }
    var rollTrigger by remember { mutableIntStateOf(0) }
    val pool = remember(selectedCategory) {
        if (selectedCategory == "全部") SnutLunchDishes
        else SnutLunchDishes.filter { it.category == selectedCategory }
    }
    var currentDish by remember(pool) { mutableStateOf(pool.random()) }

    val popScale by animateFloatAsState(
        targetValue = if (isRolling) 0.94f else 1.03f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "lunchPop"
    )

    LaunchedEffect(rollTrigger) {
        if (rollTrigger == 0) return@LaunchedEffect
        isRolling = true
        val steps = 14
        for (i in 0 until steps) {
            currentDish = pool.random()
            delay(40L + i * 12L)
        }
        isRolling = false
    }

    val snut = LocalSnutColors.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    SnutSheetDialog(
        title = "今天吃什么？",
        subtitle = "陕理工食堂 & 周边美食随机灵感",
        iconEmoji = "🍜",
        iconTint = Color(0xFFF59E0B),
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SnutSecondaryButton(
                    text = "就吃这个",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                SnutPrimaryButton(
                    text = if (isRolling) "抽选中..." else "🎲 换一个",
                    enabled = !isRolling,
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        rollTrigger++
                    },
                    modifier = Modifier.weight(1.4f)
                )
            }
        }
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(categories) { cat ->
                val sel = selectedCategory == cat
                Surface(
                    color = if (sel) snut.accentSoft else snut.surfaceMuted,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(if (sel) 1.dp else 0.6.dp, if (sel) snut.accent else snut.cardBorder),
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        selectedCategory = cat
                        rollTrigger++
                    }
                ) {
                    Text(
                        text = cat,
                        fontSize = 12.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        color = if (sel) snut.accent else snut.textSecondary,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Surface(
            color = snut.surfaceSubtle,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, snut.accent.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = popScale
                    scaleY = popScale
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = currentDish.emoji, fontSize = 52.sp)
                Text(
                    text = currentDish.name,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = snut.textPrimary
                )
                Surface(
                    color = snut.accentSoft,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (isRolling) "正在帮你纠结..." else currentDish.tip,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = snut.accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun CoinFlipDialog(onDismiss: () -> Unit) {
    val snut = LocalSnutColors.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var flipTrigger by remember { mutableIntStateOf(1) }
    var isFlipping by remember { mutableStateOf(false) }
    var isHeads by remember { mutableStateOf(kotlin.random.Random.nextBoolean()) }
    var headsCount by remember { mutableIntStateOf(0) }
    var tailsCount by remember { mutableIntStateOf(0) }
    var totalAngle by remember { mutableFloatStateOf(0f) }

    val animAngle by animateFloatAsState(
        targetValue = totalAngle,
        animationSpec = tween(durationMillis = 560),
        label = "coinSpinY"
    )
    val popScale by animateFloatAsState(
        targetValue = if (isFlipping) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "coinScale"
    )

    LaunchedEffect(flipTrigger) {
        isFlipping = true
        totalAngle += 1080f
        delay(280L)
        val result = kotlin.random.Random.nextBoolean()
        isHeads = result
        delay(300L)
        if (result) headsCount++ else tailsCount++
        isFlipping = false
    }

    val coinAccent = if (isFlipping) snut.textSecondary else if (isHeads) Color(0xFFF59E0B) else Color(0xFF6366F1)

    SnutSheetDialog(
        title = "命运掷硬币",
        subtitle = "纠结做决定？抛一枚硬币交给运气",
        iconEmoji = "🪙",
        iconTint = Color(0xFF8B5CF6),
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SnutSecondaryButton(
                    text = "完成",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                SnutPrimaryButton(
                    text = if (isFlipping) "飞旋中..." else "🪙 再抛一次",
                    enabled = !isFlipping,
                    onClick = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        flipTrigger++
                    },
                    modifier = Modifier.weight(1.4f)
                )
            }
        }
    ) {
        SnutSheetGroup {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = coinAccent.copy(alpha = if (snut.isDark) 0.18f else 0.12f),
                    shape = CircleShape,
                    border = BorderStroke(3.dp, coinAccent.copy(alpha = 0.75f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(126.dp)
                        .graphicsLayer {
                            rotationY = animAngle
                            scaleX = popScale
                            scaleY = popScale
                            cameraDistance = 12f * density
                        }
                        .clickable(enabled = !isFlipping) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            flipTrigger++
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isFlipping) "🪙" else if (isHeads) "☀️" else "🌙",
                                fontSize = 38.sp
                            )
                            Text(
                                text = if (isFlipping) "旋转中" else if (isHeads) "正面" else "反面",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = coinAccent
                            )
                        }
                    }
                }

                Text(
                    text = if (isFlipping) "硬币在空中飞旋..." else if (isHeads) "正面：就这么办 / 冲！" else "反面：再想想 / 歇一会",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = coinAccent
                )

                Surface(
                    color = snut.surfaceMuted,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "本轮统计 · 正面 $headsCount 次 · 反面 $tailsCount 次",
                        fontSize = 11.5.sp,
                        color = snut.textSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}


@Composable
internal fun CampusToolsDialog(
    onDismiss: () -> Unit,
    onOpenFreeRoom: () -> Unit,
    onOpenElectric: () -> Unit,
    onOpenLunch: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "🧰 校园百宝箱",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CampusToolItemCard(
                    emoji = "🏫",
                    title = "空教室查询",
                    subtitle = "免登录直连教务，实时查询北区/南区空闲教室",
                    accentBg = Color(0xFFEFF6FF),
                    onClick = onOpenFreeRoom
                )
                CampusToolItemCard(
                    emoji = "⚡",
                    title = "宿舍电费查询",
                    subtitle = "仅本机加密只读查看宿舍剩余电量与表状态",
                    accentBg = Color(0xFFECFDF5),
                    onClick = onOpenElectric
                )
                CampusToolItemCard(
                    emoji = "🍜",
                    title = "今天吃什么",
                    subtitle = "陕理工食堂 & 周边美食随机转盘",
                    accentBg = Color(0xFFFEF3C7),
                    onClick = onOpenLunch
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

@Composable
private fun CampusToolItemCard(
    emoji: String,
    title: String,
    subtitle: String,
    accentBg: Color,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0xFFF8FAFC),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.7.dp, Color(0xFFE2E8F0)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = accentBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(emoji, fontSize = 18.sp)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                Text(subtitle, fontSize = 11.5.sp, color = Color(0xFF64748B))
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF94A3B8),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun InAppWebBrowserDialog(
    title: String,
    url: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sessionStore = remember { SessionStore(context) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf(url) }
    var canGoBack by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isDesktopUa by remember { mutableStateOf(false) }
    var defaultMobileUa by remember { mutableStateOf("") }

    val handleClose: () -> Unit = {
        com.snut.assistant.network.SnutCasAuthService.captureCookiesFromWebView(sessionStore)
        onDismiss()
    }

    Dialog(
        onDismissRequest = {
            val wv = webViewRef
            if (wv != null && wv.canGoBack()) {
                wv.goBack()
            } else {
                handleClose()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = handleClose) {
                            Icon(Icons.Default.Close, contentDescription = "关闭")
                        }
                        if (canGoBack) {
                            IconButton(
                                onClick = { webViewRef?.goBack() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "网页返回"
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = runCatching { Uri.parse(currentUrl).host ?: currentUrl }.getOrDefault(currentUrl),
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { webViewRef?.reload() },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "刷新", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("刷新", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("浏览器打开", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (isLoading || loadProgress in 1..99) {
                    if (loadProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { loadProgress / 100f },
                            modifier = Modifier.fillMaxWidth().height(2.5.dp)
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.5.dp))
                    }
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val uaDensity = LocalDensity.current
                    val maxDragLeftPx = with(uaDensity) { (maxWidth - 132.dp).coerceAtLeast(0.dp).toPx() }
                    val maxDragUpPx = with(uaDensity) { (maxHeight - 68.dp).coerceAtLeast(0.dp).toPx() }
                    var uaOffsetX by remember { mutableFloatStateOf(0f) }
                    var uaOffsetY by remember { mutableFloatStateOf(0f) }
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = android.view.ViewGroup.LayoutParams(
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                defaultMobileUa = settings.userAgentString
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.javaScriptCanOpenWindowsAutomatically = true
                                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.setSupportZoom(true)
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                                android.webkit.CookieManager.getInstance().setAcceptCookie(true)
                                android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                com.snut.assistant.network.SnutCasAuthService.syncCookiesToWebView(sessionStore)
                                webChromeClient = object : android.webkit.WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                        if (newProgress >= 100) isLoading = false
                                    }
                                }
                                setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
                                    if (downloadUrl.startsWith("http://") || downloadUrl.startsWith("https://")) {
                                        val ok = runCatching {
                                            val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
                                            val fileName = android.webkit.URLUtil.guessFileName(downloadUrl, contentDisposition, mimeType)
                                            val req = android.app.DownloadManager.Request(Uri.parse(downloadUrl)).apply {
                                                setMimeType(mimeType)
                                                val ck = android.webkit.CookieManager.getInstance().getCookie(downloadUrl)
                                                if (!ck.isNullOrBlank()) addRequestHeader("Cookie", ck)
                                                if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
                                                setTitle(fileName)
                                                setDescription("正在下载校园文件...")
                                                setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                                setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, fileName)
                                            }
                                            dm.enqueue(req)
                                            android.widget.Toast.makeText(ctx, "开始下载：$fileName（见系统通知栏）", android.widget.Toast.LENGTH_SHORT).show()
                                            true
                                        }.getOrDefault(false)
                                        if (!ok) {
                                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))) }
                                        }
                                    } else {
                                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))) }
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: android.webkit.WebResourceRequest?
                                    ): Boolean {
                                        val u = request?.url?.toString().orEmpty()
                                        return if (u.startsWith("http://") || u.startsWith("https://")) {
                                            false
                                        } else {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                                            }
                                            true
                                        }
                                    }

                                    override fun onReceivedSslError(
                                        view: WebView?,
                                        handler: android.webkit.SslErrorHandler?,
                                        error: android.net.http.SslError?
                                    ) {
                                        val host = runCatching { Uri.parse(error?.url.orEmpty()).host.orEmpty() }.getOrDefault("")
                                        if (host.endsWith("snut.edu.cn") || host.endsWith("libsp.com")) {
                                            handler?.proceed()
                                        } else {
                                            handler?.cancel()
                                        }
                                    }

                                    override fun onPageStarted(view: WebView?, u: String?, favicon: android.graphics.Bitmap?) {
                                        isLoading = true
                                        if (!u.isNullOrBlank()) currentUrl = u
                                        canGoBack = view?.canGoBack() == true
                                    }

                                    override fun onPageFinished(view: WebView?, u: String?) {
                                        isLoading = false
                                        loadProgress = 100
                                        if (!u.isNullOrBlank()) currentUrl = u
                                        canGoBack = view?.canGoBack() == true
                                        com.snut.assistant.network.SnutCasAuthService.captureCookiesFromWebView(sessionStore)
                                    }
                                }
                                webViewRef = this
                                loadUrl(url)
                            }
                        }
                    )

                    // Freely draggable floating UA toggle pill (手机版 ↔ 电脑版)
                    Surface(
                        color = if (isDesktopUa) Color(0xE62563EB) else Color(0xE60F172A),
                        shape = RoundedCornerShape(999.dp),
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 22.dp)
                            .offset { IntOffset(uaOffsetX.roundToInt(), uaOffsetY.roundToInt()) }
                            .pointerInput(maxDragLeftPx, maxDragUpPx) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    uaOffsetX = (uaOffsetX + dragAmount.x).coerceIn(-maxDragLeftPx, 0f)
                                    uaOffsetY = (uaOffsetY + dragAmount.y).coerceIn(-maxDragUpPx, 0f)
                                }
                            }
                            .clickable {
                                val nextDesktop = !isDesktopUa
                                isDesktopUa = nextDesktop
                                webViewRef?.let { wv ->
                                    wv.settings.userAgentString = if (nextDesktop) {
                                        com.snut.assistant.network.HttpClients.DESKTOP_USER_AGENT
                                    } else {
                                        defaultMobileUa
                                    }
                                    wv.loadUrl(currentUrl)
                                }
                                android.widget.Toast.makeText(
                                    context,
                                    if (nextDesktop) "已切换为电脑版 UA" else "已切换为手机版 UA",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                    ) {
                        Text(
                            text = if (isDesktopUa) "⋮ 💻 电脑版 UA" else "⋮ 📱 手机版 UA",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

