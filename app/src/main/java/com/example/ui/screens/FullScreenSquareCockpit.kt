package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.GpsOff
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RoundaboutLeft
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Straight
import androidx.compose.material.icons.outlined.TurnLeft
import androidx.compose.material.icons.outlined.TurnRight
import androidx.compose.material.icons.outlined.TurnSlightLeft
import androidx.compose.material.icons.outlined.TurnSlightRight
import androidx.compose.material.icons.outlined.UTurnLeft
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ActiveMediaKind
import com.example.data.ManeuverType
import com.example.data.MediaTab
import com.example.ui.MainUiState
import com.example.ui.components.LiveMapHandle
import com.example.ui.components.LiveMapView
import com.example.ui.components.MapLayerStyle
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

/**
 * Full-screen rectangular/square automotive cockpit inspired 1-to-1 by the MINI Electric
 * full-screen satellite display, adapted cleanly to rectangular & square screens (no circle crop).
 * Supports 5 cohesive MINI-style visual themes (Uydu Turkuaz default, Gece Obsidian,
 * Sport Kırmızı, Elektrik Lime, Gün Işığı) over real interactive OSM/Esri maps.
 */
@Composable
fun FullScreenSquareCockpit(
    state: MainUiState,
    isLandscape: Boolean,
    voiceState: com.example.voice.VoiceAssistantState = com.example.voice.VoiceAssistantState(),
    onRequestLocationPermission: () -> Unit,
    onResetMaxSpeed: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenTab: (MediaTab) -> Unit,
    onOpenThemePicker: () -> Unit,
    onToggle3d: () -> Unit,
    onOpenNavSearch: () -> Unit,
    onStopNavigation: () -> Unit,
    onToggleVoiceGuidance: () -> Unit,
    onShowAutoInfo: () -> Unit,
    onTriggerVoiceCommand: () -> Unit = {},
    onToggleWakeListening: () -> Unit = {},
    obdGearLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val style = state.cockpitLayoutStyle
    val accent = Color(style.accentHex)
    val secondary = Color(style.secondaryHex)
    val dockBg = Color(style.dockBgHex)
    val isLight = style.useLightMap
    val hudTextPrimary = if (isLight) Color(0xFF0A1624) else Color.White
    val hudTextMuted = if (isLight) Color(0xFF334155) else Color.White.copy(alpha = 0.78f)
    val pillBg = if (isLight) Color(0xE8FFFFFF) else Color(0xD90A0E14)
    val pillBorder = if (isLight) Color(0x330A1624) else Color.White.copy(alpha = 0.16f)

    val initialLayer = remember(style) {
        runCatching { MapLayerStyle.valueOf(style.defaultMapLayer) }.getOrDefault(MapLayerStyle.SATELLITE)
    }

    var mapHandle by remember { mutableStateOf<LiveMapHandle?>(null) }
    var currentLayer by remember(initialLayer) { mutableStateOf(initialLayer) }
    var isFollowingGps by remember { mutableStateOf(true) }

    val nowMillis = rememberCurrentTimeMillis()
    val trLocale = remember { Locale.forLanguageTag("tr-TR") }
    val clockText = remember(nowMillis / 1000L) {
        SimpleDateFormat("HH:mm", trLocale).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis / 60_000L) {
        SimpleDateFormat("d MMM EEE", trLocale).format(Date(nowMillis))
    }
    val headingLabel = headingShortTr(state.gpsTelemetry.headingDeg)
    val placeLabel = state.gpsTelemetry.locationLabel?.takeIf { it.isNotBlank() }
        ?: if (state.gpsTelemetry.hasFix && state.gpsTelemetry.latitude != null && state.gpsTelemetry.longitude != null) {
            "%.4f, %.4f".format(Locale.US, state.gpsTelemetry.latitude, state.gpsTelemetry.longitude)
        } else {
            "Konum aranıyor"
        }

    val speedKmh = state.gpsTelemetry.speedKmh
    val isMoving = speedKmh >= 2f
    val driveGear = obdGearLabel ?: if (isMoving) "D" else "P"
    val powerFraction = (speedKmh / 160f).coerceIn(0.06f, 1f)
    val staminaFraction = (1f - state.breakReminder.progressFraction).coerceIn(0.06f, 1f)
    val weatherTemp = state.weather.temperatureC?.roundToInt()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(style.cardBgHex)),
    ) {
        // 1. Edge-to-edge full-screen rectangular interactive satellite/street map
        LiveMapView(
            telemetry = state.gpsTelemetry,
            isDarkMode = !isLight,
            seamlesslyBlended = true,
            navigationState = state.navigation,
            initialLayer = initialLayer,
            hideBuiltInChrome = true,
            onToggle3d = onToggle3d,
            onOpenNavSearch = onOpenNavSearch,
            onStopNavigation = onStopNavigation,
            onToggleVoiceGuidance = onToggleVoiceGuidance,
            onMapHandleReady = { mapHandle = it },
            onLayerChanged = { currentLayer = it },
            onFollowGpsChanged = { isFollowingGps = it },
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Subtle atmospheric top & bottom glass vignettes for sharp HUD legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLandscape) 128.dp else 156.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to (if (isLight) Color(0xD9F0F6FA) else Color(0xE804070B)),
                        0.58f to (if (isLight) Color(0x88F0F6FA) else Color(0x9904070B)),
                        1.0f to Color.Transparent,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to (if (isLight) Color(0x66DCE7F0) else Color(0x8804070B)),
                        1.0f to (if (isLight) Color(0xE0DCE7F0) else Color(0xEA04070B)),
                    ),
                ),
        )

        // 3. Full HUD overlay respecting notch/status & navigation bars cleanly
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = if (isLandscape) 14.dp else 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // ── TOP TELEMETRY CLUSTER (Exact MINI Electric rectangular layout!) ──
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    // Left Flank: Curved POWER bar + speed limit 90 + green headlight/GPS dots
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SideTelemetryArcBar(
                            label = "POWER",
                            fraction = powerFraction,
                            startColor = secondary,
                            endColor = accent,
                            alignLeft = true,
                            textColor = hudTextMuted,
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .height(18.dp),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(start = 6.dp),
                        ) {
                            // Classic red-ringed 90 speed limit sign
                            SpeedLimitSign(limit = 90)
                            Surface(
                                shape = CircleShape,
                                color = if (state.gpsTelemetry.hasFix) ActiveEmerald.copy(alpha = 0.22f) else AmberGlow.copy(alpha = 0.20f),
                                border = BorderStroke(
                                    1.dp,
                                    if (state.gpsTelemetry.hasFix) ActiveEmerald else AmberGlow,
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(onClick = onRequestLocationPermission)
                                    .testTag("mini_gps_badge"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (state.gpsTelemetry.hasFix) Icons.Outlined.GpsFixed else Icons.Outlined.GpsOff,
                                        contentDescription = "GPS durumu",
                                        tint = if (state.gpsTelemetry.hasFix) ActiveEmerald else AmberGlow,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (state.gpsTelemetry.hasFix) "GPS" else "BEKLE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = if (state.gpsTelemetry.hasFix) ActiveEmerald else AmberGlow,
                                    )
                                }
                            }
                        }
                    }

                    // Center: READY / SPORT / ECO badge + HD speed ring
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onResetMaxSpeed)
                            .padding(horizontal = 6.dp)
                            .testTag("mini_speedometer_center"),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = secondary.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, secondary.copy(alpha = 0.72f)),
                        ) {
                            Text(
                                text = style.badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.4.sp,
                                    fontSize = 10.sp,
                                ),
                                color = if (isLight) accent else secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                            )
                        }
                        Box(contentAlignment = Alignment.Center) {
                            Canvas(
                                modifier = Modifier.size(if (isLandscape) 78.dp else 96.dp),
                            ) {
                                val stroke = 3.2.dp.toPx()
                                drawArc(
                                    color = hudTextPrimary.copy(alpha = 0.16f),
                                    startAngle = 140f,
                                    sweepAngle = 260f,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                                drawArc(
                                    color = accent,
                                    startAngle = 140f,
                                    sweepAngle = 260f * (speedKmh / 180f).coerceIn(0f, 1f),
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = speedKmh.roundToInt().toString(),
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = if (isLandscape) 40.sp else 52.sp,
                                        lineHeight = if (isLandscape) 40.sp else 52.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = hudTextPrimary,
                                )
                                Text(
                                    text = "km/h",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = hudTextMuted,
                                )
                            }
                        }
                        Text(
                            text = placeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = hudTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 148.dp),
                        )
                    }

                    // Right Flank: Curved MOLA/BATTERY bar + Gear P/D + Trip/ETA + Car Icon
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val staminaColor = when {
                            state.breakReminder.isBreakDue -> LiveCrimson
                            state.breakReminder.progressFraction > 0.72f -> AmberGlow
                            else -> secondary
                        }
                        SideTelemetryArcBar(
                            label = if (state.breakReminder.isBreakDue) "MOLA!" else "SÜRÜŞ",
                            fraction = staminaFraction,
                            startColor = staminaColor,
                            endColor = accent,
                            alignLeft = false,
                            textColor = hudTextMuted,
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .height(18.dp),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isMoving || obdGearLabel != null) accent.copy(alpha = 0.25f) else pillBg,
                                    border = BorderStroke(1.dp, if (isMoving || obdGearLabel != null) accent else pillBorder),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable { onOpenTab(MediaTab.OBD) }
                                        .testTag("mini_gear_obd_badge"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = driveGear,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = if (driveGear.length > 2) 9.sp else 14.sp,
                                            ),
                                            color = if (isMoving || obdGearLabel != null) accent else hudTextPrimary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                Text(
                                    text = if (state.navigation.isNavigating) {
                                        "${"%.1f".format(state.navigation.remainingDistanceMeters / 1000.0)} km"
                                    } else {
                                        "max ${state.gpsTelemetry.maxSpeedKmh.roundToInt()}"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                    ),
                                    color = hudTextPrimary,
                                )
                            }

                            // Top-down vehicle status badge (matches photo's upper-right red car icon)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (state.breakReminder.isBreakDue) LiveCrimson.copy(alpha = 0.26f) else pillBg,
                                border = BorderStroke(
                                    1.5.dp,
                                    if (state.breakReminder.isBreakDue) LiveCrimson else accent.copy(alpha = 0.55f),
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onShowAutoInfo)
                                    .testTag("mini_car_status_badge"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DirectionsCar,
                                        contentDescription = "Araç ve Android Auto durumu",
                                        tint = if (state.breakReminder.isBreakDue) LiveCrimson else accent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // ── SEARCH PILL ("Arama yapın") OR Active Turn-by-Turn Maneuver Bar ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Settings / Theme round button right beside search pill (matches photo)
                    Surface(
                        shape = CircleShape,
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder),
                    ) {
                        IconButton(
                            onClick = onOpenThemePicker,
                            modifier = Modifier.testTag("mini_settings_theme_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Temalar ve ayarlar",
                                tint = hudTextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    val activeRoute = state.navigation.activeRoute
                    if (activeRoute != null) {
                        val nextStep = state.navigation.nextStep
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 420.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = if (state.navigation.arrived) Color(0xEC0A3322) else Color(0xEC0F2442),
                            border = BorderStroke(
                                1.5.dp,
                                if (state.navigation.arrived) ActiveEmerald else NavBlue,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (state.navigation.arrived) Icons.Outlined.Flag else maneuverIconFor(nextStep?.maneuver),
                                    contentDescription = "Dönüş yönü",
                                    tint = if (state.navigation.arrived) ActiveEmerald else Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (state.navigation.arrived) "Hedefe Ulaştınız!"
                                        else formatTurnDistance(state.navigation.distanceToNextTurnMeters),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = if (state.navigation.arrived) activeRoute.destinationTitle
                                        else nextStep?.instructionTr ?: activeRoute.destinationTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = onStopNavigation,
                                    modifier = Modifier.testTag("mini_stop_nav_btn"),
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Rotayı kapat", tint = LiveCrimson, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 310.dp)
                                .height(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenNavSearch)
                                .testTag("mini_search_pill"),
                            shape = CircleShape,
                            color = pillBg,
                            border = BorderStroke(1.dp, pillBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(19.dp),
                                )
                                Text(
                                    text = "Arama yapın",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = hudTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = onTriggerVoiceCommand,
                                    modifier = Modifier.testTag("geveze_mic_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Mic,
                                        contentDescription = "Sesli komut ver",
                                        tint = accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Hands-free "Hey Geveze" wake toggle pill
                    Surface(
                        shape = CircleShape,
                        color = if (voiceState.wakeModeEnabled) ActiveEmerald.copy(alpha = 0.25f) else pillBg,
                        border = BorderStroke(
                            1.2.dp,
                            if (voiceState.wakeModeEnabled) ActiveEmerald else pillBorder,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleWakeListening)
                            .testTag("hey_geveze_toggle_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Hey Geveze eller serbest",
                                tint = if (voiceState.wakeModeEnabled) ActiveEmerald else hudTextMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (voiceState.wakeModeEnabled) "Geveze Aktif" else "Hey Geveze",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (voiceState.wakeModeEnabled) ActiveEmerald else hudTextPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                CockpitDetailStrip(
                    heading = if (state.gpsTelemetry.hasHeading) headingLabel else "—",
                    accuracy = state.gpsTelemetry.accuracyMeters?.let { "±${it.roundToInt()} m" } ?: "GPS yok",
                    altitude = state.gpsTelemetry.altitudeMeters?.let { "${it.roundToInt()} m" } ?: "rakım —",
                    trip = "%.1f km".format(state.gpsTelemetry.tripDistanceKm),
                    weather = buildString {
                        append(state.weather.conditionLabel)
                        state.weather.windKmh?.let { append(" · ${it.roundToInt()} km/s") }
                        state.weather.humidityPercent?.let { append(" · %$it") }
                    },
                    textColor = hudTextPrimary,
                    mutedColor = hudTextMuted,
                    background = pillBg,
                    border = pillBorder,
                    accent = accent,
                )
            }

            // ── MIDDLE FLOATING RAIL (Horizontal in Landscape for wide map view, Vertical in Portrait) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                val mapToolButtons: @Composable () -> Unit = {
                    FloatingMapCircleButton(
                        icon = if (state.navigation.voiceGuidanceEnabled) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                        contentDescription = "Sesli yönlendirme",
                        tint = if (state.navigation.voiceGuidanceEnabled) hudTextPrimary else LiveCrimson,
                        bgColor = pillBg,
                        borderColor = pillBorder,
                        onClick = onToggleVoiceGuidance,
                        testTag = "mini_voice_btn",
                    )
                    FloatingMapCircleButton(
                        icon = Icons.Outlined.Explore,
                        contentDescription = if (state.navigation.is3dEnabled) "3D yön takipli harita" else "2D kuzey yukarı harita",
                        tint = if (state.navigation.is3dEnabled) LiveCrimson else hudTextPrimary,
                        bgColor = pillBg,
                        borderColor = if (state.navigation.is3dEnabled) LiveCrimson.copy(alpha = 0.7f) else pillBorder,
                        onClick = onToggle3d,
                        testTag = "mini_compass_3d_btn",
                    )
                    FloatingMapCircleButton(
                        icon = Icons.Outlined.WarningAmber,
                        contentDescription = "Mola hatırlatma durumu",
                        tint = if (state.breakReminder.isBreakDue) LiveCrimson else AmberGlow,
                        bgColor = if (state.breakReminder.isBreakDue) LiveCrimson.copy(alpha = 0.25f) else pillBg,
                        borderColor = if (state.breakReminder.isBreakDue) LiveCrimson else pillBorder,
                        onClick = { onOpenTab(MediaTab.AI_ASSISTANT) },
                        testTag = "mini_break_alert_btn",
                    )
                    FloatingMapCircleButton(
                        icon = Icons.Outlined.LocalGasStation,
                        contentDescription = "Yakın yakıt ve dinlenme tesisleri",
                        tint = accent,
                        bgColor = pillBg,
                        borderColor = pillBorder,
                        onClick = onOpenNavSearch,
                        testTag = "mini_poi_btn",
                    )
                }

                if (isLandscape) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        mapToolButtons()
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        mapToolButtons()
                    }
                }

                // Clear open space showing full-screen satellite terrain & live GPS route!
                Spacer(modifier = Modifier.weight(1f))
            }

            // ── BOTTOM CONTROLS + VIBRANT MEDIA DOCK + TEAL VEHICLE DOCK + STATUS LINE ──
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 8.dp),
            ) {
                // Row: [+/− zoom pill]   [▲ Ortala]   [Layer switcher]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // Vertical + / - zoom pill (exact photo style)
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(
                                onClick = { mapHandle?.zoomIn() },
                                modifier = Modifier.testTag("mini_zoom_in"),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Yakınlaştır", tint = hudTextPrimary, modifier = Modifier.size(20.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(1.dp)
                                    .background(pillBorder),
                            )
                            IconButton(
                                onClick = { mapHandle?.zoomOut() },
                                modifier = Modifier.testTag("mini_zoom_out"),
                            ) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Uzaklaştır", tint = hudTextPrimary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    // Center floating "▲ Ortala" pill
                    Surface(
                        shape = CircleShape,
                        color = pillBg,
                        border = BorderStroke(
                            1.dp,
                            if (isFollowingGps && state.gpsTelemetry.hasFix) accent else pillBorder,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .clickable { mapHandle?.recenter() }
                            .testTag("mini_recenter_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Navigation,
                                contentDescription = null,
                                tint = if (isFollowingGps && state.gpsTelemetry.hasFix) accent else NavBlue,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Ortala",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = hudTextPrimary,
                            )
                        }
                    }

                    // Right layer switcher round button + subtle layer label
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = pillBg,
                            border = BorderStroke(1.dp, pillBorder),
                        ) {
                            IconButton(
                                onClick = { mapHandle?.cycleLayer() },
                                modifier = Modifier.testTag("mini_layer_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = "Harita katmanı: ${currentLayer.labelTr}",
                                    tint = hudTextPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = pillBg,
                        ) {
                            Text(
                                text = currentLayer.labelTr,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = hudTextMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                if (state.playback.kind != ActiveMediaKind.NONE && state.playback.title.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = pillBg,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("mini_now_playing"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (state.playback.isPlaying) ActiveEmerald else hudTextMuted),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.playback.title,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = hudTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = state.playback.subtitle.ifBlank {
                                        if (state.playback.isPlaying) "Çalıyor" else "Duraklatıldı"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hudTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = if (state.playback.isPlaying) "CANLI" else "OYNAT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                                color = if (state.playback.isPlaying) ActiveEmerald else hudTextMuted,
                            )
                        }
                    }
                }

                // Floating Black Media/App Bubble Dock (exact match to the photo's black app bar!)
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = if (isLight) Color(0xEBFFFFFF) else Color(0xE80A0D12),
                    border = BorderStroke(1.dp, if (isLight) Color(0x220A1624) else Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onOpenThemePicker,
                            modifier = Modifier.testTag("mini_dock_apps_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Apps,
                                contentDescription = "Uygulamalar ve temalar",
                                tint = hudTextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppBubbleIcon(
                                icon = Icons.Filled.Navigation,
                                bgColor = accent,
                                contentDescription = "Harita (aktif)",
                                isActive = true,
                                onClick = { mapHandle?.recenter() },
                                testTag = "dock_map",
                            )
                            AppBubbleIcon(
                                icon = Icons.Filled.Radio,
                                bgColor = Color(0xFF0EA5E9),
                                contentDescription = "Canlı Radyo",
                                isActive = state.playback.kind == ActiveMediaKind.RADIO && state.playback.isPlaying,
                                onClick = { onOpenTab(MediaTab.RADIO) },
                                testTag = "dock_radio",
                            )
                            AppBubbleIcon(
                                icon = Icons.Filled.LiveTv,
                                bgColor = Color(0xFFEC4899),
                                contentDescription = "Canlı TV",
                                isActive = state.playback.kind == ActiveMediaKind.TV && state.playback.isPlaying,
                                onClick = { onOpenTab(MediaTab.TV) },
                                testTag = "dock_tv",
                            )
                            AppBubbleIcon(
                                icon = Icons.Filled.PlayArrow,
                                bgColor = YouTubeRed,
                                contentDescription = "YouTube",
                                isActive = false,
                                onClick = { onOpenTab(MediaTab.YOUTUBE) },
                                testTag = "dock_youtube",
                            )
                            AppBubbleIcon(
                                icon = Icons.Filled.MusicNote,
                                bgColor = Color(0xFF22C55E),
                                contentDescription = "YouTube Music",
                                isActive = false,
                                onClick = { onOpenTab(MediaTab.YOUTUBE_MUSIC) },
                                testTag = "dock_yt_music",
                            )
                            AppBubbleIcon(
                                icon = Icons.Filled.DirectionsCar,
                                bgColor = ActiveEmerald,
                                contentDescription = "Araç Vites & OBD-II",
                                isActive = obdGearLabel != null,
                                onClick = { onOpenTab(MediaTab.OBD) },
                                testTag = "dock_obd",
                            )
                            AppBubbleIcon(
                                icon = Icons.Filled.AutoAwesome,
                                bgColor = Color(0xFF6366F1),
                                contentDescription = "AI Asistan",
                                isActive = false,
                                onClick = { onOpenTab(MediaTab.AI_ASSISTANT) },
                                testTag = "dock_ai",
                            )
                        }

                        // Compact live Play/Pause shortcut right on the dock
                        IconButton(
                            onClick = {
                                if (state.playback.kind == ActiveMediaKind.NONE) {
                                    onOpenTab(MediaTab.RADIO)
                                } else {
                                    onTogglePlayPause()
                                }
                            },
                            modifier = Modifier.testTag("mini_dock_playpause"),
                        ) {
                            Icon(
                                imageVector = if (state.playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (state.playback.isPlaying) "Duraklat" else "Oynat",
                                tint = if (state.playback.isPlaying) secondary else hudTextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Signature Frosted Teal Vehicle Bottom Dock Bar (21°  [Theme | Nav | Home | Radio | AI]  22°)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left temperature/weather circular pill (21°)
                    TempGaugePill(
                        tempText = weatherTemp?.let { "${it}°" } ?: "21°",
                        arcColor = if (isLight) accent else LiveCrimson,
                        bgColor = dockBg,
                        textColor = if (isLight) Color(0xFF0A1624) else Color.White,
                        onClick = onOpenThemePicker,
                        testTag = "mini_temp_left",
                    )

                    // Center wide frosted teal navigation pill
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = dockBg,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = if (isLight) 0.55f else 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .height(50.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val tint = if (isLight) Color(0xFF0A1624) else Color.White
                            IconButton(onClick = onOpenThemePicker, modifier = Modifier.testTag("mini_bar_theme")) {
                                Icon(Icons.Outlined.Palette, contentDescription = "Temalar", tint = tint.copy(alpha = 0.9f), modifier = Modifier.size(22.dp))
                            }
                            IconButton(onClick = onOpenNavSearch, modifier = Modifier.testTag("mini_bar_nav")) {
                                Icon(Icons.Outlined.Navigation, contentDescription = "Navigasyon ara", tint = tint.copy(alpha = 0.9f), modifier = Modifier.size(22.dp))
                            }
                            // Active Home indicator with soft halo
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (isLight) 0.55f else 0.22f))
                                    .clickable { onOpenTab(MediaTab.DASHBOARD) }
                                    .testTag("mini_bar_home"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Home, contentDescription = "Ana sayfa", tint = tint, modifier = Modifier.size(22.dp))
                            }
                            IconButton(onClick = { onOpenTab(MediaTab.RADIO) }, modifier = Modifier.testTag("mini_bar_radio")) {
                                Icon(Icons.Filled.Radio, contentDescription = "Canlı Radyo", tint = tint.copy(alpha = 0.9f), modifier = Modifier.size(22.dp))
                            }
                            IconButton(onClick = { onOpenTab(MediaTab.AI_ASSISTANT) }, modifier = Modifier.testTag("mini_bar_ai")) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = "Yapay Zeka Asistan", tint = tint.copy(alpha = 0.9f), modifier = Modifier.size(22.dp))
                            }
                        }
                    }

                    // Right temperature/weather circular pill (22°)
                    TempGaugePill(
                        tempText = weatherTemp?.let { "${it}°" } ?: "22°",
                        arcColor = if (isLight) secondary else LiveCrimson,
                        bgColor = dockBg,
                        textColor = if (isLight) Color(0xFF0A1624) else Color.White,
                        onClick = onOpenThemePicker,
                        testTag = "mini_temp_right",
                    )
                }

                // Bottom micro status line matching photo ("19:35 ... 6°C")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = clockText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = hudTextPrimary,
                        )
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.labelSmall,
                            color = hudTextMuted,
                        )
                        Text(
                            text = "HD",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = accent,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Wifi,
                            contentDescription = null,
                            tint = hudTextMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Icon(
                            imageVector = Icons.Outlined.LocalCafe,
                            contentDescription = "Mola kalan süre",
                            tint = if (state.breakReminder.isBreakDue) LiveCrimson else hudTextMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = weatherTemp?.let { "$it°C" } ?: "--°C",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = hudTextPrimary,
                        )
                        state.weather.windKmh?.let { wind ->
                            Text(
                                text = "${wind.roundToInt()} km/s",
                                style = MaterialTheme.typography.labelSmall,
                                color = hudTextMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SideTelemetryArcBar(
    label: String,
    fraction: Float,
    startColor: Color,
    endColor: Color,
    alignLeft: Boolean,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignLeft) Alignment.Start else Alignment.End,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            ),
            color = textColor,
        )
        Spacer(Modifier.height(2.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(7.dp)) {
            val h = size.height
            val w = size.width
            // Background track
            drawLine(
                color = Color.White.copy(alpha = 0.16f),
                start = Offset(0f, h / 2f),
                end = Offset(w, h / 2f),
                strokeWidth = h,
                cap = StrokeCap.Round,
            )
            // Dynamic filled segment
            val fillW = (w * fraction.coerceIn(0.05f, 1f))
            val startX = if (alignLeft) 0f else w - fillW
            val endX = if (alignLeft) fillW else w
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = if (alignLeft) listOf(startColor, endColor) else listOf(endColor, startColor),
                    startX = startX,
                    endX = endX,
                ),
                start = Offset(startX, h / 2f),
                end = Offset(endX, h / 2f),
                strokeWidth = h,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun CockpitDetailStrip(
    heading: String,
    accuracy: String,
    altitude: String,
    trip: String,
    weather: String,
    textColor: Color,
    mutedColor: Color,
    background: Color,
    border: Color,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = background,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailChip("YÖN", heading, accent, textColor, mutedColor)
            DetailChip("HASSAS", accuracy, accent, textColor, mutedColor)
            DetailChip("RAKIM", altitude, accent, textColor, mutedColor)
            DetailChip("YOL", trip, accent, textColor, mutedColor)
            DetailChip("HAVA", weather, accent, textColor, mutedColor)
        }
    }
}

