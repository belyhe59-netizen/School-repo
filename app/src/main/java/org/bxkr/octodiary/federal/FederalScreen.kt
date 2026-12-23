package org.bxkr.octodiary.federal

import android.annotation.SuppressLint
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.fragment.app.FragmentActivity
import org.bxkr.octodiary.security.SecureTokenStore
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val Accent = Color(0xFFE55353)
private val Dim = Color(0xFF8A8A8A)
private val CardBg = Color(0xFF101010)
private val MONTHS_RU = listOf("янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
private val WEEKDAYS_RU = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")

private enum class MarksSort { BY_DATE, BY_SUBJECT }

private enum class HwSort { BY_DATE, BY_SUBJECT }

private data class LoadResult(
    val student: FederalStudent,
    val periods: List<FederalPeriod>,
    val quarterMarks: List<FederalMark>,
)

private data class TodayMarkItem(
    val subject: String,
    val values: List<String>,
    val workType: String,
    val comment: String,
    val date: String,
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

/** Числовое значение оценки; нечисловые (ОСВ, ЗЧТ, "у") игнорируются. */
private fun numericValue(mark: FederalMark): Double? =
    mark.value.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 && it <= 100.0 }

/** Средневзвешенный балл по предмету (вес из API или эвристика по типу работы). */
private fun weightedAverage(marks: List<FederalMark>): Double? {
    var sum = 0.0
    var weightSum = 0.0
    marks.forEach { m ->
        val v = numericValue(m) ?: return@forEach
        sum += v * m.effectiveWeight
        weightSum += m.effectiveWeight
    }
    return if (weightSum > 0) sum / weightSum else null
}

private fun fmtAvg(value: Double?): String =
    if (value == null) "-" else String.format(Locale.US, "%.2f", value)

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
    var todayWeek by remember { mutableStateOf<FederalWeek?>(null) }
    var todayLoading by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var selectedDay by remember { mutableStateOf(today.toString()) }
    var marksSort by remember { mutableStateOf(MarksSort.BY_DATE) }
    var hwSort by remember { mutableStateOf(HwSort.BY_DATE) }
    var changedDialog by remember { mutableStateOf<Pair<FederalMark, String>?>(null) }
    var tickerDialog by remember { mutableStateOf<TodayMarkItem?>(null) }
    var resetDialog by remember { mutableStateOf(false) }
    var silentLogin by remember { mutableStateOf(false) }
    var silentToken by remember { mutableIntStateOf(0) }
    var biometricPending by remember { mutableStateOf(false) }
    var bioEnabled by remember { mutableStateOf(BiometricGate.isEnabled(context)) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var chatDay by remember { mutableStateOf<ChatDay?>(null) }
    var chatStatus by remember { mutableStateOf("") }
    var chatEnabled by remember { mutableStateOf(MaxPhotoSchedule.isEnabled(context)) }
    var allFiles by remember { mutableStateOf(MaxPhotoSchedule.hasAllFilesAccess()) }
    var chatChecking by remember { mutableStateOf(false) }

    val changes = remember(quarterMarks, prevValues) {
        quarterMarks.mapNotNull { m ->
            prevValues[m.id]?.takeIf { it != m.value }?.let { m.id to it }
        }.toMap()
    }
    val todayMarks = remember(quarterMarks, today) {
        quarterMarks.filter { it.date.take(10) == today.toString() }
    }
    val todayItems = remember(todayMarks) {
        todayMarks
            .groupBy { it.itemKey }
            .values
            .map { group ->
                TodayMarkItem(
                    subject = group.first().subject,
                    values = group.map { it.value }.distinct(),
                    workType = group.first().workType,
                    comment = group.mapNotNull { it.comment.takeIf { c -> c.isNotBlank() } }.distinct().joinToString("; "),
                    date = group.first().date.take(10),
                )
            }
    }

    fun startSilentReauth() {
        error = null
        if (BiometricGate.isEnabled(context) && BiometricGate.isAvailable(context)) {
            biometricPending = true
        } else {
            silentToken += 1
            silentLogin = true
        }
    }

    fun handleError(e: Exception) {
        val msg = e.message ?: "Ошибка загрузки"
        error = msg
        if (msg.contains("401") || msg.contains("Сессия") || msg.contains("Редирект")) {
            startSilentReauth()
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
                week?.lessons?.firstOrNull()?.let { l ->
                    MaxPhotoSchedule.detectClassFromLessonId(l.id)?.let { MaxPhotoSchedule.setClassLetter(context, it) }
                }
            } catch (e: Exception) {
                week = null
                handleError(e)
            } finally {
                weekLoading = false
            }
        }
    }

    fun loadTodayWeek() {
        val st = student ?: return
        val y = today.get(IsoFields.WEEK_BASED_YEAR)
        val w = today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        todayLoading = true
        scope.launch {
            try {
                todayWeek = withContext(Dispatchers.IO) { FederalApi(cookies).week(st.id, y, w) }
                todayWeek?.lessons?.firstOrNull()?.let { l ->
                    MaxPhotoSchedule.detectClassFromLessonId(l.id)?.let { MaxPhotoSchedule.setClassLetter(context, it) }
                }
            } catch (e: Exception) {
                todayWeek = null
                handleError(e)
            } finally {
                todayLoading = false
            }
        }
    }

    fun clearAllData() {
        SecureTokenStore.putSecret(context, FederalApi.COOKIE_KEY, null)
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        store.clear()
        cookies = ""
        student = null
        periods = emptyList()
        quarterMarks = emptyList()
        prevValues = emptyMap()
        week = null
        error = null
        anchorMonday = mondayOf(today)
        loginNeeded = true
    }

    LaunchedEffect(loginNeeded, cookies, reloadTrigger) {
        if (!loginNeeded && cookies.isNotBlank() && !silentLogin) loadAll()
    }
    val activity = context.findFragmentActivity()
    LaunchedEffect(biometricPending) {
        if (biometricPending) {
            biometricPending = false
            if (activity != null) {
                BiometricGate.request(
                    activity,
                    onSuccess = {
                        silentToken += 1
                        silentLogin = true
                    },
                    onFail = { loginNeeded = true },
                )
            } else {
                silentToken += 1
                silentLogin = true
            }
        }
    }
    LaunchedEffect(anchorMonday, student) {
        if (!loginNeeded && student != null && cookies.isNotBlank()) loadWeek()
    }
    LaunchedEffect(tab, student, reloadTrigger) {
        if (!silentLogin && !loginNeeded && student != null && tab == 3 && cookies.isNotBlank()) loadTodayWeek()
        if (tab == 3) {
            allFiles = MaxPhotoSchedule.hasAllFilesAccess()
            chatDay = withContext(Dispatchers.IO) { MaxPhotoSchedule.dayFor(context, today) }
        }
    }
    LaunchedEffect(Unit) {
        MaxPhotoWorker.schedule(context)
        allFiles = MaxPhotoSchedule.hasAllFilesAccess()
        if (MaxPhotoSchedule.isEnabled(context) && allFiles) MaxPhotoWorker.runNow(context)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (silentLogin) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
            }
            androidx.compose.runtime.key(silentToken) {
                SilentReauthWebView(
                    onSuccess = { captured ->
                        cookies = captured
                        SecureTokenStore.putSecret(context, FederalApi.COOKIE_KEY, captured)
                        silentLogin = false
                        reloadTrigger += 1
                    },
                    onFail = {
                        silentLogin = false
                        loginNeeded = true
                    },
                )
            }
        } else if (loginNeeded) {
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
                    TextButton(onClick = {
                        bioEnabled = !bioEnabled
                        BiometricGate.setEnabled(context, bioEnabled)
                    }) {
                        Text(
                            text = if (bioEnabled) "Отпеч.: вкл" else "Отпеч.: выкл",
                            color = if (bioEnabled) Color.White else Dim,
                            style = TextStyle(fontSize = 11.sp),
                        )
                    }
                    TextButton(onClick = { resetDialog = true }) {
                        Text("Сброс", color = Dim)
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
                    TabButton("Сегодня", tab == 3, Modifier.weight(1f)) { tab = 3 }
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
                                todayItems = todayItems,
                                onSelectDay = { selectedDay = it },
                                onTodayItemClick = { tickerDialog = it },
                            )

                            1 -> MarksTab(
                                marks = quarterMarks,
                                changes = changes,
                                sort = marksSort,
                                onSortChange = { marksSort = it },
                                onMarkClick = { mark, old -> changedDialog = mark to old },
                            )

                            2 -> HomeworkTab(week, hwSort) { hwSort = it }

                            else -> TodayTab(
                                week = todayWeek,
                                loading = todayLoading,
                                today = today,
                                chatDay = chatDay,
                                chatEnabled = chatEnabled,
                                allFiles = allFiles,
                                status = chatStatus,
                                checking = chatChecking,
                                onToggleChat = {
                                    chatEnabled = !chatEnabled
                                    MaxPhotoSchedule.setEnabled(context, chatEnabled)
                                    if (chatEnabled) MaxPhotoWorker.schedule(context)
                                },
                                onGrant = {
                                    try {
                                        val intent = if (Build.VERSION.SDK_INT >= 30) {
                                            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                                        } else {
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                        }
                                        intent.data = Uri.parse("package:" + context.packageName)
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        chatStatus = "Открой Настройки - Приложения - Доступ - Все файлы"
                                    }
                                },
                                onRun = {
                                    chatChecking = true
                                    chatStatus = "Распознаю фото..."
                                    scope.launch {
                                        val st = withContext(Dispatchers.IO) { MaxPhotoSchedule.run(context) }
                                        chatStatus = st.message
                                        allFiles = MaxPhotoSchedule.hasAllFilesAccess()
                                        chatDay = withContext(Dispatchers.IO) { MaxPhotoSchedule.dayFor(context, today) }
                                        chatChecking = false
                                    }
                                },
                            )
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

    tickerDialog?.let { item ->
        AlertDialog(
            onDismissRequest = { tickerDialog = null },
            title = { Text(item.subject) },
            text = {
                val lines = buildList {
                    add("Дата: ${item.date}")
                    if (item.workType.isNotBlank()) add("Работа: ${item.workType}")
                    add("Оценка: ${item.values.joinToString(", ")}")
                    if (item.comment.isNotBlank()) add("Комментарий: ${item.comment}")
                }
                Text(lines.joinToString("\n"))
            },
            confirmButton = {
                TextButton(onClick = { tickerDialog = null }) { Text("Ок") }
            },
        )
    }

    if (resetDialog) {
        AlertDialog(
            onDismissRequest = { resetDialog = false },
            title = { Text("Сбросить данные?") },
            text = { Text("Будут удалены сессия Госуслуг и сохранённые оценки. Потом нужно войти заново.") },
            confirmButton = {
                TextButton(onClick = {
                    resetDialog = false
                    clearAllData()
                }) { Text("Сбросить") }
            },
            dismissButton = {
                TextButton(onClick = { resetDialog = false }) { Text("Отмена") }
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
    todayItems: List<TodayMarkItem>,
    onSelectDay: (String) -> Unit,
    onTodayItemClick: (TodayMarkItem) -> Unit,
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
        if (todayItems.isNotEmpty()) {
            TodayMarksTicker(todayItems, onTodayItemClick)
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
private fun TodayMarksTicker(items: List<TodayMarkItem>, onClick: (TodayMarkItem) -> Unit) {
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
        val tickerState = rememberLazyListState(initialFirstVisibleItemIndex = items.size * 500)
        LazyRow(
            state = tickerState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(Int.MAX_VALUE) { idx ->
                val item = items[idx % items.size]
                Row(
                    modifier = Modifier
                        .background(CardBg, RoundedCornerShape(12.dp))
                        .clickable { onClick(item) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = item.subject, color = Color(0xFFCCCCCC), style = TextStyle(fontSize = 12.sp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = item.values.joinToString(", "),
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
            SortPills(sort, onSortChange)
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CardBg, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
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
                            Spacer(Modifier.width(12.dp))
                            val avg = weightedAverage(entry.value)
                            Text(
                                text = fmtAvg(avg),
                                color = when {
                                    avg == null -> Dim
                                    avg >= 4.5 -> Color.White
                                    avg >= 3.5 -> Color(0xFFBBBBBB)
                                    else -> Accent
                                },
                                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortPills(sort: MarksSort, onSortChange: (MarksSort) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(
            MarksSort.BY_DATE to "по числам",
            MarksSort.BY_SUBJECT to "по предметам",
        ).forEach { (mode, label) ->
            val selected = sort == mode
            Text(
                text = label,
                color = if (selected) Color.Black else Color.White,
                style = TextStyle(fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
                modifier = Modifier
                    .background(if (selected) Color.White else CardBg, RoundedCornerShape(10.dp))
                    .clickable { onSortChange(mode) }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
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
private fun HomeworkTab(week: FederalWeek?, sort: HwSort, onSortChange: (HwSort) -> Unit) {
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

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Домашние задания (" + week.homeworks.size + ")",
                color = Color.White,
                style = TextStyle(fontSize = 13.sp),
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(HwSort.BY_DATE to "по числам", HwSort.BY_SUBJECT to "по предметам").forEach { (mode, label) ->
                    val selected = sort == mode
                    Text(
                        text = label,
                        color = if (selected) Color.Black else Color.White,
                        style = TextStyle(fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
                        modifier = Modifier
                            .background(if (selected) Color.White else CardBg, RoundedCornerShape(10.dp))
                            .clickable { onSortChange(mode) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        when (sort) {
            HwSort.BY_DATE -> {
                val groups = week.homeworks.groupBy { it.dueDate.take(10) }.toSortedMap()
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
                                text = "на " + (d?.dayTitle() ?: entry.key),
                                color = Color.White,
                                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            )
                            Spacer(Modifier.height(6.dp))
                            entry.value.forEach { hw ->
                                Column(modifier = Modifier.padding(vertical = 3.dp)) {
                                    Text(
                                        text = hw.subject,
                                        color = Color(0xFFCCCCCC),
                                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                    )
                                    if (hw.description.isNotBlank()) {
                                        Text(
                                            text = hw.description,
                                            color = Color(0xFFCCCCCC),
                                            style = TextStyle(fontSize = 13.sp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HwSort.BY_SUBJECT -> {
                val groups = week.homeworks.groupBy { it.subject }.toSortedMap()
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
                            entry.value.forEach { hw ->
                                Row(modifier = Modifier.padding(vertical = 3.dp)) {
                                    val due = hw.dueDate
                                    val dueLabel = if (due.length >= 10) {
                                        "на " + due.substring(8, 10) + "." + due.substring(5, 7)
                                    } else ""
                                    if (dueLabel.isNotBlank()) {
                                        Text(
                                            text = dueLabel,
                                            color = Dim,
                                            style = TextStyle(fontSize = 12.sp),
                                            modifier = Modifier.width(64.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text(
                                        text = hw.description.ifBlank { "(без описания)" },
                                        color = Color(0xFFCCCCCC),
                                        style = TextStyle(fontSize = 13.sp),
                                        modifier = Modifier.weight(1f),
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



@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SilentReauthWebView(
    onSuccess: (String) -> Unit,
    onFail: () -> Unit,
) {
    var baseline by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }

    fun currentCookie(): String = CookieManager.getInstance().getCookie(FederalApi.BASE_URL).orEmpty()

    fun accToken(c: String): String =
        Regex("acc_t=([^;]+)").find(c)?.groupValues?.getOrNull(1).orEmpty()

    fun checkToken(c: String) {
        if (finished) return
        val cur = accToken(c)
        if (cur.isBlank()) return
        val base = baseline
        if (base == null) {
            baseline = cur
            return
        }
        if (cur != base) {
            finished = true
            onSuccess(c)
        }
    }

    AndroidView(
        modifier = Modifier.size(1.dp),
        factory = { ctx ->
            WebView(ctx).apply {
                alpha = 0f
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.userAgentString = settings.userAgentString + " MySchoolClean/9.1.1"
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        checkToken(currentCookie())
                    }
                }
                loadUrl(FederalApi.LOGIN_URL)
            }
        },
    )

    LaunchedEffect(Unit) {
        if (baseline == null) {
            val initial = accToken(currentCookie())
            if (initial.isNotBlank()) baseline = initial
        }
        val deadline = System.currentTimeMillis() + 45_000L
        while (System.currentTimeMillis() < deadline) {
            delay(1500)
            if (finished) return@LaunchedEffect
            checkToken(currentCookie())
        }
        if (!finished) {
            finished = true
            onFail()
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}


@Composable
private fun TodayTab(
    week: FederalWeek?,
    loading: Boolean,
    today: LocalDate,
    chatDay: ChatDay?,
    chatEnabled: Boolean,
    allFiles: Boolean,
    status: String,
    checking: Boolean,
    onToggleChat: () -> Unit,
    onGrant: () -> Unit,
    onRun: () -> Unit,
) {
    if (week == null && chatDay == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loading) CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
            else Text("Загрузка...", color = Dim)
        }
        return
    }
    val key = today.toString()
    val lessons = week?.lessons?.filter { it.dateLabel == key } ?: emptyList()
    val homeworks = week?.homeworks?.filter { it.dueDate.take(10) == key } ?: emptyList()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = "Сегодня, " + today.dayTitle(),
                color = Color.White,
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
        }
        if (chatDay != null) {
            item {
                Text(
                    text = "Расписание из чата (" + chatDay.source + ")",
                    color = Color.White,
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                )
            }
            if (chatDay.lessons.isEmpty()) {
                item {
                    Text("На фото не найдено уроков", color = Dim, style = TextStyle(fontSize = 13.sp))
                }
            } else {
                items(chatDay.lessons, key = { "c_" + it.num + "_" + it.subject }) { cl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardBg, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = cl.num.toString() + ".",
                            color = Dim,
                            style = TextStyle(fontSize = 13.sp),
                            modifier = Modifier.width(24.dp),
                        )
                        Text(
                            text = cl.subject,
                            color = Color.White,
                            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f),
                        )
                        if (cl.room.isNotBlank()) {
                            Text(
                                text = "каб. " + cl.room,
                                color = Dim,
                                style = TextStyle(fontSize = 13.sp),
                            )
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Официальный дневник (может отличаться)",
                    color = Dim,
                    style = TextStyle(fontSize = 12.sp),
                )
            }
        }
        if (lessons.isEmpty()) {
            item {
                Text("Уроков в дневнике нет", color = Dim, style = TextStyle(fontSize = 13.sp))
            }
        } else {
            if (chatDay == null) {
                item {
                    Text(
                        text = "Уроки (" + lessons.size + ")",
                        color = Dim,
                        style = TextStyle(fontSize = 12.sp),
                    )
                }
            }
            items(lessons, key = { "l_" + it.id }) { lesson ->
                LessonCard(lesson)
            }
        }
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Домашнее задание на сегодня (" + homeworks.size + ")",
                color = Dim,
                style = TextStyle(fontSize = 12.sp),
            )
        }
        if (homeworks.isEmpty()) {
            item {
                Text("Заданий на сегодня нет", color = Dim, style = TextStyle(fontSize = 13.sp))
            }
        } else {
            items(homeworks, key = { "h_" + it.id }) { hw ->
                HomeworkCard(hw)
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onToggleChat) {
                    Text(
                        text = if (chatEnabled) "Фото MAX: вкл" else "Фото MAX: выкл",
                        color = if (chatEnabled) Color.White else Dim,
                        style = TextStyle(fontSize = 12.sp),
                    )
                }
                if (!allFiles) {
                    TextButton(onClick = onGrant) {
                        Text("Разрешить доступ", color = Accent, style = TextStyle(fontSize = 12.sp))
                    }
                } else {
                    TextButton(onClick = onRun, enabled = !checking) {
                        Text(
                            text = if (checking) "Распознаю..." else "Проверить фото",
                            color = Color.White,
                            style = TextStyle(fontSize = 12.sp),
                        )
                    }
                }
            }
            if (status.isNotBlank()) {
                Text(text = status, color = Dim, style = TextStyle(fontSize = 11.sp))
            }
            if (allFiles && !chatEnabled) {
                Text(
                    text = "Авторазбор фото MAX выключен. Включи для показа расписания из чата.",
                    color = Dim,
                    style = TextStyle(fontSize = 11.sp),
                )
            }
        }
    }
}

@Composable
private fun HomeworkCard(hw: FederalHomework) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardBg, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(
            text = hw.subject,
            color = Color.White,
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        )
        if (hw.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(text = hw.description, color = Color(0xFFCCCCCC), style = TextStyle(fontSize = 13.sp))
        }
    }
}
