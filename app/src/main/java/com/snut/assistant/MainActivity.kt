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

private val AppLightColorScheme = lightColorScheme(
    primary = Color(0xFF1677FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBF3FF),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF0EA5E9),
    background = Color(0xFFECEFF4),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF1F5F9),
    onBackground = Color(0xFF111827),
    onSurface = Color(0xFF111827),
    onSurfaceVariant = Color(0xFF6B7280)
)

private val AppDarkColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF082F49),
    primaryContainer = Color(0xFF172B47),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = Color(0xFF818CF8),
    background = Color(0xFF0A0F1E),
    surface = Color(0xFF141D31),
    surfaceVariant = Color(0xFF1B2740),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF8FAFC),
    onSurfaceVariant = Color(0xFF94A3B8)
)

private val DailyQuotes = listOf(
    "知止而后有定，定而后能静，静而后能安，安而后能虑，虑而后能得。" to "《大学》",
    "未经省察的人生不值得过。" to "苏格拉底",
    "知行合一，致良知。" to "王阳明",
    "我们不是因为时间太少而一事无成，而是因为浪费了太多时间。" to "塞涅卡",
    "不积跬步，无以至千里；不积小流，无以成江海。" to "荀子",
    "凡是杀不死我的，必使我更强大。" to "尼采",
    "真正的英雄主义，是在认清生活的真相后依然热爱生活。" to "罗曼·罗兰",
    "物来顺应，未来不迎，当时不杂，既过不恋。" to "曾国藩",
    "博学之，审问之，慎思之，明辨之，笃行之。" to "《礼记·中庸》",
    "慢一点没关系，只要你没有停下脚步。" to "孔子",
    "人不是生来就被打败的，你可以消灭他，但不能打败他。" to "海明威",
    "自由不是想做什么就做什么，而是不想做什么就可以不做什么。" to "康德",
    "念念不忘，必有回响。" to "李叔同",
    "决定我们成为什么样的人的，不是我们的能力，而是我们的选择。" to "邓布利多",
    "种一棵树最好的时间是十年前，其次是现在。" to "丹比萨·莫约",
    "心如止水，行稳致远。" to "每日寄语"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContent {
            val currentDensity = LocalDensity.current
            // Clamp fontScale so large/XL system font settings never break timetable or card layouts
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = currentDensity.density,
                    fontScale = currentDensity.fontScale.coerceIn(0.85f, 1.05f)
                )
            ) {
                SnutAssistantRoot()
            }
        }
    }
}

private fun Modifier.bouncePress(onClick: () -> Unit): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bounce"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

/**
 * Clean, mature neutral canvas (WakeUp / iOS Calendar style — zero AI glow orbs).
 */
@Composable
private fun LiquidGlassBackdrop(isDark: Boolean = false, content: @Composable () -> Unit) {
    LiquidGlassCanvasBackground(isDark = isDark, content = content)
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    alpha: Float = 0.84f,
    content: @Composable () -> Unit
) {
    LiquidGlassCard(modifier = modifier, shape = shape, alpha = alpha, content = content)
}

