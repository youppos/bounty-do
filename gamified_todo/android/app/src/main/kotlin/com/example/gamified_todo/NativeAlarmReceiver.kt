package com.example.gamified_todo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class NativeAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_ALARM_TRIGGER = "com.example.gamified_todo.NATIVE_ALARM_TRIGGER"

        private const val EXTRA_ID = "extra_id"
        private const val EXTRA_INT_ID = "extra_int_id"
        private const val EXTRA_TYPE = "extra_type"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_BODY = "extra_body"
        private const val EXTRA_TRIGGER_AT = "extra_trigger_at"
        private const val EXTRA_COIN_REWARD = "extra_coin_reward"
        private const val EXTRA_RINGTONE_PATH = "extra_ringtone_path"
        private const val EXTRA_IS_DAILY = "extra_is_daily"
        private const val EXTRA_HOUR = "extra_hour"
        private const val EXTRA_MINUTE = "extra_minute"

        fun createIntent(context: Context, entry: NativeAlarmEntry): Intent {
            return Intent(context, NativeAlarmReceiver::class.java).apply {
                action = ACTION_ALARM_TRIGGER
                putExtra(EXTRA_ID, entry.id)
                putExtra(EXTRA_INT_ID, entry.intId)
                putExtra(EXTRA_TYPE, entry.type)
                putExtra(EXTRA_TITLE, entry.title)
                putExtra(EXTRA_BODY, entry.body)
                putExtra(EXTRA_TRIGGER_AT, entry.triggerAtMillis)
                putExtra(EXTRA_COIN_REWARD, entry.coinReward)
                putExtra(EXTRA_RINGTONE_PATH, entry.ringtonePath ?: "")
                putExtra(EXTRA_IS_DAILY, entry.isDaily)
                putExtra(EXTRA_HOUR, entry.hour)
                putExtra(EXTRA_MINUTE, entry.minute)
            }
        }

        fun triggerEntry(context: Context, entry: NativeAlarmEntry) {
            if (!AlarmStorage.markTriggeredIfNew(context, entry.id, entry.triggerAtMillis)) {
                return
            }

            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bounty_do:ReceiverWakeLock")
            try {
                lock.acquire(15_000L)
                val serviceIntent = AlarmForegroundService.createTriggerIntent(context, entry)
                ContextCompat.startForegroundService(context, serviceIntent)
            } catch (_: Exception) {
                // Fallback: post notification directly if FGS start was blocked by an extreme OEM policy
                val isAlarm = entry.type == "alarm"
                val notif = AlarmNotificationHelper.buildAlarmNotification(
                    context,
                    entry,
                    isAlarm,
                    useChannelSoundFallback = true
                )
                try {
                    NotificationManagerCompat.from(context).notify(entry.intId, notif)
                } catch (_: SecurityException) {
                }
                AlarmOverlayManager.show(context, entry, isAlarm)
            } finally {
                try {
                    if (lock.isHeld) lock.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val type = intent.getStringExtra(EXTRA_TYPE) ?: "alarm"
        val path = intent.getStringExtra(EXTRA_RINGTONE_PATH) ?: ""
        val entry = NativeAlarmEntry(
            id = id,
            intId = intent.getIntExtra(EXTRA_INT_ID, NativeAlarmEntry.computeIntId(id, type)),
            type = type,
            title = intent.getStringExtra(EXTRA_TITLE) ?: "任务提醒",
            body = intent.getStringExtra(EXTRA_BODY) ?: "",
            triggerAtMillis = intent.getLongExtra(EXTRA_TRIGGER_AT, System.currentTimeMillis()),
            coinReward = intent.getIntExtra(EXTRA_COIN_REWARD, 0),
            ringtonePath = if (path.isEmpty()) null else path,
            isDaily = intent.getBooleanExtra(EXTRA_IS_DAILY, false),
            hour = intent.getIntExtra(EXTRA_HOUR, 9),
            minute = intent.getIntExtra(EXTRA_MINUTE, 0)
        )
        triggerEntry(context.applicationContext, entry)
    }
}
