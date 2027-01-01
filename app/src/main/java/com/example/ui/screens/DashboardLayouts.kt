package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ActiveMediaKind
import com.example.data.ChannelType
import com.example.data.MediaChannel
import com.example.data.MediaTab
import com.example.data.WeatherSnapshot
import com.example.ui.MainUiState
import com.example.ui.components.LiveMapView
import com.example.ui.components.MultimediaPanel
import com.example.ui.components.SpeedometerGauge
import com.example.ui.components.rememberCurrentTimeMillis
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.NavBlue
import com.example.ui.theme.YouTubeRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private fun weatherIconFor(weather: WeatherSnapshot) = when {
    weather.weatherCode in 51..67 || weather.weatherCode in 80..99 -> Icons.Outlined.WaterDrop
    weather.weatherCode in 0..1 && weather.isDay -> Icons.Outlined.WbSunny
    weather.weatherCode in 0..1 && !weather.isDay -> Icons.Outlined.NightsStay
    else -> Icons.Outlined.Cloud
}

private fun headingLabel(bearing: Float): String {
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

/**
 * Image 1 Inspired Layout: Deep indigo-violet EV Cockpit with giant left digital speed,
 * segmented speed bar, central map card, and right stacked media + live weather cards.
 */
@Composable
fun EvProDashboardLayout(
    state: MainUiState,
    onRequestLocationPermission: () -> Unit,
    onResetMaxSpeed: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenTab: (MediaTab) -> Unit,
    onToggle3d: () -> Unit,
    onOpenNavSearch: () -> Unit,
    onStopNavigation: () -> Unit,
    onToggleVoiceGuidance: () -> Unit,
    bottomStrip: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val evBlue = Color(0xFF3B82F6)
    val evViolet = Color(0xFF6366F1)
    val evCard = Color(0xD910152B)
    val evBorder = Color(0x386366F1)
    val nowMillis = rememberCurrentTimeMillis()
    val trLocale = remember { Locale.forLanguageTag("tr-TR") }
    val timeText = remember(nowMillis / 1000L) {
        SimpleDateFormat("HH:mm", trLocale).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis / 60000L) {
        SimpleDateFormat("EEE d MMM", trLocale).format(Date(nowMillis))
    }
    val activeFav = state.playback.channelId != null && state.playback.channelId in state.favoriteIds

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x99080B1A), Color(0x880D122C), Color(0xCC060914))
                )
            ),
    ) {
        // Sleek minimal top status bar (mirrors Image 1)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(timeText, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                Text(dateText, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
            }
            Text(
                text = state.gpsTelemetry.locationLabel ?: "YolMedya EV Kokpit",
                style = MaterialTheme.typography.labelMedium,
                color = evBlue.copy(alpha = 0.95f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(weatherIconFor(state.weather), null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(15.dp))
                Text(
                    text = state.weather.temperatureC?.let { "${it.roundToInt()}°C" } ?: "--°",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                )
            }
        }

        // Main 3-column EV grid
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Left Column: Giant Digital Speedometer + Segmented Telemetry
            Surface(
                modifier = Modifier.weight(0.78f).fillMaxHeight(),
                shape = RoundedCornerShape(20.dp),
                color = evCard,
                border = BorderStroke(1.dp, evBorder),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Mode pills strip (real heading & GPS status)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("K", "D", "G", "B").forEach { dir ->
                                val active = state.gpsTelemetry.hasHeading && headingLabel(state.gpsTelemetry.headingDeg).startsWith(dir)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) evBlue else Color.Transparent)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = dir,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) Color.White else Color.White.copy(alpha = 0.45f),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, evBorder),
                        ) {
                            Text(
                                text = if (state.gpsTelemetry.hasFix) "GPS" else "BEKLE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.gpsTelemetry.hasFix) ActiveEmerald else AmberGlow,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }

                    // Giant numeric speed
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = state.gpsTelemetry.speedKmh.roundToInt().toString(),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 68.sp,
                                lineHeight = 68.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                        )
                        Text(
                            text = "km/s",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.padding(bottom = 12.dp),
                        )
                    }

                    // Segmented power/speed bar (real GPS speed / 180)
                    val filledSegments = ((state.gpsTelemetry.speedKmh / 180f) * 20).roundToInt().coerceIn(0, 20)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("HIZ BANDI", style = MaterialTheme.typography.labelSmall, color = ActiveEmerald)
                            Text(
                                text = "MAKS ${state.gpsTelemetry.maxSpeedKmh.roundToInt()} km/s",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onResetMaxSpeed),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().height(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                        ) {
                            repeat(20) { idx ->
                                val barColor = when {
                                    idx >= filledSegments -> Color.White.copy(alpha = 0.14f)
                                    idx > 14 -> LiveCrimson
                                    idx > 10 -> evViolet
                                    else -> ActiveEmerald
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(barColor),
                                )
                            }
                        }
                    }

                    // Real GPS telemetry row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        EvMiniMetric("YÖN", if (state.gpsTelemetry.hasHeading) headingLabel(state.gpsTelemetry.headingDeg) else "--")
                        EvMiniMetric(
                            "HASSASİYET",
                            state.gpsTelemetry.accuracyMeters?.let { "±${it.roundToInt()}m" } ?: "--",
                        )
                        EvMiniMetric(
                            "RÜZGAR",
                            state.weather.windKmh?.let { "${it.roundToInt()} km/s" } ?: "--",
                        )
                    }

                    if (!state.gpsTelemetry.permissionGranted) {
                        Surface(
                            shape = CircleShape,
                            color = evBlue,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onRequestLocationPermission),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("Konum İzni Ver", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                    }
                }
            }

            // Center Column: Dominant Interactive 3D Map with Turn-by-Turn Navigation
            LiveMapView(
                telemetry = state.gpsTelemetry,
                isDarkMode = true,
                navigationState = state.navigation,
                onToggle3d = onToggle3d,
                onOpenNavSearch = onOpenNavSearch,
                onStopNavigation = onStopNavigation,
                onToggleVoiceGuidance = onToggleVoiceGuidance,
                modifier = Modifier.weight(1.22f).fillMaxHeight(),
            )

            // Right Column: Stacked Now Playing Media Card + Live Weather & Quick Sources
            Column(
                modifier = Modifier.weight(0.96f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MultimediaPanel(
                    playback = state.playback,
                    isFavorite = activeFav,
                    themeAccent = evBlue,
                    onTogglePlayPause = onTogglePlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onToggleFavorite = { state.playback.channelId?.let(onToggleFavorite) },
                    onOpenTab = onOpenTab,
                    modifier = Modifier.weight(1.42f).fillMaxWidth(),
                )

                Surface(
                    modifier = Modifier.weight(0.75f).fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = evCard,
                    border = BorderStroke(1.dp, evBorder),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("CANLI HAVA", style = MaterialTheme.typography.labelSmall, color = evBlue)
                            Text(
                                text = state.weather.temperatureC?.let { "${it.roundToInt()}°C" } ?: "--°",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                            Text(
                                text = state.weather.conditionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(weatherIconFor(state.weather), null, tint = evBlue, modifier = Modifier.size(28.dp))
                            state.weather.humidityPercent?.let {
                                Text("Nem %$it", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                            }
                            state.weather.windKmh?.let {
                                Text("${it.roundToInt()} km/s", style = MaterialTheme.typography.labelSmall, color = evViolet.copy(alpha = 0.9f))
                            }
                        }
                    }
                }
            }
        }

        bottomStrip()
    }
}

