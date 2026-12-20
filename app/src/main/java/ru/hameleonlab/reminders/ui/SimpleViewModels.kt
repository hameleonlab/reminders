package ru.hameleonlab.reminders.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.hameleonlab.reminders.AppContainer
import ru.hameleonlab.reminders.data.AppSettings
import ru.hameleonlab.reminders.data.EventOverrideEntity
import ru.hameleonlab.reminders.data.EventRepository
import ru.hameleonlab.reminders.data.EventWithDays
import ru.hameleonlab.reminders.data.SettingsRepository

data class CalendarData(
    val events: List<EventWithDays> = emptyList(),
    val overrides: List<EventOverrideEntity> = emptyList()
)

class CalendarViewModel(repo: EventRepository) : ViewModel() {
    val data: StateFlow<CalendarData> = combine(
        repo.observeEvents(),
        repo.observeOverrides()
    ) { events, overrides -> CalendarData(events, overrides) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CalendarData())
}

class EventListViewModel(private val repo: EventRepository) : ViewModel() {
    val events: StateFlow<List<EventWithDays>> = repo.observeEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setActive(id: Long, active: Boolean) {
        viewModelScope.launch { repo.setActive(id, active) }
    }
}

class OverrideListViewModel(private val container: AppContainer, eventId: Long) : ViewModel() {
    val event: StateFlow<EventWithDays?> = container.eventRepository.observeEvent(eventId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val overrides: StateFlow<List<EventOverrideEntity>> =
        container.eventRepository.observeOverridesForEvent(eventId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun deleteOverride(id: Long) {
        viewModelScope.launch { container.eventRepository.deleteOverride(id) }
    }
}

class SettingsViewModel(private val repo: SettingsRepository) : ViewModel() {
    val settings: StateFlow<AppSettings> = repo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.update(transform) }
    }
}
