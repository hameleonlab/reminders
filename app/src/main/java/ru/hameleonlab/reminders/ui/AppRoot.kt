package ru.hameleonlab.reminders.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import ru.hameleonlab.reminders.AppContainer
import ru.hameleonlab.reminders.notifications.NotificationHelper
import ru.hameleonlab.reminders.ui.calendar.CalendarScreen
import ru.hameleonlab.reminders.ui.events.EventFormScreen
import ru.hameleonlab.reminders.ui.events.EventListScreen
import ru.hameleonlab.reminders.ui.overrides.OverrideFormScreen
import ru.hameleonlab.reminders.ui.overrides.OverrideListScreen
import ru.hameleonlab.reminders.ui.settings.SettingsScreen

const val ROUTE_CALENDAR = "calendar"
const val ROUTE_EVENTS = "events"
const val ROUTE_EVENT_FORM = "event_form?eventId={eventId}&date={date}&start={start}"
const val ROUTE_OVERRIDES = "overrides/{eventId}"
const val ROUTE_OVERRIDE_FORM = "override_form/{eventId}?overrideId={overrideId}&date={date}"
const val ROUTE_SETTINGS = "settings"

private fun eventFormRoute(eventId: Long = -1L, dateEpochDay: Long = -1L, startMinute: Int = 9 * 60): String =
    "event_form?eventId=$eventId&date=$dateEpochDay&start=$startMinute"

private fun overrideFormRoute(eventId: Long, overrideId: Long = -1L, dateEpochDay: Long = -1L): String =
    "override_form/$eventId?overrideId=$overrideId&date=$dateEpochDay"

@Composable
fun AppRoot(container: AppContainer) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (!NotificationHelper.hasNotificationPermission(context)) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun navigateFromDrawer(route: String) {
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            popUpTo(ROUTE_CALENDAR) { inclusive = false }
            launchSingleTop = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(24.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Напоминалки", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Календарь и сигналы",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    label = { Text("Календарь") },
                    selected = currentRoute == ROUTE_CALENDAR,
                    onClick = { navigateFromDrawer(ROUTE_CALENDAR) },
                    icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Источники событий") },
                    selected = currentRoute == ROUTE_EVENTS || currentRoute == ROUTE_EVENT_FORM,
                    onClick = { navigateFromDrawer(ROUTE_EVENTS) },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Общие настройки") },
                    selected = currentRoute == ROUTE_SETTINGS,
                    onClick = { navigateFromDrawer(ROUTE_SETTINGS) },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        NavHost(
            navController = navController,
            startDestination = ROUTE_CALENDAR
        ) {
            composable(ROUTE_CALENDAR) {
                CalendarScreen(
                    container = container,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onOccurrenceClick = { occurrence ->
                        if (occurrence.event.recurring) {
                            navController.navigate(
                                overrideFormRoute(
                                    eventId = occurrence.event.id,
                                    dateEpochDay = occurrence.date.toEpochDay()
                                )
                            )
                        } else {
                            navController.navigate(eventFormRoute(eventId = occurrence.event.id))
                        }
                    },
                    onCreateEvent = { date, startMinute ->
                        navController.navigate(
                            eventFormRoute(dateEpochDay = date.toEpochDay(), startMinute = startMinute)
                        )
                    }
                )
            }
            composable(ROUTE_EVENTS) {
                EventListScreen(
                    container = container,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onAddEvent = { navController.navigate(eventFormRoute()) },
                    onEditEvent = { id -> navController.navigate(eventFormRoute(eventId = id)) }
                )
            }
            composable(
                route = ROUTE_EVENT_FORM,
                arguments = listOf(
                    navArgument("eventId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("date") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("start") { type = NavType.IntType; defaultValue = 9 * 60 }
                )
            ) { entry ->
                val args = entry.arguments
                val eventId = args?.getLong("eventId", -1L) ?: -1L
                val date = args?.getLong("date", -1L) ?: -1L
                val start = args?.getInt("start", 9 * 60) ?: 9 * 60
                EventFormScreen(
                    container = container,
                    eventId = eventId,
                    prefillDate = date,
                    prefillStart = start,
                    onBack = { navController.popBackStack() },
                    onOpenOverrides = { id -> navController.navigate("overrides/$id") }
                )
            }
            composable(
                route = ROUTE_OVERRIDES,
                arguments = listOf(navArgument("eventId") { type = NavType.LongType })
            ) { entry ->
                val eventId = entry.arguments?.getLong("eventId", -1L) ?: -1L
                OverrideListScreen(
                    container = container,
                    eventId = eventId,
                    onBack = { navController.popBackStack() },
                    onAdd = { date ->
                        navController.navigate(
                            overrideFormRoute(eventId = eventId, dateEpochDay = date.toEpochDay())
                        )
                    },
                    onEdit = { overrideId, date ->
                        navController.navigate(
                            overrideFormRoute(
                                eventId = eventId,
                                overrideId = overrideId,
                                dateEpochDay = date.toEpochDay()
                            )
                        )
                    }
                )
            }
            composable(
                route = ROUTE_OVERRIDE_FORM,
                arguments = listOf(
                    navArgument("eventId") { type = NavType.LongType },
                    navArgument("overrideId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("date") { type = NavType.LongType; defaultValue = -1L }
                )
            ) { entry ->
                val args = entry.arguments
                val eventId = args?.getLong("eventId", -1L) ?: -1L
                val overrideId = args?.getLong("overrideId", -1L) ?: -1L
                val date = args?.getLong("date", -1L) ?: -1L
                OverrideFormScreen(
                    container = container,
                    eventId = eventId,
                    overrideId = overrideId,
                    dateEpochDay = date,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    container = container,
                    onOpenDrawer = { scope.launch { drawerState.open() } }
                )
            }
        }
    }
}
