package com.example.gamified_todo

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.Settings
import android.view.WindowManager
import androidx.core.app.NotificationManagerCompat
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.util.Calendar

class MainActivity : FlutterActivity() {

    companion object {
        private const val CHANNEL_NAME = "com.example.gamified_todo/native_alarm"

        @Volatile
        var isAppForeground: Boolean = false
            private set

        @Volatile
        private var methodChannel: MethodChannel? = null
        private val mainHandler = Handler(Looper.getMainLooper())

        fun notifyPendingActionsIfAttached() {
            mainHandler.post {
                try {
                    methodChannel?.invokeMethod("onPendingActionsAvailable", null)
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        AlarmNotificationHelper.ensureChannels(this)
        KeepAliveForegroundService.syncState(this)
    }

    override fun onResume() {
        super.onResume()
        isAppForeground = true
        notifyPendingActionsIfAttached()
    }

    override fun onPause() {
        isAppForeground = false
        super.onPause()
    }

    override fun onDestroy() {
        isAppForeground = false
        methodChannel = null
        super.onDestroy()
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val channel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL_NAME)
        methodChannel = channel

        channel.setMethodCallHandler { call, result ->
            when (call.method) {
                "scheduleAlarm" -> {
                    val args = call.arguments as? Map<*, *>
                    if (args == null) {
                        result.success(false)
                        return@setMethodCallHandler
                    }
                    val id = args["id"] as? String ?: ""
                    val type = args["type"] as? String ?: "alarm"
                    val title = args["title"] as? String ?: ""
                    val body = args["body"] as? String ?: ""
                    val triggerAtMillis = (args["triggerAtMillis"] as? Number)?.toLong() ?: 0L
                    val coinReward = (args["coinReward"] as? Number)?.toInt() ?: 0
                    val ringtonePath = args["ringtonePath"] as? String
                    val isDaily = args["isDaily"] as? Boolean ?: false
                    val hour = (args["hour"] as? Number)?.toInt() ?: 9
                    val minute = (args["minute"] as? Number)?.toInt() ?: 0

                    val entry = NativeAlarmEntry(
                        id = id,
                        intId = NativeAlarmEntry.computeIntId(id, type),
                        type = type,
                        title = title,
                        body = body,
                        triggerAtMillis = triggerAtMillis,
                        coinReward = coinReward,
                        ringtonePath = ringtonePath,
                        isDaily = isDaily,
                        hour = hour,
                        minute = minute
                    )
                    val ok = AlarmScheduler.schedule(this, entry, syncGuardian = true)
                    result.success(ok)
                }

                "cancelAlarm" -> {
                    val id = call.argument<String>("id") ?: ""
                    val type = call.argument<String>("type")
                    AlarmScheduler.cancel(this, id, type, syncGuardian = true)
                    result.success(true)
                }

                "cancelAllAlarms" -> {
                    AlarmScheduler.cancelAll(this)
                    result.success(true)
                }

                "syncGuardian" -> {
                    KeepAliveForegroundService.syncState(this)
                    result.success(true)
                }

                "setGuardianEnabled" -> {
                    val enabled = call.argument<Boolean>("enabled") ?: true
                    AlarmStorage.setGuardianEnabled(this, enabled)
                    KeepAliveForegroundService.syncState(this)
                    result.success(true)
                }

                "stopActiveAlarm" -> {
                    AlarmForegroundService.stopAlarm(this)
                    result.success(true)
                }

                "consumePendingActions" -> {
                    result.success(AlarmStorage.consumePendingActionsJson(this))
                }

                "getPendingAlarmsCount" -> {
                    val count = AlarmStorage.getAllAlarms(this).size
                    result.success(count)
                }

                "getPermissionStatuses" -> {
                    result.success(getPermissionStatuses())
                }

                "openExactAlarmSettings" -> {
                    openExactAlarmSettings()
                    result.success(true)
                }

                "openFullScreenIntentSettings" -> {
                    openFullScreenIntentSettings()
                    result.success(true)
                }

                "openBatterySettings" -> {
                    openBatterySettings()
                    result.success(true)
                }

                "openOverlaySettings" -> {
                    openOverlaySettings()
                    result.success(true)
                }

                "openAppNotificationSettings" -> {
                    openNotificationSettings()
                    result.success(true)
                }

                "openAutoStartOrAppDetails" -> {
                    openAutoStartOrDetails()
                    result.success(true)
                }

                "openAppDetails" -> {
                    openAppDetailsSettings()
                    result.success(true)
                }

                "getDeviceInfo" -> {
                    result.success(
                        mapOf(
                            "manufacturer" to (Build.MANUFACTURER ?: ""),
                            "brand" to (Build.BRAND ?: ""),
                            "model" to (Build.MODEL ?: ""),
                            "sdkInt" to Build.VERSION.SDK_INT
                        )
                    )
                }

                "setSystemAlarm" -> {
                    val hour = call.argument<Int>("hour") ?: 0
                    val minute = call.argument<Int>("minute") ?: 0
                    val message = call.argument<String>("message") ?: "Bounty-Do"
                    result.success(setSystemClockAlarm(hour, minute, message))
                }

                "setSystemClockSyncEnabled" -> {
                    val enabled = call.argument<Boolean>("enabled") ?: true
                    AlarmStorage.setSystemClockSyncEnabled(this, enabled)
                    result.success(true)
                }

                "persistCustomRingtone" -> {
                    val sourcePath = call.argument<String>("sourcePath")
                    val fileName = call.argument<String>("fileName") ?: "custom_ringtone.mp3"
                    val base64Data = call.argument<String>("base64Data")
                    val file = SystemRingtoneHelper.persistCustomRingtoneFile(
                        this,
                        sourcePath,
                        fileName,
                        base64Data
                    )
                    if (file != null) {
                        SystemRingtoneHelper.resolveSystemClockRingtoneUri(
                            this,
                            ringtoneType = "custom",
                            ringtonePath = file.absolutePath,
                            ringtoneName = fileName
                        )
                    }
                    result.success(file?.absolutePath)
                }

                "syncTaskToSystemClock" -> {
                    val id = call.argument<String>("id") ?: ""
                    val triggerAtMillis = call.argument<Number>("triggerAtMillis")?.toLong() ?: 0L
                    val title = call.argument<String>("title") ?: "任务提醒"
                    val force = call.argument<Boolean>("force") ?: false
                    val ringtoneType = call.argument<String>("ringtoneType")
                    val ringtonePath = call.argument<String>("ringtonePath")
                    val ringtoneName = call.argument<String>("ringtoneName")
                    result.success(
                        syncSystemClockAlarm(
                            id = id,
                            triggerAtMillis = triggerAtMillis,
                            title = title,
                            force = force,
                            ringtoneType = ringtoneType,
                            ringtonePath = ringtonePath,
                            ringtoneName = ringtoneName
                        )
                    )
                }

                "testSystemClockNextMinute" -> {
                    val nextMillis = System.currentTimeMillis() + 65_000L
                    val ringtoneType = call.argument<String>("ringtoneType")
                    val ringtonePath = call.argument<String>("ringtonePath")
                    val ringtoneName = call.argument<String>("ringtoneName")
                    val ok = syncSystemClockAlarm(
                        id = "test_sys_${System.currentTimeMillis()}",
                        triggerAtMillis = nextMillis,
                        title = "防划后台系统闹钟测试",
                        force = true,
                        ringtoneType = ringtoneType,
                        ringtonePath = ringtonePath,
                        ringtoneName = ringtoneName
                    )
                    result.success(ok)
                }

                "testAlarmInSeconds" -> {
                    val seconds = call.argument<Int>("seconds") ?: 5
                    val triggerAt = System.currentTimeMillis() + seconds * 1000L
                    val entry = NativeAlarmEntry(
                        id = "test_alarm_5s",
                        intId = NativeAlarmEntry.computeIntId("test_alarm_5s", "alarm"),
                        type = "alarm",
                        title = "测试后台强闹钟与悬浮窗",
                        body = "测试成功！应用已能在退出后台或锁屏时强力唤醒！",
                        triggerAtMillis = triggerAt,
                        coinReward = 10,
                        ringtonePath = "audio/jackpot.wav",
                        isDaily = false,
                        hour = 0,
                        minute = 0
                    )
                    val ok = AlarmScheduler.schedule(this, entry, syncGuardian = true)
                    result.success(ok)
                }

                "testOverlayNow" -> {
                    val entry = NativeAlarmEntry(
                        id = "test_alarm_5s",
                        intId = NativeAlarmEntry.computeIntId("test_alarm_5s", "alarm"),
                        type = "alarm",
                        title = "悬浮窗权限测试弹窗",
                        body = "悬浮窗正常显示，后台闹钟可突破限制弹出！",
                        triggerAtMillis = System.currentTimeMillis(),
                        coinReward = 10,
                        ringtonePath = null,
                        isDaily = false,
                        hour = 0,
                        minute = 0
                    )
                    AlarmOverlayManager.show(this, entry, isAlarm = false)
                    result.success(true)
                }

                else -> result.notImplemented()
            }
        }
    }

    private fun getPermissionStatuses(): Map<String, Any> {
        val notificationsEnabled = NotificationManagerCompat.from(this).areNotificationsEnabled()

        val exactAlarmGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.canScheduleExactAlarms()
        } else {
            true
        }

        val fullScreenGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.canUseFullScreenIntent()
        } else {
            true
        }

        val batteryUnrestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isIgnoringBatteryOptimizations(packageName)
        } else {
            true
        }

