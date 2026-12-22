package org.bxkr.octodiary.watch

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.R
import org.bxkr.octodiary.baseEnqueue
import org.bxkr.octodiary.components.TokenLogin
import org.bxkr.octodiary.modalDialogContentLive
import org.bxkr.octodiary.modalDialogStateLive
import org.bxkr.octodiary.network.MySchoolLoginService
import org.bxkr.octodiary.network.NetworkService
import org.bxkr.octodiary.network.interfaces.SecondaryAPI
import org.bxkr.octodiary.sanitizeHttpHeaderToken
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LumMood
import org.bxkr.octodiary.ui.cosmic.MascotLum

@Composable
fun WatchLoginScreen(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val metrics = LocalAdaptiveMetrics.current
    val showMascot = LocalAppCustomization.current.showMascot
    var selectedDiary by remember { mutableStateOf(Diary.MySchool) }
    var showPairing by remember { mutableStateOf(false) }
    val hasWebView = remember(context) { context.hasWatchWebView() }
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .watchRotaryScroll(scrollState, enabled = !showPairing)
                .verticalScroll(scrollState)
                .padding(
                    top = metrics.roundTopPadding,
                    bottom = metrics.roundBottomPadding,
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showMascot) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0D0D0D))
                        .border(1.dp, Color(0xFF282828), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    MascotLum(mood = LumMood.IDLE, size = 32.dp)
                }
            }

            Text(
                text = "MySchool Watch",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            // Compact platform switcher pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF101010))
                    .border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(50))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Diary.values().forEach { diary ->
                    val active = diary == selectedDiary
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) Color.White else Color.Transparent)
                            .clickable { selectedDiary = diary }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (diary == Diary.MySchool) "Моя Школа" else "МЭШ",
                            color = if (active) Color.Black else Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            // Primary recommended action on Xiaomi Watch 2: LAN Wi-Fi pairing
            WatchActionPill(
                label = "Вход по Wi-Fi",
                sublabel = "С телефона или ПК в 1 клик",
                icon = Icons.Rounded.Wifi,
                primary = true,
                onClick = { showPairing = true }
            )

            WatchActionPill(
                label = "Ввести токен",
                sublabel = "Bearer JWT вручную",
                icon = Icons.Rounded.Key,
                primary = false,
                onClick = {
                    modalDialogContentLive.value = { TokenLogin() }
                    modalDialogStateLive.postValue(true)
                }
            )

            WatchActionPill(
                label = "Браузер часов",
                sublabel = if (hasWebView) "Госуслуги на часах" else "WebView отсутствует",
                icon = Icons.Rounded.Language,
                primary = false,
                dimmed = !hasWebView,
                onClick = {
                    if (!hasWebView) {
                        Toast.makeText(
                            context,
                            "На часах нет WebView. Используйте «Вход по Wi-Fi».",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        runCatching {
                            selectedDiary.primaryLogInFunction(context)
                        }.onFailure {
                            Toast.makeText(
                                context,
                                "Не удалось открыть браузер на часах. Используйте «Вход по Wi-Fi».",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )

            WatchActionPill(
                label = stringResource(R.string.demo_mode),
                sublabel = "Тестовые данные без входа",
                icon = Icons.Rounded.PlayArrow,
                primary = false,
                onClick = {
                    MySchoolLoginService.logInWithPassword(
                        context = context,
                        demo = true,
                        demoDiary = selectedDiary
                    )
                }
            )
        }

        if (showPairing) {
            WatchPairingDialog(
                initialDiary = selectedDiary,
                onDismiss = { showPairing = false }
            )
        }
    }
}

@Composable
private fun WatchActionPill(
    label: String,
    sublabel: String,
    icon: ImageVector,
    primary: Boolean,
    dimmed: Boolean = false,
    onClick: () -> Unit,
) {
    val bg = if (primary) Color.White else Color(0xFF101010)
    val fg = if (primary) Color.Black else Color.White.copy(alpha = if (dimmed) 0.45f else 1f)
    val border = if (primary) Color.White else Color(0xFF2A2A2A)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = fg,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sublabel,
                color = fg.copy(alpha = 0.65f),
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun WatchPairingDialog(
    initialDiary: Diary,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val scrollState = rememberScrollState()
    val metrics = LocalAdaptiveMetrics.current

    var restartKey by remember { mutableIntStateOf(0) }
    var serverIp by remember { mutableStateOf<String?>(null) }
    var serverPort by remember { mutableIntStateOf(8788) }
    var isListening by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Запуск локального сервера...") }
    var clientNote by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isExchanging by remember { mutableStateOf(false) }
    var retryableAuthCode by remember { mutableStateOf<WatchPairingSubmission.AuthCode?>(null) }

    val server = remember(restartKey) { WatchPairingServer() }

    // Keep Xiaomi Watch 2 screen awake during Wi-Fi pairing so the radio stays online
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = previous
        }
    }

    fun exchangeAuthCode(submission: WatchPairingSubmission.AuthCode) {
        isExchanging = true
        errorText = null
        retryableAuthCode = submission
        statusText = "Обмен кода Госуслуг..."
        val stateToUse = submission.state ?: server.stateGuid
        NetworkService.secondaryApi(SecondaryAPI.getBaseUrl(submission.diary))
            .esiaExchangeToken(code = submission.code, state = stateToUse)
            .baseEnqueue(
                errorFunction = { body, code, _ ->
                    val detail = runCatching { body.string() }.getOrDefault("")
                    mainHandler.post {
                        isExchanging = false
                        errorText = "Ошибка обмена (HTTP $code) ${detail.take(64)}".trim()
                        statusText = "Нажмите Повторить или отправьте токен снова"
                    }
                },
                noConnectionFunction = { t, _ ->
                    mainHandler.post {
                        isExchanging = false
                        errorText = t.message ?: "Нет подключения к сети"
                        statusText = "Проверьте интернет и нажмите Повторить"
                    }
                }
            ) { exchange ->
                val jwt = sanitizeHttpHeaderToken(exchange.token)
                mainHandler.post {
                    isExchanging = false
                    if (jwt.isBlank()) {
                        errorText = "Сервер вернул пустой токен"
                    } else {
                        retryableAuthCode = null
                        server.stop()
                        MySchoolLoginService.saveDirectTokenAndOpen(
                            context = context,
                            token = jwt,
                            diary = submission.diary
                        )
                        onDismiss()
                    }
                }
            }
    }

    BackHandler {
        server.stop()
        onDismiss()
    }

    DisposableEffect(server) {
        server.start(
            scope = scope,
            selectedDiary = { initialDiary },
            onStarted = { ip, port ->
                mainHandler.post {
                    serverIp = ip
                    serverPort = port
                    isListening = ip != null
                    errorText = null
                    statusText = if (ip != null) {
                        "Ожидание телефона или ПК в Wi-Fi"
                    } else {
                        "Включите Wi-Fi на часах и нажмите Обновить"
                    }
                }
            },
            onError = { err ->
                mainHandler.post {
                    isListening = false
                    errorText = err
                    statusText = "Локальный сервер не запущен"
                }
            },
            onPaired = { submission ->
                mainHandler.post {
                    when (submission) {
                        is WatchPairingSubmission.DirectToken -> {
                            retryableAuthCode = null
                            server.stop()
                            MySchoolLoginService.saveDirectTokenAndOpen(
                                context = context,
                                token = submission.token,
                                diary = submission.diary
                            )
                            onDismiss()
                        }
                        is WatchPairingSubmission.AuthCode -> {
                            exchangeAuthCode(submission)
                        }
                        is WatchPairingSubmission.Invalid -> {
                            errorText = submission.message
                        }
                    }
                }
            },
            onClientEvent = { note ->
                mainHandler.post {
                    clientNote = note
                }
            }
        )
        onDispose {
            server.stop()
        }
    }

    WatchFullScreenModal(
        title = "Wi-Fi вход",
        showBezelTicks = true,
        onDismiss = {
            server.stop()
            onDismiss()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .watchRotaryScroll(scrollState)
                .verticalScroll(scrollState)
                .padding(
                    PaddingValues(
                        top = metrics.roundTopPadding + 8.dp,
                        bottom = metrics.roundBottomPadding,
                        start = 16.dp,
                        end = 16.dp
                    )
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Live status indicator row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val dotColor = when {
                    errorText != null || !isListening -> Color(0xFFE55353)
                    else -> Color.White
                }
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = when {
                        isExchanging -> "ОБМЕН ТОКЕНА"
                        errorText != null -> "ОШИБКА"
                        isListening -> "WIFI ГОТОВ · PIN"
                        else -> "НЕТ WIFI"
                    },
                    color = if (errorText != null || !isListening) Color(0xFFE55353) else Color.White.copy(alpha = 0.70f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.8.sp
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF101010))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 18.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = server.pin.toCharArray().joinToString(" "),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            if (serverIp != null) {
                Text(
                    text = "http://$serverIp:$serverPort",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (serverPort != 8788) {
                    Text(
                        text = "Укажите порт :$serverPort вручную",
                        color = Color.White.copy(alpha = 0.56f),
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (isExchanging) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
            }

            Text(
                text = clientNote ?: statusText,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                lineHeight = 13.sp
            )

            errorText?.let { err ->
                Text(
                    text = err,
                    color = Color(0xFFE55353),
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 13.sp
                )
            }

            val pendingRetry = retryableAuthCode
            if (pendingRetry != null && !isExchanging) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .clickable { exchangeAuthCode(pendingRetry) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Повторить обмен",
                        color = Color.Black,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF141414))
                    .border(1.dp, Color(0xFF303030), RoundedCornerShape(50))
                    .clickable {
                        clientNote = null
                        errorText = null
                        retryableAuthCode = null
                        scope.launch {
                            withContext(Dispatchers.IO) { server.stop() }
                            restartKey += 1
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (serverIp == null) "Повторить" else "Обновить IP",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
