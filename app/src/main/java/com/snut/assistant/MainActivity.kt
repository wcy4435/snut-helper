package com.snut.assistant
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars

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
import androidx.lifecycle.repeatOnLifecycle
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
    "明德、砺志、博学、笃行。" to "陕理工校训",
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
    "心如止水，行稳致远。" to "每日寄语",
    "追风赶月莫停留，平芜尽处是春山。" to "田锡",
    "且将新火试新茶，诗酒趁年华。" to "苏轼",
    "竹杖芒鞋轻胜马，谁怕？一蓑烟雨任平生。" to "苏轼",
    "行到水穷处，坐看云起时。" to "王维",
    "长风破浪会有时，直挂云帆济沧海。" to "李白",
    "天生我材必有用，千金散尽还复来。" to "李白",
    "千磨万击还坚劲，任尔东西南北风。" to "郑燮",
    "纸上得来终觉浅，绝知此事要躬行。" to "陆游",
    "山重水复疑无路，柳暗花明又一村。" to "陆游",
    "非淡泊无以明志，非宁静无以致远。" to "诸葛亮",
    "天行健，君子以自强不息。" to "《周易》",
    "路漫漫其修远兮，吾将上下而求索。" to "屈原",
    "君子藏器于身，待时而动。" to "《周易》",
    "业精于勤，荒于嬉；行成于思，毁于随。" to "韩愈",
    "书山有路勤为径，学海无涯苦作舟。" to "韩愈",
    "盛年不重来，一日难再晨。" to "陶渊明",
    "流水不争先，争的是滔滔不绝。" to "《道德经》",
    "合抱之木，生于毫末；九层之台，起于累土。" to "《道德经》",
    "知人者智，自知者明；胜人者有力，自胜者强。" to "《道德经》",
    "万物皆有裂痕，那是光照进来的地方。" to "莱昂纳德·科恩",
    "在隆冬，我终于知道，我身上有一个不可战胜的夏天。" to "加缪",
    "你所热爱的，就是你的生活。" to "每日寄语",
    "把简单的事做到极致，就是不简单。" to "每日寄语",
    "保持饥饿，保持愚蠢。" to "史蒂夫·乔布斯",
    "预测未来的最好方式，就是去创造未来。" to "艾伦·凯",
    "自律给我自由。" to "每日寄语",
    "不要温和地走进那个良夜。" to "狄兰·托马斯",
    "一个人知道自己为什么而活，就可以忍受任何一种生活。" to "尼采",
    "生活不是等待暴风雨过去，而是学会在雨中起舞。" to "维维安·格林",
    "星光不问赶路人，时光不负有心人。" to "大冰",
    "凡是过往，皆为序章。" to "莎士比亚",
    "心之所向，素履以往。" to "七堇年",
    "慢慢来，比较快。" to "每日寄语",
    "但行好事，莫问前程。" to "《增广贤文》",
    "愿你出走半生，归来仍是少年。" to "每日寄语",
    "没有一个冬天不可逾越，没有一个春天不会来临。" to "每日寄语",
    "与其焦虑明天，不如把今天这节课上好。" to "校园寄语",
    "所有看似突然的幸运，都是日复一日的伏笔。" to "校园寄语",
    "你只管努力，时间会给你答案。" to "校园寄语",
    "清醒、自律、知进退、明得失。" to "每日寄语",
    "山高路远，看世界，也找自己。" to "每日寄语",
    "既见君子，云胡不喜。" to "《诗经》",
    "保持热爱，奔赴下一场山海。" to "每日寄语"
)

class MainActivity : ComponentActivity() {
    private val openTodoTabEvent = mutableIntStateOf(0)
    private val openTodoAddEvent = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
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
                SnutAssistantRoot(
                    openTodoTabTrigger = openTodoTabEvent.intValue,
                    openTodoAddTrigger = openTodoAddEvent.intValue
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(com.snut.assistant.widget.TodoWidgetProvider.EXTRA_OPEN_TODO_TAB, false)) {
            openTodoTabEvent.intValue += 1
        }
        if (intent.getBooleanExtra(com.snut.assistant.widget.TodoWidgetProvider.EXTRA_OPEN_TODO_ADD, false)) {
            openTodoAddEvent.intValue += 1
        }
    }
}

