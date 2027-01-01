package com.example.auto

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.example.data.ActiveMediaKind
import com.example.data.ActivePlayback
import com.example.data.BreakReminderState
import com.example.data.CockpitLayoutStyle
import com.example.data.GpsTelemetry
import com.example.data.NavigationState
import com.example.obd.ObdTelemetry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Snapshot of live phone/vehicle state mirrored onto the Android Auto map Surface:
 * Left: Live 3D MiniMap viewport | Center: Digital GPS Speedometer | Right: Media Player card.
 */
data class CarCockpitSnapshot(
    val gps: GpsTelemetry = GpsTelemetry(),
    val nav: NavigationState = NavigationState(),
    val weatherTempC: Double? = null,
    val breakState: BreakReminderState = BreakReminderState(),
    val obd: ObdTelemetry = ObdTelemetry(),
    val playback: ActivePlayback = ActivePlayback(),
    val layoutStyle: CockpitLayoutStyle = CockpitLayoutStyle.MINI_SATELLITE,
    val is3dMode: Boolean = true,
    val isDarkMode: Boolean = true,
)

/**
 * Renders the 3-panel Geveze Android Auto cockpit onto the NavigationTemplate Surface:
 * - Left panel: Crystal-clear framed window onto the live 3D OSMDroid MiniMap + route/ETA strip
 * - Center panel: Digital GPS/OBD speedometer arc gauge, gear badge, POWER bar & live clock
 * - Right panel: Live Media Player card (Radio / YT Music / TV / YouTube status + animated EQ)
 *   with honest Android Auto driving-safety notice for video sources.
 */
class CarSpeedometerHudView(context: Context) : View(context) {

    private val dp = resources.displayMetrics.density
    private val maxSpeedKmh = 240f
    private val segmentCount = 24
    private val trLocale = Locale.forLanguageTag("tr-TR")

    private var snap: CarCockpitSnapshot = CarCockpitSnapshot()
    private var targetSpeedKmh: Float = 0f
    private var displayedSpeedKmh: Float = 0f
    private var eqPhase: Float = 0f

    private var visibleArea: Rect = Rect()
    private var stableArea: Rect = Rect()
    private var speedAnimator: ValueAnimator? = null
    private val eqRunnable = object : Runnable {
        override fun run() {
            if (snap.playback.isPlaying) {
                eqPhase += 0.35f
                invalidate()
                postDelayed(this, 120L)
            }
        }
    }

