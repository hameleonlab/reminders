package ru.hameleonlab.reminders

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ru.hameleonlab.reminders.ui.AppRoot
import ru.hameleonlab.reminders.ui.theme.RemindersTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RemindersTheme {
                AppRoot((application as RemindersApp).container)
            }
        }
    }
}
