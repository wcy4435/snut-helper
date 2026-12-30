package com.snut.assistant

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.snut.assistant.data.*
import com.snut.assistant.network.WeatherInfo
import com.snut.assistant.ui.LocalSnutColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun PickupCodeActions(pkg: ExpressPickupItem) {
    val ctx = LocalContext.current
    val colors = LocalSnutColors.current
    var full by remember(pkg.id) { mutableStateOf(false) }
    fun copyCode() {
        val clip = ClipData.newPlainText("取件码", pkg.code)
        clip.description.extras = android.os.PersistableBundle().apply {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
        if (android.os.Build.VERSION.SDK_INT < 33)
            android.widget.Toast.makeText(ctx, "取件码已复制", android.widget.Toast.LENGTH_SHORT).show()
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(pkg.code, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary,
            modifier = Modifier.weight(1f).clickable(onClickLabel = "全屏显示取件码") { full = true }.padding(vertical = 6.dp))
        Text("复制", fontSize = 13.sp, color = colors.accent, modifier = Modifier.clip(RoundedCornerShape(8.dp))
            .background(colors.accentSoft).clickable { copyCode() }.padding(horizontal = 10.dp, vertical = 7.dp))
    }
    Text("${pkg.station} · 点码放大", fontSize = 11.sp, color = colors.textSecondary)
    if (full) Dialog(onDismissRequest = { full = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.White).systemBarsPadding().padding(18.dp),
            contentAlignment = Alignment.Center) {
            val size = minOf(100f, maxWidth.value / (pkg.code.length * 0.76f), maxHeight.value / 3f)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(pkg.station, color = Color.DarkGray, fontSize = 20.sp)
                Text(pkg.code, color = Color.Black, fontSize = size.sp, lineHeight = (size * 1.2f).sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { copyCode() }) { Text("复制取件码") }
                    Button(onClick = { full = false }) { Text("关闭") }
                }
            }
        }
    }
}

@Composable
internal fun TodayBoard(
    assignments: List<AssignmentEntity>, weather: WeatherInfo?, minutes: Int, free: Boolean,
    tomorrow: CourseEntity?, summer: Boolean, exam: ExamEntity?, onTab: (Int) -> Unit
) {
    val ctx = LocalContext.current
    val colors = LocalSnutColors.current
    var open by remember { mutableStateOf(false) }
    val todoVersion by TodoStore.version.collectAsState()
    val pickupVersion by PickupCodeHelper.version.collectAsState()
    val todos = remember(todoVersion) { TodoStore.getPending(ctx) }
    val pending = remember(assignments, minutes) {
        assignments.filter { !it.isSubmitted && (it.deadlineEpochMillis ?: Long.MAX_VALUE) > System.currentTimeMillis() }
            .sortedBy { it.deadlineEpochMillis ?: Long.MAX_VALUE }
    }
    var parcels by remember { mutableStateOf(0) }
    LaunchedEffect(pickupVersion, open, minutes / 15) {
        parcels = withContext(Dispatchers.IO) {
            if (PickupCodeHelper.hasSmsPermission(ctx)) runCatching { PickupCodeHelper.loadPendingPickups(ctx).size }.getOrDefault(0) else 0
        }
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { open = !open }
        .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (free) "无课日" else "今日看板", fontWeight = FontWeight.Bold, color = colors.accent, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text("作业 ${pending.size}   待办 ${todos.size}   快递 $parcels", fontSize = 12.sp, color = colors.textPrimary)
        Text(if (open) "  收起" else "  展开", fontSize = 11.sp, color = colors.textSecondary)
    }
    if (open) {
        Column(Modifier.fillMaxWidth().heightIn(max = 176.dp).verticalScroll(rememberScrollState())
            .clip(RoundedCornerShape(12.dp)).background(colors.surfaceMuted).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val greeting = when (minutes / 60) { in 5..10 -> "早上好"; in 11..13 -> "中午好"; in 14..17 -> "下午好"; else -> "晚上好" }
            val tip = when {
                weather == null -> "查看今天的安排"
                "雨" in weather.conditionText -> "出门带伞"
                weather.lowC <= 5 -> "早晚较冷，注意保暖"
                weather.highC >= 30 -> "午后较热，记得补水"
                else -> "体感温和，轻装出门"
            }
            Text("$greeting · $tip", fontSize = 13.sp, color = colors.textPrimary, fontWeight = FontWeight.Bold)
            @Composable fun link(tab: Int, label: String) {
                Text(label, color = colors.accent, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.fillMaxWidth().clickable { onTab(tab) }.padding(vertical = 3.dp))
            }
            if (exam != null) link(3, "考试 · ${exam.courseName}  ${exam.examTime}  ${exam.location}  ${exam.seatNumber}")
            pending.firstOrNull()?.let { link(1, "作业 · ${it.title}") }
            todos.firstOrNull()?.let { link(2, "待办 · ${it.title}") }
            if (parcels > 0) link(2, "快递 · $parcels 件待取，查看取件码")
            Text(if (tomorrow == null) "明天没有排课" else
                "明日首课 · ${SnutScheduleClock.slot(tomorrow.startSection, summer).startText}  ${tomorrow.name}  ${tomorrow.location}",
                fontSize = 12.sp, color = colors.textPrimary)
        }
    }
}