@Composable
private fun rememberInnerPagerBoundaryConnection(
    parentPagerState: PagerState?,
    childPagerState: PagerState
): NestedScrollConnection {
    val scope = rememberCoroutineScope()
    return remember(parentPagerState, childPagerState) {
        object : NestedScrollConnection {
            override suspend fun onPreFling(available: Velocity): Velocity {
                val parent = parentPagerState ?: return Velocity.Zero
                val parentMoving = kotlin.math.abs(parent.currentPageOffsetFraction) > 0.004f
                val swipingPastLeft = !childPagerState.canScrollBackward && available.x > 300f && parent.canScrollBackward
                val swipingPastRight = !childPagerState.canScrollForward && available.x < -300f && parent.canScrollForward
                if (parentMoving || swipingPastLeft || swipingPastRight) {
                    val target = when {
                        available.x < -300f -> (parent.settledPage + 1).coerceAtMost(parent.pageCount - 1)
                        available.x > 300f -> (parent.settledPage - 1).coerceAtLeast(0)
                        else -> parent.currentPage
                    }
                    scope.launch { parent.animateScrollToPage(target) }
                    return Velocity(available.x, 0f)
                }
                return Velocity.Zero
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnutAssistantRoot(vm: MainViewModel = viewModel()) {
    val courses by vm.courses.collectAsState()
    val assignments by vm.assignments.collectAsState()
    val exams by vm.exams.collectAsState()
    val grades by vm.grades.collectAsState()
    val uiState by vm.uiState.collectAsState()

    val systemDark = isSystemInDarkTheme()
    val isDark = when (uiState.themeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }
    val rootView = LocalView.current
    SideEffect {
        val window = (rootView.context as? android.app.Activity)?.window
        if (window != null) {
            WindowCompat.getInsetsController(window, rootView).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    MaterialTheme(colorScheme = if (isDark) AppDarkColorScheme else AppLightColorScheme) {
    SnutAssistantRootContent(
        vm = vm,
        courses = courses,
        assignments = assignments,
        exams = exams,
        grades = grades,
        uiState = uiState,
        isDark = isDark
    )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SnutAssistantRootContent(
    vm: MainViewModel,
    courses: List<CourseEntity>,
    assignments: List<AssignmentEntity>,
    exams: List<ExamEntity>,
    grades: List<GradeEntity>,
    uiState: com.snut.assistant.ui.AccountUiState,
    isDark: Boolean
) {

    val mainPagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })
    val mainTabScope = rememberCoroutineScope()
    val selectedTab = mainPagerState.targetPage
    val switchToTab: (Int) -> Unit = { idx ->
        val target = idx.coerceIn(0, 4)
        if (mainPagerState.currentPage != target) {
            mainTabScope.launch { mainPagerState.animateScrollToPage(target) }
        }
    }
    var activeLogin by remember { mutableStateOf<LoginTarget?>(null) }
    var showTopBarExportDialog by remember { mutableStateOf(false) }

    if (showTopBarExportDialog) {
        ScheduleShareAndCalendarDialog(
            courses = courses,
            currentTeachingWeek = uiState.currentTeachingWeek,
            isSummerSchedule = uiState.isSummerSchedule,
            onImportCourses = vm::importSharedCourses,
            onDismiss = { showTopBarExportDialog = false }
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val bgPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            vm.saveCustomScheduleBg(uri)
        }
    }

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
            onCaptured = { cookies, url, pageHtml ->
                activeLogin = null
                when (loginTarget) {
                    LoginTarget.SNUT -> vm.saveSnutSession(cookies, url, pageHtml)
                    LoginTarget.CHAOXING -> vm.saveChaoxingSession(cookies)
                }
            }
        )
        return
    }

    val tabTitles = listOf("课程表", "学习通作业", "考试与成绩", "校园工具", "账号与提醒")
    val rootContext = LocalContext.current

    val activeNotices = if (uiState.activeNoticeList.isNotEmpty()) uiState.activeNoticeList
        else listOfNotNull(uiState.activeNoticeDialog)
    val isForceUpdatePending = uiState.availableUpdate?.forceUpdate == true
    val rootSessionStore = remember { SessionStore(rootContext) }
    var showFeatureOnboardingDialog by remember {
        mutableStateOf(!rootSessionStore.featureOnboardingDone)
    }
    var showOnboardingPermissionDialog by remember {
        mutableStateOf(!rootSessionStore.permissionOnboardingDone && rootSessionStore.featureOnboardingDone)
    }

    if (showFeatureOnboardingDialog && !isForceUpdatePending) {
        OnboardingGuideDialog(
            mandatory = true,
            onDismiss = {
                rootSessionStore.featureOnboardingDone = true
                showFeatureOnboardingDialog = false
                if (!rootSessionStore.permissionOnboardingDone) {
                    showOnboardingPermissionDialog = true
                }
            },
            onDeclineExit = {
                (rootContext as? android.app.Activity)?.finish()
            },
            onOpenPermissionGuide = {
                rootSessionStore.featureOnboardingDone = true
                showFeatureOnboardingDialog = false
                showOnboardingPermissionDialog = true
            }
        )
    }

    if (showOnboardingPermissionDialog && !showFeatureOnboardingDialog && !isForceUpdatePending) {
        PermissionGuideDialog(
            isOnboarding = true,
            onDismiss = {
                rootSessionStore.permissionOnboardingDone = true
                showOnboardingPermissionDialog = false
            }
        )
    }

    if (activeNotices.isNotEmpty() && !showOnboardingPermissionDialog && !showFeatureOnboardingDialog && (!isForceUpdatePending || uiState.activeNoticeDialog?.blocking == true)) {
        RemoteNoticeDialog(
            notices = activeNotices,
            isChecking = uiState.isCheckingNotice,
            onDismiss = { vm.dismissNoticeDialog() },
            onRecheck = { vm.checkRemoteNotice(forceShow = true) }
        )
    }

    if (uiState.activeNoticeDialog?.blocking != true) {
        uiState.availableUpdate?.let { update ->
            val updateDownloadScope = rememberCoroutineScope()
            var isDownloadingApk by remember(update.latestVersion) { mutableStateOf(false) }
            var downloadReadBytes by remember(update.latestVersion) { mutableStateOf(0L) }
            var downloadTotalBytes by remember(update.latestVersion) { mutableStateOf(-1L) }
            var downloadError by remember(update.latestVersion) { mutableStateOf<String?>(null) }
            var downloadedApkFile by remember(update.latestVersion) { mutableStateOf<java.io.File?>(null) }

            AlertDialog(
                onDismissRequest = { if (!update.forceUpdate && !isDownloadingApk) vm.dismissUpdateDialog() },
                properties = DialogProperties(
                    dismissOnBackPress = !update.forceUpdate && !isDownloadingApk,
                    dismissOnClickOutside = !update.forceUpdate && !isDownloadingApk
                ),
                title = {
                    Text(
                        text = if (update.forceUpdate) "⚠️ 请升级到 v${update.latestVersion}" else "发现新版本 v${update.latestVersion}",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "当前版本：v${BuildConfig.VERSION_NAME}  →  最新版：v${update.latestVersion}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (update.forceUpdate) Color(0xFFDC2626) else Color(0xFF1E5EFF),
                            fontWeight = FontWeight.SemiBold
                        )
                        if (update.forceUpdate) {
                            Text(
                                text = "当前版本已停止维护，请下载安装最新版后继续使用。",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFDC2626),
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = update.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF334155)
                        )
                        if (isDownloadingApk) {
                            val progress = if (downloadTotalBytes > 0) {
                                (downloadReadBytes.toFloat() / downloadTotalBytes.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val mbRead = String.format(java.util.Locale.US, "%.2f", downloadReadBytes / 1048576.0)
                            val mbTotal = if (downloadTotalBytes > 0) {
                                String.format(java.util.Locale.US, " / %.2f MB (%d%%)", downloadTotalBytes / 1048576.0, (progress * 100).toInt())
                            } else " MB"
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "⬇️ 正在软件内高速下载：$mbRead$mbTotal",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1D4ED8)
                                )
                                if (downloadTotalBytes > 0) {
                                    androidx.compose.material3.LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                            }
                        } else if (downloadedApkFile != null) {
                            Text(
                                text = "✅ 安装包已下载完成，点击下方「立即安装」直接覆盖升级（不丢失数据）",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF047857)
                            )
                        }
                        if (!downloadError.isNullOrBlank()) {
                            Text(
                                text = "⚠️ 直下失败：$downloadError（可重试或点浏览器备选）",
                                fontSize = 11.sp,
                                color = Color(0xFFDC2626)
                            )
                        }
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!isDownloadingApk) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        rootContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.mirrorDownloadUrl)))
                                    }
                                }
                            ) { Text("浏览器", fontSize = 11.5.sp) }
                        }
                        Button(
                            enabled = !isDownloadingApk,
                            onClick = {
                                val readyFile = downloadedApkFile
                                if (readyFile != null && readyFile.exists()) {
                                    com.snut.assistant.network.ApkDownloader.installApk(rootContext, readyFile)
                                    return@Button
                                }
                                isDownloadingApk = true
                                downloadError = null
                                downloadReadBytes = 0L
                                downloadTotalBytes = -1L
                                updateDownloadScope.launch {
                                    val candidateUrls = listOf(
                                        "https://dl.cyw.skin/v${update.latestVersion}/SnutHelper-v${update.latestVersion}.apk",
                                        update.mirrorDownloadUrl,
                                        update.downloadUrl
                                    )
                                    val res = com.snut.assistant.network.ApkDownloader.downloadApk(
                                        context = rootContext,
                                        urls = candidateUrls,
                                        version = update.latestVersion
                                    ) { read, total ->
                                        downloadReadBytes = read
                                        downloadTotalBytes = total
                                    }
                                    isDownloadingApk = false
                                    res.fold(
                                        onSuccess = { apk ->
                                            downloadedApkFile = apk
                                            com.snut.assistant.network.ApkDownloader.installApk(rootContext, apk)
                                        },
                                        onFailure = { err ->
                                            downloadError = err.message ?: "网络异常"
                                        }
                                    )
                                }
                            }
                        ) {
                            Text(
                                text = when {
                                    isDownloadingApk -> "下载中..."
                                    downloadedApkFile != null -> "📦 立即安装"
                                    else -> "⬇️ 应用内直接升级"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                dismissButton = if (update.forceUpdate || isDownloadingApk) null else {
                    {
                        TextButton(onClick = { vm.dismissUpdateDialog() }) {
                            Text("暂不更新", fontSize = 12.sp, color = Color(0xFF64748B))
                        }
                    }
                }
            )
        }
    }

    // Poll Gitee floating notice on launch and every 1 hour for urgent temporary alerts
    LaunchedEffect(Unit) {
        while (true) {
            vm.checkFloatingNotice()
            delay(3_600_000L)
        }
    }

    var showFloatingNoticeDetail by remember { mutableStateOf(false) }
    val activeFloatingNotice = uiState.activeFloatingNotice
    if (showFloatingNoticeDetail && activeFloatingNotice != null) {
        val notice = activeFloatingNotice
        AlertDialog(
            onDismissRequest = { showFloatingNoticeDetail = false },
            title = {
                Text(
                    text = notice.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = notice.content,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp
                    )
                    if (notice.actionText.isNotBlank() && notice.actionUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    rootContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notice.actionUrl)))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(notice.actionText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showFloatingNoticeDetail = false }) {
                    Text("知道了")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showFloatingNoticeDetail = false
                        vm.dismissFloatingNotice(notice.id)
                    }
                ) {
                    Text("不再显示此条", color = Color(0xFF64748B))
                }
            }
        )
    }

    // Auto-dismiss sync status banner 5 seconds after sync finishes so timetable stays uncluttered
    LaunchedEffect(uiState.isSyncing, uiState.snutSyncStatus, uiState.chaoxingSyncStatus, uiState.statusMessage) {
        if (!uiState.isSyncing &&
            (!uiState.snutSyncStatus.isNullOrBlank() ||
                !uiState.chaoxingSyncStatus.isNullOrBlank() ||
                !uiState.statusMessage.isNullOrBlank())
        ) {
            delay(5000)
            vm.dismissStatusBanners()
        }
    }

    val backdropBg = if (isDark) Color(0xFF0A0F1E) else Color(0xFFECEFF4)
    val navBackdrop = rememberLayerBackdrop {
        drawRect(backdropBg)
        drawContent()
    }

    LiquidGlassBackdrop(isDark = isDark) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(navBackdrop),
                topBar = {
                    AnimatedVisibility(
                        visible = selectedTab != 0,
                        enter = expandVertically(tween(140)) + fadeIn(tween(140)),
                        exit = shrinkVertically(tween(110)) + fadeOut(tween(110))
                    ) {
                        val tokens = LocalSnutColors.current
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                scrolledContainerColor = tokens.cardBg.copy(alpha = 0.88f),
                                titleContentColor = tokens.textPrimary
                            ),
                            title = {
                                Text(
                                    text = tabTitles[selectedTab],
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            actions = {
                                if (selectedTab == 1) {
                                    IconButton(onClick = { if (!uiState.isSyncingChaoxing) vm.syncChaoxingOnly() }) {
                                        Icon(Icons.Default.Refresh, contentDescription = "刷新学习通", tint = Color(0xFF15803D))
                                    }
                                } else if (selectedTab == 2) {
                                    IconButton(onClick = { if (!uiState.isSyncingSnut) vm.syncSnutOnly() }) {
                                        Icon(Icons.Default.Refresh, contentDescription = "刷新教务考试成绩", tint = tokens.accent)
                                    }
                                } else if (selectedTab == 4) {
                                    Row(
                                        modifier = Modifier.padding(end = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = tokens.accentSoft,
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier.clickable { copyApkDownloadLink(rootContext) }
                                        ) {
                                            Text(
                                                text = "📤 分享App",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = tokens.accent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                        Surface(
                                            color = tokens.accentSoft,
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier.clickable { showTopBarExportDialog = true }
                                        ) {
                                            Text(
                                                text = "📋 导出",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = tokens.accent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                        Surface(
                                            color = tokens.surfaceMuted,
                                            shape = CircleShape,
                                            border = BorderStroke(0.7.dp, tokens.cardBorder),
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clickable {
                                                    val nextMode = (uiState.themeMode + 1) % 3
                                                    vm.updateThemeMode(nextMode)
                                                    val label = when (nextMode) {
                                                        1 -> "☀️ 已切换：极简浅色"
                                                        2 -> "🌙 已切换：深空暗黑"
                                                        else -> "🔄 已切换：跟随系统"
                                                    }
                                                    android.widget.Toast.makeText(rootContext, label, android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("👕", fontSize = 13.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            ) { padding ->
                // Content flows full-height underneath the floating Kyant0 Liquid Glass capsule
                // so real-time refraction & vibrancy visibly bend over scrolling courses & cards!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = padding.calculateTopPadding())
                ) {
                AnimatedVisibility(visible = uiState.isSyncing) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = Color(0xFF1E5EFF)
                    )
                }
                // Compact dismissible sync toast bar (separate SNUT & Chaoxing status)
                val hasSplitStatus = !uiState.snutSyncStatus.isNullOrBlank() || !uiState.chaoxingSyncStatus.isNullOrBlank()
                AnimatedVisibility(
                    visible = hasSplitStatus || !uiState.statusMessage.isNullOrBlank(),
                    enter = fadeIn(tween(160)) + expandVertically(tween(160)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.7.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (hasSplitStatus) {
                                    uiState.snutSyncStatus?.takeIf { it.isNotBlank() }?.let { msg ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(color = Color(0xFFDBEAFE), shape = RoundedCornerShape(4.dp)) {
                                                Text(
                                                    "教务",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF1D4ED8),
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            if (uiState.isSyncingSnut) {
                                                CircularProgressIndicator(modifier = Modifier.size(11.dp), strokeWidth = 1.5.dp)
                                                Spacer(modifier = Modifier.width(5.dp))
                                            }
                                            Text(
                                                text = msg,
                                                fontSize = 11.sp,
                                                color = Color(0xFF1E293B),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    uiState.chaoxingSyncStatus?.takeIf { it.isNotBlank() }?.let { msg ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(color = Color(0xFFDCFCE7), shape = RoundedCornerShape(4.dp)) {
                                                Text(
                                                    "学习通",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF15803D),
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            if (uiState.isSyncingChaoxing) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(11.dp),
                                                    strokeWidth = 1.5.dp,
                                                    color = Color(0xFF15803D)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                            }
                                            Text(
                                                text = msg,
                                                fontSize = 11.sp,
                                                color = Color(0xFF1E293B),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = uiState.statusMessage.orEmpty(),
                                        fontSize = 12.sp,
                                        color = Color(0xFF1D4ED8),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            val allBannerText = listOfNotNull(
                                uiState.statusMessage,
                                uiState.snutSyncStatus,
                                uiState.chaoxingSyncStatus
                            ).joinToString(" ")
                            val isRateLimitHit = allBannerText.contains("已达每小时上限") ||
                                allBannerText.contains("调整限流") ||
                                allBannerText.contains("保护教务账号") ||
                                allBannerText.contains("防止学习通风控")
                            if (isRateLimitHit && selectedTab != 4) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = Color(0xFFFFF7ED),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(0.8.dp, Color(0xFFF59E0B)),
                                    modifier = Modifier.clickable {
                                        vm.dismissStatusBanners()
                                        switchToTab(4)
                                    }
                                ) {
                                    Text(
                                        text = "⚙️ 去调整",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFB45309),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (!uiState.isSyncing) {
                                IconButton(
                                    onClick = { vm.dismissStatusBanners() },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "关闭提示",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalPager(
                    state = mainPagerState,
                    beyondViewportPageCount = 1,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxSize()
                ) { tab ->
                    when (tab) {
                        0 -> ScheduleTab(
                            courses = courses,
                            assignments = assignments.filter { it.id !in uiState.ignoredAssignmentIds },
                            exams = exams,
                            currentTeachingWeek = uiState.currentTeachingWeek,
                            isSummerSchedule = uiState.isSummerSchedule,
                            pinnedHolidayKey = uiState.pinnedHolidayKey,
                            scheduleBgImagePath = uiState.scheduleBgImagePath,
                            scheduleCardAlpha = uiState.scheduleCardAlpha,
                            weather = uiState.weather,
                            isSyncing = uiState.isSyncingSnut,
                            onSyncNow = { if (!uiState.isSyncingSnut) vm.syncSnutOnly() },
                            onRefreshWeather = vm::refreshWeather,
                            onSetTeachingWeek = vm::setCurrentTeachingWeek,
                            onSelectPinnedHoliday = vm::updatePinnedHoliday,
                            onPickBgImage = { bgPickerLauncher.launch("image/*") },
                            onClearBgImage = vm::clearCustomScheduleBg,
                            onUpdateCardAlpha = vm::updateScheduleCardAlpha,
                            onGoLogin = { switchToTab(4) },
                            onSaveCourse = vm::saveCourse,
                            onDeleteCourse = vm::deleteCourse,
                            onMoveCourse = vm::moveCourse,
                            onImportSharedCourses = vm::importSharedCourses,
                            snutSessionExpired = uiState.snutSessionExpired,
                            parentPagerState = mainPagerState
                        )
                        1 -> AssignmentsTab(
                            assignments = assignments,
                            ignoredIds = uiState.ignoredAssignmentIds,
                            onToggleIgnore = vm::toggleIgnoreAssignment,
                            onGoLogin = { switchToTab(4) }
                        )
                        2 -> AcademicTab(
                            exams = exams,
                            grades = grades,
                            snutSessionExpired = uiState.snutSessionExpired,
                            onGoLogin = { switchToTab(4) },
                            parentPagerState = mainPagerState
                        )
                        3 -> ToolsTab(
                            studentName = uiState.studentName,
                            studentMajor = uiState.studentMajor,
                            studentEnrollDate = uiState.studentEnrollDate,
                            studentExpectedGradDate = uiState.studentExpectedGradDate,
                            snutLoggedIn = uiState.snutLoggedIn,
                            currentTeachingWeek = uiState.currentTeachingWeek,
                            exams = exams,
                            onRefreshProfile = { vm.refreshStudentProfile() },
                            onGoLogin = { switchToTab(4) }
                        )
                        else -> SettingsTab(
                            snutLoggedIn = uiState.snutLoggedIn,
                            chaoxingLoggedIn = uiState.chaoxingLoggedIn,
                            savedSnutUsername = uiState.savedSnutUsername,
                            savedChaoxingPhone = uiState.savedChaoxingPhone,
                            isSyncing = uiState.isSyncing,
                            notify24h = uiState.notify24h,
                            notify2h = uiState.notify2h,
                            classRemindMinutes = uiState.classRemindMinutes,
                            homeworkHours1 = uiState.homeworkHours1,
                            homeworkHours2 = uiState.homeworkHours2,
                            snutSyncIntervalHours = uiState.snutSyncIntervalHours,
                            chaoxingSyncIntervalHours = uiState.chaoxingSyncIntervalHours,
                            isSummerSchedule = uiState.isSummerSchedule,
                            persistentNextClassNotice = uiState.persistentNextClassNotice,
                            themeMode = uiState.themeMode,
                            navBarWidthDp = uiState.navBarWidthDp,
                            navBarHeightDp = uiState.navBarHeightDp,
                            navBarBottomOffsetDp = uiState.navBarBottomOffsetDp,
                            snutMaxPerHour = uiState.snutMaxPerHour,
                            cxMaxPerHour = uiState.cxMaxPerHour,
                            usageStats = uiState.usageStats,
                            courses = courses,
                            currentTeachingWeek = uiState.currentTeachingWeek,
                            onLoginSnutPassword = vm::loginSnutWithPassword,
                            onLoginChaoxingPassword = vm::loginChaoxingWithPassword,
                            onWebLoginSnut = { activeLogin = LoginTarget.SNUT },
                            onWebLoginChaoxing = { activeLogin = LoginTarget.CHAOXING },
                            onSyncSnut = { if (!uiState.isSyncingSnut) vm.syncSnutOnly() },
                            onSyncChaoxing = { if (!uiState.isSyncingChaoxing) vm.syncChaoxingOnly() },
                            onCheckUpdate = { if (!uiState.isCheckingUpdate) vm.checkForUpdate(silent = false) },
                            isCheckingUpdate = uiState.isCheckingUpdate,
                            onCheckNotice = { if (!uiState.isCheckingNotice) vm.checkRemoteNotice(forceShow = true) },
                            isCheckingNotice = uiState.isCheckingNotice,
                            onTestNotify = { vm.sendTestNotification() },
                            onToggle24h = vm::toggleNotify24h,
                            onToggle2h = vm::toggleNotify2h,
                            onSetClassRemindMinutes = vm::setClassRemindMinutes,
                            onSetHomeworkHours1 = vm::setHomeworkHours1,
                            onSetHomeworkHours2 = vm::setHomeworkHours2,
                            onSetSnutSyncIntervalHours = vm::setSnutSyncIntervalHours,
                            onSetChaoxingSyncIntervalHours = vm::setChaoxingSyncIntervalHours,
                            onSetSummerSchedule = vm::updateScheduleSeason,
                            onTogglePersistentNextClass = vm::updatePersistentNextClassNotice,
                            onSetThemeMode = vm::updateThemeMode,
                            onSetNavBarWidthDp = vm::updateNavBarWidthDp,
                            onSetNavBarHeightDp = vm::updateNavBarHeightDp,
                            onSetNavBarBottomOffsetDp = vm::updateNavBarBottomOffsetDp,
                            onResetNavBarLayout = vm::resetNavBarLayout,
                            onSetSnutMaxPerHour = vm::updateSnutMaxPerHour,
                            onSetCxMaxPerHour = vm::updateCxMaxPerHour,
                            onResetRateLimits = vm::resetRateLimits,
                            onImportSharedCourses = vm::importSharedCourses,
                            onClearSessions = { vm.clearSessions() }
                        )
                    }
                }
            }
            }

            // Split Floating Island Navigation (4-tab pill + detached Settings circle)
            RefractiveLiquidBottomBar(
                selectedTab = selectedTab,
                onSelect = switchToTab,
                backdrop = navBackdrop,
                tabProgress = (mainPagerState.currentPage + mainPagerState.currentPageOffsetFraction).coerceIn(0f, 4f),
                pillWidthDp = uiState.navBarWidthDp,
                pillHeightDp = uiState.navBarHeightDp,
                bottomOffsetDp = uiState.navBarBottomOffsetDp,
                modifier = Modifier.align(Alignment.BottomCenter)
            )

            // Compact global floating notice pill overlaid at the top across all tabs
            AnimatedVisibility(
                visible = activeFloatingNotice != null,
                enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(140)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 6.dp, start = 16.dp, end = 16.dp)
            ) {
                activeFloatingNotice?.let { notice ->
                    val (bgColor, borderColor, textColor, iconEmoji) = when (notice.level.lowercase()) {
                        "error" -> listOf(Color(0xF2FEF2F2), Color(0xFFFCA5A5), Color(0xFFB91C1C), "🚨")
                        "info" -> listOf(Color(0xF2EFF6FF), Color(0xFF93C5FD), Color(0xFF1D4ED8), "📢")
                        else -> listOf(Color(0xF2FFFBEB), Color(0xFFFCD34D), Color(0xFF92400E), "⚠️")
                    }
                    Surface(
                        color = bgColor as Color,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(0.9.dp, borderColor as Color),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .clickable { showFloatingNoticeDetail = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(text = iconEmoji as String, fontSize = 11.5.sp)
                            Text(
                                text = notice.brief,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor as Color,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = "详情",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor.copy(alpha = 0.85f)
                            )
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "关闭悬浮通知",
                                tint = textColor.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { vm.dismissFloatingNotice(notice.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyQuoteStrip() {
    val (quote, author) = remember { DailyQuotes.random() }
    Text(
        text = "「$quote」 — $author",
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = Color(0xFF64748B),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 1.dp)
    )
}

private data class PendingDragMove(
    val course: CourseEntity,
    val targetDay: Int,
    val targetStartSection: Int
)

@Composable
private fun ScheduleTab(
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

    val tokens = LocalSnutColors.current
    val shortDays = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    // Unified Theme A (crisp pastel) & Theme B (dark luminous glass) course palettes
    val tileTextColors = if (tokens.isDark) listOf(
        Color(0xFF7DD3FC),
        Color(0xFF5EEAD4),
        Color(0xFFC4B5FD),
        Color(0xFFFCD34D),
        Color(0xFFF9A8D4),
        Color(0xFF93C5FD),
        Color(0xFF86EFAC)
    ) else listOf(
        Color(0xFF1D4ED8),
        Color(0xFF0F766E),
        Color(0xFF6D28D9),
        Color(0xFFB45309),
        Color(0xFFBE185D),
        Color(0xFF0369A1),
        Color(0xFF15803D)
    )
    val tileBgColors = if (tokens.isDark) listOf(
        Color(0x3838BDF8),
        Color(0x3614B8A6),
        Color(0x388B5CF6),
        Color(0x36F59E0B),
        Color(0x36EC4899),
        Color(0x383B82F6),
        Color(0x3622C55E)
    ) else listOf(
        Color(0xFFEAF2FF),
        Color(0xFFE6F7F5),
        Color(0xFFF3EEFF),
        Color(0xFFFEF3E2),
        Color(0xFFFCEBF3),
        Color(0xFFE6F4FE),
        Color(0xFFE8F8EE)
    )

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

        if (snutSessionExpired) {
            SnutSessionExpiredBanner(onGoLogin = onGoLogin)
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
                        // Left time axis column (only 10 lightweight labels)
                        Column(modifier = Modifier.width(timeColWidth)) {
                            for (sec in 1..maxSections) {
                                Column(
                                    modifier = Modifier
                                        .width(timeColWidth)
                                        .height(rowHeight),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "$sec",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.textSecondary
                                    )
                                    Text(
                                        text = SnutScheduleClock.slot(sec, isSummerSchedule).startText,
                                        fontSize = 8.sp,
                                        color = tokens.textSecondary.copy(alpha = 0.72f)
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
private fun LunchPickerDialog(onDismiss: () -> Unit) {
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "今天中午吃什么？",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                rollTrigger++
                            },
                            label = { Text(cat, fontSize = 11.sp) }
                        )
                    }
                }

                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = popScale
                            scaleY = popScale
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = currentDish.emoji, fontSize = 40.sp)
                        Text(
                            text = currentDish.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1E3A8A)
                        )
                        Text(
                            text = if (isRolling) "正在帮你纠结..." else currentDish.tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF475569)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isRolling,
                onClick = { rollTrigger++ }
            ) {
                Text("换一个 🎲")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("就吃这个！")
            }
        }
    )
}

@Composable
private fun CoinFlipDialog(onDismiss: () -> Unit) {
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "🪙 命运掷硬币",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "纠结做决定？抛一枚硬币交给运气！",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = if (isFlipping) Color(0xFFF8FAFC)
                    else if (isHeads) Color(0xFFFFFBEB) else Color(0xFFEEF2FF),
                    shape = CircleShape,
                    border = BorderStroke(
                        3.dp,
                        if (isFlipping) Color(0xFFCBD5E1)
                        else if (isHeads) Color(0xFFF59E0B) else Color(0xFF6366F1)
                    ),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(116.dp)
                        .graphicsLayer {
                            rotationY = animAngle
                            scaleX = popScale
                            scaleY = popScale
                            cameraDistance = 12f * density
                        }
                        .clickable(enabled = !isFlipping) { flipTrigger++ }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isFlipping) "🪙" else if (isHeads) "☀️" else "🌙",
                                fontSize = 34.sp
                            )
                            Text(
                                text = if (isFlipping) "旋转中" else if (isHeads) "正面" else "反面",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isFlipping) Color(0xFF64748B)
                                else if (isHeads) Color(0xFFB45309) else Color(0xFF4338CA)
                            )
                        }
                    }
                }

                Text(
                    text = if (isFlipping) "硬币在空中飞旋..." else if (isHeads) "正面：就这么办 / 冲！" else "反面：再想想 / 歇一会",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isFlipping) Color(0xFF64748B)
                    else if (isHeads) Color(0xFFB45309) else Color(0xFF4338CA)
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "本轮统计：正面 $headsCount 次 · 反面 $tailsCount 次",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isFlipping,
                onClick = { flipTrigger++ }
            ) {
                Text("再抛一次 🪙")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("完成")
            }
        }
    )
}

@Composable
private fun AssignmentsTab(
    assignments: List<AssignmentEntity>,
    ignoredIds: Set<String> = emptySet(),
    onToggleIgnore: (String) -> Unit = {},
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
    fun isNotStarted(hw: AssignmentEntity): Boolean =
        hw.statusText.contains("未开始")

    fun isExpired(hw: AssignmentEntity): Boolean =
        !isNotStarted(hw) && (
            (hw.deadlineEpochMillis != null && hw.deadlineEpochMillis <= now) ||
                hw.statusText.contains("已过期") ||
                hw.statusText.contains("已截止")
            )

    val ignoredCount = assignments.count { it.id in ignoredIds }
    val pendingCount = assignments.count { !it.isSubmitted && !isExpired(it) && it.id !in ignoredIds }
    val urgentCount = assignments.count {
        !it.isSubmitted && it.id !in ignoredIds && !isNotStarted(it) && it.deadlineEpochMillis != null &&
            it.deadlineEpochMillis > now &&
            it.deadlineEpochMillis - now <= 24 * 3600_000L
    }

    val animatedPending by animateIntAsState(targetValue = pendingCount, label = "pendingAnim")
    val animatedUrgent by animateIntAsState(targetValue = urgentCount, label = "urgentAnim")

    val filtered = when (filterMode) {
        0 -> assignments.filter { !it.isSubmitted && !isExpired(it) && it.id !in ignoredIds }
        1 -> assignments.filter { it.isSubmitted }
        2 -> assignments.filter { !it.isSubmitted && isExpired(it) && it.id !in ignoredIds }
        3 -> assignments.filter { it.id in ignoredIds }
        else -> assignments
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

@Composable
private fun AcademicTab(
    exams: List<ExamEntity>,
    grades: List<GradeEntity>,
    snutSessionExpired: Boolean = false,
    onGoLogin: () -> Unit,
    parentPagerState: PagerState? = null
) {
    val academicPagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val academicScope = rememberCoroutineScope()
    val academicBoundaryConn = rememberInnerPagerBoundaryConnection(parentPagerState, academicPagerState)
    val mode = academicPagerState.targetPage

    Column(modifier = Modifier.fillMaxSize()) {
        if (snutSessionExpired) {
            SnutSessionExpiredBanner(onGoLogin = onGoLogin)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = mode == 0,
                onClick = { academicScope.launch { academicPagerState.animateScrollToPage(0) } },
                label = { Text("本学期考试 (${exams.size})") }
            )
            FilterChip(
                selected = mode == 1,
                onClick = { academicScope.launch { academicPagerState.animateScrollToPage(1) } },
                label = { Text("期末成绩 (${grades.size})") }
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "左右滑切换",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
        }

        @Suppress("DEPRECATION")
        @OptIn(ExperimentalFoundationApi::class)
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        HorizontalPager(
            state = academicPagerState,
            beyondViewportPageCount = 1,
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(academicBoundaryConn)
        ) { activeMode ->
            if (activeMode == 0) {
                val academicCtx = LocalContext.current
                val academicStore = remember { SessionStore(academicCtx) }
                var customVacDate by remember { mutableStateOf(academicStore.customVacationDate) }
                var showSetDateDialog by remember { mutableStateOf(false) }
                val lastExamRing = remember(exams, customVacDate) {
                    HolidayUtils.computeLastExamHolidayInfo(exams, customVacDate)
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
                    // Last-exam / Vacation Circular Countdown Banner at top of Exams tab
                    GlassCard(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (lastExamRing != null) {
                                    HolidayCountdownRing(info = lastExamRing)
                                    Column {
                                        Text(
                                            text = "距${lastExamRing.name}还有 ${lastExamRing.daysRemaining} 天",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "目标日期：${lastExamRing.date}（可在首页圆环置顶）",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Column {
                                        Text(
                                            text = "🎓 考完放假倒计时",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "暂未公布期末考试时间，点右侧自定义日期",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = Color(0xFFEFF6FF),
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier.clickable { showSetDateDialog = true }
                            ) {
                                Text(
                                    text = if (lastExamRing != null) "修改日期" else "设置日期",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1D4ED8),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (exams.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.Schedule,
                            title = "暂无期末考试安排",
                            subtitle = "登录陕西理工大学教务系统后将自动同步期末考试时间、考场与座位号",
                            actionLabel = "去登录教务",
                            onAction = onGoLogin
                        )
                    } else {
                        val examRows = remember(exams) { exams.chunked(2) }
                        val examCtx = LocalContext.current
                        val examListState = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = examListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                        items(examRows, key = { row -> row.joinToString("_") { it.id.toString() } }) { rowExams ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowExams.forEach { exam ->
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
                                            Column {
                                                Text(
                                                    text = exam.courseName,
                                                    fontSize = 13.5.sp,
                                                    lineHeight = 17.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(5.dp))
                                                Text(
                                                    text = exam.examTime,
                                                    fontSize = 11.5.sp,
                                                    lineHeight = 15.sp,
                                                    color = Color(0xFF2563EB),
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = buildString {
                                                        append(exam.location.ifBlank { "待定考场" })
                                                        if (exam.seatNumber.isNotBlank()) append(" · ${exam.seatNumber}座")
                                                    },
                                                    fontSize = 11.sp,
                                                    lineHeight = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    color = Color(0xFFDBEAFE),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = exam.examType.ifBlank { "考试" },
                                                        fontSize = 10.sp,
                                                        color = Color(0xFF1E40AF),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Surface(
                                                    color = Color(0xFFEFF6FF),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.clickable {
                                                        CalendarExportHelper.addExamToSystemCalendar(examCtx, exam)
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
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedSemester == "ALL",
                                    onClick = { selectedSemester = "ALL" },
                                    label = { Text("全部学期 (${grades.size})") }
                                )
                            }
                            items(semesters) { sem ->
                                val isCurrentTerm = semesterSortOrder(sem) == currentDateTermKey
                                FilterChip(
                                    selected = selectedSemester == sem,
                                    onClick = { selectedSemester = sem },
                                    label = {
                                        Text(
                                            if (isCurrentTerm) "${formatSemesterLabel(sem)} · 本学期"
                                            else formatSemesterLabel(sem)
                                        )
                                    }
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
                                    modifier = Modifier.clickable { showGpaSimulator = true }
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

@Composable
private fun SettingsTab(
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
private fun SnutSessionExpiredBanner(onGoLogin: () -> Unit) {
    Surface(
        color = Color(0xFFFFFBEB),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clickable(onClick = onGoLogin)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "⚠️ 教务登录态已过期（统一认证会定期掉线），当前显示本地缓存",
                fontSize = 11.sp,
                lineHeight = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF92400E),
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Surface(
                color = Color(0xFFD97706),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = "去重登",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun NativeLoginDialog(
    title: String,
    accountLabel: String,
    passwordLabel: String,
    initialAccount: String,
    keyboardType: KeyboardType,
    isSyncing: Boolean,
    isSnut: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit,
    onWebFallback: () -> Unit
) {
    var account by remember(initialAccount) { mutableStateOf(initialAccount) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isSnut) {
                    Surface(
                        color = Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.7.dp, Color(0xFFBFDBFE)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "💡 默认走教务直连接口，不使用统一身份认证（带验证码的是统一认证）。如提示密码错误，请点下方「统一身份认证网页登录」（注：统一认证会定期掉登录态，掉线时课表与考试页会提醒重登，不影响离线查看）。",
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            color = Color(0xFF1E3A8A),
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it },
                    label = { Text(accountLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    shape = RoundedCornerShape(10.dp),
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
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "仅加密保存在本地设备",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                    TextButton(
                        onClick = onWebFallback,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text(if (isSnut) "统一身份认证网页登录" else "验证码网页登录", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSyncing && account.isNotBlank() && password.isNotBlank(),
                onClick = { onSubmit(account.trim(), password) }
            ) {
                Text("登录并同步")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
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

@Composable
private fun SummaryMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, shape = RoundedCornerShape(18.dp)) {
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
    onAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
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
                    Button(
                        onClick = onAction,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(actionLabel)
                    }
                }
                if (!secondaryActionLabel.isNullOrBlank() && onSecondaryAction != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(secondaryActionLabel)
                    }
                }
            }
        }
    }
}

private fun formatCountdownBadge(hw: AssignmentEntity): String {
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

@Composable
private fun CourseEditorDialog(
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id > 0L) "本地调课 / 编辑课程" else "手动添加课程") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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

@Composable
private fun RemoteNoticeDialog(
    notices: List<RemoteNotice>,
    isChecking: Boolean,
    onDismiss: () -> Unit,
    onRecheck: () -> Unit
) {
    if (notices.isEmpty()) return
    var pageIdx by remember(notices) { mutableIntStateOf(0) }
    val safeIdx = pageIdx.coerceIn(0, notices.lastIndex)
    val notice = notices[safeIdx]

    val context = LocalContext.current
    val canDismissOutside = notices.none { it.blocking || it.isForce }

    var imageBitmap by remember(notice.imageUrl) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var imageLoading by remember(notice.imageUrl) { mutableStateOf(notice.imageUrl.isNotBlank()) }
    LaunchedEffect(notice.imageUrl) {
        if (notice.imageUrl.isNotBlank()) {
            imageLoading = true
            val bytes = UpdateChecker.fetchImageBytes(notice.imageUrl)
            imageBitmap = bytes?.let {
                runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull()
            }
            imageLoading = false
        } else {
            imageBitmap = null
            imageLoading = false
        }
    }

    Dialog(
        onDismissRequest = { if (canDismissOutside) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = canDismissOutside,
            dismissOnClickOutside = canDismissOutside,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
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
                        val badgeColor = when {
                            notice.blocking -> Color(0xFFFEE2E2)
                            notice.isForce -> Color(0xFFFEF3C7)
                            else -> Color(0xFFDBEAFE)
                        }
                        val badgeTextColor = when {
                            notice.blocking -> Color(0xFFDC2626)
                            notice.isForce -> Color(0xFFB45309)
                            else -> Color(0xFF1D4ED8)
                        }
                        val badgeLabel = when {
                            notice.blocking -> "重要通知"
                            notice.isForce -> "必读公告"
                            else -> "公告"
                        }
                        Surface(color = badgeColor, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = badgeLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeTextColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = notice.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (canDismissOutside) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "关闭公告",
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Body (scrollable when image/text; embedded WebView when docUrl is provided)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (notice.imageUrl.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF8FAFC)),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                imageLoading -> {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(160.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                    }
                                }
                                imageBitmap != null -> {
                                    Image(
                                        bitmap = imageBitmap!!,
                                        contentDescription = notice.title,
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "图片加载失败，可点击下方按钮查看",
                                        fontSize = 12.sp,
                                        color = Color(0xFF64748B),
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (notice.content.isNotBlank()) {
                        Text(
                            text = notice.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF334155),
                            lineHeight = 20.sp
                        )
                    }
                }

                val linkUrl = notice.actionUrl.ifBlank { notice.docUrl }
                val linkLabel = notice.actionText.ifBlank {
                    if (notice.docUrl.isNotBlank()) "打开在线文档" else "查看详情"
                }

                // Multi-notice pagination bar (shown when version.json provides 2+ notices)
                if (notices.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            enabled = safeIdx > 0,
                            onClick = { if (pageIdx > 0) pageIdx-- }
                        ) {
                            Text("‹ 上一条", fontSize = 12.sp)
                        }
                        Surface(
                            color = Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "公告 ${safeIdx + 1} / ${notices.size}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        TextButton(
                            enabled = safeIdx < notices.lastIndex,
                            onClick = { if (pageIdx < notices.lastIndex) pageIdx++ }
                        ) {
                            Text("下一条 ›", fontSize = 12.sp)
                        }
                    }
                }

                // Footer buttons (action link is primary blue; "我已知晓" is subtle gray so users actually read!)
                when {
                    notice.blocking -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (linkUrl.isNotBlank()) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(linkUrl)))
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(linkLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            OutlinedButton(
                                enabled = !isChecking,
                                onClick = onRecheck,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isChecking) "正在重新检查..." else "重新检查状态", color = Color(0xFFDC2626))
                            }
                        }
                    }
                    notice.isForce -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.8.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier.weight(0.85f)
                            ) {
                                Text("我已知晓", fontSize = 12.sp, color = Color(0xFF64748B))
                            }
                            if (linkUrl.isNotBlank()) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(linkUrl)))
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.25f)
                                ) {
                                    Text(linkLabel, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.8.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier.weight(0.85f)
                            ) {
                                Text("知道了", fontSize = 12.sp, color = Color(0xFF64748B))
                            }
                            if (linkUrl.isNotBlank()) {
                                Button(
                                    onClick = {
                                        onDismiss()
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(linkUrl)))
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1.25f)
                                ) {
                                    Text(linkLabel, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
private fun FreeRoomDialog(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.CHINA) }
    val shortFmt = remember { SimpleDateFormat("M/d", Locale.CHINA) }
    val dateOptions = remember {
        val labels = listOf("今天", "明天", "后天")
        labels.mapIndexed { offset, label ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            Triple(label, shortFmt.format(cal.time), dateFmt.format(cal.time))
        }
    }
    val periodOptions = remember {
        listOf(
            Triple("1-2节", 1, 2),
            Triple("3-4节", 3, 4),
            Triple("5-6节", 5, 6),
            Triple("7-8节", 7, 8),
            Triple("9-10节", 9, 10),
            Triple("上午(1-4)", 1, 4),
            Triple("下午(5-8)", 5, 8)
        )
    }
    val defaultPeriodIndex = remember {
        val nowMin = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }
        when {
            nowMin < 10 * 60 -> 0
            nowMin < 12 * 60 -> 1
            nowMin < 16 * 60 -> 2
            nowMin < 18 * 60 -> 3
            else -> 4
        }
    }

    var selectedDateIdx by remember { mutableIntStateOf(0) }
    var dateBegin by remember { mutableStateOf(dateOptions[0].third) }
    var dateEnd by remember { mutableStateOf(dateOptions[0].third) }
    var cycleCountText by remember { mutableStateOf("1") }
    var cycleType by remember { mutableStateOf("1") } // "1"=天, "2"=周

    var timeMode by remember { mutableStateOf("0") } // "0"=按小节, "1"=按使用时间
    var selectedPeriodIdx by remember { mutableIntStateOf(defaultPeriodIndex) }
    var customStartSec by remember { mutableStateOf(periodOptions[defaultPeriodIndex].second.toString()) }
    var customEndSec by remember { mutableStateOf(periodOptions[defaultPeriodIndex].third.toString()) }
    var timeBeginStr by remember { mutableStateOf("08:00") }
    var timeEndStr by remember { mutableStateOf("10:00") }

    var selectedCampusId by remember { mutableStateOf("2") } // 默认北区
    var selectedBuildingId by remember { mutableStateOf("") }
    var selectedRoomTypeId by remember { mutableStateOf("") }
    var minSeats by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var rooms by remember { mutableStateOf<List<FreeRoomItem>>(emptyList()) }
    var hasSearched by remember { mutableStateOf(false) }

    val timePresetOptions = remember {
        listOf(
            "08:00" to "10:00",
            "10:00" to "12:00",
            "14:00" to "16:00",
            "16:00" to "18:00",
            "19:00" to "21:00"
        )
    }

    val filteredBuildings = remember(selectedCampusId) {
        FreeRoomService.buildingOptions.filter {
            it.id.isEmpty() || selectedCampusId.isEmpty() || it.campusId == selectedCampusId
        }
    }

    fun runSearch() {
        scope.launch {
            isLoading = true
            errorMsg = null
            val tBegin = if (timeMode == "1") timeBeginStr.ifBlank { "08:00" } else customStartSec.ifBlank { "1" }
            val tEnd = if (timeMode == "1") timeEndStr.ifBlank { "10:00" } else customEndSec.ifBlank { tBegin }
            val res = FreeRoomService.queryFreeRooms(
                FreeRoomQueryParams(
                    dateBegin = dateBegin.ifBlank { dateOptions[0].third },
                    dateEnd = dateEnd.ifBlank { dateBegin.ifBlank { dateOptions[0].third } },
                    cycleCount = cycleCountText.toIntOrNull()?.coerceIn(1, 30) ?: 1,
                    cycleType = cycleType,
                    timeMode = timeMode,
                    timeBegin = tBegin,
                    timeEnd = tEnd,
                    campusId = selectedCampusId,
                    buildingId = selectedBuildingId,
                    roomTypeId = selectedRoomTypeId,
                    minSeats = minSeats,
                    keyword = keyword
                )
            )
            rooms = res.rooms
            errorMsg = res.error
            hasSearched = true
            isLoading = false
        }
    }

    fun resetFilters() {
        selectedDateIdx = 0
        dateBegin = dateOptions[0].third
        dateEnd = dateOptions[0].third
        cycleCountText = "1"
        cycleType = "1"
        timeMode = "0"
        selectedPeriodIdx = defaultPeriodIndex
        customStartSec = periodOptions[defaultPeriodIndex].second.toString()
        customEndSec = periodOptions[defaultPeriodIndex].third.toString()
        timeBeginStr = "08:00"
        timeEndStr = "10:00"
        selectedCampusId = "2"
        selectedBuildingId = ""
        selectedRoomTypeId = ""
        minSeats = ""
        keyword = ""
    }

    LaunchedEffect(Unit) {
        runSearch()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "🏫 陕理工空教室查询",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "同步教务完整筛选条件 · 免登录实时查询",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            color = if (showAdvanced) Color(0xFFDBEAFE) else Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable { showAdvanced = !showAdvanced }
                        ) {
                            Text(
                                text = if (showAdvanced) "收起高级" else "日期/周期/容量",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (showAdvanced) Color(0xFF1D4ED8) else Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "关闭", tint = Color(0xFF64748B), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // 1. Date quick chips + Campus chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dateOptions.forEachIndexed { idx, (label, shortDate, ymd) ->
                        val selected = selectedDateIdx == idx && dateBegin == ymd && dateEnd == ymd
                        Surface(
                            color = if (selected) Color(0xFF1E5EFF) else Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable {
                                selectedDateIdx = idx
                                dateBegin = ymd
                                dateEnd = ymd
                            }
                        ) {
                            Text(
                                text = "$label $shortDate",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else Color(0xFF334155),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    FreeRoomService.campusOptions.forEach { (cid, cname) ->
                        val selected = selectedCampusId == cid
                        Surface(
                            color = if (selected) Color(0xFFDCFCE7) else Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.6.dp, if (selected) Color(0xFF86EFAC) else Color(0xFFE2E8F0)),
                            modifier = Modifier.clickable {
                                selectedCampusId = cid
                                if (selectedBuildingId.isNotEmpty() &&
                                    FreeRoomService.buildingOptions.none { it.id == selectedBuildingId && (cid.isEmpty() || it.campusId == cid) }
                                ) {
                                    selectedBuildingId = ""
                                }
                            }
                        ) {
                            Text(
                                text = cname.replace("校区", ""),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color(0xFF15803D) else Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // 2. Building chips (教学楼)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(filteredBuildings, key = { it.id.ifEmpty { "all_b" } }) { b ->
                        val selected = selectedBuildingId == b.id
                        Surface(
                            color = if (selected) Color(0xFFFEF3C7) else Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.8.dp, if (selected) Color(0xFFF59E0B) else Color(0xFFE2E8F0)),
                            modifier = Modifier.clickable { selectedBuildingId = b.id }
                        ) {
                            Text(
                                text = b.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color(0xFFB45309) else Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // 3. Room Type chips (教室类型)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(FreeRoomService.roomTypeOptions, key = { it.first.ifEmpty { "all_t" } }) { (tid, tname) ->
                        val selected = selectedRoomTypeId == tid
                        Surface(
                            color = if (selected) Color(0xFFEDE9FE) else Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.8.dp, if (selected) Color(0xFF7C3AED) else Color(0xFFE2E8F0)),
                            modifier = Modifier.clickable { selectedRoomTypeId = tid }
                        ) {
                            Text(
                                text = tname,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color(0xFF6D28D9) else Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // 4. Time mode toggle (按小节 / 按使用时间) + presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (timeMode == "0") Color(0xFF1E5EFF) else Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.clickable { timeMode = "0" }
                    ) {
                        Text(
                            text = "按小节",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (timeMode == "0") Color.White else Color(0xFF475569),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = if (timeMode == "1") Color(0xFF1E5EFF) else Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.clickable { timeMode = "1" }
                    ) {
                        Text(
                            text = "按时间",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (timeMode == "1") Color.White else Color(0xFF475569),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }

                    if (timeMode == "0") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(periodOptions.size) { idx ->
                                val (label, s, e) = periodOptions[idx]
                                val selected = customStartSec == s.toString() && customEndSec == e.toString()
                                Surface(
                                    color = if (selected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(0.8.dp, if (selected) Color(0xFF1E5EFF) else Color(0xFFE2E8F0)),
                                    modifier = Modifier.clickable {
                                        selectedPeriodIdx = idx
                                        customStartSec = s.toString()
                                        customEndSec = e.toString()
                                    }
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color(0xFF1E5EFF) else Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(timePresetOptions) { (tb, te) ->
                                val selected = timeBeginStr == tb && timeEndStr == te
                                Surface(
                                    color = if (selected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(0.8.dp, if (selected) Color(0xFF1E5EFF) else Color(0xFFE2E8F0)),
                                    modifier = Modifier.clickable {
                                        timeBeginStr = tb
                                        timeEndStr = te
                                    }
                                ) {
                                    Text(
                                        text = "$tb-$te",
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color(0xFF1E5EFF) else Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Expandable Advanced Options (日期范围 / 时间周期 / 自定义起止小节或时间 / 容量)
                AnimatedVisibility(visible = showAdvanced) {
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.7.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = dateBegin,
                                    onValueChange = { dateBegin = it },
                                    label = { Text("起始日期", fontSize = 10.sp) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = dateEnd,
                                    onValueChange = { dateEnd = it },
                                    label = { Text("结束日期", fontSize = 10.sp) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("周期: 每", fontSize = 11.sp, color = Color(0xFF475569))
                                OutlinedTextField(
                                    value = cycleCountText,
                                    onValueChange = { s -> cycleCountText = s.filter(Char::isDigit).take(2) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.width(56.dp)
                                )
                                listOf("1" to "天", "2" to "周").forEach { (ct, label) ->
                                    Surface(
                                        color = if (cycleType == ct) Color(0xFF1E5EFF) else Color.White,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(0.7.dp, if (cycleType == ct) Color(0xFF1E5EFF) else Color(0xFFCBD5E1)),
                                        modifier = Modifier.clickable { cycleType = ct }
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (cycleType == ct) Color.White else Color(0xFF475569),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = minSeats,
                                    onValueChange = { s -> minSeats = s.filter(Char::isDigit).take(4) },
                                    label = { Text("最小容量", fontSize = 10.sp) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (timeMode == "0") {
                                    OutlinedTextField(
                                        value = customStartSec,
                                        onValueChange = { s -> customStartSec = s.filter(Char::isDigit).take(2) },
                                        label = { Text("起始小节(1-11)", fontSize = 10.sp) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = customEndSec,
                                        onValueChange = { s -> customEndSec = s.filter(Char::isDigit).take(2) },
                                        label = { Text("结束小节(1-11)", fontSize = 10.sp) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    OutlinedTextField(
                                        value = timeBeginStr,
                                        onValueChange = { timeBeginStr = it.take(5) },
                                        label = { Text("起始时间(HH:mm)", fontSize = 10.sp) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = timeEndStr,
                                        onValueChange = { timeEndStr = it.take(5) },
                                        label = { Text("结束时间(HH:mm)", fontSize = 10.sp) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Keyword + Reset + Search row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        placeholder = { Text("教室名筛选（如 801、302）", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        enabled = !isLoading,
                        onClick = { resetFilters() },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp)
                    ) {
                        Text("重置", fontSize = 12.sp)
                    }
                    Button(
                        enabled = !isLoading,
                        onClick = { runSearch() },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Text(if (isLoading) "查询中" else "查询", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Status summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val timeSummary = if (timeMode == "1") "$timeBeginStr-$timeEndStr" else "第${customStartSec}-${customEndSec}节"
                    val dateSummary = if (dateBegin == dateEnd) dateBegin.takeLast(5) else "${dateBegin.takeLast(5)}~${dateEnd.takeLast(5)}"
                    Text(
                        text = when {
                            isLoading -> "正在查询教务系统空教室..."
                            errorMsg != null -> errorMsg!!
                            hasSearched -> "$dateSummary $timeSummary · 共找到 ${rooms.size} 间空教室"
                            else -> "选择条件后点击查询"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (errorMsg != null) Color(0xFFDC2626) else Color(0xFF1E5EFF)
                    )
                }

                // Results list
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF8FAFC))
                ) {
                    when {
                        isLoading -> {
                            CircularProgressIndicator(
                                modifier = Modifier.align(Alignment.Center).size(28.dp),
                                strokeWidth = 2.5.dp
                            )
                        }
                        rooms.isEmpty() && hasSearched && errorMsg == null -> {
                            Text(
                                text = "当前时段与楼栋下暂无空闲教室\n可切换其他教学楼或校区试试",
                                fontSize = 12.sp,
                                color = Color(0xFF64748B),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.align(Alignment.Center).padding(16.dp)
                            )
                        }
                        else -> {
                            LazyColumn(
                                contentPadding = PaddingValues(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(rooms) { room ->
                                    Surface(
                                        color = Color.White,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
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
                                                Text(
                                                    text = room.name,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF0F172A)
                                                )
                                                Text(
                                                    text = "${room.campus} · ${room.building}",
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF64748B)
                                                )
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (room.type.isNotBlank()) {
                                                    Surface(
                                                        color = Color(0xFFF1F5F9),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = room.type,
                                                            fontSize = 10.sp,
                                                            color = Color(0xFF475569),
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (room.seats.isNotBlank()) {
                                                    Surface(
                                                        color = Color(0xFFEFF6FF),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "${room.seats}座",
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF1E5EFF),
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
                }
            }
        }
    }
}

@Composable
private fun ElectricMeterDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SessionStore(context) }
    val scope = rememberCoroutineScope()

    var savedOpenId by remember { mutableStateOf(store.electricOpenId) }
    var editingLink by remember { mutableStateOf(savedOpenId.isBlank()) }
    var inputLink by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var meters by remember { mutableStateOf<List<ElectricMeterBalance>>(emptyList()) }
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("确认清除电费链接？", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "将删除本机已保存的电费查询链接，下次查询需重新从学校公众号复制绑定，确定清除？",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    onClick = {
                        showClearConfirm = false
                        store.electricOpenId = ""
                        savedOpenId = ""
                        meters = emptyList()
                        inputLink = ""
                        errorMsg = null
                        editingLink = true
                    }
                ) { Text("确定清除") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("取消", color = Color(0xFF64748B))
                }
            }
        )
    }

    fun queryNow(openIdToUse: String) {
        if (isLoading) return
        scope.launch {
            isLoading = true
            errorMsg = null
            val res = ElectricMeterService.fetchMetersAndBalances(openIdToUse)
            meters = res.meters
            errorMsg = res.error
            isLoading = false
        }
    }

    LaunchedEffect(savedOpenId) {
        if (savedOpenId.isNotBlank() && !editingLink) {
            queryNow(savedOpenId)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "⚡ 宿舍电费查询",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "仅本机只读查询剩余电量 · 缴费请前往官方公众号",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", tint = Color(0xFF64748B), modifier = Modifier.size(18.dp))
                    }
                }

                if (editingLink) {
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.7.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "首次绑定步骤（仅需操作一次）：",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "1. 在微信打开学校电费公众号 → 点击电费查询页面\n2. 点击右上角「···」→「复制链接」\n3. 粘贴到下方输入框即可（openId 永久有效，仅加密存本机，切勿发给他人）",
                                fontSize = 11.5.sp,
                                lineHeight = 17.sp,
                                color = Color(0xFF475569)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = inputLink,
                        onValueChange = { inputLink = it },
                        label = { Text("粘贴电费页面链接或 openId", fontSize = 12.sp) },
                        placeholder = { Text("https://hqkddk.snut.edu.cn/electricmeter/...", fontSize = 11.sp) },
                        maxLines = 3,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!errorMsg.isNullOrBlank()) {
                        Text(
                            text = errorMsg!!,
                            fontSize = 11.5.sp,
                            color = Color(0xFFDC2626)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (savedOpenId.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    editingLink = false
                                    errorMsg = null
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("取消", fontSize = 13.sp) }
                        }
                        Button(
                            enabled = inputLink.isNotBlank() && !isLoading,
                            onClick = {
                                val extracted = ElectricMeterService.extractOpenId(inputLink)
                                if (extracted.isBlank()) {
                                    errorMsg = "未检测到 openId，请确保复制的是微信电费页面的完整链接"
                                } else {
                                    val changed = savedOpenId != extracted
                                    store.electricOpenId = extracted
                                    savedOpenId = extracted
                                    editingLink = false
                                    errorMsg = null
                                    // If savedOpenId changed, LaunchedEffect(savedOpenId) triggers queryNow once;
                                    // avoid firing two concurrent queries against the meter concentrator!
                                    if (!changed) {
                                        queryNow(extracted)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("保存并查询", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    if (isLoading) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("正在查询宿舍电表实时余额...", fontSize = 12.sp, color = Color(0xFF64748B))
                            }
                        }
                    } else if (!errorMsg.isNullOrBlank()) {
                        Surface(
                            color = Color(0xFFFEF2F2),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg!!,
                                fontSize = 12.sp,
                                color = Color(0xFFDC2626),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            meters.forEachIndexed { idx, m ->
                                val isFailStatus = m.status.contains("失败") || m.status.contains("错误") || m.status.contains("异常")
                                val isTripStatus = m.status.contains("跳闸") || m.status.contains("欠费") || m.status.contains("断")
                                val isNormalStatus = m.status.contains("正常") || m.status.contains("通电") || m.status.contains("合闸")
                                val statusBg = when {
                                    isFailStatus -> Color(0xFFFEE2E2)
                                    isTripStatus -> Color(0xFFFFEDD5)
                                    isNormalStatus -> Color(0xFFDCFCE7)
                                    else -> Color(0xFFF1F5F9)
                                }
                                val statusFg = when {
                                    isFailStatus -> Color(0xFFDC2626)
                                    isTripStatus -> Color(0xFFEA580C)
                                    isNormalStatus -> Color(0xFF15803D)
                                    else -> Color(0xFF475569)
                                }
                                val cardBorderColor = when {
                                    isFailStatus -> Color(0xFFFECACA)
                                    isTripStatus -> Color(0xFFFED7AA)
                                    else -> Color(0xFFE2E8F0)
                                }
                                val remIsNum = m.remaining.toDoubleOrNull() != null
                                val usedIsNum = m.totalUsed.toDoubleOrNull() != null
                                val lightIsNum = m.lightingRemaining.toDoubleOrNull() != null
                                Surface(
                                    color = Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(0.8.dp, cardBorderColor),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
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
                                                    text = m.userAddress.ifBlank { m.userName.ifBlank { "已绑定电表" } },
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF0F172A)
                                                )
                                                if (m.meterCode.isNotBlank()) {
                                                    Text(
                                                        text = "表号：${m.meterCode}",
                                                        fontSize = 11.sp,
                                                        color = Color(0xFF64748B)
                                                    )
                                                }
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (m.status.contains("失败")) {
                                                    Surface(
                                                        color = Color(0xFFEFF6FF),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.clickable(enabled = !isLoading) {
                                                            scope.launch {
                                                                isLoading = true
                                                                val updated = ElectricMeterService.querySingleMeter(savedOpenId, m)
                                                                meters = meters.toMutableList().also { it[idx] = updated }
                                                                isLoading = false
                                                            }
                                                        }
                                                    ) {
                                                        Text(
                                                            text = "重试",
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF1E5EFF),
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                                Surface(
                                                    color = statusBg,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = m.status,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = statusFg,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                color = if (remIsNum) Color(0xFFEFF6FF) else Color(0xFFFEF2F2),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Text(
                                                        text = when {
                                                            m.isAfterMoney -> "用户余额"
                                                            m.isThirdPartyMeter -> "空调剩余"
                                                            else -> "电表剩余"
                                                        },
                                                        fontSize = 11.sp,
                                                        color = Color(0xFF475569)
                                                    )
                                                    Text(
                                                        text = if (remIsNum) "${m.remaining} ${if (m.isAfterMoney) "元" else "度"}" else m.remaining,
                                                        fontSize = if (remIsNum) 20.sp else 16.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (remIsNum) Color(0xFF1E5EFF) else Color(0xFFDC2626)
                                                    )
                                                }
                                            }

                                            if (m.isThirdPartyMeter && m.lightingRemaining.isNotBlank()) {
                                                Surface(
                                                    color = Color(0xFFECFDF5),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp)) {
                                                        Text("照明剩余", fontSize = 11.sp, color = Color(0xFF475569))
                                                        Text(
                                                            text = if (lightIsNum) "${m.lightingRemaining} 度" else m.lightingRemaining,
                                                            fontSize = if (lightIsNum) 20.sp else 16.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (lightIsNum) Color(0xFF059669) else Color(0xFFDC2626)
                                                        )
                                                    }
                                                }
                                            } else if (m.totalUsed.isNotBlank()) {
                                                Surface(
                                                    color = Color.White,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp)) {
                                                        Text("累计用电", fontSize = 11.sp, color = Color(0xFF475569))
                                                        Text(
                                                            text = if (usedIsNum) "${m.totalUsed} 度" else m.totalUsed,
                                                            fontSize = if (usedIsNum) 18.sp else 15.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (usedIsNum) Color(0xFF334155) else Color(0xFF64748B)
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    inputLink = ""
                                    errorMsg = null
                                    editingLink = true
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) { Text("更换链接", fontSize = 12.sp) }
                            TextButton(
                                onClick = { showClearConfirm = true },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) { Text("清除链接", fontSize = 12.sp, color = Color(0xFF94A3B8)) }
                        }
                        Button(
                            enabled = !isLoading,
                            onClick = { queryNow(savedOpenId) },
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("刷新电量", fontSize = 13.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CampusToolsDialog(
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
            .clickable(onClick = onClick)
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

private fun shortenCourseName(raw: String): String {
    val clean = raw.trim()
    if (clean.length <= 5) return clean

    val exactRules = listOf(
        "马克思主义基本原理" to "马原",
        "毛泽东思想和中国特色社会主义理论体系概论" to "毛概",
        "习近平新时代中国特色社会主义思想概论" to "习概",
        "中国近现代史纲要" to "近代史",
        "思想道德与法治" to "思修",
        "形势与政策" to "形政",
        "概率论与数理统计" to "概率论",
        "数据库原理及应用" to "数据库",
        "数据结构与算法" to "数据结构",
        "计算机组成原理" to "计组",
        "计算机网络" to "计网",
        "数据科学导论" to "数据科学",
        "常微分方程" to "常微分",
        "数学分析" to "数分",
        "高等数学" to "高数",
        "线性代数" to "线代",
        "大学物理" to "大物",
        "大学英语" to "大英",
        "大学体育" to "体育"
    )
    for ((full, short) in exactRules) {
        if (clean.startsWith(full)) {
            val suffix = clean.removePrefix(full).trim()
            val numMatch = Regex("""^[（(]([一二三四五六1-6])[）)]""").find(suffix)
            return if (numMatch != null) "$short(${numMatch.groupValues[1]})" else short
        }
    }
    // Strip trailing verbose parentheses if name is still long
    val stripped = clean.replace(Regex("""[（(][^）)]{3,}[）)]$"""), "").trim()
    return if (stripped.isNotBlank() && stripped.length < clean.length) stripped else clean
}

private fun formatAbsoluteDeadline(hw: AssignmentEntity, notStarted: Boolean): String {
    val prefix = if (notStarted) "开始" else "截止"
    val ts = hw.deadlineEpochMillis
    if (ts != null && ts > 0L) {
        val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
        return "$prefix ${fmt.format(Date(ts))}"
    }
    val raw = hw.deadlineText.trim()
    return if (raw.isNotBlank()) "$prefix $raw" else if (notStarted) "尚未开始" else "无截止时间"
}

@Composable
private fun ToolsTab(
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
                            modifier = Modifier.clickable {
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
                    Surface(
                        color = Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showToolsWidgetDialog = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("📌 一键加桌面小部件", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8), maxLines = 1)
                            Text("支持 2×2 轻量 / 4×2 双列", fontSize = 9.5.sp, color = Color(0xFF64748B), maxLines = 1)
                        }
                    }
                    Surface(
                        color = Color(0xFFF0FDF4),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showToolsPermDialog = true }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("🛡️ 权限防杀后台引导", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF15803D), maxLines = 1)
                            Text("通知 / 闹钟 / 电池优化", fontSize = 9.5.sp, color = Color(0xFF64748B), maxLines = 1)
                        }
                    }
                }
            }
        }
        // 1. 顶部：超紧凑 5 宫格快捷工具栏（单行直达）
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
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
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://authserver.snut.edu.cn/retrieve-password/retrievePassword/index.html?#/")
                                    )
                                )
                            }
                        }
                    )
                    ToolGridTile(
                        emoji = "📚",
                        title = "图书馆",
                        accentBg = Color(0xFFE0F2FE),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://findsnut.libsp.com/#/login")
                                    )
                                )
                            }
                        }
                    )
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
                            Surface(
                                color = Color(0xFFF1F5F9),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable(enabled = !isCampusBusy) {
                                    campusActionMsg = null
                                    refreshCampusNet()
                                }
                            ) {
                                Text(
                                    text = if (isCampusBusy) "..." else "↻ 刷新",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF334155),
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
                            Surface(
                                color = Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.7.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = st.message,
                                    fontSize = 12.5.sp,
                                    color = Color(0xFF64748B),
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                        is CampusNetState.Connected -> {
                            val info = st.info
                            val isExpiringSoon = (info.remainingDays ?: 99.0) < 5.0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = when {
                                        info.needsPasswordForPlans -> Color(0xFFFFFBEB)
                                        isExpiringSoon -> Color(0xFFFEF2F2)
                                        else -> Color(0xFFEFF6FF)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { showCampusPwdDialog = true }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("剩余有效期", fontSize = 11.sp, color = Color(0xFF475569))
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
                                                    modifier = Modifier.clickable(enabled = kickingSessionId == null) {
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            color = accentBg,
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
            color = Color(0xFF334155),
            maxLines = 1
        )
    }
}
