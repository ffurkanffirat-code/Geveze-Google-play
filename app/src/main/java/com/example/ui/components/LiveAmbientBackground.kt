package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CockpitThemeMode
import com.example.data.WeatherSnapshot
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ParticleSeed(
    val x: Float,
    val y: Float,
    val speed: Float,
    val size: Float,
    val phase: Float,
    val drift: Float,
    val alpha: Float,
)

private data class BokehLight(
    val x: Float,
    val y: Float,
    val radius: Float,
    val color: Color,
    val alpha: Float,
    val phase: Float,
)

@Composable
fun LiveAmbientBackground(
    themeMode: CockpitThemeMode,
    weather: WeatherSnapshot,
    speedKmh: Float = 0f,
    animationsEnabled: Boolean = true,
    isDarkMode: Boolean = true,
    modifier: Modifier = Modifier,
) {
    // Frame-synced smooth time clock (seconds) for true 60fps organic motion
    var timeSec by remember { mutableFloatStateOf(0f) }
    val inspection = LocalInspectionMode.current

    LaunchedEffect(animationsEnabled, inspection) {
        if (!animationsEnabled || inspection) return@LaunchedEffect
        var startNanos = -1L
        while (true) {
            withFrameNanos { nanos ->
                if (startNanos < 0L) startNanos = nanos
                timeSec = (nanos - startNanos) / 1_000_000_000f
            }
        }
    }

    val embers = remember {
        val rng = Random(42)
        List(44) {
            ParticleSeed(
                x = 0.25f + rng.nextFloat() * 0.72f,
                y = rng.nextFloat(),
                speed = 0.08f + rng.nextFloat() * 0.22f,
                size = 1.6f + rng.nextFloat() * 3.8f,
                phase = rng.nextFloat() * 6.28f,
                drift = 0.015f + rng.nextFloat() * 0.04f,
                alpha = 0.45f + rng.nextFloat() * 0.55f,
            )
        }
    }

    val rainDrops = remember {
        val rng = Random(108)
        List(78) {
            ParticleSeed(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                speed = 0.65f + rng.nextFloat() * 0.9f,
                size = 18f + rng.nextFloat() * 36f,
                phase = rng.nextFloat() * 6.28f,
                drift = -0.14f - rng.nextFloat() * 0.08f,
                alpha = 0.16f + rng.nextFloat() * 0.34f,
            )
        }
    }

    val snowFlakes = remember {
        val rng = Random(211)
        List(68) {
            ParticleSeed(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                speed = 0.06f + rng.nextFloat() * 0.12f,
                size = 2f + rng.nextFloat() * 4.5f,
                phase = rng.nextFloat() * 6.28f,
                drift = 0.018f + rng.nextFloat() * 0.03f,
                alpha = 0.35f + rng.nextFloat() * 0.55f,
            )
        }
    }

    val stars = remember {
        val rng = Random(309)
        List(95) {
            ParticleSeed(
                x = rng.nextFloat(),
                y = rng.nextFloat() * 0.85f,
                speed = 0.7f + rng.nextFloat() * 2.1f,
                size = 0.9f + rng.nextFloat() * 2.3f,
                phase = rng.nextFloat() * 6.28f,
                drift = 0f,
                alpha = 0.25f + rng.nextFloat() * 0.7f,
            )
        }
    }

    val cityBokeh = remember {
        val rng = Random(517)
        val palette = listOf(
            Color(0xFFFFB454),
            Color(0xFF38BDF8),
            Color(0xFFFF4D5A),
            Color(0xFF60A5FA),
            Color(0xFFFFD8A8),
        )
        List(18) { i ->
            BokehLight(
                x = rng.nextFloat(),
                y = 0.42f + rng.nextFloat() * 0.52f,
                radius = 28f + rng.nextFloat() * 75f,
                color = palette[i % palette.size],
                alpha = 0.06f + rng.nextFloat() * 0.11f,
                phase = rng.nextFloat() * 6.28f,
            )
        }
    }

    val emberPreview = if (inspection) painterResource(R.drawable.img_ember_wallpaper) else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDarkMode) Color(0xFF06080B) else Color(0xFF0C1420)),
    ) {
        if (themeMode == CockpitThemeMode.FIREPLACE) {
            AsyncImage(
                model = R.drawable.img_ember_wallpaper,
                contentDescription = null,
                placeholder = emberPreview,
                error = emberPreview,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            when (themeMode) {
                CockpitThemeMode.FIREPLACE -> drawLiveFireplace(timeSec, embers)
                CockpitThemeMode.WEATHER_LIVE -> drawLiveWeatherScene(timeSec, weather, rainDrops, snowFlakes, stars)
                CockpitThemeMode.RAIN_NIGHT -> drawRainyNightScene(timeSec, cityBokeh, rainDrops)
                CockpitThemeMode.AURORA -> drawAuroraScene(timeSec, stars)
                CockpitThemeMode.STARLIGHT -> drawStarlightScene(timeSec, stars)
                CockpitThemeMode.CARBON -> drawCarbonScene(timeSec, speedKmh)
            }
        }
    }
}

