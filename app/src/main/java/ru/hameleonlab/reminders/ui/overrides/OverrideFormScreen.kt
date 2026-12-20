package ru.hameleonlab.reminders.ui.overrides

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import ru.hameleonlab.reminders.AppContainer
import ru.hameleonlab.reminders.ui.OverrideFormViewModel
import ru.hameleonlab.reminders.ui.appViewModel
import ru.hameleonlab.reminders.ui.components.AppDatePickerDialog
import ru.hameleonlab.reminders.ui.components.AppTimePickerDialog
import ru.hameleonlab.reminders.ui.components.PickerField
import ru.hameleonlab.reminders.ui.components.SectionTitle
import ru.hameleonlab.reminders.util.formatTime
import ru.hameleonlab.reminders.util.formatWeekdayDayMonth
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverrideFormScreen(
    container: AppContainer,
    eventId: Long,
    overrideId: Long,
    dateEpochDay: Long,
    onBack: () -> Unit
) {
    val vm: OverrideFormViewModel = appViewModel(
        container,
        key = "override_form_${eventId}_${overrideId}_$dateEpochDay"
    ) { OverrideFormViewModel(it, eventId, overrideId, dateEpochDay) }
    val state = vm.state
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.saved) {
        if (state.saved) onBack()
    }
    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            vm.consumeError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = { Text("Изменение события") },
                actions = {
                    if (state.id != 0L) {
                        IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("override_delete")) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить")
                        }
                    }
                    IconButton(onClick = { vm.save() }, enabled = state.loaded, modifier = Modifier.testTag("override_save")) {
                        Icon(Icons.Default.Check, contentDescription = "Сохранить")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (!state.loaded) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            val date = LocalDate.ofEpochDay(state.dateEpochDay)
            val dayConfig = state.days.firstOrNull { it.dayOfWeek == date.dayOfWeek.value }
            val dayActive = dayConfig?.enabled == true

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(state.eventColor))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = state.eventTitle.ifBlank { "Событие" },
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                PickerField(
                    label = "Дата изменения",
                    value = "${formatWeekdayDayMonth(date)} ${date.year}",
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                )

                if (state.recurring && !dayActive) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "В этот день недели событие не повторяется — изменение не будет применено",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else if (state.recurring && dayConfig != null) {
                    Text(
                        text = "По расписанию: ${formatTime(dayConfig.startMinute)}–${formatTime(dayConfig.endMinute)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SectionTitle("Время начала")
                if (state.cancelSignal) {
                    Text(
                        text = "Сигналы отменены — перенос времени не применяется",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    PickerField(
                        label = "Новое время начала",
                        value = formatTime(state.newStartMinute),
                        onClick = { showTimePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        tag = "override_new_time"
                    )
                    Text(
                        text = "Событие в эту дату сдвинется на новое время, длительность сохранится. Если оставить исходное время, перенос не применяется.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SectionTitle("Сигналы")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Отменить сигналы на эту дату", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "Оба сигнала («собираться» и «выходить») не придут",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.cancelSignal,
                        onCheckedChange = { value -> vm.update { it.copy(cancelSignal = value) } },
                        modifier = Modifier.testTag("cancel_switch")
                    )
                }

                if (!state.cancelSignal) {
                    OutlinedTextField(
                        value = state.newText,
                        onValueChange = { value -> vm.update { it.copy(newText = value) } },
                        label = { Text("Новое описание уведомления") },
                        placeholder = { Text("Оставьте пустым — будет текст из события") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "Изменение применяется только к выбранной дате. Остальные дни повторяющегося события не меняются.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            title = "Дата изменения",
            initialDate = LocalDate.ofEpochDay(state.dateEpochDay),
            onDismiss = { showDatePicker = false },
            onConfirm = { date ->
                vm.setDate(date.toEpochDay())
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        AppTimePickerDialog(
            title = "Новое время начала",
            initialMinute = state.newStartMinute,
            onDismiss = { showTimePicker = false },
            onConfirm = { minute ->
                vm.update { it.copy(newStartMinute = minute) }
                showTimePicker = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Удалить изменение?") },
            text = { Text("Для этой даты снова будет действовать общее расписание события.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    vm.delete()
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Отмена") }
            }
        )
    }
}