@Composable
private fun EvMiniMetric(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.55f))
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
    }
}

/**
 * Image 2 Inspired Layout: Matte carbon grid with vivid neon-lime (#C8F53B) accents,
 * left vertical circular icon sidebar, bento cards, popular channels list, and lime dial speedometer.
 */
@Composable
fun LimeSportDashboardLayout(
    state: MainUiState,
    onRequestLocationPermission: () -> Unit,
    onResetMaxSpeed: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenTab: (MediaTab) -> Unit,
    onPlayRadio: (MediaChannel) -> Unit,
    onPlayTv: (MediaChannel) -> Unit,
    onOpenThemePicker: () -> Unit,
    onToggle3d: () -> Unit,
    onOpenNavSearch: () -> Unit,
    onStopNavigation: () -> Unit,
    onToggleVoiceGuidance: () -> Unit,
    bottomStrip: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lime = Color(0xFFC8F53B)
    val cardBg = Color(0xE0131614)
    val cardBorder = Color(0x28C8F53B)
    val nowMillis = rememberCurrentTimeMillis()
    val trLocale = remember { Locale.forLanguageTag("tr-TR") }
    val timeText = remember(nowMillis / 1000L) {
        SimpleDateFormat("HH:mm", trLocale).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis / 60000L) {
        SimpleDateFormat("d MMM EEEE", trLocale).format(Date(nowMillis))
    }
    val popular = remember(state.radios, state.tvs) {
        (state.radios.take(3) + state.tvs.take(2)).sortedByDescending { it.popularityScore }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xCC0A0C0A)),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Left vertical circular icon sidebar (mirrors Image 2)
            Surface(
                modifier = Modifier.width(56.dp).fillMaxHeight(),
                shape = RoundedCornerShape(22.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    LimeRailIcon(Icons.Filled.Dashboard, true, lime) { onOpenTab(MediaTab.DASHBOARD) }
                    LimeRailIcon(Icons.Filled.Radio, false, lime) { onOpenTab(MediaTab.RADIO) }
                    LimeRailIcon(Icons.Filled.LiveTv, false, lime) { onOpenTab(MediaTab.TV) }
                    LimeRailIcon(Icons.Filled.PlayCircle, false, lime) { onOpenTab(MediaTab.YOUTUBE) }
                    LimeRailIcon(Icons.Outlined.AutoAwesome, false, lime) { onOpenTab(MediaTab.AI_ASSISTANT) }
                    LimeRailIcon(Icons.Outlined.Palette, false, lime, onClick = onOpenThemePicker)
                }
            }

            // Column 1: Tall rounded 3D Map card + compact media bar below
            Column(
                modifier = Modifier.weight(1.1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiveMapView(
                    telemetry = state.gpsTelemetry,
                    isDarkMode = true,
                    navigationState = state.navigation,
                    onToggle3d = onToggle3d,
                    onOpenNavSearch = onOpenNavSearch,
                    onStopNavigation = onStopNavigation,
                    onToggleVoiceGuidance = onToggleVoiceGuidance,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )

                // Slim horizontal lime player bar (mirrors bottom media bar of Image 2)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(lime.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.playback.kind == ActiveMediaKind.TV) Icons.Filled.LiveTv else Icons.Filled.Radio,
                                contentDescription = null,
                                tint = lime,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.playback.title.ifBlank { "YolMedya Hazır" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = state.playback.subtitle.ifBlank { "Radyo veya TV seçin" },
                                style = MaterialTheme.typography.labelSmall,
                                color = lime.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onPrevious) {
                            Icon(Icons.Filled.SkipPrevious, "Önceki", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = lime,
                            modifier = Modifier.minimumInteractiveComponentSize().size(40.dp).clip(CircleShape).clickable(onClick = onTogglePlayPause),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (state.playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Oynat/Duraklat",
                                    tint = Color(0xFF0A0E04),
                                )
                            }
                        }
                        IconButton(onClick = onNext) {
                            Icon(Icons.Filled.SkipNext, "Sonraki", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // Column 2: Weather Card + Popular Live Channels List (mirrors Climate + Calendar of Image 2)
            Column(
                modifier = Modifier.weight(0.95f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth().weight(0.78f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Hava Durumu", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.72f))
                            Text(
                                text = state.weather.temperatureC?.let { "${it.roundToInt()}° C" } ?: "--°",
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                            Text(
                                text = state.weather.conditionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = lime,
                            )
                        }
                        Icon(weatherIconFor(state.weather), null, tint = lime, modifier = Modifier.size(38.dp))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth().weight(1.22f),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Popüler Kanallar",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        popular.take(3).forEach { ch ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .clickable {
                                        if (ch.type == ChannelType.RADIO) onPlayRadio(ch) else {
                                            onPlayTv(ch)
                                            onOpenTab(MediaTab.TV)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(22.dp)
                                        .clip(CircleShape)
                                        .background(lime),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (ch.type == ChannelType.TV) "Canlı TV" else "Canlı Radyo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.55f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Column 3: Clock Card + Neon Lime Numbered Speedometer
            Column(
                modifier = Modifier.weight(0.95f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(timeText, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            Text(dateText, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.68f))
                        }
                        Icon(
                            imageVector = Icons.Outlined.GpsFixed,
                            contentDescription = "GPS",
                            tint = if (state.gpsTelemetry.hasFix) lime else Color.White.copy(alpha = 0.4f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                SpeedometerGauge(
                    telemetry = state.gpsTelemetry,
                    compact = true,
                    frameless = false,
                    accentColor = lime,
                    secondaryAccent = Color(0xFF9EE81A),
                    onRequestLocationPermission = onRequestLocationPermission,
                    onResetMaxSpeed = onResetMaxSpeed,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
        }
        bottomStrip()
    }
}

@Composable
private fun LimeRailIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    lime: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = if (active) lime else Color.White.copy(alpha = 0.08f),
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) Color(0xFF0A0E04) else Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Image 4 Inspired Layout: Iconic modern 3-column Android Auto Coolwalk split screen:
 * Giant left map with floating speed badge, center slate Clock + Weather card,
 * right warm-tinted Now Playing card with large circular peach/amber Play button.
 */
@Composable
fun AndroidAutoSplitDashboardLayout(
    state: MainUiState,
    onRequestLocationPermission: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenTab: (MediaTab) -> Unit,
    onToggle3d: () -> Unit,
    onOpenNavSearch: () -> Unit,
    onStopNavigation: () -> Unit,
    onToggleVoiceGuidance: () -> Unit,
    bottomStrip: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nowMillis = rememberCurrentTimeMillis()
    val trLocale = remember { Locale.forLanguageTag("tr-TR") }
    val timeText = remember(nowMillis / 1000L) {
        SimpleDateFormat("HH:mm", trLocale).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis / 60000L) {
        SimpleDateFormat("EEEE, d MMM", trLocale).format(Date(nowMillis)).replaceFirstChar { it.titlecase(trLocale) }
    }
    val warmPeach = Color(0xFFFFCBA4)
    val artDrawable = when (state.playback.kind) {
        ActiveMediaKind.TV -> R.drawable.img_tv_broadcast
        ActiveMediaKind.RADIO -> R.drawable.img_radio_studio
        else -> R.drawable.img_media_vinyl
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(artDrawable) else null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xB8080A0E)),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Left ~48%: Dominant Map Card with floating circular Speed Badge
            Box(modifier = Modifier.weight(1.45f).fillMaxHeight()) {
                LiveMapView(
                    telemetry = state.gpsTelemetry,
                    isDarkMode = true,
                    navigationState = state.navigation,
                    onToggle3d = onToggle3d,
                    onOpenNavSearch = onOpenNavSearch,
                    onStopNavigation = onStopNavigation,
                    onToggleVoiceGuidance = onToggleVoiceGuidance,
                    modifier = Modifier.fillMaxSize(),
                )
                // Signature floating rounded speed badge (mirrors "84 km/h" overlay in Image 4)
                Surface(
                    shape = CircleShape,
                    color = Color(0xE0131D2B),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                        .size(76.dp)
                        .clip(CircleShape)
                        .clickable { if (!state.gpsTelemetry.permissionGranted) onRequestLocationPermission() },
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = state.gpsTelemetry.speedKmh.roundToInt().toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            text = "km/s",
                            style = MaterialTheme.typography.labelSmall,
                            color = NavBlue,
                        )
                    }
                }
            }

            // Center ~26%: Clean Slate Clock + Weather Card
            Surface(
                modifier = Modifier.weight(0.78f).fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xD91A222D),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 46.sp,
                                lineHeight = 48.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color.White,
                        )
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 12.dp),
                    ) {
                        Icon(
                            imageVector = weatherIconFor(state.weather),
                            contentDescription = "Hava durumu",
                            tint = NavBlue,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text = state.weather.temperatureC?.let { "${it.roundToInt()}°C" } ?: "--°",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                        )
                    }
                }
            }

            // Right ~26%: Warm-tinted Now Playing Card with big circular peach Play button
            Surface(
                modifier = Modifier.weight(0.84f).fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xD9201715),
                border = BorderStroke(1.dp, warmPeach.copy(alpha = 0.22f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(warmPeach.copy(alpha = 0.14f), Color.Transparent)
                            )
                        )
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                when (state.playback.kind) {
                                    ActiveMediaKind.TV -> onOpenTab(MediaTab.TV)
                                    ActiveMediaKind.YOUTUBE -> onOpenTab(MediaTab.YOUTUBE)
                                    ActiveMediaKind.YOUTUBE_MUSIC -> onOpenTab(MediaTab.YOUTUBE_MUSIC)
                                    else -> onOpenTab(MediaTab.RADIO)
                                }
                            },
                    ) {
                        AsyncImage(
                            model = artDrawable,
                            contentDescription = "Medya kapağı",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.playback.title.ifBlank { "YolMedya" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = state.playback.subtitle.ifBlank { "Canlı Radyo & TV" },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Thin warm progress bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (state.playback.isPlaying) 0.5f else 0.15f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(warmPeach),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onPrevious, modifier = Modifier.testTag("split_prev_btn")) {
                            Icon(Icons.Filled.SkipPrevious, "Önceki", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Surface(
                            shape = CircleShape,
                            color = warmPeach,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onTogglePlayPause)
                                .testTag("split_play_pause_btn"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (state.playback.isBuffering) {
                                    CircularProgressIndicator(color = Color(0xFF1F120A), strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                                } else {
                                    Icon(
                                        imageVector = if (state.playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = "Oynat/Duraklat",
                                        tint = Color(0xFF1F120A),
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onNext, modifier = Modifier.testTag("split_next_btn")) {
                            Icon(Icons.Filled.SkipNext, "Sonraki", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                }
            }
        }

        bottomStrip()
    }
}
