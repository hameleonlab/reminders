package ru.hameleonlab.reminders.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.hameleonlab.reminders.data.EventDayEntity
import ru.hameleonlab.reminders.data.EventEntity
import ru.hameleonlab.reminders.data.EventOverrideEntity
import ru.hameleonlab.reminders.data.EventWithDays
import java.time.LocalDate
import java.time.LocalDateTime

class ScheduleCalculatorTest {

    private val monday = LocalDate.of(2026, 12, 21)
    private val tuesday = LocalDate.of(2026, 12, 22)
    private val wednesday = LocalDate.of(2026, 12, 23)

    private fun oneTime(
        id: Long = 1,
        date: LocalDate = monday,
        startMinute: Int = 9 * 60,
        endMinute: Int = 10 * 60,
        active: Boolean = true,
        gatherEnabled: Boolean = true,
        gatherMinutes: Int = 30,
        gatherText: String = "",
        leaveEnabled: Boolean = true,
        leaveMinutes: Int = 10,
        leaveText: String = ""
    ) = EventWithDays(
        event = EventEntity(
            id = id,
            title = "Встреча",
            active = active,
            recurring = false,
            dateEpochDay = date.toEpochDay(),
            startMinute = startMinute,
            endMinute = endMinute,
            gatherEnabled = gatherEnabled,
            gatherMinutes = gatherMinutes,
            gatherText = gatherText,
            leaveEnabled = leaveEnabled,
            leaveMinutes = leaveMinutes,
            leaveText = leaveText
        ),
        days = emptyList()
    )

    private fun recurring(
        id: Long = 2,
        days: List<EventDayEntity> = listOf(
            EventDayEntity(2, 1, true, 9 * 60, 11 * 60),
            EventDayEntity(2, 3, true, 14 * 60, 15 * 60)
        ),
        gatherEnabled: Boolean = true,
        gatherMinutes: Int = 30,
        leaveEnabled: Boolean = true,
        leaveMinutes: Int = 10,
        title: String = "Тренировка"
    ) = EventWithDays(
        event = EventEntity(
            id = id,
            title = title,
            active = true,
            recurring = true,
            gatherEnabled = gatherEnabled,
            gatherMinutes = gatherMinutes,
            leaveEnabled = leaveEnabled,
            leaveMinutes = leaveMinutes
        ),
        days = days
    )

    @Test
    fun oneTimeEventShownOnlyOnItsDate() {
        val events = listOf(oneTime())
        assertEquals(1, ScheduleCalculator.occurrencesOn(monday, events, emptyList()).size)
        assertTrue(ScheduleCalculator.occurrencesOn(tuesday, events, emptyList()).isEmpty())
    }

    @Test
    fun inactiveEventIsHiddenAndHasNoSignals() {
        val events = listOf(oneTime(active = false))
        assertTrue(ScheduleCalculator.occurrencesOn(monday, events, emptyList()).isEmpty())
        assertTrue(
            ScheduleCalculator.planNotifications(events, emptyList(), monday, monday.plusDays(6)).isEmpty()
        )
    }

    @Test
    fun recurringEventAppearsOnEnabledWeekdaysWithPerDayTimes() {
        val events = listOf(recurring())
        val mondayOccurrences = ScheduleCalculator.occurrencesOn(monday, events, emptyList())
        assertEquals(1, mondayOccurrences.size)
        assertEquals(9 * 60, mondayOccurrences.first().startMinute)
        assertEquals(11 * 60, mondayOccurrences.first().endMinute)

        assertTrue(ScheduleCalculator.occurrencesOn(tuesday, events, emptyList()).isEmpty())

        val wednesdayOccurrences = ScheduleCalculator.occurrencesOn(wednesday, events, emptyList())
        assertEquals(1, wednesdayOccurrences.size)
        assertEquals(14 * 60, wednesdayOccurrences.first().startMinute)
        assertEquals(15 * 60, wednesdayOccurrences.first().endMinute)
    }

