package com.example.gamified_todo

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.AlarmManagerCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

object AlarmScheduler {

    private fun getOperationPendingIntent(context: Context, entry: NativeAlarmEntry): PendingIntent {
        val intent = NativeAlarmReceiver.createIntent(context, entry)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getBroadcast(context, entry.intId, intent, flags)
    }

    private fun getCancelPendingIntent(context: Context, intId: Int): PendingIntent {
        val intent = Intent(context, NativeAlarmReceiver::class.java).apply {
            action = NativeAlarmReceiver.ACTION_ALARM_TRIGGER
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getBroadcast(context, intId, intent, flags)
    }

    private fun getShowActivityPendingIntent(context: Context, entry: NativeAlarmEntry): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("alarm_task_id", entry.id)
            putExtra("alarm_type", entry.type)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getActivity(context, entry.intId + 20000, intent, flags)
    }

    fun computeNextDailyTriggerMillis(hour: Int, minute: Int, fromMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= fromMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun schedule(context: Context, rawEntry: NativeAlarmEntry, syncGuardian: Boolean = true): Boolean {
        val now = System.currentTimeMillis()
        val triggerAt = if (rawEntry.isDaily && rawEntry.triggerAtMillis <= now) {
            computeNextDailyTriggerMillis(rawEntry.hour, rawEntry.minute, now)
        } else {
            rawEntry.triggerAtMillis
        }

        if (triggerAt <= now) {
            return false
        }

        val entry = rawEntry.copy(triggerAtMillis = triggerAt)
        AlarmStorage.saveAlarm(context, entry)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val operationPi = getOperationPendingIntent(context, entry)
        val showPi = getShowActivityPendingIntent(context, entry)

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        try {
            if (canExact) {
                val clockInfo = AlarmManager.AlarmClockInfo(triggerAt, showPi)
                alarmManager.setAlarmClock(clockInfo, operationPi)
            } else {
                AlarmManagerCompat.setAndAllowWhileIdle(
                    alarmManager,
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    operationPi
                )
            }
        } catch (_: SecurityException) {
            AlarmManagerCompat.setAndAllowWhileIdle(
                alarmManager,
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                operationPi
            )
        }

        if (syncGuardian) {
            KeepAliveForegroundService.syncState(context)
        }
        return true
    }

    fun cancel(context: Context, id: String, type: String? = null, syncGuardian: Boolean = true) {
        val removed = AlarmStorage.removeAlarm(context, id, type)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val notifManager = NotificationManagerCompat.from(context)

        val typesToCancel = if (type != null) listOf(type) else listOf("alarm", "reminder", "checkin")
        for (t in typesToCancel) {
            val intId = NativeAlarmEntry.computeIntId(id, t)
            alarmManager.cancel(getCancelPendingIntent(context, intId))
            notifManager.cancel(intId)
        }
        for (entry in removed) {
            alarmManager.cancel(getCancelPendingIntent(context, entry.intId))
            notifManager.cancel(entry.intId)
        }

        if (syncGuardian) {
            KeepAliveForegroundService.syncState(context)
        }
    }

    fun cancelAll(context: Context) {
        val all = AlarmStorage.getAllAlarms(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val notifManager = NotificationManagerCompat.from(context)
        for (entry in all) {
            alarmManager.cancel(getCancelPendingIntent(context, entry.intId))
            notifManager.cancel(entry.intId)
        }
        AlarmStorage.clearAllAlarms(context)
        KeepAliveForegroundService.syncState(context)
    }

    fun rescheduleAllFromStorage(context: Context, startGuardian: Boolean = true) {
        val all = AlarmStorage.getAllAlarms(context)
        val now = System.currentTimeMillis()
        for (entry in all) {
            if (entry.isDaily || entry.triggerAtMillis > now) {
                schedule(context, entry, syncGuardian = false)
            } else {
                AlarmStorage.removeAlarm(context, entry.id, entry.type)
            }
        }
        if (startGuardian) {
            KeepAliveForegroundService.syncState(context)
        }
    }
}
