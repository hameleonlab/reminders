package ru.hameleonlab.reminders.ui

import ru.hameleonlab.reminders.data.EventEntity
import ru.hameleonlab.reminders.data.EventWithDays
import ru.hameleonlab.reminders.util.formatDate
import ru.hameleonlab.reminders.util.formatDuration
import ru.hameleonlab.reminders.util.formatTime
import ru.hameleonlab.reminders.util.weekdayNameShort
import java.time.LocalDate

fun scheduleSummary(ew: EventWithDays): String {
    val event = ew.event
    if (!event.recurring) {
        val date = event.dateEpochDay?.let { LocalDate.ofEpochDay(it) }
        val prefix = date?.let { formatDate(it) + ", " } ?: ""
        return prefix + "${formatTime(event.startMinute)}–${formatTime(event.endMinute)}"
    }
    val enabled = ew.days.filter { it.enabled }.sortedBy { it.dayOfWeek }
    if (enabled.isEmpty()) return "Нет активных дней"
    val sameTime = enabled.all {
        it.startMinute == enabled.first().startMinute && it.endMinute == enabled.first().endMinute
    }
    val days = enabled.joinToString(", ") { weekdayNameShort(it.dayOfWeek) }
    return if (sameTime) {
        "$days · ${formatTime(enabled.first().startMinute)}–${formatTime(enabled.first().endMinute)}"
    } else {
        enabled.joinToString("\n") { "${weekdayNameShort(it.dayOfWeek)} ${formatTime(it.startMinute)}–${formatTime(it.endMinute)}" }
    }
}

fun signalsSummary(event: EventEntity): String {
    val parts = ArrayList<String>()
    if (event.gatherEnabled) parts += "Собираться за ${formatDuration(event.gatherMinutes)}"
    if (event.leaveEnabled) parts += "Выходить за ${formatDuration(event.leaveMinutes)}"
    return if (parts.isEmpty()) "Сигналы отключены" else parts.joinToString(" · ")
}
