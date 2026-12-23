package com.snut.assistant.ui

import android.app.DatePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import com.snut.assistant.data.HolidayUtils
import com.snut.assistant.data.WeekUtils
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snut.assistant.data.CalendarExportHelper
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.ScheduleShareCodec

fun copyApkDownloadLink(context: Context) {
    val shareText = "推荐一款专为陕理工同学做的开源免广告校园 App「陕理工助手」，支持教务课表、学习通作业、校园网设备管理、空教室与查电费，点链接直接下载：https://dl.cyw.skin"
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("陕理工助手下载链接", shareText))
    Toast.makeText(context, "已复制下载链接与推荐文案，快去分享给同学吧！", Toast.LENGTH_SHORT).show()
}

/**
 * 零服务器离线课表口令分享 / 导入 + 一键导出整张课表至系统日历（.ics）弹窗。
 */
@Composable
fun ScheduleShareAndCalendarDialog(
    courses: List<CourseEntity>,
    currentTeachingWeek: Int,
    isSummerSchedule: Boolean,
    onImportCourses: (courses: List<CourseEntity>, replaceAll: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val snut = LocalSnutColors.current
    var tokenInput by remember { mutableStateOf("") }
    var showTokenSection by remember { mutableStateOf(courses.isEmpty()) }
    var showQrDialog by remember { mutableStateOf(false) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var friendCoursesForCompare by remember { mutableStateOf<List<CourseEntity>?>(null) }

    if (showQrDialog) {
        QrScheduleTransferDialog(
            myCourses = courses,
            onReceivedFriendSchedule = { name, emoji, receivedCourses ->
                if (courses.isEmpty()) {
                    onImportCourses(receivedCourses, true)
                    onDismiss()
                } else {
                    com.snut.assistant.data.FriendScheduleStore.upsert(
                        context = context,
                        name = name,
                        emoji = emoji,
                        courses = receivedCourses
                    )
                    isError = false
                    feedbackMsg = "已扫码保存「$name」的 ${receivedCourses.size} 门课程至好友课表"
                }
            },
            onDismiss = { showQrDialog = false }
        )
    }

    SnutSheetDialog(
        title = if (courses.isEmpty()) "导入课表" else "课表分享与导出",
        subtitle = if (courses.isEmpty()) "支持面对面扫码、相册识别二维码或粘贴口令" else "二维码面对面传课表、导出系统日历与高清图片",
        iconEmoji = "📤",
        onDismiss = onDismiss
    ) {
        // 1. Flagship Primary Action: QR Code Face-to-Face Transfer
        Surface(
            color = snut.accent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)).clickable { showQrDialog = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("📷", fontSize = 18.sp)
                    }
                    Column {
                        Text(
                            text = "二维码面对面分享 / 扫码导入",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (snut.isDark) Color(0xFF082F49) else Color.White
                        )
                        Text(
                            text = "亮出课表二维码、相册选图识别或相机秒扫（零流量）",
                            fontSize = 11.sp,
                            color = (if (snut.isDark) Color(0xFF082F49) else Color.White).copy(alpha = 0.85f)
                        )
                    }
                }
                Text(
                    text = "打开 →",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (snut.isDark) Color(0xFF082F49) else Color.White
                )
            }
        }

        if (courses.isNotEmpty()) {
            // 2. 导出至系统日历 & 高清图片
            SnutSheetGroup(title = "导出至系统日历 / 相册图片") {
                Text(
                    text = "按当前${if (isSummerSchedule) "夏季/南校区" else "冬季/北校区"}作息生成全学期日历，支持系统日历一键导入（永不杀后台，支持手环提醒）。",
                    fontSize = 11.5.sp,
                    color = snut.textSecondary
                )
                SnutPrimaryButton(
                    text = "📅 一键导出全学期至系统日历（.ics）",
                    enabled = courses.isNotEmpty(),
                    onClick = {
                        val res = CalendarExportHelper.exportFullScheduleToSystemCalendar(
                            context = context,
                            courses = courses,
                            currentTeachingWeek = currentTeachingWeek,
                            isSummerSchedule = isSummerSchedule
                        )
                        res.fold(
                            onSuccess = { cnt ->
                                isError = false
                                feedbackMsg = "已生成 $cnt 节日程，请在系统日历中确认导入"
                            },
                            onFailure = { err ->
                                isError = true
                                feedbackMsg = err.message ?: "导出失败"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SnutSecondaryButton(
                        text = "📸 本周图片",
                        enabled = courses.isNotEmpty(),
                        onClick = {
                            val store = com.snut.assistant.data.SessionStore(context)
                            val res = com.snut.assistant.data.ScheduleImageExporter.exportWeekScheduleToGallery(
                                context = context,
                                courses = courses,
                                displayWeek = currentTeachingWeek,
                                currentTeachingWeek = currentTeachingWeek,
                                isSummerSchedule = isSummerSchedule,
                                showWeekend = true,
                                bgImagePath = store.scheduleBgImagePath,
                                cardAlpha = store.scheduleCardAlpha,
                                allWeeks = false
                            )
                            res.fold(
                                onSuccess = { msg ->
                                    isError = false
                                    feedbackMsg = "✅ $msg"
                                },
                                onFailure = { err ->
                                    isError = true
                                    feedbackMsg = err.message ?: "图片导出失败"
                                }
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SnutSecondaryButton(
                        text = "🖼️ 整学期图片",
                        enabled = courses.isNotEmpty(),
                        onClick = {
                            val store = com.snut.assistant.data.SessionStore(context)
                            val res = com.snut.assistant.data.ScheduleImageExporter.exportWeekScheduleToGallery(
                                context = context,
                                courses = courses,
                                displayWeek = currentTeachingWeek,
                                currentTeachingWeek = currentTeachingWeek,
                                isSummerSchedule = isSummerSchedule,
                                showWeekend = true,
                                bgImagePath = store.scheduleBgImagePath,
                                cardAlpha = store.scheduleCardAlpha,
                                allWeeks = true
                            )
                            res.fold(
                                onSuccess = { msg ->
                                    isError = false
                                    feedbackMsg = "✅ $msg"
                                },
                                onFailure = { err ->
                                    isError = true
                                    feedbackMsg = err.message ?: "图片导出失败"
                                }
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Shrunk Collapsible Text Share-Code Entry
        Surface(
            color = snut.surfaceMuted,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp)).clickable { showTokenSection = !showTokenSection }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📋 传统口令分享 / 粘贴口令导入",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = snut.textSecondary
                )
                Text(
                    text = if (showTokenSection) "收起 ▲" else "展开 ▾",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = snut.accent
                )
            }
        }

        if (showTokenSection) {
            SnutSheetGroup {
                if (courses.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val st = com.snut.assistant.data.SessionStore(context)
                        val shareMsg = ScheduleShareCodec.encodeToShareMessage(
                            courses = courses,
                            currentTeachingWeek = st.currentTeachingWeek,
                            semesterStartMondayMillis = st.semesterStartMondayMillis
                        )
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("陕理工助手课表口令", shareMsg))
                                isError = false
                                feedbackMsg = "已复制课表口令（共 ${courses.size} 门课），直接发给微信/QQ好友即可！"
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("复制我的口令", fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = { copyApkDownloadLink(context) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("复制App下载链", fontSize = 11.5.sp)
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
                        if (clipText.isBlank()) {
                            isError = true
                            feedbackMsg = "剪贴板为空，请先复制好友发来的课表口令"
                        } else {
                            tokenInput = clipText
                            isError = false
                            feedbackMsg = "已从剪贴板读取，点击下方按钮即可导入"
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("📋 一键粘贴剪贴板口令", fontSize = 11.5.sp)
                }

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = {
                        tokenInput = it
                        feedbackMsg = null
                    },
                    label = { Text("粘贴好友的课表口令（含 \$SNUT1:...\$）", fontSize = 11.sp) },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = tokenInput.isNotBlank(),
                        onClick = {
                            ScheduleShareCodec.decodePayloadFromText(tokenInput).fold(
                                onSuccess = { payload ->
                                    ScheduleShareCodec.applyTeachingWeekIfPresent(context, payload, forceOverwrite = false)
                                    onImportCourses(payload.courses, false)
                                    onDismiss()
                                },
                                onFailure = {
                                    isError = true
                                    feedbackMsg = it.message ?: "口令解析失败"
                                }
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("追加导入", fontSize = 11.5.sp)
                    }
                    Button(
                        enabled = tokenInput.isNotBlank(),
                        onClick = {
                            ScheduleShareCodec.decodePayloadFromText(tokenInput).fold(
                                onSuccess = { payload ->
                                    ScheduleShareCodec.applyTeachingWeekIfPresent(context, payload, forceOverwrite = true)
                                    onImportCourses(payload.courses, true)
                                    onDismiss()
                                },
                                onFailure = {
                                    isError = true
                                    feedbackMsg = it.message ?: "口令解析失败"
                                }
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("替换导入", fontSize = 11.5.sp)
                    }
                }
                if (courses.isNotEmpty()) {
                    Button(
                        enabled = tokenInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                        onClick = {
                            ScheduleShareCodec.decodePayloadFromText(tokenInput).fold(
                                onSuccess = { payload ->
                                    ScheduleShareCodec.applyTeachingWeekIfPresent(context, payload, forceOverwrite = false)
                                    val list = payload.courses
                                    isError = false
                                    feedbackMsg = null
                                    friendCoursesForCompare = list
                                },
                                onFailure = {
                                    isError = true
                                    feedbackMsg = it.message ?: "口令解析失败"
                                }
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🤝 不导入 · 直接对比「共同空课」", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (!feedbackMsg.isNullOrBlank()) {
            Text(
                text = feedbackMsg!!,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isError) Color(0xFFDC2626) else Color(0xFF059669)
            )
        }
    }

    friendCoursesForCompare?.let { friendList ->
        CommonFreeSlotsDialog(
            myCourses = courses,
            friendCourses = friendList,
            initialWeek = currentTeachingWeek,
            onDismiss = { friendCoursesForCompare = null }
        )
    }
}

@Composable
private fun CommonFreeSlotsDialog(
    myCourses: List<CourseEntity>,
    friendCourses: List<CourseEntity>,
    initialWeek: Int,
    onDismiss: () -> Unit
) {
    var week by remember(initialWeek) { mutableIntStateOf(initialWeek.coerceIn(1, 20)) }
    val dayNames = remember { listOf("一", "二", "三", "四", "五", "六", "日") }
    val blocks = remember {
        listOf(
            "1-2" to (1..2),
            "3-4" to (3..4),
            "5-6" to (5..6),
            "7-8" to (7..8),
            "9-10" to (9..10)
        )
    }

    fun isBusy(list: List<CourseEntity>, day: Int, secRange: IntRange): Boolean =
        list.any { c ->
            c.dayOfWeek == day &&
                WeekUtils.isCourseActiveInWeek(c.weeksText, week) &&
                c.startSection <= secRange.last &&
                c.endSection >= secRange.first
        }

    val weekdayFreeCount = remember(myCourses, friendCourses, week) {
        var cnt = 0
        for (d in 1..5) {
            for ((_, range) in blocks) {
                if (!isBusy(myCourses, d, range) && !isBusy(friendCourses, d, range)) cnt++
            }
        }
        cnt
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🤝 共同空课对比", fontWeight = FontWeight.Bold, fontSize = 16.5.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { if (week > 1) week-- }
                    ) {
                        Text(" ‹ ", fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                    Text("第 $week 周", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8))
                    Surface(
                        color = Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { if (week < 20) week++ }
                    ) {
                        Text(" › ", fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = Color(0xFFECFDF5),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.7.dp, Color(0xFFA7F3D0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "本周周一至周五共有 $weekdayFreeCount 个共同空课大节（绿色格子 = 双方都空闲，适合约饭 / 自习）",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF065F46),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                // Legend row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("🟢 都空", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669))
                    Text("🔵 我有课", fontSize = 10.5.sp, color = Color(0xFF2563EB))
                    Text("🟣 TA有课", fontSize = 10.5.sp, color = Color(0xFF7C3AED))
                    Text("⚪ 都有课", fontSize = 10.5.sp, color = Color(0xFF64748B))
                }

                // Header row (Mon..Sun)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("节次", fontSize = 10.sp, color = Color(0xFF64748B), modifier = Modifier.width(30.dp), textAlign = TextAlign.Center)
                    dayNames.forEach { d ->
                        Text(
                            text = "周$d",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 5x7 Matrix
                blocks.forEach { (label, range) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(30.dp)
                        )
                        for (d in 1..7) {
                            val meBusy = isBusy(myCourses, d, range)
                            val frBusy = isBusy(friendCourses, d, range)
                            val (cellBg, cellFg, mark) = when {
                                !meBusy && !frBusy -> Triple(Color(0xFFD1FAE5), Color(0xFF047857), "空")
                                meBusy && !frBusy -> Triple(Color(0xFFDBEAFE), Color(0xFF1D4ED8), "我")
                                !meBusy && frBusy -> Triple(Color(0xFFEDE9FE), Color(0xFF6D28D9), "TA")
                                else -> Triple(Color(0xFFF1F5F9), Color(0xFF94A3B8), "满")
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                                    .background(cellBg, RoundedCornerShape(7.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mark,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = cellFg
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("知道了") }
        }
    )
}


@Composable
fun HolidayPickerDialog(
    pinnedHolidayKey: String,
    lastExamInfo: com.snut.assistant.data.NextHolidayInfo? = null,
    onSelectHoliday: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val existingCustom = remember(pinnedHolidayKey) {
        HolidayUtils.parseCustomCountdown(pinnedHolidayKey)
    }
    var customTitle by remember(pinnedHolidayKey) {
        mutableStateOf(existingCustom?.name ?: "")
    }
    var customDate by remember(pinnedHolidayKey) {
        mutableStateOf(existingCustom?.date ?: java.time.LocalDate.now().plusDays(30))
    }
    val quickTemplates = remember { listOf("四六级", "期末考", "考研", "放假", "体测") }
    val upcoming = remember(lastExamInfo) {
        val base = HolidayUtils.getUpcomingHolidays(limit = 6)
        if (lastExamInfo != null) listOf(lastExamInfo) + base else base
    }
    val snut = LocalSnutColors.current
    SnutSheetDialog(
        title = "倒计时目标设置",
        subtitle = "自定义四六级 / 期末考 / 考研或选择近期节假日",
        iconEmoji = "🎯",
        onDismiss = onDismiss
    ) {
        // Custom Countdown Editor
        Surface(
            color = if (existingCustom != null) snut.accentSoft.copy(alpha = 0.55f) else snut.surfaceSubtle,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                if (existingCustom != null) 1.2.dp else 0.7.dp,
                if (existingCustom != null) snut.accent else snut.cardBorder
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "✏️ 自定义倒计时",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = snut.textPrimary
                    )
                    if (existingCustom != null) {
                        Text("使用中", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = snut.accent)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickTemplates.forEach { preset ->
                        val sel = customTitle == preset
                        Surface(
                            color = if (sel) snut.accent else snut.cardBg,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(0.7.dp, if (sel) snut.accent else snut.cardBorder),
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { customTitle = preset }
                        ) {
                            Text(
                                text = preset,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (sel) (if (snut.isDark) Color(0xFF082F49) else Color.White) else snut.textSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { if (it.length <= 8) customTitle = it },
                    label = { Text("倒计时名称（最多 8 字）", fontSize = 11.sp) },
                    placeholder = { Text("如：四六级、期末周、考研", fontSize = 11.5.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            customDate = java.time.LocalDate.of(y, m + 1, d)
                                        },
                                        customDate.year,
                                        customDate.monthValue - 1,
                                        customDate.dayOfMonth
                                    ).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1.1f)
                            ) {
                                Text("📅 $customDate", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    val name = customTitle.trim()
                                    if (name.isBlank()) {
                                        Toast.makeText(context, "请先输入或点选倒计时名称", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    val key = HolidayUtils.buildCustomCountdownKey(name, customDate)
                                    onSelectHoliday(key)
                                    Toast.makeText(context, "已将「距$name」置顶到课表首页", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Text("置顶显示", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Text(
                    text = "或选择法定节假日 / 期末放假：",
                    fontSize = 11.5.sp,
                    color = Color(0xFF64748B)
                )
                Surface(
                    color = if (pinnedHolidayKey.isBlank()) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        if (pinnedHolidayKey.isBlank()) 1.2.dp else 0.6.dp,
                        if (pinnedHolidayKey.isBlank()) Color(0xFF2563EB) else Color(0xFFE2E8F0)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp)).clickable {
                            onSelectHoliday("")
                            onDismiss()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "✨ 自动显示最近节假日",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (pinnedHolidayKey.isBlank()) Color(0xFF1D4ED8) else Color(0xFF334155)
                        )
                        if (pinnedHolidayKey.isBlank()) {
                            Text("已选", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                        }
                    }
                }
                upcoming.forEach { item ->
                    val selected = pinnedHolidayKey == item.key
                    Surface(
                        color = if (selected) snut.accentSoft else snut.surfaceSubtle,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            if (selected) 1.2.dp else 0.6.dp,
                            if (selected) snut.accent else snut.cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp)).clickable {
                                onSelectHoliday(item.key)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = item.name,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) snut.accent else snut.textPrimary
                                )
                                Text(
                                    text = "${item.date}",
                                    fontSize = 11.sp,
                                    color = snut.textSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "剩 ${item.daysRemaining} 天",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = snut.accent
                                )
                                if (selected) {
                                    Text("✓", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = snut.accent)
                                }
                            }
                        }
                    }
                }
    }
}
