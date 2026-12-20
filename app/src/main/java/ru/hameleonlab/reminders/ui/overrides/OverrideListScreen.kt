package ru.hameleonlab.reminders.ui.overrides

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.hameleonlab.reminders.AppContainer
import ru.hameleonlab.reminders.data.EventOverrideEntity
import ru.hameleonlab.reminders.domain.ScheduleCalculator
import ru.hameleonlab.reminders.ui.OverrideListViewModel
import ru.hameleonlab.reminders.ui.appViewModel
import ru.hameleonlab.reminders.util.formatTime
import ru.hameleonlab.reminders.util.formatWeekdayDayMonth
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverrideListScreen(
    container: AppContainer,
    eventId: Long,
    onBack: () -> Unit,
    onAdd: (LocalDate) -> Unit,
    onEdit: (Long, LocalDate) -> Unit
) {
    val vm: OverrideListViewModel = appViewModel(container, key = "overrides_$eventId") {
        OverrideListViewModel(it, eventId)
    }
    val event by vm.event.collectAsStateWithLifecycle()
    val overrides by vm.overrides.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<EventOverrideEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = { Text("Изменения события") }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                val date = event?.let { ScheduleCalculator.nextActiveDate(it, LocalDate.now()) }
                    ?: LocalDate.now()
                onAdd(date)
            }) {
                Icon(Icons.Default.Add, contentDescription = "Добавить изменение")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            event?.let { ew ->
                item(key = "header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Box(
                            Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(ew.event.colorArgb))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = ew.event.title.ifBlank { "Без названия" },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
            if (overrides.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Нет изменений", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Изменение позволяет для конкретной даты перенести событие или отменить сигналы, не меняя общее расписание.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(items = overrides, key = { it.id }) { override ->
                    OverrideCard(
                        override = override,
                        onClick = { onEdit(override.id, LocalDate.ofEpochDay(override.dateEpochDay)) },
                        onDelete = { pendingDelete = override }
                    )
                }
            }
        }
    }

    pendingDelete?.let { override ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить изменение?") },
            text = { Text("Для этой даты снова будет действовать общее расписание события.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    vm.deleteOverride(override.id)
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Отмена") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverrideCard(
    override: EventOverrideEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val date = LocalDate.ofEpochDay(override.dateEpochDay)
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${formatWeekdayDayMonth(date)} ${date.year}",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        override.cancelSignal -> "Сигналы отменены"
                        override.newStartMinute != null -> "Новое время начала: ${formatTime(override.newStartMinute)}"
                        else -> "Без переноса времени"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (override.cancelSignal) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                )
                if (override.newText.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Текст уведомления: ${override.newText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Удалить")
            }
        }
    }
}
