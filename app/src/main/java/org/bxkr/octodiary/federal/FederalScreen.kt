package org.bxkr.octodiary.federal

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.bxkr.octodiary.security.SecureTokenStore
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters

private val Accent = Color(0xFFE55353)
private val Dim = Color(0xFF8A8A8A)
private val CardBg = Color(0xFF101010)
private val MONTHS_RU = listOf("янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
private val WEEKDAYS_RU = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")

private enum class MarksSort { BY_DATE, BY_SUBJECT }

private data class LoadResult(
    val student: FederalStudent,
    val periods: List<FederalPeriod>,
    val quarterMarks: List<FederalMark>,
)

private fun LocalDate.shortDots(): String = "%02d.%02d".format(dayOfMonth, monthValue)

private fun LocalDate.dayTitle(): String =
    "$dayOfMonth ${MONTHS_RU[monthValue - 1]}, ${WEEKDAYS_RU[dayOfWeek.value - 1]}"

private fun mondayOf(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

private fun weeksOfPeriod(period: FederalPeriod): List<LocalDate> {
    val out = ArrayList<LocalDate>()
    var m = mondayOf(period.start)
    val last = mondayOf(period.end)
    while (!m.isAfter(last)) {
        out.add(m)
        m = m.plusWeeks(1)
    }
    return out
}

private fun currentPeriod(periods: List<FederalPeriod>, today: LocalDate): FederalPeriod? {
    if (periods.isEmpty()) return null
    periods.firstOrNull { !today.isBefore(it.start) && !today.isAfter(it.end) }?.let { return it }
    return periods.lastOrNull { !today.isBefore(it.start) } ?: periods.last()
}

@Composable
fun FederalScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { FederalMarksStore(context) }

    var cookies by remember {
        mutableStateOf(SecureTokenStore.getSecret(context, FederalApi.COOKIE_KEY).orEmpty())
    }
    var loginNeeded by remember { mutableStateOf(cookies.isBlank()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var student by remember { mutableStateOf<FederalStudent?>(null) }
    var periods by remember { mutableStateOf<List<FederalPeriod>>(emptyList()) }
    var quarterMarks by remember { mutableStateOf<List<FederalMark>>(emptyList()) }
    var prevValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val today = remember { LocalDate.now() }
    var anchorMonday by remember { mutableStateOf(mondayOf(today)) }
    var week by remember { mutableStateOf<FederalWeek?>(null) }
    var weekLoading by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var selectedDay by remember { mutableStateOf(today.toString()) }
    var marksSort by remember { mutableStateOf(MarksSort.BY_DATE) }
    var changedDialog by remember { mutableStateOf<Pair<FederalMark, String>?>(null) }

    val changes = remember(quarterMarks, prevValues) {
        quarterMarks.mapNotNull { m ->
            prevValues[m.id]?.takeIf { it != m.value }?.let { m.id to it }
        }.toMap()
    }
    val todayMarks = remember(quarterMarks, today) {
        quarterMarks.filter { it.date.take(10) == today.toString() }
    }

    fun handleError(e: Exception) {
        val msg = e.message ?: "Ошибка загрузки"
        error = msg
        if (msg.contains("401") || msg.contains("Сессия") || msg.contains("Редирект")) {
            loginNeeded = true
        }
    }

    fun loadAll() {
        if (cookies.isBlank()) {
            loginNeeded = true
            return
        }
        loading = true
        error = null
        scope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    val api = FederalApi(cookies)
                    val st = api.students().firstOrNull()
                        ?: throw FederalApiException("На аккаунте не найден ученик")
                    val year = LocalDate.now().get(IsoFields.WEEK_BASED_YEAR)
                    val per = runCatching { api.classPeriods(st.id, year) }.getOrDefault(emptyList())
                    val period = currentPeriod(per, LocalDate.now())
                    val marks = if (period != null) {
                        runCatching { api.marksBetween(st.id, period.start, period.end) }
                            .getOrDefault(emptyList())
                    } else emptyList()
                    LoadResult(st, per, marks)
                }
                prevValues = store.snapshot()
                student = res.student
                periods = res.periods
                quarterMarks = res.quarterMarks
                store.save(res.quarterMarks)
                loading = false
            } catch (e: Exception) {
                loading = false
                handleError(e)
            }
        }
    }

    fun loadWeek() {
        val st = student ?: return
        val probe = anchorMonday.plusDays(3)
        val y = probe.get(IsoFields.WEEK_BASED_YEAR)
        val w = probe.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        weekLoading = true
        scope.launch {
            try {
                week = withContext(Dispatchers.IO) { FederalApi(cookies).week(st.id, y, w) }
            } catch (e: Exception) {
                week = null
                handleError(e)
            } finally {
                weekLoading = false
            }
        }
    }

    LaunchedEffect(loginNeeded, cookies) {
        if (!loginNeeded && cookies.isNotBlank()) loadAll()
    }
    LaunchedEffect(anchorMonday, student) {
        if (!loginNeeded && student != null && cookies.isNotBlank()) loadWeek()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (loginNeeded) {
            FederalLoginPane(
                onBack = onBack,
                onCaptured = { captured ->
                    cookies = captured
                    SecureTokenStore.putSecret(context, FederalApi.COOKIE_KEY, captured)
                    loginNeeded = false
                }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBack) {
                        Text("Назад", color = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Моя школа",
                            color = Color.White,
                            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        )
                        val subtitle = student?.shortName
                        if (!subtitle.isNullOrBlank()) {
                            Text(text = subtitle, color = Dim, style = TextStyle(fontSize = 12.sp))
                        }
                    }
                    TextButton(onClick = { loginNeeded = true }) {
                        Text("Вход", color = Dim)
                    }
                }

                // Weeks strip: weeks of the current quarter with date ranges
                val period = remember(periods, today) { currentPeriod(periods, today) }
                val weekList = remember(period, today) {
                    if (period != null) weeksOfPeriod(period) else listOf(mondayOf(today))
                }
                val currentMonday = remember(today) { mondayOf(today) }
                val weeksState = rememberLazyListState()
                LaunchedEffect(weekList) {
                    val idx = weekList.indexOf(anchorMonday)
                    if (idx >= 0) weeksState.scrollToItem(idx)
                }
                LazyRow(
                    state = weeksState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(weekList, key = { it.toString() }) { monday ->
                        val selected = monday == anchorMonday
                        val isCurrent = monday == currentMonday
                        val weekNum = monday.plusDays(3).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                        Column(
                            modifier = Modifier
                                .background(
                                    if (selected) Color.White else CardBg,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable {
                                    anchorMonday = monday
                                    selectedDay = if (monday == currentMonday) {
                                        today.toString()
                                    } else {
                                        monday.toString()
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Неделя $weekNum",
                                color = if (selected) Color.Black else if (isCurrent) Accent else Color.White,
                                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = "с ${monday.shortDots()} по ${monday.plusDays(6).shortDots()}",
                                color = if (selected) Color.Black else Dim,
                                style = TextStyle(fontSize = 11.sp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TabButton("Дневник", tab == 0, Modifier.weight(1f)) { tab = 0 }
                    TabButton("Оценки", tab == 1, Modifier.weight(1f)) { tab = 1 }
                    TabButton("ДЗ", tab == 2, Modifier.weight(1f)) { tab = 2 }
                }

                Spacer(Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when {
                        loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
                        }

                        error != null && student == null -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(text = error.orEmpty(), color = Accent)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { loadAll() }) {
                                Text("Повторить")
                            }
                        }

                        else -> when (tab) {
                            0 -> DaybookTab(
                                week = week,
                                weekLoading = weekLoading,
                                monday = anchorMonday,
                                selectedDay = selectedDay,
                                todayMarks = todayMarks,
                                onSelectDay = { selectedDay = it },
                            )

                            1 -> MarksTab(
                                marks = quarterMarks,
                                changes = changes,
                                sort = marksSort,
                                onSortChange = { marksSort = it },
                                onMarkClick = { mark, old -> changedDialog = mark to old },
                            )

                            else -> HomeworkTab(week)
                        }
                    }
                }
            }
        }
    }

    changedDialog?.let { pair ->
        val (mark, oldValue) = pair
        AlertDialog(
            onDismissRequest = { changedDialog = null },
            title = { Text(mark.subject) },
            text = {
                Text("Оценка исправлена\nБыло: $oldValue\nСтало: ${mark.value}")
            },
            confirmButton = {
                TextButton(onClick = { changedDialog = null }) { Text("Ок") }
            },
        )
    }
}

@Composable
private fun TabButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else Color.White,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier
                .background(if (selected) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DaybookTab(
    week: FederalWeek?,
    weekLoading: Boolean,
    monday: LocalDate,
    selectedDay: String,
    todayMarks: List<FederalMark>,
    onSelectDay: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (week == null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(if (weekLoading) "Загрузка..." else "Нет данных", color = Dim)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                (0..6).forEach { offset ->
                    val day = monday.plusDays(offset.toLong())
                    val key = day.toString()
                    val selected = key == selectedDay
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (selected) Color.White else CardBg, RoundedCornerShape(12.dp))
                            .clickable { onSelectDay(key) }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = WEEKDAYS_RU[day.dayOfWeek.value - 1],
                            color = if (selected) Color.Black else Dim,
                            style = TextStyle(fontSize = 11.sp),
                        )
                        Text(
                            text = day.dayOfMonth.toString(),
                            color = if (selected) Color.Black else Color.White,
                            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))

            val lessons = week.lessons.filter { it.dateLabel == selectedDay }
            if (lessons.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Уроков в этот день нет", color = Dim)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(lessons, key = { it.id }) { lesson ->
                        LessonCard(lesson)
                    }
                }
            }
        }
        if (todayMarks.isNotEmpty()) {
            TodayMarksTicker(todayMarks)
        }
    }
}

