package com.example.auto

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MessageInfo
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.Step
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.R
import com.example.YolMedyaApp
import com.example.data.LocationTracker
import com.example.data.MediaChannel
import com.example.data.NavDestinationSuggestion
import com.example.media.YolMedyaLibraryService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlin.math.roundToInt

/**
 * Primary Android Auto Car App screen: shows the live Satellite/Street map Surface
 * with turn-by-turn routing, live GPS speed & weather status, and quick Search / Radio / Layer controls.
 */
class GevezeNavigationScreen(
    carContext: CarContext,
    private val mapRenderer: GevezeCarMapRenderer,
    private val onStopNav: () -> Unit,
    initialNavigateIntent: Intent? = null,
) : Screen(carContext) {

    private val app = carContext.applicationContext as YolMedyaApp
    private val container = app.container
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var activeStyle = com.example.data.CockpitLayoutStyle.MINI_SATELLITE
    private var navigateJob: kotlinx.coroutines.Job? = null
    private var pendingNavigateQuery: GeoNavQuery? = null

    init {
        scope.launch {
            container.locationTracker.telemetry.collectLatest {
                pushSnapshot()
                invalidate()
            }
        }
        scope.launch {
            container.navigationRepository.state.collectLatest {
                pushSnapshot()
                invalidate()
            }
        }
        scope.launch {
            container.weatherRepository.weather.collectLatest {
                pushSnapshot()
                invalidate()
            }
        }
        scope.launch {
            container.breakReminderManager.state.collectLatest {
                pushSnapshot()
                invalidate()
            }
        }
        scope.launch {
            container.obdManager.telemetry.collectLatest {
                pushSnapshot()
                invalidate()
            }
        }
        scope.launch {
            container.preferencesRepository.cockpitLayoutStyle.collectLatest { style ->
                activeStyle = style
                pushSnapshot()
                invalidate()
            }
        }
        scope.launch {
            container.activePlayback.collectLatest {
                pushSnapshot()
                invalidate()
            }
        }
        handleNavigateIntent(initialNavigateIntent)
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    scope.cancel()
                }
            },
        )
    }

    fun handleNavigateIntent(intent: Intent?) {
        val query = GevezeAutoSupport.parseNavigateIntent(intent) ?: return
        pendingNavigateQuery = query
        navigateJob?.cancel()
        navigateJob = scope.launch {
            val gps = container.locationTracker.telemetry.value
            if (gps.latitude == null || gps.longitude == null) {
                container.navigationRepository.reportMissingOrigin()
                invalidate()
            }
            // Keep the geo destination queued until permission is granted and a fix arrives.
            val fix = container.locationTracker.awaitCoordinates(timeoutMs = null) ?: return@launch
            if (pendingNavigateQuery != query) return@launch
            pendingNavigateQuery = null
            container.navigationRepository.clearError()
            val direct = GevezeAutoSupport.suggestionFromQuery(query)
            if (direct != null) {
                container.navigationRepository.startNavigationTo(
                    destination = direct,
                    originLat = fix.first,
                    originLon = fix.second,
                )
                invalidate()
                return@launch
            }
            val search = query.searchQuery?.trim().orEmpty()
            if (search.length >= 2) {
                val results = container.navigationRepository.searchDestinations(
                    query = search,
                    originLat = fix.first,
                    originLon = fix.second,
                    nearByBias = false,
                )
                results.firstOrNull()?.let { dest ->
                    container.navigationRepository.startNavigationTo(
                        destination = dest,
                        originLat = fix.first,
                        originLon = fix.second,
                    )
                }
                invalidate()
            }
        }
    }

    private fun requestLocationPermission() {
        carContext.requestPermissions(
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        ) { granted, _ ->
            if (granted.isNotEmpty()) {
                container.locationTracker.startTracking(LocationTracker.HOLDER_AUTO)
                GevezeDriveService.start(carContext)
            }
            invalidate()
        }
    }

    private fun pushSnapshot() {
        mapRenderer.updateSnapshot(
            CarCockpitSnapshot(
                gps = container.locationTracker.telemetry.value,
                nav = container.navigationRepository.state.value,
                weatherTempC = container.weatherRepository.weather.value.temperatureC,
                breakState = container.breakReminderManager.state.value,
                obd = container.obdManager.telemetry.value,
                playback = container.activePlayback.value,
                layoutStyle = activeStyle,
                is3dMode = mapRenderer.is3dMode,
                isDarkMode = carContext.isDarkMode,
            ),
        )
    }

    override fun onGetTemplate(): Template {
        if (!container.locationTracker.hasLocationPermission()) {
            return MessageTemplate.Builder(carContext.getString(R.string.car_location_needed))
                .setTitle("Geveze")
                .addAction(
                    Action.Builder()
                        .setTitle(carContext.getString(R.string.car_grant_location))
                        .setOnClickListener { requestLocationPermission() }
                        .build(),
                )
                .build()
        }

        val gps = container.locationTracker.telemetry.value
        val nav = container.navigationRepository.state.value
        val weather = container.weatherRepository.weather.value
        val breakState = container.breakReminderManager.state.value

        val searchIcon = androidx.car.app.model.CarIcon.Builder(
            androidx.core.graphics.drawable.IconCompat.createWithResource(carContext, com.example.R.drawable.ic_car_search),
        ).build()
        val radioIcon = androidx.car.app.model.CarIcon.Builder(
            androidx.core.graphics.drawable.IconCompat.createWithResource(carContext, com.example.R.drawable.ic_car_radio),
        ).build()
        val layersIcon = androidx.car.app.model.CarIcon.Builder(
            androidx.core.graphics.drawable.IconCompat.createWithResource(carContext, com.example.R.drawable.ic_car_layers),
        ).build()
        val mode3dIcon = androidx.car.app.model.CarIcon.Builder(
            androidx.core.graphics.drawable.IconCompat.createWithResource(carContext, com.example.R.drawable.ic_car_3d),
        ).setTint(
            if (mapRenderer.is3dMode) CarColor.createCustom(0xFF22D3EE.toInt(), 0xFF22D3EE.toInt())
            else CarColor.DEFAULT,
        ).build()
        val zoomInIcon = androidx.car.app.model.CarIcon.Builder(
            androidx.core.graphics.drawable.IconCompat.createWithResource(carContext, com.example.R.drawable.ic_car_zoom_in),
        ).build()
        val zoomOutIcon = androidx.car.app.model.CarIcon.Builder(
            androidx.core.graphics.drawable.IconCompat.createWithResource(carContext, com.example.R.drawable.ic_car_zoom_out),
        ).build()
        val recenterIcon = androidx.car.app.model.CarIcon.Builder(
            androidx.core.graphics.drawable.IconCompat.createWithResource(carContext, com.example.R.drawable.ic_car_recenter),
        ).build()

        // Compliant ActionStrip: max 4 buttons, at most 1-2 with title
        val topActions = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setIcon(searchIcon)
                    .setTitle("Ara")
                    .setOnClickListener {
                        screenManager.push(GevezeSearchScreen(carContext))
                    }
                    .build(),
            )
            .addAction(
                Action.Builder()
                    .setIcon(radioIcon)
                    .setOnClickListener {
                        screenManager.push(GevezeRadioScreen(carContext))
                    }
                    .build(),
            )
            .apply {
                if (nav.activeRoute != null) {
                    addAction(
                        Action.Builder()
                            .setTitle("Bitir")
                            .setOnClickListener {
                                navigateJob?.cancel()
                                pendingNavigateQuery = null
                                onStopNav()
                            }
                            .build(),
                    )
                } else {
                    addAction(
                        Action.Builder()
                            .setIcon(layersIcon)
                            .setOnClickListener {
                                mapRenderer.toggleLayer()
                                invalidate()
                            }
                            .build(),
                    )
                }
            }
            .addAction(
                Action.Builder()
                    .setIcon(mode3dIcon)
                    .setOnClickListener {
                        mapRenderer.toggle3dMode()
                        invalidate()
                    }
                    .build(),
            )
            .build()

        // Compliant MapActionStrip: max 4 ICON-ONLY buttons + Action.PAN for gestures
        val mapActions = ActionStrip.Builder()
            .addAction(Action.PAN)
            .addAction(
                Action.Builder()
                    .setIcon(zoomInIcon)
                    .setOnClickListener { mapRenderer.zoomIn() }
                    .build(),
            )
            .addAction(
                Action.Builder()
                    .setIcon(zoomOutIcon)
                    .setOnClickListener { mapRenderer.zoomOut() }
                    .build(),
            )
            .addAction(
                Action.Builder()
                    .setIcon(recenterIcon)
                    .setOnClickListener { mapRenderer.recenter() }
                    .build(),
            )
            .build()

        val builder = NavigationTemplate.Builder()
            .setActionStrip(topActions)
            .setMapActionStrip(mapActions)
            .setPanModeListener { /* pan gestures automatically routed to SurfaceCallback */ }
            .setBackgroundColor(CarColor.createCustom(0xFF0A161A.toInt(), 0xFF0A161A.toInt()))

        val activeRoute = nav.activeRoute
        if (activeRoute != null) {
            val nextStep = nav.nextStep
            val carStep = Step.Builder(nextStep?.instructionTr ?: activeRoute.destinationTitle)
                .setManeuver(GevezeAutoSupport.mapManeuver(nextStep))
                .setRoad(nextStep?.roadName.orEmpty())
                .build()

            builder.setNavigationInfo(
                RoutingInfo.Builder()
                    .setCurrentStep(carStep, GevezeAutoSupport.distanceForCar(nav.distanceToNextTurnMeters))
                    .setLoading(nav.isRouting)
                    .build(),
            )
            builder.setDestinationTravelEstimate(GevezeAutoSupport.travelEstimate(nav))
        } else if (nav.isRouting) {
            builder.setNavigationInfo(
                RoutingInfo.Builder()
                    .setLoading(true)
                    .build(),
            )
        } else {
            val obd = container.obdManager.telemetry.value
            val speedText = "${(obd.speedKmh ?: gps.speedKmh.roundToInt())} km/s"
            val tempText = weather.temperatureC?.let { "${it.roundToInt()}°C" } ?: "--°C"
            val breakText = if (breakState.isBreakDue) "MOLA!" else "${(breakState.remainingSeconds / 60L)} dk"
            val title = if (obd.isConnected && !obd.gearLabel.isNullOrBlank()) {
                "Vites ${obd.gearLabel} • $speedText"
            } else if (!gps.locationLabel.isNullOrBlank()) {
                gps.locationLabel
            } else {
                "Geveze • ${activeStyle.titleTr}"
            }
            val sub = if (obd.isConnected) {
                "${obd.rpm ?: 0} d/d • $tempText • $breakText"
            } else {
                "$speedText • $tempText • $breakText"
            }
            builder.setNavigationInfo(
                MessageInfo.Builder(title)
                    .setText(sub)
                    .build(),
            )
        }

        return builder.build()
    }
}

