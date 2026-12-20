package ru.hameleonlab.reminders.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

val EVENT_COLOR_PALETTE: List<Long> = listOf(
    0xFF4285F4, // синий
    0xFF33B679, // зелёный
    0xFFF6BF26, // жёлтый
    0xFFE67C73, // красный
    0xFF8E24AA, // фиолетовый
    0xFFF4511E, // оранжевый
    0xFF039BE5, // голубой
    0xFFD81B60, // розовый
    0xFF7986CB, // лавандовый
    0xFF616161  // графит
)

const val DEFAULT_EVENT_COLOR: Long = 0xFF4285F4

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val active: Boolean = true,
    val recurring: Boolean = false,
    val dateEpochDay: Long? = null,
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 10 * 60,
    val gatherEnabled: Boolean = true,
    val gatherMinutes: Int = 30,
    val gatherText: String = "",
    val leaveEnabled: Boolean = true,
    val leaveMinutes: Int = 10,
    val leaveText: String = "",
    val gatherSoundUri: String? = null,
    val leaveSoundUri: String? = null,
    val colorArgb: Long = DEFAULT_EVENT_COLOR
)

@Entity(
    tableName = "event_days",
    primaryKeys = ["eventId", "dayOfWeek"],
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class EventDayEntity(
    val eventId: Long,
    val dayOfWeek: Int,
    val enabled: Boolean,
    val startMinute: Int,
    val endMinute: Int
)

@Entity(
    tableName = "event_overrides",
    indices = [Index(value = ["eventId", "dateEpochDay"], unique = true)],
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class EventOverrideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val dateEpochDay: Long,
    val cancelSignal: Boolean = false,
    val newStartMinute: Int? = null,
    val newText: String = ""
)

data class EventWithDays(
    @Embedded val event: EventEntity,
    @Relation(parentColumn = "id", entityColumn = "eventId") val days: List<EventDayEntity>
) {
    fun day(dayOfWeek: Int): EventDayEntity? = days.firstOrNull { it.dayOfWeek == dayOfWeek }
}
