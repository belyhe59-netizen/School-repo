package org.bxkr.octodiary.screens.navsections.daybook

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.MutableLiveData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import org.bxkr.octodiary.BuildConfig
import org.bxkr.octodiary.CustomizationPrefs
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LessonsViewMode
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.R
import org.bxkr.octodiary.domain.IcsExporter
import org.bxkr.octodiary.areBreaksShown
import org.bxkr.octodiary.components.ErrorMessage
import org.bxkr.octodiary.components.settings.CommonPrefs
import org.bxkr.octodiary.demoScheduleDate
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.get
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.models.events.Event
import org.bxkr.octodiary.models.localevents.LocalEventsStore
import org.bxkr.octodiary.models.periods.PeriodScheduleItem
import org.bxkr.octodiary.parseLongDate
import org.bxkr.octodiary.parseLongDateOrNull
import org.bxkr.octodiary.screens.navsections.profile.isHolidayEvent
import org.bxkr.octodiary.screens.navsections.profile.parsedDate
import org.bxkr.octodiary.ui.cosmic.InlineLoadingIndicator
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit

val updatedScheduleLive = MutableLiveData(true)
val daySelectedLive = MutableLiveData<Date>()

private const val TOTAL_PAGER_DAYS = 365
private const val CENTER_PAGER_DAY = 182

/**
 * Computes the 7 consecutive [Date]s of the week containing [anchorDate], avoiding
 * Calendar.DAY_OF_WEEK wrap-around bugs across locale boundaries.
 */
fun computeWeekDays(anchorDate: Date, weekStartsAlwaysMonday: Boolean): List<Date> {
    val cal = Calendar.getInstance().apply {
        time = anchorDate
        if (weekStartsAlwaysMonday) firstDayOfWeek = Calendar.MONDAY
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val currentDow = cal.get(Calendar.DAY_OF_WEEK)
    val firstDow = if (weekStartsAlwaysMonday) Calendar.MONDAY else cal.firstDayOfWeek
    val diff = (currentDow - firstDow + 7) % 7
    cal.add(Calendar.DAY_OF_YEAR, -diff)
    return (0..6).map { offset ->
        (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, offset)
        }.time
    }
}

fun offsetDateByDays(base: Date, days: Int): Date {
    return Calendar.getInstance().apply {
        time = base
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, days)
    }.time
}

enum class DayKind {
    SCHOOL_DAY,
    WEEKEND,
    HOLIDAY,
}

data class DayStatus(
    val kind: DayKind,
    val title: String? = null,
)

fun classifyDay(date: Date, periodsSchedules: List<PeriodScheduleItem>): DayStatus {
    val dayKey = date.formatToDay()
    val holidayItem = periodsSchedules.firstOrNull { item ->
        item.isHolidayEvent() && item.parsedDate()?.formatToDay() == dayKey
    }
    if (holidayItem != null) {
        return DayStatus(DayKind.HOLIDAY, holidayItem.title?.takeIf { it.isNotBlank() } ?: "Каникулы")
    }
    val cal = Calendar.getInstance().apply { time = date }
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) {
        return DayStatus(DayKind.WEEKEND, "Выходной день")
    }
    return DayStatus(DayKind.SCHOOL_DAY, null)
}

