package ru.hameleonlab.reminders.ui.calendar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.hameleonlab.reminders.AppContainer
import ru.hameleonlab.reminders.domain.Occurrence
import ru.hameleonlab.reminders.domain.ScheduleCalculator
import ru.hameleonlab.reminders.domain.layoutOverlaps
import ru.hameleonlab.reminders.ui.CalendarData
import ru.hameleonlab.reminders.ui.CalendarViewModel
import ru.hameleonlab.reminders.ui.appViewModel
import ru.hameleonlab.reminders.ui.components.eventContentColor
import ru.hameleonlab.reminders.util.WEEKDAY_SHORT
import ru.hameleonlab.reminders.util.formatDayMonth
import ru.hameleonlab.reminders.util.formatDayMonthYear
import ru.hameleonlab.reminders.util.formatTime
import ru.hameleonlab.reminders.util.formatWeekRange
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class CalendarMode { DAY, WEEK }

private const val PAGE_COUNT = 20001
private const val CENTER_PAGE = 10000

private val HOUR_HEIGHT = 64.dp
private val DAY_HEIGHT = HOUR_HEIGHT * 24
private val DAY_GUTTER_WIDTH = 52.dp
private val WEEK_GUTTER_WIDTH = 40.dp
private val MIN_EVENT_HEIGHT = 22.dp

private fun pageToDate(page: Int, mode: CalendarMode, today: LocalDate): LocalDate = when (mode) {
    CalendarMode.DAY -> today.plusDays((page - CENTER_PAGE).toLong())
    CalendarMode.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .plusWeeks((page - CENTER_PAGE).toLong())
}

private fun dateToPage(date: LocalDate, mode: CalendarMode, today: LocalDate): Int = when (mode) {
    CalendarMode.DAY -> CENTER_PAGE + ChronoUnit.DAYS.between(today, date).toInt()
    CalendarMode.WEEK -> {
        val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val todayWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        CENTER_PAGE + (ChronoUnit.DAYS.between(todayWeekStart, weekStart) / 7).toInt()
    }
}

private fun currentMinuteOfDay(): Int {
    val now = LocalTime.now()
    return now.hour * 60 + now.minute
}

private fun defaultCreateStartMinute(today: LocalDate, date: LocalDate): Int {
    if (date != today) return 9 * 60
    val now = currentMinuteOfDay()
    val rounded = ((now + 29) / 30) * 30
    return rounded.coerceAtMost(23 * 60 + 30)
}

