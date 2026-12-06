package com.snut.assistant.data

import android.util.Base64
import org.json.JSONArray
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * 零服务器、纯离线课表口令编解码器（Gzip + Base64URL）：
 * 不依赖 ECS 或任何第三方服务器，点对点通过微信/QQ口令直接分享与导入整学期课表。
 */
object ScheduleShareCodec {
    private const val PREFIX = "\$SNUT1:"
    private const val SUFFIX = "\$"
    private const val MAX_DECOMPRESSED_BYTES = 1024 * 1024 // 1 MB
    private const val MAX_COURSES = 500

    fun encodeToShareMessage(courses: List<CourseEntity>): String {
        val token = encodeToken(courses)
        return "【陕理工助手课表口令】复制整段内容，打开「陕理工助手」→ 设置/课表 → 口令导入课表即可一键导入（共 ${courses.size} 门课）：\n$token"
    }

    fun encodeToken(courses: List<CourseEntity>): String {
        val arr = JSONArray()
        for (c in courses) {
            val row = JSONArray()
            row.put(c.name.trim())
            row.put(c.teacher.trim())
            row.put(c.location.trim())
            row.put(c.dayOfWeek)
            row.put(c.startSection)
            row.put(c.endSection)
            row.put(c.weeksText.trim())
            arr.put(row)
        }
        val rawBytes = arr.toString().toByteArray(Charsets.UTF_8)
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(rawBytes) }
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return "$PREFIX$b64$SUFFIX"
    }

    fun decodeFromText(rawText: String): Result<List<CourseEntity>> = runCatching {
        val match = Regex("\\\$SNUT1:([A-Za-z0-9_\\-]+)\\\$").find(rawText.replace(Regex("\\s+"), ""))
            ?: throw IllegalArgumentException("未识别到有效的课表口令（需包含 \$SNUT1:...\$）")
        val b64 = match.groupValues[1]
        val gzBytes = Base64.decode(b64, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val jsonStr = GZIPInputStream(ByteArrayInputStream(gzBytes)).use { gzis ->
            val outBuf = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0
            while (true) {
                val read = gzis.read(chunk)
                if (read < 0) break
                total += read
                if (total > MAX_DECOMPRESSED_BYTES) {
                    throw IllegalArgumentException("课表口令解压体积超过 1MB 上限，已拒绝解析")
                }
                outBuf.write(chunk, 0, read)
            }
            outBuf.toString(Charsets.UTF_8.name())
        }
        val arr = JSONArray(jsonStr)
        if (arr.length() > MAX_COURSES) {
            throw IllegalArgumentException("课表口令包含课程条数超过上限（$MAX_COURSES），已拒绝导入")
        }
        val out = mutableListOf<CourseEntity>()
        for (i in 0 until arr.length()) {
            val row = arr.optJSONArray(i) ?: continue
            val name = row.optString(0).trim()
            if (name.isBlank()) continue
            val teacher = row.optString(1).trim()
            val location = row.optString(2).trim()
            val day = row.optInt(3, 1).coerceIn(1, 7)
            val start = row.optInt(4, 1).coerceIn(1, 12)
            val end = row.optInt(5, start).coerceIn(start, 12)
            val weeks = row.optString(6).trim().ifBlank { "1-16周" }
            out.add(
                CourseEntity(
                    name = name,
                    teacher = teacher,
                    location = location,
                    dayOfWeek = day,
                    startSection = start,
                    endSection = end,
                    weeksText = weeks
                )
            )
        }
        if (out.isEmpty()) throw IllegalArgumentException("口令中不包含有效课程数据")
        out
    }
}
