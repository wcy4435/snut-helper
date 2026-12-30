package com.snut.assistant.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import com.snut.assistant.widget.TodoWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ExpressPickupItem(
    val id: String,
    val code: String,
    val station: String,
    val locationHint: String,
    val receivedAtMillis: Long,
    val rawPreview: String
)

data class PickupScanResult(
    val scannedSmsCount: Int,
    val pending: List<ExpressPickupItem>,
    val pickedUp: List<ExpressPickupItem>
)

/**
 * 100% On-Device Offline Express Pickup-Code Parser (reads Android SMS inbox locally, zero network upload).
 * Multi-rule regex engine inspired by open-source Android pickup-code tools (Parcel / PickCode / PickupCodeGrabber),
 * supporting 菜鸟驿站, 丰巢, 兔喜生活, 妈妈驿站, 京东, 顺丰, 中通/圆通/申通/韵达/极兔/邮政/近邻宝/多多买菜.
 */
object PickupCodeHelper {
    private const val PREF_NAME = "snut_express_pickup_store"
    private const val KEY_PICKED_IDS = "picked_up_sms_ids"
    private const val LOOKBACK_DAYS = 5L
    private const val MAX_SMS_SCAN = 260

    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    private val expressKeywords = listOf(
        "取件码", "取货码", "提货码", "自提码", "取件密码", "取件号", "货架号", "凭码", "凭证码", "取包裹", "取件",
        "菜鸟", "丰巢", "兔喜", "妈妈驿站", "驿站", "快递柜", "自提柜", "近邻宝", "蜜蜂箱", "递易",
        "小兵驿站", "多多买菜", "顺丰", "京东", "中通", "圆通", "申通", "韵达", "极兔", "邮政", "EMS", "快递", "包裹"
    )
    private val strongPickupKeywords = listOf("取件码", "取货码", "提货码", "自提码", "取件密码", "取件号", "货架号", "凭码")
    private val rejectKeywords = listOf("验证码", "校验码", "动态码", "动态密码", "登录密码", "支付密码", "银行", "信用卡", "还款", "扣款")

    // Ordered extraction rules (most specific shelf/hyphenated codes first, then locker numeric/alphanumeric codes)
    private val codeRules = listOf(
        // 1. Explicit keyword + shelf hyphenated code: 取货码K-5-5432 / 取件码22-0113 / 1-2-3456 / A-08-12 / 货架号3-15
        Regex("""(?:取件码|取货码|提货码|自提码|取件密码|取件号|货架号|凭码|凭|编号)[为是：:\s【\[]*([A-Za-z0-9]{1,3}[-—][A-Za-z0-9]{1,4}(?:[-—][A-Za-z0-9]{1,5})?)"""),
        // 2. Explicit keyword + 4..8 alphanumeric/numeric locker code: 凭取件码864219 / 密码: 123456 / 取货码B1234
        Regex("""(?:取件码|取货码|提货码|自提码|取件密码|取件号|货架号|凭码|密码)[为是：:\s【\[]*([A-Za-z0-9]{4,8})(?![A-Za-z0-9])"""),
        // 3. Standalone 3-part shelf code (e.g. K-5-5432 or 1-2-3456 or A1-2-345) anywhere in an express SMS
        Regex("""(?<![A-Za-z0-9-])([A-Za-z0-9]{1,2}-[A-Za-z0-9]{1,2}-\d{2,5})(?![A-Za-z0-9-])"""),
        // 4. Standalone letter-prefixed 2-part shelf code (e.g. A-1024 / B1-203)
        Regex("""(?<![A-Za-z0-9-])([A-Za-z]\d{0,2}-\d{2,5})(?![A-Za-z0-9-])"""),
        // 5. "凭 123456 取/领/到" or "凭【123456】"
        Regex("""凭[：:\s【\[]*([A-Za-z0-9\-]{4,10})[】\]]*\s*(?:取|领|到|前往)""")
    )

    private val headerBracketRegex = Regex("""【([^】]{2,14})】""")
    private val locationRegex = Regex("""(?:已到|已存放于?|存放于?|送到|投递至|至|到|在|地址[：:]?)\s*([^，。；！\n]{3,28}?(?:驿站|快递柜|丰巢|菜鸟|兔喜|水果店|超市|服务点|网点|代收点|店内|店|楼|柜|门|点))""")

    fun hasSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getPickedIds(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_PICKED_IDS, emptySet())?.toSet() ?: emptySet()

    fun markPickedUp(context: Context, id: String) {
        val next = getPickedIds(context) + id
        prefs(context).edit().putStringSet(KEY_PICKED_IDS, next).apply()
        _version.value = System.currentTimeMillis()
        TodoWidgetProvider.updateAllWidgets(context)
    }

    fun unmarkPickedUp(context: Context, id: String) {
        val next = getPickedIds(context) - id
        prefs(context).edit().putStringSet(KEY_PICKED_IDS, next).apply()
        _version.value = System.currentTimeMillis()
        TodoWidgetProvider.updateAllWidgets(context)
    }

