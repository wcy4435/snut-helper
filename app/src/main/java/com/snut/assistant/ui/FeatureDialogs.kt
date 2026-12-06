package com.snut.assistant.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.GradeEntity
import com.snut.assistant.data.OemFamily
import com.snut.assistant.data.PermissionGuideHelper
import com.snut.assistant.data.PinWidgetResult
import com.snut.assistant.data.ScheduleImageExporter
import com.snut.assistant.data.WidgetPinHelper
import com.snut.assistant.data.WidgetSizeOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * One-tap Home Screen Widget pinning dialog (2x2 & 4x2) with full OEM compatibility guidance.
 */
private enum class PinStatus { IDLE, WAITING, SUCCESS, INTERCEPTED, CANCELLED, UNSUPPORTED }

@Composable
fun WidgetPinDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val brandLabel = remember { WidgetPinHelper.detectBrandLabel() }
    val oemFamily = remember { WidgetPinHelper.detectFamily() }
    val isManualFirstOem = oemFamily == OemFamily.OPPO || oemFamily == OemFamily.VIVO
    val needsShortcutPerm = remember { WidgetPinHelper.needsShortcutPermission() }
    val goHomeForManualAdd: () -> Unit = {
        val toastTip = if (oemFamily == OemFamily.OPPO) {
            "👉 桌面双指捏合 → 点「卡片」→ 滑到最底部「插件」→ 拖出「陕理工助手」"
        } else {
            "👉 桌面双指捏合 → 点「组件」→ 滑到最底部「传统小组件」→ 拖出「陕理工助手」"
        }
        Toast.makeText(context.applicationContext, toastTip, Toast.LENGTH_LONG).show()
        WidgetPinHelper.goToHomeScreen(context)
    }
    var lastResult by remember { mutableStateOf<PinWidgetResult?>(null) }
    var pinStatus by remember { mutableStateOf(PinStatus.IDLE) }
    var pinAttempt by remember { mutableStateOf(0) }
    var baselineCount by remember { mutableStateOf(0) }
    var sawPause by remember { mutableStateOf(false) }

    // A real launcher confirm dialog pauses our Activity; OEM silent interception does not.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && pinStatus == PinStatus.WAITING) sawPause = true
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val scrollState = rememberScrollState()
    androidx.compose.runtime.LaunchedEffect(pinAttempt) {
        if (pinAttempt == 0) return@LaunchedEffect
        scrollState.animateScrollTo(0)
        // Phase 1: 1.5s — either widget appears directly, or launcher dialog pauses us, or nothing (intercepted)
        var waited = 0L
        while (waited < 1500L) {
            kotlinx.coroutines.delay(250L)
            waited += 250L
            if (WidgetPinHelper.widgetCount(context) > baselineCount) {
                pinStatus = PinStatus.SUCCESS
                return@LaunchedEffect
            }
        }
        if (!sawPause) {
            pinStatus = PinStatus.INTERCEPTED
            return@LaunchedEffect
        }
        // Phase 2: dialog was shown — wait until user returns, then confirm result
        var resumeWait = 0L
        while (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && resumeWait < 120_000L) {
            kotlinx.coroutines.delay(300L)
            resumeWait += 300L
        }
        repeat(8) {
            if (WidgetPinHelper.widgetCount(context) > baselineCount) {
                pinStatus = PinStatus.SUCCESS
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(250L)
        }
        pinStatus = PinStatus.CANCELLED
    }

    val startPin: (WidgetSizeOption) -> Unit = { size ->
        baselineCount = WidgetPinHelper.widgetCount(context)
        sawPause = false
        val res = WidgetPinHelper.requestPin(context, size)
        lastResult = res
        if (res.requested) {
            pinStatus = PinStatus.WAITING
            pinAttempt++
        } else {
            pinStatus = PinStatus.UNSUPPORTED
        }
    }

    val scope = rememberCoroutineScope()
    var viewportHeightPx by remember { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 430.dp)
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isManualFirstOem) "🧩 添加桌面小部件" else "📌 一键添加桌面小部件",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.5.sp
                        )
                        Text(
                            "共 4 款样式可选 · 机型：$brandLabel",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(0.8.dp, Color(0xFFBFDBFE))
                    ) {
                        Text(
                            text = if (scrollState.canScrollForward) "共4款 · 可下滑 ↓" else "共4款 · 已到底 ✓",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D4ED8),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp)
                        .onSizeChanged { viewportHeightPx = it.height }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 10.dp)
                            .verticalScroll(scrollState)
                            .padding(bottom = if (scrollState.canScrollForward) 36.dp else 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Real result feedback pinned at VERY TOP so users always see interception & manual steps immediately
                        if (pinStatus != PinStatus.IDLE) {
                            val (bg, fg, headline) = when (pinStatus) {
                                PinStatus.WAITING -> Triple(Color(0xFFEFF6FF), Color(0xFF1D4ED8), "⏳ 已向桌面发送请求，正在检测系统是否弹窗...")
                                PinStatus.SUCCESS -> Triple(Color(0xFFECFDF5), Color(0xFF047857), "✅ 已成功添加到桌面")
                                PinStatus.INTERCEPTED -> Triple(Color(0xFFFEF2F2), Color(0xFFB91C1C), "⚠️ 系统桌面拦截了一键添加（未弹出确认框）")
                                PinStatus.CANCELLED -> Triple(Color(0xFFFFFBEB), Color(0xFFB45309), "未检测到新的小部件（可能点了取消）")
                                else -> Triple(Color(0xFFFEF2F2), Color(0xFFB91C1C), "⚠️ 当前桌面不支持一键添加，请手动添加")
                            }
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(text = headline, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = fg)
                                    if (pinStatus == PinStatus.INTERCEPTED) {
                                        Text(
                                            text = WidgetPinHelper.interceptReason(),
                                            fontSize = 11.5.sp,
                                            color = Color(0xFF7F1D1D)
                                        )
                                        if (needsShortcutPerm) {
                                            Button(
                                                onClick = { WidgetPinHelper.openShortcutPermissionSettings(context) },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("① 打开应用详情 → 权限 → 创建桌面快捷方式", fontSize = 11.5.sp)
                                            }
                                        }
                                    }
                                    if (pinStatus != PinStatus.WAITING && pinStatus != PinStatus.SUCCESS) {
                                        Text(
                                            text = "手动添加（实测必成）：" + (lastResult?.manualGuide ?: WidgetPinHelper.manualAddGuide()),
                                            fontSize = 11.5.sp,
                                            color = Color(0xFF334155)
                                        )
                                        OutlinedButton(
                                            onClick = { WidgetPinHelper.goToHomeScreen(context) },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("回到桌面手动添加", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }

                        if (isManualFirstOem && pinStatus == PinStatus.IDLE) {
                            Surface(
                                color = Color(0xFFFFFBEB),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.9.dp, Color(0xFFF59E0B).copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "📱 检测到 $brandLabel（推荐直接手动添加）",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFB45309)
                                    )
                                    Text(
                                        text = "该系统桌面会对未上架官方应用商店的 App 静默拦截一键添加（并非软件故障）。直接按以下 3 步从桌面底部「插件 / 传统小组件」拖出即可 100% 成功：",
                                        fontSize = 11.sp,
                                        lineHeight = 15.5.sp,
                                        color = Color(0xFF78350F)
                                    )
                                    Text(
                                        text = WidgetPinHelper.manualAddGuide(),
                                        fontSize = 11.sp,
                                        lineHeight = 15.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF334155)
                                    )
                                }
                            }
                        }

                        // 1/4: 2x2 Compact Combo Widget Card
                        WidgetOptionShowcaseCard(
                            indexLabel = "1/4",
                            sizeBadge = "2×2",
                            title = "四宫格综合（2课 + 2作业）",
                            desc = "上排 2 节待上课，下排 2 项急交作业，带 📚 / 📝 标识区分，点 ↻ 刷新学习通。",
                            buttonLabel = "一键添加 2×2 综合",
                            cardBg = Color(0xFFF1F5F9),
                            accentColor = Color(0xFF0F172A),
                            manualFirst = isManualFirstOem,
                            onManualClick = goHomeForManualAdd,
                            onPinClick = { startPin(WidgetSizeOption.COMPACT_2X2) },
                            previewContent = { WidgetPreview2x2Combo() }
                        )

                        // 2/4: 4x2 Large Dual-Column Widget Card
                        WidgetOptionShowcaseCard(
                            indexLabel = "2/4",
                            sizeBadge = "4×2",
                            title = "大号双列（左课表 · 右作业）",
                            desc = "左列今日待上课，右列待交作业与红橙绿倒计时，大屏一眼看全。",
                            buttonLabel = "一键添加 4×2 双列",
                            cardBg = Color(0xFFEFF6FF),
                            accentColor = Color(0xFF1D4ED8),
                            widePreview = true,
                            manualFirst = isManualFirstOem,
                            onManualClick = goHomeForManualAdd,
                            onPinClick = { startPin(WidgetSizeOption.LARGE_4X2) },
                            previewContent = { WidgetPreview4x2Large() }
                        )

                        // 3/4: 2x2 Homework-Only Widget Card
                        WidgetOptionShowcaseCard(
                            indexLabel = "3/4",
                            sizeBadge = "2×2",
                            title = "单作业多条提醒",
                            desc = "一次展示 4 项最急待交作业，自动精简课程名并突出作业标题与截止日期。",
                            buttonLabel = "一键添加 2×2 作业",
                            cardBg = Color(0xFFFFF7ED),
                            accentColor = Color(0xFFC2410C),
                            manualFirst = isManualFirstOem,
                            onManualClick = goHomeForManualAdd,
                            onPinClick = { startPin(WidgetSizeOption.HOMEWORK_2X2) },
                            previewContent = { WidgetPreview2x2Homework() }
                        )

                        // 4/4: 2x2 Course-Only Widget Card
                        WidgetOptionShowcaseCard(
                            indexLabel = "4/4",
                            sizeBadge = "2×2",
                            title = "单今日纯课表",
                            desc = "专注展示今日剩余课程的上课时间、教室与节次，不混杂其他信息。",
                            buttonLabel = "一键添加 2×2 课表",
                            cardBg = Color(0xFFF0FDF4),
                            accentColor = Color(0xFF15803D),
                            manualFirst = isManualFirstOem,
                            onManualClick = goHomeForManualAdd,
                            onPinClick = { startPin(WidgetSizeOption.COURSE_ONLY_2X2) },
                            previewContent = { WidgetPreview2x2CourseOnly() }
                        )

                        // OEM "桌面快捷方式" permission quick jump (Xiaomi / ColorOS / vivo / Meizu)
                        if (needsShortcutPerm) {
                            var permState by remember { mutableStateOf(WidgetPinHelper.checkShortcutPermission(context)) }
                            DisposableEffect(lifecycleOwner) {
                                val obs = LifecycleEventObserver { _, ev ->
                                    if (ev == Lifecycle.Event.ON_RESUME) {
                                        permState = WidgetPinHelper.checkShortcutPermission(context)
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(obs)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
                            }
                            Surface(
                                color = if (permState == true) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        when (permState) {
                                            true -> "✅ 已开启「桌面快捷方式」权限（$brandLabel）"
                                            false -> "⚠️ 未开启「桌面快捷方式」权限（$brandLabel）"
                                            null -> "💡 $brandLabel 特别提示"
                                        },
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (permState == true) Color(0xFF047857) else Color(0xFFB45309)
                                    )
                                    Text(
                                        WidgetPinHelper.interceptReason(),
                                        fontSize = 11.5.sp,
                                        color = if (permState == true) Color(0xFF065F46) else Color(0xFF92400E)
                                    )
                                    OutlinedButton(
                                        onClick = { WidgetPinHelper.openShortcutPermissionSettings(context) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            if (permState == true) "查看「桌面快捷方式」权限" else "去开启「桌面快捷方式」权限（应用详情 → 权限）",
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Visible custom vertical scrollbar track & proportional thumb on the right edge
                    if (scrollState.maxValue > 0 && viewportHeightPx > 0) {
                        val totalContentPx = viewportHeightPx + scrollState.maxValue
                        val thumbHeightPx = (viewportHeightPx * (viewportHeightPx.toFloat() / totalContentPx))
                            .roundToInt()
                            .coerceIn(48, viewportHeightPx)
                        val thumbOffsetPx = ((viewportHeightPx - thumbHeightPx) * (scrollState.value.toFloat() / scrollState.maxValue))
                            .roundToInt()
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .fillMaxHeight()
                                .width(4.dp)
                                .background(Color(0xFFE2E8F0), RoundedCornerShape(999.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(0, thumbOffsetPx) }
                                    .width(4.dp)
                                    .height(with(androidx.compose.ui.platform.LocalDensity.current) { thumbHeightPx.toDp() })
                                    .background(Color(0xFF3B82F6), RoundedCornerShape(999.dp))
                            )
                        }
                    }

                    // Floating clickable bottom prompt whenever more widgets/guides sit below the fold
                    if (scrollState.canScrollForward) {
                        Surface(
                            color = Color(0xFF1D4ED8),
                            shape = RoundedCornerShape(999.dp),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 4.dp)
                                .clickable {
                                    scope.launch {
                                        scrollState.animateScrollTo((scrollState.value + 420).coerceAtMost(scrollState.maxValue))
                                    }
                                }
                        ) {
                            Text(
                                text = "↓ 下滑还有第 3、4 款样式及添加引导",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("完成") }
                }
            }
        }
    }
}

