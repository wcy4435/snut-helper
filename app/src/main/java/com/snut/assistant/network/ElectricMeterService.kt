package com.snut.assistant.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject

data class ElectricMeterBalance(
    val meterId: String,
    val meterCode: String,
    val userName: String,
    val userAddress: String,
    val typeRemark: String,
    val isAfterMoney: Boolean,
    val isThirdPartyMeter: Boolean,
    val remaining: String,      // 剩余电量(度) / 空调剩余(度) / 后付费余额(元)
    val lightingRemaining: String, // 三方表照明剩余(度)
    val totalUsed: String,      // 累计用电(度)
    val unitPrice: String,      // 后付费单价
    val status: String          // 电表状态
)

data class ElectricQueryResult(
    val meters: List<ElectricMeterBalance> = emptyList(),
    val error: String? = null
)

object ElectricMeterService {
    private const val BASE_URL = "https://hqkddk.snut.edu.cn"

    // Dedicated session client with CookieJar so JSESSIONID persists across index -> getBindListWx -> electricMeterQuery
    private val electricClient by lazy {
        HttpClients.newSessionClient(MemoryCookieJar())
    }

    fun extractOpenId(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return ""
        val match = Regex("""[?&]openId=([A-Za-z0-9_\-]+)""", RegexOption.IGNORE_CASE).find(trimmed)
        if (match != null) return match.groupValues[1].trim()
        // If user pasted bare openId directly
        return if (Regex("""^[A-Za-z0-9_\-]{12,64}$""").matches(trimmed)) trimmed else ""
    }

