package com.snut.assistant.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.snut.assistant.data.CourseEntity
import com.snut.assistant.data.ScheduleShareCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PortraitCaptureActivity : CaptureActivity()

@Composable
fun QrScheduleTransferDialog(
    myCourses: List<CourseEntity>,
    onReceivedFriendSchedule: (name: String, emoji: String, courses: List<CourseEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snut = LocalSnutColors.current
    val scope = rememberCoroutineScope()

    // 0 = Show my QR, 1 = Scan / Album decode TA's QR
    var mode by remember { mutableIntStateOf(if (myCourses.isNotEmpty()) 0 else 1) }
    var scannedCourses by remember { mutableStateOf<List<CourseEntity>?>(null) }
    var friendName by remember { mutableStateOf("") }
    var friendEmoji by remember { mutableStateOf("💕") }
    var scanError by remember { mutableStateOf<String?>(null) }
    val emojiOptions = remember { listOf("💕", "🤝", "🧸", "🐱", "⚡", "🎓") }

    val myQrBitmap = remember(myCourses) {
        if (myCourses.isEmpty()) null
        else runCatching {
            val st = com.snut.assistant.data.SessionStore(context)
            val token = ScheduleShareCodec.encodeToken(
                courses = myCourses,
                currentTeachingWeek = st.currentTeachingWeek,
                semesterStartMondayMillis = st.semesterStartMondayMillis
            )
            generateQrBitmap(token, 720)
        }.getOrNull()
    }

    fun handleDecodedText(raw: String) {
        val decoded = ScheduleShareCodec.decodePayloadFromText(raw)
        decoded.onSuccess { payload ->
            if (payload.courses.isEmpty()) {
                scanError = "二维码中未包含有效课程"
            } else {
                ScheduleShareCodec.applyTeachingWeekIfPresent(context, payload, forceOverwrite = false)
                scanError = null
                scannedCourses = payload.courses
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }.onFailure { err ->
            scanError = err.message ?: "未识别到陕理工助手课表二维码"
        }
    }

    val cameraScanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            mode = 1
            handleDecodedText(contents)
        }
    }

    val albumPickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) { decodeQrFromImageUri(context, uri) }
                if (text != null) {
                    mode = 1
                    handleDecodedText(text)
                } else {
                    scanError = "未在所选图片中识别到清晰的课表二维码"
                }
            }
        }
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
                shadowElevation = 18.dp,
                border = if (snut.isDark) BorderStroke(0.6.dp, snut.cardBorder) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(snut.divider)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "📷 二维码面对面传课表",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = snut.textPrimary
                            )
                            Text(
                                text = "零流量 · 全机型通用 · 扫码或相册选图秒导好友课表",
                                fontSize = 11.sp,
                                color = snut.textSecondary
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "关闭", tint = snut.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Mode tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(snut.surfaceMuted)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("📤 我的课表二维码", "📷 扫一扫导入 TA").forEachIndexed { idx, label ->
                            val selected = mode == idx
                            Surface(
                                color = if (selected) snut.cardBg else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp)).clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        mode = idx
                                    }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) snut.accent else snut.textSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    if (mode == 0) {
                        if (myQrBitmap != null) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(20.dp),
                                shadowElevation = 4.dp,
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Image(
                                        bitmap = myQrBitmap.asImageBitmap(),
                                        contentDescription = "我的课表二维码",
                                        modifier = Modifier.size(220.dp)
                                    )
                                    Text(
                                        text = "共包含 ${myCourses.size} 门课程 · 让 TA 用陕理工助手扫一扫",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF475569)
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            saveQrBitmapToGallery(context, myQrBitmap)
                                        }
                                        Toast.makeText(
                                            context,
                                            if (ok) "已保存课表二维码到相册，可直接发给好友识别" else "保存失败，请重试",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = snut.accent),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("💾 保存二维码图片发给好友", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        } else {
                            Text(
                                text = "你还没有导入自己的课表，请先导入教务课表后再生成二维码",
                                fontSize = 12.5.sp,
                                color = snut.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 28.dp)
                            )
                        }
                    } else {
                        if (scannedCourses == null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    scanError = null
                                    val opts = ScanOptions().apply {
                                        setCaptureActivity(PortraitCaptureActivity::class.java)
                                        setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                        setPrompt("将取景框对准 TA 的陕理工助手课表二维码")
                                        setBeepEnabled(true)
                                        setOrientationLocked(true)
                                    }
                                    cameraScanLauncher.launch(opts)
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = snut.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("📷 打开相机面对面扫码", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            OutlinedButton(
                                onClick = {
                                    scanError = null
                                    albumPickLauncher.launch("image/*")
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                            ) {
                                Text("🖼️ 从相册选择二维码图片识别", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (scanError != null) {
                                Text(
                                    text = "⚠️ $scanError",
                                    fontSize = 12.sp,
                                    color = Color(0xFFE11D48),
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        } else {
                            val list = scannedCourses!!
                            Surface(
                                color = snut.surfaceSubtle,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(0.8.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "✅ 已成功识别 ${list.size} 门课程！请给 TA 设置备注：",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF059669)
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
                                                    .size(34.dp)
                                                    .clip(CircleShape).clickable { friendEmoji = emo }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(emo, fontSize = 16.sp)
                                                }
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = friendName,
                                        onValueChange = { friendName = it.take(12) },
                                        label = { Text("备注昵称（如：对象、室友小李）", fontSize = 12.sp) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { scannedCourses = null },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("重扫", fontSize = 12.5.sp)
                                        }
                                        Button(
                                            onClick = {
                                                val finalName = friendName.trim().ifBlank { "TA" }
                                                onReceivedFriendSchedule(finalName, friendEmoji, list)
                                                Toast.makeText(context, "已保存「$finalName」的 ${list.size} 门课程", Toast.LENGTH_SHORT).show()
                                                onDismiss()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                            modifier = Modifier.weight(2f)
                                        ) {
                                            Text("保存为好友课表", fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("关闭", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

private fun generateQrBitmap(content: String, sizePx: Int): Bitmap {
    val hints = mapOf(
        EncodeHintType.CHARACTER_SET to "UTF-8",
        EncodeHintType.MARGIN to 2,
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
    )
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val pixels = IntArray(sizePx * sizePx)
    for (y in 0 until sizePx) {
        val offset = y * sizePx
        for (x in 0 until sizePx) {
            pixels[offset + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
    }
}

private fun decodeQrFromImageUri(context: Context, uri: Uri): String? {
    return runCatching {
        val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null
        val maxDim = 1280
        val scaled = if (bmp.width > maxDim || bmp.height > maxDim) {
            val scale = maxDim.toFloat() / maxOf(bmp.width, bmp.height)
            Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
        } else bmp
        val w = scaled.width
        val h = scaled.height
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        val binary = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)
        )
        MultiFormatReader().decode(binary, hints).text
    }.getOrNull()
}

private fun saveQrBitmapToGallery(context: Context, bmp: Bitmap): Boolean {
    return runCatching {
        val fileName = "SnutHelper_QR_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SnutHelper")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SnutHelper").apply { mkdirs() }
            FileOutputStream(File(dir, fileName)).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        }
        true
    }.getOrDefault(false)
}
