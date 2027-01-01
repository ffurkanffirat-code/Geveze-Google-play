package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import androidx.lifecycle.ViewModelProvider
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.MediaTab
import com.example.data.OrientationMode
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.components.BreakReminderBanner
import com.example.ui.components.CarMirrorDialog
import com.example.ui.components.CockpitBottomBar
import com.example.ui.components.CockpitNavigationRail
import com.example.ui.components.CockpitTopBar
import com.example.ui.components.GevezeVoiceOverlay
import com.example.ui.components.NavigationSearchDialog
import com.example.ui.components.ThemePickerSheet
import com.example.ui.screens.AiCopilotScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ObdScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.TvScreen
import com.example.ui.screens.YouTubeHubScreen
import com.example.ui.theme.YolMedyaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // REQUIRED: Configure Firebase App Check with launch intent before setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            val tvPlayer by vm.tvPlayer.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                vm.handleExternalNavigateIntent(intent)
                // Drop the geo payload so activity recreation does not restart a stopped route.
                if (intent?.data != null || intent?.getStringExtra("query") != null) {
                    setIntent(Intent(intent).apply {
                        data = null
                        removeExtra("query")
                    })
                }
            }

            LaunchedEffect(state.orientationMode) {
                requestedOrientation = when (state.orientationMode) {
                    OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }

            YolMedyaTheme(darkTheme = state.isDarkMode) {
                YolMedyaRoot(
                    state = state,
                    tvPlayer = tvPlayer,
                    vm = vm,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ViewModelProvider(this)[MainViewModel::class.java].handleExternalNavigateIntent(intent)
        if (intent.data != null || intent.getStringExtra("query") != null) {
            setIntent(Intent(intent).apply {
                data = null
                removeExtra("query")
            })
        }
    }
}

@Composable
private fun YolMedyaRoot(
    state: MainUiState,
    tvPlayer: androidx.media3.exoplayer.ExoPlayer?,
    vm: MainViewModel,
) {
    var showAutoDialog by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showNavSearch by remember { mutableStateOf(false) }
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val obdState by vm.obdTelemetry.collectAsStateWithLifecycle()
    val pairedObdDevices by vm.pairedObdDevices.collectAsStateWithLifecycle()
    val themePickerTrigger by vm.openThemePickerTrigger.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val isImmersiveFullscreen = state.isTvFullscreen || state.isYouTubeFullscreen

    // True system-level immersive fullscreen for TV, YouTube, and YouTube Music!
    LaunchedEffect(isImmersiveFullscreen) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (isImmersiveFullscreen) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(themePickerTrigger) {
        if (themePickerTrigger) {
            showThemePicker = true
            vm.consumeThemePickerTrigger()
        }
    }

    // Pause TV & voice mic cleanly in background; re-check GPS & wake mode on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> vm.pauseTvForBackground()
                Lifecycle.Event.ON_RESUME -> vm.onAppResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val locationGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        vm.onLocationPermissionResult(locationGranted)
    }

    var pendingVoiceAction by remember { mutableStateOf<String?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingVoiceAction
        pendingVoiceAction = null
        if (granted) {
            if (action == "wake") {
                vm.toggleWakeListening()
            } else if (action == "cmd") {
                vm.triggerVoiceCommand()
            }
        }
    }

    val requestLocationPermissions: () -> Unit = {
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    LaunchedEffect(Unit) {
        val fineGranted = androidx.core.content.ContextCompat.checkSelfPermission(
            view.context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarseGranted = androidx.core.content.ContextCompat.checkSelfPermission(
            view.context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) {
            requestLocationPermissions()
        }
    }

    val onTriggerVoiceCommand: () -> Unit = {
        if (vm.hasMicPermission()) {
            vm.triggerVoiceCommand()
        } else {
            pendingVoiceAction = "cmd"
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            results[Manifest.permission.BLUETOOTH_CONNECT] == true
        } else {
            true
        }
        if (granted) {
            vm.refreshObdDevices()
        }
    }

    val requestBluetoothPermissions: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                ),
            )
        } else {
            vm.refreshObdDevices()
        }
    }

    val onToggleWakeListening: () -> Unit = {
        if (vm.hasMicPermission() || voiceState.wakeModeEnabled) {
            vm.toggleWakeListening()
        } else {
            pendingVoiceAction = "wake"
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Back navigation from secondary screens returns cleanly to Dashboard (Kokpit)
    BackHandler(enabled = state.activeTab != MediaTab.DASHBOARD || state.isTvFullscreen || state.isYouTubeFullscreen) {
        when {
            state.isTvFullscreen -> vm.toggleTvFullscreen()
            state.isYouTubeFullscreen -> vm.setYouTubeFullscreen(false)
            else -> vm.selectTab(MediaTab.DASHBOARD)
        }
    }

    if (showAutoDialog) {
        CarMirrorDialog(
            currentOrientation = state.orientationMode,
            onSwitchToLandscape = {
                if (state.orientationMode != OrientationMode.LANDSCAPE) {
                    vm.setOrientationMode(OrientationMode.LANDSCAPE)
                }
            },
            onDismiss = { showAutoDialog = false },
        )
    }

    if (showThemePicker) {
        ThemePickerSheet(
            selectedLayout = state.cockpitLayoutStyle,
            selectedTheme = state.cockpitThemeMode,
            selectedAppIcon = state.appIconOption,
            animationsEnabled = state.liveAnimationsEnabled,
            weather = state.weather,
            locationLabel = state.gpsTelemetry.locationLabel,
            onSelectLayout = vm::setCockpitLayoutStyle,
            onSelectTheme = vm::setCockpitTheme,
            onSelectAppIcon = vm::setAppIconOption,
            onToggleAnimations = vm::setLiveAnimations,
            onRefreshWeather = vm::refreshWeather,
            onDismiss = { showThemePicker = false },
        )
    }

    if (showNavSearch) {
        NavigationSearchDialog(
            navigationState = state.navigation,
            onSearch = { query, nearbyBias -> vm.searchDestinations(query, nearbyBias) },
            onSelectDestination = { dest ->
                vm.startNavigationTo(dest) { started ->
                    if (started) {
                        showNavSearch = false
                    }
                }
            },
            onDismiss = {
                showNavSearch = false
                vm.clearNavigationSearch()
            },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight || maxWidth.value >= 640f
        val isFullScreenMiniCockpit = state.activeTab == MediaTab.DASHBOARD && state.cockpitLayoutStyle.isMiniStyle
        val isPanoramicDashboard = isLandscape && state.activeTab == MediaTab.DASHBOARD
        val hideChrome = isImmersiveFullscreen || isFullScreenMiniCockpit

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!isLandscape && !hideChrome) {
                    CockpitBottomBar(
                        activeTab = state.activeTab,
                        onSelectTab = vm::selectTab,
                    )
                }
            },
        ) { innerPadding ->
            val contentInsets = when {
                hideChrome -> WindowInsets(0, 0, 0, 0)
                isPanoramicDashboard -> WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                !isLandscape -> WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                else -> WindowInsets.safeDrawing
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(contentInsets),
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isLandscape && !isPanoramicDashboard && !hideChrome) {
                        CockpitNavigationRail(
                            activeTab = state.activeTab,
                            onSelectTab = vm::selectTab,
                        )
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (!hideChrome && !isPanoramicDashboard) {
                            CockpitTopBar(
                                isDarkMode = state.isDarkMode,
                                orientationMode = state.orientationMode,
                                hasGpsFix = state.gpsTelemetry.hasFix,
                                showMiniClock = state.activeTab != MediaTab.DASHBOARD,
                                isWakeListening = voiceState.wakeModeEnabled,
                                onToggleDarkMode = vm::toggleDarkMode,
                                onCycleOrientation = vm::cycleOrientationMode,
                                onShowAutoInfo = { showAutoDialog = true },
                                onOpenThemePicker = { showThemePicker = true },
                                onTriggerVoice = onTriggerVoiceCommand,
                            )
                        }

                        Crossfade(
                            targetState = state.activeTab,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                            label = "tab_crossfade",
                        ) { tab ->
                            when (tab) {
                                MediaTab.DASHBOARD -> DashboardScreen(
                                    state = state,
                                    isLandscape = isLandscape,
                                    voiceState = voiceState,
                                    onRequestLocationPermission = requestLocationPermissions,
                                    onResetMaxSpeed = vm::resetMaxSpeed,
                                    onTogglePlayPause = vm::togglePlayPause,
                                    onPrevious = vm::playPreviousChannel,
                                    onNext = vm::playNextChannel,
                                    onToggleFavorite = vm::toggleFavorite,
                                    onOpenTab = vm::selectTab,
                                    onPlayRadio = vm::playRadio,
                                    onPlayTv = { ch -> vm.playTv(ch) },
                                    onToggleDarkMode = vm::toggleDarkMode,
                                    onCycleOrientation = vm::cycleOrientationMode,
                                    onShowAutoInfo = { showAutoDialog = true },
                                    onOpenThemePicker = { showThemePicker = true },
                                    onToggle3d = vm::toggleMap3d,
                                    onOpenNavSearch = { showNavSearch = true },
                                    onStopNavigation = vm::stopNavigation,
                                    onToggleVoiceGuidance = vm::toggleVoiceGuidance,
                                    onTriggerVoiceCommand = onTriggerVoiceCommand,
                                    onToggleWakeListening = onToggleWakeListening,
                                    obdGearLabel = if (obdState.isConnected) obdState.gearLabel else null,
                                )
                                MediaTab.OBD -> ObdScreen(
                                    obd = obdState,
                                    pairedDevices = pairedObdDevices,
                                    hasBluetoothPermission = vm.hasBluetoothPermission(),
                                    isBluetoothEnabled = vm.isBluetoothEnabled(),
                                    isLandscape = isLandscape,
                                    onRequestBluetoothPermission = requestBluetoothPermissions,
                                    onRefreshDevices = vm::refreshObdDevices,
                                    onConnectDevice = vm::connectObdDevice,
                                    onDisconnect = vm::disconnectObd,
                                    onReadDtc = vm::readObdTroubleCodes,
                                    onClearDtc = vm::clearObdTroubleCodes,
                                    onAskAiAboutCode = vm::askAiAboutDtc,
                                    onBack = { vm.selectTab(MediaTab.DASHBOARD) },
                                )
                                MediaTab.RADIO -> RadioScreen(
                                    state = state,
                                    isLandscape = isLandscape,
                                    onSelectChannel = vm::playRadio,
                                    onToggleFavorite = vm::toggleFavorite,
                                    onCategorySelected = vm::setRadioCategory,
                                    onSearchChanged = vm::setRadioSearchQuery,
                                    onTogglePlayPause = vm::togglePlayPause,
                                    onNext = vm::playNextChannel,
                                    onPrevious = vm::playPreviousChannel,
                                    onRefresh = vm::refreshRadios,
                                )
                                MediaTab.TV -> TvScreen(
                                    state = state,
                                    tvPlayer = tvPlayer,
                                    isLandscape = isLandscape,
                                    onSelectChannel = { ch -> vm.playTv(ch) },
                                    onSwitchMode = vm::switchTvMode,
                                    onToggleFullscreen = vm::toggleTvFullscreen,
                                    onToggleFavorite = vm::toggleFavorite,
                                    onCategorySelected = vm::setTvCategory,
                                    onSearchChanged = vm::setTvSearchQuery,
                                )
                                MediaTab.YOUTUBE -> YouTubeHubScreen(
                                    isMusic = false,
                                    isFullscreen = state.isYouTubeFullscreen,
                                    onToggleFullscreen = vm::toggleYouTubeFullscreen,
                                    onSetFullscreen = vm::setYouTubeFullscreen,
                                    onBackToDashboard = { vm.selectTab(MediaTab.DASHBOARD) },
                                )
                                MediaTab.YOUTUBE_MUSIC -> YouTubeHubScreen(
                                    isMusic = true,
                                    isFullscreen = state.isYouTubeFullscreen,
                                    onToggleFullscreen = vm::toggleYouTubeFullscreen,
                                    onSetFullscreen = vm::setYouTubeFullscreen,
                                    onBackToDashboard = { vm.selectTab(MediaTab.DASHBOARD) },
                                )
                                MediaTab.AI_ASSISTANT -> AiCopilotScreen(
                                    state = state,
                                    isLandscape = isLandscape,
                                    onSendPrompt = vm::sendAiPrompt,
                                    onRetryLastPrompt = vm::retryLastAiPrompt,
                                    onClearChat = vm::clearAiChat,
                                    onToggleBreakReminders = vm::setBreakRemindersEnabled,
                                    onSelectBreakInterval = vm::setBreakIntervalMinutes,
                                    onToggleTripTimer = vm::toggleManualTripTimer,
                                    onMarkBreakTaken = vm::markBreakTaken,
                                    onSnoozeBreak = vm::snoozeBreak,
                                )
                            }
                        }
                    }
                }

                // Floating non-intrusive Break Reminder alert banner across all screens
                BreakReminderBanner(
                    breakState = state.breakReminder,
                    onAskAiAdvice = vm::askAiBreakAdvice,
                    onSnooze = vm::snoozeBreak,
                    onBreakTaken = vm::markBreakTaken,
                    onDismiss = vm::dismissBreakBanner,
                    modifier = Modifier.align(Alignment.TopCenter),
                )

                // Floating "Hey Geveze" live speech recognition & reply pill across ALL screens
                GevezeVoiceOverlay(
                    voiceState = voiceState,
                    onDismiss = vm::dismissVoiceOverlay,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
    }
}
