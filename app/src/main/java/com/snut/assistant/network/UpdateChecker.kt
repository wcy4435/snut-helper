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
    val releasePageUrl: String,
    val source: String = "Gitee",
    val forceUpdate: Boolean = false
)

data class RemoteNotice(
    val id: String,
    val enabled: Boolean,
    val mode: String = "optional", // "optional" | "force"
    val blocking: Boolean = false,
    val title: String = "公告通知",
    val content: String = "",
    val imageUrl: String = "",
    val docUrl: String = "",
    val actionText: String = "",
    val actionUrl: String = ""
) {
    val isForce: Boolean get() = mode.equals("force", ignoreCase = true)
}

data class CloudConfigSnapshot(
    val floatingNotice: FloatingNotice? = null,
    val cloudBannerText: String = ""
)

data class FloatingNotice(
    val id: String,
    val enabled: Boolean,
    val level: String = "warn", // "info" | "warn" | "error"
    val brief: String,
    val title: String,
    val content: String,
    val actionText: String = "",
    val actionUrl: String = ""
)

object UpdateChecker {
    private const val GITEE_REPO = "cyw06/snut-helper"
    private const val GITHUB_REPO = "wcy4435/snut-helper"

    private const val GITEE_RELEASE_API = "https://gitee.com/api/v5/repos/$GITEE_REPO/releases/latest"
    private const val GITEE_RELEASES_PAGE = "https://gitee.com/$GITEE_REPO/releases"

    private const val GITHUB_RELEASE_API = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
    private const val GITHUB_RELEASES_PAGE = "https://github.com/$GITHUB_REPO/releases"

    private val CDN_VERSION_URLS = listOf(
        "https://gitee.com/$GITEE_REPO/raw/main/version.json",
        "https://gitee.com/$GITEE_REPO/raw/master/version.json",
        "https://dl.cyw.skin/version.json"
    )

    sealed interface CheckResult {
        data class UpdateAvailable(val info: AppUpdateInfo) : CheckResult
        data class UpToDate(val currentVersion: String) : CheckResult
        data class Error(val message: String) : CheckResult
    }

    suspend fun checkForUpdate(): CheckResult = withContext(Dispatchers.IO) {
        val errors = mutableListOf<String>()
        var reachedServer = false

        // 1. 优先查国内镜像 version.json（最快，且支持强制更新与公告字段；拿到有效结果即刻返回，避免苦等海外源超时）
        for (cdnUrl in CDN_VERSION_URLS) {
            try {
                val res = fetchVersionJson(cdnUrl)
                if (res is CheckResult.UpdateAvailable) return@withContext res
                if (res is CheckResult.UpToDate) return@withContext res
            } catch (e: Exception) {
                errors += "镜像: ${e.message ?: "连接失败"}"
            }
        }

        // 2. 兜底查 Gitee / GitHub Latest Release API
        for ((apiUrl, accept, page, source) in listOf(
            listOf(GITEE_RELEASE_API, "application/json", GITEE_RELEASES_PAGE, "Gitee"),
            listOf(GITHUB_RELEASE_API, "application/vnd.github+json", GITHUB_RELEASES_PAGE, "GitHub")
        )) {
            try {
                val res = fetchReleaseApi(apiUrl, accept, page, source)
                if (res is CheckResult.UpdateAvailable) return@withContext res
                if (res is CheckResult.UpToDate) reachedServer = true
            } catch (e: Exception) {
                errors += "$source: ${e.message ?: "连接失败"}"
            }
        }

        if (reachedServer) {
            return@withContext CheckResult.UpToDate(BuildConfig.VERSION_NAME)
        }
        CheckResult.Error("暂时无法连接更新服务，请稍后重试（${errors.firstOrNull() ?: "网络异常"}）")
    }

