package ru.hameleonlab.reminders.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import ru.hameleonlab.reminders.MainActivity
import ru.hameleonlab.reminders.domain.SignalKind

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SNOOZE -> handleSnooze(context, intent)
            else -> handleReminder(context, intent)
        }
    }

    private fun handleReminder(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        val eventId = intent.getLongExtra(EXTRA_EVENT_ID, 0L)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        val kind = SignalKind.entries.getOrElse(intent.getIntExtra(EXTRA_KIND, 0)) { SignalKind.GATHER }
        val soundUri = intent.getStringExtra(EXTRA_SOUND_URI)
        val colorArgb = intent.getLongExtra(EXTRA_COLOR, 0xFF4285F4)
        NotificationHelper.showReminder(
            context = context,
            notificationId = notificationId,
            eventId = eventId,
            title = title,
            text = text,
            soundUri = soundUri,
            colorArgb = colorArgb,
            kind = kind
        )
    }

    @android.annotation.SuppressLint("ScheduleExactAlarm", "MissingPermission")
    private fun handleSnooze(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        NotificationHelper.cancel(context, notificationId)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = SNOOZE_REQUEST_BASE + (System.currentTimeMillis() % 100_000L).toInt()
        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            data = Uri.parse("reminders://snooze-alarm/$requestCode")
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_EVENT_ID, intent.getLongExtra(EXTRA_EVENT_ID, 0L))
            putExtra(EXTRA_TITLE, intent.getStringExtra(EXTRA_TITLE))
            putExtra(EXTRA_TEXT, intent.getStringExtra(EXTRA_TEXT))
            putExtra(EXTRA_KIND, intent.getIntExtra(EXTRA_KIND, 0))
            putExtra(EXTRA_SOUND_URI, intent.getStringExtra(EXTRA_SOUND_URI))
            putExtra(EXTRA_COLOR, intent.getLongExtra(EXTRA_COLOR, 0xFF4285F4))
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = System.currentTimeMillis() + NotificationHelper.SNOOZE_MINUTES * 60_000L
        if (alarmManager.canScheduleExactAlarms()) {
            val showIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerAt, showIntent),
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    companion object {
        const val ACTION_REMINDER = "ru.hameleonlab.reminders.action.REMINDER"
        const val ACTION_SNOOZE = "ru.hameleonlab.reminders.action.SNOOZE"

        const val EXTRA_NOTIFICATION_ID = "notification_id"
        const val EXTRA_EVENT_ID = "event_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"
        const val EXTRA_KIND = "kind"
        const val EXTRA_SOUND_URI = "sound_uri"
        const val EXTRA_COLOR = "color"

        private const val SNOOZE_REQUEST_BASE = 600_000
    }
}
