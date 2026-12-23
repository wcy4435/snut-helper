package com.snut.assistant.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.snut.assistant.notification.NotificationHelper

data class PermissionStatusSnapshot(
    val notificationsEnabled: Boolean,
    val floatingNotificationEnabled: Boolean,
    val exactAlarmAllowed: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val dndPolicyGranted: Boolean,
    val cameraGranted: Boolean,
    val smsGranted: Boolean,
    /**
     * Strict desktop shortcut permission state where OEM exposes a reliable check
     * (Xiaomi AppOps 10017 == MODE_ALLOWED, ColorOS launcher_shortcut_permission_settings); null if unknown.
     */
    val desktopShortcutGranted: Boolean?,
    val brandLabel: String,
    val oemKeepAliveGuide: String
)

/**
 * Real-time permission checker & OEM-aware deep-link launcher for
 * Notifications, Exact Alarms, Battery Optimization, Auto-start, and Xiaomi Shortcut permission.
 */
object PermissionGuideHelper {

    fun inspect(context: Context): PermissionStatusSnapshot {
        NotificationHelper.ensureChannels(context)
        val notifOk = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val floatingOk = if (!notifOk) {
            false
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val courseCh = nm?.getNotificationChannel(NotificationHelper.CHANNEL_COURSE)
            val hwCh = nm?.getNotificationChannel(NotificationHelper.CHANNEL_HOMEWORK)
            val courseHigh = (courseCh?.importance ?: NotificationManager.IMPORTANCE_NONE) >= NotificationManager.IMPORTANCE_HIGH
            val hwHigh = (hwCh?.importance ?: NotificationManager.IMPORTANCE_NONE) >= NotificationManager.IMPORTANCE_HIGH
            courseHigh && hwHigh
        } else {
            true
        }
        val exactOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            am?.canScheduleExactAlarms() ?: true
        } else {
            true
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryOk = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        val nmForDnd = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndOk = nmForDnd?.isNotificationPolicyAccessGranted ?: false
        val cameraOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val smsOk = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        val oemGuide = when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ->
                "小米/红米：开启「自启动」+ 省电策略选「无限制」+ 权限管理开启「桌面快捷方式」（小部件必开）。"
            m.contains("huawei") || m.contains("honor") ->
                "华为/荣耀：应用启动管理 → 关闭「自动管理」→ 手动开启「允许自启动、允许后台活动」。"
            m.contains("oppo") || m.contains("oneplus") || m.contains("realme") ->
                "OPPO/一加/Realme：耗电管理 → 允许「完全后台行为」+ 允许「自启动」。"
            m.contains("vivo") || m.contains("iqoo") ->
                "vivo/iQOO：电池 → 后台耗电管理选「允许后台高耗电」+ 开启「自启动」。"
            else ->
                "请在系统应用详情中允许后台运行并关闭电池优化，确保上课提醒与小部件准点刷新。"
        }

