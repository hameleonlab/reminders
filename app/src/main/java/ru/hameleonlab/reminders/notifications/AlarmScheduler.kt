package ru.hameleonlab.reminders.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.hameleonlab.reminders.MainActivity
import ru.hameleonlab.reminders.data.AppDatabase
import ru.hameleonlab.reminders.domain.PlannedNotification
import ru.hameleonlab.reminders.domain.ScheduleCalculator
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class AlarmScheduler(
    private val context: Context,
    private val db: AppDatabase
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val mutex = Mutex()

    private val showIntent: PendingIntent by lazy {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    suspend fun rescheduleAll() {
        mutex.withLock {
            cancelScheduledAlarms()

            val events = db.eventDao().getAllWithDays()
            val overrides = db.overrideDao().getAll()
            val today = LocalDate.now()
            val now = LocalDateTime.now()
            val zone = ZoneId.systemDefault()

            val planned = ScheduleCalculator.planNotifications(
                events = events,
                overrides = overrides,
                fromDate = today,
                toDate = today.plusDays(HORIZON_DAYS - 1L)
            )
                .filter { it.triggerAt.isAfter(now) }
                .sortedBy { it.triggerAt }
                .take(MAX_ALARMS)

            val codes = HashSet<String>()
            planned.forEachIndexed { index, notification ->
                val requestCode = BASE_REQUEST_CODE + index
                val triggerAtMillis = notification.triggerAt.atZone(zone).toInstant().toEpochMilli()
                scheduleAlarm(triggerAtMillis, buildPendingIntent(requestCode, notification))
                codes += requestCode.toString()
            }
            prefs.edit().putStringSet(KEY_SCHEDULED_CODES, codes).apply()
        }
    }

    private fun cancelScheduledAlarms() {
        val codes = prefs.getStringSet(KEY_SCHEDULED_CODES, emptySet()).orEmpty()
        for (code in codes) {
            val requestCode = code.toIntOrNull() ?: continue
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_REMINDER
                data = Uri.parse("reminders://trigger/$requestCode")
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
        prefs.edit().remove(KEY_SCHEDULED_CODES).apply()
    }

    private fun buildPendingIntent(requestCode: Int, n: PlannedNotification): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_REMINDER
            data = Uri.parse("reminders://trigger/$requestCode")
            putExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, n.notificationId)
            putExtra(ReminderReceiver.EXTRA_EVENT_ID, n.eventId)
            putExtra(ReminderReceiver.EXTRA_TITLE, n.title)
            putExtra(ReminderReceiver.EXTRA_TEXT, n.text)
            putExtra(ReminderReceiver.EXTRA_KIND, n.kind.index)
            putExtra(ReminderReceiver.EXTRA_SOUND_URI, n.soundUri)
            putExtra(ReminderReceiver.EXTRA_COLOR, n.colorArgb)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @android.annotation.SuppressLint("ScheduleExactAlarm", "MissingPermission")
    private fun scheduleAlarm(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        if (alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    companion object {
        private const val PREFS_NAME = "alarm_scheduler"
        private const val KEY_SCHEDULED_CODES = "scheduled_codes"
        private const val BASE_REQUEST_CODE = 1000
        private const val HORIZON_DAYS = 7L
        private const val MAX_ALARMS = 400
    }
}
