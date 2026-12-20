package ru.hameleonlab.reminders

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.hameleonlab.reminders.ui.alarm.ReminderAlarmActivity
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class ReminderAlarmScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ReminderAlarmActivity>()

    private fun shot(name: String) {
        composeRule.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    @Test
    fun dismissButtonFinishesActivity() {
        composeRule.onNodeWithText("Напоминание").assertIsDisplayed()
        composeRule.onNodeWithText("Понятно").assertIsDisplayed()
        shot("19_alarm_screen")
        composeRule.onNodeWithText("Понятно").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.activity.isFinishing)
    }

    @Test
    fun snoozeButtonFinishesActivity() {
        composeRule.onNodeWithText("Отложить на 5 мин").assertIsDisplayed()
        composeRule.onNodeWithText("Отложить на 5 мин").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.activity.isFinishing)
    }
}

