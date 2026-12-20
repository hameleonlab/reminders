package ru.hameleonlab.reminders.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ru.hameleonlab.reminders.AppContainer
import ru.hameleonlab.reminders.data.DEFAULT_EVENT_COLOR
import ru.hameleonlab.reminders.data.EventDayEntity
import ru.hameleonlab.reminders.data.EventEntity
import ru.hameleonlab.reminders.data.EventOverrideEntity
import ru.hameleonlab.reminders.data.EventWithDays
import java.time.LocalDate

data class DayForm(
    val enabled: Boolean,
    val startMinute: Int,
    val endMinute: Int
)

data class EventFormState(
    val loaded: Boolean = false,
    val id: Long = 0,
    val title: String = "",
    val active: Boolean = true,
    val recurring: Boolean = false,
    val dateEpochDay: Long = LocalDate.now().toEpochDay(),
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 9 * 60 + 30,
    val days: List<DayForm> = List(7) { DayForm(false, 9 * 60, 9 * 60 + 30) },
    val gatherEnabled: Boolean = true,
    val gatherMinutes: Int = 30,
    val gatherText: String = "",
    val leaveEnabled: Boolean = true,
    val leaveMinutes: Int = 10,
    val leaveText: String = "",
    val gatherSoundUri: String? = null,
    val leaveSoundUri: String? = null,
    val colorArgb: Long = DEFAULT_EVENT_COLOR,
    val error: String? = null,
    val saved: Boolean = false
)

class EventFormViewModel(
    private val container: AppContainer,
    private val eventId: Long,
    prefillDateEpochDay: Long,
    prefillStartMinute: Int
) : ViewModel() {

    var state by mutableStateOf(
        EventFormState(
            dateEpochDay = if (prefillDateEpochDay >= 0) prefillDateEpochDay else LocalDate.now().toEpochDay()
        )
    )
        private set

    init {
        viewModelScope.launch {
            val settings = container.settingsRepository.settings.first()
            if (eventId <= 0) {
                val start = if (prefillStartMinute in 0..1439) prefillStartMinute else 9 * 60
                val end = (start + 30).coerceAtMost(23 * 60 + 59)
                state = EventFormState(
                    loaded = true,
                    id = 0,
                    dateEpochDay = state.dateEpochDay,
                    startMinute = start,
                    endMinute = end,
                    days = List(7) { DayForm(false, start, end) },
                    gatherEnabled = settings.defaultGatherEnabled,
                    gatherMinutes = settings.defaultGatherMinutes,
                    leaveEnabled = settings.defaultLeaveEnabled,
                    leaveMinutes = settings.defaultLeaveMinutes,
                    gatherSoundUri = settings.defaultGatherSoundUri,
                    leaveSoundUri = settings.defaultLeaveSoundUri,
                    colorArgb = settings.defaultColorArgb
                )
            } else {
                val ew = container.eventRepository.getEvent(eventId)
                if (ew == null) {
                    state = state.copy(loaded = true, saved = true)
                    return@launch
                }
                val e = ew.event
                state = EventFormState(
                    loaded = true,
                    id = e.id,
                    title = e.title,
                    active = e.active,
                    recurring = e.recurring,
                    dateEpochDay = e.dateEpochDay ?: LocalDate.now().toEpochDay(),
                    startMinute = e.startMinute,
                    endMinute = e.endMinute,
                    days = (1..7).map { d ->
                        val de = ew.day(d)
                        DayForm(
                            enabled = de?.enabled ?: false,
                            startMinute = de?.startMinute ?: 9 * 60,
                            endMinute = de?.endMinute ?: (9 * 60 + 30)
                        )
                    },
                    gatherEnabled = e.gatherEnabled,
                    gatherMinutes = e.gatherMinutes,
                    gatherText = e.gatherText,
                    leaveEnabled = e.leaveEnabled,
                    leaveMinutes = e.leaveMinutes,
                    leaveText = e.leaveText,
                    gatherSoundUri = e.gatherSoundUri,
                    leaveSoundUri = e.leaveSoundUri,
                    colorArgb = e.colorArgb
                )
            }
        }
    }

    fun update(transform: (EventFormState) -> EventFormState) {
        state = transform(state)
    }

    fun setRecurring(recurring: Boolean) {
        state = state.copy(recurring = recurring).let { s ->
            if (recurring && s.days.none { it.enabled }) {
                val dow = LocalDate.ofEpochDay(s.dateEpochDay).dayOfWeek.value
                s.copy(
                    days = s.days.mapIndexed { i, d ->
                        if (i + 1 == dow) d.copy(enabled = true) else d
                    }
                )
            } else s
        }
    }

    fun updateDay(index: Int, transform: (DayForm) -> DayForm) {
        state = state.copy(
            days = state.days.mapIndexed { i, d -> if (i == index) transform(d) else d }
        )
    }

    fun save() {
        val s = state
        val title = s.title.trim()
        val error = when {
            title.isEmpty() -> "Введите название события"
            s.recurring && s.days.none { it.enabled } -> "Выберите хотя бы один день недели"
            s.recurring && s.days.any { it.enabled && it.endMinute <= it.startMinute } ->
                "Время окончания должно быть позже времени начала"
            !s.recurring && s.endMinute <= s.startMinute ->
                "Время окончания должно быть позже времени начала"
            else -> null
        }
        if (error != null) {
            state = s.copy(error = error)
            return
        }
        viewModelScope.launch {
            val event = EventEntity(
                id = s.id,
                title = title,
                active = s.active,
                recurring = s.recurring,
                dateEpochDay = if (s.recurring) null else s.dateEpochDay,
                startMinute = s.startMinute,
                endMinute = s.endMinute,
                gatherEnabled = s.gatherEnabled,
                gatherMinutes = s.gatherMinutes,
                gatherText = s.gatherText.trim(),
                leaveEnabled = s.leaveEnabled,
                leaveMinutes = s.leaveMinutes,
                leaveText = s.leaveText.trim(),
                gatherSoundUri = s.gatherSoundUri,
                leaveSoundUri = s.leaveSoundUri,
                colorArgb = s.colorArgb
            )
            val days = s.days.mapIndexed { i, d ->
                EventDayEntity(
                    eventId = s.id,
                    dayOfWeek = i + 1,
                    enabled = d.enabled,
                    startMinute = d.startMinute,
                    endMinute = d.endMinute
                )
            }
            container.eventRepository.saveEvent(event, days)
            state = state.copy(saved = true, error = null)
        }
    }

    fun delete() {
        val s = state
        if (s.id == 0L) return
        viewModelScope.launch {
            container.eventRepository.deleteEvent(EventEntity(id = s.id))
            state = state.copy(saved = true)
        }
    }

    fun consumeError() {
        state = state.copy(error = null)
    }
}

