package ru.hameleonlab.reminders.notifications

import android.content.Context
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri

data class SoundItem(
    val uri: String,
    val title: String,
    val type: Int
)

object SoundPicker {
    fun listSounds(context: Context): List<SoundItem> {
        val result = ArrayList<SoundItem>()
        val ringtoneManager = RingtoneManager(context)
        val types = listOf(
            RingtoneManager.TYPE_ALARM,
            RingtoneManager.TYPE_NOTIFICATION,
            RingtoneManager.TYPE_RINGTONE
        )
        for (type in types) {
            try {
                ringtoneManager.setType(type)
                val cursor = ringtoneManager.cursor ?: continue
                cursor.use {
                    while (it.moveToNext()) {
                        val uri = ringtoneManager.getRingtoneUri(it.position)?.toString() ?: continue
                        val title = it.getString(RingtoneManager.TITLE_COLUMN_INDEX)
                            ?.takeIf { t -> t.isNotBlank() } ?: continue
                        result += SoundItem(uri, title, type)
                    }
                }
            } catch (_: Exception) {
                // skip unavailable category
            }
        }
        return result
    }

    fun titleFor(context: Context, soundUri: String?): String {
        if (soundUri.isNullOrBlank()) return "По умолчанию"
        return NotificationHelper.soundTitle(context, soundUri) ?: "Системный звук"
    }

    fun typeLabel(type: Int): String = when (type) {
        RingtoneManager.TYPE_ALARM -> "Будильники"
        RingtoneManager.TYPE_NOTIFICATION -> "Уведомления"
        RingtoneManager.TYPE_RINGTONE -> "Звонки"
        else -> "Звуки"
    }
}

class SoundPreviewPlayer {
    private var ringtone: Ringtone? = null

    fun play(context: Context, soundUri: String) {
        stop()
        try {
            ringtone = RingtoneManager.getRingtone(context.applicationContext, Uri.parse(soundUri))
            ringtone?.play()
        } catch (_: Exception) {
            ringtone = null
        }
    }

    fun stop() {
        try {
            ringtone?.stop()
        } catch (_: Exception) {
        }
        ringtone = null
    }
}
