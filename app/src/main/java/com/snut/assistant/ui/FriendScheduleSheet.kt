package com.snut.assistant.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.FriendSchedule
import com.snut.assistant.data.FriendScheduleStore
import com.snut.assistant.data.ScheduleShareCodec
import java.util.Calendar

@Composable
fun FriendScheduleSheet(
    myCourses: List<CourseEntity>,
    friends: List<FriendSchedule>,
    activeFriendId: String,
    overlayEnabled: Boolean,
    viewingFriendOnly: Boolean,
    currentWeek: Int,
    isSummerSchedule: Boolean,
    onSelectFriend: (String) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onToggleViewFriendOnly: (Boolean) -> Unit,
    onFriendsChanged: (List<FriendSchedule>) -> Unit,
    onOpenLunchPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snut = LocalSnutColors.current

    var showImportForm by remember { mutableStateOf(friends.isEmpty()) }
    var showQrDialog by remember { mutableStateOf(false) }
    var friendName by remember { mutableStateOf("") }
    var friendEmoji by remember { mutableStateOf("💕") }
    var shareCodeInput by remember { mutableStateOf("") }
    val emojiOptions = remember { listOf("💕", "🤝", "🧸", "🐱", "⚡", "🎓") }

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
    val activeFriend = remember(friends, activeFriendId) {
        friends.firstOrNull { it.id == activeFriendId } ?: friends.firstOrNull()
    }
    val jointFreeToday = remember(myCourses, activeFriend, currentWeek, todayIso, isSummerSchedule) {
        if (activeFriend == null) emptyList()
        else FriendScheduleStore.computeJointFreeSlots(
            myCourses = myCourses,
            friendCourses = activeFriend.courses,
            week = currentWeek,
            dayOfWeek = todayIso,
            isSummer = isSummerSchedule
        )
    }

    if (showQrDialog) {
        QrScheduleTransferDialog(
            myCourses = myCourses,
            onReceivedFriendSchedule = { name, emoji, receivedCourses ->
                val saved = FriendScheduleStore.upsert(
                    context = context,
                    name = name,
                    emoji = emoji,
                    courses = receivedCourses
                )
                val updated = FriendScheduleStore.getAll(context)
                onFriendsChanged(updated)
                onSelectFriend(saved.id)
            },
            onDismiss = { showQrDialog = false }
        )
    }

    SnutSheetDialog(
        title = "好友 / 对象 / 室友课表",
        subtitle = "随时看 TA 此刻有没有课 · 同屏叠加找共同空档",
        iconEmoji = "💕",
        iconTint = Color(0xFFF43F5E),
        maxHeightFraction = 0.88f,
        scrollable = false,
        onDismiss = onDismiss
    ) {
        // Flagship Primary Action: QR Code Face-to-Face Transfer
        Surface(
            color = snut.accent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)).clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showQrDialog = true
                }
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
                            text = "二维码面对面传课表",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (snut.isDark) Color(0xFF082F49) else Color.White
                        )
                        Text(
                            text = "亮码秒扫 / 相册选图识别 · 零流量全机型通用",
                            fontSize = 11.sp,
                            color = (if (snut.isDark) Color(0xFF082F49) else Color.White).copy(alpha = 0.85f)
                        )
                    }
                }
                Text(
                    text = "去传 →",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (snut.isDark) Color(0xFF082F49) else Color.White
                )
            }
        }

        // Shrunk secondary text-code actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = snut.surfaceMuted,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp)).clickable {
                        if (myCourses.isEmpty()) {
                            Toast.makeText(context, "你还没有导入自己的课表哦", Toast.LENGTH_SHORT).show()
                        } else {
                            val code = ScheduleShareCodec.encodeToShareMessage(myCourses)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("snut_schedule_code", code))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            Toast.makeText(context, "已复制我的课表口令", Toast.LENGTH_SHORT).show()
                        }
                    }
            ) {
                Text(
                    text = "📋 复制口令",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = snut.textSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
            Surface(
                color = if (showImportForm) snut.accentSoft else snut.surfaceMuted,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp)).clickable { showImportForm = !showImportForm }
            ) {
                Text(
                    text = if (showImportForm) "收起口令导入 ▲" else "📥 用口令导入 ▾",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (showImportForm) snut.accent else snut.textSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (friends.isNotEmpty()) {
                item(key = "joint-planner") {
                    com.snut.assistant.GroupPlanner(myCourses, friends, activeFriendId, currentWeek, isSummerSchedule)
                }
            }
                        if (showImportForm) {
                            item {
                                Surface(
                                    color = snut.surfaceSubtle,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(0.7.dp, snut.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "导入 TA 的课表口令",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = snut.textPrimary
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            emojiOptions.forEach { emo ->
                                                val sel = friendEmoji == emo
                                                Surface(
                                                    color = if (sel) snut.accentSoft else snut.cardBg,
                                                    shape = CircleShape,
                                                    border = BorderStroke(if (sel) 1.2.dp else 0.6.dp, if (sel) snut.accent else snut.cardBorder),
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape).clickable { friendEmoji = emo }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(emo, fontSize = 15.sp)
                                                    }
                                                }
                                            }
                                        }
                                        OutlinedTextField(
                                            value = friendName,
                                            onValueChange = { friendName = it.take(12) },
                                            label = { Text("备注昵称（如：对象、室友小王）", fontSize = 12.sp) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = shareCodeInput,
                                            onValueChange = { shareCodeInput = it },
                                            label = { Text("粘贴 SNUT1: 开头的课表口令", fontSize = 12.sp) },
                                            maxLines = 3,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                                    if (text.isNotBlank()) shareCodeInput = text
                                                    else Toast.makeText(context, "剪贴板为空", Toast.LENGTH_SHORT).show()
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("粘贴剪贴板", fontSize = 12.sp)
                                            }
                                            Button(
                                                onClick = {
                                                    val decoded = ScheduleShareCodec.decodeFromText(shareCodeInput).getOrNull()
                                                    if (decoded == null || decoded.isEmpty()) {
                                                        Toast.makeText(context, "口令格式不正确，请确认完整复制了 SNUT1: 口令", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        val saved = FriendScheduleStore.upsert(
                                                            context = context,
                                                            name = friendName.ifBlank { "TA" },
                                                            emoji = friendEmoji,
                                                            courses = decoded
                                                        )
                                                        val updated = FriendScheduleStore.getAll(context)
                                                        onFriendsChanged(updated)
                                                        onSelectFriend(saved.id)
                                                        friendName = ""
                                                        shareCodeInput = ""
                                                        showImportForm = false
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        Toast.makeText(context, "已导入 ${saved.name} 的 ${decoded.size} 门课程", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = snut.accent),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("确认导入", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (activeFriend != null) {
                            item {
                                Surface(
                                    color = snut.accentSoft.copy(alpha = if (snut.isDark) 0.35f else 0.7f),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(0.7.dp, snut.accent.copy(alpha = 0.25f)),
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
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "同屏叠加 ${activeFriend.emoji} ${activeFriend.name} 的课表",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = snut.textPrimary
                                                )
                                                Text(
                                                    text = "在你的课表空白格中用淡色标出 TA 的课程",
                                                    fontSize = 11.sp,
                                                    color = snut.textSecondary
                                                )
                                            }
                                            Switch(
                                                checked = overlayEnabled,
                                                onCheckedChange = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onToggleOverlay(it)
                                                    if (it && viewingFriendOnly) onToggleViewFriendOnly(false)
                                                }
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "单独浏览 ${activeFriend.name} 的完整课表",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = snut.textPrimary
                                                )
                                                Text(
                                                    text = "临时把整个网格切换为 TA 的课表视角",
                                                    fontSize = 11.sp,
                                                    color = snut.textSecondary
                                                )
                                            }
                                            Switch(
                                                checked = viewingFriendOnly,
                                                onCheckedChange = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onToggleViewFriendOnly(it)
                                                    if (it && overlayEnabled) onToggleOverlay(false)
                                                }
                                            )
                                        }

                                        // Joint free slots today
                                        Text(
                                            text = "✨ 今天你和 ${activeFriend.name} 的共同空课",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = snut.accent
                                        )
                                        if (jointFreeToday.isEmpty()) {
                                            Text(
                                                text = "今天双方课程排得比较满，暂无整大节共同空档",
                                                fontSize = 11.5.sp,
                                                color = snut.textSecondary
                                            )
                                        } else {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                jointFreeToday.chunked(2).forEach { rowSlots ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        rowSlots.forEach { slot ->
                                                            Surface(
                                                                color = snut.cardBg,
                                                                shape = RoundedCornerShape(10.dp),
                                                                border = BorderStroke(0.6.dp, snut.accent.copy(alpha = 0.35f)),
                                                                modifier = Modifier.weight(1f)
                                                            ) {
                                                                Text(
                                                                    text = "${slot.label} · ${slot.timeRange}",
                                                                    fontSize = 10.5.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = snut.textPrimary,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                                )
                                                            }
                                                        }
                                                        if (rowSlots.size == 1) {
                                                            Spacer(modifier = Modifier.weight(1f))
                                                        }
                                                    }
                                                }
                                            }
                                            Surface(
                                                color = Color(0xFF10B981).copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp)).clickable {
                                                        onDismiss()
                                                        onOpenLunchPicker()
                                                    }
                                            ) {
                                                Text(
                                                    text = "🍜 有共同空档！点此随机决定「今天和 TA 吃什么」 →",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF059669),
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (friends.isNotEmpty()) {
                            item {
                                Text(
                                    text = "已保存的课表（${friends.size}）",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = snut.textSecondary
                                )
                            }
                            items(friends, key = { it.id }) { friend ->
                                val isSelected = activeFriend?.id == friend.id
                                val live = remember(friend, currentWeek, isSummerSchedule) {
                                    FriendScheduleStore.computeLiveStatus(friend, currentWeek, isSummerSchedule)
                                }
                                Surface(
                                    color = if (isSelected) snut.accentSoft.copy(alpha = 0.45f) else snut.surfaceSubtle,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        if (isSelected) 1.2.dp else 0.6.dp,
                                        if (isSelected) snut.accent else snut.cardBorder
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp)).clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectFriend(friend.id)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(snut.cardBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(friend.emoji, fontSize = 18.sp)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = friend.name,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = snut.textPrimary
                                                )
                                                Surface(
                                                    color = if (live.isFreeNow) Color(0xFF10B981).copy(alpha = 0.14f)
                                                    else Color(0xFFF43F5E).copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = if (live.isFreeNow) "此刻没课" else "上课中",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (live.isFreeNow) Color(0xFF059669) else Color(0xFFE11D48),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = live.detail,
                                                fontSize = 11.5.sp,
                                                color = snut.textSecondary
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                FriendScheduleStore.delete(context, friend.id)
                                                val updated = FriendScheduleStore.getAll(context)
                                                onFriendsChanged(updated)
                                                if (activeFriendId == friend.id) {
                                                    onSelectFriend(updated.firstOrNull()?.id.orEmpty())
                                                    if (updated.isEmpty()) {
                                                        onToggleOverlay(false)
                                                        onToggleViewFriendOnly(false)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "删除",
                                                tint = snut.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
    }
}