data class OverrideFormState(
    val loaded: Boolean = false,
    val id: Long = 0,
    val eventId: Long = 0,
    val eventTitle: String = "",
    val eventColor: Long = DEFAULT_EVENT_COLOR,
    val recurring: Boolean = true,
    val dateEpochDay: Long = LocalDate.now().toEpochDay(),
    val days: List<EventDayEntity> = emptyList(),
    val cancelSignal: Boolean = false,
    val originalStartMinute: Int = 9 * 60,
    val newStartMinute: Int = 9 * 60,
    val newText: String = "",
    val error: String? = null,
    val saved: Boolean = false
)

class OverrideFormViewModel(
    private val container: AppContainer,
    private val eventId: Long,
    private val overrideId: Long,
    dateEpochDay: Long
) : ViewModel() {

    var state by mutableStateOf(
        OverrideFormState(
            eventId = eventId,
            dateEpochDay = if (dateEpochDay >= 0) dateEpochDay else LocalDate.now().toEpochDay()
        )
    )
        private set

    private var eventWithDays: EventWithDays? = null

    init {
        viewModelScope.launch {
            val ew = container.eventRepository.getEvent(eventId)
            if (ew == null) {
                state = state.copy(loaded = true, saved = true)
                return@launch
            }
            eventWithDays = ew
            val event = ew.event
            val existing = if (overrideId > 0) {
                container.eventRepository.findOverrideById(overrideId)
            } else {
                container.eventRepository.findOverride(eventId, state.dateEpochDay)
            }
            val date = existing?.dateEpochDay ?: state.dateEpochDay
            val originalStart = originalStart(ew, date)
            state = state.copy(
                loaded = true,
                id = existing?.id ?: 0,
                eventTitle = event.title,
                eventColor = event.colorArgb,
                recurring = event.recurring,
                dateEpochDay = date,
                days = ew.days,
                cancelSignal = existing?.cancelSignal ?: false,
                originalStartMinute = originalStart,
                newStartMinute = existing?.newStartMinute ?: originalStart,
                newText = existing?.newText.orEmpty()
            )
        }
    }

    private fun originalStart(ew: EventWithDays, dateEpochDay: Long): Int {
        val event = ew.event
        if (!event.recurring) return event.startMinute
        val day = ew.day(LocalDate.ofEpochDay(dateEpochDay).dayOfWeek.value)
        return day?.startMinute ?: event.startMinute
    }

    fun update(transform: (OverrideFormState) -> OverrideFormState) {
        state = transform(state)
    }
    fun setDate(epochDay: Long) {
        val ew = eventWithDays
        val originalStart = if (ew != null) originalStart(ew, epochDay) else state.originalStartMinute
        state = state.copy(
            dateEpochDay = epochDay,
            originalStartMinute = originalStart,
            newStartMinute = originalStart
        )
    }

    fun save() {
        val s = state
        val timeChanged = s.newStartMinute != s.originalStartMinute
        if (!s.cancelSignal && !timeChanged && s.newText.trim().isEmpty()) {
            state = s.copy(
                error = "Укажите изменение: отмените сигнал, измените время начала или описание"
            )
            return
        }
        viewModelScope.launch {
            container.eventRepository.saveOverride(
                EventOverrideEntity(
                    id = s.id,
                    eventId = s.eventId,
                    dateEpochDay = s.dateEpochDay,
                    cancelSignal = s.cancelSignal,
                    newStartMinute = if (!s.cancelSignal && timeChanged) s.newStartMinute else null,
                    newText = s.newText.trim()
                )
            )
            state = state.copy(saved = true, error = null)
        }
    }

    fun delete() {
        val s = state
        if (s.id == 0L) return
        viewModelScope.launch {
            container.eventRepository.deleteOverride(s.id)
            state = state.copy(saved = true)
        }
    }

    fun consumeError() {
        state = state.copy(error = null)
    }
}
