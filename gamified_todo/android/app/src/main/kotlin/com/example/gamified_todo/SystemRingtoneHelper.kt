package com.example.gamified_todo

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.AlarmClock
import android.provider.MediaStore
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

object SystemRingtoneHelper {
    private const val PREFS_NAME = "bounty_ringtone_uris"

    fun getOrCreatePresetAlarmWavFile(context: Context, isCoin: Boolean): File {
        val dir = File(context.filesDir, "ringtones").apply { mkdirs() }
        val fileName = if (isCoin) "bounty_coin_alarm_v1.wav" else "bounty_jackpot_alarm_v1.wav"
        val outFile = File(dir, fileName)
        if (outFile.exists() && outFile.length() > 44L) {
            return outFile
        }

        val resId = if (isCoin) R.raw.coin else R.raw.jackpot
        val rawBytes = context.resources.openRawResource(resId).use { it.readBytes() }
        if (rawBytes.size <= 44) {
            FileOutputStream(outFile).use { it.write(rawBytes) }
            return outFile
        }

        val header = rawBytes.copyOfRange(0, 44)
        val pcmData = rawBytes.copyOfRange(44, rawBytes.size)
        val outStream = ByteArrayOutputStream()
        outStream.write(header)

        if (isCoin) {
            val shortGap = ByteArray(13230)
            val longGap = ByteArray(48510)
            repeat(15) {
                outStream.write(pcmData)
                outStream.write(shortGap)
                outStream.write(pcmData)
                outStream.write(longGap)
            }
        } else {
            val gap = ByteArray(44100)
            repeat(15) {
                outStream.write(pcmData)
                outStream.write(gap)
            }
        }

        val result = outStream.toByteArray()
        val totalDataLen = result.size - 44
        writeLittleEndianInt(result, 4, 36 + totalDataLen)
        writeLittleEndianInt(result, 40, totalDataLen)

        FileOutputStream(outFile).use { it.write(result) }
        return outFile
    }

    private fun writeLittleEndianInt(buffer: ByteArray, offset: Int, value: Int) {
        val bytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()
        System.arraycopy(bytes, 0, buffer, offset, 4)
    }

    fun persistCustomRingtoneFile(
        context: Context,
        sourcePath: String?,
        fileName: String,
        base64Data: String?
    ): File? {
        val dir = File(context.filesDir, "ringtones").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\-\\u4e00-\\u9fa5]"), "_")
            .ifEmpty { "custom_ringtone.mp3" }
        val hashSeed = "${sourcePath ?: ""}_$safeName"
        val hashPrefix = shortHash(hashSeed)
        val targetFile = File(dir, "${hashPrefix}_$safeName")

