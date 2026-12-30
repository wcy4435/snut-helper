package com.snut.assistant.data

import android.app.AppOpsManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.widget.RemoteViews
import android.widget.Toast
import com.snut.assistant.R
import com.snut.assistant.widget.CourseCompactWidgetProvider
import com.snut.assistant.widget.HomeworkReminderWidgetProvider
import com.snut.assistant.widget.TodoWidgetProvider
import com.snut.assistant.widget.TodayCourseLargeWidgetProvider
import com.snut.assistant.widget.TodayCourseWidgetProvider

enum class OemFamily { XIAOMI, OPPO, VIVO, HUAWEI, HONOR, SAMSUNG, MEIZU, OTHER }

enum class WidgetSizeOption {
    COMPACT_2X2,
    LARGE_4X2,
    HOMEWORK_2X2,
    COURSE_ONLY_2X2,
    FRIEND_2X2,
    TODO_2X2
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

    fun detectFamily(): OemFamily {
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> OemFamily.XIAOMI
            m.contains("oppo") || m.contains("oneplus") || m.contains("realme") -> OemFamily.OPPO
            m.contains("vivo") || m.contains("iqoo") -> OemFamily.VIVO
            m.contains("honor") -> OemFamily.HONOR
            m.contains("huawei") -> OemFamily.HUAWEI
            m.contains("samsung") -> OemFamily.SAMSUNG
            m.contains("meizu") -> OemFamily.MEIZU
            else -> OemFamily.OTHER
        }
    }

    /** OEM launchers that gate requestPinAppWidget behind a per-app "桌面快捷方式" permission or store whitelist. */
    fun needsShortcutPermission(): Boolean = when (detectFamily()) {
        OemFamily.XIAOMI, OemFamily.OPPO, OemFamily.VIVO, OemFamily.MEIZU -> true
        else -> false
    }

    /**
     * Best-effort check for whether "桌面快捷方式" permission is explicitly allowed or blocked.
     * Returns true/false when reliably detectable (Xiaomi AppOps 10017 or ColorOS secure setting), or null if unknown.
     */
    fun checkShortcutPermission(context: Context): Boolean? = when (detectFamily()) {
        OemFamily.XIAOMI -> runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return null
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
            (method.invoke(appOps, 10017, Process.myUid(), context.packageName) as? Int) == AppOpsManager.MODE_ALLOWED
        }.getOrNull()

        OemFamily.OPPO -> runCatching {
            val raw = Settings.Secure.getString(context.contentResolver, "launcher_shortcut_permission_settings")
                ?: return null
            val escaped = Regex.escape(context.packageName)
            val m = Regex("""(?:^|[;,\s])$escaped\s*[,:=]\s*([01])""").find(raw) ?: return null
            m.groupValues[1] == "1"
        }.getOrNull()

        else -> null
    }

    fun interceptReason(): String = when (detectFamily()) {
        OemFamily.XIAOMI -> "MIUI / HyperOS 需将「桌面快捷方式」设为「始终允许」；开启后部分机型会直接静默放至空白桌面页。"
        OemFamily.OPPO -> "ColorOS（OPPO / 一加 / Realme）对未上架软件商店的 App 常在桌面侧拦截一键添加（或需先在「权限」中开启「创建桌面快捷方式」）。"
        OemFamily.VIVO -> "OriginOS / Funtouch（vivo / iQOO）对未接入 vivo 原子组件开放平台的 App 会拦截一键添加，请直接滑到桌面底部「安卓小组件」手动拖出。"
        OemFamily.MEIZU -> "Flyme 需在权限管理中允许「桌面快捷方式」后再尝试一键添加。"
        OemFamily.HUAWEI, OemFamily.HONOR -> "华为 / 荣耀若当前桌面页已满，系统不会自动新建一页而是直接拦截失败；请先切到有空位的桌面页再试，或按下方步骤手动添加。"
        OemFamily.SAMSUNG -> "One UI 未响应一键添加（可能开启了「锁定主屏幕布局」），可长按桌面手动添加。"
        OemFamily.OTHER -> "当前桌面未响应一键添加请求，请按下方步骤手动添加。"
    }

    /**
     * Best-effort deep link to the OEM per-app permission page containing "桌面快捷方式".
     * ColorOS 13–15 moved permissions to `com.oplus.securitypermission`; newer versions may enforce
     * OPPO_COMPONENT_SAFE and fall through cleanly to standard App Details -> 权限.
     */
    fun openShortcutPermissionSettings(context: Context) {
        val shortcutTip = when (detectFamily()) {
            OemFamily.XIAOMI -> "👉 请找到「桌面快捷方式」并设置为「始终允许」"
            OemFamily.OPPO -> "👉 请找到「创建桌面快捷方式」并设为「允许」（如无此项可回桌面底部「插件」手动拖出）"
            OemFamily.VIVO -> "👉 请找到「桌面快捷方式」设为「允许」（OriginOS 推荐回桌面底部「传统小组件」手动拖出）"
            else -> "👉 请在权限列表中找到「桌面快捷方式」并设为「允许」"
        }
        runCatching {
            Toast.makeText(context.applicationContext, shortcutTip, Toast.LENGTH_LONG).show()
        }
        val pkg = context.packageName
        val candidates = mutableListOf<Intent>()
        when (detectFamily()) {
            OemFamily.XIAOMI -> {
                candidates += Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                    putExtra("extra_pkgname", pkg)
                }
                candidates += Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.AppPermissionsEditorActivity")
                    putExtra("extra_pkgname", pkg)
                }
                candidates += Intent("miui.intent.action.APP_PERM_EDITOR").apply { putExtra("extra_pkgname", pkg) }
            }
            OemFamily.OPPO -> {
                candidates += Intent().apply {
                    setClassName("com.oplus.securitypermission", "com.oplusos.securitypermission.permission.PermissionAppAllPermissionActivity")
                    putExtra("packageName", pkg)
                    putExtra("package_name", pkg)
                }
                candidates += Intent().apply {
                    setClassName("com.coloros.securitypermission", "com.coloros.securitypermission.permission.PermissionAppAllPermissionActivity")
                    putExtra("packageName", pkg)
                    putExtra("package_name", pkg)
                }
                candidates += Intent().apply {
                    setClassName("com.oplus.safecenter", "com.oplus.safecenter.permission.PermissionAppAllPermissionActivity")
                    putExtra("packageName", pkg)
                }
                candidates += Intent().apply {
                    setClassName("com.coloros.safecenter", "com.coloros.safecenter.permission.PermissionAppAllPermissionActivity")
                    putExtra("packageName", pkg)
                }
                candidates += Intent().apply {
                    setClassName("com.coloros.safecenter", "com.coloros.safecenter.permission.singlepage.PermissionSinglePageActivity")
                    putExtra("packageName", pkg)
                }
            }
            OemFamily.VIVO -> {
                candidates += Intent().apply {
                    setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity")
                    putExtra("packagename", pkg)
                    putExtra("packageName", pkg)
                }
                candidates += Intent().apply {
                    setClassName("com.iqoo.secure", "com.iqoo.secure.safeguard.SoftPermissionDetailActivity")
                    putExtra("packagename", pkg)
                }
                candidates += Intent().apply {
                    setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.PurviewTabActivity")
                    putExtra("packagename", pkg)
                }
            }
            OemFamily.HUAWEI -> {
                candidates += Intent().apply {
                    setClassName("com.huawei.systemmanager", "com.huawei.permissionmanager.ui.SingleAppActivity")
                    putExtra("packageName", pkg)
                }
            }
            OemFamily.HONOR -> {
                candidates += Intent().apply {
                    setClassName("com.hihonor.systemmanager", "com.hihonor.permissionmanager.ui.SingleAppActivity")
                    putExtra("packageName", pkg)
                }
            }
            OemFamily.MEIZU -> {
                candidates += Intent("com.meizu.safe.security.SHOW_APP_PERM").apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                    putExtra("packagename", pkg)
                    putExtra("packageName", pkg)
                }
                candidates += Intent("com.meizu.safe.security.SHOW_APPSEC").apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                    putExtra("packageName", pkg)
                }
            }
            else -> Unit
        }
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) return
        }
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun goToHomeScreen(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun widgetCount(context: Context): Int {
        val mgr = AppWidgetManager.getInstance(context)
        return mgr.getAppWidgetIds(ComponentName(context, TodayCourseWidgetProvider::class.java)).size +
            mgr.getAppWidgetIds(ComponentName(context, TodayCourseLargeWidgetProvider::class.java)).size +
            mgr.getAppWidgetIds(ComponentName(context, HomeworkReminderWidgetProvider::class.java)).size +
            mgr.getAppWidgetIds(ComponentName(context, com.snut.assistant.widget.FriendCourseWidgetProvider::class.java)).size +
            mgr.getAppWidgetIds(ComponentName(context, CourseCompactWidgetProvider::class.java)).size +
            mgr.getAppWidgetIds(ComponentName(context, TodoWidgetProvider::class.java)).size
    }

    fun manualAddGuide(): String = when (detectFamily()) {
        OemFamily.XIAOMI ->
            "1. 桌面双指捏合（或长按空白处）→ 点底部「添加小部件」进入小部件中心；\n" +
                "2. 点右上角搜索，或下滑「支持小部件应用 → 全部」/ 拉到最底部点击「安卓小部件」；\n" +
                "3. 搜索或找到「陕理工助手」，选择样式长按拖到桌面（如未显示先打开一次 App 即可）。"
        OemFamily.OPPO ->
            "1. 桌面空白处双指捏合（或长按空白处），点左上角「+」或底部「卡片」进入「卡片中心」；\n" +
                "2. 在卡片中心页面一直滑到最底部，点击「插件」（第三方小部件都在这里）；\n" +
                "3. 找到「陕理工助手」，选择尺寸点击或拖到桌面（加完长按边缘可调大小）。"
        OemFamily.VIVO ->
            "1. 桌面双指捏合点底部「原子组件 / 组件」（探索桌面可从底部上滑打开组件库）；\n" +
                "2. 在组件库一直拉到最底部「其他小组件 / 传统小组件」（或搜「陕理工助手」）展开后长按拖入桌面。"
        OemFamily.HUAWEI ->
            "1. 先切到有空位的桌面页（满格时华为不会自动新建页），双指捏合点底部「服务卡片」；\n" +
                "2. 向下滑到底部点击「窗口小工具」→ 找到「陕理工助手」点击或拖到桌面。"
        OemFamily.HONOR ->
            "1. 桌面双指捏合点底部「桌面卡片」（或「窗口小工具」）；\n" +
                "2. 下滑到底部点击「经典小工具」→ 找到「陕理工助手」选择卡片样式添加到桌面。"
        OemFamily.SAMSUNG ->
            "1. 长按桌面空白处（或双指捏合）→ 点击底部「小组件」；\n" +
                "2. 点顶部放大镜搜「陕理工助手」→ 展开样式后点「添加」或长按拖到桌面（同尺寸支持叠放）。"
        OemFamily.MEIZU ->
            "1. 长按桌面空白处（或双指捏合）→ 点击底部「添加小部件 / 插件」；\n" +
                "2. 列表找到或搜索「陕理工助手」→ 展开尺寸后长按拖到桌面空白处。"
        OemFamily.OTHER ->
            "在手机桌面空白处长按或双指捏合 → 点击「小部件 / 微件 / 小组件」→ 找到「陕理工助手」拖动到桌面。"
    }

    fun requestPin(context: Context, size: WidgetSizeOption): PinWidgetResult {
        val brand = detectBrandLabel()
        val guide = manualAddGuide()
        val providerClass = when (size) {
            WidgetSizeOption.COMPACT_2X2 -> TodayCourseWidgetProvider::class.java
            WidgetSizeOption.LARGE_4X2 -> TodayCourseLargeWidgetProvider::class.java
            WidgetSizeOption.HOMEWORK_2X2 -> HomeworkReminderWidgetProvider::class.java
            WidgetSizeOption.FRIEND_2X2 -> com.snut.assistant.widget.FriendCourseWidgetProvider::class.java
            WidgetSizeOption.COURSE_ONLY_2X2 -> CourseCompactWidgetProvider::class.java
            WidgetSizeOption.TODO_2X2 -> TodoWidgetProvider::class.java
        }
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, providerClass)
        val previewLayout = when (size) {
            WidgetSizeOption.COMPACT_2X2 -> R.layout.widget_today_courses
            WidgetSizeOption.LARGE_4X2 -> R.layout.widget_today_courses_large
            WidgetSizeOption.HOMEWORK_2X2 -> R.layout.widget_homework_reminder
            WidgetSizeOption.FRIEND_2X2, WidgetSizeOption.COURSE_ONLY_2X2 -> R.layout.widget_course_compact
            WidgetSizeOption.TODO_2X2 -> R.layout.widget_todo_list
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
            val callbackIntent = Intent(context, WidgetPinnedReceiver::class.java).apply {
                action = ACTION_WIDGET_PINNED
                putExtra(
                    "widget_label",
                    when (size) {
                        WidgetSizeOption.COMPACT_2X2 -> "课表与作业"
                        WidgetSizeOption.LARGE_4X2 -> "课表与作业双列"
                        WidgetSizeOption.HOMEWORK_2X2 -> "待交作业"
                        WidgetSizeOption.FRIEND_2X2 -> "好友课表"
                        WidgetSizeOption.COURSE_ONLY_2X2 -> "每日课表"
                        WidgetSizeOption.TODO_2X2 -> "待办清单"
                    }
                )
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            val successCallback = PendingIntent.getBroadcast(context, size.ordinal + 701, callbackIntent, flags)
            // Some OEM launchers (ColorOS / One UI) render the confirm dialog from this preview
            val extras = Bundle().apply {
                runCatching {
                    putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, RemoteViews(context.packageName, previewLayout))
                }
            }
            val ok = runCatching {
                appWidgetManager.requestPinAppWidget(provider, extras, successCallback)
            }.recoverCatching {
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

    fun hasAnyWidgetAdded(context: Context): Boolean = widgetCount(context) > 0

    private const val ACTION_WIDGET_PINNED = "com.snut.assistant.widget.ACTION_WIDGET_PINNED"
}

class WidgetPinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val label = intent?.getStringExtra("widget_label") ?: "桌面小部件"
        Toast.makeText(context, "✅ 「$label」已添加到桌面！", Toast.LENGTH_LONG).show()
    }
}
