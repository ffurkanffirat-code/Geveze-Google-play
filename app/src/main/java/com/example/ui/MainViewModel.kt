package com.example.ui

import android.app.Application
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.example.YolMedyaApp
import com.example.auto.GevezeDriveService
import com.example.data.ActiveMediaKind
import com.example.data.LocationTracker
import com.example.data.ActivePlayback
import com.example.data.AiChatMessage
import com.example.data.AiUiState
import com.example.data.AppIconManager
import com.example.data.AppIconOption
import com.example.data.BreakReminderState
import com.example.data.CockpitLayoutStyle
import com.example.data.CockpitThemeMode
import com.example.data.DrivingContextSnapshot
import com.example.data.GpsTelemetry
import com.example.data.HomeCustomization
import com.example.data.HomeShortcut
import com.example.data.MapDisplayMode
import com.example.data.MapPaletteMode
import com.example.data.MediaChannel
import com.example.data.MediaTab
import com.example.data.NavDestinationSuggestion
import com.example.data.NavigationState
import com.example.data.OrientationMode
import com.example.data.WeatherSnapshot
import com.example.media.MediaControllerManager
import com.example.voice.GevezeCommandParser
import com.example.voice.GevezeIntent
import com.example.voice.GevezeVoiceAssistant
import com.example.voice.VoiceAssistantState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

data class MainUiState(
    val activeTab: MediaTab = MediaTab.DASHBOARD,
    val radios: List<MediaChannel> = emptyList(),
    val tvs: List<MediaChannel> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val isDarkMode: Boolean = true,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val gpsTelemetry: GpsTelemetry = GpsTelemetry(),
    val playback: ActivePlayback = ActivePlayback(),
    val selectedRadioCategory: String = "Tümü",
    val selectedTvCategory: String = "Tümü",
    val radioSearchQuery: String = "",
    val tvSearchQuery: String = "",
    val activeTvChannel: MediaChannel? = null,
    val tvUseWebMode: Boolean = false,
    val isTvFullscreen: Boolean = false,
    val isYouTubeFullscreen: Boolean = false,
    val tvStreamError: String? = null,
    val tvBuffering: Boolean = false,
    val isRefreshingRadios: Boolean = false,
    val lastSyncStatus: String? = null,
    val cockpitThemeMode: CockpitThemeMode = CockpitThemeMode.FIREPLACE,
    val cockpitLayoutStyle: CockpitLayoutStyle = CockpitLayoutStyle.MINI_SATELLITE,
    val liveAnimationsEnabled: Boolean = true,
    val weather: WeatherSnapshot = WeatherSnapshot(),
    val breakReminder: BreakReminderState = BreakReminderState(),
    val navigation: NavigationState = NavigationState(),
    val aiMessages: List<AiChatMessage> = emptyList(),
    val aiUiState: AiUiState = AiUiState.Idle,
    val appIconOption: AppIconOption = AppIconOption.CLASSIC_BLUE,
    val mapDisplayMode: MapDisplayMode = MapDisplayMode.THREE_D,
    val mapPaletteMode: MapPaletteMode = MapPaletteMode.AUTO,
    val homeCustomization: HomeCustomization = HomeCustomization(),
)

class MainViewModel(application: Application) : AndroidViewModel(application), TextToSpeech.OnInitListener {

    private val container = (application as YolMedyaApp).container
    private val channelsRepo = container.channelsRepository
    private val prefsRepo = container.preferencesRepository
    private val locationTracker = container.locationTracker
    private val weatherRepo = container.weatherRepository
    private val breakManager = container.breakReminderManager
    private val aiRepo = container.aiCopilotRepository
    private val navRepo = container.navigationRepository
    private val obdManager = container.obdManager
    private val mediaManager = MediaControllerManager(application.applicationContext)

    val obdTelemetry = obdManager.telemetry
    val pairedObdDevices = obdManager.pairedDevices
    val tvPlayer: StateFlow<ExoPlayer?> = mediaManager.tvPlayer

    private val _localState = MutableStateFlow(LocalUiFields())
    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    private var lastUserPrompt: String? = null
    private var aiJob: Job? = null
    private var externalNavJob: Job? = null
    private var pendingExternalQuery: com.example.auto.GeoNavQuery? = null

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastSpokenStepKey: String? = null

    private val _openThemePickerTrigger = MutableStateFlow(false)
    val openThemePickerTrigger: StateFlow<Boolean> = _openThemePickerTrigger