        if (!sourcePath.isNullOrEmpty()) {
            val srcFile = File(sourcePath)
            if (srcFile.exists() && srcFile.canRead()) {
                if (srcFile.absolutePath == targetFile.absolutePath) {
                    return targetFile
                }
                try {
                    FileInputStream(srcFile).use { input ->
                        FileOutputStream(targetFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    return targetFile
                } catch (_: Exception) {
                }
            }
        }

        if (!base64Data.isNullOrEmpty()) {
            try {
                val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                FileOutputStream(targetFile).use { it.write(bytes) }
                return targetFile
            } catch (_: Exception) {
            }
        }

        return if (targetFile.exists() && targetFile.length() > 0L) targetFile else null
    }

    fun resolveSystemClockRingtoneUri(
        context: Context,
        ringtoneType: String?,
        ringtonePath: String?,
        ringtoneName: String?
    ): Uri? {
        val sourceFile: File
        val cacheKey: String
        val displayName: String
        val title: String
        val mimeType: String

        if (ringtoneType == "custom" && !ringtonePath.isNullOrEmpty() && File(ringtonePath).exists()) {
            sourceFile = File(ringtonePath)
            mimeType = guessAudioMimeType(sourceFile.name)
            val ext = sourceFile.extension.lowercase().ifEmpty { "mp3" }
            val hash = shortHash("${sourceFile.absolutePath}_${sourceFile.length()}")
            cacheKey = "custom_$hash"
            displayName = "bounty_do_custom_$hash.$ext"
            title = if (!ringtoneName.isNullOrEmpty()) "Bounty-Do $ringtoneName" else "Bounty-Do 自定义铃声"
        } else if (ringtonePath == "audio/coin.wav") {
            sourceFile = getOrCreatePresetAlarmWavFile(context, isCoin = true)
            cacheKey = "preset_coin_v1"
            displayName = "bounty_do_coin_v1.wav"
            title = "Bounty-Do 闪耀金币"
            mimeType = "audio/wav"
        } else {
            sourceFile = getOrCreatePresetAlarmWavFile(context, isCoin = false)
            cacheKey = "preset_jackpot_v1"
            displayName = "bounty_do_jackpot_v1.wav"
            title = "Bounty-Do 宝藏金币"
            mimeType = "audio/wav"
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedUriStr = prefs.getString(cacheKey, null)
        if (!cachedUriStr.isNullOrEmpty()) {
            try {
                val cachedUri = Uri.parse(cachedUriStr)
                val valid = context.contentResolver.openAssetFileDescriptor(cachedUri, "r")?.use {
                    it.length > 0L
                } == true
                if (valid) {
                    return cachedUri
                }
            } catch (_: Exception) {
            }
        }

        val publishedUri = publishToMediaStore(context, sourceFile, displayName, title, mimeType)
        if (publishedUri != null) {
            prefs.edit().putString(cacheKey, publishedUri.toString()).commit()
        }
        return publishedUri
    }

    private fun publishToMediaStore(
        context: Context,
        sourceFile: File,
        displayName: String,
        title: String,
        mimeType: String
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return null
        }

        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        try {
            resolver.delete(
                collection,
                "${MediaStore.Audio.Media.DISPLAY_NAME} = ?",
                arrayOf(displayName)
            )
        } catch (_: Exception) {
        }

        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.TITLE, title)
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_ALARMS}/BountyDo")
            put(MediaStore.Audio.Media.IS_ALARM, 1)
            put(MediaStore.Audio.Media.IS_RINGTONE, 1)
            put(MediaStore.Audio.Media.IS_NOTIFICATION, 1)
            put(MediaStore.Audio.Media.IS_MUSIC, 0)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }

        val insertedUri = try {
            resolver.insert(collection, values)
        } catch (_: Exception) {
            null
        } ?: return null

        return try {
            resolver.openOutputStream(insertedUri)?.use { output ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(output)
                }
            }
            val finalizeValues = ContentValues().apply {
                put(MediaStore.Audio.Media.IS_PENDING, 0)
            }
            resolver.update(insertedUri, finalizeValues, null, null)
            val id = ContentUris.parseId(insertedUri)
            ContentUris.withAppendedId(collection, id)
        } catch (_: Exception) {
            try {
                resolver.delete(insertedUri, null, null)
            } catch (_: Exception) {
            }
            null
        }
    }

    fun grantClockReadPermission(context: Context, uri: Uri, alarmIntent: Intent) {
        alarmIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        val targetPackages = mutableSetOf(
            "com.coloros.alarmclock",
            "com.oplus.alarmclock",
            "com.oneplus.deskclock",
            "com.android.deskclock"
        )

        try {
            val probe = Intent(AlarmClock.ACTION_SET_ALARM)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentActivities(
                    probe,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentActivities(probe, 0)
            }
            for (info in resolved) {
                info.activityInfo?.packageName?.let { targetPackages.add(it) }
            }
        } catch (_: Exception) {
        }

        for (pkg in targetPackages) {
            try {
                context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
        }
    }

    private fun guessAudioMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "wav" -> "audio/wav"
            "ogg", "oga" -> "audio/ogg"
            "m4a", "aac", "mp4" -> "audio/mp4"
            "flac" -> "audio/flac"
            else -> "audio/mpeg"
        }
    }

    private fun shortHash(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray())
        return digest.take(6).joinToString("") { "%02x".format(it) }
    }
}
