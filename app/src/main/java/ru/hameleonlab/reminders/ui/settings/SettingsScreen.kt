package ru.hameleonlab.reminders.ui.settings

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.hameleonlab.reminders.AppContainer
import ru.hameleonlab.reminders.notifications.NotificationHelper
import ru.hameleonlab.reminders.notifications.SoundPicker
import ru.hameleonlab.reminders.ui.SettingsViewModel
import ru.hameleonlab.reminders.ui.appViewModel
import ru.hameleonlab.reminders.ui.components.ColorPicker
import ru.hameleonlab.reminders.ui.components.DurationInput
import ru.hameleonlab.reminders.ui.components.PickerField
import ru.hameleonlab.reminders.ui.components.SectionTitle
import ru.hameleonlab.reminders.ui.components.SoundPickerDialog

private enum class SettingsSoundTarget { GATHER, LEAVE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenDrawer: () -> Unit
) {
    val vm: SettingsViewModel = appViewModel(container) { SettingsViewModel(it.settingsRepository) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var soundTarget by remember { mutableStateOf<SettingsSoundTarget?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationsOk = remember(resumeTick) { NotificationHelper.hasNotificationPermission(context) }
    val exactAlarmOk = remember(resumeTick) {
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
    }
    val fullScreenOk = remember(resumeTick) { NotificationHelper.canUseFullScreenIntent(context) }
    val batteryOk = remember(resumeTick) {
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(context.packageName)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Default.Menu, contentDescription = "Меню")
                    }
                },
                title = { Text("Общие настройки") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Значения по умолчанию подставляются при создании новых событий.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionTitle("Сигналы по умолчанию")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Собираться", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.defaultGatherEnabled,
                    onCheckedChange = { value ->
                        vm.update { it.copy(defaultGatherEnabled = value) }
                    }
                )
            }
            if (settings.defaultGatherEnabled) {
                DurationInput(
                    hours = settings.defaultGatherMinutes / 60,
                    minutes = settings.defaultGatherMinutes % 60,
                    onChange = { h, m ->
                        vm.update { it.copy(defaultGatherMinutes = (h * 60 + m).coerceIn(0, 23 * 60 + 59)) }
                    },
                    label = "За сколько до начала",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Выходить", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.defaultLeaveEnabled,
                    onCheckedChange = { value ->
                        vm.update { it.copy(defaultLeaveEnabled = value) }
                    }
                )
            }
            if (settings.defaultLeaveEnabled) {
                DurationInput(
                    hours = settings.defaultLeaveMinutes / 60,
                    minutes = settings.defaultLeaveMinutes % 60,
                    onChange = { h, m ->
                        vm.update { it.copy(defaultLeaveMinutes = (h * 60 + m).coerceIn(0, 23 * 60 + 59)) }
                    },
                    label = "За сколько до начала",
                    modifier = Modifier.fillMaxWidth()
                )
            }
            PickerField(
                label = "Звук «Собираться»",
                value = SoundPicker.titleFor(context, settings.defaultGatherSoundUri),
                onClick = { soundTarget = SettingsSoundTarget.GATHER },
                modifier = Modifier.fillMaxWidth()
            )
            PickerField(
                label = "Звук «Выходить»",
                value = SoundPicker.titleFor(context, settings.defaultLeaveSoundUri),
                onClick = { soundTarget = SettingsSoundTarget.LEAVE },
                modifier = Modifier.fillMaxWidth()
            )

            SectionTitle("Цвет по умолчанию")
            ColorPicker(
                selected = settings.defaultColorArgb,
                onSelect = { color -> vm.update { it.copy(defaultColorArgb = color) } }
            )

            SectionTitle("Уведомления и разрешения")
            StatusRow(
                ok = notificationsOk,
                text = if (notificationsOk) "Уведомления разрешены"
                else "Уведомления запрещены"
            )
            if (!notificationsOk) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }) { Text("Разрешить") }
                    OutlinedButton(onClick = {
                        openNotificationSettings(context)
                    }) { Text("Настройки") }
                }
            }
            StatusRow(
                ok = exactAlarmOk,
                text = if (exactAlarmOk) "Точные напоминания разрешены"
                else "Нет разрешения на точные напоминания"
            )
            if (!exactAlarmOk) {
                OutlinedButton(onClick = { openExactAlarmSettings(context) }) {
                    Text("Разрешить точные напоминания")
                }
            }
            StatusRow(
                ok = fullScreenOk,
                text = if (fullScreenOk) "Напоминания показываются на заблокированном экране"
                else "На заблокированном экране напоминания не показываются"
            )
            if (!fullScreenOk) {
                OutlinedButton(onClick = { openFullScreenIntentSettings(context) }) {
                    Text("Разрешить показ на заблокированном экране")
                }
            }
            StatusRow(
                ok = batteryOk,
                text = if (batteryOk) "Оптимизация батареи отключена"
                else "Приложение может засыпать в фоне (оптимизация батареи включена)"
            )
            if (!batteryOk) {
                OutlinedButton(onClick = {
                    try {
                        context.startActivity(
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {
                    }
                }) { Text("Настроить оптимизацию батареи") }
            }
            OutlinedButton(
                onClick = {
                    if (NotificationHelper.hasNotificationPermission(context)) {
                        NotificationHelper.showTestNotification(context, settings.defaultGatherSoundUri)
                    } else {
                        Toast.makeText(context, "Сначала разрешите уведомления", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Проверить уведомление") }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Как работают напоминания: сигналы планируются системными будильниками на 7 дней вперёд. " +
                    "Расписание пересчитывается при изменении событий, при открытии приложения, после перезагрузки " +
                    "устройства и каждые 6 часов. Поэтому уведомления приходят, даже если приложение закрыто.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    soundTarget?.let { target ->
        SoundPickerDialog(
            title = if (target == SettingsSoundTarget.GATHER) "Звук «Собираться»" else "Звук «Выходить»",
            current = if (target == SettingsSoundTarget.GATHER) settings.defaultGatherSoundUri
            else settings.defaultLeaveSoundUri,
            onDismiss = { soundTarget = null },
            onSelect = { uri ->
                vm.update {
                    if (target == SettingsSoundTarget.GATHER) it.copy(defaultGatherSoundUri = uri)
                    else it.copy(defaultLeaveSoundUri = uri)
                }
                soundTarget = null
            }
        )
    }
}

@Composable
private fun StatusRow(ok: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (ok) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun openNotificationSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}

private fun openExactAlarmSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                .setData(Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}

private fun openFullScreenIntentSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                .setData(Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}