    fun loadPendingPickups(context: Context): List<ExpressPickupItem> =
        scanRecentPickups(context).pending

    fun loadPickedUpItems(context: Context): List<ExpressPickupItem> =
        scanRecentPickups(context).pickedUp

    fun scanRecentPickups(context: Context): PickupScanResult {
        val cutoff = System.currentTimeMillis() - LOOKBACK_DAYS * 24L * 3600_000L
        val results = mutableListOf<ExpressPickupItem>()
        val seenCodes = HashSet<String>()
        var scanned = 0

        if (hasSmsPermission(context)) {
            runCatching {
                val uri = Uri.parse("content://sms/inbox")
                val projection = arrayOf("_id", "body", "date")
                context.contentResolver.query(
                    uri,
                    projection,
                    "date >= ?",
                    arrayOf(cutoff.toString()),
                    "date DESC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex("_id")
                    val bodyIdx = cursor.getColumnIndex("body")
                    val dateIdx = cursor.getColumnIndex("date")
                    while (cursor.moveToNext() && scanned < MAX_SMS_SCAN) {
                        scanned++
                        val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty().trim() else continue
                        if (body.length < 6) continue
                        val smsId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else scanned.toString()
                        val dateMs = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L

                        val parsed = parseSmsBody(smsId, body, dateMs) ?: continue
                        if (seenCodes.add(parsed.code.uppercase())) {
                            results.add(parsed)
                        }
                    }
                }
            }
        }

        results.sortByDescending { it.receivedAtMillis }
        val picked = getPickedIds(context)
        return PickupScanResult(
            scannedSmsCount = scanned,
            pending = results.filter { it.id !in picked },
            pickedUp = results.filter { it.id in picked }
        )
    }

    internal fun parseSmsBody(smsId: String, body: String, dateMs: Long): ExpressPickupItem? {
        val hasExpressHint = expressKeywords.any { body.contains(it, ignoreCase = true) }
        if (!hasExpressHint) return null

        val hasStrongKeyword = strongPickupKeywords.any { body.contains(it) }
        if (!hasStrongKeyword && rejectKeywords.any { body.contains(it) }) return null
        // Skip "已签收/已取走" completion notifications that don't carry a pickup code
        if (!hasStrongKeyword && (body.contains("已取走") || body.contains("已签收") || body.contains("签收成功"))) {
            return null
        }

        val normalized = body.replace(Regex("[－–—‑]"), "-").replace('　', ' ')
        var extracted: String? = null
        for (rule in codeRules) {
            extracted = rule.findAll(normalized).map { it.groupValues[1].trim() }
                .firstOrNull { isValidPickupCode(it) }
            if (extracted != null) break
        }
        val code = extracted ?: return null

        val station = headerBracketRegex.find(body)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: inferBrandName(body)
        val locHint = locationRegex.find(body)?.groupValues?.getOrNull(1)?.trim()
            ?.take(28)
            .orEmpty()

        val stableId = "sms_${smsId}_${code.hashCode()}"
        val preview = body.replace(Regex("\\s+"), " ").take(48)
        return ExpressPickupItem(
            id = stableId,
            code = code,
            station = station,
            locationHint = locHint,
            receivedAtMillis = dateMs,
            rawPreview = preview
        )
    }

    private fun isValidPickupCode(candidate: String): Boolean {
        val minLen = if (candidate.contains('-')) 3 else 4
        if (candidate.length !in minLen..14) return false
        // Reject years like 2025, 2026
        if (candidate.matches(Regex("^20[2-3]\\d$"))) return false
        // Reject pure phone numbers or long tracking numbers
        if (candidate.matches(Regex("^1[3-9]\\d{9}$"))) return false
        if (candidate.matches(Regex("""(?:0?[1-9]|1[0-2])-(?:0?[1-9]|[12]\d|3[01])-20\d{2}"""))) return false
        // Must contain at least 2 digits
        if (candidate.count { it.isDigit() } < 2) return false
        return true
    }

    private fun inferBrandName(body: String): String = when {
        body.contains("菜鸟") -> "菜鸟驿站"
        body.contains("丰巢") -> "丰巢快递柜"
        body.contains("兔喜") -> "兔喜生活"
        body.contains("妈妈驿站") -> "妈妈驿站"
        body.contains("近邻宝") -> "近邻宝"
        body.contains("顺丰") -> "顺丰速运"
        body.contains("京东") -> "京东快递"
        body.contains("中通") -> "中通快递"
        body.contains("圆通") -> "圆通快递"
        body.contains("申通") -> "申通快递"
        body.contains("韵达") -> "韵达快递"
        body.contains("极兔") -> "极兔速递"
        body.contains("邮政") || body.contains("EMS", ignoreCase = true) -> "中国邮政"
        body.contains("多多买菜") -> "多多买菜"
        else -> "快递取件"
    }
}