@Composable
private fun LessonCard(lesson: FederalLesson) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardBg, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = lesson.timeLabel,
                color = Color.White,
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
            )
            Text(
                text = "  " + lesson.subject,
                color = Color.White,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            )
            if (lesson.absence.isNotBlank()) {
                Text(
                    text = "  " + lesson.absence,
                    color = Accent,
                    style = TextStyle(fontSize = 12.sp),
                )
            }
        }
        val details = listOfNotNull(
            lesson.teacher.takeIf { it.isNotBlank() },
            lesson.room.takeIf { it.isNotBlank() }?.let { "каб. " + it },
            lesson.theme.takeIf { it.isNotBlank() },
        ).joinToString(" • ")
        if (details.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(text = details, color = Dim, style = TextStyle(fontSize = 12.sp))
        }
    }
}

@Composable
private fun TodayMarksTicker(marks: List<FederalMark>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(Accent, RoundedCornerShape(3.dp))
            )
            Spacer(Modifier.width(6.dp))
            Text(text = "Сегодняшние оценки", color = Dim, style = TextStyle(fontSize = 11.sp))
        }
        Spacer(Modifier.height(4.dp))
        val tickerState = rememberLazyListState(initialFirstVisibleItemIndex = marks.size * 500)
        LazyRow(
            state = tickerState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(Int.MAX_VALUE) { idx ->
                val m = marks[idx % marks.size]
                Row(
                    modifier = Modifier
                        .background(CardBg, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = m.subject, color = Color(0xFFCCCCCC), style = TextStyle(fontSize = 12.sp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = m.value,
                        color = Color.White,
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarksTab(
    marks: List<FederalMark>,
    changes: Map<String, String>,
    sort: MarksSort,
    onSortChange: (MarksSort) -> Unit,
    onMarkClick: (FederalMark, String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Оценки за четверть (" + marks.size + ")",
                color = Color.White,
                style = TextStyle(fontSize = 13.sp),
                modifier = Modifier.weight(1f),
            )
            SortButton(sort, onSortChange)
        }
        Spacer(Modifier.height(6.dp))

        if (marks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Оценок нет", color = Dim)
            }
            return
        }

        when (sort) {
            MarksSort.BY_DATE -> {
                val groups = marks.groupBy { it.date.take(10) }.toSortedMap(reverseOrder())
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(groups.entries.toList(), key = { it.key }) { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CardBg, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            val d = runCatching { LocalDate.parse(entry.key) }.getOrNull()
                            Text(
                                text = d?.dayTitle() ?: entry.key,
                                color = Color.White,
                                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            )
                            Spacer(Modifier.height(6.dp))
                            entry.value.forEach { mark ->
                                MarkRow(
                                    mark = mark,
                                    oldValue = changes[mark.id],
                                    onMarkClick = onMarkClick,
                                )
                            }
                        }
                    }
                }
            }

            MarksSort.BY_SUBJECT -> {
                val groups = marks.groupBy { it.subject }.toSortedMap()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(groups.entries.toList(), key = { it.key }) { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CardBg, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = entry.key,
                                color = Color.White,
                                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                entry.value.sortedBy { it.date }.forEach { mark ->
                                    MarkValue(
                                        mark = mark,
                                        oldValue = changes[mark.id],
                                        onMarkClick = onMarkClick,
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

@Composable
private fun SortButton(sort: MarksSort, onSortChange: (MarksSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Text(
                text = "Сортировка: " + if (sort == MarksSort.BY_DATE) "по числам" else "по предметам",
                color = Dim,
                style = TextStyle(fontSize = 12.sp),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("По числам") },
                onClick = {
                    onSortChange(MarksSort.BY_DATE)
                    open = false
                },
            )
            DropdownMenuItem(
                text = { Text("По предметам") },
                onClick = {
                    onSortChange(MarksSort.BY_SUBJECT)
                    open = false
                },
            )
        }
    }
}

@Composable
private fun MarkRow(mark: FederalMark, oldValue: String?, onMarkClick: (FederalMark, String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = mark.subject,
            color = Color(0xFFCCCCCC),
            style = TextStyle(fontSize = 13.sp),
            modifier = Modifier.weight(1f),
        )
        MarkValue(mark = mark, oldValue = oldValue, onMarkClick = onMarkClick)
    }
}

@Composable
private fun MarkValue(mark: FederalMark, oldValue: String?, onMarkClick: (FederalMark, String) -> Unit) {
    val clickModifier = if (oldValue != null) {
        Modifier.clickable { onMarkClick(mark, oldValue) }
    } else {
        Modifier
    }
    Row(
        modifier = clickModifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = mark.value,
            color = Color.White,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
        )
        if (oldValue != null) {
            Text(
                text = " исправлено",
                color = Accent,
                style = TextStyle(fontSize = 10.sp),
            )
        }
    }
}

@Composable
private fun HomeworkTab(week: FederalWeek?) {
    if (week == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Загрузка...", color = Dim)
        }
        return
    }
    if (week.homeworks.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Домашних заданий нет", color = Dim)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(week.homeworks, key = { it.id }) { hw ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardBg, RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Row {
                    Text(
                        text = hw.subject,
                        color = Color.White,
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    if (hw.dueDate.length >= 10) {
                        Text(
                            text = "на " + hw.dueDate.substring(8, 10) + "." + hw.dueDate.substring(5, 7),
                            color = Dim,
                            style = TextStyle(fontSize = 12.sp),
                        )
                    }
                }
                if (hw.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(text = hw.description, color = Color(0xFFCCCCCC), style = TextStyle(fontSize = 13.sp))
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun FederalLoginPane(onBack: () -> Unit, onCaptured: (String) -> Unit) {
    var loaded by remember { mutableStateOf(false) }

    fun tryCapture() {
        val cookies = CookieManager.getInstance().getCookie(FederalApi.BASE_URL).orEmpty()
        if (cookies.contains("acc_t=")) {
            onCaptured(cookies)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) {
                Text("Назад", color = Color.White)
            }
            Text(
                text = "Вход через Госуслуги",
                color = Color.White,
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
        }
        Text(
            text = "Войдите и дождитесь открытия дневника — сессия применится сама",
            color = Dim,
            style = TextStyle(fontSize = 12.sp),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                loaded = true
                                tryCapture()
                            }
                        }
                        loadUrl(FederalApi.LOGIN_URL)
                    }
                }
            )
            if (!loaded) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    color = Color.White,
                    trackColor = CardBg,
                )
            }
        }
        Button(
            onClick = { tryCapture() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black,
            ),
        ) {
            Text("Я вошёл — применить сессию")
        }
    }
}
