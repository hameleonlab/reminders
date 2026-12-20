package ru.hameleonlab.reminders

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.launch
import ru.hameleonlab.reminders.notifications.NotificationHelper
import ru.hameleonlab.reminders.notifications.ResyncWorker
import java.util.concurrent.TimeUnit

class RemindersApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.ensureDefaultChannel(this)

        val periodicWork = PeriodicWorkRequestBuilder<ResyncWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            ResyncWorker.UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicWork
        )

        container.appScope.launch {
            container.scheduler.rescheduleAll()
        }
    }
}