private fun DrawScope.drawLiveFireplace(t: Float, embers: List<ParticleSeed>) {
    // Undulating warm hearth glow across bottom center & right
    val pulse = 0.86f + 0.14f * sin(t * 3.1f) * cos(t * 1.9f + 0.5f)
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to Color(0xA606080B),
            0.40f to Color(0x4506080B),
            0.78f to Color(0x4006080B),
            1.0f to Color(0xD906080B),
        ),
    )

    // Left & right breathing warm hearth halos
    val hearthCenters = listOf(size.width * 0.44f, size.width * 0.62f, size.width * 0.80f)
    hearthCenters.forEachIndexed { idx, cx ->
        val localPulse = pulse * (0.85f + 0.15f * sin(t * (2.6f + idx * 0.7f) + idx))
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFFFF9029).copy(alpha = 0.24f * localPulse),
                0.45f to Color(0xFFD94A0B).copy(alpha = 0.13f * localPulse),
                1.0f to Color.Transparent,
                center = Offset(cx, size.height * 0.94f),
                radius = size.height * 0.58f,
            ),
            radius = size.height * 0.58f,
            center = Offset(cx, size.height * 0.94f),
        )
    }

    // Layered living flickering flame tongues along bottom edge
    val flamePositions = listOf(0.36f, 0.42f, 0.56f, 0.62f, 0.68f, 0.76f, 0.83f)
    flamePositions.forEachIndexed { idx, normX ->
        val baseX = size.width * normX
        val baseY = size.height * 1.02f
        val sway = sin(t * (3.8f + idx * 0.6f) + idx * 1.3f) * size.width * 0.016f
        val hFactor = 0.19f + 0.09f * abs(sin(t * (2.9f + idx * 0.45f) + idx * 2.1f))
        val tipY = size.height * (1f - hFactor)
        val halfW = size.width * (0.032f + (idx % 3) * 0.008f)

        val outerPath = Path().apply {
            moveTo(baseX - halfW, baseY)
            quadraticTo(baseX - halfW * 0.55f, baseY - size.height * hFactor * 0.5f, baseX + sway, tipY)
            quadraticTo(baseX + halfW * 0.55f, baseY - size.height * hFactor * 0.55f, baseX + halfW, baseY)
            close()
        }
        drawPath(
            path = outerPath,
            brush = Brush.verticalGradient(
                0f to Color(0xFFFFD06B).copy(alpha = 0.0f),
                0.35f to Color(0xFFFF7A1A).copy(alpha = 0.22f),
                0.85f to Color(0xFFFF4500).copy(alpha = 0.34f),
                1f to Color(0xFFFFA726).copy(alpha = 0.40f),
                startY = tipY,
                endY = baseY,
            ),
        )
    }

    // Rising drifting golden embers / sparks
    embers.forEach { e ->
        val progress = (e.y + t * e.speed) % 1f
        val py = size.height * (1.02f - progress * 0.92f)
        val wobble = sin(t * 2.2f + e.phase) * e.drift * size.width
        val px = size.width * e.x + wobble
        val fade = (1f - progress).coerceIn(0f, 1f) * (progress * 5f).coerceIn(0f, 1f)
        val emberColor = if (e.size > 3.2f) Color(0xFFFFDF8E) else Color(0xFFFF8F2B)
        drawCircle(
            color = emberColor.copy(alpha = e.alpha * fade * 0.85f),
            radius = e.size * (0.7f + 0.3f * fade),
            center = Offset(px, py),
        )
    }
}

