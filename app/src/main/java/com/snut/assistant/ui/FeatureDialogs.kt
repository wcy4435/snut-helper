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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.GradeEntity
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
@Composable
fun WidgetPinDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val brandLabel = remember { WidgetPinHelper.detectBrandLabel() }
    val isXiaomi = remember { WidgetPinHelper.isXiaomiFamily() }
    var lastResult by remember { mutableStateOf<PinWidgetResult?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("📌 一键添加桌面小部件", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "已识别机型：$brandLabel",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 2x2 Compact Widget Card
                Surface(
                    color = Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("2×2 轻量今日课表", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                        Text(
                            "小巧不占桌面，实时显示今天剩余几节课、上课时间和教室，支持手动点 ↻ 刷新。",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                val res = WidgetPinHelper.requestPin(context, WidgetSizeOption.COMPACT_2X2)
                                lastResult = res
                                if (res.requested && !res.needsMiuiShortcutHint) {
                                    Toast.makeText(context, "已发起系统添加弹窗，请点击「添加」确认", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("一键添加 2×2 小部件到桌面")
                        }
                    }
                }

                // 4x2 Large Widget Card
                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("4×2 大号双列课表（推荐）", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = Color(0xFF1D4ED8))
                        Text(
                            "左列显示今日待上课程，右列提前预览明日课表，大屏桌面一眼看全。",
                            fontSize = 12.sp,
                            color = Color(0xFF334155)
                        )
                        Button(
                            onClick = {
                                val res = WidgetPinHelper.requestPin(context, WidgetSizeOption.LARGE_4X2)
                                lastResult = res
                                if (res.requested && !res.needsMiuiShortcutHint) {
                                    Toast.makeText(context, "已发起系统添加弹窗，请点击「添加」确认", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("一键添加 4×2 大号小部件")
                        }
                    }
                }

                // Xiaomi shortcut permission quick jump
                if (isXiaomi) {
                    Surface(
                        color = Color(0xFFFFFBEB),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "💡 小米 / Redmi 特别提示",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFB45309)
                            )
                            Text(
                                "MIUI / HyperOS 需开启「桌面快捷方式」权限才能一键添加，否则系统会静默拦截。",
                                fontSize = 11.5.sp,
                                color = Color(0xFF92400E)
                            )
                            OutlinedButton(
                                onClick = { PermissionGuideHelper.openOemAutoStartOrPermissionSettings(context) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("去开启「桌面快捷方式」权限", fontSize = 12.5.sp)
                            }
                        }
                    }
                }

                // Feedback / Fallback Manual Guide
                lastResult?.let { res ->
                    Surface(
                        color = if (res.requested) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (res.requested) "✅ 已向系统桌面发送添加请求" else "⚠️ 当前桌面不支持一键直加，请按下方 2 步手动添加",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (res.requested) Color(0xFF047857) else Color(0xFFB91C1C)
                            )
                            Text(
                                text = res.manualGuide,
                                fontSize = 11.5.sp,
                                color = Color(0xFF334155)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )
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
                    title = "2. 悬浮通知（横幅）",
                    subtitle = if (floatingOk) "已前往渠道页确认" else "国产系统默认关闭，请点右侧手动打开",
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
                    title = if (shortcutState != null) "5. 桌面快捷方式 / 自启动" else "5. 自启动 / 快捷方式",
                    subtitle = when (shortcutState) {
                        true -> "已允许桌面快捷方式（可一键加小部件）"
                        false -> "请将「桌面快捷方式」设为「始终允许」"
                        null -> "小部件与开机保活必开"
                    },
                    granted = shortcutState == true,
                    btnText = when (shortcutState) {
                        true -> "已开"
                        false -> "开启"
                        null -> "直达"
                    },
                    neutralStyle = shortcutState == null,
                    onClick = { PermissionGuideHelper.openOemAutoStartOrPermissionSettings(context) }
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
                        snapshot.exactAlarmAllowed
                    if (!isOnboarding || okNow) {
                        onDismiss()
                    } else if (skipAttemptCount == 0) {
                        skipAttemptCount = 1
                        Toast.makeText(context, "请先开启必要权限，以免漏掉上课与作业提醒", Toast.LENGTH_SHORT).show()
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(
                    text = when {
                        !isOnboarding -> "完成"
                        coreAllGranted -> "同意免责并进入软件"
                        skipAttemptCount >= 1 -> "仍然跳过并进入"
                        else -> "同意免责并进入"
                    },
                    fontSize = 12.5.sp
                )
            }
        }
    )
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
