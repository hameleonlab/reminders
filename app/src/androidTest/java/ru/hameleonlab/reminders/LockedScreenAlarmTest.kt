package ru.hameleonlab.reminders

import android.app.Activity
import android.app.Application
import android.app.NotificationManager
import android.graphics.Bitmap
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import ru.hameleonlab.reminders.data.EventEntity
import ru.hameleonlab.reminders.domain.ScheduleCalculator
import ru.hameleonlab.reminders.domain.SignalKind
import ru.hameleonlab.reminders.notifications.NotificationHelper
import ru.hameleonlab.reminders.ui.alarm.ReminderAlarmActivity
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class LockedScreenAlarmTest {

    @Test
    fun alarmFiresOnTimeAndShowsReminderScreenWhileLocked() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as RemindersApp
        assumeTrue(
            "notification permission is not granted on this device",
            NotificationHelper.hasNotificationPermission(app)
        )
        assumeTrue(
            "full-screen intent permission is not granted on this device",
            NotificationHelper.canUseFullScreenIntent(app)
        )
        val nm = app.getSystemService(NotificationManager::class.java)

        runBlocking {
            app.container.database.clearAllTables()
            app.container.scheduler.rescheduleAll()
        }

        val alarmActivity = AtomicReference<Activity?>()
        val alarmResumed = java.util.concurrent.atomic.AtomicBoolean(false)
        val callbacks = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity is ReminderAlarmActivity) alarmActivity.set(activity)
            }

            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {
                if (activity is ReminderAlarmActivity) alarmResumed.set(true)
            }

            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        }
        app.registerActivityLifecycleCallbacks(callbacks)

        try {
            val start = LocalDateTime.now().plusMinutes(2).withSecond(0).withNano(0)
            val startMinute = start.hour * 60 + start.minute
            val event = EventEntity(
                title = "Проверка на заблокированном экране",
                active = true,
                recurring = false,
                dateEpochDay = start.toLocalDate().toEpochDay(),
                startMinute = startMinute,
                endMinute = (startMinute + 30).coerceAtMost(24 * 60),
                gatherEnabled = true,
                gatherMinutes = 1,
                gatherText = "Скоро начало события",
                leaveEnabled = false
            )
            val id = runBlocking { app.container.eventRepository.saveEvent(event, emptyList()) }
            val notificationId = ScheduleCalculator.notificationId(id, SignalKind.GATHER)
            val triggerAt = start.minusMinutes(1)
            val triggerAtMillis = triggerAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val deadline = triggerAtMillis + 45_000

            var foundAt: Long? = null
            while (System.currentTimeMillis() < deadline) {
                if (nm.activeNotifications.any { it.id == notificationId }) {
                    foundAt = System.currentTimeMillis()
                    break
                }
                Thread.sleep(500)
            }
            assertTrue("notification was not posted while the screen is locked", foundAt != null)
            val lateness = foundAt!! - triggerAtMillis
            assertTrue("notification was late by ${lateness} ms", lateness < 20_000)

            val activityDeadline = System.currentTimeMillis() + 5_000
            while (alarmActivity.get() == null && System.currentTimeMillis() < activityDeadline) {
                Thread.sleep(200)
            }
            val shownActivity = alarmActivity.get()
            assertTrue("full-screen reminder activity was not shown", shownActivity != null)
            val resumeDeadline = System.currentTimeMillis() + 5_000
            while (!alarmResumed.get() && System.currentTimeMillis() < resumeDeadline) {
                Thread.sleep(200)
            }
            assertTrue("full-screen reminder activity was not resumed", alarmResumed.get())

            Thread.sleep(2_500)
            val bitmap = instrumentation.uiAutomation.takeScreenshot()
            val dir = File(
                instrumentation.targetContext.getExternalFilesDir(null),
                "shots"
            ).apply { mkdirs() }
            FileOutputStream(File(dir, "18_locked_screen_alarm.png")).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            nm.cancel(notificationId)
            instrumentation.runOnMainSync { shownActivity?.finish() }
        } finally {
            app.unregisterActivityLifecycleCallbacks(callbacks)
        }
    }
}