    private val voiceAssistant: GevezeVoiceAssistant = GevezeVoiceAssistant(
        context = application.applicationContext,
        onWakeDetectedOnly = { onWakeDetected() },
        onCommandRecognized = { rawCommand ->
            handleGevezeCommand(rawCommand)
        },
    )
    val voiceState: StateFlow<VoiceAssistantState> = voiceAssistant.state

    private fun onWakeDetected() {
        speakText("Dinliyorum!")
        voiceAssistant.listenForFollowUpCommand(delayMs = 950L)
    }

    private data class LocalUiFields(
        val activeTab: MediaTab = MediaTab.DASHBOARD,
        val selectedRadioCategory: String = "Tümü",
        val selectedTvCategory: String = "Tümü",
        val radioSearchQuery: String = "",
        val tvSearchQuery: String = "",
        val activeTvChannel: MediaChannel? = null,
        val tvUseWebMode: Boolean = false,
        val isTvFullscreen: Boolean = false,
        val isYouTubeFullscreen: Boolean = false,
    )

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    val uiState: StateFlow<MainUiState> = combine(
        _localState,
        channelsRepo.radios,
        channelsRepo.tvs,
        prefsRepo.favoriteIds,
        prefsRepo.isDarkMode,
    ) { local, radios, tvs, favs, dark ->
        MainUiState(
            activeTab = local.activeTab,
            radios = radios,
            tvs = tvs,
            favoriteIds = favs,
            isDarkMode = dark,
            selectedRadioCategory = local.selectedRadioCategory,
            selectedTvCategory = local.selectedTvCategory,
            radioSearchQuery = local.radioSearchQuery,
            tvSearchQuery = local.tvSearchQuery,
            activeTvChannel = local.activeTvChannel ?: tvs.firstOrNull(),
            tvUseWebMode = local.tvUseWebMode,
            isTvFullscreen = local.isTvFullscreen,
            isYouTubeFullscreen = local.isYouTubeFullscreen,
        )
    }.combine(prefsRepo.orientationMode) { state, orientation ->
        state.copy(orientationMode = orientation)
    }.combine(locationTracker.telemetry) { state, gps ->
        state.copy(gpsTelemetry = gps)
    }.combine(mediaManager.playback) { state, playback ->
        state.copy(playback = playback)
    }.combine(
        combine(
            mediaManager.tvStreamError,
            mediaManager.tvBuffering,
            channelsRepo.isRefreshingRadios,
            channelsRepo.lastSyncStatus,
        ) { tvErr, tvBuf, refreshing, sync ->
            Quad(tvErr, tvBuf, refreshing, sync)
        },
    ) { state, extra ->
        state.copy(
            tvStreamError = extra.first,
            tvBuffering = extra.second,
            isRefreshingRadios = extra.third,
            lastSyncStatus = extra.fourth,
        )
    }.combine(
        combine(
            prefsRepo.cockpitThemeMode,
            prefsRepo.cockpitLayoutStyle,
            prefsRepo.liveAnimationsEnabled,
            weatherRepo.weather,
        ) { theme, layout, liveAnim, weather ->
            Quad(theme, layout, liveAnim, weather)
        },
    ) { state, themeData ->
        state.copy(
            cockpitThemeMode = themeData.first,
            cockpitLayoutStyle = themeData.second,
            liveAnimationsEnabled = themeData.third,
            weather = themeData.fourth,
        )
    }.combine(
        combine(
            breakManager.state,
            navRepo.state,
            _aiMessages,
            _aiUiState,
        ) { brk, nav, msgs, aiUi ->
            Quad(brk, nav, msgs, aiUi)
        },
    ) { state, extra ->
        state.copy(
            breakReminder = extra.first,
            navigation = extra.second,
            aiMessages = extra.third,
            aiUiState = extra.fourth,
        )
    }.combine(prefsRepo.appIconOption) { state, iconOption ->
        state.copy(appIconOption = iconOption)
    }.combine(
        combine(
            prefsRepo.mapDisplayMode,
            prefsRepo.mapPaletteMode,
            prefsRepo.homeCustomization,
        ) { displayMode, paletteMode, custom ->
            Triple(displayMode, paletteMode, custom)
        },
    ) { state, (displayMode, paletteMode, custom) ->
        state.copy(
            mapDisplayMode = displayMode,
            mapPaletteMode = paletteMode,
            homeCustomization = custom,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(
            radios = channelsRepo.radios.value,
            tvs = channelsRepo.tvs.value,
            activeTvChannel = channelsRepo.tvs.value.firstOrNull(),
        ),
    )

    init {
        mediaManager.connectRadioSession()
        locationTracker.startTracking(LocationTracker.HOLDER_PHONE)
        tts = runCatching { TextToSpeech(application.applicationContext, this) }.getOrNull()

        viewModelScope.launch {
            channelsRepo.refreshRadiosByPopularity()
        }
        viewModelScope.launch {
            locationTracker.telemetry.collect { gps ->
                breakManager.onGpsTelemetry(gps)
                navRepo.onGpsUpdate(gps)
                weatherRepo.refreshIfNeeded(
                    latitude = gps.latitude,
                    longitude = gps.longitude,
                    hasGpsFix = gps.hasFix,
                    force = false,
                )
            }
        }
        viewModelScope.launch {
            combine(
                prefsRepo.breakRemindersEnabled,
                prefsRepo.breakIntervalMinutes,
                prefsRepo.completedBreaksCount,
            ) { enabled, interval, completed ->
                Triple(enabled, interval, completed)
            }.collect { (enabled, interval, completed) ->
                breakManager.applyPreferences(enabled, interval, completed)
            }
        }
        viewModelScope.launch {
            prefsRepo.map3dEnabled.collect { enabled ->
                navRepo.set3dEnabled(enabled)
            }
        }
        viewModelScope.launch {
            navRepo.state.collect { nav ->
                maybeSpeakNextTurn(nav)
            }
        }
        viewModelScope.launch {
            prefsRepo.appIconOption.collect { option ->
                AppIconManager.applyIcon(getApplication(), option)
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale.forLanguageTag("tr-TR"))
            ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    private fun maybeSpeakNextTurn(nav: NavigationState) {
        if (!ttsReady || !nav.voiceGuidanceEnabled || !nav.isNavigating) return
        val route = nav.activeRoute ?: return
        val key = if (nav.arrived) {
            "arrive_${route.destinationTitle}"
        } else {
            "step_${route.destinationTitle}_${nav.currentStepIndex}"
        }
        if (key == lastSpokenStepKey) return
        lastSpokenStepKey = key
        val phrase = if (nav.arrived) {
            "Hedefinize ulaştınız: ${route.destinationTitle}."
        } else {
            nav.nextStep?.instructionTr?.replace("•", "") ?: return
        }
        tts?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, key)
    }

    fun selectTab(tab: MediaTab) {
        val previous = _localState.value.activeTab
        if (previous == MediaTab.TV && tab != MediaTab.TV) {
            // Stop hidden live TV stream when leaving TV tab so audio/bandwidth don't leak
            mediaManager.pauseTv()
        }
        _localState.update { it.copy(activeTab = tab, isTvFullscreen = false, isYouTubeFullscreen = false) }
        when (tab) {
            MediaTab.YOUTUBE -> mediaManager.notifyExternalSourceActive(
                ActiveMediaKind.YOUTUBE,
                "YouTube",
                "Video oynatıcı • Park halinde kullanın",
            )
            MediaTab.YOUTUBE_MUSIC -> mediaManager.notifyExternalSourceActive(
                ActiveMediaKind.YOUTUBE_MUSIC,
                "YouTube Music",
                "Müzik akışı & çalma listeleri",
            )
            MediaTab.TV -> {
                val targetTv = _localState.value.activeTvChannel ?: channelsRepo.tvs.value.firstOrNull()
                if (targetTv != null && uiState.value.playback.kind != ActiveMediaKind.TV) {
                    playTv(targetTv)
                }
            }
            else -> Unit
        }
    }

    fun playRadio(channel: MediaChannel) {
        mediaManager.playRadio(channel)
        viewModelScope.launch { prefsRepo.setLastChannelId(channel.id) }
    }

    fun playTv(channel: MediaChannel, forceWebMode: Boolean? = null) {
        val useWeb = forceWebMode ?: (channel.prefersWebMode || channel.streamUrl.isBlank())
        _localState.update { it.copy(activeTvChannel = channel, tvUseWebMode = useWeb) }
        mediaManager.playTvChannel(channel, useWeb)
        viewModelScope.launch { prefsRepo.setLastChannelId(channel.id) }
    }

    fun switchTvMode(useWeb: Boolean) {
        val current = _localState.value.activeTvChannel ?: channelsRepo.tvs.value.firstOrNull() ?: return
        playTv(current, forceWebMode = useWeb)
    }

    fun toggleTvFullscreen() {
        _localState.update { it.copy(isTvFullscreen = !it.isTvFullscreen) }
    }

    fun toggleYouTubeFullscreen() {
        _localState.update { it.copy(isYouTubeFullscreen = !it.isYouTubeFullscreen) }
    }

    fun setYouTubeFullscreen(enabled: Boolean) {
        _localState.update { it.copy(isYouTubeFullscreen = enabled) }
    }

    fun togglePlayPause() {
        val pb = uiState.value.playback
        if (pb.kind == ActiveMediaKind.NONE) {
            channelsRepo.radios.value.firstOrNull()?.let { playRadio(it) }
        } else {
            mediaManager.togglePlayPause()
        }
    }

    fun playNextChannel() {
        val pb = uiState.value.playback
        if (pb.kind == ActiveMediaKind.TV) {
            val list = channelsRepo.tvs.value
            if (list.isEmpty()) return
            val idx = list.indexOfFirst { it.id == pb.channelId }.coerceAtLeast(0)
            playTv(list[(idx + 1) % list.size])
        } else {
            val list = channelsRepo.radios.value
            if (list.isEmpty()) return
            val idx = list.indexOfFirst { it.id == pb.channelId }
            val next = if (idx < 0) 0 else (idx + 1) % list.size
            playRadio(list[next])
        }
    }

    fun playPreviousChannel() {
        val pb = uiState.value.playback
        if (pb.kind == ActiveMediaKind.TV) {
            val list = channelsRepo.tvs.value
            if (list.isEmpty()) return
            val idx = list.indexOfFirst { it.id == pb.channelId }.coerceAtLeast(0)
            playTv(list[(idx - 1 + list.size) % list.size])
        } else {
            val list = channelsRepo.radios.value
            if (list.isEmpty()) return
            val idx = list.indexOfFirst { it.id == pb.channelId }
            val prev = if (idx <= 0) list.lastIndex else idx - 1
            playRadio(list[prev])
        }
    }

    fun toggleFavorite(channelId: String) {
        viewModelScope.launch { prefsRepo.toggleFavorite(channelId) }
    }

    fun toggleDarkMode() {
        val next = !uiState.value.isDarkMode
        viewModelScope.launch { prefsRepo.setDarkMode(next) }
    }

    fun cycleOrientationMode() {
        val next = when (uiState.value.orientationMode) {
            OrientationMode.AUTO -> OrientationMode.LANDSCAPE
            OrientationMode.LANDSCAPE -> OrientationMode.PORTRAIT
            OrientationMode.PORTRAIT -> OrientationMode.AUTO
        }
        viewModelScope.launch { prefsRepo.setOrientationMode(next) }
    }

    fun setOrientationMode(mode: OrientationMode) {
        viewModelScope.launch { prefsRepo.setOrientationMode(mode) }
    }

    fun setRadioCategory(category: String) {
        _localState.update { it.copy(selectedRadioCategory = category) }
    }

    fun setTvCategory(category: String) {
        _localState.update { it.copy(selectedTvCategory = category) }
    }

    fun setRadioSearchQuery(query: String) {
        _localState.update { it.copy(radioSearchQuery = query) }
    }

    fun setTvSearchQuery(query: String) {
        _localState.update { it.copy(tvSearchQuery = query) }
    }

    fun refreshRadios() {
        viewModelScope.launch { channelsRepo.refreshRadiosByPopularity() }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
            locationTracker.startTracking(LocationTracker.HOLDER_PHONE)
        }
    }

    fun onAppResumed() {
        if (locationTracker.hasLocationPermission()) {
            locationTracker.startTracking(LocationTracker.HOLDER_PHONE)
        }
        voiceAssistant.onAppResumed()
    }

    fun resetMaxSpeed() {
        locationTracker.resetMaxSpeed()
    }

    fun setCockpitTheme(mode: CockpitThemeMode) {
        viewModelScope.launch { prefsRepo.setCockpitThemeMode(mode) }
    }

    fun setCockpitLayoutStyle(style: CockpitLayoutStyle) {
        viewModelScope.launch { prefsRepo.setCockpitLayoutStyle(style) }
    }

    fun setLiveAnimations(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setLiveAnimationsEnabled(enabled) }
    }

