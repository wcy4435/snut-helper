package com.snut.assistant.data

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.snut.assistant.notification.NotificationHelper

data class PermissionStatusSnapshot(
    val notificationsEnabled: Boolean,
    val floatingNotificationEnabled: Boolean,
    val exactAlarmAllowed: Boolean,
    val batteryOptimizationIgnored: Boolean,
    /**
     * Strict desktop shortcut permission state on Xiaomi/MIUI/HyperOS (AppOps op=10017 == MODE_ALLOWED).
     * Null on non-Xiaomi OEMs where no standard system op exists.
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
            desktopShortcutGranted = checkXiaomiDesktopShortcut(context),
            brandLabel = WidgetPinHelper.detectBrandLabel(),
            oemKeepAliveGuide = oemGuide
        )
    }

    /**
     * Strictly checks MIUI / HyperOS "桌面快捷方式" (OP_INSTALL_SHORTCUT = 10017).
     * Returns true ONLY when AppOpsManager reports MODE_ALLOWED (0) — rejects MODE_IGNORED (1) and MODE_ASK (5).
     * Returns null on non-Xiaomi devices.
     */
    private fun checkXiaomiDesktopShortcut(context: Context): Boolean? {
        if (!WidgetPinHelper.isXiaomiFamily()) return null
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return null
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
            val result = method.invoke(appOps, 10017, Process.myUid(), context.packageName) as? Int
            result == AppOpsManager.MODE_ALLOWED
        }.getOrNull()
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startSafely(context, intent)
    }

    fun openFloatingNotificationSettings(context: Context) {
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
     * Opens Xiaomi/MIUI/HyperOS permission editor (for "桌面快捷方式" / background popups)
     * or falls back to OEM auto-start / app details.
     */
    fun openOemAutoStartOrPermissionSettings(context: Context) {
        val candidates = mutableListOf<Intent>()
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> {
                candidates.add(Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    putExtra("extra_pkgname", context.packageName)
                })
                candidates.add(Intent().apply {
                    component = ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    )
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
                        "com.oplus.battery",
                        "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"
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
