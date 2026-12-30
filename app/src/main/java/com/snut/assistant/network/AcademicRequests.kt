package com.snut.assistant.network

import android.util.Log
import com.snut.assistant.BuildConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.Response

internal class RequestGate(
    private val now: () -> Long = { System.nanoTime() / 1_000_000L },
    private val pause: suspend (Long) -> Unit = { delay(it) }
) {
    private val mutex = Mutex()
    private var lastStart: Long? = null

    suspend fun <T> run(block: () -> T): T = mutex.withLock {
        lastStart?.let { start ->
            val remaining = 1500L - (now() - start)
            if (remaining > 0) pause(remaining)
        }
        lastStart = now()
        block()
    }
}

private val teachingGate = RequestGate()

// All instances, including WorkManager, share one queue. Never log query strings or bodies.
internal suspend fun Call.executePaced(): Response = teachingGate.run {
    val start = System.nanoTime()
    try {
        execute()
    } finally {
        if (BuildConfig.DEBUG) {
            Log.d("SnutTiming", "${request().url.pathSegments.last()} ${(System.nanoTime() - start) / 1_000_000} ms")
        }
    }
}

enum class AcademicIssue(val message: String) {
    EXPIRED("教务登录已过期，请续登后刷新"),
    BUSY("教务系统繁忙，请稍后刷新"),
    NETWORK("教务连接失败，已保留上次数据"),
    UNRECOGNIZED("未能识别教务页面，已保留上次数据"),
    CHANGED("教务账号已切换，请重新刷新")
}

data class AcademicResult(
    val exams: List<com.snut.assistant.data.ExamEntity> = emptyList(),
    val grades: List<com.snut.assistant.data.GradeEntity> = emptyList(),
    val issue: AcademicIssue? = null
)

internal class AcademicFailure(val issue: AcademicIssue) : Exception()