    fun setAppIconOption(option: AppIconOption) {
        viewModelScope.launch {
            prefsRepo.setAppIconOption(option)
            AppIconManager.applyIcon(getApplication(), option)
        }
    }

    fun setMapDisplayMode(mode: MapDisplayMode) {
        viewModelScope.launch {
            prefsRepo.setMapDisplayMode(mode)
            navRepo.set3dEnabled(mode == MapDisplayMode.THREE_D)
        }
    }

    fun setMapPaletteMode(mode: MapPaletteMode) {
        viewModelScope.launch { prefsRepo.setMapPaletteMode(mode) }
    }

    fun updateHomeCustomization(transform: (HomeCustomization) -> HomeCustomization) {
        val updated = transform(uiState.value.homeCustomization)
        viewModelScope.launch { prefsRepo.setHomeCustomization(updated) }
    }

    fun moveHomeShortcut(shortcut: HomeShortcut, delta: Int) {
        updateHomeCustomization { current ->
            val list = current.dockOrder.toMutableList()
            val idx = list.indexOf(shortcut)
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (idx >= 0 && target != idx) {
                list.removeAt(idx)
                list.add(target, shortcut)
            }
            current.copy(dockOrder = list)
        }
    }

    fun toggleHomeShortcutVisibility(shortcut: HomeShortcut) {
        updateHomeCustomization { current ->
            val hidden = current.hiddenShortcuts.toMutableSet()
            if (shortcut in hidden) {
                hidden.remove(shortcut)
            } else if (current.dockOrder.size - hidden.size > 1) {
                hidden.add(shortcut)
            }
            current.copy(hiddenShortcuts = hidden)
        }
    }

