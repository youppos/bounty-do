package com.example.gamified_todo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReviveGuardianReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        AlarmScheduler.rescheduleAllFromStorage(appContext, startGuardian = true)
    }
}