        val overlayGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else {
            true
        }

        return mapOf(
            "notifications" to notificationsEnabled,
            "exactAlarm" to exactAlarmGranted,
            "fullScreenIntent" to fullScreenGranted,
            "batteryOptimization" to batteryUnrestricted,
            "overlay" to overlayGranted,
            "guardianEnabled" to AlarmStorage.isGuardianEnabled(this),
            "guardianRunning" to KeepAliveForegroundService.isRunning,
            "pendingCount" to AlarmStorage.getAllAlarms(this).size,
            "guardianError" to (KeepAliveForegroundService.lastStartError ?: ""),
            "systemClockSyncEnabled" to AlarmStorage.isSystemClockSyncEnabled(this),
            "brand" to (Build.BRAND ?: ""),
            "manufacturer" to (Build.MANUFACTURER ?: "")
        )
    }

    private fun syncSystemClockAlarm(
        id: String,
        triggerAtMillis: Long,
        title: String,
        force: Boolean = false,
        ringtoneType: String? = null,
        ringtonePath: String? = null,
        ringtoneName: String? = null
    ): Boolean {
        if (!force && !AlarmStorage.isSystemClockSyncEnabled(this)) {
            return false
        }
        val now = System.currentTimeMillis()
        if (triggerAtMillis <= now || (triggerAtMillis - now) > 24 * 3600_000L) {
            return false
        }

        val nowCal = Calendar.getInstance().apply { timeInMillis = now }
        val targetCal = Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
        if (targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) &&
            targetCal.get(Calendar.HOUR_OF_DAY) == nowCal.get(Calendar.HOUR_OF_DAY) &&
            targetCal.get(Calendar.MINUTE) == nowCal.get(Calendar.MINUTE)
        ) {
            targetCal.add(Calendar.MINUTE, 1)
        }

        val hour = targetCal.get(Calendar.HOUR_OF_DAY)
        val minute = targetCal.get(Calendar.MINUTE)
        val ringtoneKey = "${ringtoneType ?: "preset"}:${ringtonePath ?: "default"}"

        if (!force && id.isNotEmpty() && !AlarmStorage.markSystemClockSyncedIfNew(this, id, hour, minute, ringtoneKey)) {
            return true
        }

        val ringtoneUri = SystemRingtoneHelper.resolveSystemClockRingtoneUri(
            context = this,
            ringtoneType = ringtoneType,
            ringtonePath = ringtonePath,
            ringtoneName = ringtoneName
        )

        return setSystemClockAlarm(hour, minute, "⏰ [Bounty-Do] $title", ringtoneUri)
    }

    /**
     * Writes a one-shot alarm into the system Clock app. The system clock is whitelisted by every OEM,
     * so it still rings even after the user swipes Bounty-Do away (which force-stops third-party apps on ColorOS etc).
     */
    private fun setSystemClockAlarm(
        hour: Int,
        minute: Int,
        message: String,
        ringtoneUri: Uri? = null
    ): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, message)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            putExtra(AlarmClock.EXTRA_VIBRATE, true)
            if (ringtoneUri != null) {
                putExtra(AlarmClock.EXTRA_RINGTONE, ringtoneUri.toString())
                SystemRingtoneHelper.grantClockReadPermission(this@MainActivity, ringtoneUri, this)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:$packageName")
                    )
                )
                return
            } catch (_: Exception) {
            }
        }
        openAppDetailsSettings()
    }

    private fun openFullScreenIntentSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:$packageName")
                    )
                )
                return
            } catch (_: Exception) {
            }
        }
        openNotificationSettings()
    }

    private fun openBatterySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                )
                return
            } catch (_: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    return
                } catch (_: Exception) {
                }
            }
        }
        openAppDetailsSettings()
    }

    private fun openOverlaySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
                return
            } catch (_: Exception) {
            }
        }
        openAppDetailsSettings()
    }

    private fun openNotificationSettings() {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            }
            startActivity(intent)
        } catch (_: Exception) {
            openAppDetailsSettings()
        }
    }

    private fun openAutoStartOrDetails() {
        val candidates = listOf(
            // OPPO / OnePlus / Realme (ColorOS 11+ / OxygenOS 13+)
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.privacypermissionsentry.PermissionTopActivity"),
            ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            // Xiaomi / Redmi / HyperOS / MIUI
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            // vivo / iQOO / OriginOS
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManagerActivity"),
            // Honor / Huawei
            ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            // Letv / Meizu / Asus / Samsung
            ComponentName("com.meizu.safe", "com.meizu.safe.permission.SmartBGActivity"),
            ComponentName("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"),
            ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity")
        )

        // Note: on Android 11+ resolveActivity() returns null for other packages without <queries>,
        // so just try to launch each candidate and catch failures.
        for (component in candidates) {
            try {
                val intent = Intent().apply {
                    setComponent(component)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }

        openAppDetailsSettings()
    }

    private fun openAppDetailsSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$packageName")
                }
            )
        } catch (_: Exception) {
        }
    }
}
