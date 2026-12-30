package com.snut.assistant

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.SnutScheduleClock
import com.snut.assistant.data.WeekUtils
import com.snut.assistant.ui.SnutSheetDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snut.assistant.network.DailyWeather
import com.snut.assistant.ui.LocalSnutColors
import java.time.LocalDate

@Composable
internal fun RowScope.ScheduleDayHeader(
    label: String, date: LocalDate, today: Boolean, forecast: DailyWeather?,
    courses: List<CourseEntity>, week: Int, summer: Boolean, nowMinutes: Int, friend: String?
) {
    val colors = LocalSnutColors.current
    var expanded by remember(date) { mutableStateOf(false) }
    val title = "${date.monthValue}月${date.dayOfMonth}日 $label"
    val ink = if (today) colors.accent else colors.textPrimary
    Column(
        modifier = Modifier.weight(1f).padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (today) colors.accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClickLabel = "查看当天课程、空闲时段和天气") { expanded = true }
            .semantics {
                contentDescription = if (forecast == null) title else
                    "$title，${forecast.condition}，最低${forecast.lowC}度，最高${forecast.highC}度"
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(if (today) "今天" else label, color = ink, fontSize = 11.sp, lineHeight = 14.sp,
            fontWeight = if (today) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
        Text("${date.monthValue}/${date.dayOfMonth}", fontSize = 9.sp, lineHeight = 12.sp,
            color = if (today) ink else colors.textSecondary, maxLines = 1)
        Box(Modifier.padding(top = 2.dp).height(15.dp), contentAlignment = Alignment.Center) {
            if (forecast != null) ForecastIcon(forecast.condition)
        }
        Text(
            text = if (forecast == null) "" else "${forecast.lowC}°/${forecast.highC}°",
            color = ink, fontSize = 9.sp, lineHeight = 12.sp,
            fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false
        )
    }
    if (expanded) {
        val lessons = remember(courses, date, week) {
            courses.filter { it.dayOfWeek == date.dayOfWeek.value && WeekUtils.isCourseActiveInWeek(it.weeksText, week) }
                .sortedBy { it.startSection }
        }
        val free = remember(lessons) { freeSections(lessons) }
        val next = if (today) lessons.firstOrNull {
            SnutScheduleClock.slot(it.startSection, summer).startMinutesOfDay > nowMinutes
        } else null
        SnutSheetDialog(
            title = title,
            subtitle = listOfNotNull(friend, "第${week}周", if (lessons.isEmpty()) "全天无课" else "${lessons.size} 堂课")
                .joinToString(" · "),
            iconEmoji = "📅",
            onDismiss = { expanded = false }
        ) {
            if (forecast != null) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.accentSoft)
                    .padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ForecastIcon(forecast.condition, Modifier.size(28.dp))
                    Column(Modifier.weight(1f)) {
                        Text("汉台 · ${forecast.condition}", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        if ("雨" in forecast.condition) Text("出门记得带伞", color = colors.textSecondary, fontSize = 12.sp)
                    }
                    Text("${forecast.lowC}° / ${forecast.highC}°", color = colors.accent,
                        fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
            lessons.forEach { lesson ->
                val start = SnutScheduleClock.slot(lesson.startSection, summer)
                val end = SnutScheduleClock.slot(lesson.endSection, summer)
                val live = today && nowMinutes in start.startMinutesOfDay until end.endMinutesOfDay
                val tag = when {
                    live -> "上课中"
                    lesson === next -> "下一节"
                    else -> null
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(start.startText, color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(end.endText, color = colors.textSecondary, fontSize = 12.sp)
                    }
                    Box(Modifier.size(3.dp, 36.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (tag == null) colors.divider else colors.accent))
                    Column(Modifier.weight(1f)) {
                        Text(lesson.name, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(listOf(lesson.location, lesson.teacher).filter { it.isNotBlank() }
                            .joinToString(" · ").ifBlank { "第${lesson.startSection}–${lesson.endSection}节" },
                            color = colors.textSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    if (tag != null) Text(tag, fontSize = 12.sp, color = colors.accent, fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceMuted)
                .padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("空闲时段", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                if (lessons.isEmpty()) Text("当天没有排课", color = colors.textSecondary)
                else if (free.isEmpty()) Text("当天节次已排满", color = colors.textSecondary)
                else free.forEach { gap ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (gap.first == gap.last) "第${gap.first}节" else "第${gap.first}–${gap.last}节",
                            color = colors.textSecondary, fontSize = 13.sp)
                        Text(SnutScheduleClock.formatSectionRange(gap.first, gap.last, summer),
                            color = colors.textPrimary, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

internal fun freeSections(lessons: List<CourseEntity>): List<IntRange> {
    val last = (lessons.maxOfOrNull { it.endSection } ?: 10).coerceIn(10, 12)
    val gaps = mutableListOf<IntRange>()
    var first = 1
    for (section in 1..last + 1) {
        if (section > last || lessons.any { section in it.startSection..it.endSection }) {
            if (first < section) gaps.add(first until section)
            first = section + 1
        }
    }
    return gaps
}

@Composable
private fun ForecastIcon(type: String, modifier: Modifier = Modifier.size(14.dp)) {
    val dark = LocalSnutColors.current.isDark
    val cloud = if (dark) Color(0xFFB5CAE0) else Color(0xFF768DA8)
    val sun = if (dark) Color(0xFFFFCE62) else Color(0xFFE99516)
    val water = if (dark) Color(0xFF80CCFF) else Color(0xFF2985CE)
    Canvas(modifier) {
        val u = size.minDimension / 20f
        fun pt(x: Int, y: Int) = Offset(x * u, y * u)
        fun line(c: Color, x: Int, y: Int, a: Int, b: Int) =
            drawLine(c, pt(x,y), pt(a,b), 2f * u, StrokeCap.Round)
        if ("雾" in type || "霾" in type) {
            line(cloud, 3, 5, 15, 5)
            line(cloud, 5, 10, 17, 10)
            line(cloud, 3, 15, 14, 15)
        } else if (type == "晴") {
            drawCircle(sun, 5f * u)
            for (i in -1..1) for (j in -1..1) {
                if (i == 0 && j == 0) continue
                val a = if (i * j == 0) 8 else 6
                line(sun, 10+i*a, 10+j*a, 10+i*(a+1), 10+j*(a+1))
            }
        } else {
            if ("晴" in type || "多云" in type) drawCircle(sun, 5f*u, pt(6,6))
            drawCircle(cloud, 5f*u, pt(10,8))
            drawLine(cloud, pt(5,11), pt(15,11), 7f*u, StrokeCap.Round)
            when {
                "雷" in type -> {
                    line(sun, 11, 11, 8, 15)
                    line(sun, 8, 15, 12, 15)
                    line(sun, 12, 15, 9, 19)
                }
                "雪" in type -> for (x in 5..15 step 5) drawCircle(water, 1.5f*u, pt(x,17))
                "雨" in type -> for (x in 6..16 step 5) line(water, x, 16, x-1, 18)
            }
        }
    }
}
