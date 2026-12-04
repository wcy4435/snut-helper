package com.snut.assistant.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.util.Base64
import com.snut.assistant.BuildConfig
import com.snut.assistant.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.Proxy
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class CampusDevice(
    val acctSessionId: String,
    val nasIpAddress: String,
    val uid: String,
    val device: String,
    val username: String,
    val mac: String,
    val nasPortId: String,
    val framedIPAddress: String,
    val acctStartTime: String,
    val isCurrentDevice: Boolean
)

data class CampusNetInfo(
    val username: String,
    val ipAddress: String,
    val onlineDuration: String,
    val remainingTimeText: String,
    val remainingDays: Double?,
    val expireDateText: String,
    val pendingPlanCount: Int,
    val needsPasswordForPlans: Boolean,
    val devices: List<CampusDevice>
)

sealed interface CampusNetState {
    data object Loading : CampusNetState
    data class Connected(val info: CampusNetInfo) : CampusNetState
    data class NotOnCampusWifi(val message: String) : CampusNetState
}

object CampusNetService {
    private const val PORTAL_BASE = "http://10.100.100.100"
    private const val MASK_BYTE = 0x5A
    private val JSON_TEXT_MEDIA = "application/json; charset=UTF-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .proxy(Proxy.NO_PROXY)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private fun resolveCipherBytes(): ByteArray? {
        val b64 = BuildConfig.CAMPUS_NET_KEY_B64.trim()
        if (b64.isBlank()) return null
        return runCatching {
            val masked = Base64.decode(b64, Base64.DEFAULT)
            ByteArray(masked.size) { i -> (masked[i].toInt() xor MASK_BYTE).toByte() }
        }.getOrNull()?.takeIf { it.size == 16 }
    }

    private fun encryptHex(plain: String, keyBytes: ByteArray): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(keyBytes))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(encrypted.size * 2)
        for (b in encrypted) {
            sb.append(String.format(Locale.US, "%02x", b))
        }
        return sb.toString()
    }

    private fun decryptHex(hexInput: String, keyBytes: ByteArray): String {
        val clean = hexInput.trim().trim('"')
        val len = clean.length
        if (len == 0 || len % 2 != 0) return clean
        val bytes = ByteArray(len / 2)
        for (i in 0 until len step 2) {
            bytes[i / 2] = clean.substring(i, i + 2).toInt(16).toByte()
        }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(keyBytes))
        return String(cipher.doFinal(bytes), Charsets.UTF_8)
    }

    private fun postEncrypted(
        path: String,
        jsonBody: String,
        keyBytes: ByteArray,
        authToken: String? = null
    ): Pair<Int, String> {
        val payload = if (jsonBody.isBlank()) "" else encryptHex(jsonBody, keyBytes)
        val reqBuilder = Request.Builder()
            .url(PORTAL_BASE + path)
            .header("User-Agent", HttpClients.DESKTOP_USER_AGENT)
            .header("Content-Type", "application/json;charset=UTF-8")
            .post(payload.toRequestBody(JSON_TEXT_MEDIA))
        if (!authToken.isNullOrBlank()) {
            reqBuilder.header("Authorization", authToken)
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty().trim()
            val decoded = if (raw.isNotBlank() && !raw.startsWith("{") && !raw.startsWith("[")) {
                runCatching { decryptHex(raw, keyBytes) }.getOrDefault(raw)
            } else {
                raw
            }
            return resp.code to decoded
        }
    }

    fun checkWifiSsidStatus(context: Context): Pair<Boolean, String?> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false to null
        val activeNet = cm.activeNetwork ?: return false to null
        val caps = cm.getNetworkCapabilities(activeNet) ?: return false to null
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return false to null
        }
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        val rawSsid = runCatching { wm?.connectionInfo?.ssid }.getOrNull().orEmpty().trim().trim('"')
        val cleanSsid = if (rawSsid.isBlank() || rawSsid.equals("<unknown ssid>", ignoreCase = true)) {
            null
        } else {
            rawSsid
        }
        return true to cleanSsid
    }

    suspend fun fetchStatus(context: Context, sessionStore: SessionStore): CampusNetState = withContext(Dispatchers.IO) {
        val (isWifi, ssid) = checkWifiSsidStatus(context)
        if (!isWifi) {
            return@withContext CampusNetState.NotOnCampusWifi("请连接校园网（SNUT-S）")
        }
        if (ssid != null && !ssid.equals("SNUT-S", ignoreCase = true)) {
            return@withContext CampusNetState.NotOnCampusWifi("当前 WiFi 为「$ssid」，请连接校园网（SNUT-S）")
        }
        val keyBytes = resolveCipherBytes()
            ?: return@withContext CampusNetState.NotOnCampusWifi("当前构建未配置校园网模块密钥")

        try {
            // 1. Current online session (no Authorization required)
            val (onlineCode, onlineBody) = postEncrypted("/radacct-service/api/v2/session/me/online", "{}", keyBytes)
            if (onlineCode !in 200..299 || !onlineBody.startsWith("{")) {
                return@withContext CampusNetState.NotOnCampusWifi("请连接校园网（SNUT-S）并完成入网认证")
            }
            val currentObj = JSONObject(onlineBody)
            val currentSessionId = currentObj.optString("acctSessionId")
            val currentIp = currentObj.optString("framedIPAddress").ifBlank { "未知" }
            val currentMac = currentObj.optString("mac")
            val currentNasIp = currentObj.optString("nasIpAddress")
            val username = currentObj.optString("username").ifBlank { sessionStore.snutUsername }
            val startTimeStr = currentObj.optString("acctStartTime")
            val onlineDuration = formatOnlineDuration(startTimeStr)

            // 2. All online sessions (no Authorization required)
            val devices = mutableListOf<CampusDevice>()
            val (allCode, allBody) = postEncrypted("/radacct-service/api/v2/session/me/all", "{}", keyBytes)
            if (allCode in 200..299 && allBody.startsWith("[")) {
                val arr = JSONArray(allBody)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val sid = o.optString("acctSessionId")
                    val ip = o.optString("framedIPAddress")
                    devices.add(
                        CampusDevice(
                            acctSessionId = sid,
                            nasIpAddress = o.optString("nasIpAddress"),
                            uid = o.optString("uid"),
                            device = o.optString("device").ifBlank { "unknown" },
                            username = o.optString("username").ifBlank { username },
                            mac = o.optString("mac"),
                            nasPortId = o.optString("nasPortId"),
                            framedIPAddress = ip,
                            acctStartTime = o.optString("acctStartTime"),
                            isCurrentDevice = (sid.isNotBlank() && sid == currentSessionId) || (ip.isNotBlank() && ip == currentIp)
                        )
                    )
                }
            }
            if (devices.isEmpty() && currentSessionId.isNotBlank()) {
                devices.add(
                    CampusDevice(
                        acctSessionId = currentSessionId,
                        nasIpAddress = currentObj.optString("nasIpAddress"),
                        uid = currentObj.optString("uid"),
                        device = currentObj.optString("device").ifBlank { "mobile" },
                        username = username,
                        mac = currentObj.optString("mac"),
                        nasPortId = currentObj.optString("nasPortId"),
                        framedIPAddress = currentIp,
                        acctStartTime = startTimeStr,
                        isCurrentDevice = true
                    )
                )
            }

            // 3. Plans / expiry time (requires Authorization token)
            var token = sessionStore.campusNetToken.trim()
            var planResult = if (token.isNotBlank()) fetchPlansWithToken(token, keyBytes) else null

            // Auto-obtain token if missing or expired
            if (planResult == null && username.isNotBlank()) {
                val candidatePasswords = buildList {
                    if (sessionStore.campusNetPassword.isNotBlank()) add(sessionStore.campusNetPassword)
                    if (sessionStore.snutPassword.isNotBlank() && sessionStore.snutPassword != sessionStore.campusNetPassword) {
                        add(sessionStore.snutPassword)
                    }
                }
                for (pwd in candidatePasswords) {
                    val obtained = loginForToken(username, pwd, currentIp, currentMac, currentNasIp, keyBytes).getOrNull()
                    if (!obtained.isNullOrBlank()) {
                        token = obtained
                        sessionStore.campusNetToken = obtained
                        planResult = fetchPlansWithToken(token, keyBytes)
                        if (planResult != null) break
                    }
                }
            }

            CampusNetState.Connected(
                CampusNetInfo(
                    username = username.ifBlank { "未知" },
                    ipAddress = currentIp,
                    onlineDuration = onlineDuration,
                    remainingTimeText = planResult?.remainingTimeText ?: "需验证密码",
                    remainingDays = planResult?.remainingDays,
                    expireDateText = planResult?.expireDateText ?: "",
                    pendingPlanCount = planResult?.pendingPlanCount ?: 0,
                    needsPasswordForPlans = planResult == null,
                    devices = devices.sortedByDescending { it.isCurrentDevice }
                )
            )
        } catch (_: Exception) {
            CampusNetState.NotOnCampusWifi("请连接校园网（SNUT-S）")
        }
    }

    private data class PlanParsed(
        val remainingTimeText: String,
        val remainingDays: Double?,
        val expireDateText: String,
        val pendingPlanCount: Int
    )

    private fun fetchPlansWithToken(token: String, keyBytes: ByteArray): PlanParsed? {
        return runCatching {
            val (code, body) = postEncrypted("/portal-conversion/api/v3/session/plans", "", keyBytes, token)
            if (code !in 200..299 || body.isBlank()) return@runCatching null
            val root = when {
                body.startsWith("{") -> JSONObject(body)
                body.startsWith("\"") -> JSONObject(JSONObject("{\"v\":$body}").getString("v"))
                else -> return@runCatching null
            }
            val content = root.optJSONArray("content") ?: return@runCatching null
            var currentPlan: JSONObject? = null
            var pendingCount = 0
            for (i in 0 until content.length()) {
                val item = content.optJSONObject(i) ?: continue
                if (item.optBoolean("default_plan", false)) {
                    currentPlan = item
                }
                if (item.optString("status").equals("PENDING", ignoreCase = true)) {
                    pendingCount++
                }
            }
            if (currentPlan == null && content.length() > 0) {
                currentPlan = content.optJSONObject(0)
            }
            val expireAt = currentPlan?.optString("expireAt").orEmpty()
            val (remText, remDays, expireDate) = parseExpireAt(expireAt, currentPlan)
            PlanParsed(
                remainingTimeText = remText,
                remainingDays = remDays,
                expireDateText = expireDate,
                pendingPlanCount = pendingCount
            )
        }.getOrNull()
    }

    private fun parseExpireAt(expireAt: String, plan: JSONObject?): Triple<String, Double?, String> {
        if (expireAt.isNotBlank()) {
            val instant = runCatching { OffsetDateTime.parse(expireAt).toInstant() }.getOrNull()
                ?: runCatching { Instant.parse(expireAt) }.getOrNull()
                ?: runCatching {
                    val epoch = expireAt.toLong()
                    if (epoch > 10_000_000_000L) Instant.ofEpochMilli(epoch) else Instant.ofEpochSecond(epoch)
                }.getOrNull()
            if (instant != null) {
                val diffMs = instant.toEpochMilli() - System.currentTimeMillis()
                val days = diffMs / 86_400_000.0
                val dateText = instant.atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                val text = when {
                    days <= 0.0 -> "已到期"
                    days < 1.0 -> "小于 1 天"
                    else -> String.format(Locale.US, "%.1f 天", days)
                }
                return Triple(text, days.coerceAtLeast(0.0), dateText)
            }
        }
        val timeRemaining = plan?.optLong("timeRemaining", -1L) ?: -1L
        if (timeRemaining > 0L) {
            return if (timeRemaining >= 3600L) {
                Triple(String.format(Locale.US, "%.1f 小时", timeRemaining / 3600.0), timeRemaining / 86400.0, "")
            } else {
                Triple("${timeRemaining / 60} 分钟", 0.0, "")
            }
        }
        return Triple("未知", null, "")
    }

    private fun loginForToken(
        username: String,
        password: String,
        userIp: String,
        userMac: String,
        nasIp: String,
        keyBytes: ByteArray
    ): Result<String> {
        if (username.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("账号或密码不能为空"))
        }
        val redirectUrl = buildString {
            append(PORTAL_BASE).append("/?")
            if (userIp.isNotBlank() && userIp != "未知") append("wlanuserip=").append(userIp).append("&")
            if (userMac.isNotBlank()) append("wlanusermac=").append(userMac).append("&")
            if (nasIp.isNotBlank()) append("nasip=").append(nasIp)
        }.trimEnd('&', '?')

        return runCatching {
            // Primary: SNUT uses LDAP unified-auth via /portal-conversion/api/v3/app/online
            val ldapPayload = JSONObject().apply {
                put("deviceType", "ANDROID")
                put("redirectUrl", redirectUrl)
                put("appType", "LDAP")
                put("appUsername", username)
                put("appPassword", password)
            }.toString()
            val (code, body) = postEncrypted("/portal-conversion/api/v3/app/online", ldapPayload, keyBytes)
            if (body.startsWith("{")) {
                val obj = JSONObject(body)
                val statusCode = obj.optInt("statusCode", code)
                val errCode = obj.optInt("error", obj.optInt("code", 0))
                val tok = obj.optString("token")
                if ((statusCode == 200 || errCode == 233 || errCode == 245) && tok.isNotBlank()) {
                    return@runCatching tok
                }
                val desc = obj.optString("description").ifBlank { obj.optString("errorDescription") }
                // If LDAP explicitly rejected credentials, return its exact message
                if (errCode == 1028 || errCode == 81 || errCode == 201 || errCode == 242 || desc.contains("密码")) {
                    throw IllegalArgumentException(desc.ifBlank { "校园统一身份认证密码错误，请确认后重试" })
                }
            }

            // Secondary fallback: standard portal/connect
            val fallbackPayload = JSONObject().apply {
                put("webAuthUser", username)
                put("webAuthPassword", password)
                put("deviceType", "ANDROID")
                put("redirectUrl", redirectUrl)
            }.toString()
            val (fCode, fBody) = postEncrypted("/portal-conversion/api/v3/portal/connect", fallbackPayload, keyBytes)
            if (fBody.startsWith("{")) {
                val obj = JSONObject(fBody)
                val statusCode = obj.optInt("statusCode", fCode)
                val errCode = obj.optInt("error", obj.optInt("code", 0))
                val tok = obj.optString("token")
                if ((statusCode == 200 || errCode == 233 || errCode == 245) && tok.isNotBlank()) {
                    return@runCatching tok
                }
                val desc = obj.optString("description").ifBlank { obj.optString("errorDescription") }
                throw IllegalArgumentException(
                    when (errCode) {
                        81, 201, 242, 1028 -> "校园统一身份认证密码错误，请确认后重试"
                        else -> desc.ifBlank { "校园网验证失败（$statusCode/$errCode）" }
                    }
                )
            }
            throw IllegalStateException("校园网返回异常（HTTP $code）")
        }
    }

    suspend fun verifyAndSavePassword(
        sessionStore: SessionStore,
        username: String,
        password: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val keyBytes = resolveCipherBytes()
            ?: return@withContext Result.failure(IllegalStateException("当前构建未配置校园网模块密钥"))
        val (onlineCode, onlineBody) = runCatching {
            postEncrypted("/radacct-service/api/v2/session/me/online", "{}", keyBytes)
        }.getOrDefault(0 to "")
        val currentObj = if (onlineCode in 200..299 && onlineBody.startsWith("{")) JSONObject(onlineBody) else JSONObject()
        val ip = currentObj.optString("framedIPAddress")
        val mac = currentObj.optString("mac")
        val nasIp = currentObj.optString("nasIpAddress")

        val loginRes = loginForToken(username.trim(), password, ip, mac, nasIp, keyBytes)
        loginRes.fold(
            onSuccess = { token ->
                sessionStore.campusNetPassword = password
                sessionStore.campusNetToken = token
                Result.success(Unit)
            },
            onFailure = { err ->
                Result.failure(err)
            }
        )
    }

    suspend fun kickDevice(device: CampusDevice, sessionStore: SessionStore): Result<String> = withContext(Dispatchers.IO) {
        val keyBytes = resolveCipherBytes()
            ?: return@withContext Result.failure(IllegalStateException("当前构建未配置校园网模块密钥"))
        val token = sessionStore.campusNetToken.trim().takeIf { it.isNotBlank() }

        return@withContext runCatching {
            // Step 1: Delete MAC binding so device does not auto-reconnect
            val deleteMacPayload = JSONObject().apply {
                put("username", device.username)
                put("acctSessionId", device.acctSessionId)
                put("nasIpAddress", device.nasIpAddress)
                put("uid", device.uid)
                put("device", device.device)
                put("mac", device.mac)
                put("nasPortId", device.nasPortId)
                put("framedIPAddress", device.framedIPAddress)
                put("acctStartTime", device.acctStartTime)
            }.toString()
            runCatching {
                postEncrypted("/portal-conversion/api/v3/mac/deleteMac", deleteMacPayload, keyBytes, token)
            }

            // Step 2: Disconnect target session
            val reqItem = JSONObject().apply {
                put("acctSessionId", device.acctSessionId)
                put("userIp", device.framedIPAddress)
                put("nasIp", device.nasIpAddress)
            }
            val disconnectPayload = JSONObject().apply {
                put("userRequestList", JSONArray().put(reqItem))
            }.toString()
            val (code, body) = postEncrypted(
                "/radacct-service/api/v2/disconnect/request",
                disconnectPayload,
                keyBytes,
                token
            )

            // Step 3: If kicking current device, also call disconnect/me
            if (device.isCurrentDevice) {
                runCatching {
                    postEncrypted("/radacct-service/api/v2/disconnect/me", "{}", keyBytes, token)
                }
            }

            if (code in 200..299) {
                "已下线设备（${device.framedIPAddress}）"
            } else {
                throw IllegalStateException("下线请求返回 $code：${body.take(80)}")
            }
        }
    }

    private fun formatOnlineDuration(acctStartTime: String): String {
        if (acctStartTime.isBlank()) return "--"
        val start = runCatching { OffsetDateTime.parse(acctStartTime).toInstant() }.getOrNull() ?: return "--"
        val secs = Duration.between(start, Instant.now()).seconds.coerceAtLeast(0L)
        val hours = secs / 3600
        val mins = (secs % 3600) / 60
        return when {
            hours >= 24 -> "${hours / 24}天${hours % 24}小时"
            hours > 0 -> "${hours}小时${mins}分"
            else -> "${mins.coerceAtLeast(1)}分钟"
        }
    }

    fun formatStartTimeShort(acctStartTime: String): String {
        if (acctStartTime.isBlank()) return "--"
        return runCatching {
            OffsetDateTime.parse(acctStartTime)
                .atZoneSameInstant(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
        }.getOrDefault(acctStartTime.take(16))
    }

    fun deviceLabel(device: String): Pair<String, String> {
        return when (device.lowercase(Locale.US)) {
            "mobile", "android", "iphone", "ios" -> "📱" to "手机"
            "pad", "ipad", "tablet" -> "📟" to "平板"
            "pc", "windows", "mac" -> "💻" to "电脑"
            else -> "🌐" to device.ifBlank { "终端" }
        }
    }
}