@Composable
private fun DetailChip(
    label: String,
    value: String,
    accent: Color,
    textColor: Color,
    mutedColor: Color,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            ),
            color = accent,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1,
        )
    }
}

private fun headingShortTr(headingDeg: Float): String {
    val dirs = arrayOf("K", "KD", "D", "GD", "G", "GB", "B", "KB")
    val index = (((headingDeg % 360f) + 360f) % 360f / 45f).roundToInt() % dirs.size
    return "${dirs[index]} ${headingDeg.roundToInt()}°"
}

@Composable
private fun SpeedLimitSign(limit: Int) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        border = BorderStroke(3.dp, Color(0xFFDC2626)),
        modifier = Modifier.size(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = limit.toString(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = Color(0xFF111827),
            )
        }
    }
}

@Composable
private fun FloatingMapCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    bgColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun AppBubbleIcon(
    icon: ImageVector,
    bgColor: Color,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = bgColor,
            border = if (isActive) BorderStroke(2.dp, Color.White) else null,
            modifier = Modifier.size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun TempGaugePill(
    tempText: String,
    arcColor: Color,
    bgColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.5.dp, arcColor.copy(alpha = 0.78f)),
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                drawArc(
                    color = arcColor,
                    startAngle = 140f,
                    sweepAngle = 260f,
                    useCenter = false,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            Text(
                text = tempText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                ),
                color = textColor,
            )
        }
    }
}

private fun maneuverIconFor(type: ManeuverType?): ImageVector = when (type) {
    ManeuverType.TURN_LEFT -> Icons.Outlined.TurnLeft
    ManeuverType.TURN_RIGHT -> Icons.Outlined.TurnRight
    ManeuverType.SLIGHT_LEFT -> Icons.Outlined.TurnSlightLeft
    ManeuverType.SLIGHT_RIGHT -> Icons.Outlined.TurnSlightRight
    ManeuverType.ROUNDABOUT -> Icons.Outlined.RoundaboutLeft
    ManeuverType.UTURN -> Icons.Outlined.UTurnLeft
    ManeuverType.ARRIVE -> Icons.Outlined.Flag
    else -> Icons.Outlined.Straight
}

private fun formatTurnDistance(meters: Double): String {
    return if (meters >= 1000.0) {
        "${"%.1f".format(meters / 1000.0)} km"
    } else {
        val rounded = ((meters / 10.0).roundToInt() * 10).coerceAtLeast(10)
        "$rounded m"
    }
}
