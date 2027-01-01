package com.example.auto

import android.animation.ValueAnimator
import android.app.Presentation
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.example.data.CockpitLayoutStyle
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.roundToInt

private val CAR_DEFAULT_TURKEY = GeoPoint(39.92077, 32.85411)
private const val TILT_3D_DEGREES = 36f

private val CAR_ESRI_SATELLITE: OnlineTileSourceBase = object : OnlineTileSourceBase(
    "CarEsriSatellite",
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
        return "$baseUrl$z/$y/$x"
    }
}

private fun createCarDarkFilter(): ColorMatrixColorFilter {
    val matrix = ColorMatrix(
        floatArrayOf(
            -0.82f, 0f, 0f, 0f, 212f,
            0f, -0.78f, 0f, 0f, 216f,
            0f, 0f, -0.68f, 0f, 224f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    return ColorMatrixColorFilter(matrix)
}

/**
 * Renders the live interactive OSMDroid MapView in overscanned 3D perspective driving tilt
 * with atmospheric horizon fade and the landscape-mirrored Geveze cockpit HUD directly onto
 * the Android Auto head unit Surface.
 */
class GevezeCarMapRenderer(
    private val carContext: CarContext,
    private val sessionLifecycle: Lifecycle,
) : SurfaceCallback, DefaultLifecycleObserver {

    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var mapView: MapView? = null
    private var horizonView: View? = null
    private var hudView: CarSpeedometerHudView? = null
    private var userMarker: Marker? = null
    private var destMarker: Marker? = null
    private var routeGlow: Polyline? = null
    private var routeCore: Polyline? = null
    private var tiltAnimator: ValueAnimator? = null

    private var lastRouteKey: String? = null
    private var lastLayoutStyle: CockpitLayoutStyle? = null
    private var lastVisibleArea: Rect = Rect()
    private var lastStableArea: Rect = Rect()
    private var followGps: Boolean = true
    var useSatellite: Boolean = true
        private set
    var is3dMode: Boolean = true
        private set

    private var latestSnapshot: CarCockpitSnapshot = CarCockpitSnapshot()
    private val darkFilter = createCarDarkFilter()
    private var fallbackSurface: android.view.Surface? = null
    private var fallbackWidth: Int = 0
    private var fallbackHeight: Int = 0

    init {
        sessionLifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
    }

    override fun onResume(owner: LifecycleOwner) {
        mapView?.onResume()
    }

    override fun onPause(owner: LifecycleOwner) {
        mapView?.onPause()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        tearDownSurface()
        sessionLifecycle.removeObserver(this)
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        val surface = surfaceContainer.surface ?: return
        val width = surfaceContainer.width
        val height = surfaceContainer.height
        val dpi = surfaceContainer.dpi
        if (width <= 0 || height <= 0 || dpi <= 0) return

        tearDownSurface()

        val started = runCatching { startVirtualMap(surfaceContainer) }.getOrDefault(false)
        if (!started) {
            tearDownSurface()
            fallbackSurface = surface
            fallbackWidth = width
            fallbackHeight = height
            drawFallbackHud(surface, width, height)
        } else {
            fallbackSurface = null
        }
    }

    private fun startVirtualMap(surfaceContainer: SurfaceContainer): Boolean {
        val surface = surfaceContainer.surface ?: return false
        val width = surfaceContainer.width
        val height = surfaceContainer.height
        val dpi = surfaceContainer.dpi

        val displayManager = carContext.getSystemService(DisplayManager::class.java)
        virtualDisplay = createCarVirtualDisplay(displayManager, width, height, dpi, surface)
        val display = virtualDisplay?.display ?: return false

        val overscanW = (width * 1.72f).toInt()
        val overscanH = (height * 1.48f).toInt()

        presentation = Presentation(carContext, display).apply {
            val view = MapView(context).apply {
                layoutParams = FrameLayout.LayoutParams(overscanW, overscanH, Gravity.TOP or Gravity.START)
                setUseDataConnection(true)
                isTilesScaledToDpi = true
                isHorizontalMapRepetitionEnabled = false
                isVerticalMapRepetitionEnabled = false
                minZoomLevel = 3.0
                maxZoomLevel = 19.0
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)

                cameraDistance = max(width, height) * 4.5f
                pivotX = overscanW / 2f
                pivotY = overscanH * 0.60f
                // Shift GPS focal point cleanly into the left MiniMap panel (approx. 18% from left)
                translationX = width * 0.18f - pivotX
                translationY = height * 0.54f - pivotY
                rotationX = if (is3dMode) TILT_3D_DEGREES else 0f

                val glow = Polyline(this).apply {
                    outlinePaint.color = AndroidColor.argb(135, 34, 211, 238)
                    outlinePaint.strokeWidth = 30f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                    isEnabled = false
                }
                val core = Polyline(this).apply {
                    outlinePaint.color = AndroidColor.rgb(125, 211, 252)
                    outlinePaint.strokeWidth = 12f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                    isEnabled = false
                }
                val dest = Marker(this).apply {
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setSize(44, 44)
                        setColor(AndroidColor.rgb(255, 77, 90))
                        setStroke(7, AndroidColor.WHITE)
                    }
                    isEnabled = false
                }
                val puck = Marker(this).apply {
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = createCarPuckDrawable(context)
                    position = CAR_DEFAULT_TURKEY
                    isEnabled = true
                }

                overlays.add(glow)
                overlays.add(core)
                overlays.add(dest)
                overlays.add(puck)

                routeGlow = glow
                routeCore = core
                destMarker = dest
                userMarker = puck

                val gps = latestSnapshot.gps
                val startPt = if (gps.latitude != null && gps.longitude != null) {
                    GeoPoint(gps.latitude, gps.longitude)
                } else {
                    CAR_DEFAULT_TURKEY
                }
                controller.setZoom(if (gps.hasFix) 15.8 else if (useSatellite) 12.2 else 12.8)
                controller.setCenter(startPt)
            }

            val horizon = View(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    (height * 0.28f).toInt(),
                    Gravity.TOP,
                )
                isClickable = false
                isFocusable = false
                alpha = if (is3dMode) 1f else 0f
            }

            val hud = CarSpeedometerHudView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                updateSafeAreas(lastVisibleArea, lastStableArea)
                updateSnapshot(latestSnapshot.copy(is3dMode = is3dMode, isDarkMode = carContext.isDarkMode))
            }

            val root = FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                clipChildren = true
                addView(view)
                addView(horizon)
                addView(hud)
            }

            mapView = view
            horizonView = horizon
            hudView = hud
            setContentView(root)
            show()
            applyTileLayer()
            applyHorizonGradient()
            view.onResume()
            applyStateToMap(forceRouteUpdate = true)
        }
        return mapView != null
    }

    private fun createCarVirtualDisplay(
        displayManager: DisplayManager,
        width: Int,
        height: Int,
        dpi: Int,
        surface: android.view.Surface,
    ): VirtualDisplay? {
        val attempts = intArrayOf(
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION,
            0,
        )
        attempts.forEach { flags ->
            val created = runCatching {
                displayManager.createVirtualDisplay(
                    "GevezeCarMapDisplay",
                    width,
                    height,
                    dpi,
                    surface,
                    flags,
                )
            }.getOrNull()
            if (created != null) return created
        }
        return null
    }

    private fun drawFallbackHud(surface: android.view.Surface, width: Int, height: Int) {
        val canvas = runCatching { surface.lockCanvas(null) }.getOrNull() ?: return
        try {
            canvas.drawColor(AndroidColor.rgb(10, 22, 26))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.WHITE
                textSize = (height * 0.08f).coerceIn(28f, 64f)
            }
            val speed = latestSnapshot.gps.speedKmh.roundToInt()
            canvas.drawText("$speed km/s", width * 0.08f, height * 0.42f, paint)
            paint.textSize = (height * 0.045f).coerceIn(20f, 36f)
            val dest = latestSnapshot.nav.activeRoute?.destinationTitle ?: "Geveze haritası"
            canvas.drawText(dest, width * 0.08f, height * 0.54f, paint)
        } finally {
            runCatching { surface.unlockCanvasAndPost(canvas) }
        }
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        lastVisibleArea.set(visibleArea)
        hudView?.updateSafeAreas(lastVisibleArea, lastStableArea)
        mapView?.invalidate()
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        lastStableArea.set(stableArea)
        hudView?.updateSafeAreas(lastVisibleArea, lastStableArea)
        mapView?.invalidate()
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        tearDownSurface()
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        followGps = false
        val yFactor = if (is3dMode) 1.25f else 1f
        mapView?.scrollBy(distanceX.toInt(), (distanceY * yFactor).toInt())
    }

    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
        if (!scaleFactor.isFinite() || scaleFactor <= 0f) return
        val map = mapView ?: return
        val delta = log2(scaleFactor.toDouble())
        map.controller.setZoom((map.zoomLevelDouble + delta).coerceIn(3.0, 19.0))
    }

    fun zoomIn() {
        mapView?.controller?.zoomIn()
    }

    fun zoomOut() {
        mapView?.controller?.zoomOut()
    }

    fun recenter() {
        followGps = true
        val map = mapView ?: return
        val lat = latestSnapshot.gps.latitude
        val lon = latestSnapshot.gps.longitude
        if (lat != null && lon != null) {
            map.controller.setZoom(if (is3dMode) 16.2 else 15.8)
            map.controller.animateTo(GeoPoint(lat, lon))
        } else {
            map.controller.setZoom(if (useSatellite) 12.2 else 12.8)
            map.controller.animateTo(CAR_DEFAULT_TURKEY)
        }
    }

    fun toggleLayer() {
        useSatellite = !useSatellite
        applyTileLayer()
    }

    fun toggle3dMode() {
        is3dMode = !is3dMode
        val map = mapView
        val horizon = horizonView
        val startTilt = map?.rotationX ?: if (is3dMode) 0f else TILT_3D_DEGREES
        val targetTilt = if (is3dMode) TILT_3D_DEGREES else 0f

        tiltAnimator?.cancel()
        if (map != null) {
            tiltAnimator = ValueAnimator.ofFloat(startTilt, targetTilt).apply {
                duration = 320L
                interpolator = DecelerateInterpolator()
                addUpdateListener { anim ->
                    val tilt = anim.animatedValue as Float
                    map.rotationX = tilt
                    horizon?.alpha = (tilt / TILT_3D_DEGREES).coerceIn(0f, 1f)
                }
                start()
            }
        }
        if (!is3dMode) {
            map?.mapOrientation = 0f
        }
        hudView?.updateSnapshot(latestSnapshot.copy(is3dMode = is3dMode, isDarkMode = carContext.isDarkMode))
        applyStateToMap(forceRouteUpdate = false)
    }

    fun onDarkModeChanged() {
        applyTileLayer()
        applyHorizonGradient()
        hudView?.updateSnapshot(latestSnapshot.copy(is3dMode = is3dMode, isDarkMode = carContext.isDarkMode))
    }

    fun updateSnapshot(snapshot: CarCockpitSnapshot) {
        latestSnapshot = snapshot.copy(is3dMode = is3dMode, isDarkMode = carContext.isDarkMode)
        if (snapshot.layoutStyle != lastLayoutStyle) {
            lastLayoutStyle = snapshot.layoutStyle
            useSatellite = snapshot.layoutStyle.defaultMapLayer.equals("SATELLITE", ignoreCase = true)
            applyTileLayer()
            applyHorizonGradient()
        }
        hudView?.updateSnapshot(latestSnapshot)
        applyStateToMap(forceRouteUpdate = false)
        fallbackSurface?.let { surface ->
            if (mapView == null) {
                drawFallbackHud(surface, fallbackWidth, fallbackHeight)
            }
        }
    }

    private fun applyTileLayer() {
        val map = mapView ?: return
        val dark = carContext.isDarkMode || !latestSnapshot.layoutStyle.useLightMap
        map.setBackgroundColor(if (dark) AndroidColor.rgb(9, 17, 28) else AndroidColor.rgb(218, 229, 242))
        if (useSatellite) {
            map.setTileSource(CAR_ESRI_SATELLITE)
            map.overlayManager.tilesOverlay.setColorFilter(null)
        } else {
            map.setTileSource(TileSourceFactory.MAPNIK)
            map.overlayManager.tilesOverlay.setColorFilter(if (dark) darkFilter else null)
        }
        map.invalidate()
    }

    private fun applyHorizonGradient() {
        val horizon = horizonView ?: return
        val dark = carContext.isDarkMode || !latestSnapshot.layoutStyle.useLightMap
        horizon.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                if (dark) AndroidColor.argb(215, 7, 16, 28) else AndroidColor.argb(145, 191, 219, 254),
                if (dark) AndroidColor.argb(95, 10, 24, 38) else AndroidColor.argb(55, 219, 234, 254),
                AndroidColor.TRANSPARENT,
            ),
        )
    }

    private fun applyStateToMap(forceRouteUpdate: Boolean) {
        val map = mapView ?: return
        val nav = latestSnapshot.nav
        val gps = latestSnapshot.gps
        val route = nav.activeRoute
        val routeKey = route?.let { "${it.destinationTitle}_${it.polyline.size}_${it.totalDistanceMeters}" }
        if (forceRouteUpdate || routeKey != lastRouteKey) {
            lastRouteKey = routeKey
            if (route != null && route.polyline.isNotEmpty()) {
                val pts = route.polyline.map { GeoPoint(it.latitude, it.longitude) }
                routeGlow?.apply {
                    setPoints(pts)
                    isEnabled = true
                }
                routeCore?.apply {
                    setPoints(pts)
                    isEnabled = true
                }
                destMarker?.apply {
                    position = GeoPoint(route.destinationPoint.latitude, route.destinationPoint.longitude)
                    title = route.destinationTitle
                    isEnabled = true
                }
                followGps = true
                map.controller.setZoom(if (is3dMode) 15.6 else 14.8)
                map.controller.animateTo(pts.first())
            } else {
                routeGlow?.isEnabled = false
                routeCore?.isEnabled = false
                destMarker?.isEnabled = false
            }
        }

        val lat = gps.latitude
        val lon = gps.longitude
        if (gps.hasFix && lat != null && lon != null) {
            val pt = GeoPoint(lat, lon)
            userMarker?.apply {
                isEnabled = true
                position = pt
                rotation = if (is3dMode && (nav.isNavigating || gps.speedKmh >= 4f)) 0f else -gps.headingDeg
            }
            if (followGps) {
                if (is3dMode && (nav.isNavigating || gps.speedKmh >= 4f)) {
                    map.mapOrientation = -gps.headingDeg
                } else if (!is3dMode) {
                    map.mapOrientation = 0f
                }
                map.controller.animateTo(pt)
            }
        } else {
            userMarker?.apply {
                isEnabled = true
                position = CAR_DEFAULT_TURKEY
                rotation = 0f
            }
        }
        map.invalidate()
    }

    private fun tearDownSurface() {
        tiltAnimator?.cancel()
        tiltAnimator = null
        hudView?.detach()
        hudView = null
        horizonView = null
        runCatching {
            mapView?.onPause()
            mapView?.onDetach()
        }
        mapView = null
        routeGlow = null
        routeCore = null
        destMarker = null
        userMarker = null
        runCatching { presentation?.dismiss() }
        presentation = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        fallbackSurface = null
    }

    private fun createCarPuckDrawable(context: android.content.Context): BitmapDrawable {
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = size / 2f
        val cy = size / 2f
        canvas.drawCircle(cx, cy + 7f, 29f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(128, 0, 0, 0) })
        canvas.drawCircle(cx, cy, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(95, 34, 211, 238) })
        canvas.drawCircle(cx, cy, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE })
        val arrow = Path().apply {
            moveTo(cx, cy - 18f)
            lineTo(cx + 13f, cy + 13f)
            lineTo(cx, cy + 5f)
            lineTo(cx - 13f, cy + 13f)
            close()
        }
        canvas.drawPath(arrow, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(6, 182, 212) })
        return BitmapDrawable(context.resources, bitmap)
    }
}
