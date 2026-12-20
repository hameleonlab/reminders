package ru.hameleonlab.reminders.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ru.hameleonlab.reminders.RemindersApp

class ResyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? RemindersApp ?: return Result.success()
        return try {
            app.container.scheduler.rescheduleAll()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK = "reminders_periodic_resync"
        const val UNIQUE_NOW_WORK = "reminders_resync_now"
    }
}
