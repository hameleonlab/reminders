package ru.hameleonlab.reminders.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Transaction
    @Query("SELECT * FROM events ORDER BY title COLLATE NOCASE")
    fun observeAllWithDays(): Flow<List<EventWithDays>>

    @Transaction
    @Query("SELECT * FROM events ORDER BY title COLLATE NOCASE")
    suspend fun getAllWithDays(): List<EventWithDays>

    @Transaction
    @Query("SELECT * FROM events WHERE id = :id")
    fun observeWithDays(id: Long): Flow<EventWithDays?>

    @Transaction
    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun getWithDays(id: Long): EventWithDays?

    @Insert
    suspend fun insertEvent(event: EventEntity): Long

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Delete
    suspend fun deleteEvent(event: EventEntity)

    @Query("UPDATE events SET active = :active WHERE id = :id")
    suspend fun setActive(id: Long, active: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDays(days: List<EventDayEntity>)

    @Query("DELETE FROM event_days WHERE eventId = :eventId")
    suspend fun deleteDays(eventId: Long)
}

@Dao
interface OverrideDao {
    @Query("SELECT * FROM event_overrides ORDER BY dateEpochDay")
    fun observeAll(): Flow<List<EventOverrideEntity>>

    @Query("SELECT * FROM event_overrides ORDER BY dateEpochDay")
    suspend fun getAll(): List<EventOverrideEntity>

    @Query("SELECT * FROM event_overrides WHERE eventId = :eventId ORDER BY dateEpochDay")
    fun observeForEvent(eventId: Long): Flow<List<EventOverrideEntity>>

    @Query("SELECT * FROM event_overrides WHERE eventId = :eventId AND dateEpochDay = :dateEpochDay LIMIT 1")
    suspend fun findByDate(eventId: Long, dateEpochDay: Long): EventOverrideEntity?

    @Query("SELECT * FROM event_overrides WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): EventOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(override: EventOverrideEntity): Long

    @Query("DELETE FROM event_overrides WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM event_overrides WHERE eventId = :eventId")
    suspend fun deleteForEvent(eventId: Long)
}
