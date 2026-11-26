package com.example.gamified_todo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

class AlarmActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_COMPLETE = "com.example.gamified_todo.ALARM_ACTION_COMPLETE"
        const val ACTION_SNOOZE = "com.example.gamified_todo.ALARM_ACTION_SNOOZE"
        const val ACTION_DISMISS = "com.example.gamified_todo.ALARM_ACTION_DISMISS"

        private const val EXTRA_ID = "extra_id"
        private const val EXTRA_INT_ID = "extra_int_id"
        private const val EXTRA_TYPE = "extra_type"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_BODY = "extra_body"
        private const val EXTRA_COIN_REWARD = "extra_coin_reward"
        private const val EXTRA_RINGTONE_PATH = "extra_ringtone_path"

        fun createIntent(context: Context, action: String, entry: NativeAlarmEntry): Intent {
            return Intent(context, AlarmActionReceiver::class.java).apply {
                this.action = action
                putExtra(EXTRA_ID, entry.id)
                putExtra(EXTRA_INT_ID, entry.intId)
                putExtra(EXTRA_TYPE, entry.type)
                putExtra(EXTRA_TITLE, entry.title)
                putExtra(EXTRA_BODY, entry.body)
                putExtra(EXTRA_COIN_REWARD, entry.coinReward)
                putExtra(EXTRA_RINGTONE_PATH, entry.ringtonePath ?: "")
            }
        }

        fun handleAction(context: Context, action: String, entry: NativeAlarmEntry) {
            val appContext = context.applicationContext
            AlarmForegroundService.stopAlarm(appContext)
            NotificationManagerCompat.from(appContext).cancel(entry.intId)

            if (entry.id == "test_alarm_5s") {
                return
            }

            when (action) {
                ACTION_COMPLETE -> {
                    AlarmStorage.removeAlarm(appContext, entry.id, entry.type)
                    AlarmStorage.addPendingAction(appContext, "complete", entry.id, entry.type)
                    KeepAliveForegroundService.syncState(appContext)
                }
                ACTION_SNOOZE -> {
                    val snoozeUntil = System.currentTimeMillis() + 10 * 60_000L
                    val snoozedEntry = entry.copy(triggerAtMillis = snoozeUntil, isDaily = false)
                    AlarmScheduler.schedule(appContext, snoozedEntry, syncGuardian = true)
                    AlarmStorage.addPendingAction(appContext, "snooze", entry.id, entry.type, snoozeUntil)
                }
                ACTION_DISMISS -> {
                    AlarmStorage.addPendingAction(appContext, "dismiss", entry.id, entry.type)
                }
            }

            MainActivity.notifyPendingActionsIfAttached()
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val type = intent.getStringExtra(EXTRA_TYPE) ?: "alarm"
        val path = intent.getStringExtra(EXTRA_RINGTONE_PATH) ?: ""
        val entry = NativeAlarmEntry(
            id = id,
            intId = intent.getIntExtra(EXTRA_INT_ID, NativeAlarmEntry.computeIntId(id, type)),
            type = type,
            title = intent.getStringExtra(EXTRA_TITLE) ?: "",
            body = intent.getStringExtra(EXTRA_BODY) ?: "",
            triggerAtMillis = System.currentTimeMillis(),
            coinReward = intent.getIntExtra(EXTRA_COIN_REWARD, 0),
            ringtonePath = if (path.isEmpty()) null else path,
            isDaily = false,
            hour = 0,
            minute = 0
        )
        handleAction(context, action, entry)
    }
}
