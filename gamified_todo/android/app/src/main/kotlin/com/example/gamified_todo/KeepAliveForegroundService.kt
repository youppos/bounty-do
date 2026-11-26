package com.example.gamified_todo

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.AlarmManagerCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KeepAliveForegroundService : Service() {

    companion object {
        private const val CHECK_INTERVAL_MS = 10_000L
        private const val REVIVE_REQUEST_CODE = 990009

        @Volatile
        var isRunning: Boolean = false
            private set

        fun syncState(context: Context) {
            val appContext = context.applicationContext
            val enabled = AlarmStorage.isGuardianEnabled(appContext)
            val alarms = AlarmStorage.getAllAlarms(appContext)
            if (enabled && alarms.isNotEmpty()) {
                try {
                    val intent = Intent(appContext, KeepAliveForegroundService::class.java)
                    ContextCompat.startForegroundService(appContext, intent)
                } catch (_: Exception) {
                }
            } else {
                try {
                    appContext.stopService(Intent(appContext, KeepAliveForegroundService::class.java))
                } catch (_: Exception) {
                }
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val checkRunnable = object : Runnable {
        override fun run() {
            checkAndUpdate()
            handler.postDelayed(this, CHECK_INTERVAL_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        isRunning = true
        updateForegroundNotification()
        handler.removeCallbacks(checkRunnable)
        handler.post(checkRunnable)
        return START_STICKY
    }

    private fun updateForegroundNotification() {
        val now = System.currentTimeMillis()
        val alarms = AlarmStorage.getAllAlarms(this)
            .filter { it.isDaily || it.triggerAtMillis > now - 60_000L }
            .sortedBy { it.triggerAtMillis }

        val next = alarms.firstOrNull()
        val nextTimeStr = next?.let {
            SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(it.triggerAtMillis))
        }

        val notif = AlarmNotificationHelper.buildGuardianNotification(
            this,
            alarms.size,
            next?.title,
            nextTimeStr
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                AlarmNotificationHelper.GUARDIAN_NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(AlarmNotificationHelper.GUARDIAN_NOTIFICATION_ID, notif)
        }
    }

    private fun checkAndUpdate() {
        if (!AlarmStorage.isGuardianEnabled(this)) {
            stopSelf()
            return
        }

        val now = System.currentTimeMillis()
        val alarms = AlarmStorage.getAllAlarms(this)
        if (alarms.isEmpty()) {
            stopSelf()
            return
        }

        for (entry in alarms) {
            if (now >= entry.triggerAtMillis) {
                NativeAlarmReceiver.triggerEntry(this, entry)
            }
        }

        updateForegroundNotification()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val appContext = applicationContext
        if (AlarmStorage.isGuardianEnabled(appContext) && AlarmStorage.getAllAlarms(appContext).isNotEmpty()) {
            try {
                val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val reviveIntent = Intent(appContext, ReviveGuardianReceiver::class.java)
                val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
                val pi = PendingIntent.getBroadcast(appContext, REVIVE_REQUEST_CODE, reviveIntent, piFlags)
                AlarmManagerCompat.setAndAllowWhileIdle(
                    alarmManager,
                    AlarmManager.RTC_WAKEUP,
                    System.currentTimeMillis() + 1500L,
                    pi
                )
            } catch (_: Exception) {
            }
        }
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacks(checkRunnable)
        super.onDestroy()
    }
}
