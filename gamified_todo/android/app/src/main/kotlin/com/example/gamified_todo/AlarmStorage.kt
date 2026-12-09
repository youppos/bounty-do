package com.example.gamified_todo

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class NativeAlarmEntry(
    val id: String,
    val intId: Int,
    val type: String, // "alarm", "reminder", "checkin"
    val title: String,
    val body: String,
    val triggerAtMillis: Long,
    val coinReward: Int,
    val ringtonePath: String?,
    val isDaily: Boolean,
    val hour: Int,
    val minute: Int
) {
    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("intId", intId)
            put("type", type)
            put("title", title)
            put("body", body)
            put("triggerAtMillis", triggerAtMillis)
            put("coinReward", coinReward)
            put("ringtonePath", ringtonePath ?: "")
            put("isDaily", isDaily)
            put("hour", hour)
            put("minute", minute)
        }
    }

    companion object {
        fun fromJson(obj: JSONObject): NativeAlarmEntry? {
            val id = obj.optString("id", "")
            if (id.isEmpty()) return null
            val path = obj.optString("ringtonePath", "")
            return NativeAlarmEntry(
                id = id,
                intId = obj.optInt("intId", computeIntId(id, obj.optString("type", "alarm"))),
                type = obj.optString("type", "alarm"),
                title = obj.optString("title", ""),
                body = obj.optString("body", ""),
                triggerAtMillis = obj.optLong("triggerAtMillis", 0L),
                coinReward = obj.optInt("coinReward", 0),
                ringtonePath = if (path.isEmpty()) null else path,
                isDaily = obj.optBoolean("isDaily", false),
                hour = obj.optInt("hour", 9),
                minute = obj.optInt("minute", 0)
            )
        }

        fun computeIntId(id: String, type: String): Int {
            val offset = when (type) {
                "reminder" -> 100
                "checkin" -> 200
                else -> 1
            }
            return (id.hashCode() + offset) and 0x7FFFFFFF
        }
    }
}

object AlarmStorage {
    private const val PREFS_NAME = "bounty_native_alarms"
    private const val KEY_ALARMS = "scheduled_alarms_json"
    private const val KEY_GUARDIAN_ENABLED = "guardian_enabled"
    private const val KEY_SYSTEM_CLOCK_SYNC_ENABLED = "system_clock_sync_enabled"
    private const val KEY_SYNCED_SYSTEM_CLOCK = "synced_system_clock_json"
    private const val KEY_PENDING_ACTIONS = "pending_actions_json"
    private const val KEY_RECENT_TRIGGERS = "recent_triggers_json"

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    @Synchronized
    fun getAllAlarms(context: Context): MutableList<NativeAlarmEntry> {
        val raw = prefs(context).getString(KEY_ALARMS, null) ?: return mutableListOf()
        val list = mutableListOf<NativeAlarmEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                NativeAlarmEntry.fromJson(obj)?.let { list.add(it) }
            }
        } catch (_: Exception) {
        }
        return list
    }

    @Synchronized
    private fun persistAlarms(context: Context, list: List<NativeAlarmEntry>) {
        val arr = JSONArray()
        for (item in list) {
            arr.put(item.toJson())
        }
        prefs(context).edit().putString(KEY_ALARMS, arr.toString()).commit()
    }

    @Synchronized
    fun saveAlarm(context: Context, entry: NativeAlarmEntry) {
        val list = getAllAlarms(context)
        list.removeAll { it.id == entry.id && it.type == entry.type }
        list.add(entry)
        persistAlarms(context, list)
    }

    @Synchronized
    fun removeAlarm(context: Context, id: String, type: String? = null): List<NativeAlarmEntry> {
        val list = getAllAlarms(context)
        val removed = list.filter { it.id == id && (type == null || it.type == type) }
        list.removeAll { it.id == id && (type == null || it.type == type) }
        persistAlarms(context, list)
        return removed
    }

    @Synchronized
    fun clearAllAlarms(context: Context) {
        prefs(context).edit().remove(KEY_ALARMS).commit()
    }

    fun isGuardianEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_GUARDIAN_ENABLED, true)
    }

    fun setGuardianEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_GUARDIAN_ENABLED, enabled).commit()
    }

    fun isSystemClockSyncEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_SYSTEM_CLOCK_SYNC_ENABLED, true)
    }

    fun setSystemClockSyncEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SYSTEM_CLOCK_SYNC_ENABLED, enabled).commit()
    }

    @Synchronized
    fun markSystemClockSyncedIfNew(
        context: Context,
        id: String,
        hour: Int,
        minute: Int,
        ringtoneKey: String = "default"
    ): Boolean {
        val now = System.currentTimeMillis()
        val raw = prefs(context).getString(KEY_SYNCED_SYSTEM_CLOCK, "{}") ?: "{}"
        val obj = try {
            JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }

        val keys = obj.keys().asSequence().toList()
        for (k in keys) {
            if (now - obj.optLong(k, 0L) > 24 * 3600_000L) {
                obj.remove(k)
            }
        }

        val syncKey = "${id}_${hour}_${minute}_$ringtoneKey"
        if (obj.has(syncKey)) {
            return false
        }
        obj.put(syncKey, now)
        prefs(context).edit().putString(KEY_SYNCED_SYSTEM_CLOCK, obj.toString()).commit()
        return true
    }

    @Synchronized
    fun markTriggeredIfNew(context: Context, id: String, triggerAtMillis: Long): Boolean {
        val now = System.currentTimeMillis()
        val raw = prefs(context).getString(KEY_RECENT_TRIGGERS, "{}") ?: "{}"
        val obj = try {
            JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }

        // Prune entries older than 1 hour
        val keys = obj.keys().asSequence().toList()
        for (k in keys) {
            if (now - obj.optLong(k, 0L) > 3600_000L) {
                obj.remove(k)
            }
        }

        val dedupKey = "${id}_$triggerAtMillis"
        if (obj.has(dedupKey)) {
            return false
        }
        obj.put(dedupKey, now)
        prefs(context).edit().putString(KEY_RECENT_TRIGGERS, obj.toString()).commit()
        return true
    }

    @Synchronized
    fun addPendingAction(
        context: Context,
        action: String,
        id: String,
        type: String,
        snoozeUntilMillis: Long = 0L
    ) {
        val raw = prefs(context).getString(KEY_PENDING_ACTIONS, "[]") ?: "[]"
        val arr = try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
        val item = JSONObject().apply {
            put("action", action)
            put("id", id)
            put("type", type)
            put("snoozeUntilMillis", snoozeUntilMillis)
            put("timestamp", System.currentTimeMillis())
        }
        arr.put(item)
        prefs(context).edit().putString(KEY_PENDING_ACTIONS, arr.toString()).commit()
    }

    @Synchronized
    fun consumePendingActionsJson(context: Context): String {
        val raw = prefs(context).getString(KEY_PENDING_ACTIONS, "[]") ?: "[]"
        prefs(context).edit().remove(KEY_PENDING_ACTIONS).commit()
        return raw
    }
}