    private val rectF = RectF()
    private val panelRect = RectF()
    private val pillRect = RectF()
    private val segRect = RectF()
    private val cutoutPath = Path()
    private val eqBarRect = RectF()

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val arcTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val speedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        fontFeatureSettings = "tnum"
    }
    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val centerBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        fontFeatureSettings = "tnum"
    }
    private val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        fontFeatureSettings = "tnum"
    }
    private val bodyTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val subTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun updateSnapshot(next: CarCockpitSnapshot) {
        val wasPlaying = snap.playback.isPlaying
        val rawSpeed = (next.obd.speedKmh?.toFloat() ?: next.gps.speedKmh).coerceIn(0f, maxSpeedKmh)
        snap = next
        if (next.playback.isPlaying && !wasPlaying) {
            removeCallbacks(eqRunnable)
            post(eqRunnable)
        } else if (!next.playback.isPlaying && wasPlaying) {
            removeCallbacks(eqRunnable)
        }
        if (rawSpeed != targetSpeedKmh) {
            targetSpeedKmh = rawSpeed
            animateSpeedTo(rawSpeed)
        } else {
            invalidate()
        }
    }

    fun updateSafeAreas(visible: Rect, stable: Rect) {
        var updated = false
        if (visible != visibleArea) {
            visibleArea.set(visible)
            updated = true
        }
        if (stable != stableArea) {
            stableArea.set(stable)
            updated = true
        }
        if (updated) invalidate()
    }

    fun detach() {
        removeCallbacks(eqRunnable)
        speedAnimator?.cancel()
        speedAnimator = null
    }

    override fun onDetachedFromWindow() {
        detach()
        super.onDetachedFromWindow()
    }

    private fun animateSpeedTo(target: Float) {
        speedAnimator?.cancel()
        val start = displayedSpeedKmh
        speedAnimator = ValueAnimator.ofFloat(start, target).apply {
            duration = 260L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                displayedSpeedKmh = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return

        val safe = resolveSafeArea(w, h)
        val safeW = safe.width().toFloat()
        val safeH = safe.height().toFloat()
        if (safeW < 120f || safeH < 90f) return

        val style = snap.layoutStyle
        val accent = style.accentHex.toInt()
        val secondary = style.secondaryHex.toInt()
        val isLight = style.useLightMap && !snap.isDarkMode
        val textPrimary = if (isLight) Color.rgb(10, 22, 36) else Color.WHITE
        val textMuted = if (isLight) Color.argb(190, 30, 41, 59) else Color.argb(195, 226, 232, 240)
        val cardFillTop = if (isLight) Color.argb(226, 241, 246, 250) else Color.argb(224, 7, 14, 24)
        val cardFillBottom = if (isLight) Color.argb(214, 223, 234, 244) else Color.argb(214, 11, 22, 36)
        val speedInt = displayedSpeedKmh.roundToInt()
        val gearLabel: String = if (snap.obd.isConnected && !snap.obd.gearLabel.isNullOrBlank()) {
            snap.obd.gearLabel.orEmpty()
        } else if (speedInt >= 2) {
            "D"
        } else {
            "P"
        }

        val padX = min(10f * dp, safeW * 0.02f).coerceAtLeast(5f)
        val padY = min(8f * dp, safeH * 0.025f).coerceAtLeast(4f)
        val gap = min(8f * dp, safeW * 0.014f).coerceAtLeast(4f)
        val useThreePanel = safeW >= 320f * dp

        // Compact bottom LED + status ribbon across the whole cockpit width
        val ribbonH = (safeH * 0.115f).coerceIn(min(26f * dp, safeH * 0.17f), 34f * dp)
        val ribbonBottom = safe.bottom - padY
        val ribbonTop = ribbonBottom - ribbonH
        val mainTop = safe.top + padY
        val mainBottom = ribbonTop - gap * 0.8f
        val mainH = (mainBottom - mainTop).coerceAtLeast(60f)

        if (useThreePanel) {
            val availW = safeW - padX * 2f - gap * 2f
            val leftW = availW * 0.31f
            val centerW = availW * 0.36f
            val rightW = availW - leftW - centerW

            val mapLeft = safe.left + padX
            val mapRight = mapLeft + leftW
            val centerLeft = mapRight + gap
            val centerRight = centerLeft + centerW
            val mediaLeft = centerRight + gap
            val mediaRight = mediaLeft + rightW

            val cornerR = min(20f * dp, mainH * 0.12f)

            // Soft translucent backdrop outside the Left MiniMap window so the live 3D map pops inside it
            panelRect.set(mapLeft, mainTop, mapRight, mainBottom)
            cutoutPath.reset()
            cutoutPath.fillType = Path.FillType.EVEN_ODD
            cutoutPath.addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
            cutoutPath.addRoundRect(panelRect, cornerR, cornerR, Path.Direction.CCW)
            shadePaint.shader = null
            shadePaint.color = if (isLight) Color.argb(120, 224, 236, 245) else Color.argb(162, 5, 11, 20)
            canvas.drawPath(cutoutPath, shadePaint)

            // 1. LEFT PANEL: Live 3D MiniMap viewport frame + top/bottom glass overlays
            drawMiniMapFrame(
                canvas = canvas,
                bounds = panelRect,
                cornerR = cornerR,
                accent = accent,
                secondary = secondary,
                isLight = isLight,
                textPrimary = textPrimary,
                textMuted = textMuted,
                speedInt = speedInt,
            )

            // 2. CENTER PANEL: Digital GPS/OBD Speedometer Arc Gauge
            panelRect.set(centerLeft, mainTop, centerRight, mainBottom)
            drawCenterSpeedometerPanel(
                canvas = canvas,
                bounds = panelRect,
                cornerR = cornerR,
                accent = accent,
                secondary = secondary,
                fillTop = cardFillTop,
                fillBottom = cardFillBottom,
                textPrimary = textPrimary,
                textMuted = textMuted,
                isLight = isLight,
                speedInt = speedInt,
                gearLabel = gearLabel,
            )

            // 3. RIGHT PANEL: Media / Audio Player Card
            panelRect.set(mediaLeft, mainTop, mediaRight, mainBottom)
            drawRightMediaPanel(
                canvas = canvas,
                bounds = panelRect,
                cornerR = cornerR,
                accent = accent,
                secondary = secondary,
                fillTop = cardFillTop,
                fillBottom = cardFillBottom,
                textPrimary = textPrimary,
                textMuted = textMuted,
                isLight = isLight,
            )
        } else {
            // Narrow screen fallback: centered digital speedometer + media strip
            val cornerR = min(18f * dp, mainH * 0.14f)
            panelRect.set(safe.left + padX, mainTop, safe.right - padX, mainBottom)
            drawCenterSpeedometerPanel(
                canvas = canvas,
                bounds = panelRect,
                cornerR = cornerR,
                accent = accent,
                secondary = secondary,
                fillTop = cardFillTop,
                fillBottom = cardFillBottom,
                textPrimary = textPrimary,
                textMuted = textMuted,
                isLight = isLight,
                speedInt = speedInt,
                gearLabel = gearLabel,
            )
        }

        // Bottom signature 24-segment LED bar & live status ribbon
        drawBottomRibbon(
            canvas = canvas,
            left = safe.left + padX,
            top = ribbonTop,
            right = safe.right - padX,
            bottom = ribbonBottom,
            accent = accent,
            dockBg = style.dockBgHex.toInt(),
            textPrimary = textPrimary,
            isLight = isLight,
            gearLabel = gearLabel,
            speedInt = speedInt,
        )
    }

    private fun drawMiniMapFrame(
        canvas: Canvas,
        bounds: RectF,
        cornerR: Float,
        accent: Int,
        secondary: Int,
        isLight: Boolean,
        textPrimary: Int,
        textMuted: Int,
        speedInt: Int,
    ) {
        // Outer crisp accent frame letting live 3D OSMDroid tiles show crystal-clear inside
        strokePaint.strokeWidth = max(2f, 1.8f * dp)
        strokePaint.color = Color.argb(190, Color.red(accent), Color.green(accent), Color.blue(accent))
        canvas.drawRoundRect(bounds, cornerR, cornerR, strokePaint)

        val inset = 7f * dp
        val topChipH = min(22f * dp, bounds.height() * 0.16f).coerceAtLeast(16f)
        val badgeText = if (snap.is3dMode) "HD HARİTA • 3D" else "HD HARİTA • 2D"
        labelPaint.textSize = (topChipH * 0.48f).coerceAtLeast(8.5f)
        labelPaint.textAlign = Paint.Align.LEFT
        val chipW = min(bounds.width() - inset * 2f, labelPaint.measureText(badgeText) + 22f * dp)
        pillRect.set(bounds.left + inset, bounds.top + inset, bounds.left + inset + chipW, bounds.top + inset + topChipH)
        bgPaint.shader = null
        bgPaint.color = if (isLight) Color.argb(215, 240, 246, 250) else Color.argb(210, 6, 13, 22)
        canvas.drawRoundRect(pillRect, topChipH / 2f, topChipH / 2f, bgPaint)
        strokePaint.strokeWidth = max(1f, 0.9f * dp)
        strokePaint.color = Color.argb(140, Color.red(secondary), Color.green(secondary), Color.blue(secondary))
        canvas.drawRoundRect(pillRect, topChipH / 2f, topChipH / 2f, strokePaint)

        val dotR = max(2.8f, topChipH * 0.16f)
        val gpsColor = if (snap.gps.hasFix) Color.rgb(34, 229, 139) else Color.rgb(251, 191, 36)
        dotPaint.color = gpsColor
        canvas.drawCircle(pillRect.left + 9f * dp, pillRect.centerY(), dotR, dotPaint)
        labelPaint.color = textPrimary
        canvas.drawText(badgeText, pillRect.left + 15f * dp, pillRect.centerY() + labelPaint.textSize * 0.34f, labelPaint)

        // Compass badge top-right of minimap if room allows
        val compass = if (snap.gps.hasHeading && speedInt >= 2) compassShortTr(snap.gps.headingDeg) else "—"
        if (bounds.width() - chipW - inset * 3f >= topChipH) {
            val cr = topChipH / 2f
            val ccx = bounds.right - inset - cr
            val ccy = bounds.top + inset + cr
            bgPaint.color = if (isLight) Color.argb(215, 240, 246, 250) else Color.argb(210, 6, 13, 22)
            canvas.drawCircle(ccx, ccy, cr, bgPaint)
            strokePaint.color = Color.argb(120, 255, 255, 255)
            canvas.drawCircle(ccx, ccy, cr, strokePaint)
            centerBoldPaint.textSize = (cr * 0.95f).coerceAtLeast(8.5f)
            centerBoldPaint.color = secondary
            canvas.drawText(compass, ccx, ccy + centerBoldPaint.textSize * 0.35f, centerBoldPaint)
        }

        // Bottom info overlay inside MiniMap card (destination/ETA or live location)
        val footerH = min(38f * dp, bounds.height() * 0.25f).coerceAtLeast(24f)
        rectF.set(bounds.left + 5f * dp, bounds.bottom - footerH - 5f * dp, bounds.right - 5f * dp, bounds.bottom - 5f * dp)
        bgPaint.color = if (isLight) Color.argb(220, 240, 246, 250) else Color.argb(214, 6, 13, 22)
        canvas.drawRoundRect(rectF, cornerR * 0.55f, cornerR * 0.55f, bgPaint)

        val navRoute = snap.nav.activeRoute
        val mainLine = when {
            navRoute != null -> navRoute.destinationTitle
            !snap.gps.locationLabel.isNullOrBlank() -> snap.gps.locationLabel.orEmpty()
            snap.gps.hasFix -> "Canlı GPS Takibi"
            else -> "GPS Konumu Aranıyor"
        }
        val subLine = when {
            navRoute != null -> {
                val km = "%.1f".format(snap.nav.remainingDistanceMeters / 1000.0)
                val minLeft = max(1, (snap.nav.remainingDurationSeconds / 60.0).roundToInt())
                "$km km • $minLeft dk kaldı"
            }
            snap.gps.hasFix -> {
                val heading = if (snap.gps.hasHeading) compassShortTr(snap.gps.headingDeg) else null
                val accuracy = snap.gps.accuracyMeters?.let { "±${it.roundToInt()} m" } ?: "GPS"
                val altitude = snap.gps.altitudeMeters?.let { "${it.roundToInt()} m" }
                listOfNotNull(heading, accuracy, altitude).joinToString(" • ")
            }
            else -> "Konum bekleniyor…"
        }
        val textMaxW = (rectF.width() - 16f * dp).coerceAtLeast(20f)
        bodyTextPaint.color = textPrimary
        bodyTextPaint.textSize = (footerH * 0.34f).coerceAtLeast(9.5f)
        val elMain = TextUtils.ellipsize(mainLine, bodyTextPaint, textMaxW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(elMain, rectF.left + 8f * dp, rectF.top + footerH * 0.44f, bodyTextPaint)

        subTextPaint.color = if (navRoute != null) secondary else textMuted
        subTextPaint.textSize = (footerH * 0.27f).coerceAtLeast(8.5f)
        val elSub = TextUtils.ellipsize(subLine, subTextPaint, textMaxW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(elSub, rectF.left + 8f * dp, rectF.bottom - footerH * 0.2f, subTextPaint)
    }

    private fun drawCenterSpeedometerPanel(
        canvas: Canvas,
        bounds: RectF,
        cornerR: Float,
        accent: Int,
        secondary: Int,
        fillTop: Int,
        fillBottom: Int,
        textPrimary: Int,
        textMuted: Int,
        isLight: Boolean,
        speedInt: Int,
        gearLabel: String,
    ) {
        bgPaint.shader = LinearGradient(bounds.left, bounds.top, bounds.left, bounds.bottom, fillTop, fillBottom, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(bounds, cornerR, cornerR, bgPaint)
        bgPaint.shader = null
        strokePaint.strokeWidth = max(1.6f, 1.4f * dp)
        strokePaint.color = Color.argb(150, Color.red(accent), Color.green(accent), Color.blue(accent))
        canvas.drawRoundRect(bounds, cornerR, cornerR, strokePaint)

        val cx = bounds.centerX()
        val cy = bounds.centerY() - bounds.height() * 0.02f
        val speedAccent = speedZoneColor(displayedSpeedKmh, accent)

        // Semicircular digital GPS speed arc gauge
        val gaugeR = (min(bounds.width() * 0.42f, bounds.height() * 0.41f)).coerceAtLeast(28f)
        val arcStroke = (gaugeR * 0.12f).coerceIn(5f * dp, 10f * dp)
        val arcRect = RectF(cx - gaugeR, cy - gaugeR, cx + gaugeR, cy + gaugeR)

        arcTrackPaint.strokeWidth = arcStroke
        arcTrackPaint.color = Color.argb(if (isLight) 42 else 55, 148, 163, 184)
        canvas.drawArc(arcRect, 140f, 260f, false, arcTrackPaint)

        val speedFrac = (displayedSpeedKmh / maxSpeedKmh).coerceIn(0.02f, 1f)
        arcFillPaint.strokeWidth = arcStroke
        arcFillPaint.shader = LinearGradient(
            arcRect.left,
            arcRect.bottom,
            arcRect.right,
            arcRect.top,
            secondary,
            speedAccent,
            Shader.TileMode.CLAMP,
        )
        canvas.drawArc(arcRect, 140f, 260f * speedFrac, false, arcFillPaint)
        arcFillPaint.shader = null

        // Top mode pill (READY / SPORT / ECO / DRIVE)
        val badgeText = snap.layoutStyle.badgeText
        labelPaint.textSize = (bounds.height() * 0.068f).coerceAtLeast(8.5f)
        labelPaint.textAlign = Paint.Align.CENTER
        val bw = labelPaint.measureText(badgeText) + 14f * dp
        val bh = (bounds.height() * 0.11f).coerceAtLeast(14f)
        val badgeTop = bounds.top + 8f * dp
        pillRect.set(cx - bw / 2f, badgeTop, cx + bw / 2f, badgeTop + bh)
        bgPaint.color = Color.argb(58, Color.red(secondary), Color.green(secondary), Color.blue(secondary))
        canvas.drawRoundRect(pillRect, bh / 2f, bh / 2f, bgPaint)
        strokePaint.strokeWidth = max(1f, 0.9f * dp)
        strokePaint.color = Color.argb(180, Color.red(secondary), Color.green(secondary), Color.blue(secondary))
        canvas.drawRoundRect(pillRect, bh / 2f, bh / 2f, strokePaint)
        labelPaint.color = if (isLight) accent else secondary
        canvas.drawText(badgeText, cx, pillRect.centerY() + labelPaint.textSize * 0.34f, labelPaint)

        // Giant tabular digital speed readout
        speedPaint.textSize = (gaugeR * 0.96f).coerceAtLeast(24f)
        speedPaint.color = textPrimary
        canvas.drawText(speedInt.toString(), cx, cy + speedPaint.textSize * 0.28f, speedPaint)

        unitPaint.textSize = (gaugeR * 0.24f).coerceAtLeast(9f)
        unitPaint.color = textMuted
        canvas.drawText(if (snap.obd.speedKmh != null) "OBD km/s" else "GPS km/s", cx, cy + speedPaint.textSize * 0.56f, unitPaint)

        // Bottom gear circle + temperature/OBD RPM pills inside center cluster
        val gearR = (bounds.height() * 0.105f).coerceIn(11f * dp, 18f * dp)
        val gearY = bounds.bottom - gearR - 8f * dp
        val gearAccent = if (snap.obd.isConnected || speedInt >= 2) accent else textMuted
        bgPaint.color = Color.argb(70, Color.red(gearAccent), Color.green(gearAccent), Color.blue(gearAccent))
        canvas.drawCircle(cx, gearY, gearR, bgPaint)
        strokePaint.strokeWidth = max(1.4f, 1.2f * dp)
        strokePaint.color = gearAccent
        canvas.drawCircle(cx, gearY, gearR, strokePaint)
        centerBoldPaint.textSize = if (gearLabel.length > 2) gearR * 0.62f else gearR * 1.05f
        centerBoldPaint.color = textPrimary
        canvas.drawText(gearLabel, cx, gearY + centerBoldPaint.textSize * 0.35f, centerBoldPaint)

        // Left & Right tiny telemetry labels flanking gear circle
        labelPaint.textSize = (bounds.height() * 0.068f).coerceAtLeast(8.5f)
        val leftMetric = snap.weatherTempC?.let { "${it.roundToInt()}°C" } ?: if (snap.gps.hasFix) "GPS" else "--"
        labelPaint.textAlign = Paint.Align.RIGHT
        labelPaint.color = textMuted
        canvas.drawText(leftMetric, cx - gearR - 8f * dp, gearY + labelPaint.textSize * 0.35f, labelPaint)

        val rightMetric = if (snap.obd.isConnected && snap.obd.rpm != null) {
            "${snap.obd.rpm} d/d"
        } else {
            val clock = SimpleDateFormat("HH:mm", trLocale).format(Date())
            clock
        }
        labelPaint.textAlign = Paint.Align.LEFT
        labelPaint.color = textPrimary
        canvas.drawText(rightMetric, cx + gearR + 8f * dp, gearY + labelPaint.textSize * 0.35f, labelPaint)
    }

    private fun drawRightMediaPanel(
        canvas: Canvas,
        bounds: RectF,
        cornerR: Float,
        accent: Int,
        secondary: Int,
        fillTop: Int,
        fillBottom: Int,
        textPrimary: Int,
        textMuted: Int,
        isLight: Boolean,
    ) {
        bgPaint.shader = LinearGradient(bounds.left, bounds.top, bounds.left, bounds.bottom, fillTop, fillBottom, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(bounds, cornerR, cornerR, bgPaint)
        bgPaint.shader = null
        strokePaint.strokeWidth = max(1.5f, 1.3f * dp)
        strokePaint.color = Color.argb(130, Color.red(secondary), Color.green(secondary), Color.blue(secondary))
        canvas.drawRoundRect(bounds, cornerR, cornerR, strokePaint)

        val pb = snap.playback
        val inset = 10f * dp
        val contentW = (bounds.width() - inset * 2f).coerceAtLeast(24f)

        // Source header pill
        val (sourceLabel, sourceColor) = when (pb.kind) {
            ActiveMediaKind.RADIO -> "CANLI RADYO" to Color.rgb(34, 229, 139)
            ActiveMediaKind.YOUTUBE_MUSIC -> "YT MUSIC" to Color.rgb(244, 63, 94)
            ActiveMediaKind.YOUTUBE -> "YOUTUBE" to Color.rgb(239, 68, 68)
            ActiveMediaKind.TV -> "CANLI TV" to Color.rgb(56, 189, 248)
            ActiveMediaKind.NONE -> "MEDYA" to secondary
        }
        val topPillH = min(20f * dp, bounds.height() * 0.135f).coerceAtLeast(14f)
        labelPaint.textSize = (topPillH * 0.50f).coerceAtLeast(8f)
        labelPaint.textAlign = Paint.Align.LEFT
        val pW = min(contentW, labelPaint.measureText(sourceLabel) + 22f * dp)
        pillRect.set(bounds.left + inset, bounds.top + inset, bounds.left + inset + pW, bounds.top + inset + topPillH)
        bgPaint.color = Color.argb(55, Color.red(sourceColor), Color.green(sourceColor), Color.blue(sourceColor))
        canvas.drawRoundRect(pillRect, topPillH / 2f, topPillH / 2f, bgPaint)
        strokePaint.strokeWidth = max(1f, 0.85f * dp)
        strokePaint.color = Color.argb(175, Color.red(sourceColor), Color.green(sourceColor), Color.blue(sourceColor))
        canvas.drawRoundRect(pillRect, topPillH / 2f, topPillH / 2f, strokePaint)
        dotPaint.color = sourceColor
        canvas.drawCircle(pillRect.left + 8f * dp, pillRect.centerY(), max(2.5f, topPillH * 0.16f), dotPaint)
        labelPaint.color = textPrimary
        canvas.drawText(sourceLabel, pillRect.left + 14f * dp, pillRect.centerY() + labelPaint.textSize * 0.34f, labelPaint)

        // Status word top-right
        val statusText = when {
            pb.isBuffering -> "YÜKLENİYOR"
            pb.isPlaying -> "ÇALIYOR"
            pb.kind != ActiveMediaKind.NONE -> "DURAKLADI"
            else -> "HAZIR"
        }
        if (bounds.width() - pW - inset * 2.5f >= 46f * dp) {
            labelPaint.textAlign = Paint.Align.RIGHT
            labelPaint.textSize = (topPillH * 0.45f).coerceAtLeast(7.5f)
            labelPaint.color = if (pb.isPlaying) sourceColor else textMuted
            canvas.drawText(statusText, bounds.right - inset, pillRect.centerY() + labelPaint.textSize * 0.34f, labelPaint)
        }

        // Center visual equalizer / video-preview card area
        val artTop = pillRect.bottom + 8f * dp
        val artH = (bounds.height() * 0.34f).coerceIn(30f * dp, 64f * dp)
        rectF.set(bounds.left + inset, artTop, bounds.right - inset, artTop + artH)
        bgPaint.shader = LinearGradient(
            rectF.left,
            rectF.top,
            rectF.right,
            rectF.bottom,
            Color.argb(85, Color.red(sourceColor), Color.green(sourceColor), Color.blue(sourceColor)),
            Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent)),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(rectF, cornerR * 0.5f, cornerR * 0.5f, bgPaint)
        bgPaint.shader = null
        strokePaint.strokeWidth = max(1f, 0.9f * dp)
        strokePaint.color = Color.argb(90, 255, 255, 255)
        canvas.drawRoundRect(rectF, cornerR * 0.5f, cornerR * 0.5f, strokePaint)

        // Equalizer bars inside art box
        val barCount = 11
        val barGap = max(3f * dp, rectF.width() * 0.035f)
        val totalBarAreaW = rectF.width() * 0.72f
        val barW = ((totalBarAreaW - barGap * (barCount - 1)) / barCount).coerceAtLeast(3f)
        val startX = rectF.centerX() - (barCount * barW + (barCount - 1) * barGap) / 2f
        val maxBarH = rectF.height() * 0.68f
        for (i in 0 until barCount) {
            val frac = if (pb.isPlaying) {
                (0.28f + 0.72f * abs(sin(eqPhase + i * 0.65))).toFloat()
            } else {
                0.22f + (i % 3) * 0.14f
            }
            val bh = (maxBarH * frac).coerceAtLeast(5f)
            val bx = startX + i * (barW + barGap)
            val byTop = rectF.centerY() - bh / 2f
            eqBarRect.set(bx, byTop, bx + barW, byTop + bh)
            glowPaint.color = if (i % 2 == 0) sourceColor else accent
            canvas.drawRoundRect(eqBarRect, barW / 2f, barW / 2f, glowPaint)
        }

        // Now playing title & subtitle
        val titleText = pb.title.ifBlank { "Yayın seçilmedi" }
        val subtitleText = when {
            pb.errorMessage != null -> pb.errorMessage
            pb.kind == ActiveMediaKind.YOUTUBE || pb.kind == ActiveMediaKind.TV -> "Video yalnız park halinde telefonda"
            pb.subtitle.isNotBlank() -> pb.subtitle
            else -> "Üstteki radyo simgesinden başlat"
        }
        val titleTop = rectF.bottom + 10f * dp
        bodyTextPaint.color = textPrimary
        bodyTextPaint.textSize = (bounds.height() * 0.095f).coerceIn(10.5f, 16f)
        val elTitle = TextUtils.ellipsize(titleText, bodyTextPaint, contentW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(elTitle, bounds.left + inset, titleTop + bodyTextPaint.textSize * 0.8f, bodyTextPaint)

        subTextPaint.color = if (pb.kind == ActiveMediaKind.YOUTUBE || pb.kind == ActiveMediaKind.TV) {
            Color.rgb(251, 191, 36)
        } else {
            textMuted
        }
        subTextPaint.textSize = (bounds.height() * 0.068f).coerceIn(8.5f, 12.5f)
        val elSub = TextUtils.ellipsize(subtitleText, subTextPaint, contentW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(elSub, bounds.left + inset, titleTop + bodyTextPaint.textSize * 1.95f, subTextPaint)

        // Bottom subtle media progress / safety indicator line
        val progTop = bounds.bottom - inset - 4f * dp
        barTrackPaint.color = Color.argb(if (isLight) 42 else 55, 255, 255, 255)
        segRect.set(bounds.left + inset, progTop, bounds.right - inset, progTop + 4f * dp)
        canvas.drawRoundRect(segRect, 2f * dp, 2f * dp, barTrackPaint)
        if (pb.isPlaying || pb.isBuffering) {
            val pulseFrac = if (pb.isPlaying) (0.35f + 0.55f * abs(sin(eqPhase * 0.35))).toFloat() else 0.25f
            barFillPaint.shader = LinearGradient(segRect.left, segRect.top, segRect.right, segRect.top, sourceColor, accent, Shader.TileMode.CLAMP)
            pillRect.set(segRect.left, segRect.top, segRect.left + segRect.width() * pulseFrac, segRect.bottom)
            canvas.drawRoundRect(pillRect, 2f * dp, 2f * dp, barFillPaint)
            barFillPaint.shader = null
        }
    }

    private fun drawBottomRibbon(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        accent: Int,
        dockBg: Int,
        textPrimary: Int,
        isLight: Boolean,
        gearLabel: String,
        speedInt: Int,
    ) {
        val h = bottom - top
        val r = h / 2f
        rectF.set(left, top, right, bottom)
        bgPaint.shader = null
        bgPaint.color = dockBg
        canvas.drawRoundRect(rectF, r, r, bgPaint)
        strokePaint.strokeWidth = max(1f, 0.9f * dp)
        strokePaint.color = Color.argb(if (isLight) 150 else 80, 255, 255, 255)
        canvas.drawRoundRect(rectF, r, r, strokePaint)

        // Left half: 24-segment LED speed strip
        val pad = r * 0.8f
        val barLeft = left + pad
        val barRight = rectF.centerX() - 6f * dp
        val barH = max(4f * dp, h * 0.28f)
        val barTop = rectF.centerY() - barH / 2f
        val segGap = max(1.5f * dp, (barRight - barLeft) * 0.012f)
        val segW = (((barRight - barLeft) - segGap * (segmentCount - 1)) / segmentCount).coerceAtLeast(2f)
        val activeSegs = ((displayedSpeedKmh / maxSpeedKmh) * segmentCount).coerceIn(0f, segmentCount.toFloat())
        for (i in 0 until segmentCount) {
            val sx = barLeft + i * (segW + segGap)
            segRect.set(sx, barTop, sx + segW, barTop + barH)
            if (i < activeSegs) {
                glowPaint.color = speedZoneColor((i.toFloat() / segmentCount) * maxSpeedKmh, accent)
                canvas.drawRoundRect(segRect, barH * 0.35f, barH * 0.35f, glowPaint)
            } else {
                barTrackPaint.color = Color.argb(if (isLight) 42 else 52, 255, 255, 255)
                canvas.drawRoundRect(segRect, barH * 0.35f, barH * 0.35f, barTrackPaint)
            }
        }

        // Right half: concise Turkish live status strip
        val clock = SimpleDateFormat("HH:mm", trLocale).format(Date())
        val footer = buildList {
            add(clock)
            add("VİTES $gearLabel")
            if (snap.obd.isConnected && snap.obd.coolantTempC != null) {
                add("MOTOR ${snap.obd.coolantTempC}°C")
            } else {
                snap.weatherTempC?.let { add("${it.roundToInt()}°C") }
            }
            if (snap.gps.hasHeading && speedInt >= 2) add(compassShortTr(snap.gps.headingDeg))
        }.joinToString("  •  ")

        metaPaint.textAlign = Paint.Align.RIGHT
        metaPaint.textSize = (h * 0.42f).coerceAtLeast(9f)
        metaPaint.color = textPrimary
        canvas.drawText(footer, right - pad, rectF.centerY() + metaPaint.textSize * 0.35f, metaPaint)
    }

    private fun resolveSafeArea(w: Int, h: Int): Rect {
        if (!stableArea.isEmpty && stableArea.width() > 140 && stableArea.height() > 110) {
            return stableArea
        }
        if (!visibleArea.isEmpty && visibleArea.width() > 140 && visibleArea.height() > 110) {
            return visibleArea
        }
        return Rect(0, 0, w, h)
    }

    private fun speedZoneColor(speedKmh: Float, baseAccent: Int): Int = when {
        speedKmh >= 120f -> Color.rgb(248, 113, 113)
        speedKmh >= 90f -> Color.rgb(251, 191, 36)
        else -> baseAccent
    }

    private fun compassShortTr(deg: Float): String {
        val norm = ((deg % 360f) + 360f) % 360f
        return when {
            norm < 22.5f || norm >= 337.5f -> "K"
            norm < 67.5f -> "KD"
            norm < 112.5f -> "D"
            norm < 157.5f -> "GD"
            norm < 202.5f -> "G"
            norm < 247.5f -> "GB"
            norm < 292.5f -> "B"
            else -> "KB"
        }
    }
}
