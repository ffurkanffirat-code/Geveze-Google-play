package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RoundaboutLeft
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Straight
import androidx.compose.material.icons.outlined.TurnLeft
import androidx.compose.material.icons.outlined.TurnRight
import androidx.compose.material.icons.outlined.TurnSlightLeft
import androidx.compose.material.icons.outlined.TurnSlightRight
import androidx.compose.material.icons.outlined.UTurnLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.GpsTelemetry
import com.example.data.ManeuverType
import com.example.data.MapDisplayMode
import com.example.data.MapPaletteMode
import com.example.data.NavigationState
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.NavBlue
import com.example.ui.theme.SmokedGlassBorder
import com.example.ui.theme.SmokedGlassSlate
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// Center on central Turkey road network (Ankara/Kızılay) at street zoom when GPS fix isn't acquired yet
private val DEFAULT_TURKEY_POINT = GeoPoint(39.92077, 32.85411)

enum class MapLayerStyle(val labelTr: String) {
    STREET("2B"),
    CARTO("3B"),
    SATELLITE("Uydu"),
}

class LiveMapHandle internal constructor(
    private val onZoomIn: () -> Unit,
    private val onZoomOut: () -> Unit,
    private val onRecenter: () -> Unit,
    private val onCycleLayer: () -> Unit,
) {
    fun zoomIn() = onZoomIn()
    fun zoomOut() = onZoomOut()
    fun recenter() = onRecenter()
    fun cycleLayer() = onCycleLayer()
}

private val ESRI_SATELLITE_TILES: OnlineTileSourceBase = object : OnlineTileSourceBase(
    "EsriWorldImagery",
    0,
    18,
    256,
    "",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"),
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        // ArcGIS REST tiles use {z}/{y}/{x} order
        return "$baseUrl$z/$y/$x"
    }
}

private val APPLE_VOYAGER_TILES = XYTileSource(
    "CartoVoyagerApple",
    0,
    19,
    256,
    ".png",
    arrayOf(
        "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
        "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
        "https://c.basemaps.cartocdn.com/rastertiles/voyager/",
    ),
    "© OpenStreetMap © CARTO",
)

private val CARTO_DARK_TILES = XYTileSource(
    "CartoDarkMatter",
    0,
    19,
    256,
    ".png",
    arrayOf(
        "https://a.basemaps.cartocdn.com/dark_all/",
        "https://b.basemaps.cartocdn.com/dark_all/",
        "https://c.basemaps.cartocdn.com/dark_all/",
    ),
    "© OpenStreetMap © CARTO",
)

/**
 * Soft Apple Maps-inspired daytime palette: crisp alabaster roads, subtle warm land,
 * calm sage-mint parks, and pastel sky-blue waterways.
 */