private fun DrawScope.drawLiveWeatherScene(
    t: Float,
    weather: WeatherSnapshot,
    rainDrops: List<ParticleSeed>,
    snowFlakes: List<ParticleSeed>,
    stars: List<ParticleSeed>,
) {
    val code = weather.weatherCode
    val isStorm = code in 95..99
    val isSnow = code in 71..77 || code in 85..86
    val isRain = code in 51..67 || code in 80..82 || isStorm
    val isCloudy = code in 2..3 || code == 45 || code == 48
    val isDay = weather.isDay

    // Base atmospheric sky gradient driven by real WMO code & day/night
    val skyColors = when {
        isStorm -> listOf(Color(0xFF060A14), Color(0xFF101C30), Color(0xFF070B12))
        isSnow -> listOf(Color(0xFF0A1422), Color(0xFF1A2B42), Color(0xFF0D1724))
        isRain -> listOf(Color(0xFF07101C), Color(0xFF13263B), Color(0xFF080E18))
        isDay && !isCloudy -> listOf(Color(0xFF0B2545), Color(0xFF1D4E7A), Color(0xFF28425E))
        isDay && isCloudy -> listOf(Color(0xFF111C2A), Color(0xFF233245), Color(0xFF0E1621))
        else -> listOf(Color(0xFF050A16), Color(0xFF0E1C36), Color(0xFF070C14))
    }
    drawRect(brush = Brush.verticalGradient(skyColors))

    // Ambient celestial glow (Sun for clear day, Moon for clear night)
    if (!isRain && !isSnow && !isStorm) {
        if (isDay) {
            val sunPulse = 0.9f + 0.1f * sin(t * 0.8f)
            val sunCenter = Offset(size.width * 0.72f, size.height * 0.24f)
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color(0xFFFFD88A).copy(alpha = (if (isCloudy) 0.16f else 0.34f) * sunPulse),
                    0.4f to Color(0xFFFF9E44).copy(alpha = 0.12f * sunPulse),
                    1f to Color.Transparent,
                    center = sunCenter,
                    radius = size.minDimension * 0.85f,
                ),
                radius = size.minDimension * 0.85f,
                center = sunCenter,
            )
        } else {
            drawTwinklingStars(t, stars)
            val moonCenter = Offset(size.width * 0.68f, size.height * 0.22f)
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color(0xFFD6E9FF).copy(alpha = 0.22f),
                    0.4f to Color(0xFF60A5FA).copy(alpha = 0.08f),
                    1f to Color.Transparent,
                    center = moonCenter,
                    radius = size.minDimension * 0.65f,
                ),
                radius = size.minDimension * 0.65f,
                center = moonCenter,
            )
        }
    }

    // Soft drifting mist / clouds
    if (isCloudy || isRain || isStorm || isSnow) {
        repeat(5) { idx ->
            val driftX = ((idx * 0.27f) + t * (0.012f + idx * 0.003f)) % 1.4f - 0.2f
            val cy = size.height * (0.14f + idx * 0.12f)
            val rx = size.width * (0.28f + (idx % 2) * 0.08f)
            drawOval(
                brush = Brush.radialGradient(
                    0f to (if (isSnow) Color(0xFFDCEBFF) else Color(0xFF90A8C6)).copy(alpha = 0.08f),
                    1f to Color.Transparent,
                    center = Offset(size.width * driftX, cy),
                    radius = rx,
                ),
                topLeft = Offset(size.width * driftX - rx, cy - size.height * 0.16f),
                size = Size(rx * 2f, size.height * 0.32f),
            )
        }
    }

    // Weather particles
    if (isRain || isStorm) {
        drawRainStreaks(t, rainDrops, tint = if (isStorm) Color(0xFFA8CFFF) else Color(0xFF8FD3FF))
        // Occasional subtle lightning flash for real thunderstorms
        if (isStorm) {
            val cycle = t % 6.5f
            val flash = if (cycle in 5.8f..5.95f || cycle in 6.02f..6.10f) 0.22f else 0f
            if (flash > 0f) {
                drawRect(color = Color(0xFFDDEEFF).copy(alpha = flash))
            }
        }
    } else if (isSnow) {
        drawSnowFlakes(t, snowFlakes)
    }
}