    @Test
    fun overrideShiftsStartTimeAndKeepsDuration() {
        val events = listOf(recurring())
        val override = EventOverrideEntity(
            id = 1,
            eventId = 2,
            dateEpochDay = monday.toEpochDay(),
            newStartMinute = 11 * 60
        )
        val occurrence = ScheduleCalculator.occurrencesOn(monday, events, listOf(override)).single()
        assertEquals(11 * 60, occurrence.startMinute)
        assertEquals(13 * 60, occurrence.endMinute)
        assertEquals(override, occurrence.override)

        val notifications = ScheduleCalculator.planNotifications(events, listOf(override), monday, monday)
        val gather = notifications.single { it.kind == SignalKind.GATHER }
        assertEquals(LocalDateTime.of(monday, java.time.LocalTime.of(10, 30)), gather.triggerAt)
    }

    @Test
    fun overrideCancelSignalRemovesAllNotificationsForThatDateOnly() {
        val events = listOf(recurring())
        val override = EventOverrideEntity(
            id = 1,
            eventId = 2,
            dateEpochDay = monday.toEpochDay(),
            cancelSignal = true
        )
        val mondayNotifications = ScheduleCalculator.planNotifications(
            events, listOf(override), monday, monday.plusDays(6)
        )
        assertTrue(mondayNotifications.none { it.triggerAt.toLocalDate() == monday })
        assertEquals(2, mondayNotifications.count { it.triggerAt.toLocalDate() == wednesday })
    }

    @Test
    fun overrideTextReplacesSignalText() {
        val events = listOf(recurring())
        val override = EventOverrideEntity(
            id = 1,
            eventId = 2,
            dateEpochDay = monday.toEpochDay(),
            newText = "Взять форму"
        )
        val notifications = ScheduleCalculator.planNotifications(events, listOf(override), monday, monday)
        assertEquals(2, notifications.size)
        assertTrue(notifications.all { it.text == "Взять форму" })
    }

    @Test
    fun defaultGatherTextInvitesToGetReady() {
        val events = listOf(oneTime(gatherText = "", leaveText = ""))
        val notifications = ScheduleCalculator.planNotifications(events, emptyList(), monday, monday)
        assertEquals(
            "Пора собираться: Встреча",
            notifications.single { it.kind == SignalKind.GATHER }.text
        )
        assertEquals(
            "Пора выходить: Встреча",
            notifications.single { it.kind == SignalKind.LEAVE }.text
        )
    }

    @Test
    fun notificationsUseDefaultOrSourceTexts() {
        val events = listOf(oneTime(gatherText = "Собрать документы", leaveText = ""))
        val notifications = ScheduleCalculator.planNotifications(events, emptyList(), monday, monday)
        val gather = notifications.single { it.kind == SignalKind.GATHER }
        val leave = notifications.single { it.kind == SignalKind.LEAVE }
        assertEquals("Собрать документы", gather.text)
        assertEquals("Пора выходить: Встреча", leave.text)
        assertEquals(LocalDateTime.of(monday, java.time.LocalTime.of(8, 30)), gather.triggerAt)
        assertEquals(LocalDateTime.of(monday, java.time.LocalTime.of(8, 50)), leave.triggerAt)
        assertEquals("Встреча", gather.title)
    }

    @Test
    fun sameMinuteSignalsAreMerged() {
        val events = listOf(oneTime(gatherMinutes = 15, leaveMinutes = 15))
        val notifications = ScheduleCalculator.planNotifications(events, emptyList(), monday, monday)
        assertEquals(1, notifications.size)
        assertEquals(SignalKind.BOTH, notifications.single().kind)
        assertEquals(
            ScheduleCalculator.notificationId(1, SignalKind.BOTH),
            notifications.single().notificationId
        )
    }

    @Test
    fun disabledGatherProducesOnlyLeaveNotification() {
        val events = listOf(oneTime(gatherEnabled = false))
        val notifications = ScheduleCalculator.planNotifications(events, emptyList(), monday, monday)
        assertEquals(1, notifications.size)
        assertEquals(SignalKind.LEAVE, notifications.single().kind)
    }

    @Test
    fun nextActiveDateSkipsDisabledWeekdays() {
        val ew = recurring()
        assertEquals(monday, ScheduleCalculator.nextActiveDate(ew, monday))
        assertEquals(wednesday, ScheduleCalculator.nextActiveDate(ew, tuesday))
        assertFalse(ScheduleCalculator.isDayActiveForEvent(ew.days, 2))
        assertTrue(ScheduleCalculator.isDayActiveForEvent(ew.days, 1))
    }
}
