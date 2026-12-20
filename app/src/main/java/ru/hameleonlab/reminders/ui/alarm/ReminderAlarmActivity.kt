package ru.hameleonlab.reminders.ui.alarm

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.hameleonlab.reminders.domain.SignalKind
import ru.hameleonlab.reminders.notifications.NotificationHelper
import ru.hameleonlab.reminders.notifications.ReminderReceiver
import ru.hameleonlab.reminders.ui.components.eventContentColor
import ru.hameleonlab.reminders.ui.theme.RemindersTheme
import java.time.LocalTime
import java.util.Locale

data class AlarmDisplay(
    val notificationId: Int = -1,
    val eventId: Long = 0L,
    val title: String = "Напоминание",
    val text: String = "",
    val kindIndex: Int = SignalKind.GATHER.index,
    val soundUri: String? = null,
    val colorArgb: Long = 0xFF4285F4
) {
    val kind: SignalKind
        get() = SignalKind.entries.getOrElse(kindIndex) { SignalKind.GATHER }
}

class ReminderAlarmActivity : ComponentActivity() {
    private var display by mutableStateOf(AlarmDisplay())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        display = readDisplay(intent)
        setContent {
            RemindersTheme(dynamicColor = false) {
                val current = display
                ReminderAlarmScreen(
                    display = current,
                    onDismiss = {
                        NotificationHelper.cancel(this, current.notificationId)
                        finish()
                    },
                    onSnooze = {
                        sendBroadcast(snoozeBroadcast(this, current))
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        display = readDisplay(intent)
    }

    private fun readDisplay(intent: Intent?): AlarmDisplay {
        val i = intent ?: return AlarmDisplay()
        if (!i.hasExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID) && !i.hasExtra(ReminderReceiver.EXTRA_TITLE)) {
            return AlarmDisplay()
        }
        return AlarmDisplay(
            notificationId = i.getIntExtra(ReminderReceiver.EXTRA_NOTIFICATION_ID, -1),
            eventId = i.getLongExtra(ReminderReceiver.EXTRA_EVENT_ID, 0L),
            title = i.getStringExtra(ReminderReceiver.EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: "Напоминание",
            text = i.getStringExtra(ReminderReceiver.EXTRA_TEXT).orEmpty(),
            kindIndex = i.getIntExtra(ReminderReceiver.EXTRA_KIND, SignalKind.GATHER.index),
            soundUri = i.getStringExtra(ReminderReceiver.EXTRA_SOUND_URI),
            colorArgb = i.getLongExtra(ReminderReceiver.EXTRA_COLOR, 0xFF4285F4)
        )
    }

    private fun snoozeBroadcast(context: Context, d: AlarmDisplay): Intent =
        NotificationHelper.buildSnoozeIntent(
            context = context,
            notificationId = d.notificationId,
            eventId = d.eventId,
            title = d.title,
            text = d.text,
            kind = d.kind,
            soundUri = d.soundUri,
            colorArgb = d.colorArgb
        )
}

@Composable
private fun ReminderAlarmScreen(
    display: AlarmDisplay,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit
) {
    val now = remember { LocalTime.now() }
    val accent = Color(display.colorArgb)
    val accentContent = eventContentColor(display.colorArgb)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14151C))
            .systemBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(40.dp))
        Text(
            text = String.format(Locale.US, "%02d:%02d", now.hour, now.minute),
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(Modifier.height(28.dp))
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = null,
                tint = accentContent,
                modifier = Modifier.size(42.dp)
            )
        }
        Spacer(Modifier.height(28.dp))
        Text(
            text = display.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        if (display.text.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = display.text,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.82f),
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = accentContent
            )
        ) {
            Text("Понятно", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSnooze,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
            Text(
                text = "Отложить на ${NotificationHelper.SNOOZE_MINUTES} мин",
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