private fun createAppleLightFilter(): ColorMatrixColorFilter {
    val matrix = ColorMatrix(
        floatArrayOf(
            0.97f, 0.01f, 0.02f, 0f, 8f,
            0.01f, 0.98f, 0.02f, 0f, 8f,
            0.01f, 0.02f, 1.03f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    return ColorMatrixColorFilter(matrix)
}

/**
 * Apple Maps Night-inspired slate-navy palette lifting Carto Dark Matter away from harsh pure black.
 */
private fun createAppleDarkFilter(): ColorMatrixColorFilter {
    val matrix = ColorMatrix(
        floatArrayOf(
            1.12f, 0.03f, 0.05f, 0f, 14f,
            0.02f, 1.15f, 0.06f, 0f, 20f,
            0.03f, 0.06f, 1.32f, 0f, 34f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    return ColorMatrixColorFilter(matrix)
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun LiveMapView(
    telemetry: GpsTelemetry,
    isDarkMode: Boolean,
    seamlesslyBlended: Boolean = false,
    navigationState: NavigationState = NavigationState(),
    initialLayer: MapLayerStyle = MapLayerStyle.STREET,
    displayMode: MapDisplayMode? = null,
    paletteMode: MapPaletteMode = MapPaletteMode.AUTO,
    hideBuiltInChrome: Boolean = false,
    onToggle3d: () -> Unit = {},
    onOpenNavSearch: () -> Unit = {},
    onStopNavigation: () -> Unit = {},
    onToggleVoiceGuidance: () -> Unit = {},
    onMapHandleReady: ((LiveMapHandle) -> Unit)? = null,
    onLayerChanged: ((MapLayerStyle) -> Unit)? = null,
    onFollowGpsChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var followGps by remember { mutableStateOf(true) }
    var layerIndex by remember(initialLayer) { mutableIntStateOf(MapLayerStyle.entries.indexOf(initialLayer).coerceAtLeast(0)) }
    val activeLayer = when (displayMode) {
        MapDisplayMode.TWO_D -> MapLayerStyle.STREET
        MapDisplayMode.THREE_D -> MapLayerStyle.CARTO
        MapDisplayMode.SATELLITE -> MapLayerStyle.SATELLITE
        null -> MapLayerStyle.entries[layerIndex % MapLayerStyle.entries.size]
    }
    val useDarkTiles = when (paletteMode) {
        MapPaletteMode.APPLE_LIGHT -> false
        MapPaletteMode.APPLE_DARK -> true
        MapPaletteMode.AUTO -> isDarkMode
    }
    val is3dVisual = displayMode == MapDisplayMode.THREE_D || (displayMode == null && navigationState.is3dEnabled && activeLayer != MapLayerStyle.SATELLITE)
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    val userMarkerRef = remember { mutableStateOf<Marker?>(null) }
    val destMarkerRef = remember { mutableStateOf<Marker?>(null) }
    val routeGlowRef = remember { mutableStateOf<Polyline?>(null) }
    val routeCoreRef = remember { mutableStateOf<Polyline?>(null) }
    val lastRouteKey = remember { mutableStateOf<String?>(null) }
    val lastAppliedLayer = remember { mutableStateOf<Pair<MapLayerStyle, Boolean>?>(null) }
    val initialCenterApplied = remember { mutableStateOf(false) }

    val appleLightFilter = remember { createAppleLightFilter() }
    val appleDarkFilter = remember { createAppleDarkFilter() }
    val navPuckIcon = remember(context) { createNavigationPuckDrawable(context) }
    val destinationPin = remember(context) {
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setSize(42, 42)
            setColor(AndroidColor.rgb(255, 77, 90))
            setStroke(7, AndroidColor.WHITE)
        }
    }

    val currentTelemetry = androidx.compose.runtime.rememberUpdatedState(telemetry)
    val currentOnFollowChanged = androidx.compose.runtime.rememberUpdatedState(onFollowGpsChanged)
    val currentOnLayerChanged = androidx.compose.runtime.rememberUpdatedState(onLayerChanged)

    androidx.compose.runtime.LaunchedEffect(onMapHandleReady, mapViewRef, initialLayer) {
        val handle = LiveMapHandle(
            onZoomIn = { mapViewRef?.controller?.zoomIn() },
            onZoomOut = { mapViewRef?.controller?.zoomOut() },
            onRecenter = {
                followGps = true
                currentOnFollowChanged.value?.invoke(true)
                val t = currentTelemetry.value
                val lat = t.latitude
                val lon = t.longitude
                if (lat != null && lon != null) {
                    mapViewRef?.controller?.setZoom(15.8)
                    mapViewRef?.controller?.animateTo(GeoPoint(lat, lon))
                } else {
                    mapViewRef?.controller?.setZoom(if (initialLayer == MapLayerStyle.SATELLITE) 11.4 else 12.2)
                    mapViewRef?.controller?.animateTo(DEFAULT_TURKEY_POINT)
                }
            },
            onCycleLayer = {
                val nextIdx = (layerIndex + 1) % MapLayerStyle.entries.size
                layerIndex = nextIdx
                currentOnLayerChanged.value?.invoke(MapLayerStyle.entries[nextIdx])
            },
        )
        onMapHandleReady?.invoke(handle)
    }

    androidx.compose.runtime.LaunchedEffect(activeLayer) {
        onLayerChanged?.invoke(activeLayer)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val mapContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (useDarkTiles) Color(0xFF151F2E) else Color(0xFFF2F1EC)),
        ) {
            // Native hardware-safe MapView (no destructive rotationX clipping inside AndroidView)
            AndroidView(
                modifier = if (seamlesslyBlended) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))
                },
                factory = { ctx ->
                    MapView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(if (isDarkMode) AndroidColor.rgb(14, 22, 36) else AndroidColor.rgb(230, 237, 245))
                        setUseDataConnection(true)
                        setMultiTouchControls(true)
                        isTilesScaledToDpi = true
                        isHorizontalMapRepetitionEnabled = false
                        isVerticalMapRepetitionEnabled = false
                        minZoomLevel = 3.0
                        maxZoomLevel = 19.0
                        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)

                        when (activeLayer) {
                            MapLayerStyle.STREET, MapLayerStyle.CARTO -> {
                                setTileSource(if (useDarkTiles) CARTO_DARK_TILES else APPLE_VOYAGER_TILES)
                                overlayManager.tilesOverlay.setColorFilter(if (useDarkTiles) appleDarkFilter else appleLightFilter)
                            }
                            MapLayerStyle.SATELLITE -> {
                                setTileSource(ESRI_SATELLITE_TILES)
                                overlayManager.tilesOverlay.setColorFilter(null)
                            }
                        }
                        overlayManager.tilesOverlay.loadingBackgroundColor =
                            if (useDarkTiles) AndroidColor.rgb(21, 31, 46) else AndroidColor.rgb(242, 241, 236)
                        overlayManager.tilesOverlay.loadingLineColor =
                            if (useDarkTiles) AndroidColor.rgb(38, 55, 78) else AndroidColor.rgb(220, 226, 232)
                        lastAppliedLayer.value = activeLayer to useDarkTiles

                        val startPt = if (telemetry.latitude != null && telemetry.longitude != null) {
                            GeoPoint(telemetry.latitude, telemetry.longitude)
                        } else {
                            DEFAULT_TURKEY_POINT
                        }
                        val startZoom = if (telemetry.hasFix) {
                            if (is3dVisual) 16.5 else 15.6
                        } else if (activeLayer == MapLayerStyle.SATELLITE) {
                            11.4
                        } else if (is3dVisual) {
                            13.1
                        } else {
                            12.2
                        }
                        controller.setZoom(startZoom)
                        controller.setCenter(startPt)

                        // Apple Maps crisp electric blue route with soft outer glow
                        val glowLine = Polyline(this).apply {
                            outlinePaint.color = AndroidColor.argb(115, 0, 122, 255)
                            outlinePaint.strokeWidth = 26f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                            isEnabled = false
                        }
                        val coreLine = Polyline(this).apply {
                            outlinePaint.color = AndroidColor.rgb(36, 155, 255)
                            outlinePaint.strokeWidth = 11f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                            isEnabled = false
                        }
                        val destMarker = Marker(this).apply {
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = destinationPin
                            isEnabled = false
                        }
                        val userMarker = Marker(this).apply {
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = navPuckIcon
                            title = "Konumunuz"
                            position = startPt
                            isEnabled = telemetry.hasFix
                        }

                        overlays.add(glowLine)
                        overlays.add(coreLine)
                        overlays.add(destMarker)
                        overlays.add(userMarker)

                        routeGlowRef.value = glowLine
                        routeCoreRef.value = coreLine
                        destMarkerRef.value = destMarker
                        userMarkerRef.value = userMarker

                        var downX = 0f
                        var downY = 0f
                        setOnTouchListener { _, event ->
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    downX = event.x
                                    downY = event.y
                                }
                                MotionEvent.ACTION_MOVE -> {
                                    val dx = abs(event.x - downX)
                                    val dy = abs(event.y - downY)
                                    if (dx > 20f || dy > 20f) {
                                        if (followGps) {
                                            followGps = false
                                            currentOnFollowChanged.value?.invoke(false)
                                        }
                                    }
                                }
                            }
                            false
                        }

                        mapViewRef = this
                        onResume()

                        // Guarantee valid center/zoom after initial View measure pass
                        post {
                            if (!initialCenterApplied.value) {
                                initialCenterApplied.value = true
                                controller.setZoom(startZoom)
                                controller.setCenter(startPt)
                                invalidate()
                            }
                        }
                    }
                },
                update = { view ->
                    // Apply selected Apple Maps tile style, 2B/3B/Uydu layer & palette
                    val desiredKey = activeLayer to useDarkTiles
                    if (lastAppliedLayer.value != desiredKey) {
                        lastAppliedLayer.value = desiredKey
                        when (activeLayer) {
                            MapLayerStyle.STREET, MapLayerStyle.CARTO -> {
                                view.setTileSource(if (useDarkTiles) CARTO_DARK_TILES else APPLE_VOYAGER_TILES)
                                view.overlayManager.tilesOverlay.setColorFilter(if (useDarkTiles) appleDarkFilter else appleLightFilter)
                            }
                            MapLayerStyle.SATELLITE -> {
                                view.setTileSource(ESRI_SATELLITE_TILES)
                                view.overlayManager.tilesOverlay.setColorFilter(null)
                            }
                        }
                        view.invalidate()
                    }

                    // Update active navigation route polyline & destination pin
                    val route = navigationState.activeRoute
                    val routeKey = route?.let { "${it.destinationTitle}_${it.polyline.size}_${it.totalDistanceMeters}" }
                    if (routeKey != lastRouteKey.value) {
                        lastRouteKey.value = routeKey
                        if (route != null && route.polyline.isNotEmpty()) {
                            val pts = route.polyline.map { GeoPoint(it.latitude, it.longitude) }
                            routeGlowRef.value?.apply {
                                setPoints(pts)
                                isEnabled = true
                            }
                            routeCoreRef.value?.apply {
                                setPoints(pts)
                                isEnabled = true
                            }
                            destMarkerRef.value?.apply {
                                position = GeoPoint(route.destinationPoint.latitude, route.destinationPoint.longitude)
                                title = route.destinationTitle
                                isEnabled = true
                            }
                            followGps = true
                            view.controller.setZoom(15.2)
                            view.controller.animateTo(pts.first())
                        } else {
                            routeGlowRef.value?.isEnabled = false
                            routeCoreRef.value?.isEnabled = false
                            destMarkerRef.value?.isEnabled = false
                        }
                        view.invalidate()
                    }

                    // Update live GPS marker + heading-up 3D driving orientation
                    val lat = telemetry.latitude
                    val lon = telemetry.longitude
                    if (telemetry.hasFix && lat != null && lon != null) {
                        val pt = GeoPoint(lat, lon)
                        userMarkerRef.value?.apply {
                            isEnabled = true
                            position = pt
                            rotation = if (navigationState.is3dEnabled) 0f else -telemetry.headingDeg
                        }
                        if (followGps) {
                            if (view.zoomLevelDouble < 13.0) {
                                view.controller.setZoom(if (navigationState.isNavigating) 16.2 else 15.6)
                            }
                            if (navigationState.is3dEnabled && (telemetry.speedKmh >= 4f || navigationState.isNavigating)) {
                                view.mapOrientation = -telemetry.headingDeg
                            } else if (!navigationState.is3dEnabled) {
                                view.mapOrientation = 0f
                            }
                            view.controller.animateTo(pt)
                        }
                        view.invalidate()
                    } else if (!navigationState.is3dEnabled && view.mapOrientation != 0f) {
                        view.mapOrientation = 0f
                        view.invalidate()
                    }
                },
                onRelease = { view ->
                    runCatching {
                        view.onPause()
                        view.onDetach()
                    }
                    if (mapViewRef === view) {
                        mapViewRef = null
                    }
                },
            )

            // Subtle depth vignette for 3D driving feel without obstructing map roads or labels
            if (!hideBuiltInChrome && navigationState.is3dEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                0.0f to (if (isDarkMode) Color(0x88060A12) else Color(0x55DCE7F5)),
                                1.0f to Color.Transparent,
                            ),
                        ),
                )
            }

            // Gentle outer-edge blend for panoramic cockpit (keeps the map bright and readable!)
            if (seamlesslyBlended) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to Color.Transparent,
                                0.72f to Color.Transparent,
                                0.92f to Color(0xA606080B),
                                1.0f to Color(0xF006080B),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.80f to Color.Transparent,
                                1.0f to Color(0xBA06080B),
                            ),
                        ),
                )
            }

            if (!hideBuiltInChrome) {
            // Top-left HUD: Turn-by-turn Maneuver card when navigating, OR sleek location badge when idle
            val activeRoute = navigationState.activeRoute
            if (activeRoute != null) {
                val nextStep = navigationState.nextStep
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 12.dp, end = 70.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = if (navigationState.arrived) Color(0xE80A3322) else Color(0xEB0F2442),
                    border = BorderStroke(
                        1.5.dp,
                        if (navigationState.arrived) ActiveEmerald else NavBlue.copy(alpha = 0.85f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (navigationState.arrived) ActiveEmerald.copy(alpha = 0.25f)
                                    else NavBlue.copy(alpha = 0.28f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (navigationState.arrived) Icons.Outlined.Flag else maneuverIcon(nextStep?.maneuver),
                                contentDescription = "Dönüş yönü",
                                tint = if (navigationState.arrived) ActiveEmerald else Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = if (navigationState.arrived) {
                                    "Hedefe Ulaştınız!"
                                } else {
                                    formatDistance(navigationState.distanceToNextTurnMeters)
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                            )
                            Text(
                                text = if (navigationState.arrived) {
                                    activeRoute.destinationTitle
                                } else {
                                    nextStep?.instructionTr ?: activeRoute.destinationTitle
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 12.dp, end = 70.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenNavSearch),
                    shape = RoundedCornerShape(16.dp),
                    color = SmokedGlassSlate,
                    border = BorderStroke(1.dp, SmokedGlassBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NavBlue.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Navigation,
                                contentDescription = null,
                                tint = NavBlue,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = when {
                                    !telemetry.locationLabel.isNullOrBlank() -> telemetry.locationLabel
                                    telemetry.hasFix && telemetry.latitude != null && telemetry.longitude != null ->
                                        "%.4f, %.4f".format(telemetry.latitude, telemetry.longitude)
                                    else -> "Ankara • Canlı Harita"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (telemetry.hasFix) "GPS Aktif" else "Rota için dokun",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (telemetry.hasFix) ActiveEmerald else NavBlue,
                                )
                                telemetry.accuracyMeters?.let { acc ->
                                    Text(
                                        text = "• ±${acc.roundToInt()}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Top-right vertical stack: 3D/2D Mode, Layer Switcher, Route Search, Voice Toggle
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (navigationState.is3dEnabled) NavBlue else SmokedGlassSlate,
                    border = BorderStroke(1.dp, if (navigationState.is3dEnabled) NavBlue else SmokedGlassBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggle3d)
                        .testTag("map_3d_toggle"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (navigationState.is3dEnabled) "3D" else "2D",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (navigationState.is3dEnabled) Color(0xFF031420) else Color.White,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = SmokedGlassSlate,
                    border = BorderStroke(1.dp, SmokedGlassBorder),
                ) {
                    IconButton(
                        onClick = { layerIndex = (layerIndex + 1) % MapLayerStyle.entries.size },
                        modifier = Modifier.testTag("map_layer_toggle"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Layers,
                            contentDescription = "Harita katmanı: ${activeLayer.labelTr}",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = SmokedGlassSlate,
                    border = BorderStroke(1.dp, SmokedGlassBorder),
                ) {
                    IconButton(
                        onClick = onOpenNavSearch,
                        modifier = Modifier.testTag("map_search_route_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Rota ara",
                            tint = AmberGlow,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (activeRoute != null) {
                    Surface(
                        shape = CircleShape,
                        color = SmokedGlassSlate,
                        border = BorderStroke(1.dp, SmokedGlassBorder),
                    ) {
                        IconButton(
                            onClick = onToggleVoiceGuidance,
                            modifier = Modifier.testTag("map_voice_toggle_btn"),
                        ) {
                            Icon(
                                imageVector = if (navigationState.voiceGuidanceEnabled) {
                                    Icons.AutoMirrored.Outlined.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Outlined.VolumeOff
                                },
                                contentDescription = "Sesli yönlendirme",
                                tint = if (navigationState.voiceGuidanceEnabled) ActiveEmerald else Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Bottom strip: Active ETA bar when navigating, OR sleek map zoom/recenter buttons + layer badge
            val bottomOffset = if (seamlesslyBlended) 62.dp else 10.dp
            if (activeRoute != null) {
                val etaText = remember(navigationState.etaMillis) {
                    if (navigationState.etaMillis > 0L) {
                        SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR")).format(Date(navigationState.etaMillis))
                    } else {
                        "--:--"
                    }
                }
                val remMin = (navigationState.remainingDurationSeconds / 60.0).roundToInt().coerceAtLeast(1)
                val remKm = navigationState.remainingDistanceMeters / 1000.0
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, end = 12.dp, bottom = bottomOffset),
                    shape = RoundedCornerShape(16.dp),
                    color = SmokedGlassSlate,
                    border = BorderStroke(1.dp, NavBlue.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column {
                            Text(
                                text = if (navigationState.arrived) "Tamamlandı" else "$remMin dk",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ActiveEmerald,
                            )
                            Text(
                                text = "$etaText • ${"%.1f".format(remKm)} km",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                        IconButton(
                            onClick = {
                                followGps = true
                                telemetry.latitude?.let { lat ->
                                    telemetry.longitude?.let { lon ->
                                        mapViewRef?.controller?.setZoom(16.2)
                                        mapViewRef?.controller?.animateTo(GeoPoint(lat, lon))
                                    }
                                }
                            },
                            modifier = Modifier.testTag("map_recenter"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MyLocation,
                                contentDescription = stringResource(R.string.map_recenter),
                                tint = if (followGps) NavBlue else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onStopNavigation,
                            modifier = Modifier.testTag("map_stop_nav_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Rotayı kapat",
                                tint = LiveCrimson,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = bottomOffset),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = SmokedGlassSlate,
                        border = BorderStroke(1.dp, SmokedGlassBorder),
                    ) {
                        IconButton(
                            onClick = { mapViewRef?.controller?.zoomIn() },
                            modifier = Modifier.testTag("map_zoom_in"),
                        ) {
                            Icon(Icons.Outlined.Add, "Yakınlaştır", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = SmokedGlassSlate,
                        border = BorderStroke(1.dp, SmokedGlassBorder),
                    ) {
                        IconButton(
                            onClick = { mapViewRef?.controller?.zoomOut() },
                            modifier = Modifier.testTag("map_zoom_out"),
                        ) {
                            Icon(Icons.Outlined.Remove, "Uzaklaştır", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (followGps && telemetry.hasFix) NavBlue else SmokedGlassSlate,
                        border = BorderStroke(1.dp, SmokedGlassBorder),
                    ) {
                        IconButton(
                            onClick = {
                                followGps = true
                                val lat = telemetry.latitude
                                val lon = telemetry.longitude
                                if (lat != null && lon != null) {
                                    mapViewRef?.controller?.setZoom(15.8)
                                    mapViewRef?.controller?.animateTo(GeoPoint(lat, lon))
                                } else {
                                    mapViewRef?.controller?.setZoom(12.2)
                                    mapViewRef?.controller?.animateTo(DEFAULT_TURKEY_POINT)
                                }
                            },
                            modifier = Modifier.testTag("map_recenter"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MyLocation,
                                contentDescription = stringResource(R.string.map_recenter),
                                tint = if (followGps && telemetry.hasFix) Color(0xFF04131A) else Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xB8090F18),
                        border = BorderStroke(1.dp, SmokedGlassBorder),
                    ) {
                        Text(
                            text = activeLayer.labelTr,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            }
        }
    }

    if (seamlesslyBlended) {
        Box(modifier = modifier) { mapContent() }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, SmokedGlassBorder),
        ) {
            mapContent()
        }
    }
}

private fun maneuverIcon(type: ManeuverType?): ImageVector = when (type) {
    ManeuverType.TURN_LEFT -> Icons.Outlined.TurnLeft
    ManeuverType.TURN_RIGHT -> Icons.Outlined.TurnRight
    ManeuverType.SLIGHT_LEFT -> Icons.Outlined.TurnSlightLeft
    ManeuverType.SLIGHT_RIGHT -> Icons.Outlined.TurnSlightRight
    ManeuverType.ROUNDABOUT -> Icons.Outlined.RoundaboutLeft
    ManeuverType.UTURN -> Icons.Outlined.UTurnLeft
    ManeuverType.ARRIVE -> Icons.Outlined.Flag
    else -> Icons.Outlined.Straight
}

private fun formatDistance(meters: Double): String {
    return if (meters >= 1000.0) {
        "${"%.1f".format(meters / 1000.0)} km"
    } else {
        val rounded = ((meters / 10.0).roundToInt() * 10).coerceAtLeast(10)
        "$rounded m"
    }
}

private fun createNavigationPuckDrawable(context: android.content.Context): BitmapDrawable {
    val size = 84
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = size / 2f
    val cy = size / 2f

    // Ground drop shadow for 3D depth
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(110, 0, 0, 0)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy + 5f, 26f, shadowPaint)

    // Glowing cyan radar halo
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(85, 56, 189, 248)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, 38f, glowPaint)

    // Crisp white puck ring
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, 24f, ringPaint)

    // Directional 3D chevron arrow pointing forward
    val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(14, 165, 233)
        style = Paint.Style.FILL
    }
    val path = Path().apply {
        moveTo(cx, cy - 16f)
        lineTo(cx + 12f, cy + 12f)
        lineTo(cx, cy + 5f)
        lineTo(cx - 12f, cy + 12f)
        close()
    }
    canvas.drawPath(path, arrowPaint)

    return BitmapDrawable(context.resources, bitmap)
}
