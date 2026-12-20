package ru.hameleonlab.reminders.ui.events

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.flowOf
import ru.hameleonlab.reminders.AppContainer
import ru.hameleonlab.reminders.notifications.SoundPicker
import ru.hameleonlab.reminders.ui.EventFormViewModel
import ru.hameleonlab.reminders.ui.appViewModel
import ru.hameleonlab.reminders.ui.components.AppDatePickerDialog
import ru.hameleonlab.reminders.ui.components.AppTimePickerDialog
import ru.hameleonlab.reminders.ui.components.ColorPicker
import ru.hameleonlab.reminders.ui.components.DurationInput
import ru.hameleonlab.reminders.ui.components.PickerField
import ru.hameleonlab.reminders.ui.components.SectionTitle
import ru.hameleonlab.reminders.ui.components.SoundPickerDialog
import ru.hameleonlab.reminders.util.WEEKDAY_FULL
import ru.hameleonlab.reminders.util.formatDate
import ru.hameleonlab.reminders.util.formatTime
import java.time.LocalDate

private enum class TimeTarget { START, END }

private enum class SoundTarget { GATHER, LEAVE }

private const val EVENT_DURATION_MINUTES = 30
private const val MAX_MINUTE_OF_DAY = 23 * 60 + 59

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventFormScreen(
    container: AppContainer,
    eventId: Long,
    prefillDate: Long,
    prefillStart: Int,
    onBack: () -> Unit,
    onOpenOverrides: (Long) -> Unit
) {
    val vm: EventFormViewModel = appViewModel(container, key = "event_form_$eventId") {
        EventFormViewModel(it, eventId, prefillDate, prefillStart)
    }
    val state = vm.state
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val overridesFlow = remember(eventId) {
        if (eventId > 0) container.eventRepository.observeOverridesForEvent(eventId) else flowOf(emptyList())
    }
    val overrides by overridesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var showDatePicker by remember { mutableStateOf(false) }
    var timeTarget by remember { mutableStateOf<TimeTarget?>(null) }
    var dayTimeTarget by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    var soundTarget by remember { mutableStateOf<SoundTarget?>(null) }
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
                title = { Text(if (eventId <= 0) "Новое событие" else "Событие") },
                actions = {
                    if (eventId > 0) {
                        IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("event_delete")) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить")
                        }
                    }
                    IconButton(onClick = { vm.save() }, enabled = state.loaded, modifier = Modifier.testTag("event_save")) {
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = state.title,
                    onValueChange = { value -> vm.update { it.copy(title = value) } },
                    label = { Text("Название") },
                    placeholder = { Text("Например, совещание") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_title")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Активность", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = if (state.active) "Событие отображается в календаре и присылает сигналы"
                            else "Событие скрыто и не присылает сигналы",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.active,
                        onCheckedChange = { value -> vm.update { it.copy(active = value) } }
                    )
                }

                SectionTitle("Расписание")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !state.recurring,
                        onClick = { vm.setRecurring(false) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        label = { Text("Разовое") }
                    )
                    SegmentedButton(
                        selected = state.recurring,
                        onClick = { vm.setRecurring(true) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        label = { Text("Повторяющееся") }
                    )
                }

                if (!state.recurring) {
                    PickerField(
                        label = "Дата события",
                        value = formatDate(LocalDate.ofEpochDay(state.dateEpochDay)),
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PickerField(
                            label = "Начало",
                            value = formatTime(state.startMinute),
                            onClick = { timeTarget = TimeTarget.START },
                            modifier = Modifier.weight(1f),
                            tag = "event_start_time"
                        )
                        PickerField(
                            label = "Окончание",
                            value = formatTime(state.endMinute),
                            onClick = { timeTarget = TimeTarget.END },
                            modifier = Modifier.weight(1f),
                            tag = "event_end_time"
                        )
                    }
                } else {
                    Text(
                        text = "Отметьте дни недели и укажите время начала и окончания для каждого дня",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.days.forEachIndexed { index, day ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = day.enabled,
                                onCheckedChange = { value -> vm.updateDay(index) { it.copy(enabled = value) } },
                                modifier = Modifier.testTag("day_checkbox_$index")
                            )
                            Text(
                                text = WEEKDAY_FULL[index],
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TimeChip(
                                text = formatTime(day.startMinute),
                                enabled = day.enabled,
                                onClick = { dayTimeTarget = index to false },
                                tag = "day_start_$index"
                            )
                            Text("–", modifier = Modifier.padding(horizontal = 4.dp))
                            TimeChip(
                                text = formatTime(day.endMinute),
                                enabled = day.enabled,
                                onClick = { dayTimeTarget = index to true },
                                tag = "day_end_$index"
                            )
                        }
                    }
                }

                SectionTitle("Сигналы")
                SignalSection(
                    title = "Собираться",
                    subtitle = "Уведомление и звук перед началом события",
                    enabled = state.gatherEnabled,
                    minutes = state.gatherMinutes,
                    text = state.gatherText,
                    soundUri = state.gatherSoundUri,
                    placeholder = "Например: «Пора собираться»",
                    onEnabledChange = { value -> vm.update { it.copy(gatherEnabled = value) } },
                    onMinutesChange = { value -> vm.update { it.copy(gatherMinutes = value) } },
                    onTextChange = { value -> vm.update { it.copy(gatherText = value) } },
                    onPickSound = { soundTarget = SoundTarget.GATHER }
                )
                SignalSection(
                    title = "Выходить",
                    subtitle = "Уведомление и звук перед тем, как пора выходить",
                    enabled = state.leaveEnabled,
                    minutes = state.leaveMinutes,
                    text = state.leaveText,
                    soundUri = state.leaveSoundUri,
                    placeholder = "Например: «Пора выходить»",
                    onEnabledChange = { value -> vm.update { it.copy(leaveEnabled = value) } },
                    onMinutesChange = { value -> vm.update { it.copy(leaveMinutes = value) } },
                    onTextChange = { value -> vm.update { it.copy(leaveText = value) } },
                    onPickSound = { soundTarget = SoundTarget.LEAVE }
                )

                SectionTitle("Цвет в календаре")
                ColorPicker(
                    selected = state.colorArgb,
                    onSelect = { color -> vm.update { it.copy(colorArgb = color) } }
                )

                if (eventId > 0 && state.recurring) {
                    OutlinedButton(
                        onClick = { onOpenOverrides(eventId) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Изменения события (${overrides.size})")
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            title = "Дата события",
            initialDate = LocalDate.ofEpochDay(state.dateEpochDay),
            onDismiss = { showDatePicker = false },
            onConfirm = { date ->
                vm.update { it.copy(dateEpochDay = date.toEpochDay()) }
                showDatePicker = false
            }
        )
    }

    timeTarget?.let { target ->
        AppTimePickerDialog(
            title = if (target == TimeTarget.START) "Время начала" else "Время окончания",
            initialMinute = if (target == TimeTarget.START) state.startMinute else state.endMinute,
            onDismiss = { timeTarget = null },
            onConfirm = { minute ->
                vm.update {
                    if (target == TimeTarget.START) {
                        it.copy(
                            startMinute = minute,
                            endMinute = (minute + EVENT_DURATION_MINUTES).coerceAtMost(MAX_MINUTE_OF_DAY)
                        )
                    } else {
                        it.copy(endMinute = minute)
                    }
                }
                timeTarget = null
            }
        )
    }

    dayTimeTarget?.let { (index, isEnd) ->
        val day = state.days.getOrNull(index)
        if (day == null) {
            dayTimeTarget = null
        } else {
            AppTimePickerDialog(
                title = "${WEEKDAY_FULL[index]} — ${if (isEnd) "окончание" else "начало"}",
                initialMinute = if (isEnd) day.endMinute else day.startMinute,
                onDismiss = { dayTimeTarget = null },
                onConfirm = { minute ->
                    vm.updateDay(index) {
                        if (isEnd) {
                            it.copy(endMinute = minute)
                        } else {
                            it.copy(
                                startMinute = minute,
                                endMinute = (minute + EVENT_DURATION_MINUTES).coerceAtMost(MAX_MINUTE_OF_DAY)
                            )
                        }
                    }
                    dayTimeTarget = null
                }
            )
        }
    }

    soundTarget?.let { target ->
        val currentUri = if (target == SoundTarget.GATHER) state.gatherSoundUri else state.leaveSoundUri
        SoundPickerDialog(
            title = if (target == SoundTarget.GATHER) "Звук «Собираться»" else "Звук «Выходить»",
            current = currentUri,
            onDismiss = { soundTarget = null },
            onSelect = { uri ->
                vm.update {
                    if (target == SoundTarget.GATHER) it.copy(gatherSoundUri = uri)
                    else it.copy(leaveSoundUri = uri)
                }
                soundTarget = null
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Удалить событие?") },
            text = { Text("Событие и все его изменения будут удалены без возможности восстановления.") },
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

@Composable
private fun TimeChip(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String? = null
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        modifier = Modifier
            .height(36.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
    ) {
        Text(text = text, fontSize = 13.sp)
    }
}

@Composable
private fun SignalSection(
    title: String,
    subtitle: String,
    enabled: Boolean,
    minutes: Int,
    text: String,
    soundUri: String?,
    placeholder: String,
    onEnabledChange: (Boolean) -> Unit,
    onMinutesChange: (Int) -> Unit,
    onTextChange: (String) -> Unit,
    onPickSound: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = enabled, onCheckedChange = onEnabledChange)
        }
        if (enabled) {
            DurationInput(
                hours = minutes / 60,
                minutes = minutes % 60,
                onChange = { h, m -> onMinutesChange((h * 60 + m).coerceIn(0, 23 * 60 + 59)) },
                label = "За сколько до события",
                modifier = Modifier.fillMaxWidth()
            )
            PickerField(
                label = "Звук сигнала",
                value = SoundPicker.titleFor(context, soundUri),
                onClick = onPickSound,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                label = { Text("Описание уведомления (необязательно)") },
                placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
