package com.example.gamified_todo

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import java.io.File

class AlarmForegroundService : Service() {

    companion object {
        const val ACTION_TRIGGER = "com.example.gamified_todo.ACTION_TRIGGER_ALARM"
        const val ACTION_STOP = "com.example.gamified_todo.ACTION_STOP_ALARM"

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

        fun createTriggerIntent(context: Context, entry: NativeAlarmEntry): Intent {
            return Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_TRIGGER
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

        fun createStopIntent(context: Context): Intent {
            return Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_STOP
            }
        }

        fun stopAlarm(context: Context) {
            AlarmOverlayManager.dismiss(context)
            AlarmAlertActivity.finishIfActive()
            try {
                context.startService(createStopIntent(context))
            } catch (_: Exception) {
                context.stopService(Intent(context, AlarmForegroundService::class.java))
            }
        }
    }

    private var mediaPlayer: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoStopRunnable: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopPlaybackAndSelf(removeNotification = true)
                return START_NOT_STICKY
            }
            ACTION_TRIGGER -> {
                val entry = extractEntry(intent)
                handleTrigger(entry)
            }
        }
        return START_NOT_STICKY
    }

    private fun extractEntry(intent: Intent): NativeAlarmEntry {
        val id = intent.getStringExtra(EXTRA_ID) ?: "alarm"
        val type = intent.getStringExtra(EXTRA_TYPE) ?: "alarm"
        val path = intent.getStringExtra(EXTRA_RINGTONE_PATH) ?: ""
        return NativeAlarmEntry(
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
    }

    private fun handleTrigger(entry: NativeAlarmEntry) {
        val isAlarm = entry.type == "alarm"

        // Reschedule daily check-in for tomorrow or remove one-shot alarm from storage
        if (entry.isDaily) {
            val nextTrigger = AlarmScheduler.computeNextDailyTriggerMillis(
                entry.hour,
                entry.minute,
                System.currentTimeMillis() + 60_000L
            )
            AlarmScheduler.schedule(
                this,
                entry.copy(triggerAtMillis = nextTrigger),
                syncGuardian = true
            )
        } else {
            AlarmStorage.removeAlarm(this, entry.id, entry.type)
            KeepAliveForegroundService.syncState(this)
        }

        val notification = AlarmNotificationHelper.buildAlarmNotification(this, entry, isAlarm)
        val notifId = if (isAlarm) entry.intId else AlarmNotificationHelper.BASE_ALARM_SERVICE_NOTIFICATION_ID

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                notifId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(notifId, notification)
        }

        // If the app is currently open on screen and it's a normal task alarm, let Flutter's in-app dialog ring unless it's the manual 5s test alarm
        if (isAlarm && MainActivity.isAppForeground && entry.id != "test_alarm_5s") {
            mainHandler.postDelayed({
                detachForegroundKeepNotification()
            }, 500L)
            return
        }

        acquireWakeLock(isAlarm)

        if (isAlarm) {
            startAlarmSound(entry.ringtonePath)
            startVibration(loop = true)

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)) {
                AlarmOverlayManager.show(this, entry, isAlarm = true)
                try {
                    startActivity(AlarmAlertActivity.createIntent(this, entry))
                } catch (_: Exception) {
                }
            }

            // Safety auto-silence after 3 minutes if unattended
            autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
            val timeout = Runnable {
                stopPlaybackOnly()
            }
            autoStopRunnable = timeout
            mainHandler.postDelayed(timeout, 180_000L)
        } else {
            // Post standalone notification so it remains after foreground detaches cleanly
            try {
                NotificationManagerCompat.from(this).notify(entry.intId, notification)
            } catch (_: SecurityException) {
            }
            startVibration(loop = false)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)) {
                AlarmOverlayManager.show(this, entry, isAlarm = false)
            }
            mainHandler.postDelayed({
                stopPlaybackAndSelf(removeNotification = true)
            }, 1500L)
        }
    }

    private fun detachForegroundKeepNotification() {
        stopPlaybackOnly()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(false)
        }
        stopSelf()
    }

    private fun acquireWakeLock(isAlarm: Boolean) {
        releaseWakeLock()
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            @Suppress("DEPRECATION")
            val level = if (isAlarm) {
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP
            } else {
                PowerManager.PARTIAL_WAKE_LOCK
            }
            wakeLock = pm.newWakeLock(level, "bounty_do:AlarmServiceWakeLock").apply {
                setReferenceCounted(false)
                acquire(if (isAlarm) 60_000L else 10_000L)
            }
        } catch (_: Exception) {
            try {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bounty_do:AlarmPartialLock").apply {
                    setReferenceCounted(false)
                    acquire(if (isAlarm) 60_000L else 10_000L)
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private fun startAlarmSound(ringtonePath: String?) {
        stopSound()
        try {
            val player = MediaPlayer()
            val alarmAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            player.setAudioAttributes(alarmAttrs)
            player.isLooping = true

            var loaded = false
            if (!ringtonePath.isNullOrEmpty() && !ringtonePath.startsWith("audio/")) {
                val file = File(ringtonePath)
                if (file.exists()) {
                    try {
                        player.setDataSource(file.absolutePath)
                        loaded = true
                    } catch (_: Exception) {
                    }
                }
            }

            if (!loaded) {
                try {
                    val presetFile = SystemRingtoneHelper.getOrCreatePresetAlarmWavFile(
                        this,
                        isCoin = ringtonePath == "audio/coin.wav"
                    )
                    if (presetFile.exists() && presetFile.length() > 44L) {
                        player.setDataSource(presetFile.absolutePath)
                        loaded = true
                    }
                } catch (_: Exception) {
                }
            }

            if (!loaded) {
                val resId = if (ringtonePath == "audio/coin.wav") R.raw.coin else R.raw.jackpot
                val uri = Uri.parse("android.resource://$packageName/$resId")
                try {
                    player.setDataSource(this, uri)
                    loaded = true
                } catch (_: Exception) {
                }
            }

            if (!loaded) {
                val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                player.setDataSource(this, fallbackUri)
            }

            player.prepare()
            player.start()
            mediaPlayer = player
        } catch (_: Exception) {
        }
    }

    private fun stopSound() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun startVibration(loop: Boolean) {
        try {
            val pattern = if (loop) {
                longArrayOf(0, 800, 500, 800, 500)
            } else {
                longArrayOf(0, 350, 200, 350)
            }
            val repeatIndex = if (loop) 1 else -1
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, repeatIndex))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, repeatIndex)
            }
        } catch (_: Exception) {
        }
    }

    private fun stopVibration() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.cancel()
        } catch (_: Exception) {
        }
    }

    private fun stopPlaybackOnly() {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        autoStopRunnable = null
        stopSound()
        stopVibration()
        releaseWakeLock()
    }

    private fun stopPlaybackAndSelf(removeNotification: Boolean) {
        stopPlaybackOnly()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(if (removeNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(removeNotification)
        }
        stopSelf()
    }

    override fun onDestroy() {
        stopPlaybackOnly()
        super.onDestroy()
    }
}