private fun normalizeNoon(date: Date): Long {
    return Calendar.getInstance().apply {
        time = date
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

fun shareScheduleAsIcs(context: Context, events: List<Event>) {
    if (BuildConfig.IS_WATCH_BUILD) return
    if (events.isEmpty()) {
        Toast.makeText(context, "Нет уроков для экспорта", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val file = IcsExporter.writeScheduleIcsFile(context, events)
            ?: error("Не удалось создать файл .ics")
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/calendar"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "MySchool Clean — расписание")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(
            shareIntent,
            context.getString(R.string.export_ics_label)
        ).apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }.onFailure { err ->
        Toast.makeText(
            context,
            err.localizedMessage ?: "Ошибка экспорта .ics",
            Toast.LENGTH_SHORT
        ).show()
    }
}

@Composable
fun ScheduleScreen() {
    val updateTick by updatedScheduleLive.observeAsState(true)
    val context = LocalContext.current
    val isDemo = context.isDemo
    val todayDate = remember(isDemo) { if (!isDemo) Date() else demoScheduleDate }
    val showOnlyPlan = context.mainPrefs.get(CommonPrefs.showOnlyPlan.prefKey) ?: false
    val weekStartsAlwaysMonday =
        context.mainPrefs.get(CommonPrefs.weekStartsAlwaysMonday.prefKey) ?: false
    val selectedDate by daySelectedLive.observeAsState(todayDate)

    key(updateTick) {
        val personalEvents = remember(updateTick) {
            LocalEventsStore.load(context).map { it.toScheduleEvent() }
        }
        val initialEvents = remember(DataService.eventCalendar, personalEvents, showOnlyPlan) {
            val combined = (DataService.eventCalendar + personalEvents).sortedBy {
                it.startAt.parseLongDateOrNull()?.time ?: 0L
            }
            if (showOnlyPlan) combined.filter { it.source == "PLAN" || it.authorId == "local" }
            else combined
        }
        val watchMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = if (watchMetrics.isWatch) watchMetrics.roundTopPadding + 2.dp else 0.dp)
        ) {
            CalendarBar(
                selectedDate = selectedDate,
                todayDate = todayDate,
                weekStartsAlwaysMonday = weekStartsAlwaysMonday,
                onDateSelected = { newDate ->
                    daySelectedLive.value = newDate
                },
                onPrevWeek = {
                    daySelectedLive.value = offsetDateByDays(selectedDate, -7)
                },
                onNextWeek = {
                    daySelectedLive.value = offsetDateByDays(selectedDate, 7)
                }
            )
            WeekPager(
                anchorBaseDate = todayDate,
                eventsLoaded = initialEvents,
                personalEvents = personalEvents,
                showOnlyPlan = showOnlyPlan,
                selectedDate = selectedDate,
                weekStartsAlwaysMonday = weekStartsAlwaysMonday,
                onDateSelected = { newDate ->
                    daySelectedLive.value = newDate
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeekPager(
    anchorBaseDate: Date,
    eventsLoaded: List<Event>,
    personalEvents: List<Event>,
    showOnlyPlan: Boolean,
    selectedDate: Date,
    weekStartsAlwaysMonday: Boolean,
    onDateSelected: (Date) -> Unit,
) {
    val context = LocalContext.current
    val isDemo = context.isDemo
    val showNumbers = context.mainPrefs.get(CommonPrefs.showLessonNumbers.prefKey) ?: true
    val showBreaks = areBreaksShown()

    // Multi-week cache keyed by week-start yyyy-MM-dd
    val weekCache = remember(eventsLoaded, weekStartsAlwaysMonday) {
        mutableStateMapOf<String, List<Event>>().apply {
            val defaultStartKey = computeWeekDays(anchorBaseDate, weekStartsAlwaysMonday)
                .first().formatToDay()
            put(defaultStartKey, eventsLoaded)
        }
    }
    var loadingWeekKey by remember { mutableStateOf<String?>(null) }
    var weekLoadError by remember { mutableStateOf<String?>(null) }

    val baseNoon = remember(anchorBaseDate.formatToDay()) { normalizeNoon(anchorBaseDate) }
    val selectedPage = remember(selectedDate.formatToDay(), baseNoon) {
        val diffDays = kotlin.math.round((normalizeNoon(selectedDate) - baseNoon) / 86_400_000.0).toInt()
        (CENTER_PAGER_DAY + diffDays).coerceIn(0, TOTAL_PAGER_DAYS - 1)
    }

    val dayPosition = rememberPagerState(
        initialPage = selectedPage,
        pageCount = { TOTAL_PAGER_DAYS }
    )
    val latestSelectedPage by rememberUpdatedState(selectedPage)

    // 1. CalendarBar / arrow / DayChooser selection -> animate pager to target day
    LaunchedEffect(selectedPage) {
        if (dayPosition.currentPage != selectedPage) {
            dayPosition.animateScrollToPage(selectedPage)
        }
    }

    // 2. Swipe settled across days (or into next/previous week) -> update SSOT
    LaunchedEffect(dayPosition) {
        snapshotFlow { dayPosition.settledPage }.collect { settled ->
            if (settled != latestSelectedPage) {
                val targetDate = offsetDateByDays(anchorBaseDate, settled - CENTER_PAGER_DAY)
                onDateSelected(targetDate)
            }
        }
    }

    val fetchWeekIfNeeded: (Date) -> Unit = { targetDate ->
        val weekStartKey = computeWeekDays(targetDate, weekStartsAlwaysMonday).first().formatToDay()
        if (!isDemo && !weekCache.containsKey(weekStartKey) && loadingWeekKey != weekStartKey) {
            loadingWeekKey = weekStartKey
            weekLoadError = null
            DataService.getEventWeek(
                date = targetDate,
                weekStartsAlwaysMonday = weekStartsAlwaysMonday,
                onError = { err ->
                    weekLoadError = err
                    loadingWeekKey = null
                }
            ) { eventsResponse, _ ->
                val combined = (eventsResponse + personalEvents).sortedBy {
                    it.startAt.parseLongDateOrNull()?.time ?: 0L
                }
                weekCache[weekStartKey] = if (showOnlyPlan) {
                    combined.filter { it.source == "PLAN" || it.authorId == "local" }
                } else combined
                loadingWeekKey = null
                weekLoadError = null
            }
        }
    }

    LaunchedEffect(selectedDate.formatToDay()) {
        fetchWeekIfNeeded(selectedDate)
    }

    HorizontalPager(
        state = dayPosition,
        beyondBoundsPageCount = 1,
        modifier = Modifier.fillMaxSize()
    ) { page ->
        val date = remember(page, anchorBaseDate) {
            offsetDateByDays(anchorBaseDate, page - CENTER_PAGER_DAY)
        }
        val dayKey = date.formatToDay()
        val weekStartKey = remember(dayKey, weekStartsAlwaysMonday) {
            computeWeekDays(date, weekStartsAlwaysMonday).first().formatToDay()
        }
        val weekEvents = weekCache[weekStartKey] ?: eventsLoaded
        val dayEvents = remember(weekEvents, dayKey) {
            weekEvents.filter { it.startAt.parseLongDateOrNull()?.formatToDay() == dayKey }
        }
        val isLoadingThisWeek = loadingWeekKey == weekStartKey
        val dateHeader = SimpleDateFormat("d MMMM, EEEE", LocalConfiguration.current.locales[0]).format(date)

        val watchMetrics = org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics.current
        Column(
            Modifier
                .fillMaxSize()
                .padding(
                    start = if (watchMetrics.isWatch) 8.dp else 12.dp,
                    end = if (watchMetrics.isWatch) 8.dp else 12.dp,
                    top = if (watchMetrics.isWatch) 2.dp else 4.dp
                )
        ) {
            val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, bottom = if (watchMetrics.isWatch) 2.dp else 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                KineticLetterText(
                    text = dateHeader,
                    modifier = Modifier.weight(1f),
                    style = if (watchMetrics.isWatch) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    triggerKey = dayKey
                )
                if (dayEvents.isNotEmpty() && !watchMetrics.isWatch) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!BuildConfig.IS_WATCH_BUILD) {
                            LiquidGlassPill(
                                selected = false,
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                                onClick = {
                                    shareScheduleAsIcs(context, weekEvents.ifEmpty { dayEvents })
                                }
                            ) {
                                Text(".ics", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        LiquidGlassPill(
                            selected = false,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            onClick = {
                                val text = org.bxkr.octodiary.domain.formatDaySchedulePlainText(dateHeader, dayEvents)
                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(text))
                                Toast.makeText(context, "Расписание скопировано", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Text("Копировать", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            AnimatedVisibility(visible = isLoadingThisWeek) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    InlineLoadingIndicator(label = "Loading")
                }
            }
            AnimatedVisibility(visible = !isLoadingThisWeek && weekLoadError != null && !weekCache.containsKey(weekStartKey)) {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ErrorMessage(errorText = weekLoadError ?: "")
                    Spacer(Modifier.height(10.dp))
                    LiquidGlassButton(
                        text = stringResource(R.string.try_again),
                        onClick = {
                            weekLoadError = null
                            fetchWeekIfNeeded(date)
                        }
                    )
                }
            }
            AnimatedVisibility(visible = !isLoadingThisWeek && (weekLoadError == null || weekCache.containsKey(weekStartKey))) {
                if (dayEvents.isNotEmpty()) {
                    when (LocalAppCustomization.current.lessonsViewMode) {
                        LessonsViewMode.BUBBLES -> BubbleSchedule(
                            dayEvents = dayEvents,
                            dayKey = dayKey,
                            showLessonNumbers = showNumbers,
                            showBreaks = showBreaks,
                            customMode = false
                        )
                        LessonsViewMode.LIST -> ListSchedule(
                            dayEvents = dayEvents,
                            dayKey = dayKey,
                            showLessonNumbers = showNumbers,
                            showBreaks = showBreaks
                        )
                        LessonsViewMode.CABLE -> LiquidHoseSchedule(
                            dayEvents = dayEvents,
                            dayKey = dayKey,
                            showLessonNumbers = showNumbers,
                            showBreaks = showBreaks
                        )
                        LessonsViewMode.CUSTOM -> BubbleSchedule(
                            dayEvents = dayEvents,
                            dayKey = dayKey,
                            showLessonNumbers = showNumbers,
                            showBreaks = showBreaks,
                            customMode = true
                        )
                    }
                } else {
                    val dayStatus = remember(dayKey, DataService.periodsSchedules) {
                        classifyDay(date, DataService.periodsSchedules)
                    }
                    val isRedDay = dayStatus.kind != DayKind.SCHOOL_DAY
                    val emptyTitle = when (dayStatus.kind) {
                        DayKind.HOLIDAY -> dayStatus.title ?: "Каникулы"
                        DayKind.WEEKEND -> "Выходной день"
                        DayKind.SCHOOL_DAY -> stringResource(id = R.string.free_day)
                    }
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 96.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LiquidGlassCard {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                KineticLetterText(
                                    text = emptyTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isRedDay) Color(0xFFE55353) else Color.White,
                                    triggerKey = dayKey
                                )
                                if (isRedDay) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (dayStatus.kind == DayKind.HOLIDAY) "Каникулы · уроков нет" else "Выходной · уроков нет",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.62f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