/**
 * Android Auto destination search powered by Geveze's real Nominatim + OSRM navigation backend.
 */
class GevezeSearchScreen(carContext: CarContext) : Screen(carContext) {
    private val app = carContext.applicationContext as YolMedyaApp
    private val navRepo = app.container.navigationRepository
    private val locationTracker = app.container.locationTracker
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var currentQuery: String = ""
    private var results: List<NavDestinationSuggestion> = emptyList()
    private var isLoading: Boolean = false

    private val quickPresets = listOf(
        "Dinlenme tesisi",
        "Akaryakıt istasyonu",
        "Hastane",
        "Ankara",
        "İstanbul",
        "İzmir",
    )

    override fun onGetTemplate(): Template {
        val listBuilder = ItemList.Builder()
        if (currentQuery.isBlank() && results.isEmpty()) {
            quickPresets.forEach { preset ->
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle(preset)
                        .addText("Hızlı rota araması")
                        .setOnClickListener { runSearch(preset) }
                        .build(),
                )
            }
        } else {
            results.take(6).forEach { dest ->
                val distLabel = dest.distanceKm?.let { "${"%.1f".format(it)} km • " }.orEmpty()
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle(dest.title)
                        .addText("$distLabel${dest.subtitle}")
                        .setOnClickListener { startRoute(dest) }
                        .build(),
                )
            }
            if (results.isEmpty() && !isLoading) {
                listBuilder.setNoItemsMessage("Sonuç bulunamadı. Farklı bir yer adı deneyin.")
            }
        }

        return SearchTemplate.Builder(
            object : SearchTemplate.SearchCallback {
                override fun onSearchTextChanged(searchText: String) {
                    currentQuery = searchText
                }

                override fun onSearchSubmitted(searchText: String) {
                    runSearch(searchText)
                }
            },
        )
            .setHeaderAction(Action.BACK)
            .setInitialSearchText(currentQuery)
            .setSearchHint("Ankara, dinlenme tesisi, akaryakıt…")
            .setLoading(isLoading)
            .setItemList(listBuilder.build())
            .build()
    }

    private fun runSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        currentQuery = clean
        isLoading = true
        invalidate()
        val gps = locationTracker.telemetry.value
        scope.launch {
            results = navRepo.searchDestinations(
                query = clean,
                originLat = gps.latitude,
                originLon = gps.longitude,
                nearByBias = clean.contains("istasyon", true) || clean.contains("dinlenme", true) || clean.contains("hastane", true),
            )
            isLoading = false
            invalidate()
        }
    }

    private fun startRoute(dest: NavDestinationSuggestion) {
        val gps = locationTracker.telemetry.value
        isLoading = true
        invalidate()
        scope.launch {
            val started = navRepo.startNavigationTo(
                destination = dest,
                originLat = gps.latitude,
                originLon = gps.longitude,
            )
            isLoading = false
            if (started) {
                GevezeDriveService.start(carContext)
                screenManager.pop()
            } else {
                invalidate()
            }
        }
    }
}

