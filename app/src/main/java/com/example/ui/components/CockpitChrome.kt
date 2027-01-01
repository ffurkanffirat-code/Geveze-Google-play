package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaTab
import com.example.data.OrientationMode
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.YouTubeRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NavDestination(
    val tab: MediaTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val accent: Color,
)

val cockpitDestinations = listOf(
    NavDestination(MediaTab.DASHBOARD, R.string.tab_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, TelemetryCyan),
    NavDestination(MediaTab.OBD, R.string.tab_obd, Icons.Filled.Speed, Icons.Outlined.Speed, ActiveEmerald),
    NavDestination(MediaTab.RADIO, R.string.tab_radio, Icons.Filled.Radio, Icons.Outlined.Radio, TelemetryCyan),
    NavDestination(MediaTab.TV, R.string.tab_tv, Icons.Filled.LiveTv, Icons.Outlined.LiveTv, LiveCrimson),
    NavDestination(MediaTab.YOUTUBE, R.string.tab_youtube, Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle, YouTubeRed),
    NavDestination(MediaTab.YOUTUBE_MUSIC, R.string.tab_yt_music, Icons.Filled.MusicNote, Icons.Outlined.MusicNote, YouTubeRed),
    NavDestination(MediaTab.AI_ASSISTANT, R.string.tab_ai, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, Color(0xFFFFC178)),
)

@Composable
fun CockpitTopBar(
    isDarkMode: Boolean,
    orientationMode: OrientationMode,
    hasGpsFix: Boolean,
    showMiniClock: Boolean,
    isWakeListening: Boolean = false,
    onToggleDarkMode: () -> Unit,
    onCycleOrientation: () -> Unit,
    onShowAutoInfo: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onTriggerVoice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val nowMillis = rememberCurrentTimeMillis()
    val clockText = remember(nowMillis / 1000L) {
        SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR")).format(Date(nowMillis))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Brand mark + Android Auto badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (hasGpsFix) ActiveEmerald else TelemetryCyan),
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onShowAutoInfo)
                    .testTag("android_auto_info_chip"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DirectionsCar,
                        contentDescription = "Android Auto bilgi",
                        tint = TelemetryCyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Auto · HD",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Right controls: mini clock, orientation switcher, night/day toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showMiniClock) {
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onCycleOrientation)
                    .testTag("orientation_toggle_btn"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = when (orientationMode) {
                            OrientationMode.AUTO -> Icons.Outlined.ScreenRotation
                            OrientationMode.LANDSCAPE -> Icons.Outlined.StayCurrentLandscape
                            OrientationMode.PORTRAIT -> Icons.Outlined.StayCurrentPortrait
                        },
                        contentDescription = "Ekran yönü",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = stringResource(orientationMode.labelResId),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            IconButton(
                onClick = onTriggerVoice,
                modifier = Modifier.testTag("geveze_topbar_mic_btn"),
            ) {
                Icon(
                    imageVector = if (isWakeListening) Icons.Filled.Mic else Icons.Outlined.Mic,
                    contentDescription = "Hey Geveze sesli komut",
                    tint = if (isWakeListening) ActiveEmerald else MaterialTheme.colorScheme.primary,
                )
            }

            IconButton(
                onClick = onOpenThemePicker,
                modifier = Modifier.testTag("open_theme_picker_topbar"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Palette,
                    contentDescription = "Canlı arkaplan ve temalar",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            IconButton(
                onClick = onToggleDarkMode,
                modifier = Modifier.testTag("theme_toggle_btn"),
            ) {
                Icon(
                    imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = if (isDarkMode) "Gündüz modu" else "Gece modu",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun CockpitNavigationRail(
    activeTab: MediaTab,
    onSelectTab: (MediaTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationRail(
        modifier = modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surface,
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            cockpitDestinations.forEach { dest ->
                val selected = activeTab == dest.tab
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelectTab(dest.tab) },
                    icon = {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = stringResource(dest.labelRes),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(dest.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = dest.accent,
                        selectedTextColor = dest.accent,
                        indicatorColor = dest.accent.copy(alpha = 0.16f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}"),
                )
            }
        }
    }
}

@Composable
fun CockpitBottomBar(
    activeTab: MediaTab,
    onSelectTab: (MediaTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier.windowInsetsPadding(WindowInsets.navigationBars),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
    ) {
        cockpitDestinations.forEach { dest ->
            val selected = activeTab == dest.tab
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(dest.tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = stringResource(dest.labelRes),
                    )
                },
                label = {
                    Text(
                        text = stringResource(dest.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = dest.accent,
                    selectedTextColor = dest.accent,
                    indicatorColor = dest.accent.copy(alpha = 0.16f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}"),
            )
        }
    }
}
