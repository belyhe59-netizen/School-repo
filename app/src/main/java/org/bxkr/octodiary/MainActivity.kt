package org.bxkr.octodiary

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.audio.OrganicSoundEngine
import org.bxkr.octodiary.audio.rememberSoundPlayer
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.adaptive.ProvideAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.CosmicWaterBackdrop
import org.bxkr.octodiary.ui.cosmic.DraggableLiquidGlassBar
import org.bxkr.octodiary.ui.cosmic.ElementEditInspectorOverlay
import org.bxkr.octodiary.ui.cosmic.ElementEditState
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassIconButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassSurface
import org.bxkr.octodiary.ui.cosmic.LocalElementEditState
import org.bxkr.octodiary.ui.cosmic.LumMood
import org.bxkr.octodiary.ui.cosmic.MascotLum
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.ui.cosmic.ProvideGravityChaos
import org.bxkr.octodiary.ui.cosmic.ProvideGyroscopeTilt
import org.bxkr.octodiary.ui.cosmic.WeatherOverlay
import org.bxkr.octodiary.ui.cosmic.chaosDetachable
import org.bxkr.octodiary.ui.cosmic.editableElement
import org.bxkr.octodiary.components.tourTarget
import org.bxkr.octodiary.components.settings.requestOpenElementEditorLive
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow
import androidx.core.app.ActivityCompat
import androidx.core.graphics.scale
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.MutableLiveData
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import org.bxkr.octodiary.components.AuthWebViewDialog
import org.bxkr.octodiary.components.AuthWebViewRequest
import org.bxkr.octodiary.components.OnboardingGuideOverlay
import org.bxkr.octodiary.components.PREF_ONBOARDING_DONE
import org.bxkr.octodiary.components.ProfileChooser
import org.bxkr.octodiary.components.SettingsDialog
import org.bxkr.octodiary.components.TokenLogin
import org.bxkr.octodiary.components.UpdateDialog
import org.bxkr.octodiary.components.shouldShowOnboardingGuide
import org.bxkr.octodiary.components.showOnboardingGuideLive
import org.bxkr.octodiary.components.settings.About
import org.bxkr.octodiary.network.MySchoolLoginService
import org.bxkr.octodiary.screens.AuthCallbackPayload
import org.bxkr.octodiary.screens.CallbackScreen
import org.bxkr.octodiary.screens.CallbackType
import org.bxkr.octodiary.screens.LoginScreen
import org.bxkr.octodiary.screens.NavScreen
import org.bxkr.octodiary.screens.navsections.daybook.AddPersonalEventDialog
import org.bxkr.octodiary.screens.navsections.daybook.DayChooser
import org.bxkr.octodiary.screens.navsections.profile.avatarLoadingLive
import org.bxkr.octodiary.screens.navsections.profile.avatarTriggerLive
import org.bxkr.octodiary.ui.theme.CustomColorScheme
import org.bxkr.octodiary.ui.theme.OctoDiaryTheme
import org.bxkr.octodiary.updater.AppUpdater
import org.bxkr.octodiary.watch.WatchBezelTicksOverlay
import org.bxkr.octodiary.watch.WatchBottomArcDock
import org.bxkr.octodiary.watch.WatchFullScreenModal
import org.bxkr.octodiary.watch.WatchQuickToolsModal
import org.bxkr.octodiary.watch.WatchTopArcHeader
import org.bxkr.octodiary.watch.resolveDiaryParam
import org.bxkr.octodiary.watch.watchRotaryScroll
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

val modalBottomSheetStateLive = MutableLiveData(false)
val modalBottomSheetContentLive = MutableLiveData<@Composable () -> Unit> {}
val snackbarHostStateLive = MutableLiveData(SnackbarHostState())
val navControllerLive = MutableLiveData<NavHostController?>(null)
val showFilterLive = MutableLiveData(false)
val contentDependentActionLive = MutableLiveData<@Composable () -> Unit> {}
val contentDependentActionIconLive = MutableLiveData(Icons.Rounded.FilterAlt)
val screenLive = MutableLiveData<Screen>()
val modalDialogStateLive = MutableLiveData(false)
val modalDialogContentLive = MutableLiveData<@Composable () -> Unit> {}
val modalDialogCloseListenerLive = MutableLiveData<() -> Unit> {}
val darkThemeLive = MutableLiveData<Boolean?>(null)
val colorSchemeLive = MutableLiveData(-1)
val launchUrlLive = MutableLiveData<Uri?>(null)
val launchPickerLive = MutableLiveData<() -> Unit>({})
val webViewDialogLive = MutableLiveData<(@Composable () -> Unit)?>(null)
val authWebViewRequestLive = MutableLiveData<AuthWebViewRequest?>(null)
val pendingCallbackLive = MutableLiveData<AuthCallbackPayload?>(null)
val requestNotificationPermissionLive = MutableLiveData<() -> Unit>({})

