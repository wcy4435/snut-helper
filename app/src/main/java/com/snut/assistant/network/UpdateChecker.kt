package com.snut.assistant.network

import com.snut.assistant.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

data class AppUpdateInfo(
    val latestVersion: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val mirrorDownloadUrl: String,
    val releasePageUrl: String
)

object UpdateChecker {
    private const val REPO = "wcy4435/snut-helper"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val RELEASES_PAGE = "https://github.com/$REPO/releases"

    sealed interface CheckResult {
        data class UpdateAvailable(val info: AppUpdateInfo) : CheckResult
        data class UpToDate(val currentVersion: String) : CheckResult
        data class Error(val message: String) : CheckResult
    }

    suspend fun checkForUpdate(): CheckResult = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SnutHelper/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            HttpClients.shared.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    return@withContext CheckResult.UpToDate(BuildConfig.VERSION_NAME)
                }
                if (!resp.isSuccessful) {
                    return@withContext CheckResult.Error("检查更新失败（HTTP ${resp.code}）")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val tag = json.optString("tag_name", "").trim()
                val latestClean = tag.removePrefix("v").removePrefix("V").trim()
                if (latestClean.isBlank()) {
                    return@withContext CheckResult.UpToDate(BuildConfig.VERSION_NAME)
                }

                if (!isNewerVersion(latestClean, BuildConfig.VERSION_NAME)) {
                    return@withContext CheckResult.UpToDate(BuildConfig.VERSION_NAME)
                }

                val notes = json.optString("body", "").trim()
                    .ifBlank { "修复已知问题并优化使用体验。" }
                val htmlUrl = json.optString("html_url", RELEASES_PAGE).ifBlank { RELEASES_PAGE }

                var apkUrl = ""
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url", "")
                            break
                        }
                    }
                }
                val targetDownload = apkUrl.ifBlank { htmlUrl }
                val mirrorUrl = if (apkUrl.startsWith("https://github.com/")) {
                    "https://ghfast.top/$apkUrl"
                } else {
                    targetDownload
                }

                CheckResult.UpdateAvailable(
                    AppUpdateInfo(
                        latestVersion = latestClean,
                        releaseNotes = notes,
                        downloadUrl = targetDownload,
                        mirrorDownloadUrl = mirrorUrl,
                        releasePageUrl = htmlUrl
                    )
                )
            }
        } catch (e: Exception) {
            CheckResult.Error("无法连接 GitHub（可稍后重试）：${e.message ?: "网络异常"}")
        }
    }

    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val lParts = latest.split(".").mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val cParts = current.split(".").mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(lParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val l = lParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }
}
