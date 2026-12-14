package com.snut.assistant.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import com.snut.assistant.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File

object ApkDownloader {

    suspend fun downloadApk(
        context: Context,
        urls: List<String>,
        version: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long, sourceLabel: String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val safeVer = version.replace(Regex("[^0-9A-Za-z._-]"), "")
        val outFile = File(context.cacheDir, "SnutHelper-v$safeVer.apk")
        val tmpFile = File(context.cacheDir, "SnutHelper-v$safeVer.apk.part")
        val distinctUrls = urls.map { it.trim() }.filter { it.startsWith("http") }.distinct()
        var lastError: Throwable = IllegalStateException("无可用下载地址")

        for (url in distinctUrls) {
            val sourceLabel = resolveSourceLabel(url)
            try {
                if (tmpFile.exists()) tmpFile.delete()
                onProgress(0L, -1L, 0L, sourceLabel)
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "SnutHelper/${BuildConfig.VERSION_NAME}")
                    .get()
                    .build()

                HttpClients.shared.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code}")
                    }
                    val finalLabel = resolveSourceLabel(resp.request.url.toString()).ifBlank { sourceLabel }
                    val body = resp.body ?: throw IllegalStateException("空响应体")
                    val total = body.contentLength()
                    body.byteStream().use { input ->
                        tmpFile.outputStream().use { output ->
                            val buf = ByteArray(16 * 1024)
                            var copied = 0L
                            var lastReport = System.currentTimeMillis()
                            var speedWindowStart = lastReport
                            var speedWindowBytes = 0L
                            var currentSpeed = 0L
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                copied += read
                                speedWindowBytes += read
                                val now = System.currentTimeMillis()
                                val speedElapsed = now - speedWindowStart
                                if (speedElapsed >= 400L) {
                                    currentSpeed = (speedWindowBytes * 1000L) / speedElapsed.coerceAtLeast(1L)
                                    speedWindowStart = now
                                    speedWindowBytes = 0L
                                }
                                if (now - lastReport >= 150L || (total > 0 && copied >= total)) {
                                    lastReport = now
                                    onProgress(copied, total, currentSpeed, finalLabel)
                                }
                            }
                            output.flush()
                            onProgress(copied, if (total > 0) total else copied, currentSpeed, finalLabel)
                        }
                    }
                }

                // Verify APK magic bytes (ZIP PK\x03\x04) and minimum size (> 500 KB)
                if (tmpFile.length() < 500_000L) {
                    throw IllegalStateException("安装包体积异常（${tmpFile.length()} B）")
                }
                val header = ByteArray(4)
                tmpFile.inputStream().use { it.read(header) }
                if (header[0] != 0x50.toByte() || header[1] != 0x4B.toByte()) {
                    throw IllegalStateException("下载内容非有效 APK 文件")
                }

                if (outFile.exists()) outFile.delete()
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
                return@withContext Result.success(outFile)
            } catch (e: Throwable) {
                lastError = e
                runCatching { if (tmpFile.exists()) tmpFile.delete() }
            }
        }
        Result.failure(lastError)
    }

    /**
     * Launches the Android system package installer directly via FileProvider.
     * Returns true if installer launched, false if user was redirected to enable unknown-sources permission first.
     */
    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(
                context.applicationContext,
                "👉 请开启「允许来自此来源的应用」安装权限，开启后返回再点「立即安装」",
                Toast.LENGTH_LONG
            ).show()
            runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
            }
            return false
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        return when {
            bytesPerSec >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.2f MB/s", bytesPerSec / 1048576.0)
            bytesPerSec >= 1024L -> String.format(java.util.Locale.US, "%d KB/s", bytesPerSec / 1024L)
            else -> "$bytesPerSec B/s"
        }
    }

    private fun resolveSourceLabel(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains("gitee.com") -> "Gitee 国内线路"
            lower.contains("dl.cyw.skin") || lower.contains("cyw.skin") -> "官网加速线路"
            lower.contains("github.com") || lower.contains("githubusercontent.com") -> "GitHub 官方源"
            else -> "镜像加速线路"
        }
    }
}