val LocalActivity = staticCompositionLocalOf<FragmentActivity> {
    error("No LocalActivity provided!")
}

class MainActivity : FragmentActivity() {
    private fun createNotificationChannel() {
        runCatching {
            val name = getString(R.string.data_update_channel_name)
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel("data_update", name, importance)
            val notificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun handleWatchDeepLink(incoming: android.content.Intent?) {
        val data = incoming?.data ?: return
        if (!data.scheme.equals("myschoolwatch", ignoreCase = true) ||
            !data.host.equals("auth", ignoreCase = true)
        ) {
            return
        }
        val rawToken = data.getQueryParameter("token")
            ?: data.getQueryParameter("access_token")
        val cleanToken = sanitizeHttpHeaderToken(rawToken)
        if (cleanToken.isNotBlank() && isLikelyJwt(cleanToken)) {
            val diary = resolveDiaryParam(data.getQueryParameter("diary"))
            MySchoolLoginService.saveDirectTokenAndOpen(
                context = this,
                token = cleanToken,
                diary = diary
            )
            Toast.makeText(this, "Вход на часах выполнен", Toast.LENGTH_SHORT).show()
            incoming.data = null
        } else {
            Toast.makeText(this, "Некорректный токен в ссылке", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWatchDeepLink(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashGuard.install(applicationContext)
        super.onCreate(savedInstanceState)
        handleWatchDeepLink(intent)
        org.bxkr.octodiary.network.NetworkService.applyNetworkConfig(
            CustomizationPrefs.state(this).value.network
        )
        org.bxkr.octodiary.domain.FocusTimerController.hydrate(this)
        OrganicSoundEngine.init(this)
        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        requestNotificationPermissionLive.postValue {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }

        val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) {
                avatarLoadingLive.postValue(false)
                return@registerForActivityResult
            }
            lifecycleScope.launch(Dispatchers.IO) {
                val childGuid = if (DataService.hasProfile) {
                    DataService.profile.children.getOrNull(DataService.currentProfile)?.contingentGuid
                } else null
                if (childGuid == null) {
                    withContext(Dispatchers.Main) {
                        avatarLoadingLive.postValue(false)
                        Toast.makeText(this@MainActivity, getString(R.string.error_occurred), Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                val decoded = runCatching {
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
                    val rawMax = max(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
                    var sample = 1
                    while (rawMax / sample > 400) sample *= 2
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                }.getOrNull()

                if (decoded == null || decoded.width <= 0 || decoded.height <= 0) {
                    withContext(Dispatchers.Main) {
                        avatarLoadingLive.postValue(false)
                        Toast.makeText(this@MainActivity, getString(R.string.error_occurred), Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                val maxDim = max(decoded.width, decoded.height)
                val scaleFactor = 200f / maxDim.toFloat()
                val targetW = max(1, (decoded.width * scaleFactor).roundToInt())
                val targetH = max(1, (decoded.height * scaleFactor).roundToInt())

                val scaled = decoded.scale(targetW, targetH)
                val byteOutputStream = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 100, byteOutputStream)
                if (scaled !== decoded) scaled.recycle()
                decoded.recycle()

                val fileName = resolveFileName(uri) ?: "avatar.png"
                val requestFile = RequestBody.create(
                    MediaType.parse("image/png"),
                    byteOutputStream.toByteArray()
                )
                val part = MultipartBody.Part.createFormData("file", fileName, requestFile)

                val upload = {
                    DataService.secondaryApi.uploadAvatar(
                        "Bearer ${DataService.token}",
                        childGuid,
                        part
                    ).baseEnqueueOrNull(
                        errorFunction = { _, _, _ ->
                            avatarLoadingLive.postValue(false)
                            Toast.makeText(this@MainActivity, getString(R.string.error_occurred), Toast.LENGTH_SHORT).show()
                        },
                        noConnectionFunction = { _, _ ->
                            avatarLoadingLive.postValue(false)
                            Toast.makeText(this@MainActivity, getString(R.string.check_connection), Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        DataService.updateAvatars {
                            avatarLoadingLive.postValue(false)
                            modalDialogStateLive.postValue(false)
                            avatarTriggerLive.postValue(avatarTriggerLive.value?.not() ?: true)
                        }
                    }
                }

                withContext(Dispatchers.Main) {
                    DataService.run {
                        if (avatars.isNotEmpty()) {
                            secondaryApi.deleteAvatar(
                                "Bearer $token",
                                childGuid,
                                avatars.first().id.toString()
                            ).baseEnqueueOrNull(
                                errorFunction = { _, _, _ -> upload() },
                                noConnectionFunction = { _, _ ->
                                    avatarLoadingLive.postValue(false)
                                    Toast.makeText(this@MainActivity, getString(R.string.check_connection), Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                upload()
                            }
                        } else {
                            upload()
                        }
                    }
                }
            }
        }
        launchPickerLive.postValue {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        runCatching { enableEdgeToEdge() }
        setContent {
            val customization by CustomizationPrefs.state(this@MainActivity).collectAsState()
            val editState = remember { ElementEditState() }
            LaunchedEffect(customization.network) {
                org.bxkr.octodiary.network.NetworkService.applyNetworkConfig(customization.network)
            }
            CompositionLocalProvider(
                LocalActivity provides this@MainActivity,
                LocalAppCustomization provides customization,
                LocalElementEditState provides editState
            ) {
                LaunchedEffect(Unit) {
                    colorSchemeLive.value = mainPrefs.get("theme") ?: CustomColorScheme.Monochrome.ordinal
                }
                val colorSchemeIndex by colorSchemeLive.observeAsState(
                    mainPrefs.get("theme") ?: CustomColorScheme.Monochrome.ordinal
                )
                val currentScheme = when {
                    colorSchemeIndex == -1 -> CustomColorScheme.Monochrome
                    colorSchemeIndex in CustomColorScheme.values().indices -> CustomColorScheme.values()[colorSchemeIndex]
                    else -> CustomColorScheme.Monochrome
                }
                OctoDiaryTheme(
                    darkTheme = true,
                    dynamicColor = false,
                    lightScheme = currentScheme.lightColorScheme,
                    darkScheme = currentScheme.darkColorScheme,
                    glowPalette = currentScheme.glowPalette
                ) {
                    var pendingCrashLog by remember { mutableStateOf(CrashGuard.readLastCrash(this@MainActivity)) }
                    if (pendingCrashLog != null) {
                        CrashRecoveryScreen(
                            crashLog = pendingCrashLog!!,
                            onRetry = {
                                CrashGuard.clearLastCrash(this@MainActivity)
                                pendingCrashLog = null
                            },
                            onClearCacheAndRetry = {
                                CrashGuard.clearLastCrash(this@MainActivity)
                                cachePrefs.clear()
                                DataService.reset()
                                pendingCrashLog = null
                            },
                            onLogOut = {
                                CrashGuard.clearLastCrash(this@MainActivity)
                                pendingCrashLog = null
                                logOut("Crash recovery logout")
                            }
                        )
                    } else {
                        ProvideAdaptiveMetrics(profile = customization.performanceProfile) {
                            ProvideGyroscopeTilt(enabled = customization.effects.gyroscopeEnabled) {
                                ProvideGravityChaos(enabled = customization.shakeChaosEnabled) {
                                    CosmicWaterBackdrop {
                                        Box(Modifier.fillMaxSize()) {
                                            MyApp(modifier = Modifier.fillMaxSize())
                                            WeatherOverlay(config = customization.weather)
                                            ElementEditInspectorOverlay()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        launchPickerLive.postValue({})
        requestNotificationPermissionLive.postValue({})
        navControllerLive.postValue(null)
        OrganicSoundEngine.release()
        super.onDestroy()
    }

    private fun resolveFileName(uri: Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    private fun MyApp(
        modifier: Modifier = Modifier,
    ) {
        LaunchedEffect(Unit) {
            if (screenLive.value == null) {
                screenLive.value = if (authPrefs.get<Boolean>("auth") == true) {
                    Screen.MainNav
                } else {
                    Screen.Login
                }
            }
            if (mainPrefs.get<Int>("version") != BuildConfig.VERSION_CODE) {
                mainPrefs.save("version" to BuildConfig.VERSION_CODE)
            }
            if (!BuildConfig.IS_WATCH_BUILD) {
                AppUpdater.checkOnceOnStartup()
            }
        }

        val pinFinished = rememberSaveable { mutableStateOf(false) }
        val currentScreen by screenLive.observeAsState(
            if (authPrefs.get<Boolean>("auth") == true) Screen.MainNav else Screen.Login
        )
        val showBottomSheet by modalBottomSheetStateLive.observeAsState(false)
        val bottomSheetContent by modalBottomSheetContentLive.observeAsState()
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val snackbarHostState = remember { snackbarHostStateLive.value ?: SnackbarHostState() }
        val navController = rememberNavController()
        val soundPlayer = rememberSoundPlayer()
        val glow = LocalAmoledGlow.current
        LaunchedEffect(navController) {
            navControllerLive.value = navController
        }

        val contentDependentAction by contentDependentActionLive.observeAsState()
        val showDialog by modalDialogStateLive.observeAsState(false)
        val dialogContent by modalDialogContentLive.observeAsState()
        val showFilter by showFilterLive.observeAsState(false)
        val launchUrl by launchUrlLive.observeAsState()
        val webViewDialog by webViewDialogLive.observeAsState()
        val authWebViewRequest by authWebViewRequestLive.observeAsState()
        val pendingCallback by pendingCallbackLive.observeAsState()

        val context = LocalContext.current
        LaunchedEffect(launchUrl) {
            val uri = launchUrl ?: return@LaunchedEffect
            runCatching {
                CustomTabsIntent.Builder().build().launchUrl(context, uri)
            }.onFailure {
                context.openUri(uri.toString())
            }
            launchUrlLive.postValue(null)
        }

        var localLoadedState by remember { mutableStateOf(false) }
        var settingsShown by remember { mutableStateOf(false) }
        var quickSearchShown by remember { mutableStateOf(false) }
        val showOnboardingGuide by showOnboardingGuideLive.observeAsState(false)
        val openEditorReq by requestOpenElementEditorLive.observeAsState(false)
        val editState = LocalElementEditState.current
        LaunchedEffect(openEditorReq) {
            if (openEditorReq) {
                settingsShown = false
                editState.enterEditMode()
                requestOpenElementEditorLive.value = false
            }
        }
        LaunchedEffect(Unit) {
            snapshotFlow { DataService.loadedEverything.value }.onEach { localLoadedState = it }
                .launchIn(this)
        }
        LaunchedEffect(currentScreen, localLoadedState) {
            val alreadyDone = mainPrefs.get<Boolean>(PREF_ONBOARDING_DONE) == true
            if (shouldShowOnboardingGuide(
                    isLoggedIn = currentScreen == Screen.MainNav,
                    isLoaded = localLoadedState,
                    alreadyCompleted = alreadyDone
                )
            ) {
                showOnboardingGuideLive.value = true
            }
        }
        LaunchedEffect(showOnboardingGuide) {
            if (showOnboardingGuide) settingsShown = false
        }

        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route
        val titleRes = when (currentScreen) {
            Screen.Login, Screen.Callback -> R.string.log_in
            Screen.MainNav -> {
                if (localLoadedState) {
                    NavSection.values().firstOrNull { it.route == currentRoute }?.title
                        ?: R.string.app_name
                } else {
                    R.string.app_name
                }
            }
            else -> R.string.app_name
        }

        val rootMetrics = LocalAdaptiveMetrics.current
        val rootCustom = LocalAppCustomization.current
        val focusState by org.bxkr.octodiary.domain.FocusTimerController.state.collectAsState()
        val featureConfig by FeaturePrefs.state(this@MainActivity).collectAsState()
        val watchSections = remember(featureConfig) { featureConfig.visibleNavSections() }
        val watchSelectedIdx = watchSections.indexOfFirst { section ->
            navBackStackEntry?.destination?.hierarchy?.any { destination -> destination.route == section.route } == true
        }.coerceAtLeast(0)
        var watchFilterMenuExpanded by remember { mutableStateOf(false) }
        var watchQuickToolsShown by remember { mutableStateOf(false) }

        Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    modifier = modifier,
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                    topBar = {
                        if (!rootMetrics.isWatch) {
                        TopAppBar(
                            title = {
                                KineticLetterText(
                                    text = stringResource(titleRes),
                                    modifier = Modifier.editableElement("top_title", "Заголовок экрана"),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    triggerKey = titleRes
                                )
                            },
                            actions = {
                                val btnCfg = LocalAppCustomization.current.buttons
                                val focusState by org.bxkr.octodiary.domain.FocusTimerController.state.collectAsState()
                                if (localLoadedState && currentScreen == Screen.MainNav) {
                                    if (focusState.running) {
                                        org.bxkr.octodiary.ui.cosmic.LiquidGlassPill(
                                            selected = true,
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 9.dp, vertical = 5.dp),
                                            onClick = {
                                                modalBottomSheetContentLive.value = { org.bxkr.octodiary.components.FocusTimerSheet() }
                                                modalBottomSheetStateLive.postValue(true)
                                            }
                                        ) {
                                            Text(
                                                text = focusState.formattedTime,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFeatureSettings = "tnum",
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = Color.Black
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    LiquidGlassIconButton(
                                        sound = CosmicSound.SoftTap,
                                        onClick = { quickSearchShown = true }
                                    ) {
                                        Icon(Icons.Rounded.Search, "Поиск", Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    OrganicAppear(currentRoute == NavSection.Profile.route, index = 0) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (btnCfg.showTopProfileBtn) {
                                                LiquidGlassIconButton(
                                                    modifier = Modifier.chaosDetachable("top_profile"),
                                                    sound = CosmicSound.SoftTap,
                                                    onClick = {
                                                        modalDialogContentLive.value = { ProfileChooser() }
                                                        modalDialogStateLive.postValue(true)
                                                    }
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Groups,
                                                        stringResource(id = R.string.choose_context_profile),
                                                        Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            LiquidGlassIconButton(
                                                modifier = Modifier
                                                    .tourTarget("profile_section")
                                                    .chaosDetachable("top_settings"),
                                                sound = CosmicSound.CosmicChime,
                                                onClick = { settingsShown = true }
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Settings,
                                                    stringResource(id = R.string.settings),
                                                    Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                    OrganicAppear(currentRoute == NavSection.Daybook.route, index = 1) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (btnCfg.showTopAddEventBtn) {
                                                LiquidGlassIconButton(
                                                    modifier = Modifier
                                                        .tourTarget("top_add_event")
                                                        .editableElement("top_add_event", "Кнопка + событие")
                                                        .chaosDetachable("top_add_event"),
                                                    sound = CosmicSound.WaterDrop,
                                                    accentGlow = glow.waterSurface,
                                                    onClick = {
                                                        modalDialogContentLive.value = { AddPersonalEventDialog() }
                                                        modalDialogStateLive.postValue(true)
                                                    }
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Add,
                                                        stringResource(id = R.string.add_personal_event),
                                                        Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            if (btnCfg.showTopCalendarBtn) {
                                                LiquidGlassIconButton(
                                                    modifier = Modifier
                                                        .tourTarget("top_calendar")
                                                        .editableElement("top_calendar", "Кнопка календаря")
                                                        .chaosDetachable("top_calendar"),
                                                    sound = CosmicSound.SoftTap,
                                                    onClick = {
                                                        modalDialogContentLive.value = { DayChooser() }
                                                        modalDialogStateLive.postValue(true)
                                                    }
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.CalendarMonth,
                                                        stringResource(id = R.string.by_date),
                                                        Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (btnCfg.showTopFilterBtn) {
                                        OrganicAppear(showFilter, index = 2) {
                                            var expanded by remember { mutableStateOf(false) }
                                            Box(
                                                modifier = Modifier
                                                    .padding(start = 6.dp)
                                                    .chaosDetachable("top_filter"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                val icon by contentDependentActionIconLive.observeAsState(Icons.Rounded.FilterAlt)
                                                LiquidGlassIconButton(
                                                    sound = CosmicSound.SoftTap,
                                                    onClick = { expanded = !expanded }
                                                ) {
                                                    AnimatedContent(
                                                        targetState = icon,
                                                        label = "action_icon_anim"
                                                    ) {
                                                        Icon(it, "action", Modifier.size(20.dp))
                                                    }
                                                }
                                                DropdownMenu(
                                                    expanded = expanded,
                                                    onDismissRequest = { expanded = false },
                                                    modifier = Modifier.background(Color(0xF50A0A0A))
                                                ) {
                                                    contentDependentAction?.invoke()
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.size(8.dp))
                                } else if (currentScreen == Screen.Login) {
                                    var expanded by remember { mutableStateOf(false) }
                                    var showAboutDialog by remember { mutableStateOf(false) }
                                    Box(Modifier.padding(end = 8.dp)) {
                                        LiquidGlassIconButton(onClick = { expanded = !expanded }) {
                                            Icon(
                                                Icons.Rounded.MoreVert,
                                                stringResource(R.string.menu),
                                                Modifier.size(20.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = expanded,
                                            onDismissRequest = { expanded = false },
                                            modifier = Modifier.background(Color(0xF50A0A0A))
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.log_in_by_token)) },
                                                onClick = {
                                                    expanded = false
                                                    modalDialogContentLive.value = { TokenLogin() }
                                                    modalDialogStateLive.postValue(true)
                                                }
                                            )
                                            if (!BuildConfig.IS_WATCH_BUILD) {
                                                DropdownMenuItem(
                                                    text = { Text("Проверить обновления") },
                                                    onClick = {
                                                        expanded = false
                                                        AppUpdater.checkForUpdates(manual = true)
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.about)) },
                                                onClick = {
                                                    expanded = false
                                                    showAboutDialog = true
                                                }
                                            )
                                        }
                                    }
                                    AnimatedVisibility(showAboutDialog) {
                                        Dialog(
                                            onDismissRequest = { showAboutDialog = false },
                                            properties = DialogProperties(usePlatformDefaultWidth = false)
                                        ) {
                                            CosmicWaterBackdrop {
                                                Column(
                                                    Modifier
                                                        .statusBarsPadding()
                                                        .navigationBarsPadding()
                                                        .verticalScroll(rememberScrollState())
                                                ) {
                                                    LiquidGlassIconButton(
                                                        onClick = { showAboutDialog = false },
                                                        modifier = Modifier.padding(14.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Rounded.ArrowBack,
                                                            stringResource(R.string.back)
                                                        )
                                                    }
                                                    About()
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                titleContentColor = Color.White,
                                actionIconContentColor = Color.White
                            )
                        )
                        }
                    },
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        val metrics = LocalAdaptiveMetrics.current
                        if (currentScreen == Screen.MainNav && localLoadedState && !metrics.useNavRail && !metrics.isWatch) {
                            val currentDestination = navBackStackEntry?.destination
                            val featureConfig by FeaturePrefs.state(this@MainActivity).collectAsState()
                            val sections = remember(featureConfig) { featureConfig.visibleNavSections() }
                            val selectedSectionIndex = sections.indexOfFirst { section ->
                                currentDestination?.hierarchy?.any { destination -> destination.route == section.route } == true
                            }.coerceAtLeast(0)
                            val showLabels = LocalAppCustomization.current.buttons.showBottomNavLabels &&
                                !(metrics.compactNavLabels && sections.size >= 5)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .tourTarget("bottom_nav")
                                    .editableElement("bottom_nav", "Нижняя панель")
                                    .padding(horizontal = metrics.horizontalPadding, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                DraggableLiquidGlassBar(
                                    itemCount = sections.size,
                                    selectedIndex = selectedSectionIndex,
                                    onSelect = { idx ->
                                        val section = sections.getOrNull(idx) ?: return@DraggableLiquidGlassBar
                                        val itemSound = when (section) {
                                            NavSection.Daybook -> CosmicSound.WaterDrop
                                            NavSection.Homeworks -> CosmicSound.StarChime
                                            NavSection.Marks -> CosmicSound.PlanetWhoosh
                                            else -> CosmicSound.SoftTap
                                        }
                                        soundPlayer.play(itemSound)
                                        showFilterLive.postValue(section == NavSection.Homeworks || section == NavSection.Marks)
                                        runCatching {
                                            navigateToNavSection(navController, section)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    barHeight = if (showLabels) 56.dp else 48.dp,
                                    cornerRadius = 28.dp
                                ) { idx, isSelected, lensProximity ->
                                    val section = sections[idx]
                                    val itemScale = 0.94f + 0.10f * lensProximity
                                    Column(
                                        modifier = Modifier
                                            .chaosDetachable("nav_${section.route}")
                                            .graphicsLayer {
                                                scaleX = itemScale
                                                scaleY = itemScale
                                            }
                                            .padding(horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = section.icon,
                                            contentDescription = stringResource(id = section.title),
                                            tint = Color.White.copy(alpha = 0.54f + 0.46f * lensProximity),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        if (showLabels) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = stringResource(id = section.title),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = Color.White.copy(alpha = 0.50f + 0.50f * lensProximity),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                ) { padding ->
                    val metrics = LocalAdaptiveMetrics.current
                    val showRail = currentScreen == Screen.MainNav && localLoadedState && metrics.useNavRail
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (showRail) {
                            val currentDestination = navBackStackEntry?.destination
                            val featureConfig by FeaturePrefs.state(this@MainActivity).collectAsState()
                            val sections = remember(featureConfig) { featureConfig.visibleNavSections() }
                            val selectedSectionIndex = sections.indexOfFirst { section ->
                                currentDestination?.hierarchy?.any { destination -> destination.route == section.route } == true
                            }.coerceAtLeast(0)
                            Column(
                                modifier = Modifier
                                    .width(82.dp)
                                    .fillMaxHeight()
                                    .background(Color(0xFF070707))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.08f))
                                    .padding(top = padding.calculateTopPadding())
                                    .navigationBarsPadding()
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 16.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    sections.forEachIndexed { idx, section ->
                                        val isSelected = idx == selectedSectionIndex
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isSelected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                                                .border(
                                                    width = if (isSelected) 0.75.dp else 0.dp,
                                                    color = if (isSelected) Color.White.copy(alpha = 0.22f) else Color.Transparent,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable {
                                                    soundPlayer.play(CosmicSound.SoftTap)
                                                    showFilterLive.postValue(section == NavSection.Homeworks || section == NavSection.Marks)
                                                    runCatching { navigateToNavSection(navController, section) }
                                                }
                                                .padding(vertical = 10.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = section.icon,
                                                contentDescription = stringResource(id = section.title),
                                                tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.56f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = stringResource(id = section.title),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.56f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (LocalAppCustomization.current.showMascot) {
                                    MascotLum(mood = LumMood.IDLE, size = 40.dp)
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            color = Color.Transparent
                        ) {
                        AnimatedContent(
                            targetState = currentScreen,
                            transitionSpec = {
                                (fadeIn(tween(240)) + scaleIn(initialScale = 0.97f, animationSpec = tween(240)))
                                    .togetherWith(fadeOut(tween(180)))
                            },
                            label = "root_screen_transition"
                        ) { targetScreen ->
                            when (targetScreen) {
                                Screen.Login -> LoginScreen(
                                    if (metrics.isWatch) Modifier.fillMaxSize() else Modifier.padding(padding)
                                )
                                Screen.Callback -> {
                                    val cb = pendingCallback
                                    if (cb != null) {
                                        CallbackScreen(cb.code, cb.state, cb.type, cb.diary)
                                    } else {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            LiquidGlassIconButton(onClick = { screenLive.value = Screen.Login }) {
                                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                                            }
                                        }
                                    }
                                }
                                Screen.MainNav -> NavScreen(
                                    if (metrics.isWatch) Modifier.fillMaxSize() else Modifier.padding(top = padding.calculateTopPadding()),
                                    pinFinished
                                )
                                else -> LoginScreen(
                                    if (metrics.isWatch) Modifier.fillMaxSize() else Modifier.padding(padding)
                                )
                            }
                        }
                        }
                    }

                    if (showBottomSheet && webViewDialog == null) {
                        if (rootMetrics.isWatch) {
                            WatchFullScreenModal(
                                title = "Детали",
                                onDismiss = { modalBottomSheetStateLive.postValue(false) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(
                                            top = rootMetrics.roundTopPadding + 6.dp,
                                            bottom = rootMetrics.roundBottomPadding,
                                            start = 8.dp,
                                            end = 8.dp
                                        )
                                ) {
                                    bottomSheetContent?.invoke()
                                }
                            }
                        } else {
                            ModalBottomSheet(
                                onDismissRequest = { modalBottomSheetStateLive.postValue(false) },
                                sheetState = sheetState,
                                containerColor = Color(0xFF000000),
                                contentColor = Color.White
                            ) {
                                bottomSheetContent?.invoke()
                            }
                        }
                    }
                    if (showDialog) {
                        if (rootMetrics.isWatch) {
                            WatchFullScreenModal(
                                title = "Закрыть",
                                onDismiss = {
                                    modalDialogStateLive.postValue(false)
                                    modalDialogCloseListenerLive.value?.invoke()
                                    modalDialogCloseListenerLive.value = {}
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(
                                            top = rootMetrics.roundTopPadding + 6.dp,
                                            bottom = rootMetrics.roundBottomPadding,
                                            start = 8.dp,
                                            end = 8.dp
                                        )
                                ) {
                                    dialogContent?.invoke()
                                }
                            }
                        } else {
                            Dialog(onDismissRequest = {
                                modalDialogStateLive.postValue(false)
                                modalDialogCloseListenerLive.value?.invoke()
                                modalDialogCloseListenerLive.value = {}
                            }) {
                                LiquidGlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(28.dp)
                                ) {
                                    dialogContent?.invoke()
                                }
                            }
                        }
                    }
                    AnimatedVisibility(visible = settingsShown) {
                        SettingsDialog { settingsShown = false }
                    }
                    if (quickSearchShown) {
                        org.bxkr.octodiary.components.QuickSearchDialog { quickSearchShown = false }
                    }
                }
                if (rootMetrics.isWatch && currentScreen == Screen.MainNav && localLoadedState &&
                    !showBottomSheet && !showDialog && !settingsShown && !quickSearchShown && !watchQuickToolsShown &&
                    webViewDialog == null && authWebViewRequest == null
                ) {
                    val filterIcon by contentDependentActionIconLive.observeAsState(Icons.Rounded.FilterAlt)
                    val topActionIcon = when {
                        currentRoute == NavSection.Daybook.route -> Icons.Rounded.CalendarMonth
                        currentRoute == NavSection.Profile.route -> Icons.Rounded.Settings
                        showFilter -> filterIcon
                        else -> Icons.Rounded.Search
                    }
                    val topActionDesc = when {
                        currentRoute == NavSection.Daybook.route -> stringResource(id = R.string.by_date)
                        currentRoute == NavSection.Profile.route -> stringResource(id = R.string.settings)
                        showFilter -> "Фильтр"
                        else -> "Поиск"
                    }
                    Box(modifier = Modifier.align(Alignment.TopCenter)) {
                        WatchTopArcHeader(
                            title = stringResource(titleRes),
                            focusTimeText = if (focusState.running) focusState.formattedTime else null,
                            onFocusClick = {
                                modalBottomSheetContentLive.value = { org.bxkr.octodiary.components.FocusTimerSheet() }
                                modalBottomSheetStateLive.postValue(true)
                            },
                            actionIcon = topActionIcon,
                            actionContentDescription = topActionDesc,
                            onActionClick = {
                                when {
                                    currentRoute == NavSection.Daybook.route -> {
                                        modalDialogContentLive.value = { DayChooser() }
                                        modalDialogStateLive.postValue(true)
                                    }
                                    currentRoute == NavSection.Profile.route -> {
                                        settingsShown = true
                                    }
                                    showFilter -> {
                                        watchFilterMenuExpanded = true
                                    }
                                    else -> {
                                        quickSearchShown = true
                                    }
                                }
                            },
                            onTitleClick = {
                                watchQuickToolsShown = true
                            }
                        )
                        DropdownMenu(
                            expanded = watchFilterMenuExpanded,
                            onDismissRequest = { watchFilterMenuExpanded = false },
                            modifier = Modifier.background(Color(0xF50A0A0A))
                        ) {
                            contentDependentAction?.invoke()
                        }
                    }

                    WatchBottomArcDock(
                        sections = watchSections,
                        selectedIndex = watchSelectedIdx,
                        onSelect = { idx ->
                            val section = watchSections.getOrNull(idx) ?: return@WatchBottomArcDock
                            val itemSound = when (section) {
                                NavSection.Daybook -> CosmicSound.WaterDrop
                                NavSection.Homeworks -> CosmicSound.StarChime
                                NavSection.Marks -> CosmicSound.PlanetWhoosh
                                else -> CosmicSound.SoftTap
                            }
                            soundPlayer.play(itemSound)
                            showFilterLive.postValue(section == NavSection.Homeworks || section == NavSection.Marks)
                            runCatching { navigateToNavSection(navController, section) }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
                if (rootMetrics.isWatch && watchQuickToolsShown) {
                    val dataVer = DataService.dataVersion.intValue
                    val todayKey = remember(context.isDemo) {
                        (if (context.isDemo) demoScheduleDate else java.util.Date()).formatToDay()
                    }
                    val watchTodayEvents = remember(DataService.eventCalendar, todayKey, dataVer) {
                        if (DataService.hasEventCalendar) {
                            DataService.eventCalendar.filter {
                                it.startAt.parseLongDateOrNull()?.formatToDay() == todayKey
                            }
                        } else emptyList()
                    }
                    WatchQuickToolsModal(
                        dayEvents = watchTodayEvents,
                        onDismiss = { watchQuickToolsShown = false }
                    )
                }
                if (rootMetrics.isRound && rootCustom.showWatchBezelTicks) {
                    WatchBezelTicksOverlay()
                }
                if (webViewDialog != null) {
                    webViewDialog?.invoke()
                }
                val activeAuthRequest = authWebViewRequest
                if (activeAuthRequest != null) {
                    AuthWebViewDialog(
                        request = activeAuthRequest,
                        onAuthCode = { code, state, type, diary ->
                            Handler(Looper.getMainLooper()).post {
                                pendingCallbackLive.value = AuthCallbackPayload(code, state, type, diary)
                                authWebViewRequestLive.value = null
                                screenLive.value = Screen.Callback
                            }
                        },
                        onDirectToken = { directToken, diary ->
                            Handler(Looper.getMainLooper()).post {
                                authWebViewRequestLive.value = null
                                MySchoolLoginService.saveDirectTokenAndOpen(
                                    context = this@MainActivity,
                                    token = directToken,
                                    diary = diary
                                )
                            }
                        },
                        onDismiss = {
                            authWebViewRequestLive.postValue(null)
                        }
                    )
                }
                AnimatedVisibility(
                    visible = showOnboardingGuide,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(180))
                ) {
                    OnboardingGuideOverlay(
                        onFinish = {
                            mainPrefs.save(PREF_ONBOARDING_DONE to true)
                            showOnboardingGuideLive.value = false
                        }
                    )
                }
                if (!BuildConfig.IS_WATCH_BUILD) {
                    UpdateDialog()
                }
            }
    }

    @Preview(name = "Not Night", locale = "ru")
    @Preview(name = "Night", uiMode = Configuration.UI_MODE_NIGHT_YES, locale = "ru")
    @Composable
    fun AppPreview() {
        OctoDiaryTheme {
            MyApp()
        }
    }
}
