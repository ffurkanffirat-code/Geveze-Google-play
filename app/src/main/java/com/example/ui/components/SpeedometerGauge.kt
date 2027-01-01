package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GpsTelemetry
import com.example.data.SpeedColorRamp
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.SmokedGlassBorder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun SpeedometerGauge(
    telemetry: GpsTelemetry,
    compact: Boolean = false,
    frameless: Boolean = false,
    accentColor: Color = AmberGlow,
    secondaryAccent: Color = AmberWarm,
    onRequestLocationPermission: () -> Unit,
    onResetMaxSpeed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxGaugeSpeed = 160f
    val displayMax = if (telemetry.speedKmh > 155f) 240f else maxGaugeSpeed
    val animatedSpeed by animateFloatAsState(
        targetValue = telemetry.speedKmh.coerceIn(0f, displayMax),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "gps_speed_anim",
    )
    val speedFraction = (animatedSpeed / displayMax).coerceIn(0f, 1f)
    val isDarkOverlay = frameless || MaterialTheme.colorScheme.background.red < 0.3f

    val primaryTextColor = if (isDarkOverlay) Color(0xFFF5F7FA) else MaterialTheme.colorScheme.onSurface
    val mutedTextColor = if (isDarkOverlay) Color(0xFFB5BFCC) else MaterialTheme.colorScheme.onSurfaceVariant
    val trackColor = if (isDarkOverlay) Color.White.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    val statusColor = when {
        !telemetry.permissionGranted -> AmberGlow
        telemetry.hasFix -> ActiveEmerald
        else -> AmberGlow
    }
    val speedDynamicColor = Color(
        SpeedColorRamp.colorIntForSpeed(animatedSpeed, accentColor.toArgb()),
    )
    val speedRedIntensity = SpeedColorRamp.redIntensity(animatedSpeed)
    val density = LocalDensity.current

    val gaugeContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (frameless) 2.dp else if (compact) 10.dp else 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Subtle dark radial halo behind gauge numerals for razor-sharp readability over ambient art
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .aspectRatio(1f, matchHeightConstraintsFirst = true),
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerRadius = size.minDimension * 0.46f
                val startAngle = 140f
                val sweepTotal = 260f

                // Soft smoky backing circle adaptive to light/dark surfaces
                val haloCore = if (isDarkOverlay) Color(0xA6080A0D) else Color(0x18000000)
                val haloMid = if (isDarkOverlay) Color(0x70080A0D) else Color(0x0A000000)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to haloCore,
                        0.72f to haloMid,
                        1.0f to Color.Transparent,
                        center = center,
                        radius = outerRadius * 1.08f,
                    ),
                    radius = outerRadius * 1.08f,
                    center = center,
                )

                // Thin outer track ring
                val ringDiameter = outerRadius * 2f
                val ringTopLeft = Offset(center.x - outerRadius, center.y - outerRadius)
                drawArc(
                    color = trackColor,
                    startAngle = startAngle,
                    sweepAngle = sweepTotal,
                    useCenter = false,
                    topLeft = ringTopLeft,
                    size = Size(ringDiameter, ringDiameter),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                )

                // Smooth speed-responsive arc shifting from accent -> amber -> crimson -> deep dark red
                if (speedFraction > 0.005f) {
                    val activeColor = speedDynamicColor
                    // Soft glow stroke
                    drawArc(
                        color = activeColor.copy(alpha = 0.28f + speedRedIntensity * 0.24f),
                        startAngle = startAngle,
                        sweepAngle = sweepTotal * speedFraction,
                        useCenter = false,
                        topLeft = ringTopLeft,
                        size = Size(ringDiameter, ringDiameter),
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                    )
                    // Crisp foreground stroke
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(accentColor, secondaryAccent, activeColor),
                        ),
                        startAngle = startAngle,
                        sweepAngle = sweepTotal * speedFraction,
                        useCenter = false,
                        topLeft = ringTopLeft,
                        size = Size(ringDiameter, ringDiameter),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Fine radial ticks + numbered speed scale (0, 20, 40, ..., 160 / 240)
                val step = if (displayMax > 180f) 30 else 20
                val totalMajor = (displayMax / step).toInt()
                val minorPerMajor = 4
                val totalTicks = totalMajor * minorPerMajor
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = primaryTextColor.copy(alpha = 0.9f).toArgb()
                    textAlign = Paint.Align.CENTER
                    textSize = with(density) { (if (compact) 9.5.sp else 11.sp).toPx() }
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }

                for (i in 0..totalTicks) {
                    val frac = i.toFloat() / totalTicks
                    val angleDeg = startAngle + sweepTotal * frac
                    val rad = angleDeg * (PI / 180.0)
                    val isMajor = i % minorPerMajor == 0
                    val tickOuter = outerRadius * 0.955f
                    val tickInner = tickOuter - outerRadius * (if (isMajor) 0.085f else 0.045f)

                    val activeTick = frac <= speedFraction
                    drawLine(
                        color = when {
                            activeTick -> Color(SpeedColorRamp.colorIntForSpeed(frac * displayMax, accentColor.toArgb()))
                            isMajor -> primaryTextColor.copy(alpha = 0.72f)
                            else -> primaryTextColor.copy(alpha = 0.30f)
                        },
                        start = Offset(
                            center.x + (cos(rad) * tickInner).toFloat(),
                            center.y + (sin(rad) * tickInner).toFloat(),
                        ),
                        end = Offset(
                            center.x + (cos(rad) * tickOuter).toFloat(),
                            center.y + (sin(rad) * tickOuter).toFloat(),
                        ),
                        strokeWidth = if (isMajor) 1.8.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )

                    if (isMajor) {
                        val number = (i / minorPerMajor) * step
                        val labelR = tickInner - outerRadius * 0.135f
                        val lx = center.x + (cos(rad) * labelR).toFloat()
                        val ly = center.y + (sin(rad) * labelR).toFloat() + labelPaint.textSize * 0.35f
                        drawContext.canvas.nativeCanvas.drawText(number.toString(), lx, ly, labelPaint)
                    }
                }

                // Glowing amber-white speed needle pointer along outer arc
                val needleAngle = startAngle + sweepTotal * speedFraction
                val nRad = needleAngle * (PI / 180.0)
                val needleStartR = outerRadius * 0.62f
                val needleEndR = outerRadius * 0.99f
                val nStart = Offset(
                    center.x + (cos(nRad) * needleStartR).toFloat(),
                    center.y + (sin(nRad) * needleStartR).toFloat(),
                )
                val nEnd = Offset(
                    center.x + (cos(nRad) * needleEndR).toFloat(),
                    center.y + (sin(nRad) * needleEndR).toFloat(),
                )
                drawLine(
                    color = speedDynamicColor.copy(alpha = 0.45f),
                    start = nStart,
                    end = nEnd,
                    strokeWidth = 5.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = speedDynamicColor,
                    start = nStart,
                    end = nEnd,
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Center crisp speed readout + status labels
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = animatedSpeed.roundToInt().toString(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (frameless) 58.sp else if (compact) 40.sp else 52.sp,
                        lineHeight = if (frameless) 60.sp else if (compact) 42.sp else 54.sp,
                    ),
                    color = if (speedRedIntensity > 0.05f) {
                        Color(SpeedColorRamp.lerpArgb(primaryTextColor.toArgb(), speedDynamicColor.toArgb(), speedRedIntensity.coerceAtMost(0.88f)))
                    } else {
                        primaryTextColor
                    },
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.speed_unit),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = if (frameless) 14.sp else 12.sp),
                    color = mutedTextColor,
                )
                Spacer(Modifier.height(if (frameless) 8.dp else 4.dp))
                Text(
                    text = when {
                        !telemetry.permissionGranted -> "İZİN GEREKLİ"
                        !telemetry.gpsEnabled -> "GPS KAPALI"
                        telemetry.hasFix -> "GPS HAZIR"
                        else -> "GPS ARANIYOR"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = statusColor,
                )
                Text(
                    text = "MAKS ${telemetry.maxSpeedKmh.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                    color = primaryTextColor.copy(alpha = 0.72f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onResetMaxSpeed)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("reset_max_speed_chip"),
                )
            }

            // Subtle compass heading indicator on the right edge (mirrors "D" indicator in reference)
            if (telemetry.hasHeading) {
                Text(
                    text = headingToTurkishCompass(telemetry.headingDeg),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp,
                    ),
                    color = primaryTextColor.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = if (frameless) 4.dp else 6.dp),
                )
            }

            // Permission CTA anchored cleanly at bottom if GPS permission not granted
            if (!telemetry.permissionGranted) {
                Button(
                    onClick = onRequestLocationPermission,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                        .height(48.dp)
                        .testTag("grant_gps_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = secondaryAccent,
                        contentColor = Color(0xFF0A0D12),
                    ),
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GpsFixed,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.gps_grant_permission),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (frameless) {
        Box(modifier = modifier) { gaugeContent() }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, SmokedGlassBorder),
        ) {
            gaugeContent()
        }
    }
}

private fun headingToTurkishCompass(bearing: Float): String {
    val norm = ((bearing % 360f) + 360f) % 360f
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