internal fun Modifier.bouncePress(onClick: () -> Unit): Modifier = composed {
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
internal fun LiquidGlassBackdrop(
    isDark: Boolean = false,
    skinId: Int = 0,
    content: @Composable () -> Unit
) {
    LiquidGlassCanvasBackground(isDark = isDark, skinId = skinId, content = content)
}

@Composable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    alpha: Float = 0.84f,
    content: @Composable () -> Unit
) {
    LiquidGlassCard(modifier = modifier, shape = shape, alpha = alpha, content = content)
}

@Composable
internal fun rememberInnerPagerBoundaryConnection(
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
fun SnutAssistantRoot(
    vm: MainViewModel = viewModel(),
    openTodoTabTrigger: Int = 0,
    openTodoAddTrigger: Int = 0
) {
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(owner, vm) {
        owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) { vm.watchWeather() }
    }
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

    val skinTokens = remember(isDark, uiState.appSkin) {
        com.snut.assistant.ui.snutDesignTokens(isDark = isDark, skinId = uiState.appSkin)
    }
    val dynamicScheme = remember(isDark, skinTokens) {
        (if (isDark) AppDarkColorScheme else AppLightColorScheme).copy(
            primary = skinTokens.accent,
            background = skinTokens.canvasBg,
            surface = skinTokens.cardBg
        )
    }

    MaterialTheme(
        colorScheme = dynamicScheme,
        shapes = androidx.compose.material3.Shapes(
            large = RoundedCornerShape(18.dp),
            extraLarge = RoundedCornerShape(24.dp)
        )
    ) {
    SnutAssistantRootContent(
        vm = vm,
        courses = courses,
        assignments = assignments,
        exams = exams,
        grades = grades,
        uiState = uiState,
        isDark = isDark,
        openTodoTabTrigger = openTodoTabTrigger,
        openTodoAddTrigger = openTodoAddTrigger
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
    isDark: Boolean,
    openTodoTabTrigger: Int = 0,
    openTodoAddTrigger: Int = 0
) {

    val academicPager = rememberPagerState(pageCount = { 2 })
    val mainPagerState = rememberPagerState(initialPage = if (openTodoTabTrigger > 0) 2 else 0, pageCount = { 6 })
    val mainTabScope = rememberCoroutineScope()
    val selectedTab by remember { androidx.compose.runtime.derivedStateOf { mainPagerState.targetPage } }
    LaunchedEffect(openTodoTabTrigger, openTodoAddTrigger) {
        if (openTodoTabTrigger > 0 || openTodoAddTrigger > 0) {
            mainPagerState.scrollToPage(2)
        }
    }
    val switchToTab: (Int) -> Unit = { idx ->
        val target = idx.coerceIn(0, 5)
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

    val tabTitles = listOf("课程表", "学习通作业", "待办 / 快递", "考试与成绩", "校园工具", "设置")
    val rootContext = LocalContext.current

    val activeNotices = if (uiState.activeNoticeList.isNotEmpty()) uiState.activeNoticeList
        else listOfNotNull(uiState.activeNoticeDialog)
    val isForceUpdatePending = uiState.availableUpdate?.forceUpdate == true
    val rootSessionStore = remember { SessionStore(rootContext) }
    var completedExams by remember { mutableStateOf(rootSessionStore.completedExamIds) }
    val upcomingExams = remember(exams, completedExams) { exams.filterNot { it.id in completedExams } }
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
            var downloadSpeedBps by remember(update.latestVersion) { mutableStateOf(0L) }
            var downloadSourceLabel by remember(update.latestVersion) { mutableStateOf("正在测速连接") }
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
                            val speedText = com.snut.assistant.network.ApkDownloader.formatSpeed(downloadSpeedBps)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "⬇️ 正在下载（$downloadSourceLabel）：$mbRead$mbTotal",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1D4ED8)
                                )
                                if (speedText.isNotEmpty()) {
                                    Text(
                                        text = "⚡ 实时网速：$speedText",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF0F766E)
                                    )
                                }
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
                                downloadSpeedBps = 0L
                                downloadSourceLabel = "正在连接最快线路"
                                updateDownloadScope.launch {
                                    val candidateUrls = listOf(
                                        update.mirrorDownloadUrl,
                                        "https://gitee.com/cyw06/snut-helper/releases/download/v${update.latestVersion}/SnutHelper-v${update.latestVersion}.apk",
                                        "https://dl.cyw.skin/v${update.latestVersion}/SnutHelper-v${update.latestVersion}.apk",
                                        update.downloadUrl
                                    )
                                    val res = com.snut.assistant.network.ApkDownloader.downloadApk(
                                        context = rootContext,
                                        urls = candidateUrls,
                                        version = update.latestVersion
                                    ) { read, total, speedBps, sourceLabel ->
                                        downloadReadBytes = read
                                        downloadTotalBytes = total
                                        downloadSpeedBps = speedBps
                                        downloadSourceLabel = sourceLabel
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
    var showHwCourseFilterDialog by remember { mutableStateOf(false) }
    var showQuickCaptchaDialog by remember { mutableStateOf(false) }
    var showGlobalFullLoginDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.snutReauthPromptTrigger) {
        if (uiState.snutReauthPromptTrigger > 0) {
            if (!uiState.snutDirectMode && uiState.snutHasSavedPassword) {
                showQuickCaptchaDialog = true
            } else {
                showGlobalFullLoginDialog = true
            }
        }
    }

    if (showQuickCaptchaDialog) {
        SnutQuickCaptchaDialog(
            onDismiss = { showQuickCaptchaDialog = false },
            onLoginSuccess = {
                showQuickCaptchaDialog = false
                vm.onCasLoginSuccess()
            },
            onSwitchFullLogin = {
                showQuickCaptchaDialog = false
                showGlobalFullLoginDialog = true
            }
        )
    }

    if (showGlobalFullLoginDialog) {
        SnutCasLoginDialog(
            initialAccount = uiState.savedSnutUsername,
            onDismiss = { showGlobalFullLoginDialog = false },
            onLoginSuccess = {
                showGlobalFullLoginDialog = false
                vm.onCasLoginSuccess()
            },
            onDirectLoginSubmit = { acc, pwd ->
                showGlobalFullLoginDialog = false
                vm.loginSnutWithPassword(acc, pwd)
            },
            onWebFallback = {
                showGlobalFullLoginDialog = false
                activeLogin = LoginTarget.SNUT
            }
        )
    }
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

    val backdropBg = remember(isDark, uiState.appSkin) {
        com.snut.assistant.ui.snutDesignTokens(isDark = isDark, skinId = uiState.appSkin).canvasBg
    }
    val navBackdrop = rememberLayerBackdrop {
        drawRect(backdropBg)
        drawContent()
    }

    LiquidGlassBackdrop(isDark = isDark, skinId = uiState.appSkin) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(navBackdrop),
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                    ) {
                        AnimatedVisibility(
                            visible = selectedTab != 0,
                            enter = expandVertically(tween(140)) + fadeIn(tween(140)),
                            exit = shrinkVertically(tween(110)) + fadeOut(tween(110))
                        ) {
                            val tokens = LocalSnutColors.current
                            TopAppBar(
                                windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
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
                                if (selectedTab == 5) {
                                    Surface(
                                        color = tokens.accentSoft,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(0.7.dp, tokens.accent.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .clip(RoundedCornerShape(999.dp)).clickable {
                                                runCatching {
                                                    rootContext.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://cyw.skin"))
                                                    )
                                                }
                                            }
                                    ) {
                                        Text(
                                            text = "🌐 官网",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.accent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                if (selectedTab == 1) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        val hiddenCnt = uiState.hiddenAssignmentCourses.size
                                        Surface(
                                            color = if (uiState.customCourseFilterActive) tokens.accent else tokens.accentSoft,
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { showHwCourseFilterDialog = true }
                                        ) {
                                            Text(
                                                text = if (uiState.customCourseFilterActive && hiddenCnt > 0) "⚙️ 已藏${hiddenCnt}门" else "⚙️ 课程筛选",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (uiState.customCourseFilterActive) Color.White else tokens.accent,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                            )
                                        }
                                        Surface(
                                            color = if (tokens.isDark) Color(0x2810B981) else Color(0xFFECFDF5),
                                            shape = RoundedCornerShape(999.dp),
                                            border = BorderStroke(0.7.dp, Color(0xFF15803D).copy(alpha = 0.45f)),
                                            modifier = Modifier
                                                .padding(end = 8.dp)
                                                .clip(RoundedCornerShape(999.dp)).clickable(enabled = !uiState.isSyncingChaoxing) { vm.syncChaoxingOnly() }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Refresh,
                                                    contentDescription = "刷新学习通",
                                                    tint = if (tokens.isDark) Color(0xFF6EE7B7) else Color(0xFF15803D),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (uiState.isSyncingChaoxing) "刷新中" else "刷新",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (tokens.isDark) Color(0xFF6EE7B7) else Color(0xFF15803D)
                                                )
                                            }
                                        }
                                    }
                                } else if (selectedTab == 3) {
                                    Surface(
                                        color = tokens.accentSoft,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(0.7.dp, tokens.accent.copy(alpha = 0.4f)),
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .clip(RoundedCornerShape(999.dp)).clickable(enabled = !uiState.isSyncingSnut) { vm.syncAcademicOnly(gradesOnly = academicPager.targetPage == 1) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Refresh,
                                                contentDescription = if (academicPager.targetPage == 1) "刷新成绩" else "刷新考试",
                                                tint = tokens.accent,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = if (uiState.isSyncingSnut) "刷新中" else if (academicPager.targetPage == 1) "刷新成绩" else "刷新考试",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = tokens.accent
                                            )
                                        }
                                    }
                                } else if (selectedTab == 5) {
                                    Row(
                                        modifier = Modifier.padding(end = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = tokens.accentSoft,
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { copyApkDownloadLink(rootContext) }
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
                                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { showTopBarExportDialog = true }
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
                                                .clip(CircleShape).clickable {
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
                            if (isRateLimitHit && selectedTab != 5) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = Color(0xFFFFF7ED),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(0.8.dp, Color(0xFFF59E0B)),
                                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                        vm.dismissStatusBanners()
                                        switchToTab(5)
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

                val filteredScheduleAssignments = remember(
                    assignments,
                    uiState.ignoredAssignmentIds,
                    uiState.customCourseFilterActive,
                    uiState.hiddenAssignmentCourses
                ) {
                    assignments.filter {
                        it.id !in uiState.ignoredAssignmentIds &&
                            (!uiState.customCourseFilterActive || it.courseName !in uiState.hiddenAssignmentCourses)
                    }
                }
                val goSettingsTab = remember(switchToTab) { { switchToTab(5) } }
                val syncSnutAction = remember(vm) { { if (!vm.uiState.value.isSyncingSnut) vm.syncScheduleOnly() } }

                var keepAllTabsWarm by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(600L)
                    keepAllTabsWarm = true
                }

                HorizontalPager(
                    state = mainPagerState,
                    beyondViewportPageCount = if (keepAllTabsWarm) 5 else 0,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxSize()
                ) { tab ->
                    when (tab) {
                        0 -> ScheduleTab(
                            navClearance = (uiState.navBarHeightDp + uiState.navBarBottomOffsetDp + 8).dp +
                                with(LocalDensity.current) {
                                    WindowInsets.navigationBars.getBottom(this).toDp()
                                },
                            onBoardTab = switchToTab,
                            courses = courses,
                            assignments = filteredScheduleAssignments,
                            exams = upcomingExams,
                            currentTeachingWeek = uiState.currentTeachingWeek,
                            isSummerSchedule = uiState.isSummerSchedule,
                            pinnedHolidayKey = uiState.pinnedHolidayKey,
                            scheduleBgImagePath = uiState.scheduleBgImagePath,
                            scheduleCardAlpha = uiState.scheduleCardAlpha,
                            weather = uiState.weather,
                            isSyncing = uiState.isSyncingSnut,
                            onSyncNow = syncSnutAction,
                            onRefreshWeather = { vm.refreshWeather(force = true) },
                            updatingWeather = uiState.updatingWeather,
                            weatherUnavailable = uiState.weatherUnavailable,
                            today = uiState.calendarDay,
                            onSetTeachingWeek = vm::setCurrentTeachingWeek,
                            onSelectPinnedHoliday = vm::updatePinnedHoliday,
                            onPickBgImage = { bgPickerLauncher.launch("image/*") },
                            onClearBgImage = vm::clearCustomScheduleBg,
                            onUpdateCardAlpha = vm::updateScheduleCardAlpha,
                            onGoLogin = goSettingsTab,
                            onSaveCourse = vm::saveCourse,
                            onDeleteCourse = vm::deleteCourse,
                            onMoveCourse = vm::moveCourse,
                            onImportSharedCourses = vm::importSharedCourses,
                            snutSessionExpired = uiState.snutSessionExpired,
                            cloudBannerText = uiState.cloudBannerText,
                            parentPagerState = mainPagerState
                        )
                        1 -> AssignmentsTab(
                            assignments = assignments,
                            courses = courses,
                            ignoredIds = uiState.ignoredAssignmentIds,
                            customCourseFilterActive = uiState.customCourseFilterActive,
                            hiddenCourses = uiState.hiddenAssignmentCourses,
                            showCourseFilterDialog = showHwCourseFilterDialog,
                            onDismissCourseFilterDialog = { showHwCourseFilterDialog = false },
                            onUpdateCustomCourseFilter = vm::updateCustomCourseFilter,
                            onToggleIgnore = vm::toggleIgnoreAssignment,
                            onGoLogin = goSettingsTab
                        )
                        2 -> TodoExpressTab(
                            openTodoAddTrigger = openTodoAddTrigger
                        )
                        3 -> AcademicTab(
                            academicPagerState = academicPager,
                            completedIds = completedExams,
                            onCompletedChange = {
                                rootSessionStore.completedExamIds = it
                                completedExams = it
                                vm.refreshExamReminders()
                            },
                            exams = exams,
                            grades = grades,
                            snutSessionExpired = uiState.snutSessionExpired,
                            onGoLogin = goSettingsTab,
                            parentPagerState = mainPagerState
                        )
                        4 -> ToolsTab(
                            studentName = uiState.studentName,
                            studentMajor = uiState.studentMajor,
                            studentEnrollDate = uiState.studentEnrollDate,
                            studentExpectedGradDate = uiState.studentExpectedGradDate,
                            snutLoggedIn = uiState.snutLoggedIn,
                            currentTeachingWeek = uiState.currentTeachingWeek,
                            exams = exams,
                            onRefreshProfile = { vm.refreshStudentProfile() },
                            onGoLogin = goSettingsTab
                        )
                        else -> SettingsTab(
                            isSettingsVisible = selectedTab == 5,
                            snutLoggedIn = uiState.snutLoggedIn,
                            snutDirectMode = uiState.snutDirectMode,
                            snutHasCasSession = uiState.snutHasCasSession,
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
                            appSkin = uiState.appSkin,
                            navBarWidthDp = uiState.navBarWidthDp,
                            navBarHeightDp = uiState.navBarHeightDp,
                            navBarBottomOffsetDp = uiState.navBarBottomOffsetDp,
                            snutMaxPerHour = uiState.snutMaxPerHour,
                            cxMaxPerHour = uiState.cxMaxPerHour,
                            usageStats = uiState.usageStats,
                            onRefreshUsageStats = { vm.refreshUsageStats() },
                            courses = courses,
                            currentTeachingWeek = uiState.currentTeachingWeek,
                            onLoginSnutPassword = vm::loginSnutWithPassword,
                            onCasLoginSuccess = { vm.onCasLoginSuccess() },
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
                            onSetAppSkin = vm::updateAppSkin,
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

            // Floating bottom overlay stack above the nav island (zero top-bar overlap & zero page compression)
            var dismissExpiredPillSession by remember(uiState.snutSessionExpired) { mutableStateOf(false) }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(20f)
                    .navigationBarsPadding()
                    .padding(
                        bottom = (uiState.navBarBottomOffsetDp + uiState.navBarHeightDp + 10).dp,
                        start = 16.dp,
                        end = 16.dp
                    )
            ) {
                AnimatedVisibility(
                    visible = activeFloatingNotice != null,
                    enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.94f),
                    exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.94f)
                ) {
                    activeFloatingNotice?.let { notice ->
                        val (bgColor, borderColor, textColor, iconEmoji) = when (notice.level.lowercase()) {
                            "error" -> if (isDark) listOf(Color(0xFF3B1519), Color(0xFFEF4444), Color(0xFFFCA5A5), "🚨")
                            else listOf(Color(0xFFFEF2F2), Color(0xFFFCA5A5), Color(0xFFB91C1C), "🚨")
                            "info" -> if (isDark) listOf(Color(0xFF172554), Color(0xFF60A5FA), Color(0xFFBFDBFE), "📢")
                            else listOf(Color(0xFFEFF6FF), Color(0xFF93C5FD), Color(0xFF1D4ED8), "📢")
                            else -> if (isDark) listOf(Color(0xFF36240D), Color(0xFFF59E0B), Color(0xFFFDE68A), "⚠️")
                            else listOf(Color(0xFFFFFBEB), Color(0xFFFCD34D), Color(0xFF92400E), "⚠️")
                        }
                        Surface(
                            color = bgColor as Color,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, borderColor as Color),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .widthIn(max = 360.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showFloatingNoticeDetail = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 11.dp, end = 7.dp, top = 5.5.dp, bottom = 5.5.dp),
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
                                    color = textColor.copy(alpha = 0.88f)
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "关闭悬浮通知",
                                    tint = textColor.copy(alpha = 0.78f),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { vm.dismissFloatingNotice(notice.id) }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = uiState.snutSessionExpired && !dismissExpiredPillSession && (selectedTab == 0 || selectedTab == 3),
                    enter = fadeIn(tween(160)) + expandVertically(tween(160)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(120))
                ) {
                    Surface(
                        color = Color(0xF5FFFBEB),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                        shadowElevation = 5.dp,
                        modifier = Modifier.widthIn(max = 360.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "⚠️ 教务登录已过期（当前为本地缓存）",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF92400E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                color = Color(0xFFD97706),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable {
                                    if (!uiState.snutDirectMode && uiState.snutHasSavedPassword) {
                                        showQuickCaptchaDialog = true
                                    } else {
                                        showGlobalFullLoginDialog = true
                                    }
                                }
                            ) {
                                Text(
                                    text = if (!uiState.snutDirectMode && uiState.snutHasSavedPassword) "输验证码续登" else "去重登",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "关闭过期提醒",
                                tint = Color(0xFF92400E).copy(alpha = 0.72f),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { dismissExpiredPillSession = true }
                            )
                        }
                    }
                }
            }

            // Split Floating Island Navigation (isolated recomposition scope so 120fps pager offset
            // NEVER recomposes MainScreen / ScheduleTab / AssignmentsTab / AcademicTab!)
            PagerLinkedBottomBar(
                pagerState = mainPagerState,
                selectedTab = selectedTab,
                onSelect = switchToTab,
                backdrop = navBackdrop,
                pillWidthDp = uiState.navBarWidthDp,
                pillHeightDp = uiState.navBarHeightDp,
                bottomOffsetDp = uiState.navBarBottomOffsetDp,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun PagerLinkedBottomBar(
    pagerState: PagerState,
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    backdrop: com.kyant.backdrop.Backdrop? = null,
    pillWidthDp: Int,
    pillHeightDp: Int,
    bottomOffsetDp: Int,
    modifier: Modifier = Modifier
) {
    val tabProgress = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 5f)
    RefractiveLiquidBottomBar(
        selectedTab = selectedTab,
        onSelect = onSelect,
        backdrop = backdrop,
        tabProgress = tabProgress,
        pillWidthDp = pillWidthDp,
        pillHeightDp = pillHeightDp,
        bottomOffsetDp = bottomOffsetDp,
        modifier = modifier
    )
}

@Composable
internal fun DailyQuoteStrip() {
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


@Composable
internal fun SnutSessionExpiredBanner(onGoLogin: () -> Unit) {
    Surface(
        color = Color(0xFFFFFBEB),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp)).clickable(onClick = onGoLogin)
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
internal fun NativeLoginDialog(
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
internal fun SummaryMiniCard(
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
internal fun EmptyStateCard(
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


@Composable
internal fun RemoteNoticeDialog(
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


internal fun shortenCourseName(raw: String): String {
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

