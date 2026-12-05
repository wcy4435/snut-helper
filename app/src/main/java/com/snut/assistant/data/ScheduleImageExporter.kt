package com.snut.assistant.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Pure Android Canvas off-screen HD timetable poster renderer & MediaStore gallery exporter.
 * Zero external dependencies, works on Android 8–16 without extra storage permissions on API 29+.
 */
object ScheduleImageExporter {

    private val paletteBg = intArrayOf(
        0xFFE0ECFF.toInt(),
        0xFFEDE9FE.toInt(),
        0xFFDCFCE7.toInt(),
        0xFFFEF3C7.toInt(),
        0xFFE0F2FE.toInt(),
        0xFFFFE4E6.toInt(),
        0xFFCCFBF1.toInt()
    )

    private val paletteFg = intArrayOf(
        0xFF1E3A8A.toInt(),
        0xFF4C1D95.toInt(),
        0xFF14532D.toInt(),
        0xFF92400E.toInt(),
        0xFF0C4A6E.toInt(),
        0xFF9F1239.toInt(),
        0xFF115E59.toInt()
    )

    fun exportWeekScheduleToGallery(
        context: Context,
        courses: List<CourseEntity>,
        displayWeek: Int,
        currentTeachingWeek: Int,
        isSummerSchedule: Boolean,
        showWeekend: Boolean,
        bgImagePath: String = "",
        cardAlpha: Float = 0.92f,
        allWeeks: Boolean = false
    ): Result<String> = runCatching {
        val visibleCourses = if (allWeeks) courses else courses.filter { WeekUtils.isCourseActiveInWeek(it.weeksText, displayWeek) }
        val dayCount = if (showWeekend || visibleCourses.any { it.dayOfWeek >= 6 }) 7 else 5

        val width = 1440
        val headerH = 210
        val dayHeaderH = 96
        val slotH = 146
        val slotCount = 10
        val footerH = 88
        val padX = 28f
        val timeColW = 112f
        val height = headerH + dayHeaderH + slotH * slotCount + footerH

        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // 1. Background (soft off-white or user custom wallpaper)
        canvas.drawColor(0xFFF4F7FB.toInt())
        if (bgImagePath.isNotBlank()) {
            val f = File(bgImagePath)
            if (f.exists()) {
                val bgBmp = runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
                if (bgBmp != null) {
                    val scale = maxOf(width.toFloat() / bgBmp.width, height.toFloat() / bgBmp.height)
                    val drawW = (bgBmp.width * scale).toInt()
                    val drawH = (bgBmp.height * scale).toInt()
                    val left = (width - drawW) / 2
                    val top = (height - drawH) / 2
                    canvas.drawBitmap(bgBmp, null, Rect(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
                    // Subtle veil so text stays crystal clear
                    val veilPaint = Paint().apply { color = Color.argb(145, 248, 250, 252) }
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), veilPaint)
                    bgBmp.recycle()
                }
            }
        }

        // 2. Top Header
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF475569.toInt()
            textSize = 28f
        }
        val seasonLabel = if (isSummerSchedule) "夏季作息（南校区）" else "冬季作息（北校区全年）"
        val headerTitle = if (allWeeks) "陕理工助手 · 全学期总课表" else "陕理工助手 · 第 $displayWeek 周课表"
        canvas.drawText(headerTitle, padX + 12f, 98f, titlePaint)
        canvas.drawText(
            "$seasonLabel  ·  共 ${visibleCourses.size} 门课程  ·  生成于 ${SimpleDateFormat("yyyy/MM/dd", Locale.CHINA).format(Date())}",
            padX + 12f,
            152f,
            subPaint
        )

        // 3. Day Headers with exact dates
        val gridLeft = padX + timeColW
        val gridW = width - padX - gridLeft
        val colW = gridW / dayCount
        val dayLabels = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        val weekMonday = Calendar.getInstance().apply {
            val dow = get(Calendar.DAY_OF_WEEK)
            val diffToMon = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
            add(Calendar.DAY_OF_YEAR, diffToMon + (displayWeek - currentTeachingWeek) * 7)
        }