    fun resetHomeCustomization() {
        viewModelScope.launch {
            prefsRepo.setHomeCustomization(HomeCustomization())
            prefsRepo.setMapDisplayMode(MapDisplayMode.THREE_D)
            prefsRepo.setMapPaletteMode(MapPaletteMode.AUTO)
        }
    }

    fun refreshWeather() {
        val gps = locationTracker.telemetry.value
        viewModelScope.launch {
            weatherRepo.refreshIfNeeded(
                latitude = gps.latitude,
                longitude = gps.longitude,
                hasGpsFix = gps.hasFix,
                force = true,
            )
        }
    }

    // --- Break Reminder Actions ---
    fun setBreakRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBreakRemindersEnabled(enabled) }
    }

    fun setBreakIntervalMinutes(minutes: Int) {
        viewModelScope.launch { prefsRepo.setBreakIntervalMinutes(minutes) }
    }

    fun toggleManualTripTimer() {
        breakManager.toggleManualTimer()
    }

    fun snoozeBreak() {
        breakManager.snoozeBreak()
    }

    fun dismissBreakBanner() {
        breakManager.dismissBannerTemporarily()
    }

    fun markBreakTaken() {
        breakManager.markBreakTaken()
        locationTracker.resetTripDistance()
        viewModelScope.launch { prefsRepo.incrementCompletedBreaks() }
    }

    // --- 3D Map & Navigation Actions ---
    fun toggleMap3d() {
        val next = !navRepo.state.value.is3dEnabled
        navRepo.set3dEnabled(next)
        viewModelScope.launch { prefsRepo.setMap3dEnabled(next) }
    }

    fun toggleVoiceGuidance() {
        navRepo.toggleVoiceGuidance()
    }

    fun searchDestinations(query: String, nearbyBias: Boolean) {
        val gps = locationTracker.telemetry.value
        viewModelScope.launch {
            navRepo.searchDestinations(
                query = query,
                originLat = gps.latitude,
                originLon = gps.longitude,
                nearByBias = nearbyBias,
            )
        }
    }

    fun handleExternalNavigateIntent(intent: android.content.Intent?) {
        val query = com.example.auto.GevezeAutoSupport.parseNavigateIntent(intent) ?: return
        pendingExternalQuery = query
        externalNavJob?.cancel()
        externalNavJob = viewModelScope.launch {
            val gps = locationTracker.telemetry.value
            if (gps.latitude == null || gps.longitude == null) {
                navRepo.reportMissingOrigin()
            }
            // Stay queued until a fix arrives. The activity clears the geo intent immediately,
            // so a 10 second timeout would drop the destination after the permission prompt.
            val fix = locationTracker.awaitCoordinates(timeoutMs = null) ?: return@launch
            if (pendingExternalQuery != query) return@launch
            pendingExternalQuery = null
            navRepo.clearError()
            val direct = com.example.auto.GevezeAutoSupport.suggestionFromQuery(query)
            if (direct != null) {
                startNavigationTo(direct)
                return@launch
            }
            val search = query.searchQuery?.trim().orEmpty()
            if (search.length >= 2) {
                val results = navRepo.searchDestinations(
                    query = search,
                    originLat = fix.first,
                    originLon = fix.second,
                    nearByBias = false,
                )
                results.firstOrNull()?.let { startNavigationTo(it) }
            }
        }
    }

    fun startNavigationTo(destination: NavDestinationSuggestion, onResult: (Boolean) -> Unit = {}) {
        val gps = locationTracker.telemetry.value
        lastSpokenStepKey = null
        viewModelScope.launch {
            val ok = navRepo.startNavigationTo(
                destination = destination,
                originLat = gps.latitude,
                originLon = gps.longitude,
            )
            if (ok) {
                prefsRepo.setMap3dEnabled(true)
                GevezeDriveService.start(getApplication())
            }
            onResult(ok)
        }
    }

    fun stopNavigation() {
        externalNavJob?.cancel()
        pendingExternalQuery = null
        lastSpokenStepKey = null
        tts?.stop()
        navRepo.stopNavigation()
        if (!locationTracker.hasHolder(LocationTracker.HOLDER_AUTO)) {
            GevezeDriveService.stop(getApplication())
        }
    }

    fun clearNavigationSearch() {
        navRepo.clearSearchResults()
    }

    // --- AI Driving Co-Pilot Actions ---
    fun askAiBreakAdvice() {
        selectTab(MediaTab.AI_ASSISTANT)
        sendAiPrompt("Mola zamanım geldi. Anlık hız, hava durumu ve sürüş süreme göre kısa ve güvenli bir mola önerisi ver.")
    }

    fun sendAiPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        lastUserPrompt = clean

        val priorHistory = _aiMessages.value
        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            text = clean,
            isFromUser = true,
        )
        _aiMessages.update { it + userMsg }
        _aiUiState.value = AiUiState.Loading

        val stateSnapshot = uiState.value
        val drivingContext = DrivingContextSnapshot(
            speedKmh = stateSnapshot.gpsTelemetry.speedKmh,
            locationLabel = stateSnapshot.gpsTelemetry.locationLabel,
            weatherLabel = stateSnapshot.weather.conditionLabel,
            temperatureC = stateSnapshot.weather.temperatureC,
            windKmh = stateSnapshot.weather.windKmh,
            drivingMinutes = (stateSnapshot.breakReminder.continuousDriveSeconds / 60L).toInt(),
            tripDistanceKm = stateSnapshot.breakReminder.tripDistanceKm,
            breakIntervalMinutes = stateSnapshot.breakReminder.intervalMinutes,
            isBreakDue = stateSnapshot.breakReminder.isBreakDue,
            activeMediaTitle = stateSnapshot.playback.title.takeIf { it.isNotBlank() },
        )

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val result = aiRepo.streamReply(
                userPrompt = clean,
                history = priorHistory,
                context = drivingContext,
                onChunk = { accumulated ->
                    _aiUiState.value = AiUiState.Streaming(accumulated)
                },
            )
            result.fold(
                onSuccess = { reply ->
                    val aiMsg = AiChatMessage(
                        id = UUID.randomUUID().toString(),
                        text = reply,
                        isFromUser = false,
                    )
                    _aiMessages.update { it + aiMsg }
                    _aiUiState.value = AiUiState.Idle
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Yapay zeka servisine şu anda ulaşılamıyor. Lütfen tekrar deneyin."
                    _aiUiState.value = AiUiState.Error(msg)
                },
            )
        }
    }

    fun retryLastAiPrompt() {
        val last = lastUserPrompt ?: return
        sendAiPrompt(last)
    }

    fun clearAiChat() {
        aiJob?.cancel()
        _aiMessages.value = emptyList()
        _aiUiState.value = AiUiState.Idle
        lastUserPrompt = null
    }

    // --- "Hey Geveze" Turkish Voice Assistant ---
    fun hasMicPermission(): Boolean = voiceAssistant.hasMicPermission()

    fun toggleWakeListening() {
        val enable = !voiceAssistant.state.value.wakeModeEnabled
        voiceAssistant.setWakeModeEnabled(enable)
        if (enable) {
            speakText("Hey Geveze hazır!")
            voiceAssistant.showReply("Hey Geveze hazır! Konuşabilirsiniz.")
        }
    }

    fun triggerVoiceCommand() {
        voiceAssistant.triggerManualCommand()
    }

    fun dismissVoiceOverlay() {
        voiceAssistant.dismissOverlay()
    }

    fun consumeThemePickerTrigger() {
        _openThemePickerTrigger.value = false
    }

    private fun speakText(text: String) {
        if (ttsReady && text.isNotBlank()) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "geveze_${System.currentTimeMillis()}")
        }
    }

    private fun respondByVoice(reply: String) {
        speakText(reply)
        voiceAssistant.showReply(reply)
    }

    private fun handleGevezeCommand(rawCommand: String) {
        when (val intent = GevezeCommandParser.parseCommand(rawCommand)) {
            is GevezeIntent.NavigateTo -> navigateByVoice(intent.query)
            GevezeIntent.StopNavigation -> {
                stopNavigation()
                respondByVoice("Rota kapatıldı.")
            }
            GevezeIntent.OpenYouTubeMusic -> {
                selectTab(MediaTab.YOUTUBE_MUSIC)
                respondByVoice("YouTube Music açılıyor.")
            }
            GevezeIntent.OpenYouTube -> {
                selectTab(MediaTab.YOUTUBE)
                respondByVoice("YouTube açılıyor.")
            }
            GevezeIntent.OpenDashboard -> {
                selectTab(MediaTab.DASHBOARD)
                respondByVoice("Harita ve kokpite dönüldü.")
            }
            GevezeIntent.OpenObd -> {
                selectTab(MediaTab.OBD)
                val obd = obdManager.telemetry.value
                val reply = if (obd.isConnected && obd.gearLabel != null) {
                    "Araç bilgisi açılıyor. Aktif vites ${obd.gearLabel}."
                } else {
                    "Araç vites ve OBD sayfası açılıyor."
                }
                respondByVoice(reply)
            }
            is GevezeIntent.PlayRadio -> playRadioByVoice(intent.query)
            is GevezeIntent.PlayTv -> playTvByVoice(intent.query)
            GevezeIntent.TogglePlayPause -> {
                togglePlayPause()
                respondByVoice("Medya durumu değiştirildi.")
            }
            GevezeIntent.NextChannel -> {
                playNextChannel()
                respondByVoice("Sonraki kanala geçildi.")
            }
            GevezeIntent.PreviousChannel -> {
                playPreviousChannel()
                respondByVoice("Önceki kanala geçildi.")
            }
            is GevezeIntent.SetFullscreen -> {
                val active = _localState.value.activeTab
                if (active == MediaTab.TV) {
                    _localState.update { it.copy(isTvFullscreen = intent.enabled) }
                } else if (active == MediaTab.YOUTUBE || active == MediaTab.YOUTUBE_MUSIC) {
                    _localState.update { it.copy(isYouTubeFullscreen = intent.enabled) }
                }
                respondByVoice(if (intent.enabled) "Tam ekran açıldı." else "Tam ekrandan çıkıldı.")
            }
            GevezeIntent.ReadWeather -> {
                val w = uiState.value.weather
                val msg = if (w.temperatureC != null) {
                    "Hava ${w.temperatureC.toInt()} derece, ${w.conditionLabel}."
                } else {
                    "Hava durumu şu an ${w.conditionLabel}."
                }
                respondByVoice(msg)
            }
            GevezeIntent.MarkBreakTaken -> {
                markBreakTaken()
                respondByVoice("İyi dinlenmeler, mola sayacı sıfırlandı.")
            }
            GevezeIntent.OpenThemes -> {
                _openThemePickerTrigger.value = true
                respondByVoice("Temalar açılıyor.")
            }
            GevezeIntent.NextTheme -> {
                val all = CockpitLayoutStyle.entries
                val idx = all.indexOf(uiState.value.cockpitLayoutStyle).coerceAtLeast(0)
                val next = all[(idx + 1) % all.size]
                setCockpitLayoutStyle(next)
                selectTab(MediaTab.DASHBOARD)
                respondByVoice("${next.titleTr} teması seçildi.")
            }
            GevezeIntent.MuteVoice -> {
                tts?.stop()
                if (navRepo.state.value.voiceGuidanceEnabled) {
                    navRepo.toggleVoiceGuidance()
                }
                voiceAssistant.showReply("Sessize alındı.")
            }
            is GevezeIntent.AskAi -> askAiByVoice(intent.prompt)
        }
    }

    private fun navigateByVoice(query: String) {
        val gps = locationTracker.telemetry.value
        val nearBy = query.contains("istasyonu") || query.contains("dinlenme") || query.contains("hastane")
        selectTab(MediaTab.DASHBOARD)
        viewModelScope.launch {
            val best = navRepo.searchDestinations(
                query = query,
                originLat = gps.latitude,
                originLon = gps.longitude,
                nearByBias = nearBy,
            ).firstOrNull()
            if (best == null) {
                respondByVoice("$query için sonuç bulamadım.")
                return@launch
            }
            val started = navRepo.startNavigationTo(
                destination = best,
                originLat = gps.latitude,
                originLon = gps.longitude,
            )
            if (started) {
                prefsRepo.setMap3dEnabled(true)
                lastSpokenStepKey = null
                GevezeDriveService.start(getApplication())
                respondByVoice("${best.title} için rota oluşturuldu.")
            } else {
                respondByVoice("${best.title} rotası şu an hesaplanamadı.")
            }
        }
    }

    private fun playRadioByVoice(query: String?) {
        val radios = channelsRepo.radios.value
        if (radios.isEmpty()) {
            respondByVoice("Radyo listesi henüz hazır değil.")
            return
        }
        val tr = Locale.forLanguageTag("tr-TR")
        val target = if (query.isNullOrBlank()) {
            radios.first()
        } else {
            radios.firstOrNull { it.name.lowercase(tr).contains(query) || it.category.lowercase(tr).contains(query) }
                ?: radios.first()
        }
        playRadio(target)
        respondByVoice("${target.name} açılıyor.")
    }

    private fun playTvByVoice(query: String?) {
        val tvs = channelsRepo.tvs.value
        if (tvs.isEmpty()) {
            respondByVoice("TV listesi henüz hazır değil.")
            return
        }
        val tr = Locale.forLanguageTag("tr-TR")
        val target = if (query.isNullOrBlank()) {
            tvs.first()
        } else {
            tvs.firstOrNull { it.name.lowercase(tr).contains(query) }
                ?: tvs.first()
        }
        selectTab(MediaTab.TV)
        playTv(target)
        respondByVoice("${target.name} açılıyor.")
    }

    private fun askAiByVoice(prompt: String) {
        val stateSnapshot = uiState.value
        val drivingContext = DrivingContextSnapshot(
            speedKmh = stateSnapshot.gpsTelemetry.speedKmh,
            locationLabel = stateSnapshot.gpsTelemetry.locationLabel,
            weatherLabel = stateSnapshot.weather.conditionLabel,
            temperatureC = stateSnapshot.weather.temperatureC,
            windKmh = stateSnapshot.weather.windKmh,
            drivingMinutes = (stateSnapshot.breakReminder.continuousDriveSeconds / 60L).toInt(),
            tripDistanceKm = stateSnapshot.breakReminder.tripDistanceKm,
            breakIntervalMinutes = stateSnapshot.breakReminder.intervalMinutes,
            isBreakDue = stateSnapshot.breakReminder.isBreakDue,
            activeMediaTitle = stateSnapshot.playback.title.takeIf { it.isNotBlank() },
        )
        viewModelScope.launch {
            val result = aiRepo.streamReply(
                userPrompt = "$prompt (Lütfen tek veya en fazla iki kısa Türkçe cümleyle doğrudan cevap ver.)",
                history = _aiMessages.value,
                context = drivingContext,
                onChunk = { /* spoken when complete */ },
            )
            result.fold(
                onSuccess = { reply ->
                    _aiMessages.update {
                        it + AiChatMessage(UUID.randomUUID().toString(), prompt, true) +
                            AiChatMessage(UUID.randomUUID().toString(), reply, false)
                    }
                    respondByVoice(reply)
                },
                onFailure = {
                    respondByVoice("Şu an yanıt veremedim, tekrar deneyebilirsiniz.")
                },
            )
        }
    }

    // --- Real Bluetooth ELM327 OBD-II Vehicle Diagnostics ---
    fun hasBluetoothPermission(): Boolean = obdManager.hasBluetoothPermission()
    fun isBluetoothEnabled(): Boolean = obdManager.isBluetoothEnabled()
    fun refreshObdDevices() {
        obdManager.refreshPairedDevices()
    }
    fun connectObdDevice(device: com.example.obd.ObdDeviceItem) {
        obdManager.connectToDevice(device)
    }
    fun disconnectObd() {
        obdManager.disconnect()
    }
    fun readObdTroubleCodes() {
        obdManager.readTroubleCodes()
    }
    fun clearObdTroubleCodes() {
        obdManager.clearTroubleCodes()
    }
    fun askAiAboutDtc(code: String) {
        selectTab(MediaTab.AI_ASSISTANT)
        sendAiPrompt("OBD-II arıza kodu $code nedir, olası nedenleri nelerdir ve sürücü olarak ne yapmalıyım?")
    }

    fun pauseTvForBackground() {
        mediaManager.pauseTv()
        voiceAssistant.onAppPaused()
    }

    override fun onCleared() {
        aiJob?.cancel()
        voiceAssistant.release()
        tts?.stop()
        tts?.shutdown()
        locationTracker.stopTracking(LocationTracker.HOLDER_PHONE)
        obdManager.release()
        mediaManager.release()
        super.onCleared()
    }
}
