package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ActiveMediaKind
import com.example.data.ActivePlayback
import com.example.data.MediaTab
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.SmokedGlass
import com.example.ui.theme.SmokedGlassBorder
import com.example.ui.theme.YouTubeRed
import kotlin.math.abs

@Composable
fun EqualizerBars(
    isActive: Boolean,
    color: Color = AmberGlow,
    barHeight: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "eq_bars")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(370, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3",
    )
    val bar4 by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(480, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq4",
    )
    val fractions = if (isActive) listOf(bar1, bar2, bar3, bar4) else listOf(0.25f, 0.45f, 0.3f, 0.2f)

    Row(
        modifier = modifier.height(barHeight),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        fractions.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barHeight * frac)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}

@Composable
private fun SpectrumWaveform(
    isPlaying: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "spectrum_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "wave_phase",
    )

    // Symmetric envelope reminiscent of the warm amber center-weighted waveform in the reference
    val baseProfile = listOf(
        0.18f, 0.26f, 0.42f, 0.34f, 0.52f, 0.44f, 0.28f, 0.48f,
        0.62f, 0.42f, 0.72f, 0.94f, 0.80f, 0.98f, 0.64f, 0.56f,
        0.46f, 0.66f, 0.40f, 0.54f, 0.36f, 0.58f, 0.44f, 0.32f,
        0.48f, 0.38f, 0.24f, 0.30f, 0.18f,
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        baseProfile.forEachIndexed { idx, base ->
            val animFactor = if (isPlaying) {
                val wave = 0.68f + 0.32f * abs(kotlin.math.sin(phase + idx * 0.47f))
                (base * wave).coerceIn(0.14f, 1f)
            } else {
                (base * 0.48f).coerceIn(0.12f, 0.65f)
            }
            val barColor = when {
                idx in 10..15 -> accent
                idx < 10 -> accent.copy(alpha = 0.75f)
                else -> Color.White.copy(alpha = 0.36f)
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(animFactor)
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor),
            )
        }
    }
}

/**
 * Smoked-glass luxury multimedia card matching the panoramic dashboard reference.
 */
