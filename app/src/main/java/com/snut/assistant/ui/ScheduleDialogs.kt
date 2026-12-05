package com.snut.assistant.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import com.snut.assistant.data.HolidayUtils
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    var tokenInput by remember { mutableStateOf("") }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("课表口令分享 & 导出日历", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // 1. 导出至系统日历
                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.7.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "📅 导出整张课表至系统日历（.ics）",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E3A8A)
                        )
                        Text(
                            text = "按当前${if (isSummerSchedule) "夏季/南校区" else "冬季/北校区"}作息生成全学期日历文件，支持小米/华为/OPPO/荣耀等系统日历一键导入并自带课前15分钟提醒。",
                            fontSize = 11.sp,
                            color = Color(0xFF475569)
                        )
                        Button(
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
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("📅 一键导出全学期至系统日历（.ics）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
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
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("📸 导出本周图片", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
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
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🖼️ 导出整学期图片", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // 2. 零服务器离线口令分享
                Surface(
                    color = Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.7.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "📋 离线口令分享课表（零服务器 · 永久有效）",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                enabled = courses.isNotEmpty(),
                                onClick = {
                                    val shareMsg = ScheduleShareCodec.encodeToShareMessage(courses)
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

                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = {
                                tokenInput = it
                                feedbackMsg = null
                            },
                            label = { Text("粘贴好友的课表口令（含 \$SNUT1:...\$）", fontSize = 11.sp) },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                enabled = tokenInput.isNotBlank(),
                                onClick = {
                                    ScheduleShareCodec.decodeFromText(tokenInput).fold(
                                        onSuccess = { list ->
                                            onImportCourses(list, false)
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
                                    ScheduleShareCodec.decodeFromText(tokenInput).fold(
                                        onSuccess = { list ->
                                            onImportCourses(list, true)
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
                    }
                }

                if (!feedbackMsg.isNullOrBlank()) {
                    Text(
                        text = feedbackMsg!!,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isError) Color(0xFFDC2626) else Color(0xFF15803D)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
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
    val upcoming = remember(lastExamInfo) {
        val base = HolidayUtils.getUpcomingHolidays(limit = 6)
        if (lastExamInfo != null) listOf(lastExamInfo) + base else base
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🎉 法定节假日倒计时", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "选择你想在课表首页显示的倒计时目标：",
                    fontSize = 12.sp,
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
                        .clickable {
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
                        color = if (selected) Color(0xFFEFF6FF) else Color.White,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            if (selected) 1.2.dp else 0.6.dp,
                            if (selected) Color(0xFF2563EB) else Color(0xFFE2E8F0)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectHoliday(item.key)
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
                            Column {
                                Text(
                                    text = item.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color(0xFF1D4ED8) else Color(0xFF0F172A)
                                )
                                Text(
                                    text = "${item.date}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "剩 ${item.daysRemaining} 天",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF2563EB)
                                )
                                if (selected) {
                                    Text("✓", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                                }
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
