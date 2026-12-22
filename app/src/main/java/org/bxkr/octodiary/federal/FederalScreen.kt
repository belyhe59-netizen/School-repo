package org.bxkr.octodiary.federal

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.bxkr.octodiary.security.SecureTokenStore
import java.time.LocalDate
import java.time.temporal.IsoFields

private val Accent = Color(0xFFE55353)
private val Dim = Color(0xFF8A8A8A)
private val CardBg = Color(0xFF101010)

@Composable
fun FederalScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var cookies by remember {
        mutableStateOf(SecureTokenStore.getSecret(context, FederalApi.COOKIE_KEY).orEmpty())
    }
    var loginNeeded by remember { mutableStateOf(cookies.isBlank()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var student by remember { mutableStateOf<FederalStudent?>(null) }
    var week by remember { mutableStateOf<FederalWeek?>(null) }
    val today = remember { LocalDate.now() }
    var anchor by remember { mutableStateOf(today) }
    var tab by remember { mutableIntStateOf(0) }
    var selectedDay by remember { mutableStateOf(today.toString()) }

    fun load() {
        if (cookies.isBlank()) {
            loginNeeded = true
            return
        }
        loading = true
        error = null
        val year = anchor.get(IsoFields.WEEK_BASED_YEAR)
        val weekNo = anchor.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    val api = FederalApi(cookies)
                    val st = api.students().firstOrNull()
                        ?: throw FederalApiException("На аккаунте не найден ученик")
                    st to api.week(st.id, year, weekNo)
                }
                student = loaded.first
                week = loaded.second
                val days = loaded.second.lessons.map { it.dateLabel }.distinct()
                selectedDay = when {
                    days.isEmpty() -> today.toString()
                    days.contains(today.toString()) -> today.toString()
                    else -> days.first()
                }
                loading = false
            } catch (e: Exception) {
                error = e.message ?: "Ошибка загрузки"
                loading = false
                val msg = e.message.orEmpty()
                if (msg.contains("401") || msg.contains("Сессия") || msg.contains("Редирект")) {
                    loginNeeded = true
                }
            }
        }
    }

    LaunchedEffect(anchor, loginNeeded, cookies) {
        if (!loginNeeded && cookies.isNotBlank() && !loading) {
            load()
        }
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
            Column(modifier = Modifier.fillMaxSize()) {
                // Header: back + title + re-login
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBack) {
                        Text("< Назад", color = Color.White)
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

                // Week navigation
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { anchor = anchor.minusWeeks(1) }) {
                        Text("<", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Неделя " + anchor.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) + " / " +
                            anchor.get(IsoFields.WEEK_BASED_YEAR),
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    )
                    TextButton(onClick = { anchor = anchor.plusWeeks(1) }) {
                        Text(">", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    if (anchor != today) {
                        TextButton(onClick = { anchor = today }) {
                            Text("Сегодня", color = Dim, style = TextStyle(fontSize = 12.sp))
                        }
                    }
                }

                // Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TabButton("Дневник", tab == 0, Modifier.weight(1f)) { tab = 0 }
                    TabButton("Оценки", tab == 1, Modifier.weight(1f)) { tab = 1 }
                    TabButton("ДЗ", tab == 2, Modifier.weight(1f)) { tab = 2 }
                }

                Spacer(Modifier.height(8.dp))

                when {
                    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
                    }

                    error != null && week == null -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = error.orEmpty(), color = Accent)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { load() }) {
                            Text("Повторить")
                        }
                    }

                    else -> {
                        val data = week
                        if (data == null) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Нет данных", color = Dim)
                            }
                        } else {
                            when (tab) {
                                0 -> DaybookTab(data, selectedDay) { selectedDay = it }
                                1 -> MarksTab(data)
                                else -> HomeworkTab(data)
                            }
                        }
                    }
                }
            }
        }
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
private fun DaybookTab(week: FederalWeek, selectedDay: String, onSelectDay: (String) -> Unit) {
    val days = week.lessons.map { it.dateLabel }.distinct().sorted()
    Column(modifier = Modifier.fillMaxSize()) {
        if (days.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("На этой неделе уроков нет", color = Dim)
            }
            return
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            days.forEach { day ->
                val isSelected = day == selectedDay
                TextButton(
                    onClick = { onSelectDay(day) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = if (day.length >= 10) day.substring(8, 10) + "." + day.substring(5, 7) else day,
                        color = if (isSelected) Color.Black else Color.White,
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier
                            .background(if (isSelected) Color.White else CardBg, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        val lessons = week.lessons.filter { it.dateLabel == selectedDay }
        if (lessons.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Уроков в этот день нет", color = Dim)
            }
            return
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(lessons, key = { it.id }) { lesson ->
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
                        Spacer(Modifier.height(0.dp))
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
        }
    }
}

@Composable
private fun MarksTab(week: FederalWeek) {
    val bySubject = week.marks.groupBy { it.subject }.toSortedMap()
    if (bySubject.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Оценок нет", color = Dim)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(bySubject.entries.toList(), key = { it.key }) { entry ->
            val values = entry.value.map { it.value }
            val numeric = values.mapNotNull { it.trim().replace(',', '.').toDoubleOrNull() }
            val avg = if (numeric.isNotEmpty()) numeric.sum() / numeric.size else null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardBg, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.key,
                        color = Color.White,
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = values.joinToString(", "),
                        color = Dim,
                        style = TextStyle(fontSize = 13.sp),
                    )
                }
                if (avg != null) {
                    Text(
                        text = String.format(java.util.Locale.US, "%.2f", avg),
                        color = if (avg >= 4.5) Color.White else if (avg >= 3.5) Color(0xFFBBBBBB) else Accent,
                        style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeworkTab(week: FederalWeek) {
    if (week.homeworks.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Домашних заданий нет", color = Dim)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("< Назад", color = Color.White)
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
            modifier = Modifier.padding(horizontal = 16.dp)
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
                        settings.useWideViewport = true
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
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black,
            ),
        ) {
            Text("Я вошёл — применить сессию")
        }
    }
}
