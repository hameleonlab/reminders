package ru.hameleonlab.reminders.domain

import ru.hameleonlab.reminders.data.EventDayEntity
import ru.hameleonlab.reminders.data.EventEntity
import ru.hameleonlab.reminders.data.EventOverrideEntity
import ru.hameleonlab.reminders.data.EventWithDays
import java.time.LocalDate
import java.time.LocalDateTime

enum class SignalKind(val index: Int) {
    GATHER(0),
    LEAVE(1),
    BOTH(2)
}

data class Occurrence(
    val event: EventEntity,
    val date: LocalDate,
    val startMinute: Int,
    val endMinute: Int,
    val override: EventOverrideEntity?
) {
    val start: LocalDateTime get() = date.atStartOfDay().plusMinutes(startMinute.toLong())
    val end: LocalDateTime get() = date.atStartOfDay().plusMinutes(endMinute.toLong())
}

data class PlannedNotification(
    val notificationId: Int,
    val eventId: Long,
    val title: String,
    val text: String,
    val kind: SignalKind,
    val triggerAt: LocalDateTime,
    val soundUri: String?,
    val colorArgb: Long
)

object ScheduleCalculator {
    const val DEFAULT_GATHER_TEXT_PREFIX = "Пора собираться: "
    const val DEFAULT_LEAVE_TEXT_PREFIX = "Пора выходить: "

    fun notificationId(eventId: Long, kind: SignalKind): Int =
        ((eventId % 1_000_000L) * 10L + kind.index).toInt()

    fun occurrencesOn(
        date: LocalDate,
        events: List<EventWithDays>,
        overrides: List<EventOverrideEntity>
    ): List<Occurrence> {
        val epochDay = date.toEpochDay()
        val dayOfWeek = date.dayOfWeek.value
        val overridesToday = overrides.filter { it.dateEpochDay == epochDay }.associateBy { it.eventId }
        val result = ArrayList<Occurrence>()
        for (ew in events) {
            val event = ew.event
            if (!event.active) continue
            if (event.recurring) {
                val day = ew.day(dayOfWeek) ?: continue
                if (!day.enabled) continue
                val override = overridesToday[event.id]
                val duration = (day.endMinute - day.startMinute).coerceAtLeast(1)
                val start = (override?.newStartMinute ?: day.startMinute).coerceIn(0, 24 * 60 - 1)
                val end = (start + duration).coerceAtMost(24 * 60)
                result += Occurrence(event, date, start, end, override)
            } else {
                if (event.dateEpochDay != epochDay) continue
                result += Occurrence(event, date, event.startMinute, event.endMinute, null)
            }
        }
        return result.sortedWith(compareBy({ it.startMinute }, { it.endMinute }))
    }

    fun occurrencesInRange(
        fromDate: LocalDate,
        toDate: LocalDate,
        events: List<EventWithDays>,
        overrides: List<EventOverrideEntity>
    ): List<Occurrence> {
        val result = ArrayList<Occurrence>()
        var date = fromDate
        while (!date.isAfter(toDate)) {
            result += occurrencesOn(date, events, overrides)
            date = date.plusDays(1)
        }
        return result
    }

    fun resolveSignalText(
        sourceText: String,
        overrideText: String,
        title: String,
        defaultPrefix: String
    ): String {
        val fromOverride = overrideText.trim()
        if (fromOverride.isNotEmpty()) return fromOverride
        val fromSource = sourceText.trim()
        if (fromSource.isNotEmpty()) return fromSource
        return defaultPrefix + title
    }

    /**
     * Moments when notifications must be shown for occurrences in [fromDate, toDate].
     * Gathering and leaving signals that fall on the same minute for the same occurrence are merged.
     */
    fun planNotifications(
        events: List<EventWithDays>,
        overrides: List<EventOverrideEntity>,
        fromDate: LocalDate,
        toDate: LocalDate
    ): List<PlannedNotification> {
        val result = ArrayList<PlannedNotification>()
        var date = fromDate
        while (!date.isAfter(toDate)) {
            for (occ in occurrencesOn(date, events, overrides)) {
                if (occ.override?.cancelSignal == true) continue
                val event = occ.event
                val overrideText = occ.override?.newText.orEmpty()

                val gather = if (event.gatherEnabled) {
                    PlannedNotification(
                        notificationId = notificationId(event.id, SignalKind.GATHER),
                        eventId = event.id,
                        title = event.title,
                        text = resolveSignalText(
                            event.gatherText, overrideText, event.title, DEFAULT_GATHER_TEXT_PREFIX
                        ),
                        kind = SignalKind.GATHER,
                        triggerAt = occ.start.minusMinutes(event.gatherMinutes.toLong()),
                        soundUri = event.gatherSoundUri,
                        colorArgb = event.colorArgb
                    )
                } else null

                val leave = if (event.leaveEnabled) {
                    PlannedNotification(
                        notificationId = notificationId(event.id, SignalKind.LEAVE),
                        eventId = event.id,
                        title = event.title,
                        text = resolveSignalText(
                            event.leaveText, overrideText, event.title, DEFAULT_LEAVE_TEXT_PREFIX
                        ),
                        kind = SignalKind.LEAVE,
                        triggerAt = occ.start.minusMinutes(event.leaveMinutes.toLong()),
                        soundUri = event.leaveSoundUri,
                        colorArgb = event.colorArgb
                    )
                } else null

                if (gather != null && leave != null && gather.triggerAt == leave.triggerAt) {
                    val mergedText = if (gather.text == leave.text) {
                        gather.text
                    } else {
                        listOf(gather.text, leave.text).filter { it.isNotBlank() }.joinToString("\n")
                    }
                    result += PlannedNotification(
                        notificationId = notificationId(event.id, SignalKind.BOTH),
                        eventId = event.id,
                        title = event.title,
                        text = mergedText,
                        kind = SignalKind.BOTH,
                        triggerAt = gather.triggerAt,
                        soundUri = leave.soundUri ?: gather.soundUri,
                        colorArgb = event.colorArgb
                    )
                } else {
                    if (gather != null) result += gather
                    if (leave != null) result += leave
                }
            }
            date = date.plusDays(1)
        }
        return result.sortedBy { it.triggerAt }
    }

    fun isDayActiveForEvent(days: List<EventDayEntity>, dayOfWeek: Int): Boolean =
        days.any { it.dayOfWeek == dayOfWeek && it.enabled }

    fun nextActiveDate(ew: EventWithDays, from: LocalDate): LocalDate {
        if (!ew.event.recurring) return from
        var date = from
        repeat(7) {
            val day = ew.day(date.dayOfWeek.value)
            if (day != null && day.enabled) return date
            date = date.plusDays(1)
        }
        return from
    }
}
