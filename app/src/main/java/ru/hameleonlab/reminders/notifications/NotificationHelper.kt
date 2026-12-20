package ru.hameleonlab.reminders.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.hameleonlab.reminders.MainActivity
import ru.hameleonlab.reminders.R
import ru.hameleonlab.reminders.domain.SignalKind
import ru.hameleonlab.reminders.ui.alarm.ReminderAlarmActivity

object NotificationHelper {
    const val CHANNEL_DEFAULT = "reminders_default_v2"
    const val SNOOZE_MINUTES = 5L
    private const val LEGACY_CHANNEL_DEFAULT = "reminders_default"

    private fun soundAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun hasNotificationPermission(context: Context): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true
    }

    fun ensureDefaultChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.deleteNotificationChannel(LEGACY_CHANNEL_DEFAULT)
        if (nm.getNotificationChannel(CHANNEL_DEFAULT) != null) return
        val channel = NotificationChannel(
            CHANNEL_DEFAULT,
            "Напоминалки",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Уведомления о событиях и сигналы «собираться» / «выходить»"
            setSound(Settings.System.DEFAULT_ALARM_ALERT_URI, soundAttributes())
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 250, 500)
            enableLights(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    fun soundTitle(context: Context, soundUri: String?): String? {
        if (soundUri.isNullOrBlank()) return null
        return try {
            val ringtone = RingtoneManager.getRingtone(context, Uri.parse(soundUri))
            ringtone?.getTitle(context)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /** Returns notification channel id matching the given sound, or the default channel. */
    fun ensureChannelForSound(context: Context, soundUri: String?): String {
        ensureDefaultChannel(context)
        if (soundUri.isNullOrBlank()) return CHANNEL_DEFAULT
        val nm = context.getSystemService(NotificationManager::class.java) ?: return CHANNEL_DEFAULT
        val title = soundTitle(context, soundUri) ?: return CHANNEL_DEFAULT
        val uri = Uri.parse(soundUri)
        val channelId = "reminders_s_" + Integer.toHexString(soundUri.hashCode())
        if (nm.getNotificationChannel(channelId) != null) return channelId
        val channel = NotificationChannel(
            channelId,
            "Напоминалки: $title",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Сигналы событий со звуком «$title»"
            setSound(uri, soundAttributes())
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 250, 500)
            enableLights(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
        return channelId
    }

    fun showReminder(
        context: Context,
        notificationId: Int,
        eventId: Long,
        title: String,
        text: String,
        soundUri: String?,
        colorArgb: Long,
        kind: SignalKind
    ) {
        if (!hasNotificationPermission(context)) return
        val channelId = ensureChannelForSound(context, soundUri)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 100_000,
            buildSnoozeIntent(context, notificationId, eventId, title, text, kind, soundUri, colorArgb),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setColor(colorArgb.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setContentIntent(contentIntent)
            .addAction(0, "Отложить на $SNOOZE_MINUTES мин", snoozePendingIntent)

        if (canUseFullScreenIntent(context)) {
            val fullScreenIntent = Intent(context, ReminderAlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                data = Uri.parse("reminders://alarm-screen/$notificationId/${kind.index}")
                putReminderExtras(notificationId, eventId, title, text, kind, soundUri, colorArgb)
            }
            val fullScreenPendingIntent = PendingIntent.getActivity(
                context,
                notificationId + 300_000,
                fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        val notification = builder.build()
        try {
            nm.notify(notificationId, notification)
        } catch (_: SecurityException) {
            // permission revoked between checks
        }
    }

    fun buildSnoozeIntent(
        context: Context,
        notificationId: Int,
        eventId: Long,
        title: String,
        text: String,
        kind: SignalKind,
        soundUri: String?,
        colorArgb: Long
    ): Intent = Intent(context, ReminderReceiver::class.java).apply {
        action = ReminderReceiver.ACTION_SNOOZE
        data = Uri.parse("reminders://snooze/$notificationId/${System.currentTimeMillis()}")
        putReminderExtras(notificationId, eventId, title, text, kind, soundUri, colorArgb)
    }

    private fun Intent.putReminderExtras(
        notificationId: Int,
        eventId: Long,
        title: String,
        text: String,
        kind: SignalKind,
        soundUri: String?,
        colorArgb: Long
    ): Intent {
        putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        putExtra(ReminderReceiver.EXTRA_EVENT_ID, eventId)
        putExtra(ReminderReceiver.EXTRA_TITLE, title)
        putExtra(ReminderReceiver.EXTRA_TEXT, text)
        putExtra(ReminderReceiver.EXTRA_KIND, kind.index)
        putExtra(ReminderReceiver.EXTRA_SOUND_URI, soundUri)
        putExtra(ReminderReceiver.EXTRA_COLOR, colorArgb)
        return this
    }

    fun cancel(context: Context, notificationId: Int) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(notificationId)
    }

    fun showTestNotification(context: Context, soundUri: String?) {
        showReminder(
            context = context,
            notificationId = 999_999,
            eventId = 0L,
            title = "Проверка уведомления",
            text = "Так будут выглядеть напоминания о ваших событиях",
            soundUri = soundUri,
            colorArgb = 0xFF4285F4,
            kind = SignalKind.GATHER
        )
    }
}