@Composable
fun MultimediaPanel(
    playback: ActivePlayback,
    isFavorite: Boolean,
    themeAccent: Color = AmberGlow,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenTab: (MediaTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val artDrawable = when (playback.kind) {
        ActiveMediaKind.TV -> R.drawable.img_tv_broadcast
        ActiveMediaKind.RADIO -> R.drawable.img_radio_studio
        else -> R.drawable.img_media_vinyl
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(artDrawable) else null
    val sourceAccent = when (playback.kind) {
        ActiveMediaKind.TV -> LiveCrimson
        ActiveMediaKind.YOUTUBE, ActiveMediaKind.YOUTUBE_MUSIC -> YouTubeRed
        else -> themeAccent
    }

    val targetTab = when (playback.kind) {
        ActiveMediaKind.TV -> MediaTab.TV
        ActiveMediaKind.YOUTUBE -> MediaTab.YOUTUBE
        ActiveMediaKind.YOUTUBE_MUSIC -> MediaTab.YOUTUBE_MUSIC
        else -> MediaTab.RADIO
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = SmokedGlass,
        border = BorderStroke(1.dp, SmokedGlassBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.05f),
                        0.5f to Color.Transparent,
                        1f to themeAccent.copy(alpha = 0.08f),
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Row: Square Artwork + Title/Subtitle + Favorite/More
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenTab(targetTab) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.4f)),
                ) {
                    AsyncImage(
                        model = artDrawable,
                        contentDescription = "Medya kapağı",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (playback.kind == ActiveMediaKind.TV || playback.kind == ActiveMediaKind.RADIO) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(4.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(LiveCrimson),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = playback.title.ifBlank { "YolMedya Hazır" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = playback.errorMessage
                            ?: playback.subtitle.ifBlank { stringResource(R.string.nothing_playing) },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (playback.errorMessage != null) LiveCrimson else Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when (playback.kind) {
                            ActiveMediaKind.TV -> "CANLI TV YAYINI"
                            ActiveMediaKind.RADIO -> "CANLI RADYO"
                            ActiveMediaKind.YOUTUBE -> "YOUTUBE VİDEO"
                            ActiveMediaKind.YOUTUBE_MUSIC -> "YOUTUBE MUSIC"
                            ActiveMediaKind.NONE -> "TÜRKİYE CANLI"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = sourceAccent,
                    )
                }

                if (playback.channelId != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("dashboard_favorite_btn"),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favori",
                            tint = if (isFavorite) LiveCrimson else Color.White.copy(alpha = 0.75f),
                        )
                    }
                } else {
                    IconButton(
                        onClick = { onOpenTab(MediaTab.RADIO) },
                        modifier = Modifier.testTag("dashboard_more_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreHoriz,
                            contentDescription = "Kanallar",
                            tint = Color.White.copy(alpha = 0.75f),
                        )
                    }
                }
            }

            // Middle: Symmetric warm-amber audio waveform + thin glowing live bar
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpectrumWaveform(
                    isPlaying = playback.isPlaying && !playback.isBuffering,
                    accent = if (playback.kind == ActiveMediaKind.TV) LiveCrimson else themeAccent,
                )

                // Sleek horizontal timeline indicator matching reference style
                val lineFrac = if (playback.isPlaying) 0.52f else 0.18f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(lineFrac)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(themeAccent, Color.White)
                                    )
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                        Spacer(modifier = Modifier.weight(1f - lineFrac))
                    }
                }
            }

            // Transport controls row (clean minimal automotive icons)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { onOpenTab(MediaTab.RADIO) },
                    modifier = Modifier.testTag("media_open_radio_icon"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Radio,
                        contentDescription = "Radyo",
                        tint = if (playback.kind == ActiveMediaKind.RADIO) themeAccent else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.testTag("media_prev_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = "Önceki",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("media_play_pause_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (playback.isBuffering) {
                            CircularProgressIndicator(
                                color = themeAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playback.isPlaying) "Duraklat" else "Oynat",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier.testTag("media_next_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Sonraki",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }

                IconButton(
                    onClick = { onOpenTab(MediaTab.TV) },
                    modifier = Modifier.testTag("media_volume_tv_icon"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VolumeUp,
                        contentDescription = "Ses ve kanallar",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Sleek quick 4-source strip tucked cleanly at bottom of card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                QuickSourcePill(
                    label = "Radyo",
                    icon = Icons.Filled.Radio,
                    active = playback.kind == ActiveMediaKind.RADIO,
                    accent = themeAccent,
                    onClick = { onOpenTab(MediaTab.RADIO) },
                    modifier = Modifier.weight(1f).testTag("quick_source_radio"),
                )
                QuickSourcePill(
                    label = "TV",
                    icon = Icons.Filled.LiveTv,
                    active = playback.kind == ActiveMediaKind.TV,
                    accent = LiveCrimson,
                    onClick = { onOpenTab(MediaTab.TV) },
                    modifier = Modifier.weight(1f).testTag("quick_source_tv"),
                )
                QuickSourcePill(
                    label = "YT",
                    icon = Icons.Filled.PlayCircle,
                    active = playback.kind == ActiveMediaKind.YOUTUBE,
                    accent = YouTubeRed,
                    onClick = { onOpenTab(MediaTab.YOUTUBE) },
                    modifier = Modifier.weight(1f).testTag("quick_source_youtube"),
                )
                QuickSourcePill(
                    label = "Müzik",
                    icon = Icons.Filled.MusicNote,
                    active = playback.kind == ActiveMediaKind.YOUTUBE_MUSIC,
                    accent = YouTubeRed,
                    onClick = { onOpenTab(MediaTab.YOUTUBE_MUSIC) },
                    modifier = Modifier.weight(1f).testTag("quick_source_ytmusic"),
                )
            }
        }
    }
}

@Composable
private fun QuickSourcePill(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) accent.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.1f),
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) Color.White else Color.White.copy(alpha = 0.78f),
                maxLines = 1,
            )
        }
    }
}