        return PermissionStatusSnapshot(
            notificationsEnabled = notifOk,
            floatingNotificationEnabled = floatingOk,
            exactAlarmAllowed = exactOk,
            batteryOptimizationIgnored = batteryOk,
            dndPolicyGranted = dndOk,
            cameraGranted = cameraOk,
            smsGranted = smsOk,
            desktopShortcutGranted = WidgetPinHelper.checkShortcutPermission(context),
            brandLabel = WidgetPinHelper.detectBrandLabel(),
            oemKeepAliveGuide = oemGuide
        )
    }

    fun openDndPolicySettings(context: Context) {
        showJumpHint(context, "👉 请授予「勿扰权限」，用于上课自动静音、下课自动恢复响铃")
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!startSafely(context, intent)) {
            openAppDetails(context)
        }
    }

    fun openCameraSettings(context: Context) {
        showJumpHint(context, "👉 请开启「相机」权限，仅用于面对面扫描课表二维码")
        openAppDetails(context)
    }

    fun openSmsSettings(context: Context) {
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) {
            showJumpHint(context, "👉 小米/澎湃请同时开启「短信」与「通知类短信」（若灰掉请先到应用信息右上角⋮点允许受限制的设置）")
            val miuiPerm = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                setClassName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity"
                )
                putExtra("extra_pkgname", context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(miuiPerm); true }.getOrDefault(false)) return
        } else {
            showJumpHint(context, "👉 请开启「短信」权限，仅本机离线识别近 5 天快递取件码，绝不上传")
        }
        openAppDetails(context)
    }

    private fun showJumpHint(context: Context, message: String) {
        runCatching {
            Toast.makeText(context.applicationContext, message, Toast.LENGTH_LONG).show()
        }
    }

    fun openNotificationSettings(context: Context) {
        showJumpHint(context, "👉 请开启「允许通知」，确保课前与作业 DDL 提醒正常送达")
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startSafely(context, intent)
    }

    fun floatingNotificationTitle(): String = when (WidgetPinHelper.detectFamily()) {
        OemFamily.OPPO -> "2. 横幅通知（顶部弹出）"
        OemFamily.HUAWEI, OemFamily.HONOR -> "2. 横幅通知"
        OemFamily.SAMSUNG -> "2. 弹出窗口 / 简要弹窗"
        OemFamily.VIVO -> "2. 悬浮通知（提醒方式）"
        else -> "2. 悬浮通知（横幅）"
    }

    fun floatingNotificationGuide(): String = when (WidgetPinHelper.detectFamily()) {
        OemFamily.OPPO -> "ColorOS 中叫「横幅」：点右侧进入后勾选「横幅 / 顶部弹出」与锁屏显示"
        OemFamily.VIVO -> "OriginOS 路径：进入后点「提醒方式」→ 开启「悬浮通知」与锁屏显示"
        OemFamily.HUAWEI, OemFamily.HONOR -> "华为/荣耀路径：进入后打开「横幅通知」（顶部弹出提醒）"
        OemFamily.XIAOMI -> "HyperOS/MIUI 路径：进入后打开「悬浮通知」与「锁屏通知」"
        OemFamily.SAMSUNG -> "One UI 路径：进入后开启「以弹出窗口形式显示」"
        else -> "进入渠道页后开启「悬浮通知 / 横幅通知 / 顶部弹出」"
    }

    fun openFloatingNotificationSettings(context: Context) {
        val tip = when (WidgetPinHelper.detectFamily()) {
            OemFamily.OPPO -> "👉 ColorOS 请开启「横幅」（屏幕顶部弹出通知）与「锁屏通知」"
            OemFamily.VIVO -> "👉 OriginOS 请进入「提醒方式」并开启「悬浮通知」"
            OemFamily.HUAWEI, OemFamily.HONOR -> "👉 请打开「横幅通知」与「锁屏通知」，避免提醒被折叠"
            OemFamily.XIAOMI -> "👉 请打开「悬浮通知」与「锁屏通知」，避免上课/作业提醒被折叠"
            OemFamily.SAMSUNG -> "👉 请开启「以弹出窗口形式显示」与响铃/震动"
            else -> "👉 请打开「悬浮通知 / 横幅通知」与锁屏显示，避免提醒被折叠"
        }
        showJumpHint(context, tip)
        NotificationHelper.ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val chIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, NotificationHelper.CHANNEL_COURSE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(chIntent); true }.getOrDefault(false)) return
        }
        openNotificationSettings(context)
    }

    fun openExactAlarmSettings(context: Context) {
        showJumpHint(context, "👉 请开启「允许设置闹钟和提醒」，保障课前/作业准点推送")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafely(context, intent)) return
        }
        openAppDetails(context)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val batteryTip = when (WidgetPinHelper.detectFamily()) {
            OemFamily.XIAOMI -> "👉 请在省电策略中设置为「无限制」（或点允许忽略电池优化）"
            OemFamily.OPPO -> "👉 请设置为「无限制 / 允许完全后台行为」，避免后台被清理"
            OemFamily.VIVO -> "👉 请设置为「无限制 / 允许后台高耗电」，避免小部件停止刷新"
            OemFamily.HUAWEI, OemFamily.HONOR -> "👉 请关闭「自动管理」并设为「无限制 / 允许后台活动」"
            else -> "👉 请将电池优化设置为「无限制 / 不优化」"
        }
        showJumpHint(context, batteryTip)
        // Direct system dialog ("Allow app to always run in background?") without resolveActivity block on API 30+
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedDirect = runCatching {
            context.startActivity(direct)
            true
        }.getOrDefault(false)
        if (openedDirect) return

        val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(listIntent); true }.getOrDefault(false)) return
        openAppDetails(context)
    }

    /**
     * Opens the OEM per-app permission editor directly (for "桌面快捷方式" / "创建桌面快捷方式").
     */
    fun openShortcutPermissionSettings(context: Context) {
        WidgetPinHelper.openShortcutPermissionSettings(context)
    }

    /**
     * Opens the OEM Auto-Start ("自启动") management page directly, separated from permission editor.
     */
    fun openAutoStartSettings(context: Context) {
        val autoStartTip = when (WidgetPinHelper.detectFamily()) {
            OemFamily.XIAOMI -> "👉 请在列表中找到「陕理工助手」并打开「自启动」开关"
            OemFamily.OPPO -> "👉 请在「允许自启动」列表中找到「陕理工助手」并开启"
            OemFamily.VIVO -> "👉 请在「自启动」列表中找到「陕理工助手」并开启开关"
            OemFamily.HUAWEI, OemFamily.HONOR -> "👉 请找到「陕理工助手」关闭自动管理，开启「允许自启动」"
            else -> "👉 请在列表中找到「陕理工助手」并开启后台自启动"
        }
        showJumpHint(context, autoStartTip)
        val pkg = context.packageName
        val candidates = mutableListOf<Intent>()
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> {
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    )
                })
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartDetailManagementActivity"
                    )
                    putExtra("extra_pkgname", pkg)
                    putExtra("packageName", pkg)
                })
                candidates.add(Intent("miui.intent.action.OP_AUTO_START").apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                })
            }
            m.contains("huawei") -> {
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                    )
                })
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"
                    )
                })
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.optimize.process.ProtectActivity"
                    )
                })
            }
            m.contains("honor") -> {
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.hihonor.systemmanager",
                        "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                    )
                })
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.hihonor.systemmanager",
                        "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity"
                    )
                })
            }
            m.contains("oppo") || m.contains("oneplus") || m.contains("realme") -> {
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.startupapp.StartupAppListActivity"
                    )
                })
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.oplus.safecenter",
                        "com.oplus.safecenter.startupapp.StartupAppListActivity"
                    )
                })
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                    )
                })
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.oppo.safe",
                        "com.oppo.safe.permission.startup.StartupAppListActivity"
                    )
                })
            }
            m.contains("vivo") || m.contains("iqoo") -> {
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"
                    )
                })
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                    )
                })
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
                    )
                })
            }
            m.contains("meizu") -> {
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.meizu.safe",
                        "com.meizu.safe.permission.SmartBGActivity"
                    )
                })
            }
        }

        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return
        }
        openAppDetails(context)
    }

    fun openAppDetails(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startSafely(context, intent)
    }

    private fun startSafely(context: Context, intent: Intent): Boolean {
        return runCatching {
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
