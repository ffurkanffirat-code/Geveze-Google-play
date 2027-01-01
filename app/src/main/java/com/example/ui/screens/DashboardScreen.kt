package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.GpsOff
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChannelType
import com.example.data.CockpitLayoutStyle
import com.example.data.MediaChannel
import com.example.data.MediaTab
import com.example.data.OrientationMode
import com.example.ui.MainUiState
import com.example.ui.components.InlineCockpitClock
import com.example.ui.components.LiveAmbientBackground
import com.example.ui.components.LiveMapView
import com.example.ui.components.MultimediaPanel
import com.example.ui.components.SpeedometerGauge
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.NavBlue
import com.example.ui.theme.PopularAmber
import com.example.ui.theme.SmokedGlassBorder
import com.example.ui.theme.YouTubeRed
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: MainUiState,
    isLandscape: Boolean,
    onRequestLocationPermission: () -> Unit,
    onResetMaxSpeed: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenTab: (MediaTab) -> Unit,
    onPlayRadio: (MediaChannel) -> Unit,
    onPlayTv: (MediaChannel) -> Unit,
    onToggleDarkMode: () -> Unit,
    onCycleOrientation: () -> Unit,
    onShowAutoInfo: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onToggle3d: () -> Unit,
    onOpenNavSearch: () -> Unit,
    onStopNavigation: () -> Unit,
    onToggleVoiceGuidance: () -> Unit,
    voiceState: com.example.voice.VoiceAssistantState = com.example.voice.VoiceAssistantState(),
    onTriggerVoiceCommand: () -> Unit = {},
    onToggleWakeListening: () -> Unit = {},
    obdGearLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val activeFav = state.playback.channelId != null && state.playback.channelId in state.favoriteIds
    val topChannels = (state.radios.take(4) + state.tvs.take(4)).sortedByDescending { it.popularityScore }

    if (state.cockpitLayoutStyle.isMiniStyle) {
        FullScreenSquareCockpit(
            state = state,
            isLandscape = isLandscape,
            voiceState = voiceState,
            onRequestLocationPermission = onRequestLocationPermission,
            onResetMaxSpeed = onResetMaxSpeed,
            onTogglePlayPause = onTogglePlayPause,
            onOpenTab = onOpenTab,
            onOpenThemePicker = onOpenThemePicker,
            onToggle3d = onToggle3d,
            onOpenNavSearch = onOpenNavSearch,
            onStopNavigation = onStopNavigation,
            onToggleVoiceGuidance = onToggleVoiceGuidance,
            onShowAutoInfo = onShowAutoInfo,
            onTriggerVoiceCommand = onTriggerVoiceCommand,
            onToggleWakeListening = onToggleWakeListening,
            obdGearLabel = obdGearLabel,
            modifier = modifier,
        )
        return
    }

    // Harmonize active accent with selected Layout + Live Background theme
    val layoutAccent = Color(state.cockpitLayoutStyle.accentHex)
    val themeAccent = when (state.cockpitLayoutStyle) {
        CockpitLayoutStyle.LIME_SPORT -> layoutAccent
        CockpitLayoutStyle.EV_PRO -> Color(0xFF60A5FA)
        CockpitLayoutStyle.ANDROID_AUTO_SPLIT -> Color(0xFFFFCBA4)
        CockpitLayoutStyle.PANORAMIC_FIRE -> Color(state.cockpitThemeMode.accentHex)
        else -> layoutAccent
    }
    val themeSecondary = when (state.cockpitLayoutStyle) {
        CockpitLayoutStyle.LIME_SPORT -> Color(0xFF9EE81A)
        CockpitLayoutStyle.EV_PRO -> Color(0xFF6366F1)
        CockpitLayoutStyle.ANDROID_AUTO_SPLIT -> Color(0xFF60A5FA)
        CockpitLayoutStyle.PANORAMIC_FIRE -> Color(state.cockpitThemeMode.secondaryHex)
        else -> Color(state.cockpitLayoutStyle.secondaryHex)
    }

    val weatherIcon = when {
        state.weather.weatherCode in 51..67 || state.weather.weatherCode in 80..99 -> Icons.Outlined.WaterDrop
        state.weather.weatherCode in 0..1 && state.weather.isDay -> Icons.Outlined.WbSunny
        state.weather.weatherCode in 0..1 && !state.weather.isDay -> Icons.Outlined.NightsStay
        else -> Icons.Outlined.Cloud
    }

    val bottomStrip: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.35f to Color(0xA606080B),
                        1.0f to Color(0xEE06080B),
                    ),
                )
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PanoramicBottomTab(stringResource(R.string.tab_dashboard), Icons.Filled.Dashboard, true, themeAccent, { onOpenTab(MediaTab.DASHBOARD) }, "nav_dashboard")
            PanoramicBottomTab(stringResource(R.string.tab_radio), Icons.Filled.Radio, false, themeAccent, { onOpenTab(MediaTab.RADIO) }, "nav_radio")
            PanoramicBottomTab(stringResource(R.string.tab_tv), Icons.Filled.LiveTv, false, LiveCrimson, { onOpenTab(MediaTab.TV) }, "nav_tv")
            PanoramicBottomTab(stringResource(R.string.tab_youtube), Icons.Filled.PlayCircle, false, YouTubeRed, { onOpenTab(MediaTab.YOUTUBE) }, "nav_youtube")
            PanoramicBottomTab(stringResource(R.string.tab_yt_music), Icons.Filled.MusicNote, false, YouTubeRed, { onOpenTab(MediaTab.YOUTUBE_MUSIC) }, "nav_youtube_music")
            PanoramicBottomTab(stringResource(R.string.tab_ai), Icons.Filled.AutoAwesome, false, themeAccent, { onOpenTab(MediaTab.AI_ASSISTANT) }, "nav_ai_assistant")

            Spacer(Modifier.width(6.dp))

            // Compact live break reminder status chip
            val remMin = (state.breakReminder.remainingSeconds / 60L).toInt()
            val breakColor = when {
                state.breakReminder.isBreakDue -> LiveCrimson
                state.breakReminder.progressFraction > 0.75f -> PopularAmber
                else -> ActiveEmerald
            }
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(breakColor.copy(alpha = if (state.breakReminder.isBreakDue) 0.25f else 0.14f))
                    .clickable { onOpenTab(MediaTab.AI_ASSISTANT) }
                    .padding(horizontal = 8.dp)
                    .testTag("bottom_break_chip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Outlined.LocalCafe, contentDescription = "Mola durumu", tint = breakColor, modifier = Modifier.size(16.dp))
                Text(
                    text = if (state.breakReminder.isBreakDue) "MOLA!" else "${remMin}dk",
                    style = MaterialTheme.typography.labelSmall,
                    color = breakColor,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenThemePicker)
                        .padding(horizontal = 7.dp)
                        .testTag("bottom_weather_chip"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(weatherIcon, contentDescription = "Canlı hava durumu", tint = NavBlue, modifier = Modifier.size(16.dp))
                    Text(
                        text = state.weather.temperatureC?.let { "${it.roundToInt()}°C" } ?: "--°",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Medium,
                    )
                }

                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(themeAccent.copy(alpha = 0.16f))
                        .clickable(onClick = onOpenThemePicker)
                        .padding(horizontal = 9.dp)
                        .testTag("open_theme_picker_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Outlined.Palette, contentDescription = "Tema seç", tint = themeAccent, modifier = Modifier.size(16.dp))
                    Text("Tema", style = MaterialTheme.typography.labelSmall, color = themeAccent, fontWeight = FontWeight.SemiBold)
                }

                IconButton(onClick = onRequestLocationPermission, modifier = Modifier.testTag("bottom_gps_btn")) {
                    Icon(
                        imageVector = if (state.gpsTelemetry.hasFix) Icons.Outlined.GpsFixed else Icons.Outlined.GpsOff,
                        contentDescription = "GPS durumu",
                        tint = if (state.gpsTelemetry.hasFix) ActiveEmerald else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onCycleOrientation, modifier = Modifier.testTag("orientation_toggle_btn")) {
                    Icon(
                        imageVector = when (state.orientationMode) {
                            OrientationMode.AUTO -> Icons.Outlined.ScreenRotation
                            OrientationMode.LANDSCAPE -> Icons.Outlined.StayCurrentLandscape
                            OrientationMode.PORTRAIT -> Icons.Outlined.StayCurrentPortrait
                        },
                        contentDescription = "Ekran yönü",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onShowAutoInfo, modifier = Modifier.testTag("android_auto_info_chip")) {
                    Icon(Icons.Outlined.DirectionsCar, contentDescription = "Android Auto bilgi", tint = NavBlue, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onToggleDarkMode, modifier = Modifier.testTag("theme_toggle_btn")) {
                    Icon(
                        imageVector = if (state.isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = if (state.isDarkMode) "Gündüz modu" else "Gece modu",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (isLandscape) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF06080B)),
        ) {
            // Shared 60fps Live Animated Background beneath ALL 4 selectable dashboard layouts!
            LiveAmbientBackground(
                themeMode = state.cockpitThemeMode,
                weather = state.weather,
                speedKmh = state.gpsTelemetry.speedKmh,
                animationsEnabled = state.liveAnimationsEnabled,
                isDarkMode = state.isDarkMode,
                modifier = Modifier.fillMaxSize(),
            )

            when (state.cockpitLayoutStyle) {
                CockpitLayoutStyle.PANORAMIC_FIRE -> {
                    LiveMapView(
                        telemetry = state.gpsTelemetry,
                        isDarkMode = state.isDarkMode,
                        seamlesslyBlended = true,
                        navigationState = state.navigation,
                        onToggle3d = onToggle3d,
                        onOpenNavSearch = onOpenNavSearch,
                        onStopNavigation = onStopNavigation,
                        onToggleVoiceGuidance = onToggleVoiceGuidance,
                        modifier = Modifier
                            .fillMaxWidth(0.44f)
                            .fillMaxHeight()
                            .align(Alignment.CenterStart),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.32f)
                            .fillMaxHeight()
                            .padding(top = 12.dp, bottom = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        SpeedometerGauge(
                            telemetry = state.gpsTelemetry,
                            frameless = true,
                            accentColor = themeAccent,
                            secondaryAccent = themeSecondary,
                            onRequestLocationPermission = onRequestLocationPermission,
                            onResetMaxSpeed = onResetMaxSpeed,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                        Spacer(Modifier.height(4.dp))
                        InlineCockpitClock()
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxWidth(0.35f)
                            .fillMaxHeight()
                            .padding(end = 14.dp, top = 16.dp, bottom = 58.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MultimediaPanel(
                            playback = state.playback,
                            isFavorite = activeFav,
                            themeAccent = themeAccent,
                            onTogglePlayPause = onTogglePlayPause,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onToggleFavorite = { state.playback.channelId?.let(onToggleFavorite) },
                            onOpenTab = onOpenTab,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                        bottomStrip()
                    }
                }

                CockpitLayoutStyle.EV_PRO -> EvProDashboardLayout(
                    state = state,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onResetMaxSpeed = onResetMaxSpeed,
                    onTogglePlayPause = onTogglePlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onToggleFavorite = onToggleFavorite,
                    onOpenTab = onOpenTab,
                    onToggle3d = onToggle3d,
                    onOpenNavSearch = onOpenNavSearch,
                    onStopNavigation = onStopNavigation,
                    onToggleVoiceGuidance = onToggleVoiceGuidance,
                    bottomStrip = bottomStrip,
                    modifier = Modifier.fillMaxSize(),
                )

                CockpitLayoutStyle.LIME_SPORT -> LimeSportDashboardLayout(
                    state = state,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onResetMaxSpeed = onResetMaxSpeed,
                    onTogglePlayPause = onTogglePlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onOpenTab = onOpenTab,
                    onPlayRadio = onPlayRadio,
                    onPlayTv = onPlayTv,
                    onOpenThemePicker = onOpenThemePicker,
                    onToggle3d = onToggle3d,
                    onOpenNavSearch = onOpenNavSearch,
                    onStopNavigation = onStopNavigation,
                    onToggleVoiceGuidance = onToggleVoiceGuidance,
                    bottomStrip = bottomStrip,
                    modifier = Modifier.fillMaxSize(),
                )

                CockpitLayoutStyle.ANDROID_AUTO_SPLIT -> AndroidAutoSplitDashboardLayout(
                    state = state,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onTogglePlayPause = onTogglePlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onOpenTab = onOpenTab,
                    onToggle3d = onToggle3d,
                    onOpenNavSearch = onOpenNavSearch,
                    onStopNavigation = onStopNavigation,
                    onToggleVoiceGuidance = onToggleVoiceGuidance,
                    bottomStrip = bottomStrip,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> Unit
            }
        }
    } else {
        // Portrait phone cockpit layout — cohesive live animated background & active layout accents
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF06080B)),
        ) {
            LiveAmbientBackground(
                themeMode = state.cockpitThemeMode,
                weather = state.weather,
                speedKmh = state.gpsTelemetry.speedKmh,
                animationsEnabled = state.liveAnimationsEnabled,
                isDarkMode = state.isDarkMode,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x9906080B),
                            0.55f to Color(0x5506080B),
                            1.0f to Color(0xCC06080B),
                        )
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xB8111927),
                        border = BorderStroke(1.dp, SmokedGlassBorder),
                        modifier = Modifier.height(48.dp).clip(CircleShape).clickable(onClick = onOpenThemePicker),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(weatherIcon, contentDescription = null, tint = NavBlue, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (state.weather.temperatureC != null) {
                                    "${state.weather.temperatureC.roundToInt()}°C • ${state.weather.conditionLabel}"
                                } else {
                                    state.weather.conditionLabel
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = themeAccent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, themeAccent.copy(alpha = 0.55f)),
                        modifier = Modifier.height(48.dp).clip(CircleShape).clickable(onClick = onOpenThemePicker).testTag("portrait_theme_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.Palette, contentDescription = null, tint = themeAccent, modifier = Modifier.size(16.dp))
                            Text(
                                text = state.cockpitLayoutStyle.titleTr,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                            )
                        }
                    }
                }

                LiveMapView(
                    telemetry = state.gpsTelemetry,
                    isDarkMode = state.isDarkMode,
                    navigationState = state.navigation,
                    onToggle3d = onToggle3d,
                    onOpenNavSearch = onOpenNavSearch,
                    onStopNavigation = onStopNavigation,
                    onToggleVoiceGuidance = onToggleVoiceGuidance,
                    modifier = Modifier.fillMaxWidth().height(250.dp),
                )

                Column(
                    modifier = Modifier.fillMaxWidth().height(248.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SpeedometerGauge(
                        telemetry = state.gpsTelemetry,
                        frameless = true,
                        accentColor = themeAccent,
                        secondaryAccent = themeSecondary,
                        onRequestLocationPermission = onRequestLocationPermission,
                        onResetMaxSpeed = onResetMaxSpeed,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                    InlineCockpitClock()
                }

                MultimediaPanel(
                    playback = state.playback,
                    isFavorite = activeFav,
                    themeAccent = themeAccent,
                    onTogglePlayPause = onTogglePlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onToggleFavorite = { state.playback.channelId?.let(onToggleFavorite) },
                    onOpenTab = onOpenTab,
                    modifier = Modifier.fillMaxWidth().height(270.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Türkiye Popüler Canlı Kanallar", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text("Popülerliğe göre", style = MaterialTheme.typography.labelSmall, color = PopularAmber)
                }

                LazyRow(
                    contentPadding = PaddingValues(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(topChannels, key = { _, ch -> "dash_port_${ch.id}" }) { idx, channel ->
                        CompactPopularChannelChip(
                            channel = channel,
                            rank = idx + 1,
                            isActive = state.playback.channelId == channel.id,
                            onClick = {
                                if (channel.type == ChannelType.RADIO) onPlayRadio(channel) else {
                                    onPlayTv(channel)
                                    onOpenTab(MediaTab.TV)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PanoramicBottomTab(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(if (active) accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = label, tint = if (active) accent else Color.White.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color.White else Color.White.copy(alpha = 0.74f),
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
private fun CompactPopularChannelChip(
    channel: MediaChannel,
    rank: Int,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val accent = Color(channel.accentHex)
    Surface(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("popular_chip_${channel.id}"),
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) accent.copy(alpha = 0.24f) else Color(0xBF12161E),
        border = BorderStroke(1.dp, if (isActive) accent else SmokedGlassBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier.size(22.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("$rank", style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
            }
            Text(channel.name, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = if (channel.type == ChannelType.TV) Icons.Filled.LiveTv else Icons.Filled.Radio,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