/**
 * In-car live Turkish Radio station picker connected to YolMedyaLibraryService (Media3).
 */
class GevezeRadioScreen(carContext: CarContext) : Screen(carContext) {
    private val app = carContext.applicationContext as YolMedyaApp
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var radios = app.container.channelsRepository.radios.value

    init {
        scope.launch {
            app.container.channelsRepository.radios.collectLatest { latest ->
                radios = latest
                invalidate()
            }
        }
        scope.launch {
            runCatching { app.container.channelsRepository.refreshRadiosByPopularity() }
        }
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    scope.cancel()
                }
            },
        )
    }

    override fun onGetTemplate(): Template {
        if (radios.isEmpty()) {
            return MessageTemplate.Builder("Radyo listesi yükleniyor…")
                .setTitle("Geveze Radyo")
                .setHeaderAction(Action.BACK)
                .build()
        }

        val listBuilder = ItemList.Builder()
        radios.take(6).forEachIndexed { idx, channel ->
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("#${idx + 1} ${channel.name}")
                    .addText("${channel.category} • ${channel.badgeText}")
                    .setOnClickListener {
                        playStation(channel)
                        screenManager.pop()
                    }
                    .build(),
            )
        }

        return ListTemplate.Builder()
            .setTitle("Türkiye Canlı Radyolar")
            .setHeaderAction(Action.BACK)
            .setSingleList(listBuilder.build())
            .build()
    }

    private fun playStation(channel: MediaChannel) {
        app.container.activePlayback.value = com.example.data.ActivePlayback(
            kind = com.example.data.ActiveMediaKind.RADIO,
            channelId = channel.id,
            title = channel.name,
            subtitle = "${channel.category} • ${channel.badgeText}",
            isPlaying = true,
            isBuffering = true,
        )
        val token = SessionToken(carContext, ComponentName(carContext, YolMedyaLibraryService::class.java))
        val future = MediaController.Builder(carContext, token).buildAsync()
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    val extras = Bundle().apply {
                        putString(YolMedyaLibraryService.EXTRA_CHANNEL_ID, channel.id)
                        putString(YolMedyaLibraryService.EXTRA_STREAM_URL, channel.streamUrl)
                    }
                    val item = MediaItem.Builder()
                        .setMediaId(channel.id)
                        .setUri(Uri.parse(channel.streamUrl))
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(channel.name)
                                .setArtist(channel.subtitle)
                                .setGenre(channel.category)
                                .setIsPlayable(true)
                                .setIsBrowsable(false)
                                .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                                .setExtras(extras)
                                .build(),
                        )
                        .build()
                    controller.setMediaItem(item)
                    controller.prepare()
                    controller.play()
                    app.container.activePlayback.value = app.container.activePlayback.value.copy(
                        isPlaying = true,
                        isBuffering = false,
                        errorMessage = null,
                    )
                }.onFailure {
                    app.container.activePlayback.value = app.container.activePlayback.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "Yayın başlatılamadı",
                    )
                }
            },
            ContextCompat.getMainExecutor(carContext),
        )
    }
}
