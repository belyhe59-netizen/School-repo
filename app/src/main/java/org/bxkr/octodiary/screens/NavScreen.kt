package org.bxkr.octodiary.screens

import org.bxkr.octodiary.PinSecurity
import org.bxkr.octodiary.saveSync

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricPrompt.AuthenticationCallback
import androidx.biometric.BiometricPrompt.AuthenticationResult
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.google.gson.Gson
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.DiaryCacheManager
import org.bxkr.octodiary.LocalActivity
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.NavSection
import org.bxkr.octodiary.R
import org.bxkr.octodiary.Screen
import org.bxkr.octodiary.UpdateReceiver
import org.bxkr.octodiary.security.SecureTokenStore
import org.bxkr.octodiary.work.DiarySyncWorker
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.audio.rememberSoundPlayer
import org.bxkr.octodiary.authPrefs
import org.bxkr.octodiary.cachePrefs
import org.bxkr.octodiary.components.ErrorMessage
import org.bxkr.octodiary.get
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.logOut
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.navControllerLive
import org.bxkr.octodiary.notificationPrefs
import org.bxkr.octodiary.sanitizeHttpHeaderToken
import org.bxkr.octodiary.save
import org.bxkr.octodiary.screenLive
import org.bxkr.octodiary.sumLists
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.cosmic.LumMood
import org.bxkr.octodiary.ui.cosmic.MascotLum
import org.bxkr.octodiary.ui.cosmic.NothingLoadingScreen
import org.bxkr.octodiary.ui.theme.OctoDiaryTheme
import org.bxkr.octodiary.watch.watchRotaryScroll
import java.util.Collections

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavScreen(modifier: Modifier, pinFinished: MutableState<Boolean>) {
    with(LocalContext.current) {
        val initialPin = remember { mutableStateOf(emptyList<Int>()) }
        val secondPin = remember { mutableStateOf(emptyList<Int>()) }
        val navController by navControllerLive.observeAsState()

        LaunchedEffect(initialPin.value, secondPin.value) {
            if (initialPin.value.size == 4 && secondPin.value.size == 4) {
                if (initialPin.value == secondPin.value) {
                    pinFinished.value = true
                    mainPrefs.saveSync(
                        "has_pin" to true,
                        "first_launch" to false
                    )
                    PinSecurity.savePin(mainPrefs, secondPin.value.joinToString(""))
                } else {
                    initialPin.value = emptyList()
                    secondPin.value = emptyList()
                    pinFinished.value = false
                }
            }
        }

        Surface(modifier.fillMaxSize(), color = Color.Transparent) {
            if (mainPrefs.get<Boolean>("has_pin") != true || pinFinished.value) {
                val rawToken = SecureTokenStore.getSecret(this, SecureTokenStore.KEY_ACCESS_TOKEN)
                val savedToken = sanitizeHttpHeaderToken(rawToken)
                val savedSubsystem = authPrefs.get<Int>("subsystem")
                if (savedToken.isBlank() || savedSubsystem == null || savedSubsystem !in Diary.values().indices) {
                    LaunchedEffect(Unit) {
                        screenLive.postValue(Screen.Login)
                    }
                } else {
                    val diary = Diary.values()[savedSubsystem]
                remember(diary, savedToken) {
                    DataService.configureSession(diary, savedToken)
                    true
                }

                val activity = LocalActivity.current
                val isLoaded = DataService.loadedEverything.value
                val loadError = DataService.loadError.value
                val refreshGeneration = DataService.refreshGeneration.value
                val isDataRefreshing = DataService.isRefreshing.value
                var duringRefresh by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(isLoaded) {
                    if (isLoaded) {
                        activity.registerNotifier()
                        duringRefresh = false
                    }
                }

                LaunchedEffect(loadError, isLoaded) {
                    if (isLoaded && !loadError.isNullOrBlank()) {
                        val host = org.bxkr.octodiary.snackbarHostStateLive.value
                        if (host != null) {
                            val res = host.showSnackbar(
                                message = loadError,
                                actionLabel = if (
                                    loadError.contains("401") ||
                                    loadError.contains("войти заново", ignoreCase = true) ||
                                    loadError.contains("войдите заново", ignoreCase = true)
                                ) "Войти" else null
                            )
                            if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                activity.logOut("Token expired (HTTP 401)")
                            }
                        }
                        DataService.loadError.value = null
                    }
                }

                if (isLoaded || duringRefresh) {
                    val refreshState = rememberPullToRefreshState()
                    LaunchedEffect(refreshState.isRefreshing) {
                        if (refreshState.isRefreshing && !duringRefresh) {
                            if (!isDemo) {
                                duringRefresh = true
                                DataService.loadingStarted = false
                                DataService.updateAll(activity)
                            } else {
                                refreshState.endRefresh()
                            }
                        }
                    }
                    LaunchedEffect(refreshGeneration, isDataRefreshing, loadError) {
                        if (!isDataRefreshing) {
                            refreshState.endRefresh()
                            duringRefresh = false
                        }
                    }

                    navController?.let { controller ->
                        NavHost(
                            navController = controller,
                            startDestination = NavSection.Daybook.route,
                            enterTransition = {
                                fadeIn(animationSpec = tween(220)) +
                                    scaleIn(initialScale = 0.96f, animationSpec = tween(220))
                            },
                            exitTransition = {
                                fadeOut(animationSpec = tween(160)) +
                                    scaleOut(targetScale = 0.98f, animationSpec = tween(160))
                            },
                            popEnterTransition = {
                                fadeIn(animationSpec = tween(220)) +
                                    scaleIn(initialScale = 0.96f, animationSpec = tween(220))
                            },
                            popExitTransition = {
                                fadeOut(animationSpec = tween(160)) +
                                    scaleOut(targetScale = 0.98f, animationSpec = tween(160))
                            }
                        ) {
                            NavSection.values().forEach { section ->
                                composable(section.route) {
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .nestedScroll(refreshState.nestedScrollConnection)
                                    ) {
                                        section.composable()
                                        PullToRefreshContainer(
                                            state = refreshState,
                                            modifier = Modifier.align(Alignment.TopCenter)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    var progress by remember { mutableFloatStateOf(0f) }
                    val progressAnimated by animateFloatAsState(
                        progress, tween(200), label = "progress_anim"
                    )
                    val coroutineScope = rememberCoroutineScope()
                    val gson = remember { Gson() }

                    LaunchedEffect(Unit) {
                        DataService.onSingleItemInUpdateAllLoadedHandler = { name, progressParam ->
                            coroutineScope.launch {
                                progress = progressParam
                            }
                            DiaryCacheManager.saveField(cachePrefs, DataService, name, gson)
                        }
                        DataService.tokenExpirationHandler = {
                            DataService.loadingStarted = false
                            DataService.loadError.value = "Сессия отклонена сервером (HTTP 401). Попробуйте повторить загрузку или войдите заново."
                        }

                        if (!DataService.loadingStarted) {
                            val cacheAge = cachePrefs.get<Long>("age")
                            val cacheValid = cacheAge != null && (System.currentTimeMillis() - cacheAge) < 86400000L
                            if (isDemo) {
                                DataService.subsystem = Diary.MES
                                DataService.run { loadDemoCache() }
                                DataService.loadedEverything.value = true
                            } else if (cacheValid && DataService.loadFromCache { cachePrefs.get<String>(it) ?: "" }) {
                                DataService.loadingStarted = true
                                DataService.loadedEverything.value = true
                            } else {
                                DataService.updateAll(activity)
                            }
                        }
                    }

                    // Offline-first fallback: if network failed but ANY cache exists, open offline automatically
                    LaunchedEffect(loadError) {
                        if (loadError != null && !DataService.loadedEverything.value && !isDemo) {
                            if (DataService.loadFromCache { cachePrefs.get<String>(it) ?: "" }) {
                                DataService.loadError.value = null
                                DataService.loadedEverything.value = true
                            }
                        }
                    }

                    val errMetrics = LocalAdaptiveMetrics.current
                    if (loadError != null) {
                        val errScroll = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (errMetrics.isWatch) Modifier.watchRotaryScroll(errScroll) else Modifier)
                                .verticalScroll(errScroll)
                                .padding(
                                    top = if (errMetrics.isWatch) errMetrics.roundTopPadding else 16.dp,
                                    bottom = if (errMetrics.isWatch) errMetrics.roundBottomPadding else 16.dp,
                                    start = if (errMetrics.isWatch) 14.dp else 16.dp,
                                    end = if (errMetrics.isWatch) 14.dp else 16.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            ErrorMessage(errorText = loadError)
                            Spacer(Modifier.height(if (errMetrics.isWatch) 6.dp else 12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(if (errMetrics.isWatch) 8.dp else 12.dp)) {
                                LiquidGlassPill(
                                    selected = true,
                                    contentPadding = if (errMetrics.isWatch) PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    else PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    onClick = {
                                        DataService.loadError.value = null
                                        DataService.loadingStarted = false
                                        DataService.updateAll(activity)
                                    }
                                ) {
                                    Text(
                                        stringResource(R.string.try_again),
                                        style = if (errMetrics.isWatch) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge
                                    )
                                }
                                LiquidGlassPill(
                                    contentPadding = if (errMetrics.isWatch) PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    else PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    onClick = {
                                        activity.logOut("User cancelled after load error")
                                    }
                                ) {
                                    Text(
                                        stringResource(R.string.log_out),
                                        style = if (errMetrics.isWatch) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            NothingLoadingScreen(progress = progressAnimated)
                        }
                    }
                }
                }
            } else if (mainPrefs.get<Boolean>("has_pin") == true && !pinFinished.value) {
                EnterPinDialog(pinFinished = pinFinished)
            }
            if ((mainPrefs.get<Boolean>("first_launch") == true) && !pinFinished.value) {
                SetPinDialog(
                    pinFinished = pinFinished, initialPin = initialPin, secondPin = secondPin
                )
            }
        }
    }
}

fun FragmentActivity.registerNotifier() {
    runCatching {
        val context = this
        val netCfg = org.bxkr.octodiary.CustomizationPrefs.state(context).value.network
        val enabled = (notificationPrefs.get<Boolean>("enabled") ?: true) && netCfg.bgSyncEnabled
        // Always cancel legacy AlarmManager schedule in favor of WorkManager
        runCatching {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, UpdateReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (alarmManager != null && pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
        if (!enabled || context.isDemo) {
            DiarySyncWorker.cancel(context)
            return
        }
        val child = DataService.currentChildOrNull()
        val savedStudentId = notificationPrefs.get<Long>("student_id")
        if (child != null && savedStudentId != child.studentId && DataService.hasMarksSubject) {
            notificationPrefs.save(
                "student_id" to child.studentId,
                "mark_ids" to Gson().toJson(sumLists(
                    DataService.marksSubject.map { it.currentPeriod?.marks?.map { m -> m.id }.orEmpty() }
                )),
                "total_count" to 0
            )
        }
        DiarySyncWorker.schedule(context, netCfg.bgSyncIntervalMinutes)
    }
}

@Composable
fun EnterPinDialog(
    pinFinished: MutableState<Boolean>,
) {
    val currentPin = remember { mutableStateOf(emptyList<Int>()) }
    var wrongAttempts by remember { mutableIntStateOf(0) }
    var lockoutSeconds by remember { mutableIntStateOf(0) }
    var showErrorFlash by remember { mutableStateOf(false) }
    val fpShown = remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000L)
            lockoutSeconds--
        }
    }

    LaunchedEffect(currentPin.value) {
        if (currentPin.value.size == 4) {
            if (lockoutSeconds > 0) {
                currentPin.value = emptyList()
                return@LaunchedEffect
            }
            if (PinSecurity.verifyPin(context.mainPrefs, currentPin.value.joinToString(""))) {
                pinFinished.value = true
            } else {
                showErrorFlash = true
                wrongAttempts++
                if (wrongAttempts >= 5) {
                    lockoutSeconds = 30
                    wrongAttempts = 0
                }
                delay(280L)
                currentPin.value = emptyList()
                showErrorFlash = false
            }
        }
    }

    Dialog(
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        ),
        onDismissRequest = { }
    ) {
        val watchMetrics = LocalAdaptiveMetrics.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(
                    horizontal = if (watchMetrics.isWatch) 12.dp else 20.dp,
                    vertical = if (watchMetrics.isWatch) 6.dp else 12.dp
                )
        ) {
            val activity = LocalActivity.current
            LiquidGlassPill(
                modifier = Modifier.align(if (watchMetrics.isWatch) Alignment.TopCenter else Alignment.TopEnd),
                contentPadding = if (watchMetrics.isWatch) PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                else PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                onClick = { activity.logOut("Passcode is forgotten") }
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Logout,
                    stringResource(id = R.string.log_out),
                    Modifier.size(if (watchMetrics.isWatch) 12.dp else 16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    stringResource(id = R.string.log_out),
                    style = if (watchMetrics.isWatch) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
                )
            }

            PinScreen(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
                into = currentPin,
                title = when {
                    lockoutSeconds > 0 -> "Повторите через $lockoutSeconds сек"
                    showErrorFlash -> "Неверный код"
                    else -> "Введите код-пароль"
                },
                isError = showErrorFlash || lockoutSeconds > 0,
                errorTrigger = wrongAttempts,
                fp = true,
                fpShown = fpShown,
                onBiometricSuccess = { pinFinished.value = true }
            )
        }
    }
}

@Composable
fun SetPinDialog(
    pinFinished: MutableState<Boolean>,
    initialPin: MutableState<List<Int>>,
    secondPin: MutableState<List<Int>>,
    closeButtonTitle: String = stringResource(id = R.string.skip),
) {
    val context = LocalContext.current
    Dialog(
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        ),
        onDismissRequest = { pinFinished.value = true }
    ) {
        val watchMetrics = LocalAdaptiveMetrics.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(
                    horizontal = if (watchMetrics.isWatch) 12.dp else 20.dp,
                    vertical = if (watchMetrics.isWatch) 6.dp else 12.dp
                )
        ) {
            LiquidGlassPill(
                modifier = Modifier.align(if (watchMetrics.isWatch) Alignment.TopCenter else Alignment.TopEnd),
                onClick = {
                    pinFinished.value = true
                    context.mainPrefs.save(
                        "has_pin" to false, "first_launch" to false
                    )
                },
                contentPadding = if (watchMetrics.isWatch) PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                else PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Close, closeButtonTitle, Modifier.size(if (watchMetrics.isWatch) 12.dp else 16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    closeButtonTitle,
                    style = if (watchMetrics.isWatch) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
                )
            }

            val isSecondStep = initialPin.value.size >= 4
            AnimatedContent(
                targetState = isSecondStep,
                label = "pin_screen_animation",
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
            ) { second ->
                PinScreen(
                    modifier = Modifier.fillMaxWidth(),
                    into = if (second) secondPin else initialPin,
                    title = stringResource(if (second) R.string.repeat_pin else R.string.enter_new_pin),
                    fp = false
                )
            }
        }
    }
}

@Composable
fun PinScreen(
    modifier: Modifier = Modifier,
    into: MutableState<List<Int>>,
    title: String = "Введите код-пароль",
    isError: Boolean = false,
    errorTrigger: Int = 0,
    fp: Boolean = false,
    fpShown: MutableState<Boolean> = remember { mutableStateOf(false) },
    onBiometricSuccess: () -> Unit = {},
) {
    val enteredNumbers = remember { mutableStateOf(emptyList<Int>()) }
    val hapticFeedback = LocalHapticFeedback.current
    val soundPlayer = rememberSoundPlayer()
    val metrics = LocalAdaptiveMetrics.current
    val showMascot = LocalAppCustomization.current.showMascot
    val context = LocalActivity.current
    val biometricManager = BiometricManager.from(context)
    val isBiometricAvailable = (biometricManager.canAuthenticate(
        BIOMETRIC_STRONG or DEVICE_CREDENTIAL or BIOMETRIC_WEAK
    ) == BiometricManager.BIOMETRIC_SUCCESS) && (context.mainPrefs.get<Boolean>("biometric")
        ?: true)

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(errorTrigger) {
        if (errorTrigger > 0) {
            enteredNumbers.value = emptyList()
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            val pattern = listOf(-14f, 14f, -10f, 10f, -5f, 0f)
            for (x in pattern) {
                shakeOffset.animateTo(x, tween(45))
            }
        }
    }

    LaunchedEffect(enteredNumbers.value) {
        if (enteredNumbers.value.size >= 4) {
            into.value = enteredNumbers.value.take(4)
        }
    }

    LaunchedEffect(fp) {
        if (fp && !fpShown.value && context.mainPrefs.get<String>("pin") != null) {
            fpShown.value = true
            if (isBiometricAvailable) {
                biometricAuth(context, onBiometricSuccess)
            }
        }
    }

    val keySize = metrics.pinKeySize
    val keyGap = when {
        metrics.isWatch -> 4.dp
        metrics.tier == org.bxkr.octodiary.ui.adaptive.ScreenSizeTier.COMPACT_SMALL -> 10.dp
        else -> 14.dp
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(top = if (metrics.isWatch) 26.dp else 0.dp, bottom = if (metrics.isWatch) 10.dp else 0.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showMascot && !metrics.isWatch) {
            MascotLum(
                mood = LumMood.LOCKED,
                size = if (metrics.tier == org.bxkr.octodiary.ui.adaptive.ScreenSizeTier.COMPACT_SMALL) 44.dp else 54.dp
            )
            Spacer(Modifier.height(10.dp))
        }

        Text(
            text = title,
            style = if (metrics.isWatch) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = if (isError) Color(0xFFE55353) else Color.White
        )

        Row(
            modifier = Modifier
                .padding(vertical = if (metrics.isWatch) 8.dp else 22.dp)
                .graphicsLayer { translationX = shakeOffset.value },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (metrics.isWatch) 10.dp else 14.dp)
        ) {
            (0..3).forEach { dotIdx ->
                val filled = enteredNumbers.value.size > dotIdx
                val dotScale by animateFloatAsState(
                    targetValue = if (filled) 1.22f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                    label = "pin_dot"
                )
                Box(
                    Modifier
                        .size(if (metrics.isWatch) 7.dp else 10.dp)
                        .graphicsLayer {
                            scaleX = dotScale
                            scaleY = dotScale
                        }
                        .clip(CircleShape)
                        .background(
                            when {
                                isError -> Color(0xFFE55353)
                                filled -> Color.White
                                else -> Color.Transparent
                            }
                        )
                        .border(
                            1.dp,
                            when {
                                isError -> Color(0xFFE55353)
                                filled -> Color.White
                                else -> Color(0xFF333333)
                            },
                            CircleShape
                        )
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(keyGap)
        ) {
            (0..9).toList().also { Collections.rotate(it, -1) }.chunked(3).forEach { triplet ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(keyGap + 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (triplet[0] == 0 && isBiometricAvailable && fp) {
                        Box(
                            modifier = Modifier
                                .size(keySize)
                                .clip(CircleShape)
                                .clickable {
                                    soundPlayer.play(CosmicSound.CosmicChime)
                                    biometricAuth(context, onBiometricSuccess)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Fingerprint,
                                stringResource(R.string.fingerprint),
                                tint = Color(0xFFA3A3A3),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    } else if (triplet[0] == 0) {
                        Spacer(Modifier.size(keySize))
                    }
                    triplet.forEach {
                        PinKeyboardButton(it, enteredNumbers, keySize)
                    }
                    if (triplet[0] == 0) {
                        Box(
                            modifier = Modifier
                                .size(keySize)
                                .clip(CircleShape)
                                .clickable {
                                    removeNumber(enteredNumbers)
                                    soundPlayer.play(CosmicSound.SoftTap)
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Backspace,
                                stringResource(R.string.cancel),
                                tint = Color(0xFFA3A3A3),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PinKeyboardButton(
    number: Int,
    enteredNumbers: MutableState<List<Int>>,
    keySize: androidx.compose.ui.unit.Dp = 66.dp,
) {
    val soundPlayer = rememberSoundPlayer()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "pin_key_press"
    )
    Box(
        Modifier
            .size(keySize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (pressed) Color(0xFF222222) else Color(0xFF0F0F0F))
            .border(1.dp, if (pressed) Color(0xFF555555) else Color(0xFF262626), CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enteredNumbers.value.size < 4
            ) {
                val nextPitch = 0.86f + enteredNumbers.value.size * 0.09f
                soundPlayer.play(CosmicSound.WaterDrop, pitchOverride = nextPitch)
                clickNumber(number, enteredNumbers)
            }
            .alpha(if (enteredNumbers.value.size >= 4) 0.35f else 1f),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = number.toString(),
            style = (if (keySize < 44.dp) MaterialTheme.typography.labelLarge else MaterialTheme.typography.headlineSmall)
                .copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = Color.White
        )
    }
}

fun clickNumber(number: Int, enteredNumbers: MutableState<List<Int>>) {
    enteredNumbers.value += listOf(number)
}

fun removeNumber(enteredNumbers: MutableState<List<Int>>) {
    if (enteredNumbers.value.isNotEmpty()) {
        enteredNumbers.value = enteredNumbers.value.subList(0, enteredNumbers.value.lastIndex)
    }
}

fun biometricAuth(context: FragmentActivity, onSuccess: () -> Unit) {
    with(context) {
        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt =
            BiometricPrompt(this, executor, object : AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }
            })
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.fingerprint))
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL or BIOMETRIC_WEAK)
            .build()
        biometricPrompt.authenticate(promptInfo)
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_NO, locale = "ru")
@Composable
fun PinDialogPreview() {
    OctoDiaryTheme {
        Surface(Modifier.fillMaxSize()) {
            SetPinDialog(
                remember { mutableStateOf(false) },
                remember { mutableStateOf(emptyList()) },
                remember { mutableStateOf(emptyList()) }
            )
        }
    }
}