@Composable
private fun WidgetOptionShowcaseCard(
    indexLabel: String,
    sizeBadge: String,
    title: String,
    desc: String,
    buttonLabel: String,
    cardBg: Color,
    accentColor: Color,
    widePreview: Boolean = false,
    manualFirst: Boolean = false,
    onManualClick: (() -> Unit)? = null,
    onPinClick: () -> Unit,
    previewContent: @Composable () -> Unit
) {
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.8.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = accentColor.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "$indexLabel · $sizeBadge",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (widePreview) {
                previewContent()
                Text(
                    text = desc,
                    fontSize = 11.5.sp,
                    color = Color(0xFF334155),
                    lineHeight = 15.5.sp
                )
                if (manualFirst && onManualClick != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onManualClick,
                            modifier = Modifier.weight(1.35f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("🏠 回桌面手动添加", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onPinClick,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("尝试一键", fontSize = 11.5.sp)
                        }
                    }
                } else {
                    Button(
                        onClick = onPinClick,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(buttonLabel, fontSize = 12.5.sp)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    previewContent()
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = desc,
                            fontSize = 11.sp,
                            color = Color(0xFF334155),
                            lineHeight = 15.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (manualFirst && onManualClick != null) {
                            Button(
                                onClick = onManualClick,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(9.dp)
                            ) {
                                Text("🏠 回桌面手动添加", fontSize = 11.5.sp, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onPinClick,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(9.dp)
                            ) {
                                Text("尝试一键（常拦截）", fontSize = 10.5.sp, maxLines = 1)
                            }
                        } else {
                            Button(
                                onClick = onPinClick,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(9.dp)
                            ) {
                                Text(buttonLabel, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewFrame(
    modifier: Modifier,
    headerLeft: String,
    headerBadge: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = headerLeft,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    maxLines = 1
                )
                Surface(color = Color(0xFFEFF6FF), shape = RoundedCornerShape(4.dp)) {
                    Text(
                        text = headerBadge,
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2563EB),
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp),
                        maxLines = 1
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun MiniPreviewTile(
    bg: Color,
    fg: Color,
    line1: String,
    line2: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(5.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp)) {
            Text(
                text = line1,
                fontSize = 6.3.sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = line2,
                fontSize = 6.sp,
                color = fg.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WidgetPreview2x2Combo() {
    WidgetPreviewFrame(
        modifier = Modifier.size(width = 104.dp, height = 94.dp),
        headerLeft = "周一·13周",
        headerBadge = "剩2课·急1"
    ) {
        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            MiniPreviewTile(Color(0xFFE6F4FE), Color(0xFF1D4ED8), "📚 高等数学", "08:00 5-201", Modifier.weight(1f).fillMaxHeight())
            MiniPreviewTile(Color(0xFFE5F6F3), Color(0xFF0F766E), "📚 大学英语", "10:10 3-105", Modifier.weight(1f).fillMaxHeight())
        }
        HorizontalDivider(thickness = 0.6.dp, color = Color(0xFFE2E8F0))
        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            MiniPreviewTile(Color(0xFFFEF3E2), Color(0xFFB45309), "📝 🔴22时", "第5章作业", Modifier.weight(1f).fillMaxHeight())
            MiniPreviewTile(Color(0xFFF3EEFD), Color(0xFF6D28D9), "📝 🟠1天", "章节测验", Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun WidgetPreview4x2Large() {
    WidgetPreviewFrame(
        modifier = Modifier.fillMaxWidth().height(84.dp),
        headerLeft = "周一 · 第13周 · 冬季",
        headerBadge = "剩2课 · 24h急1"
    ) {
        Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("📚 今日课程（剩2节）", fontSize = 6.8.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                MiniPreviewTile(Color(0xFFE6F4FE), Color(0xFF1D4ED8), "08:00 高等数学", "📍5-201 (1-2节)", Modifier.fillMaxWidth().weight(1f))
                MiniPreviewTile(Color(0xFFE5F6F3), Color(0xFF0F766E), "10:10 大学英语", "📍3-105 (3-4节)", Modifier.fillMaxWidth().weight(1f))
            }
            Box(modifier = Modifier.width(0.8.dp).fillMaxHeight().background(Color(0xFFE2E8F0)))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("📝 待交作业（24h急1）", fontSize = 6.8.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC2410C))
                MiniPreviewTile(Color(0xFFFEF3E2), Color(0xFFB45309), "🔴22时 · 概率论 · 12-06", "第五章 作业", Modifier.fillMaxWidth().weight(1f))
                MiniPreviewTile(Color(0xFFE8F8EE), Color(0xFF15803D), "🟠1天 · 大学美育 · 12-07", "章节思考题", Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun WidgetPreview2x2Homework() {
    WidgetPreviewFrame(
        modifier = Modifier.size(width = 104.dp, height = 98.dp),
        headerLeft = "📝 作业",
        headerBadge = "急2/共6"
    ) {
        Column(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MiniPreviewTile(Color(0xFFFEF3E2), Color(0xFFB45309), "🔴22时 · 概率论", "第五章 作业", Modifier.fillMaxWidth().weight(1f))
            MiniPreviewTile(Color(0xFFE6F4FE), Color(0xFF1D4ED8), "🔴23时 · 数学分析", "习题课作业4", Modifier.fillMaxWidth().weight(1f))
            MiniPreviewTile(Color(0xFFE8F8EE), Color(0xFF15803D), "🟠1天 · 大学美育", "美育实践报告", Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun WidgetPreview2x2CourseOnly() {
    WidgetPreviewFrame(
        modifier = Modifier.size(width = 104.dp, height = 98.dp),
        headerLeft = "📚 今日课表",
        headerBadge = "剩3节"
    ) {
        Column(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MiniPreviewTile(Color(0xFFE6F4FE), Color(0xFF1D4ED8), "08:00 高等数学", "📍5-201 (1-2节)", Modifier.fillMaxWidth().weight(1f))
            MiniPreviewTile(Color(0xFFE5F6F3), Color(0xFF0F766E), "10:10 大学英语", "📍3-105 (3-4节)", Modifier.fillMaxWidth().weight(1f))
            MiniPreviewTile(Color(0xFFF3EEFD), Color(0xFF6D28D9), "14:00 概率论", "📍2-304 (5-6节)", Modifier.fillMaxWidth().weight(1f))
        }
    }
}

/**
 * Real-time permission checker & one-tap OEM guide dialog.
 */
/**
 * Compact single-screen permission & disclaimer onboarding / guide dialog.
 * When isOnboarding = true:
 *  - Shows concise open-source disclaimer + system extra-permission explanation + all 5 permissions in one glance.
 *  - Blocks accidental dismissal; if core permissions aren't enabled yet, 1st tap warns & blocks entry, 2nd tap allows bypass.
 */
@Composable
fun PermissionGuideDialog(
    isOnboarding: Boolean = false,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var snapshot by remember { mutableStateOf(PermissionGuideHelper.inspect(context)) }
    var showAllBrands by remember { mutableStateOf(false) }
    var skipAttemptCount by remember { mutableStateOf(0) }
    var floatingVisited by remember { mutableStateOf(false) }
    var autoStartVisited by remember { mutableStateOf(false) }

    var showFinalSkipConfirmDialog by remember { mutableStateOf(false) }

    val coreAllGranted = snapshot.notificationsEnabled &&
        snapshot.batteryOptimizationIgnored &&
        snapshot.exactAlarmAllowed &&
        (snapshot.desktopShortcutGranted != false)

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        snapshot = PermissionGuideHelper.inspect(context)
        if (!granted && !snapshot.notificationsEnabled) {
            PermissionGuideHelper.openNotificationSettings(context)
        }
    }

    // Poll every 500ms while dialog is open so translucent system dialogs (battery optimization) update instantly
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(500)
            snapshot = PermissionGuideHelper.inspect(context)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = PermissionGuideHelper.inspect(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AlertDialog(
        onDismissRequest = { if (!isOnboarding) onDismiss() },
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = !isOnboarding,
            dismissOnClickOutside = !isOnboarding
        ),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOnboarding) "🛡️ 首次使用 · 权限与免责必读" else "🛡️ 权限与防杀后台引导",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp
                    )
                    Text(
                        text = "已识别：${snapshot.brandLabel}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = { snapshot = PermissionGuideHelper.inspect(context) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("刷新", fontSize = 11.5.sp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Ultra-compact disclaimer + extra-permission explanation
                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "⚠️ 免责与隐私：本软件为个人开源学习作品（非陕理工/学习通官方），仅供学习使用、请勿高频刷接口；账号密码与课表仅加密存本机。系统设置里出现的「短信/定位/通讯录」是手机系统对所有软件统一展示的默认安全项，本软件绝未申请、绝不读取。",
                        fontSize = 10.sp,
                        lineHeight = 13.5.sp,
                        color = Color(0xFF1E3A8A),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                    )
                }

                CompactPermissionRow(
                    title = "1. 系统通知",
                    subtitle = "弹出上课与作业提醒",
                    granted = snapshot.notificationsEnabled,
                    btnText = if (snapshot.notificationsEnabled) "已开" else "授权",
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !snapshot.notificationsEnabled) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            PermissionGuideHelper.openNotificationSettings(context)
                        }
                    }
                )
                val floatingOk = snapshot.floatingNotificationEnabled && floatingVisited
                CompactPermissionRow(
                    title = PermissionGuideHelper.floatingNotificationTitle(),
                    subtitle = if (floatingOk) "已前往渠道页确认" else PermissionGuideHelper.floatingNotificationGuide(),
                    granted = floatingOk,
                    btnText = if (floatingOk) "再查" else "开启",
                    onClick = {
                        floatingVisited = true
                        PermissionGuideHelper.openFloatingNotificationSettings(context)
                    }
                )
                CompactPermissionRow(
                    title = "3. 忽略电池优化",
                    subtitle = "防熄屏杀后台与漏提醒",
                    granted = snapshot.batteryOptimizationIgnored,
                    btnText = if (snapshot.batteryOptimizationIgnored) "已开" else "允许",
                    onClick = { PermissionGuideHelper.openBatteryOptimizationSettings(context) }
                )
                CompactPermissionRow(
                    title = "4. 精确闹钟",
                    subtitle = "课前准点触发不延迟",
                    granted = snapshot.exactAlarmAllowed,
                    btnText = if (snapshot.exactAlarmAllowed) "已开" else "开启",
                    onClick = { PermissionGuideHelper.openExactAlarmSettings(context) }
                )
                val shortcutState = snapshot.desktopShortcutGranted
                CompactPermissionRow(
                    title = "5. 桌面快捷方式权限",
                    subtitle = when (shortcutState) {
                        true -> "已允许（可一键添加桌面小部件）"
                        false -> "点右侧直达权限页 → 设为「始终允许」"
                        null -> "点右侧前往应用权限 → 允许「桌面快捷方式」"
                    },
                    granted = shortcutState == true,
                    btnText = when (shortcutState) {
                        true -> "已开"
                        false -> "去开启"
                        null -> "权限页"
                    },
                    neutralStyle = shortcutState == null,
                    onClick = { PermissionGuideHelper.openShortcutPermissionSettings(context) }
                )
                CompactPermissionRow(
                    title = "6. 后台自启动权限",
                    subtitle = if (autoStartVisited) "已前往自启动管理页确认（防杀后台必开）" else "点右侧直达系统自启动页并开启",
                    granted = autoStartVisited,
                    btnText = if (autoStartVisited) "再查" else "自启动",
                    neutralStyle = !autoStartVisited,
                    onClick = {
                        autoStartVisited = true
                        PermissionGuideHelper.openAutoStartSettings(context)
                    }
                )

                Text(
                    text = if (showAllBrands) "▲ 收起各品牌后台设置说明" else "▼ 查看小米/华为/荣耀/OPPO/vivo/三星适配说明",
                    fontSize = 10.5.sp,
                    color = Color(0xFF2563EB),
                    modifier = Modifier
                        .clickable { showAllBrands = !showAllBrands }
                        .padding(top = 1.dp)
                )
                if (showAllBrands) {
                    Text(
                        text = "• 小米/红米：自启动 + 省电「无限制」+ 桌面快捷方式\n" +
                            "• 华为/荣耀：启动管理 → 关自动管理 → 全开三项\n" +
                            "• OPPO/一加/vivo：允许完全后台行为 / 后台高耗电 + 自启动",
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = Color(0xFF64748B)
                    )
                }

                if (isOnboarding && skipAttemptCount >= 1 && !coreAllGranted) {
                    Surface(
                        color = Color(0xFFFEF2F2),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚠️ 警告：你还有必要权限未开启（通知/电池优化/精确闹钟/桌面快捷方式），直接进入会导致收不到提醒或无法添加小部件！请先点上方按钮开启；若确定跳过，请再次点击下方按钮。",
                            fontSize = 10.5.sp,
                            lineHeight = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDC2626),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                colors = if (isOnboarding && skipAttemptCount >= 1 && !coreAllGranted) {
                    ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                } else {
                    ButtonDefaults.buttonColors()
                },
                onClick = {
                    snapshot = PermissionGuideHelper.inspect(context)
                    val okNow = snapshot.notificationsEnabled &&
                        snapshot.batteryOptimizationIgnored &&
                        snapshot.exactAlarmAllowed &&
                        (snapshot.desktopShortcutGranted != false)
                    if (!isOnboarding || okNow) {
                        onDismiss()
                    } else if (skipAttemptCount == 0) {
                        skipAttemptCount = 1
                        Toast.makeText(context, "请先开启必要权限，以免漏掉上课与作业提醒", Toast.LENGTH_SHORT).show()
                    } else {
                        showFinalSkipConfirmDialog = true
                    }
                }
            ) {
                Text(
                    text = when {
                        !isOnboarding -> "完成"
                        coreAllGranted -> "进入软件"
                        skipAttemptCount >= 1 -> "仍然跳过并进入"
                        else -> "完成并进入"
                    },
                    fontSize = 12.5.sp
                )
            }
        }
    )

    if (showFinalSkipConfirmDialog) {
        val missingNames = buildList {
            if (!snapshot.notificationsEnabled) add("通知提醒")
            if (!snapshot.batteryOptimizationIgnored) add("忽略电池优化（后台无限制）")
            if (!snapshot.exactAlarmAllowed) add("精准闹钟与提醒")
            if (snapshot.desktopShortcutGranted == false) add("桌面快捷方式")
        }
        AlertDialog(
            onDismissRequest = { showFinalSkipConfirmDialog = false },
            title = {
                Text(
                    text = "⚠️ 确认跳过未开启的权限？",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "检测到以下必要权限仍未开启：",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        color = Color(0xFFFEF2F2),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.8.dp, Color(0xFFFCA5A5)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = missingNames.joinToString("\n") { "• $it" }.ifBlank { "• 部分后台保活权限" },
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = "跳过后可能导致：课前提醒收不到、作业 DDL 通知延迟、锁屏后桌面小部件停止刷新。你也可以稍后在「设置 → 权限与防杀后台引导」中补开。",
                        fontSize = 11.5.sp,
                        lineHeight = 16.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showFinalSkipConfirmDialog = false
                        onDismiss()
                    }
                ) {
                    Text(
                        text = "已知晓风险，坚持进入",
                        fontSize = 12.sp,
                        color = Color(0xFFDC2626)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showFinalSkipConfirmDialog = false }
                ) {
                    Text("返回去开启权限", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun CompactPermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    btnText: String,
    neutralStyle: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        neutralStyle -> Color(0xFFF8FAFC)
        granted -> Color(0xFFF0FDF4)
        else -> Color(0xFFFFFBEB)
    }
    val titleColor = when {
        neutralStyle -> Color(0xFF0F172A)
        granted -> Color(0xFF15803D)
        else -> Color(0xFFB45309)
    }
    val prefix = when {
        neutralStyle -> "⚙️ "
        granted -> "✅ "
        else -> "⚠️ "
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = prefix + title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = titleColor,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = Color(0xFF64748B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                color = if (granted || neutralStyle) Color(0xFFE2E8F0) else Color(0xFF2563EB),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable(onClick = onClick)
            ) {
                Text(
                    text = btnText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (granted || neutralStyle) Color(0xFF334155) else Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/**
 * Schedule appearance & HD poster exporter dialog:
 * - Pick / clear custom background photo
 * - Adjust card opacity slider
 * - One-tap export HD week timetable PNG to system gallery
 */
@Composable
fun ScheduleAppearanceDialog(
    bgImagePath: String,
    cardAlpha: Float,
    courses: List<CourseEntity>,
    displayWeek: Int,
    currentTeachingWeek: Int,
    isSummerSchedule: Boolean,
    showWeekend: Boolean,
    onPickBackgroundImage: () -> Unit,
    onClearBackgroundImage: () -> Unit,
    onCardAlphaChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sliderVal by remember(cardAlpha) { mutableFloatStateOf(cardAlpha) }
    var exporting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🎨 课表外观与长图导出", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Custom Wallpaper Section
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🖼️ 自定义课表背景图", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            if (bgImagePath.isNotBlank()) "当前已设置自定义壁纸，可随时更换或恢复素雅默认背景。"
                            else "从手机相册选一张壁纸作为课表底图，搭配半透明课程卡片更好看。",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onPickBackgroundImage,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(if (bgImagePath.isNotBlank()) "更换壁纸" else "从相册选图", fontSize = 12.5.sp)
                            }
                            if (bgImagePath.isNotBlank()) {
                                OutlinedButton(
                                    onClick = onClearBackgroundImage,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("恢复默认", fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                }

                // Card Alpha Slider
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("🫧 课程卡片不透明度", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${(sliderVal * 100).roundToInt()}%", fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                        }
                        Slider(
                            value = sliderVal,
                            onValueChange = {
                                sliderVal = it
                                onCardAlphaChange(it)
                            },
                            valueRange = 0.40f..1.0f
                        )
                        Text(
                            "设了背景图后可调低至 65%~80%，让底图透出来更通透。",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Export HD Poster to Gallery
                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("📸 一键生成高清课表长图", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF1D4ED8))
                        Text(
                            "将当前第 $displayWeek 周课表渲染为 1440px 超清 PNG 长图并保存到系统相册，方便设锁屏或发给室友。",
                            fontSize = 12.sp,
                            color = Color(0xFF334155)
                        )
                        Button(
                            enabled = !exporting,
                            onClick = {
                                exporting = true
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        ScheduleImageExporter.exportWeekScheduleToGallery(
                                            context = context,
                                            courses = courses,
                                            displayWeek = displayWeek,
                                            currentTeachingWeek = currentTeachingWeek,
                                            isSummerSchedule = isSummerSchedule,
                                            showWeekend = showWeekend,
                                            bgImagePath = bgImagePath,
                                            cardAlpha = sliderVal
                                        )
                                    }
                                    exporting = false
                                    res.onSuccess { msg ->
                                        Toast.makeText(context, "✅ $msg", Toast.LENGTH_LONG).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, "保存失败：${err.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (exporting) "正在渲染超清长图..." else "保存第 $displayWeek 周课表长图到相册")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

private data class SimCourseItem(
    val id: String,
    val name: String,
    val credit: Double,
    val gpa: Double,
    val scoreText: String,
    val isSimulated: Boolean = false
)

/**
 * Interactive GPA Simulator: toggle existing courses (e.g. exclude electives) + add hypothetical
 * upcoming scores to preview weighted GPA changes in real time.
 */
@Composable
fun GpaSimulatorDialog(
    grades: List<GradeEntity>,
    onDismiss: () -> Unit
) {
    val baseItems = remember(grades) {
        grades.mapNotNull { g ->
            val c = g.credit.toDoubleOrNull() ?: return@mapNotNull null
            val gp = g.gpa.toDoubleOrNull() ?: return@mapNotNull null
            if (c <= 0.0) return@mapNotNull null
            SimCourseItem(
                id = "real_${g.id}",
                name = g.courseName,
                credit = c,
                gpa = gp,
                scoreText = g.score
            )
        }
    }
    val excludedIds = remember { mutableStateListOf<String>() }
    val simItems = remember { mutableStateListOf<SimCourseItem>() }

    var newName by remember { mutableStateOf("") }
    var newCredit by remember { mutableStateOf("3.0") }
    var newScore by remember { mutableStateOf("90") }

    val activeItems = baseItems.filter { it.id !in excludedIds } + simItems
    val totalCredits = activeItems.sumOf { it.credit }
    val weightedGpa = if (totalCredits > 0.0) {
        activeItems.sumOf { it.credit * it.gpa } / totalCredits
    } else 0.0

    val originalCredits = baseItems.sumOf { it.credit }
    val originalGpa = if (originalCredits > 0.0) {
        baseItems.sumOf { it.credit * it.gpa } / originalCredits
    } else 0.0
    val deltaGpa = weightedGpa - originalGpa

    fun scoreToSnutGpa(score: Double): Double = when {
        score < 60.0 -> 0.0
        score >= 95.0 -> 4.5
        else -> ((score - 50.0) / 10.0).coerceIn(1.0, 4.5)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🧮 GPA 绩点模拟器", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live GPA Summary Banner
                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text("模拟加权绩点", fontSize = 12.sp, color = Color(0xFF475569))
                                Text(
                                    text = "%.3f".format(weightedGpa),
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1D4ED8)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                val deltaText = if (deltaGpa >= 0) "+%.3f".format(deltaGpa) else "%.3f".format(deltaGpa)
                                Text(
                                    text = "较当前 $deltaText",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (deltaGpa >= 0) Color(0xFF15803D) else Color(0xFFB91C1C)
                                )
                                Text(
                                    text = "计入 ${activeItems.size} 门 · ${"%.1f".format(totalCredits)} 学分",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }

                // Add Hypothetical Upcoming Course
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("➕ 添加模拟课程（预测本学期成绩）", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            placeholder = { Text("课程名（如：高等数学下）", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = newCredit,
                                onValueChange = { newCredit = it },
                                label = { Text("学分", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = newScore,
                                onValueChange = { newScore = it },
                                label = { Text("预测分数", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = {
                                val c = newCredit.toDoubleOrNull() ?: return@Button
                                val s = newScore.toDoubleOrNull() ?: return@Button
                                if (c <= 0.0) return@Button
                                val gp = scoreToSnutGpa(s)
                                simItems.add(
                                    SimCourseItem(
                                        id = "sim_${System.currentTimeMillis()}",
                                        name = newName.trim().ifBlank { "模拟课程 ${simItems.size + 1}" },
                                        credit = c,
                                        gpa = gp,
                                        scoreText = "${s.toInt()}分",
                                        isSimulated = true
                                    )
                                )
                                newName = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("加入模拟计算", fontSize = 12.5.sp)
                        }
                    }
                }

                // Simulated courses list
                if (simItems.isNotEmpty()) {
                    Text("已添加模拟课程（点击删除）：", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8))
                    simItems.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFEFF6FF), RoundedCornerShape(10.dp))
                                .clickable { simItems.remove(item) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${item.name} (${item.credit}学分 · ${item.scoreText})", fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text("绩点 ${"%.1f".format(item.gpa)} ✕", fontSize = 11.5.sp, color = Color(0xFFB91C1C), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Toggle existing grades
                if (baseItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("勾选计入已修课程（可剔除任选课）：", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (excludedIds.isNotEmpty()) {
                            Text(
                                "全选",
                                fontSize = 12.sp,
                                color = Color(0xFF2563EB),
                                modifier = Modifier.clickable { excludedIds.clear() }
                            )
                        }
                    }
                    baseItems.forEach { item ->
                        val checked = item.id !in excludedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) excludedIds.add(item.id) else excludedIds.remove(item.id)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) excludedIds.remove(item.id) else if (item.id !in excludedIds) excludedIds.add(item.id)
                                }
                            )
                            Text(
                                text = item.name,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${item.credit}分 · ${item.gpa}",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

/**
 * SNUT Campus Phone Directory (1-tap dial) & Last-Exam / Custom Vacation Countdown Dialog.
 */
@Composable
fun CampusDirectoryAndCalendarDialog(
    currentTeachingWeek: Int,
    exams: List<com.snut.assistant.data.ExamEntity>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val store = remember { com.snut.assistant.data.SessionStore(context) }
    var customDate by remember { mutableStateOf(store.customVacationDate) }
    var editingDate by remember { mutableStateOf(false) }
    var dateInput by remember(customDate) { mutableStateOf(customDate) }

    val dateRegex = remember { Regex("(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})") }

    fun parseToCalendar(raw: String): Calendar? {
        val m = dateRegex.find(raw) ?: return null
        val y = m.groupValues[1].toIntOrNull() ?: return null
        val mo = m.groupValues[2].toIntOrNull() ?: return null
        val d = m.groupValues[3].toIntOrNull() ?: return null
        if (mo !in 1..12 || d !in 1..31) return null
        return Calendar.getInstance().apply {
            set(y, mo - 1, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    val latestExamInfo = remember(exams) {
        val now = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        exams.mapNotNull { exam ->
            val cal = parseToCalendar(exam.examTime) ?: return@mapNotNull null
            Triple(exam.courseName, cal, "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}-${cal.get(Calendar.DAY_OF_MONTH)}")
        }.filter { it.second.timeInMillis >= now.timeInMillis }
            .maxByOrNull { it.second.timeInMillis }
    }

    val customCal = remember(customDate) { parseToCalendar(customDate) }
    val todayZero = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
    }

    val phones = remember {
        listOf(
            Triple("陕西理工大学总值班室", "0916-2641000", "校级综合事务与紧急联络"),
            Triple("教务处（选课/学籍/成绩）", "0916-2641566", "南/北校区教务咨询"),
            Triple("学生处 / 资助中心", "0916-2641131", "奖助学金与学生事务"),
            Triple("保卫处（24小时校园报警）", "0916-2641110", "校园安全、失物与紧急求助"),
            Triple("后勤保障部（水电/宿舍报修）", "0916-2641666", "宿舍维修与后勤服务"),
            Triple("网络与信息中心（校园网）", "0916-2641800", "校园网故障与一卡通咨询"),
            Triple("校医院（南校区）", "0916-2641120", "日常就医与急救"),
            Triple("图书馆咨询台", "0916-2641590", "借阅与馆藏服务")
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("☎️ 常用电话与考完放假倒计时", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("🎓 本学期考完放假倒计时（第 $currentTeachingWeek 周）", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Color(0xFF1D4ED8))
                        when {
                            latestExamInfo != null -> {
                                val days = ((latestExamInfo.second.timeInMillis - todayZero.timeInMillis) / (24L * 3600L * 1000L)).toInt().coerceAtLeast(0)
                                Text(
                                    text = "距最后一门考试「${latestExamInfo.first}」还有 $days 天（${latestExamInfo.third}）",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0F172A)
                                )
                                Text("已自动读取教务本学期最晚一场考试时间", fontSize = 11.sp, color = Color(0xFF64748B))
                            }
                            customCal != null -> {
                                val days = ((customCal.timeInMillis - todayZero.timeInMillis) / (24L * 3600L * 1000L)).toInt().coerceAtLeast(0)
                                Text(
                                    text = "距自定义放假/最后一考还有 $days 天（$customDate）",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0F172A)
                                )
                            }
                            else -> {
                                Text(
                                    text = "教务暂未公布本学期期末考试时间，可先自定义放假日期：",
                                    fontSize = 12.sp,
                                    color = Color(0xFF475569)
                                )
                            }
                        }
                        if (latestExamInfo == null) {
                            if (editingDate) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = dateInput,
                                        onValueChange = { dateInput = it },
                                        placeholder = { Text("如 2027-01-16", fontSize = 12.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(onClick = {
                                        if (parseToCalendar(dateInput) != null) {
                                            customDate = dateInput.trim()
                                            store.customVacationDate = customDate
                                            editingDate = false
                                        } else {
                                            Toast.makeText(context, "请输入如 2027-01-16 的日期格式", Toast.LENGTH_SHORT).show()
                                        }
                                    }) { Text("保存", fontSize = 12.sp) }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { editingDate = true },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(if (customCal != null) "修改自定义日期" else "自定义放假/最后一考日期", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                Text("点击任意部门即可一键跳转系统拨号盘：", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                phones.forEach { (name, number, desc) ->
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
                                    )
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                Text(desc, fontSize = 11.sp, color = Color(0xFF64748B))
                            }
                            Surface(
                                color = Color(0xFFDBEAFE),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "📞 $number",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1D4ED8),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

private data class OnboardingSlide(
    val emoji: String,
    val badge: String,
    val title: String,
    val subtitle: String,
    val bullets: List<String>,
    val accentBg: Color,
    val accentColor: Color
)

/**
 * Interactive 5-step New User Guide ("新手指引"):
 * Step 1: User Agreement & Privacy / Data Collection Notice (must agree when mandatory)
 * Step 2: Schedule Sync & Share-Token Import
 * Step 3: Chaoxing Homework & Timetable Red-Dot Sync
 * Step 4: Illustrated Desktop Widget Manual Guide + Why OEMs (ColorOS/OriginOS) Require Manual Add
 * Step 5: Global Swipe Gestures & Floating Island Customization
 */
@Composable
fun OnboardingGuideDialog(
    mandatory: Boolean = true,
    onDismiss: () -> Unit,
    onDeclineExit: (() -> Unit)? = null,
    onOpenPermissionGuide: (() -> Unit)? = null
) {
    val totalSteps = 5
    var agreedTerms by remember(mandatory) { mutableStateOf(!mandatory) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalSteps })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage
    val pageAccents = remember {
        listOf(
            Color(0xFF0F766E), // Step 1: Agreement & Privacy
            Color(0xFF1D4ED8), // Step 2: Schedule
            Color(0xFFC2410C), // Step 3: Homework
            Color(0xFF15803D), // Step 4: Widget Illustrated Guide
            Color(0xFF6D28D9)  // Step 5: Gestures & Island
        )
    }

    Dialog(
        onDismissRequest = { if (!mandatory) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !mandatory,
            dismissOnClickOutside = !mandatory
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (currentPage == 0) "🛡️ 协议与新手指引" else "✨ 陕理工助手 · 新手指引",
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (!mandatory) {
                        TextButton(onClick = onDismiss) {
                            Text("关闭", fontSize = 12.5.sp)
                        }
                    } else {
                        Surface(
                            color = pageAccents[currentPage].copy(alpha = 0.12f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "必读 ${currentPage + 1} / $totalSteps",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = pageAccents[currentPage],
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !mandatory,
                    modifier = Modifier.fillMaxWidth()
                ) { idx ->
                    when (idx) {
                        0 -> OnboardingAgreementSlide(
                            agreed = agreedTerms,
                            onToggleAgree = { agreedTerms = it }
                        )
                        1 -> OnboardingStandardSlide(
                            OnboardingSlide(
                                emoji = "📅",
                                badge = "第 2 / 5 步",
                                title = "课表同步 · 教务 & 口令免登录",
                                subtitle = "两种方式秒导入整学期课表，随时随地都能看课表",
                                bullets = listOf(
                                    "方式 A：点「去登录教务系统」同步官方课表、考试与期末成绩。",
                                    "方式 B：免登录！在空课表页点「从课表口令导入」，粘贴好友口令秒出课表。",
                                    "小技巧：点课程可修改/加系统日历，长按任意课程还能拖动调课。"
                                ),
                                accentBg = Color(0xFFEFF6FF),
                                accentColor = Color(0xFF1D4ED8)
                            )
                        )
                        2 -> OnboardingStandardSlide(
                            OnboardingSlide(
                                emoji = "📝",
                                badge = "第 3 / 5 步",
                                title = "学习通作业 · 课表红点角标联动",
                                subtitle = "不错过任何一次 DDL，哪门课有作业在课表上一眼看穿",
                                bullets = listOf(
                                    "绑定超星学习通后自动抓取待交作业与测试截止时间，并提前推送通知。",
                                    "课表方格右上角的 🔴 红色数字角标 = 该课程当前待交作业数量。",
                                    "点击带红点的课程，弹窗顶部会直接列出具体待交作业与截止时间。"
                                ),
                                accentBg = Color(0xFFFFF7ED),
                                accentColor = Color(0xFFC2410C)
                            )
                        )
                        3 -> OnboardingWidgetIllustratedSlide()
                        else -> OnboardingStandardSlide(
                            OnboardingSlide(
                                emoji = "🏝️",
                                badge = "第 5 / 5 步",
                                title = "全局手势 & 底部浮岛自定义",
                                subtitle = "单手丝滑切换页面，还能自由调整底部浮岛大小",
                                bullets = listOf(
                                    "主界面 5 大页面与「考试 / 成绩」子页均支持左右滑动顺畅切换。",
                                    "底部液态玻璃主胶囊支持指尖左右拖拽切换，右侧独立圆钮直达设置。",
                                    "进入「设置」页最底部可展开滑块，自由调整浮岛长宽、粗细与浮起高度！"
                                ),
                                accentBg = Color(0xFFF5F3FF),
                                accentColor = Color(0xFF6D28D9)
                            )
                        )
                    }
                }

                // Page dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(totalSteps) { idx ->
                        val active = currentPage == idx
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(7.dp)
                                .width(if (active) 20.dp else 7.dp)
                                .background(
                                    if (active) pageAccents[currentPage] else Color(0xFFCBD5E1),
                                    CircleShape
                                )
                                .clickable(enabled = !mandatory || idx <= currentPage) {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (currentPage == 0) {
                        if (mandatory && onDeclineExit != null) {
                            OutlinedButton(
                                onClick = onDeclineExit,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("不同意并退出", fontSize = 12.sp, color = Color(0xFFDC2626))
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { scope.launch { pagerState.animateScrollToPage(currentPage - 1) } },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("上一步", fontSize = 13.sp)
                        }
                    }

                    val canAdvance = currentPage != 0 || agreedTerms
                    Button(
                        enabled = canAdvance,
                        onClick = {
                            if (currentPage < totalSteps - 1) {
                                scope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                            } else {
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.35f)
                    ) {
                        Text(
                            text = when (currentPage) {
                                0 -> if (agreedTerms) "同意并继续 →" else "请先勾选同意"
                                totalSteps - 1 -> "我已了解，开始使用 🚀"
                                else -> "下一步 →"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingStandardSlide(s: OnboardingSlide) {
    Surface(
        color = s.accentBg,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.8.dp, s.accentColor.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(s.emoji, fontSize = 26.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.badge,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = s.accentColor
                    )
                    Text(
                        text = s.title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                }
            }
            Text(
                text = s.subtitle,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF334155)
            )
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                s.bullets.forEach { bullet ->
                    Text(
                        text = "• $bullet",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFF475569)
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingAgreementSlide(
    agreed: Boolean,
    onToggleAgree: (Boolean) -> Unit
) {
    val scrollState = rememberScrollState()
    Surface(
        color = Color(0xFFF0FDFA),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.8.dp, Color(0xFF0F766E).copy(alpha = 0.24f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("📜", fontSize = 24.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "第 1 / 5 步 · 使用前必读",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F766E)
                    )
                    Text(
                        text = "用户协议与信息收集说明",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    AgreementSectionCard(
                        title = "1. 零云端收集 · 纯本地存储",
                        body = "本软件不设开发者云端账号服务器，绝不收集、上传或共享你的学号、密码、Cookie、课表、成绩或学习通作业。所有数据仅保存在你当前手机本地，可随时在「设置」中一键清空。"
                    )
                    AgreementSectionCard(
                        title = "2. 网络访问范围说明",
                        body = "应用仅在必要时直接访问：陕西理工大学官方教务系统、超星学习通官方接口、公开天气接口（可选）及 GitHub Release（仅用于检测新版本更新）。"
                    )
                    AgreementSectionCard(
                        title = "3. 系统权限用途说明",
                        body = "通知权限用于课前与作业 DDL 提醒；后台自启动与忽略电池优化用于保障小部件与提醒准时更新；桌面快捷方式权限仅用于支持一键添加小部件的机型。"
                    )
                    AgreementSectionCard(
                        title = "4. 用户协议与免责声明",
                        body = "本软件为校园学习辅助工具（非学校官方出品），仅供本校同学个人日常学习使用。课表、考试安排与成绩请以学校教务系统及学习通官方页面为准，请勿用于任何违规或商业用途。"
                    )
                }
                VerticalScrollStateBar(
                    scrollState = scrollState,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            Surface(
                color = Color.White,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (agreed) Color(0xFF0F766E) else Color(0xFFCBD5E1)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleAgree(!agreed) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = agreed,
                        onCheckedChange = onToggleAgree
                    )
                    Text(
                        text = "我已仔细阅读并同意《用户协议与信息收集说明》",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A),
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AgreementSectionCard(title: String, body: String) {
    Surface(
        color = Color.White.copy(alpha = 0.88f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.6.dp, Color(0xFFCCFBF1)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF115E59)
            )
            Text(
                text = body,
                fontSize = 11.sp,
                lineHeight = 15.5.sp,
                color = Color(0xFF334155)
            )
        }
    }
}

@Composable
private fun OnboardingWidgetIllustratedSlide() {
    val family = remember { WidgetPinHelper.detectFamily() }
    val brandLabel = remember { WidgetPinHelper.detectBrandLabel() }
    val scrollState = rememberScrollState()
    val step2Label = remember(family) {
        when (family) {
            OemFamily.OPPO -> "卡片 → 滑到底「插件」"
            OemFamily.VIVO -> "组件 → 底部「传统组件」"
            OemFamily.XIAOMI -> "小部件 → 「安卓小部件」"
            OemFamily.HUAWEI -> "服务卡片 → 「窗口小工具」"
            OemFamily.HONOR -> "桌面卡片 → 「经典小工具」"
            else -> "小部件 → 找到列表"
        }
    }

    Surface(
        color = Color(0xFFF0FDF4),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.8.dp, Color(0xFF15803D).copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(start = 13.dp, top = 13.dp, end = 17.dp, bottom = 13.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🧩", fontSize = 24.sp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "第 4 / 5 步 · 桌面小部件图文教程",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF15803D)
                        )
                        Text(
                            text = "3 步把课表和作业放到桌面",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                    }
                }

                // 3-panel visual mockup illustration
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WidgetStepMockupCard(
                        stepNum = "① 桌面双指捏合",
                        caption = "或长按桌面空白处",
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(3) {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .background(Color(0xFFCBD5E1), RoundedCornerShape(3.dp))
                                    )
                                }
                            }
                            Text("🤏", fontSize = 17.sp)
                            Surface(
                                color = Color(0xFFDCFCE7),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.6.dp, Color(0xFF16A34A))
                            ) {
                                Text(
                                    text = "+ 卡片/小部件",
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF15803D),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }

                    WidgetStepMockupCard(
                        stepNum = "② 一直滑到最底",
                        caption = step2Label,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .background(Color(0xFFE2E8F0), RoundedCornerShape(3.dp))
                            )
                            Text("⬇️ 滑到最底部", fontSize = 7.5.sp, color = Color(0xFF64748B))
                            Surface(
                                color = Color(0xFFFEF3C7),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.8.dp, Color(0xFFD97706))
                            ) {
                                Text(
                                    text = "插件 / 安卓小部件",
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    WidgetStepMockupCard(
                        stepNum = "③ 拖出陕理工助手",
                        caption = "4 款尺寸任选",
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Surface(
                                color = Color(0xFFEFF6FF),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.8.dp, Color(0xFF2563EB)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = "📚 课表 | 📝 作业",
                                        fontSize = 6.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E40AF),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "803楼 · 急2/共5",
                                        fontSize = 6.sp,
                                        color = Color(0xFF475569),
                                        maxLines = 1
                                    )
                                }
                            }
                            Text("长按拖到桌面", fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF15803D))
                        }
                    }
                }

                // Current phone tailored guide
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.7.dp, Color(0xFFBBF7D0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "📱 当前机型：$brandLabel",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF166534)
                        )
                        Text(
                            text = WidgetPinHelper.manualAddGuide(),
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            color = Color(0xFF334155)
                        )
                    }
                }

                // Why manual add is required on OnePlus/OPPO/vivo
                Surface(
                    color = Color(0xFFFFFBEB),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "❓ 为什么一加 / OPPO / vivo 等手机只能手动添加？",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFB45309)
                        )
                        Text(
                            text = "ColorOS（一加/OPPO/Realme）与 OriginOS（vivo/iQOO）的系统桌面只对「上架官方应用商店并接入企业卡片开放平台」的白名单软件放行一键添加，对校园开源安装包会从系统层直接拦截弹窗（并非软件 Bug，普通 App 无法绕过）。按上方图文从桌面最底部「插件 / 传统小组件」手动拖出即可 100% 添加成功！",
                            fontSize = 10.8.sp,
                            lineHeight = 15.5.sp,
                            color = Color(0xFF78350F)
                        )
                    }
                }
            }

            VerticalScrollStateBar(
                scrollState = scrollState,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }
}

@Composable
private fun WidgetStepMockupCard(
    stepNum: String,
    caption: String,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.7.dp, Color(0xFFBBF7D0)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stepNum,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF15803D),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                color = Color(0xFFF8FAFC),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.6.dp, Color(0xFFE2E8F0)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            ) {
                Box(
                    modifier = Modifier.padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    preview()
                }
            }
            Text(
                text = caption,
                fontSize = 8.5.sp,
                lineHeight = 11.sp,
                color = Color(0xFF475569),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
