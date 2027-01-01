package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Fireplace
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppIconOption
import com.example.data.CockpitLayoutStyle
import com.example.data.CockpitThemeMode
import com.example.data.WeatherSnapshot
import com.example.ui.theme.SmokedGlassBorder
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    selectedLayout: CockpitLayoutStyle,
    selectedTheme: CockpitThemeMode,
    selectedAppIcon: AppIconOption,
    animationsEnabled: Boolean,
    weather: WeatherSnapshot,
    locationLabel: String?,
    onSelectLayout: (CockpitLayoutStyle) -> Unit,
    onSelectTheme: (CockpitThemeMode) -> Unit,
    onSelectAppIcon: (AppIconOption) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onRefreshWeather: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = Color(selectedTheme.accentHex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0D1117),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Kokpit Temaları & Ayarlar",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Düzen, canlı arkaplan ve uygulama simgesini seçin",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Canlı", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                    Switch(
                        checked = animationsEnabled,
                        onCheckedChange = onToggleAnimations,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF06080B),
                            checkedTrackColor = accent,
                        ),
                        modifier = Modifier.testTag("theme_live_anim_switch"),
                    )
                }
            }

            // Section 0: Switchable Geveze Launcher Icons (activity-alias)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Uygulama Simgesi",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
                Text(
                    text = "Ana ekranda birkaç sn içinde değişir",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.6f),
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(AppIconOption.entries) { option ->
                    val isSelected = option == selectedAppIcon
                    val optionAccent = Color(option.accentHex)
                    Surface(
                        modifier = Modifier
                            .width(108.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectAppIcon(option) }
                            .testTag("app_icon_card_${option.name.lowercase()}"),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF151C28),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) optionAccent else SmokedGlassBorder,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(option.bgHex)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(option.markDrawableRes),
                                    contentDescription = option.titleTr,
                                    modifier = Modifier.fillMaxSize().padding(5.dp),
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0D1117)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Seçili",
                                            tint = optionAccent,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = option.titleTr,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Section 1: 4 Selectable Home Dashboard Layout Themes (matching the 4 user references!)
            Text(
                text = "Ana Sayfa Düzeni",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(CockpitLayoutStyle.entries) { style ->
                    val isSelected = style == selectedLayout
                    val styleAccent = Color(style.accentHex)
                    Surface(
                        modifier = Modifier
                            .width(168.dp)
                            .height(106.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectLayout(style) }
                            .testTag("layout_card_${style.name.lowercase()}"),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(style.cardBgHex),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) styleAccent else SmokedGlassBorder,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(10.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            // Miniature wireframe preview matching each reference layout!
                            Box(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                LayoutMiniWireframe(style = style, accent = styleAccent)
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Seçili",
                                        tint = styleAccent,
                                        modifier = Modifier.align(Alignment.TopEnd).size(18.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = style.titleTr,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                )
                                Text(
                                    text = style.subtitleTr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Live Weather Telemetry Bar
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF151C28),
                border = BorderStroke(1.dp, SmokedGlassBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF38BDF8).copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = when {
                                    weather.weatherCode in 51..67 || weather.weatherCode in 80..99 -> Icons.Outlined.WaterDrop
                                    weather.weatherCode in 0..1 && weather.isDay -> Icons.Outlined.WbSunny
                                    weather.weatherCode in 0..1 && !weather.isDay -> Icons.Outlined.NightsStay
                                    else -> Icons.Outlined.Cloud
                                },
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = if (weather.temperatureC != null) {
                                    "${weather.temperatureC.roundToInt()}°C • ${weather.conditionLabel}"
                                } else {
                                    weather.errorMessage ?: weather.conditionLabel
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                            )
                            Text(
                                text = buildString {
                                    append(locationLabel ?: if (weather.isFromGps) "GPS Konumu" else "İstanbul (GPS bekleniyor)")
                                    weather.windKmh?.let { append(" • ${it.roundToInt()} km/s") }
                                    weather.humidityPercent?.let { append(" • %$it nem") }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.68f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    IconButton(onClick = onRefreshWeather, modifier = Modifier.testTag("weather_refresh_btn")) {
                        if (weather.isLoading) {
                            CircularProgressIndicator(color = Color(0xFF38BDF8), strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Yenile", tint = Color.White)
                        }
                    }
                }
            }

            // Section 2: 6 Live Animated Ambient Backgrounds
            Text(
                text = "Canlı Arkaplan Efekti",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(CockpitThemeMode.entries) { mode ->
                    val isSelected = mode == selectedTheme
                    val modeAccent = Color(mode.accentHex)
                    Surface(
                        modifier = Modifier
                            .width(156.dp)
                            .height(106.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectTheme(mode) }
                            .testTag("theme_card_${mode.name.lowercase()}"),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) modeAccent else SmokedGlassBorder,
                        ),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LiveAmbientBackground(
                                themeMode = mode,
                                weather = weather,
                                speedKmh = 80f,
                                animationsEnabled = animationsEnabled,
                                isDarkMode = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0f to Color.Black.copy(alpha = 0.2f),
                                            1f to Color.Black.copy(alpha = 0.85f),
                                        )
                                    ),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth().padding(9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(modeAccent.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = when (mode) {
                                            CockpitThemeMode.FIREPLACE -> Icons.Outlined.Fireplace
                                            CockpitThemeMode.WEATHER_LIVE -> Icons.Outlined.Cloud
                                            CockpitThemeMode.RAIN_NIGHT -> Icons.Outlined.WaterDrop
                                            CockpitThemeMode.AURORA -> Icons.Outlined.Air
                                            CockpitThemeMode.STARLIGHT -> Icons.Outlined.NightsStay
                                            CockpitThemeMode.CARBON -> Icons.Outlined.Speed
                                        },
                                        contentDescription = null,
                                        tint = modeAccent,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Seçili",
                                        tint = modeAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.align(Alignment.BottomStart).padding(9.dp),
                            ) {
                                Text(
                                    text = mode.titleTr,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                )
                                Text(
                                    text = if (mode == CockpitThemeMode.WEATHER_LIVE && weather.temperatureC != null) {
                                        "${weather.temperatureC.roundToInt()}°C • ${weather.conditionLabel}"
                                    } else {
                                        mode.subtitleTr
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutMiniWireframe(style: CockpitLayoutStyle, accent: Color) {
    if (style.isMiniStyle) {
        val secondary = Color(style.secondaryHex)
        val dockBg = Color(style.dockBgHex)
        val mapBg = if (style.useLightMap) {
            listOf(Color(0xFFCDE1EF), Color(0xFFB3D2C6))
        } else if (style.defaultMapLayer == "SATELLITE") {
            listOf(Color(0xFF1F3D2F), Color(0xFF3E4A2D), Color(0xFF15293A))
        } else {
            listOf(Color(0xFF121A2A), Color(0xFF1B273A))
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = 22.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.linearGradient(mapBg))
                .padding(4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Mini top speed + arcs bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(24.dp).height(4.dp).clip(CircleShape).background(secondary))
                Box(
                    Modifier
                        .width(20.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (style.useLightMap) Color(0xFF0A1624).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.85f)),
                )
                Box(Modifier.width(24.dp).height(4.dp).clip(CircleShape).background(accent))
            }
            // Mini app bubble bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(accent))
                Box(Modifier.size(4.dp).clip(CircleShape).background(Color(0xFF0EA5E9)))
                Box(Modifier.size(4.dp).clip(CircleShape).background(Color(0xFFEC4899)))
                Box(Modifier.size(4.dp).clip(CircleShape).background(Color(0xFF22C55E)))
            }
            // Mini frosted bottom dock
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(7.dp)
                    .align(Alignment.CenterHorizontally)
                    .clip(CircleShape)
                    .background(dockBg),
            )
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(end = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (style) {
            CockpitLayoutStyle.PANORAMIC_FIRE -> {
                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF1D3557).copy(alpha = 0.65f)))
                Box(Modifier.weight(0.9f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(accent.copy(alpha = 0.25f)))
                }
                Box(Modifier.weight(0.9f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.14f)))
            }
            CockpitLayoutStyle.EV_PRO -> {
                Box(Modifier.weight(0.8f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF1E2952)))
                Box(Modifier.weight(1.2f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(accent.copy(alpha = 0.35f)))
                Column(Modifier.weight(0.9f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.weight(1.2f).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.18f)))
                    Box(Modifier.weight(0.8f).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(accent.copy(alpha = 0.24f)))
                }
            }
            CockpitLayoutStyle.LIME_SPORT -> {
                Box(Modifier.width(10.dp).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(accent.copy(alpha = 0.55f)))
                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF232824)))
                Column(Modifier.weight(0.9f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color(0xFF2A3128)))
                    Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(accent.copy(alpha = 0.3f)))
                }
                Box(Modifier.weight(0.85f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(accent.copy(alpha = 0.35f)))
                }
            }
            CockpitLayoutStyle.ANDROID_AUTO_SPLIT -> {
                Box(Modifier.weight(1.4f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF1E3A5F)))
                Box(Modifier.weight(0.75f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF263240)))
                Box(Modifier.weight(0.85f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(Color(0xFF42312B)))
            }
            else -> Unit
        }
    }
}
