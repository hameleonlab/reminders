package ru.hameleonlab.reminders.data

import androidx.room.withTransaction

class EventRepository(
    private val db: AppDatabase,
    private val onScheduleChanged: suspend () -> Unit
) {
    private val eventDao = db.eventDao()
    private val overrideDao = db.overrideDao()

    fun observeEvents(): kotlinx.coroutines.flow.Flow<List<EventWithDays>> = eventDao.observeAllWithDays()
    fun observeEvent(id: Long): kotlinx.coroutines.flow.Flow<EventWithDays?> = eventDao.observeWithDays(id)
    fun observeOverrides(): kotlinx.coroutines.flow.Flow<List<EventOverrideEntity>> = overrideDao.observeAll()
    fun observeOverridesForEvent(eventId: Long): kotlinx.coroutines.flow.Flow<List<EventOverrideEntity>> =
        overrideDao.observeForEvent(eventId)

    suspend fun getEvent(id: Long): EventWithDays? = eventDao.getWithDays(id)

    suspend fun findOverride(eventId: Long, dateEpochDay: Long): EventOverrideEntity? =
        overrideDao.findByDate(eventId, dateEpochDay)

    suspend fun findOverrideById(id: Long): EventOverrideEntity? =
        overrideDao.getById(id)

    suspend fun saveEvent(event: EventEntity, days: List<EventDayEntity>): Long {
        val savedId = db.withTransaction {
            val id = if (event.id == 0L) {
                eventDao.insertEvent(event)
            } else {
                eventDao.updateEvent(event)
                event.id
            }
            eventDao.deleteDays(id)
            if (event.recurring) {
                eventDao.insertDays(days.map { it.copy(eventId = id) })
            } else {
                overrideDao.deleteForEvent(id)
            }
            id
        }
        onScheduleChanged()
        return savedId
    }

    suspend fun deleteEvent(event: EventEntity) {
        db.withTransaction {
            eventDao.deleteEvent(event)
        }
        onScheduleChanged()
    }

    suspend fun setActive(id: Long, active: Boolean) {
        eventDao.setActive(id, active)
        onScheduleChanged()
    }

    suspend fun saveOverride(override: EventOverrideEntity) {
        db.withTransaction {
            val conflict = overrideDao.findByDate(override.eventId, override.dateEpochDay)
            if (conflict != null && conflict.id != override.id) {
                if (override.id != 0L) overrideDao.deleteById(override.id)
                overrideDao.upsert(override.copy(id = conflict.id))
            } else {
                overrideDao.upsert(override)
            }
        }
        onScheduleChanged()
    }

    suspend fun deleteOverride(id: Long) {
        overrideDao.deleteById(id)
        onScheduleChanged()
    }
}