@Composable
internal fun LiveOptions(store: SessionStore, update: () -> Unit) {
    @Composable fun option(label: String, initial: Boolean, save: (Boolean) -> Unit) {
        var checked by remember { mutableStateOf(initial) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), fontSize = 13.sp, color = LocalSnutColors.current.textPrimary)
            Switch(checked, { checked = it; save(it); update() })
        }
    }
    option("考前 60 分钟倒计时", store.liveExams) { store.liveExams = it }
    option("作业截止前 30 分钟", store.liveHomework) { store.liveHomework = it }
    option("考试与作业优先于课程", store.liveDeadlineFirst) { store.liveDeadlineFirst = it }
}

@Composable
internal fun GroupPlanner(mine: List<CourseEntity>, friends: List<FriendSchedule>, active: String, week: Int, summer: Boolean) {
    val colors = LocalSnutColors.current
    var selected by remember(friends, active) {
        mutableStateOf(setOf(friends.firstOrNull { it.id == active }?.id ?: friends.first().id))
    }
    var open by remember { mutableStateOf(false) }
    val today = java.time.LocalDate.now()
    var offset by remember { mutableIntStateOf(0) }
    val date = today.plusDays(offset.toLong())
    val targetWeek = week + (today.dayOfWeek.value - 1 + offset) / 7
    val slots = remember(mine, friends, selected, targetWeek, date, summer) {
        FriendScheduleStore.computeJointFreeSlots(mine, friends.filter { it.id in selected }.flatMap { it.courses },
            targetWeek, date.dayOfWeek.value, summer)
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.accentSoft).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("共同空档 · 我和 ${selected.size} 位好友    " + if (open) "收起" else "展开",
            modifier = Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 5.dp),
            color = colors.accent, fontWeight = FontWeight.Bold)
        if (open) {
            val context = LocalContext.current
            val current = friends.firstOrNull { it.id == active } ?: friends.first()
            var tint by remember(current.id) { mutableIntStateOf(friendTintIndex(context, current.id)) }
            Text("${current.name} 的叠加颜色 · 桌面好友课表跟随当前好友", fontSize = 12.sp, color = colors.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                friendPalette.forEachIndexed { index, color ->
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).background(color).clickable {
                        tint = index
                        context.getSharedPreferences("friend_tints", 0).edit().putInt(current.id, index).apply()
                    }, contentAlignment = Alignment.Center) {
                        if (tint == index) Text("✓", color = Color.White)
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                friends.forEach { f ->
                    FilterChip(selected = f.id in selected, onClick = {
                        if (f.id !in selected) selected = selected + f.id
                        else if (selected.size > 1) selected = selected - f.id
                    }, label = { Text(f.name) })
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0..6) {
                    val d = today.plusDays(i.toLong())
                    FilterChip(selected = offset == i, onClick = { offset = i },
                        label = { Text(if (i == 0) "今天" else "${d.monthValue}/${d.dayOfMonth}") })
                }
            }
            Text("共同空课 · 第${targetWeek}周", color = colors.textSecondary, fontSize = 12.sp)
            if (slots.isEmpty()) Text("没有连续两节的共同空档", color = colors.textPrimary)
            val now = java.time.LocalTime.now()
            slots.forEach {
                val passed = offset == 0 && SnutScheduleClock.slot(it.endSection, summer).endMinutesOfDay <= now.hour * 60 + now.minute
                val idea = if (passed) "已结束" else when (it.startSection) { 3 -> "午饭前碰面"; 7 -> "一起吃晚饭"; else -> "一起自习" }
                Text("${it.timeRange}   ·   $idea", color = colors.textPrimary, fontSize = 13.sp)
            }
        }
    }
}

private val friendPalette = listOf(Color(0xFFBE185D), Color(0xFF0369A1), Color(0xFF057A55), Color(0xFF7040B5), Color(0xFFAC530A))
private fun friendTintIndex(context: Context, id: String) =
    context.getSharedPreferences("friend_tints", 0).getInt(id, 0).coerceIn(friendPalette.indices)
internal fun friendTint(context: Context, id: String, dark: Boolean) =
    androidx.compose.ui.graphics.lerp(friendPalette[friendTintIndex(context, id)], Color.White, if (dark) 0.45f else 0f)
