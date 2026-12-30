package com.snut.assistant

import com.snut.assistant.data.*
import com.snut.assistant.network.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RegressionTest {
    @Test fun idleAndBurstRequests() = runBlocking {
        var time = 0L
        val gate = RequestGate({ time }, { time += it })
        assertEquals(0L, gate.run { time })
        time += 400
        assertEquals(1500L, gate.run { time })
        time += 2000
        assertEquals(3500L, gate.run { time })
    }

    @Test fun examsAndGradesAreSeparate() {
        val exam = "<table><tr><th>课程名</th><th>日期</th><th>时间</th><th>考场</th></tr>" +
            "<tr><td>数学</td><td>2027-01-08</td><td>09:00</td><td>A1</td></tr></table>"
        assertEquals("2027-01-08 09:00", parseExamTableHtml(exam).single().examTime)
        assertTrue(parseGradeTableHtml(exam).isEmpty())
        val grade = "<table><tr><th>课程</th><th>总评</th></tr><tr><td>语文</td><td>85</td></tr></table>"
        assertEquals("85", parseGradeTableHtml(grade).single().score)
        assertTrue(parseExamTableHtml(grade).isEmpty())
    }

    @Test fun splitCourseSurvivesRefresh() {
        val original = CourseEntity(1, "数学", "", "", 1, 1, 2, "第1-3周")
        val local = original.asLocalEdit()
        val split = listOf(local.copy(weeksText = "第1-2周"), local.copy(id = 2, dayOfWeek = 3, weeksText = "第3周"))
        assertEquals(split, mergeCourses(split, listOf(original.copy(id = 0))))
        assertEquals(split, mergeCourses(split, emptyList()))
    }

    @Test fun manualCourseSurvivesRefresh() {
        val manual = CourseEntity(0, "体育", "", "", 2, 1, 2, "第1周").asLocalEdit()
        val remote = manual.copy(name = "高数", localSource = null)
        assertEquals(listOf(manual, remote), mergeCourses(listOf(manual), listOf(remote)))
    }

    @Test fun pickup() {
        assertEquals("K-5-5432", PickupCodeHelper.parseSmsBody("a", "菜鸟驿站取件码K－5－5432", 0)?.code)
        assertNull(PickupCodeHelper.parseSmsBody("b", "京东登录验证码123456", 0))
    }

    @Test fun timetable() {
        assertEquals(setOf(1, 3, 5), WeekUtils.expandWeeks("第1-6周(单)"))
        assertEquals("14:30", SnutScheduleClock.slot(5, true).startText)
        assertEquals("14:00", SnutScheduleClock.slot(5, false).startText)
    }

    @Test fun editedExamReminder() {
        val row = ExamEntity("1", "数学", "2027-01-08 09:00", "A", "1")
        val changed = row.withExamOverride(mapOf("1" to Triple("2027/1/9 14：00", "B", "3")))
        assertEquals("B", changed.location)
        val clock = com.snut.assistant.notification.ReminderScheduler
        val expected = clock.parseExamStartMillis("2027-01-09 14:00")
        assertNotNull(expected)
        assertEquals(expected, clock.parseExamStartMillis(changed.examTime))
        assertEquals(row, row.withExamOverride(emptyMap()))
    }

    @Test fun casAddressOrderPreservesFallback() {
        val v6 = java.net.InetAddress.getByName("2001:db8::1")
        val v4 = java.net.InetAddress.getByName("192.0.2.1")
        val other = java.net.InetAddress.getByName("192.0.2.2")
        val mixed = listOf(v6, v4, other)
        val host = "authserver.snut.edu.cn"
        assertEquals(listOf(v4, other, v6), SnutCasAuthService.orderAddresses(host, mixed))
        assertEquals(listOf(v6), SnutCasAuthService.orderAddresses(host, listOf(v6)))
        assertEquals(mixed, SnutCasAuthService.orderAddresses("other.example", mixed))
    }

    @Test fun loginWarmupIsSingleUse() {
        var time = 0L
        val form = LoginWarmup<String> { time }
        val request = kotlinx.coroutines.CompletableDeferred<Result<String>>()
        form.warm { request }
        form.warm { error("duplicate login request") }
        assertSame(request, form.take())
        assertNull(form.take())
        form.clear()
        assertFalse(request.isCancelled)
        request.complete(Result.success("ok"))
        form.warm { kotlinx.coroutines.CompletableDeferred(Result.success("old")) }
        time = 30_000L
        assertNull(form.take())
    }

    @Test fun weatherCacheExpiresOnTimeAndAtMidnight() {
        val start = java.time.Instant.parse("2026-12-29T08:00:00Z").toEpochMilli()
        assertEquals(1_800_000L, WeatherTiming.remaining(start, start))
        assertEquals(1L, WeatherTiming.remaining(start, start + 1_799_999))
        assertEquals(0L, WeatherTiming.remaining(start, start + 1_800_000))
        assertEquals(0L, WeatherTiming.remaining(start, start - 1))
        val late = java.time.Instant.parse("2026-12-31T15:58:00Z").toEpochMilli()
        assertEquals(120_000L, WeatherTiming.remaining(late, late))
        assertEquals(0L, WeatherTiming.remaining(late, late + 120_000))
    }

    @Test fun freePeriodsRespectOverlapsAndLateClasses() {
        val first = CourseEntity(1, "数学", "", "", 1, 1, 3, "第1周")
        val overlap = first.copy(startSection = 2, endSection = 4)
        val late = first.copy(startSection = 11, endSection = 12)
        assertEquals(listOf(5..10), freeSections(listOf(first, overlap, late)))
        assertEquals(listOf(1..10), freeSections(emptyList()))
        assertTrue(freeSections(listOf(first.copy(endSection = 10))).isEmpty())
    }

    @Test fun jointSlotsRespectAllParticipantsAndWeek() {
        val mine = CourseEntity(1, "数学", "", "", 1, 1, 2, "第1周")
        val others = listOf(mine.copy(startSection = 3, endSection = 4),
            mine.copy(startSection = 6, endSection = 6), mine.copy(startSection = 7, endSection = 8, weeksText = "第2周"))
        val common = FriendScheduleStore.computeJointFreeSlots(listOf(mine), others, 1, 1, false)
        assertEquals(listOf(7, 9), common.map { it.startSection })
        assertEquals(5, FriendScheduleStore.computeJointFreeSlots(listOf(mine), others, 1, 2, true).size)
    }

    @Test fun versionNumbers() {
        assertTrue(UpdateChecker.isNewerVersion("2.10", "2.9"))
        assertFalse(UpdateChecker.isNewerVersion("2.4", "2.4"))
    }
}
