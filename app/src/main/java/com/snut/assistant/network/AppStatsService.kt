package com.snut.assistant.network

import android.os.Build
import com.snut.assistant.BuildConfig
import com.snut.assistant.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppUsageStats(
    val totalUsers: Int,
    val activeToday: Int
)

object AppStatsService {
    // Proxied via Cloudflare Worker (zero ECS IP exposed, zero PII collected)
    private const val API_BASE = "https://dl.cyw.skin/snut-api"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) sb.append(String.format(Locale.US, "%02x", b))
        return sb.toString()
    }

    /**
     * Minimal-collection anonymous ping: sends ONLY SHA-256(random local UUID) + appVersion.
     * No student ID, no phone number, no device ID, no IP stored.
     */
    suspend fun pingAndFetchStats(sessionStore: SessionStore): AppUsageStats? = withContext(Dispatchers.IO) {
        val hash = sha256Hex(sessionStore.anonymousInstallId)
        val body = JSONObject().apply {
            put("idHash", hash)
            put("version", BuildConfig.VERSION_NAME)
        }.toString()
        repeat(2) { attempt ->
            val res = runCatching {
                val req = Request.Builder()
                    .url("$API_BASE/ping")
                    .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                    .post(body.toRequestBody(JSON_MEDIA))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    AppUsageStats(
                        totalUsers = obj.optInt("totalUsers", 0),
                        activeToday = obj.optInt("activeToday", 0)
                    )
                }
            }.getOrNull()
            if (res != null) return@withContext res
            if (attempt == 0) kotlinx.coroutines.delay(1200L)
        }
        null
    }

    suspend fun submitFeedback(
        category: String,
        content: String,
        contact: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = content.trim()
        if (trimmed.length < 2) {
            return@withContext Result.failure(IllegalArgumentException("请至少输入 2 个字的反馈内容"))
        }
        runCatching {
            val body = JSONObject().apply {
                put("category", category)
                put("content", trimmed.take(1000))
                put("contact", contact.trim().take(100))
                put("version", BuildConfig.VERSION_NAME)
                put("sdk", Build.VERSION.SDK_INT)
            }.toString()
            val req = Request.Builder()
                .url("$API_BASE/feedback")
                .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
                .post(body.toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errText = resp.body?.string().orEmpty()
                    val msg = runCatching { JSONObject(errText).optString("error") }.getOrNull()
                    throw IllegalStateException(msg?.takeIf { it.isNotBlank() } ?: "提交失败（HTTP ${resp.code}）")
                }
            }
        }
    }
}
