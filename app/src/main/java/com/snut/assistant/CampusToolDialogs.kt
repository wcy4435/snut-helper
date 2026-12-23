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
internal fun FreeRoomDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { SessionStore(ctx) }
    val snut = LocalSnutColors.current
    val isSummer = remember { store.isSummerSchedule }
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

    var selectedCampusId by remember { mutableStateOf(store.lastFreeRoomCampusId) }
    var selectedBuildingId by remember { mutableStateOf(store.lastFreeRoomBuildingId) }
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
        store.lastFreeRoomCampusId = selectedCampusId
        store.lastFreeRoomBuildingId = selectedBuildingId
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
                ),
                probeContinuous = true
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                color = snut.cardBg,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                shadowElevation = 16.dp,
                border = if (snut.isDark) BorderStroke(0.6.dp, snut.cardBorder) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.91f)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Bottom-sheet drag indicator pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(snut.divider)
                    )
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "🏫 自习空教室 · 连坐时长优先",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = snut.textPrimary
                            )
                            Text(
                                text = "已自动锁定此刻与常去楼栋 · 按可连坐时长排序",
                                fontSize = 11.sp,
                                color = snut.textSecondary
                            )
                        }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            color = if (showAdvanced) Color(0xFFDBEAFE) else Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showAdvanced = !showAdvanced }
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
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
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
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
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
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { selectedBuildingId = b.id }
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
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { selectedRoomTypeId = tid }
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
                        modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable { timeMode = "0" }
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
                        modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable { timeMode = "1" }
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
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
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
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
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
                                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { cycleType = ct }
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
                                    val endSlotText = if (room.continuousEndSection in 1..12) {
                                        SnutScheduleClock.slot(room.continuousEndSection, isSummer).endText
                                    } else ""
                                    val isLongStudy = room.continuousBlocks >= 2
                                    Surface(
                                        color = snut.cardBg,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            0.7.dp,
                                            if (isLongStudy) Color(0xFF10B981).copy(alpha = 0.45f) else snut.cardBorder
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = room.name,
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = snut.textPrimary
                                                    )
                                                    if (endSlotText.isNotBlank()) {
                                                        Surface(
                                                            color = if (isLongStudy) Color(0xFF10B981).copy(alpha = 0.14f)
                                                            else Color(0xFFF59E0B).copy(alpha = 0.14f),
                                                            shape = RoundedCornerShape(6.dp)
                                                        ) {
                                                            Text(
                                                                text = if (isLongStudy) {
                                                                    "连空至 $endSlotText · ${room.continuousBlocks}大节"
                                                                } else {
                                                                    "本节空至 $endSlotText"
                                                                },
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isLongStudy) Color(0xFF059669) else Color(0xFFD97706),
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = "${room.campus} · ${room.building}",
                                                    fontSize = 11.sp,
                                                    color = snut.textSecondary
                                                )
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (room.type.isNotBlank()) {
                                                    Surface(
                                                        color = snut.surfaceMuted,
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = room.type,
                                                            fontSize = 10.sp,
                                                            color = snut.textSecondary,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (room.seats.isNotBlank()) {
                                                    Surface(
                                                        color = snut.accentSoft,
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "${room.seats}座",
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = snut.accent,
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
}

@Composable
internal fun ElectricMeterDialog(onDismiss: () -> Unit) {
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
                                                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = !isLoading) {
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

