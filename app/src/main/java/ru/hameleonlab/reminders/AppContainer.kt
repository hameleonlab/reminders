package ru.hameleonlab.reminders

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import ru.hameleonlab.reminders.data.AppDatabase
import ru.hameleonlab.reminders.data.EventRepository
import ru.hameleonlab.reminders.data.SettingsRepository
import ru.hameleonlab.reminders.notifications.AlarmScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database: AppDatabase = AppDatabase.build(appContext)
    val scheduler: AlarmScheduler = AlarmScheduler(appContext, database)
    val eventRepository = EventRepository(database) { scheduler.rescheduleAll() }
    val settingsRepository = SettingsRepository(appContext)
}