        val dayTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF0F172A.toInt()
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val dayDatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF64748B.toInt()
            textSize = 23f
            textAlign = Paint.Align.CENTER
        }
        val headerCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 255, 255, 255)
        }
        for (d in 0 until dayCount) {
            val cx = gridLeft + d * colW + colW / 2f
            val rect = RectF(gridLeft + d * colW + 5f, headerH + 6f, gridLeft + (d + 1) * colW - 5f, headerH + dayHeaderH - 8f)
            canvas.drawRoundRect(rect, 18f, 18f, headerCardPaint)
            val cal = (weekMonday.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, d) }
            val dateStr = "${cal.get(Calendar.MONTH) + 1}/${cal.get(Calendar.DAY_OF_MONTH)}"
            canvas.drawText(dayLabels[d], cx, headerH + 44f, dayTitlePaint)
            canvas.drawText(dateStr, cx, headerH + 76f, dayDatePaint)
        }

        // 4. Grid lines & Time column
        val gridTop = (headerH + dayHeaderH).toFloat()
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x2294A3B8
            strokeWidth = 2f
        }
        val slotNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E293B.toInt()
            textSize = 27f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val slotTimePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF64748B.toInt()
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        for (s in 1..slotCount) {
            val y = gridTop + (s - 1) * slotH
            canvas.drawLine(padX, y, width - padX, y, linePaint)
            val cx = padX + timeColW / 2f
            canvas.drawText("$s", cx, y + 52f, slotNumPaint)
            val slotInfo = SnutScheduleClock.slot(s, isSummerSchedule)
            canvas.drawText(slotInfo.startText, cx, y + 84f, slotTimePaint)
            canvas.drawText(slotInfo.endText, cx, y + 112f, slotTimePaint)
        }
        canvas.drawLine(padX, gridTop + slotCount * slotH, width - padX, gridTop + slotCount * slotH, linePaint)

        // 5. Course Blocks
        val alphaInt = (cardAlpha.coerceIn(0.4f, 1.0f) * 255).toInt()
        for (c in visibleCourses) {
            val dIdx = (c.dayOfWeek - 1).coerceIn(0, dayCount - 1)
            val startS = c.startSection.coerceIn(1, slotCount)
            val endS = c.endSection.coerceIn(startS, slotCount)
            val left = gridLeft + dIdx * colW + 6f
            val right = gridLeft + (dIdx + 1) * colW - 6f
            val top = gridTop + (startS - 1) * slotH + 6f
            val bottom = gridTop + endS * slotH - 6f

            val colorIdx = (kotlin.math.abs(c.name.hashCode())) % paletteBg.size
            val bgColor = paletteBg[colorIdx]
            val fgColor = paletteFg[colorIdx]

            val blockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alphaInt, Color.red(bgColor), Color.green(bgColor), Color.blue(bgColor))
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, Color.red(fgColor), Color.green(fgColor), Color.blue(fgColor))
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
            val rect = RectF(left, top, right, bottom)
            canvas.drawRoundRect(rect, 22f, 22f, blockPaint)
            canvas.drawRoundRect(rect, 22f, 22f, borderPaint)

            val textW = (right - left - 20f).toInt().coerceAtLeast(40)
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fgColor
                textSize = if (dayCount == 7) 23f else 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val detailStr = buildString {
                append(c.name)
                if (c.location.isNotBlank()) append("\n@${c.location}")
                if (c.teacher.isNotBlank()) append("\n${c.teacher}")
                if (allWeeks && c.weeksText.isNotBlank()) append("\n${c.weeksText}")
            }
            val layout = StaticLayout.Builder.obtain(detailStr, 0, detailStr.length, textPaint, textW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.0f)
                .setIncludePad(false)
                .build()
            canvas.save()
            canvas.clipRect(left + 8f, top + 10f, right - 8f, bottom - 8f)
            canvas.translate(left + 10f, top + 12f)
            layout.draw(canvas)
            canvas.restore()
        }

        // 6. Footer Watermark
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF64748B.toInt()
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("由「陕理工助手」生成 · 免费开源 · dl.cyw.skin · @github/wcy4435", width / 2f, height - 34f, footPaint)

        // 7. Save to System Gallery via MediaStore
        val fileName = "SnutSchedule_W${displayWeek}_${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SnutHelper")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("无法创建相册图片")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: error("写入图片失败")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SnutHelper")
            dir.mkdirs()
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
        bmp.recycle()
        "已保存到系统相册 Pictures/SnutHelper/$fileName"
    }
}