    suspend fun fetchMetersAndBalances(openId: String): ElectricQueryResult = withContext(Dispatchers.IO) {
        val cleanOpenId = extractOpenId(openId)
        if (cleanOpenId.isBlank()) {
            return@withContext ElectricQueryResult(error = "未识别到有效的 openId，请粘贴从学校公众号复制的完整电费链接")
        }
        try {
            // 1. Resolve wechatId from user's own openId (read-only, with silent retry on cold start)
            val userJson = postFormWithRetry(
                "$BASE_URL/kddz/electricmeterpost/index",
                mapOf("openId" to cleanOpenId)
            ) ?: return@withContext ElectricQueryResult(error = "连接电费系统失败，请稍后重试")

            if (userJson.optInt("code", -1) != 200) {
                val msg = userJson.optString("msg", "获取电费用户信息失败")
                return@withContext ElectricQueryResult(error = msg)
            }
            val userData = userJson.optJSONObject("data")
            val wechatId = userData?.optString("wechatId", "").orEmpty().trim()
            if (wechatId.isBlank()) {
                return@withContext ElectricQueryResult(error = "未找到对应的微信绑定信息，请确认链接是否来自学校官方公众号")
            }

            // 2. Fetch user's bound electric meters (read-only, with silent retry)
            val listJson = postFormWithRetry(
                "$BASE_URL/kddz/electricmeterpost/getBindListWx",
                mapOf("wechatUserId" to wechatId)
            ) ?: return@withContext ElectricQueryResult(error = "获取已绑定电表列表失败")

            if (listJson.optInt("code", -1) != 200) {
                return@withContext ElectricQueryResult(error = listJson.optString("msg", "获取电表列表失败"))
            }
            val arr = listJson.optJSONArray("data")
            if (arr == null || arr.length() == 0) {
                return@withContext ElectricQueryResult(error = "当前账号尚未在学校公众号中绑定宿舍电表")
            }

            // 3. Query live read-only balance for each bound meter (with automatic silent retry)
            val results = mutableListOf<ElectricMeterBalance>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val bindMeterId = item.optString("bindMeterId", "").trim()
                if (bindMeterId.isBlank()) continue
                val meterCode = item.optString("bindMeterCode", "").trim()
                val userName = item.optString("userName", "").trim()
                val userAddress = item.optString("userAddress", "").trim()
                val typeRemark = item.optString("elemeterTypeRemark", "").trim()
                val isAfterMoney = typeRemark.contains("后付费")
                val isThirdParty = typeRemark.contains("三方表")

                if (i > 0) kotlinx.coroutines.delay(600)
                val qData = queryMeterWithRetry(cleanOpenId, wechatId, bindMeterId, isAfterMoney)
                results += ElectricMeterBalance(
                    meterId = bindMeterId,
                    meterCode = meterCode,
                    userName = userName,
                    userAddress = userAddress,
                    typeRemark = typeRemark,
                    isAfterMoney = isAfterMoney,
                    isThirdPartyMeter = isThirdParty,
                    remaining = qData?.optString("shengyu", "")?.trim().orEmpty().ifBlank { "未知" },
                    lightingRemaining = qData?.optString("zmShengyu", "")?.trim().orEmpty().ifBlank { "" },
                    totalUsed = qData?.optString("leiji", "")?.trim().orEmpty().ifBlank { "" },
                    unitPrice = qData?.optString("price", "")?.trim().orEmpty().ifBlank { "" },
                    status = qData?.optString("zhuangtai", "")?.trim().orEmpty().ifBlank { "未知" }
                )
            }
            ElectricQueryResult(meters = results)
        } catch (e: Exception) {
            ElectricQueryResult(error = "查询电费异常：${e.message ?: "请检查网络后重试"}")
        }
    }

    suspend fun querySingleMeter(
        openId: String,
        meter: ElectricMeterBalance
    ): ElectricMeterBalance = withContext(Dispatchers.IO) {
        val cleanOpenId = extractOpenId(openId)
        if (cleanOpenId.isBlank()) return@withContext meter
        try {
            val userJson = postForm(
                "$BASE_URL/kddz/electricmeterpost/index",
                mapOf("openId" to cleanOpenId)
            ) ?: return@withContext meter
            val wechatId = userJson.optJSONObject("data")?.optString("wechatId", "").orEmpty().trim()
            if (wechatId.isBlank()) return@withContext meter
            val qJson = postForm(
                "$BASE_URL/kddz/electricmeterpost/electricMeterQuery",
                mapOf(
                    "wechatUserId" to wechatId,
                    "electricUserUid" to meter.meterId,
                    "isAfterMoney" to if (meter.isAfterMoney) "1" else "0"
                )
            )
            val qData = if (qJson?.optInt("code", -1) == 200) qJson.optJSONObject("data") else null
            if (qData == null) return@withContext meter
            meter.copy(
                remaining = qData.optString("shengyu", "").trim().ifBlank { "未知" },
                lightingRemaining = qData.optString("zmShengyu", "").trim(),
                totalUsed = qData.optString("leiji", "").trim(),
                unitPrice = qData.optString("price", "").trim(),
                status = qData.optString("zhuangtai", "").trim().ifBlank { "未知" }
            )
        } catch (_: Exception) {
            meter
        }
    }

    private suspend fun queryMeterWithRetry(
        cleanOpenId: String,
        wechatId: String,
        bindMeterId: String,
        isAfterMoney: Boolean
    ): JSONObject? {
        val backoffMs = longArrayOf(0L, 1400L, 2200L)
        for (attempt in backoffMs.indices) {
            if (backoffMs[attempt] > 0L) {
                kotlinx.coroutines.delay(backoffMs[attempt])
                // Re-warm session before retry in case gateway dropped cold session
                runCatching {
                    postForm("$BASE_URL/kddz/electricmeterpost/index", mapOf("openId" to cleanOpenId))
                }
            }
            val qJson = runCatching {
                postForm(
                    "$BASE_URL/kddz/electricmeterpost/electricMeterQuery",
                    mapOf(
                        "wechatUserId" to wechatId,
                        "electricUserUid" to bindMeterId,
                        "isAfterMoney" to if (isAfterMoney) "1" else "0"
                    )
                )
            }.getOrNull()
            val qData = if (qJson?.optInt("code", -1) == 200) qJson.optJSONObject("data") else null
            val rem = qData?.optString("shengyu", "")?.trim().orEmpty()
            if (qData != null && rem.isNotBlank() && rem != "未知") {
                return qData
            }
        }
        return null
    }

    private suspend fun postFormWithRetry(
        url: String,
        params: Map<String, String>,
        maxAttempts: Int = 3
    ): JSONObject? {
        var last: JSONObject? = null
        repeat(maxAttempts) { attempt ->
            if (attempt > 0) kotlinx.coroutines.delay(900L * attempt)
            val res = runCatching { postForm(url, params) }.getOrNull()
            if (res != null && res.optInt("code", -1) == 200) return res
            if (res != null) last = res
        }
        return last
    }

    private fun postForm(url: String, params: Map<String, String>): JSONObject? {
        val fb = FormBody.Builder()
        params.forEach { (k, v) -> fb.add(k, v) }
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", HttpClients.USER_AGENT)
            .header("Origin", BASE_URL)
            .header("Referer", "$BASE_URL/kddz/")
            .header("Content-Type", "application/x-www-form-urlencoded")
            .post(fb.build())
            .build()
        return electricClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null
            else runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
        }
    }
}
