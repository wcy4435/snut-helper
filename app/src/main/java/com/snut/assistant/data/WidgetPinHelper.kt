package com.snut.assistant.data

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import com.snut.assistant.widget.TodayCourseLargeWidgetProvider
import com.snut.assistant.widget.TodayCourseWidgetProvider

enum class WidgetSizeOption {
    COMPACT_2X2,
    LARGE_4X2
}

data class PinWidgetResult(
    val requested: Boolean,
    val needsMiuiShortcutHint: Boolean,
    val manufacturerName: String,
    val manualGuide: String
)

/**
 * Cross-OEM one-tap home screen widget pinning helper.
 * Handles Android 8+ requestPinAppWidget + Xiaomi/MIUI/HyperOS shortcut permission quirk
 * + Huawei/Honor/OPPO/vivo/Samsung OEM-specific manual fallback guidance.
 */
object WidgetPinHelper {

    fun detectBrandLabel(): String {
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> "小米 / Redmi（HyperOS / MIUI）"
            m.contains("huawei") -> "华为（HarmonyOS / EMUI）"
            m.contains("honor") -> "荣耀（MagicOS）"
            m.contains("oppo") || m.contains("oneplus") || m.contains("realme") -> "OPPO / 一加 / Realme（ColorOS）"
            m.contains("vivo") || m.contains("iqoo") -> "vivo / iQOO（OriginOS）"
            m.contains("samsung") -> "三星（One UI）"
            m.contains("meizu") -> "魅族（Flyme）"
            else -> Build.MANUFACTURER.ifBlank { "安卓设备" }
        }
    }

    fun isXiaomiFamily(): Boolean {
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        return m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")
    }

    fun manualAddGuide(): String {
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ->
                "1. 先在下方点「去开桌面快捷方式权限」并设为「始终允许」后再点一键添加；\n2. 或直接在手机桌面双指捏合 → 点击「添加小部件」→ 滑到底部「安卓小部件」→ 找到「陕理工助手」拖到桌面。"
            m.contains("huawei") ->
                "在桌面双指捏合 → 点击底部「服务卡片」→ 滑到底部点击「窗口小工具」→ 找到「陕理工助手」添加到桌面。"
            m.contains("honor") ->
                "在桌面双指捏合 → 点击「卡片」→ 滑到底部「经典小组件」→ 找到「陕理工助手」添加到桌面。"
            m.contains("oppo") || m.contains("oneplus") || m.contains("realme") ->
                "在桌面双指捏合 → 点击左上角「+」或「插件」→ 下滑找到「陕理工助手」→ 点击添加到桌面。"
            m.contains("vivo") || m.contains("iqoo") ->
                "在桌面双指捏合（或上滑打开原子组件库）→ 滑到底部「安卓小组件」→ 找到「陕理工助手」拖到桌面。"
            else ->
                "在手机桌面空白处长按或双指捏合 → 点击「小部件 / 微件」→ 找到「陕理工助手」拖动到桌面。"
        }
    }

    fun requestPin(context: Context, size: WidgetSizeOption): PinWidgetResult {
        val brand = detectBrandLabel()
        val guide = manualAddGuide()
        val providerClass = when (size) {
            WidgetSizeOption.COMPACT_2X2 -> TodayCourseWidgetProvider::class.java
            WidgetSizeOption.LARGE_4X2 -> TodayCourseLargeWidgetProvider::class.java
        }
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, providerClass)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
            val callbackIntent = Intent(context, WidgetPinnedReceiver::class.java).apply {
                putExtra("widget_label", if (size == WidgetSizeOption.LARGE_4X2) "4×2 全天大号小部件" else "2×2 轻量小部件")
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            val successCallback = PendingIntent.getBroadcast(context, size.ordinal + 701, callbackIntent, flags)
            val ok = runCatching {
                appWidgetManager.requestPinAppWidget(provider, null, successCallback)
            }.getOrDefault(false)

            return PinWidgetResult(
                requested = ok,
                needsMiuiShortcutHint = ok && isXiaomiFamily(),
                manufacturerName = brand,
                manualGuide = guide
            )
        }

        return PinWidgetResult(
            requested = false,
            needsMiuiShortcutHint = false,
            manufacturerName = brand,
            manualGuide = guide
        )
    }

    fun hasAnyWidgetAdded(context: Context): Boolean {
        val mgr = AppWidgetManager.getInstance(context)
        val count2x2 = mgr.getAppWidgetIds(ComponentName(context, TodayCourseWidgetProvider::class.java)).size
        val count4x2 = mgr.getAppWidgetIds(ComponentName(context, TodayCourseLargeWidgetProvider::class.java)).size
        return (count2x2 + count4x2) > 0
    }
}

class WidgetPinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val label = intent?.getStringExtra("widget_label") ?: "桌面小部件"
        Toast.makeText(context, "✅ 「$label」已添加到桌面！", Toast.LENGTH_LONG).show()
    }
}
