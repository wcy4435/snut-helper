package com.snut.assistant.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

data class FriendSchedule(
    val id: String,
    val name: String,
    val emoji: String = "💕",
    val courses: List<CourseEntity>,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class FriendLiveStatus(
    val isInClass: Boolean,
    val isFreeNow: Boolean,
    val headline: String,
    val detail: String
)

data class JointFreeSlot(
    val label: String,
    val startSection: Int,
    val endSection: Int,
    val timeRange: String
)

/**
 * Local storage & live status helper for Friend / Partner / Roommate schedules.
 * Reuses existing CourseEntity + ScheduleShareCodec with zero cloud dependency.
 */
object FriendScheduleStore {
    private const val PREF_NAME = "snut_friend_schedules"
    private const val KEY_LIST_JSON = "friend_schedules_json_v1"

    fun getAll(context: Context): List<FriendSchedule> {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_LIST_JSON, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<FriendSchedule>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { continue }
                val name = obj.optString("name").ifBlank { "好友" }
                val emoji = obj.optString("emoji").ifBlank { "💕" }
                val updatedAt = obj.optLong("updatedAt", 0L)
                val coursesArr = obj.optJSONArray("courses") ?: JSONArray()
                val courses = mutableListOf<CourseEntity>()
                for (j in 0 until coursesArr.length()) {
                    val c = coursesArr.optJSONObject(j) ?: continue
                    val cname = c.optString("n").trim()
                    if (cname.isBlank()) continue
                    courses += CourseEntity(
                        id = (i * 1000L + j + 1L),
                        name = cname,
                        teacher = c.optString("t", ""),
                        location = c.optString("l", ""),
                        dayOfWeek = c.optInt("d", 1).coerceIn(1, 7),
                        startSection = c.optInt("s", 1).coerceIn(1, 12),
                        endSection = c.optInt("e", 2).coerceIn(1, 12),
                        weeksText = c.optString("w", "全学期").ifBlank { "全学期" }
                    )
                }
                list += FriendSchedule(id = id, name = name, emoji = emoji, courses = courses, updatedAtMillis = updatedAt)
            }
            list
        }.getOrDefault(emptyList())
    }

    fun saveAll(context: Context, list: List<FriendSchedule>) {
        val arr = JSONArray()
        list.take(10).forEach { friend ->
            val coursesArr = JSONArray()
            friend.courses.forEach { c ->
                coursesArr.put(
                    JSONObject().apply {
                        put("n", c.name)
                        if (c.teacher.isNotBlank()) put("t", c.teacher)
                        if (c.location.isNotBlank()) put("l", c.location)
                        put("d", c.dayOfWeek)
                        put("s", c.startSection)
                        put("e", c.endSection)
                        put("w", c.weeksText)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", friend.id)
                    put("name", friend.name)
                    put("emoji", friend.emoji)
                    put("updatedAt", friend.updatedAtMillis)
                    put("courses", coursesArr)
                }
            )
        }
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LIST_JSON, arr.toString()).apply()
    }

    fun upsert(context: Context, name: String, emoji: String, courses: List<CourseEntity>, existingId: String? = null): FriendSchedule {
        val all = getAll(context).toMutableList()
        val id = existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val item = FriendSchedule(
            id = id,
            name = name.trim().ifBlank { "TA" },
            emoji = emoji.ifBlank { "💕" },
            courses = courses,
            updatedAtMillis = System.currentTimeMillis()
        )
        val idx = all.indexOfFirst { it.id == id }
        if (idx >= 0) all[idx] = item else all.add(0, item)
        saveAll(context, all)
        return item
    }

    fun delete(context: Context, id: String) {
        val filtered = getAll(context).filterNot { it.id == id }
        saveAll(context, filtered)
    }

    fun exportRawJson(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LIST_JSON, "[]").orEmpty().ifBlank { "[]" }
    }

    fun importRawJson(context: Context, json: String) {
        runCatching {
            JSONArray(json)
            val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_LIST_JSON, json).apply()
        }
    }

    fun computeLiveStatus(
        friend: FriendSchedule,
        currentWeek: Int,
        isSummer: Boolean,
        now: Calendar = Calendar.getInstance()
    ): FriendLiveStatus {
        val todayIso = when (now.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val todayCourses = friend.courses
            .filter { it.dayOfWeek == todayIso && WeekUtils.isCourseActiveInWeek(it.weeksText, currentWeek) }
            .sortedBy { it.startSection }

        // Currently in class?
        for (c in todayCourses) {
            val s = SnutScheduleClock.slot(c.startSection, isSummer)
            val e = SnutScheduleClock.slot(c.endSection, isSummer)
            if (nowMin in s.startMinutesOfDay..e.endMinutesOfDay) {
                val left = (e.endMinutesOfDay - nowMin).coerceAtLeast(1)
                val loc = c.location.ifBlank { "教室未标" }
                return FriendLiveStatus(
                    isInClass = true,
                    isFreeNow = false,
                    headline = "${friend.name} 正在上课 · 还有 ${left} 分钟下课",
                    detail = "《${c.name}》· $loc（${e.endText} 下课）"
                )
            }
        }

        // Next upcoming class today?
        val next = todayCourses.firstOrNull { c ->
            SnutScheduleClock.slot(c.startSection, isSummer).startMinutesOfDay > nowMin
        }
        if (next != null) {
            val s = SnutScheduleClock.slot(next.startSection, isSummer)
            val wait = s.startMinutesOfDay - nowMin
            val loc = next.location.ifBlank { "教室未标" }
            return if (wait <= 45) {
                FriendLiveStatus(
                    isInClass = false,
                    isFreeNow = true,
                    headline = "${friend.name} ${wait} 分钟后上课",
                    detail = "${s.startText} 《${next.name}》· $loc"
                )
            } else {
                FriendLiveStatus(
                    isInClass = false,
                    isFreeNow = true,
                    headline = "${friend.name} 现在没课",
                    detail = "下节 ${s.startText} 《${next.name}》· $loc"
                )
            }
        }

        return FriendLiveStatus(
            isInClass = false,
            isFreeNow = true,
            headline = "${friend.name} 今天已没课",
            detail = "现在有空，可以约饭或一起自习啦"
        )
    }

    fun computeJointFreeSlots(
        myCourses: List<CourseEntity>,
        friendCourses: List<CourseEntity>,
        week: Int,
        dayOfWeek: Int,
        isSummer: Boolean
    ): List<JointFreeSlot> {
        val myBusy = mutableSetOf<Int>()
        myCourses.filter { it.dayOfWeek == dayOfWeek && WeekUtils.isCourseActiveInWeek(it.weeksText, week) }
            .forEach { c -> for (s in c.startSection..c.endSection) myBusy.add(s) }

        val friendBusy = mutableSetOf<Int>()
        friendCourses.filter { it.dayOfWeek == dayOfWeek && WeekUtils.isCourseActiveInWeek(it.weeksText, week) }
            .forEach { c -> for (s in c.startSection..c.endSection) friendBusy.add(s) }

        val blocks = listOf(
            Triple("早八 1-2节", 1, 2),
            Triple("上午 3-4节", 3, 4),
            Triple("下午 5-6节", 5, 6),
            Triple("傍晚 7-8节", 7, 8),
            Triple("晚上 9-10节", 9, 10)
        )
        return blocks.mapNotNull { (label, s, e) ->
            val occupied = (s..e).any { it in myBusy || it in friendBusy }
            if (occupied) null
            else JointFreeSlot(
                label = label,
                startSection = s,
                endSection = e,
                timeRange = SnutScheduleClock.formatSectionRange(s, e, isSummer)
            )
        }
    }
}