private fun minuteFromY(y: Float, hourHeightPx: Float): Int {
    val raw = (y / hourHeightPx * 60f).toInt()
    val snapped = (raw / 30) * 30
    return snapped.coerceIn(0, 23 * 60 + 30)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    container: AppContainer,
    onOpenDrawer: () -> Unit,
    onOccurrenceClick: (Occurrence) -> Unit,
    onCreateEvent: (LocalDate, Int) -> Unit
) {
    val vm: CalendarViewModel = appViewModel(container) { CalendarViewModel(it.eventRepository) }
    val data by vm.data.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    var mode by rememberSaveable { mutableStateOf(CalendarMode.DAY) }
    var selectedEpochDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    key(mode) {
        val pagerState = rememberPagerState(
            initialPage = dateToPage(selectedDate, mode, today),
            pageCount = { PAGE_COUNT }
        )
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.settledPage }.collect { page ->
                selectedEpochDay = pageToDate(page, mode, today).toEpochDay()
            }
        }
        val scrollState = rememberScrollState()
        LaunchedEffect(Unit) {
            val hour = (LocalTime.now().hour - 1).coerceAtLeast(0)
            scrollState.scrollTo(with(density) { (HOUR_HEIGHT * hour).roundToPx() })
        }

        val headerTitle = when (mode) {
            CalendarMode.DAY -> if (selectedDate == today) {
                "Сегодня, ${formatDayMonth(selectedDate)}"
            } else {
                formatDayMonthYear(selectedDate)
            }
            CalendarMode.WEEK -> formatWeekRange(pageToDate(pagerState.currentPage, mode, today))
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onOpenDrawer) {
                            Icon(Icons.Default.Menu, contentDescription = "Меню")
                        }
                    },
                    title = {
                        Text(headerTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    actions = {
                        TextButton(onClick = {
                            scope.launch { pagerState.animateScrollToPage(dateToPage(today, mode, today)) }
                        }) { Text("Сегодня") }
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick = {
                    onCreateEvent(selectedDate, defaultCreateStartMinute(today, selectedDate))
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Новое событие")
                }
            }
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Назад")
                    }
                    IconButton(onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Вперёд")
                    }
                    Spacer(Modifier.weight(1f))
                    SingleChoiceSegmentedButtonRow {
                        CalendarMode.entries.forEachIndexed { index, m ->
                            SegmentedButton(
                                selected = mode == m,
                                onClick = {
                                    if (mode != m) {
                                        val current = pageToDate(pagerState.currentPage, mode, today)
                                        val target = if (mode == CalendarMode.WEEK &&
                                            !today.isBefore(current) && !today.isAfter(current.plusDays(6))
                                        ) today else current
                                        selectedEpochDay = target.toEpochDay()
                                        mode = m
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = CalendarMode.entries.size
                                ),
                                label = { Text(if (m == CalendarMode.DAY) "День" else "Неделя") }
                            )
                        }
                    }
                }
                HorizontalDivider()
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1
                ) { page ->
                    val pageDate = pageToDate(page, mode, today)
                    when (mode) {
                        CalendarMode.DAY -> {
                            val occurrences = remember(data, pageDate) {
                                ScheduleCalculator.occurrencesOn(pageDate, data.events, data.overrides)
                            }
                            DayPage(
                                date = pageDate,
                                occurrences = occurrences,
                                scrollState = scrollState,
                                onOccurrenceClick = onOccurrenceClick,
                                onCreateEvent = onCreateEvent
                            )
                        }
                        CalendarMode.WEEK -> WeekPage(
                            weekStart = pageDate,
                            data = data,
                            scrollState = scrollState,
                            onOccurrenceClick = onOccurrenceClick,
                            onCreateEvent = onCreateEvent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayPage(
    date: LocalDate,
    occurrences: List<Occurrence>,
    scrollState: ScrollState,
    onOccurrenceClick: (Occurrence) -> Unit,
    onCreateEvent: (LocalDate, Int) -> Unit
) {
    val nowMinute = rememberCurrentMinute()
    val isToday = date == LocalDate.now()
    Row(
        Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
    ) {
        TimeGutter(DAY_GUTTER_WIDTH)
        Box(
            Modifier
                .weight(1f)
                .height(DAY_HEIGHT)
                .pointerInput(date) {
                    detectTapGestures { offset ->
                        onCreateEvent(date, minuteFromY(offset.y, HOUR_HEIGHT.toPx()))
                    }
                }
        ) {
            HourLines()
            if (isToday) NowIndicator(nowMinute)
            DayEventsLayer(
                occurrences = occurrences,
                onOccurrenceClick = onOccurrenceClick,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun WeekPage(
    weekStart: LocalDate,
    data: CalendarData,
    scrollState: ScrollState,
    onOccurrenceClick: (Occurrence) -> Unit,
    onCreateEvent: (LocalDate, Int) -> Unit
) {
    val today = LocalDate.now()
    val nowMinute = rememberCurrentMinute()
    val dates = remember(weekStart) { (0..6).map { weekStart.plusDays(it.toLong()) } }
    val occurrencesByDate = remember(data, weekStart) {
        dates.associateWith { ScheduleCalculator.occurrencesOn(it, data.events, data.overrides) }
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Spacer(Modifier.width(WEEK_GUTTER_WIDTH))
            dates.forEachIndexed { index, date ->
                val isToday = date == today
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = WEEKDAY_SHORT[index],
                        fontSize = 11.sp,
                        color = if (isToday) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = date.dayOfMonth.toString(),
                            fontSize = 13.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        HorizontalDivider()
        Row(
            Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
        ) {
            TimeGutter(WEEK_GUTTER_WIDTH)
            Row(
                Modifier
                    .weight(1f)
                    .height(DAY_HEIGHT)
            ) {
                dates.forEach { date ->
                    DayColumn(
                        date = date,
                        occurrences = occurrencesByDate[date].orEmpty(),
                        showNow = date == today,
                        nowMinute = nowMinute,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onOccurrenceClick = onOccurrenceClick,
                        onCreateEvent = onCreateEvent
                    )
                }
            }
        }
    }
}

@Composable
private fun DayColumn(
    date: LocalDate,
    occurrences: List<Occurrence>,
    showNow: Boolean,
    nowMinute: Int,
    modifier: Modifier = Modifier,
    onOccurrenceClick: (Occurrence) -> Unit,
    onCreateEvent: (LocalDate, Int) -> Unit
) {
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = modifier
            .pointerInput(date) {
                detectTapGestures { offset ->
                    onCreateEvent(date, minuteFromY(offset.y, HOUR_HEIGHT.toPx()))
                }
            }
            .drawBehind {
                drawLine(
                    color = lineColor,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
    ) {
        HourLines()
        if (showNow) NowIndicator(nowMinute)
        DayEventsLayer(
            occurrences = occurrences,
            onOccurrenceClick = onOccurrenceClick,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun TimeGutter(gutterWidth: Dp) {
    Column(
        Modifier
            .width(gutterWidth)
            .height(DAY_HEIGHT)
    ) {
        for (hour in 0 until 24) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HOUR_HEIGHT),
                contentAlignment = Alignment.TopEnd
            ) {
                Text(
                    text = formatTime(hour * 60),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .offset(y = (-6).dp)
                )
            }
        }
    }
}

@Composable
private fun HourLines() {
    val color = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxSize()) {
        val hourPx = HOUR_HEIGHT.toPx()
        val stroke = 1.dp.toPx()
        for (hour in 0..24) {
            val y = hour * hourPx
            drawLine(
                color = color,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = stroke
            )
        }
    }
}

@Composable
private fun NowIndicator(minuteOfDay: Int, modifier: Modifier = Modifier) {
    val color = Color(0xFFE53935)
    Row(
        modifier = modifier
            .offset(y = HOUR_HEIGHT * (minuteOfDay / 60f))
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Box(
            Modifier
                .weight(1f)
                .height(1.5.dp)
                .background(color)
        )
    }
}

@Composable
private fun DayEventsLayer(
    occurrences: List<Occurrence>,
    onOccurrenceClick: (Occurrence) -> Unit,
    modifier: Modifier = Modifier
) {
    val layouts = remember(occurrences) {
        layoutOverlaps(occurrences, { it.startMinute }, { it.endMinute })
    }
    BoxWithConstraints(modifier) {
        val widthDp = maxWidth
        layouts.forEach { layout ->
            val columnWidth = widthDp / layout.columns
            val top = HOUR_HEIGHT * (layout.startMinute / 60f)
            val height = maxOf(
                HOUR_HEIGHT * ((layout.endMinute - layout.startMinute) / 60f),
                MIN_EVENT_HEIGHT
            )
            EventBlock(
                occurrence = layout.item,
                modifier = Modifier
                    .offset(x = columnWidth * layout.column + 1.dp, y = top)
                    .width(columnWidth - 2.dp)
                    .height(height)
                    .padding(vertical = 1.dp),
                onClick = { onOccurrenceClick(layout.item) }
            )
        }
    }
}

@Composable
private fun EventBlock(
    occurrence: Occurrence,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = Color(occurrence.event.colorArgb)
    val fg = eventContentColor(occurrence.event.colorArgb)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Text(
            text = occurrence.event.title.ifBlank { "Событие" },
            color = fg,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${formatTime(occurrence.startMinute)}–${formatTime(occurrence.endMinute)}",
            color = fg.copy(alpha = 0.85f),
            fontSize = 10.sp,
            lineHeight = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun rememberCurrentMinute(): Int {
    var minute by remember { mutableIntStateOf(currentMinuteOfDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            minute = currentMinuteOfDay()
            delay(15_000)
        }
    }
    return minute
}