private fun DrawScope.drawRainyNightScene(
    t: Float,
    bokeh: List<BokehLight>,
    rainDrops: List<ParticleSeed>,
) {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF04070D), Color(0xFF0B1424), Color(0xFF070A10)),
        ),
    )
    // Soft glowing night city bokeh circles
    bokeh.forEach { b ->
        val pulse = 0.85f + 0.15f * sin(t * 0.9f + b.phase)
        val center = Offset(size.width * b.x, size.height * b.y)
        drawCircle(
            brush = Brush.radialGradient(
                0f to b.color.copy(alpha = b.alpha * pulse),
                0.65f to b.color.copy(alpha = b.alpha * 0.35f * pulse),
                1f to Color.Transparent,
                center = center,
                radius = b.radius,
            ),
            radius = b.radius,
            center = center,
        )
    }
    drawRainStreaks(t, rainDrops, tint = Color(0xFF9ACBFF))
}

private fun DrawScope.drawAuroraScene(t: Float, stars: List<ParticleSeed>) {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF040812), Color(0xFF081A24), Color(0xFF050911)),
        ),
    )
    drawTwinklingStars(t, stars)

    val bands = listOf(
        Triple(0.28f, Color(0xFF22E5A8), 0.18f),
        Triple(0.38f, Color(0xFF00D4FF), 0.15f),
        Triple(0.46f, Color(0xFF7C4DFF), 0.12f),
    )
    bands.forEachIndexed { idx, (baseNormY, color, alpha) ->
        val path = Path()
        val steps = 20
        val baseY = size.height * baseNormY
        path.moveTo(0f, baseY)
        for (i in 0..steps) {
            val x = size.width * (i.toFloat() / steps)
            val wave = sin(i * 0.45f + t * (0.45f + idx * 0.12f) + idx * 1.4f) * size.height * 0.08f
            val wave2 = cos(i * 0.25f - t * 0.28f) * size.height * 0.04f
            path.lineTo(x, baseY + wave + wave2)
        }
        path.lineTo(size.width, size.height)
        path.lineTo(0f, size.height)
        path.close()

        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                0f to color.copy(alpha = alpha),
                0.45f to color.copy(alpha = alpha * 0.35f),
                1f to Color.Transparent,
                startY = baseY - size.height * 0.12f,
                endY = size.height * 0.9f,
            ),
        )
    }
}

