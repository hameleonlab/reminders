package ru.hameleonlab.reminders

import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.hameleonlab.reminders.data.EventDayEntity
import ru.hameleonlab.reminders.data.EventEntity
import ru.hameleonlab.reminders.notifications.NotificationHelper
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class AppFlowTest {

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val app: RemindersApp
        get() = composeRule.activity.application as RemindersApp

    @Before
    fun resetData() {
        runBlocking {
            app.container.database.clearAllTables()
            app.container.scheduler.rescheduleAll()
        }
        composeRule.waitForIdle()
    }

    private fun shot(name: String) {
        composeRule.waitForIdle()
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val dir = File(
            InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null),
            "shots"
        )
        dir.mkdirs()
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(5000) {
            try {
                composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
            } catch (_: IllegalStateException) {
                false
            }
        }
    }

    private fun clickVisibleText(text: String) {
        val interactions = composeRule.onAllNodesWithText(text)
        val nodes = interactions.fetchSemanticsNodes()
        val rootWidth = composeRule.onRoot().fetchSemanticsNode().size.width
        val index = nodes.indexOfFirst { node ->
            val left = node.boundsInRoot.left
            val right = node.boundsInRoot.right
            left >= 0f && right <= rootWidth.toFloat() && right > left
        }
        require(index >= 0) { "No visible node with text '$text'" }
        interactions[index].performClick()
    }

    @Test
    fun createRecurringEventOverrideAndBrowseScreens() {
        shot("01_calendar_empty")

        composeRule.onNodeWithContentDescription("Новое событие").performClick()
        waitForTag("event_title")
        shot("02_event_form_new")

        composeRule.onNodeWithTag("event_title").performTextInput("Тренировка")
        closeSoftKeyboard()
        composeRule.onNodeWithText("Повторяющееся").performClick()
        composeRule.waitForIdle()
        val todayIndex = LocalDate.now().dayOfWeek.value - 1
        for (i in 0 until 7) {
            if (i != todayIndex) {
                composeRule.onNodeWithTag("day_checkbox_$i").performClick()
            }
        }
        composeRule.waitForIdle()
        shot("03_event_form_recurring")

        composeRule.onNodeWithTag("event_save").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("event_title").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("Тренировка").fetchSemanticsNodes().isNotEmpty()
        }
        shot("04_calendar_day_with_event")

        val events = runBlocking { app.container.database.eventDao().getAllWithDays() }
        assertEquals(1, events.size)
        assertTrue(events[0].event.recurring)
        assertEquals(7, events[0].days.count { it.enabled })

        val codes = app.getSharedPreferences("alarm_scheduler", Context.MODE_PRIVATE)
            .getStringSet("scheduled_codes", emptySet()).orEmpty()
        assertTrue("alarms must be scheduled", codes.isNotEmpty())

        composeRule.onNodeWithText("Неделя").performClick()
        composeRule.waitForIdle()
        shot("05_calendar_week_with_event")

        composeRule.onNodeWithText("День").performClick()
        composeRule.waitForIdle()

        clickVisibleText("Тренировка")
        waitForTag("cancel_switch")
        shot("06_override_form")

        composeRule.onNodeWithTag("cancel_switch").performClick()
        composeRule.waitForIdle()
        shot("07_override_form_cancel")

        composeRule.onNodeWithTag("override_save").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("cancel_switch").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()

        val today = LocalDate.now().toEpochDay()
        val override = runBlocking {
            app.container.eventRepository.findOverride(events[0].event.id, today)
        }
        assertTrue(override != null && override.cancelSignal)

        composeRule.onNodeWithContentDescription("Меню").performClick()
        composeRule.waitForIdle()
        shot("08_drawer")

        composeRule.onNodeWithText("Источники событий").performClick()
        composeRule.waitForIdle()
        shot("09_event_list")

        clickVisibleText("Тренировка")
        waitForTag("event_title")
        composeRule.onNodeWithText("Изменения события (1)").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Сигналы отменены").assertExists()
        shot("10_overrides_list")

        composeRule.onNodeWithText("Сигналы отменены").performClick()
        waitForTag("cancel_switch")
        shot("11_override_form_existing")

        composeRule.onNodeWithContentDescription("Назад").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Назад").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Назад").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Меню").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Общие настройки").performClick()
        composeRule.waitForIdle()
        shot("12_settings")
    }

    @Test
    fun eventFormAdjustsEndTimeWhenStartChanges() {
        composeRule.onNodeWithContentDescription("Новое событие").performClick()
        waitForTag("event_title")
        composeRule.onNodeWithTag("event_title").performTextInput("Встреча")
        closeSoftKeyboard()

        composeRule.onNodeWithTag("event_start_time").performClick()
        composeRule.waitForIdle()
        val fields = composeRule.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))
        fields[0].performTextReplacement("10")
        fields[1].performTextReplacement("15")
        composeRule.onNodeWithText("Готово").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("10:45").assertExists()
        shot("20_event_form_auto_end")

        composeRule.onNodeWithTag("event_save").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("event_title").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()

        val events = runBlocking { app.container.database.eventDao().getAllWithDays() }
        assertEquals(1, events.size)
        assertEquals(10 * 60 + 15, events[0].event.startMinute)
        assertEquals(10 * 60 + 45, events[0].event.endMinute)
    }

    @Test
    fun recurringDayEndTimeFollowsStartTime() {
        composeRule.onNodeWithContentDescription("Новое событие").performClick()
        waitForTag("event_title")
        composeRule.onNodeWithTag("event_title").performTextInput("Звонок")
        closeSoftKeyboard()
        composeRule.onNodeWithText("Повторяющееся").performClick()
        composeRule.waitForIdle()

        val todayIndex = LocalDate.now().dayOfWeek.value - 1
        composeRule.onNodeWithTag("day_start_$todayIndex").performScrollTo().performClick()
        composeRule.waitForIdle()
        val fields = composeRule.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))
        fields[0].performTextReplacement("11")
        fields[1].performTextReplacement("05")
        composeRule.onNodeWithText("Готово").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("day_end_$todayIndex").assertExists()
        composeRule.onNodeWithText("11:35").assertExists()

        composeRule.onNodeWithTag("event_save").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("event_title").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()

        val events = runBlocking { app.container.database.eventDao().getAllWithDays() }
        val day = events.single().day(LocalDate.now().dayOfWeek.value)
        assertTrue(
            day != null && day.enabled &&
                day.startMinute == 11 * 60 + 5 && day.endMinute == 11 * 60 + 35
        )
    }

    @Test
    fun notificationChannelsAreCreated() {
        val nm = app.getSystemService(NotificationManager::class.java)
        NotificationHelper.ensureDefaultChannel(app)
        val defaultChannel = nm.getNotificationChannel(NotificationHelper.CHANNEL_DEFAULT)
        assertTrue(defaultChannel != null)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, defaultChannel!!.importance)

        val sound = ru.hameleonlab.reminders.notifications.SoundPicker.listSounds(app).firstOrNull()
        if (sound != null) {
            val channelId = NotificationHelper.ensureChannelForSound(app, sound.uri)
            assertTrue(channelId != NotificationHelper.CHANNEL_DEFAULT)
            assertTrue(nm.getNotificationChannel(channelId) != null)
        }
    }

    @Test
    fun overrideFormShiftsStartTime() {
        val today = LocalDate.now()
        val startMinute = LocalTime.now().hour * 60
        val event = EventEntity(
            title = "Зарядка",
            active = true,
            recurring = true,
            gatherEnabled = false,
            leaveEnabled = false
        )
        val days = (1..7).map { dow ->
            EventDayEntity(
                eventId = 0,
                dayOfWeek = dow,
                enabled = dow == today.dayOfWeek.value,
                startMinute = startMinute,
                endMinute = startMinute + 60
            )
        }
        val id = runBlocking { app.container.eventRepository.saveEvent(event, days) }
        composeRule.waitForIdle()

        clickVisibleText("Зарядка")
        waitForTag("override_new_time")
        shot("16_override_form_time")

        composeRule.onNodeWithTag("override_new_time").performClick()
        composeRule.waitForIdle()
        val fields = composeRule.onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))
        fields[0].performTextReplacement("10")
        fields[1].performTextReplacement("30")
        composeRule.onNodeWithText("Готово").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("10:30").assertExists()
        shot("17_override_form_time_set")

        composeRule.onNodeWithTag("override_save").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("override_new_time").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()

        val override = runBlocking { app.container.eventRepository.findOverride(id, today.toEpochDay()) }
        assertTrue(override != null && override.newStartMinute == 10 * 60 + 30)
    }

    @Test
    fun launcherIconRenders() {
        composeRule.waitForIdle()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val drawable = context.getDrawable(R.mipmap.ic_launcher)
        assertTrue(drawable != null)
        val size = 432
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val clip = android.graphics.Path()
        clip.addCircle(size / 2f, size / 2f, size / 2f, android.graphics.Path.Direction.CW)
        canvas.clipPath(clip)
        drawable!!.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        val dir = File(
            InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null),
            "shots"
        )
        dir.mkdirs()
        FileOutputStream(File(dir, "15_launcher_icon.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    @Test
    fun testNotificationIsPosted() {
        org.junit.Assume.assumeTrue(
            "notification permission is not granted on this device",
            NotificationHelper.hasNotificationPermission(app)
        )
        NotificationHelper.showTestNotification(app, null)
        composeRule.waitForIdle()
        val nm = app.getSystemService(NotificationManager::class.java)
        val ids = nm.activeNotifications.map { it.id }
        assertTrue("test notification must be active: $ids", ids.contains(999999))
        shot("13_test_notification")
        nm.cancel(999999)
    }
}
