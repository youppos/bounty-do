package com.example.gamified_todo

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat

object AlarmNotificationHelper {
    const val CHANNEL_ALARMS_ID = "bounty_alarms_channel_v3"
    const val CHANNEL_ALARMS_FALLBACK_ID = "bounty_alarms_fallback_v1"
    const val CHANNEL_REMINDERS_ID = "bounty_reminders_channel_v2"
    const val CHANNEL_GUARDIAN_ID = "bounty_guardian_channel_v2"

    const val GUARDIAN_NOTIFICATION_ID = 990001
    const val BASE_ALARM_SERVICE_NOTIFICATION_ID = 990100

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (manager.getNotificationChannel(CHANNEL_ALARMS_ID) == null) {
            val alarmChannel = NotificationChannel(
                CHANNEL_ALARMS_ID,
                "任务截止强闹钟",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "任务截止高优先级全屏强闹钟提醒（由闹钟服务播放所选铃声）"
                enableVibration(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
            }
            try {
                manager.deleteNotificationChannel("bounty_alarms_channel_v2")
            } catch (_: Exception) {
            }
            manager.createNotificationChannel(alarmChannel)
        }

        if (manager.getNotificationChannel(CHANNEL_ALARMS_FALLBACK_ID) == null) {
            val alarmUri = Uri.parse("android.resource://${context.packageName}/raw/jackpot")
            val alarmAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val fallbackChannel = NotificationChannel(
                CHANNEL_ALARMS_FALLBACK_ID,
                "任务闹钟兜底通知",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "系统限制前台服务启动时的闹钟兜底提示音通道"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 1000, 500, 1000, 500, 1000)
                setSound(alarmUri, alarmAttrs)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
            }
            manager.createNotificationChannel(fallbackChannel)
        }

        if (manager.getNotificationChannel(CHANNEL_REMINDERS_ID) == null) {
            val reminderUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val reminderAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS_ID,
                "待办与习惯打卡提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "任务到期与每日打卡通知"
                enableVibration(true)
                setSound(reminderUri, reminderAttrs)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(reminderChannel)
        }

        if (manager.getNotificationChannel(CHANNEL_GUARDIAN_ID) == null) {
            // IMPORTANCE_DEFAULT (silent) so ColorOS / HyperOS do not fold it into hidden "silent notifications"
            val guardianChannel = NotificationChannel(
                CHANNEL_GUARDIAN_ID,
                "后台闹钟守护服务",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "保持离线闹钟与悬浮提醒在后台准时触发"
                enableVibration(false)
                setSound(null, null)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            try {
                manager.deleteNotificationChannel("bounty_guardian_channel_v1")
            } catch (_: Exception) {
            }
            manager.createNotificationChannel(guardianChannel)
        }
    }

    fun buildGuardianNotification(context: Context, alarmCount: Int, nextTitle: String?, nextTimeText: String?): Notification {
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val contentPi = PendingIntent.getActivity(context, GUARDIAN_NOTIFICATION_ID, launchIntent, piFlags)

        val contentText = if (alarmCount > 0 && nextTimeText != null) {
            "已守护 $alarmCount 个定时 · 最近：$nextTimeText ${nextTitle ?: ""}".trim()
        } else {
            "后台闹钟守护运行中 · 防止系统冻结漏响"
        }

        return NotificationCompat.Builder(context, CHANNEL_GUARDIAN_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Bounty-Do 闹钟守护中")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentPi)
            .build()
    }

    fun buildAlarmNotification(
        context: Context,
        entry: NativeAlarmEntry,
        isAlarm: Boolean,
        useChannelSoundFallback: Boolean = false
    ): Notification {
        ensureChannels(context)
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("alarm_task_id", entry.id)
            putExtra("alarm_type", entry.type)
        }
        val openAppPi = PendingIntent.getActivity(context, entry.intId, openAppIntent, piFlags)

        val channelId = when {
            isAlarm && useChannelSoundFallback -> CHANNEL_ALARMS_FALLBACK_ID
            isAlarm -> CHANNEL_ALARMS_ID
            else -> CHANNEL_REMINDERS_ID
        }
        val titlePrefix = when (entry.type) {
            "alarm" -> "⏰ 闹钟："
            "checkin" -> "🎯 打卡提醒："
            else -> "📌 待办提醒："
        }
        val bodyText = if (entry.body.isNotEmpty()) {
            entry.body
        } else if (entry.type == "checkin") {
            "到点打卡啦！完成可获金币奖励"
        } else if (entry.coinReward > 0) {
            "截止时间已到！完成可获 ${entry.coinReward} 金币奖励"
        } else {
            "已到达计划提醒时间"
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$titlePrefix${entry.title}")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(if (isAlarm) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isAlarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppPi)
            .setAutoCancel(!isAlarm)
            .setOngoing(isAlarm)

        if (isAlarm) {
            val fullScreenIntent = AlarmAlertActivity.createIntent(context, entry)
            val fullScreenPi = PendingIntent.getActivity(
                context,
                entry.intId + 10000,
                fullScreenIntent,
                piFlags
            )
            builder.setFullScreenIntent(fullScreenPi, true)

            // Action 1: Complete
            val completeIntent = AlarmActionReceiver.createIntent(
                context, AlarmActionReceiver.ACTION_COMPLETE, entry
            )
            val completePi = PendingIntent.getBroadcast(
                context, entry.intId * 4 + 1, completeIntent, piFlags
            )
            builder.addAction(0, "立即完成", completePi)

            // Action 2: Snooze 10 mins
            val snoozeIntent = AlarmActionReceiver.createIntent(
                context, AlarmActionReceiver.ACTION_SNOOZE, entry
            )
            val snoozePi = PendingIntent.getBroadcast(
                context, entry.intId * 4 + 2, snoozeIntent, piFlags
            )
            builder.addAction(0, "稍后10分钟", snoozePi)

            // Action 3: Dismiss
            val dismissIntent = AlarmActionReceiver.createIntent(
                context, AlarmActionReceiver.ACTION_DISMISS, entry
            )
            val dismissPi = PendingIntent.getBroadcast(
                context, entry.intId * 4 + 3, dismissIntent, piFlags
            )
            builder.addAction(0, "关闭闹钟", dismissPi)
        } else {
            val completeIntent = AlarmActionReceiver.createIntent(
                context, AlarmActionReceiver.ACTION_COMPLETE, entry
            )
            val completePi = PendingIntent.getBroadcast(
                context, entry.intId * 4 + 1, completeIntent, piFlags
            )
            val label = if (entry.type == "checkin") "立即打卡" else "标记完成"
            builder.addAction(0, label, completePi)
        }

        val notification = builder.build()
        if (isAlarm && useChannelSoundFallback) {
            notification.flags = notification.flags or Notification.FLAG_INSISTENT
        }
        return notification
    }
}