private fun DrawScope.drawStarlightScene(t: Float, stars: List<ParticleSeed>) {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF03050C), Color(0xFF0B0E1F), Color(0xFF06070D)),
        ),
    )
    // Soft violet nebula glow
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFF7C4DFF).copy(alpha = 0.16f),
            0.55f to Color(0xFF38BDF8).copy(alpha = 0.05f),
            1f to Color.Transparent,
            center = Offset(size.width * 0.65f, size.height * 0.35f),
            radius = size.minDimension * 0.9f,
        ),
        radius = size.minDimension * 0.9f,
        center = Offset(size.width * 0.65f, size.height * 0.35f),
    )
    drawTwinklingStars(t, stars)

    // Subtle periodic shooting star across the upper sky
    val shootPhase = (t % 7.5f) / 7.5f
    if (shootPhase < 0.18f) {
        val p = shootPhase / 0.18f
        val startX = size.width * (0.28f + p * 0.42f)
        val startY = size.height * (0.08f + p * 0.24f)
        val tailLen = size.width * 0.09f
        val alpha = sin(p * PI.toFloat()).coerceIn(0f, 1f) * 0.75f
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, Color(0xFFE0E7FF).copy(alpha = alpha)),
                start = Offset(startX - tailLen, startY - tailLen * 0.48f),
                end = Offset(startX, startY),
            ),
            start = Offset(startX - tailLen, startY - tailLen * 0.48f),
            end = Offset(startX, startY),
            strokeWidth = 2f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawCarbonScene(t: Float, speedKmh: Float) {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF06070A), Color(0xFF101318), Color(0xFF050608)),
        ),
    )
    // Subtle precision diagonal carbon weave lines
    val step = 28f
    var x = -size.height
    while (x < size.width + size.height) {
        drawLine(
            color = Color.White.copy(alpha = 0.025f),
            start = Offset(x, 0f),
            end = Offset(x + size.height, size.height),
            strokeWidth = 1f,
        )
        x += step
    }
    // Dynamic speed-reactive crimson/redline ambient horizon glow
    val intensity = (0.08f + (speedKmh / 180f).coerceIn(0f, 1f) * 0.26f) * (0.94f + 0.06f * sin(t * 2f))
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFFFF3B4E).copy(alpha = intensity),
            0.6f to Color(0xFFFF3B4E).copy(alpha = intensity * 0.22f),
            1f to Color.Transparent,
            center = Offset(size.width * 0.56f, size.height * 0.96f),
            radius = size.height * 0.72f,
        ),
        radius = size.height * 0.72f,
        center = Offset(size.width * 0.56f, size.height * 0.96f),
    )
}

private fun DrawScope.drawTwinklingStars(t: Float, stars: List<ParticleSeed>) {
    stars.forEach { s ->
        val twinkle = 0.35f + 0.65f * abs(sin(t * s.speed + s.phase))
        drawCircle(
            color = Color(0xFFEAF2FF).copy(alpha = s.alpha * twinkle),
            radius = s.size,
            center = Offset(size.width * s.x, size.height * s.y),
        )
    }
}

private fun DrawScope.drawRainStreaks(t: Float, drops: List<ParticleSeed>, tint: Color) {
    drops.forEach { d ->
        val yNorm = (d.y + t * d.speed) % 1.2f - 0.1f
        val xNorm = (d.x + t * d.drift * d.speed + 10f) % 1.2f - 0.1f
        val start = Offset(size.width * xNorm, size.height * yNorm)
        val end = Offset(start.x + d.size * d.drift * 1.4f, start.y + d.size)
        drawLine(
            color = tint.copy(alpha = d.alpha),
            start = start,
            end = end,
            strokeWidth = 1.6f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSnowFlakes(t: Float, flakes: List<ParticleSeed>) {
    flakes.forEach { f ->
        val yNorm = (f.y + t * f.speed) % 1.1f - 0.05f
        val xNorm = f.x + sin(t * 1.1f + f.phase) * f.drift
        drawCircle(
            color = Color(0xFFF0F7FF).copy(alpha = f.alpha),
            radius = f.size,
            center = Offset(size.width * xNorm, size.height * yNorm),
        )
    }
}