    private fun fetchReleaseApi(
        url: String,
        acceptHeader: String,
        fallbackPage: String,
        sourceName: String
    ): CheckResult? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", acceptHeader)
            .header("User-Agent", "SnutHelper/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        HttpClients.shared.newCall(req).execute().use { resp ->
            if (resp.code == 404) {
                // 该源尚未建仓或未发布 Release，继续尝试下一个源
                return null
            }
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            val bodyStr = resp.body?.string().orEmpty()
            val json = JSONObject(bodyStr)
            val tag = json.optString("tag_name", "").trim()
            val latestClean = cleanVersion(tag)
            if (latestClean.isBlank()) return null

            if (!isNewerVersion(latestClean, BuildConfig.VERSION_NAME)) {
                return CheckResult.UpToDate(BuildConfig.VERSION_NAME)
            }

            val notes = json.optString("body", "").trim()
                .ifBlank { "修复已知问题并优化使用体验。" }
            val htmlUrl = json.optString("html_url", fallbackPage).ifBlank { fallbackPage }

            var apkUrl = ""
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val dl = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) || dl.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = dl
                        break
                    }
                }
            }
            val targetDownload = apkUrl.ifBlank { htmlUrl }
            val mirrorUrl = buildMirrorUrl(targetDownload)

            return CheckResult.UpdateAvailable(
                AppUpdateInfo(
                    latestVersion = latestClean,
                    releaseNotes = notes,
                    downloadUrl = targetDownload,
                    mirrorDownloadUrl = mirrorUrl,
                    releasePageUrl = htmlUrl,
                    source = sourceName
                )
            )
        }
    }

    private fun fetchVersionJson(url: String): CheckResult? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "SnutHelper/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        HttpClients.shared.newCall(req).execute().use { resp ->
            if (resp.code == 404) return null
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")

            val bodyStr = resp.body?.string().orEmpty()
            val json = parseVersionJsonObject(bodyStr)
                ?: return CheckResult.UpToDate(BuildConfig.VERSION_NAME)
            val latestClean = cleanVersion(json.optString("version", ""))
            if (latestClean.isBlank()) return CheckResult.UpToDate(BuildConfig.VERSION_NAME)

            if (!isNewerVersion(latestClean, BuildConfig.VERSION_NAME)) {
                return CheckResult.UpToDate(BuildConfig.VERSION_NAME)
            }

            val notes = json.optString("releaseNotes", "").trim()
                .ifBlank { "修复已知问题并优化使用体验。" }
            val downloadUrl = json.optString("downloadUrl", GITHUB_RELEASES_PAGE)
                .ifBlank { GITHUB_RELEASES_PAGE }
            val mirrorUrl = json.optString("mirrorDownloadUrl", "").trim()
                .ifBlank { buildMirrorUrl(downloadUrl) }
            val releasePage = json.optString("releasePageUrl", GITHUB_RELEASES_PAGE)
                .ifBlank { GITHUB_RELEASES_PAGE }
            val minSupported = cleanVersion(json.optString("minSupportedVersion", ""))
            val forceUpdate = minSupported.isNotBlank() && isNewerVersion(minSupported, BuildConfig.VERSION_NAME)

            return CheckResult.UpdateAvailable(
                AppUpdateInfo(
                    latestVersion = latestClean,
                    releaseNotes = notes,
                    downloadUrl = downloadUrl,
                    mirrorDownloadUrl = mirrorUrl,
                    releasePageUrl = releasePage,
                    source = "国内镜像",
                    forceUpdate = forceUpdate
                )
            )
        }
    }

    private fun buildMirrorUrl(url: String): String {
        val ghPrefix = "https://github.com/$GITHUB_REPO/releases/download/"
        return when {
            url.startsWith(ghPrefix) -> "https://dl.cyw.skin/${url.removePrefix(ghPrefix)}"
            else -> url
        }
    }

    private fun parseVersionJsonObject(raw: String): JSONObject? {
        val clean = raw.substringBefore("\n-----SIGNATURE-----").trim()
        if (clean.isBlank()) return null
        return runCatching { JSONObject(clean) }.getOrNull()
    }

    private fun cleanVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").trim()

    private fun parseNoticeObj(obj: JSONObject): RemoteNotice? {
        val enabled = obj.optBoolean("enabled", false)
        val id = obj.optString("id", "").trim()
        if (!enabled || id.isBlank()) return null
        return RemoteNotice(
            id = id,
            enabled = true,
            mode = obj.optString("mode", "optional").trim().ifBlank { "optional" },
            blocking = obj.optBoolean("blocking", false),
            title = obj.optString("title", "公告通知").trim().ifBlank { "公告通知" },
            content = obj.optString("content", "").trim(),
            imageUrl = obj.optString("imageUrl", "").trim(),
            docUrl = obj.optString("docUrl", "").trim(),
            actionText = obj.optString("actionText", "").trim(),
            actionUrl = obj.optString("actionUrl", "").trim()
        )
    }

    /**
     * Supports BOTH multi-notice array `"notices": [ {...}, {...} ]` AND legacy single `"notice": {...}`.
     */
    suspend fun fetchRemoteNotices(): List<RemoteNotice> = withContext(Dispatchers.IO) {
        for (cdnUrl in CDN_VERSION_URLS) {
            try {
                val req = Request.Builder()
                    .url(cdnUrl)
                    .header("Accept", "application/json")
                    .header("Cache-Control", "no-cache")
                    .header("User-Agent", "SnutHelper/${BuildConfig.VERSION_NAME}")
                    .get()
                    .build()
                HttpClients.shared.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val bodyStr = resp.body?.string().orEmpty()
                    val root = parseVersionJsonObject(bodyStr) ?: return@use
                    val out = mutableListOf<RemoteNotice>()
                    val arr = root.optJSONArray("notices")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            parseNoticeObj(item)?.let { out.add(it) }
                        }
                    }
                    if (out.isEmpty()) {
                        root.optJSONObject("notice")?.let { parseNoticeObj(it) }?.let { out.add(it) }
                    }
                    return@withContext out
                }
            } catch (_: Exception) {
                // try next mirror
            }
        }
        emptyList()
    }

    suspend fun fetchRemoteNotice(): RemoteNotice? = fetchRemoteNotices().firstOrNull()

    /**
     * Fetches the compact global top floating notice (`floatingNotice`) from Gitee / CDN version.json.
     * Polled every 1 hour for temporary urgent alerts (e.g. campus CAS/EAMS outages).
     */
    suspend fun fetchFloatingNotice(): FloatingNotice? = fetchCloudConfig().floatingNotice

    /**
     * Fetches both `floatingNotice` and the resident `cloudBanner` text from version.json in one request.
     * `cloudBanner` supports either `{"enabled": true, "text": "✨ ..."}` or a plain string `"✨ ..."`.
     */
    suspend fun fetchCloudConfig(): CloudConfigSnapshot = withContext(Dispatchers.IO) {
        for (cdnUrl in CDN_VERSION_URLS) {
            try {
                val req = Request.Builder()
                    .url(cdnUrl)
                    .header("Accept", "application/json")
                    .header("Cache-Control", "no-cache")
                    .header("User-Agent", "SnutHelper/${BuildConfig.VERSION_NAME}")
                    .get()
                    .build()
                HttpClients.shared.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val bodyStr = resp.body?.string().orEmpty()
                    val root = parseVersionJsonObject(bodyStr) ?: return@use

                    val floating = root.optJSONObject("floatingNotice")?.let { obj ->
                        val enabled = obj.optBoolean("enabled", false)
                        val id = obj.optString("id", "").trim()
                        val brief = obj.optString("brief", "").trim()
                        if (enabled && id.isNotBlank() && brief.isNotBlank()) {
                            FloatingNotice(
                                id = id,
                                enabled = true,
                                level = obj.optString("level", "warn").trim().ifBlank { "warn" },
                                brief = brief,
                                title = obj.optString("title", "临时通知").trim().ifBlank { "临时通知" },
                                content = obj.optString("content", brief).trim().ifBlank { brief },
                                actionText = obj.optString("actionText", "").trim(),
                                actionUrl = obj.optString("actionUrl", "").trim()
                            )
                        } else null
                    }

                    val bannerObj = root.optJSONObject("cloudBanner")
                    val bannerText = when {
                        bannerObj != null -> if (bannerObj.optBoolean("enabled", true)) {
                            bannerObj.optString("text", "").trim()
                        } else ""
                        else -> root.optString("cloudBanner", "").trim().takeUnless { it.startsWith("{") }.orEmpty()
                    }

                    return@withContext CloudConfigSnapshot(
                        floatingNotice = floating,
                        cloudBannerText = bannerText
                    )
                }
            } catch (_: Exception) {
                // try next mirror
            }
        }
        CloudConfigSnapshot()
    }

    suspend fun fetchImageBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "SnutHelper/${BuildConfig.VERSION_NAME}")
                .get()
                .build()
            HttpClients.shared.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.bytes() else null
            }
        }.getOrNull()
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
