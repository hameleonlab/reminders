package ru.hameleonlab.reminders.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val RU_LOCALE: Locale = Locale.forLanguageTag("ru")

private val TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
private val DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy", RU_LOCALE)
private val DAY_MONTH_FORMATTER = DateTimeFormatter.ofPattern("d MMMM", RU_LOCALE)
private val WEEKDAY_DAY_MONTH_FORMATTER = DateTimeFormatter.ofPattern("EEE, d MMM", RU_LOCALE)
private val MONTH_YEAR_FORMATTER = DateTimeFormatter.ofPattern("LLLL yyyy", RU_LOCALE)
private val DAY_MONTH_SHORT_FORMATTER = DateTimeFormatter.ofPattern("d MMM", RU_LOCALE)
private val DAY_MONTH_YEAR_FORMATTER = DateTimeFormatter.ofPattern("d MMMM yyyy", RU_LOCALE)

val WEEKDAY_SHORT: List<String> = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
val WEEKDAY_FULL: List<String> = listOf(
    "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"
)

fun formatTime(minuteOfDay: Int): String {
    val m = minuteOfDay.coerceIn(0, 24 * 60)
    return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
}

fun formatDuration(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "$h ч $m мин"
        h > 0 -> "$h ч"
        else -> "$m мин"
    }
}

fun formatDate(date: LocalDate): String = date.format(DATE_FORMATTER)

fun formatDayMonth(date: LocalDate): String = date.format(DAY_MONTH_FORMATTER)

fun formatWeekdayDayMonth(date: LocalDate): String = date.format(WEEKDAY_DAY_MONTH_FORMATTER)

fun formatMonthYear(date: LocalDate): String = date.format(MONTH_YEAR_FORMATTER)

fun formatDayMonthShort(date: LocalDate): String = date.format(DAY_MONTH_SHORT_FORMATTER)

fun formatDayMonthYear(date: LocalDate): String = date.format(DAY_MONTH_YEAR_FORMATTER)

fun formatWeekRange(weekStart: LocalDate): String {
    val weekEnd = weekStart.plusDays(6)
    return if (weekStart.month == weekEnd.month && weekStart.year == weekEnd.year) {
        "${weekStart.dayOfMonth} – ${formatDayMonthYear(weekEnd)}"
    } else {
        "${formatDayMonth(weekStart)} – ${formatDayMonthYear(weekEnd)}"
    }
}

fun dayOfWeekIndex(dayOfWeek: DayOfWeek): Int = dayOfWeek.value - 1

fun weekdayNameShort(dayOfWeek: Int): String = WEEKDAY_SHORT[(dayOfWeek - 1).coerceIn(0, 6)]

fun weekdayNameFull(dayOfWeek: Int): String = WEEKDAY_FULL[(dayOfWeek - 1).coerceIn(0, 6)]
