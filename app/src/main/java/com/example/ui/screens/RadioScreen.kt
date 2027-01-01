package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ActiveMediaKind
import com.example.data.MediaChannel
import com.example.data.TurkishChannelsCatalog
import com.example.ui.MainUiState
import com.example.ui.components.ChannelRowCard
import com.example.ui.components.EqualizerBars
import com.example.ui.theme.PopularAmber
import com.example.ui.theme.TelemetryCyan
import java.util.Locale

@Composable
fun RadioScreen(
    state: MainUiState,
    isLandscape: Boolean,
    onSelectChannel: (MediaChannel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onSearchChanged: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trLocale = remember { Locale.forLanguageTag("tr-TR") }
    val filtered = remember(state.radios, state.selectedRadioCategory, state.radioSearchQuery, state.favoriteIds) {
        val query = state.radioSearchQuery.trim().lowercase(trLocale)
        state.radios.filter { ch ->
            val catMatch = when (state.selectedRadioCategory) {
                "Tümü" -> true
                "Favoriler" -> ch.id in state.favoriteIds
                else -> ch.category.equals(state.selectedRadioCategory, ignoreCase = true)
            }
            val queryMatch = query.isBlank() ||
                ch.name.lowercase(trLocale).contains(query) ||
                ch.subtitle.lowercase(trLocale).contains(query) ||
                ch.category.lowercase(trLocale).contains(query)
            catMatch && queryMatch
        }
    }

    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_radio_studio) else null

    val nowPlayingHero: @Composable (Modifier) -> Unit = { heroModifier ->
        Surface(
            modifier = heroModifier.clip(RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = R.drawable.img_radio_studio,
                    contentDescription = "Canlı radyo stüdyosu",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.35f),
                                1f to Color.Black.copy(alpha = 0.9f),
                            )
                        ),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(TelemetryCyan.copy(alpha = 0.2f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TrendingUp,
                                contentDescription = null,
                                tint = TelemetryCyan,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Türkiye Canlı Radyo · ${state.radios.size} istasyon · HD",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                        EqualizerBars(
                            isActive = state.playback.kind == ActiveMediaKind.RADIO && state.playback.isPlaying,
                            color = TelemetryCyan,
                            barHeight = 20.dp,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (state.playback.kind == ActiveMediaKind.RADIO) {
                                state.playback.title
                            } else {
                                state.radios.firstOrNull()?.name ?: "Radyo Seçin"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (state.playback.kind == ActiveMediaKind.RADIO) {
                                state.playback.errorMessage ?: state.playback.subtitle
                            } else {
                                state.lastSyncStatus ?: "Android Auto ile otomatik senkronize"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                            ) {
                                IconButton(
                                    onClick = onPrevious,
                                    modifier = Modifier.testTag("radio_prev_btn"),
                                ) {
                                    Icon(Icons.Filled.SkipPrevious, "Önceki radyo", tint = Color.White)
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = TelemetryCyan,
                                onClick = onTogglePlayPause,
                                modifier = Modifier.size(50.dp).testTag("radio_play_pause_btn"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (state.playback.kind == ActiveMediaKind.RADIO && state.playback.isBuffering) {
                                        CircularProgressIndicator(
                                            color = Color.Black,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    } else {
                                        val playing = state.playback.kind == ActiveMediaKind.RADIO && state.playback.isPlaying
                                        Icon(
                                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (playing) "Duraklat" else "Oynat",
                                            tint = Color(0xFF04131A),
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                            ) {
                                IconButton(
                                    onClick = onNext,
                                    modifier = Modifier.testTag("radio_next_btn"),
                                ) {
                                    Icon(Icons.Filled.SkipNext, "Sonraki radyo", tint = Color.White)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                            ) {
                                IconButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.testTag("radio_refresh_btn"),
                                ) {
                                    if (state.isRefreshingRadios) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        Icon(Icons.Outlined.Refresh, stringResource(R.string.refresh_channels), tint = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val channelListContent: @Composable (Modifier) -> Unit = { listModifier ->
        Column(modifier = listModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.radioSearchQuery,
                onValueChange = onSearchChanged,
                placeholder = { Text(stringResource(R.string.search_channel_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.radioSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChanged("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Temizle")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("radio_search_input"),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TurkishChannelsCatalog.radioCategories) { cat ->
                    FilterChip(
                        selected = state.selectedRadioCategory == cat,
                        onClick = { onCategorySelected(cat) },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TelemetryCyan.copy(alpha = 0.2f),
                            selectedLabelColor = TelemetryCyan,
                        ),
                        modifier = Modifier.testTag("radio_cat_$cat"),
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.no_channels_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    itemsIndexed(filtered, key = { _, ch -> ch.id }) { idx, channel ->
                        val isActive = state.playback.kind == ActiveMediaKind.RADIO && state.playback.channelId == channel.id
                        ChannelRowCard(
                            channel = channel,
                            rank = idx + 1,
                            isActive = isActive,
                            isPlaying = isActive && state.playback.isPlaying,
                            isFavorite = channel.id in state.favoriteIds,
                            onSelect = { onSelectChannel(channel) },
                            onToggleFavorite = { onToggleFavorite(channel.id) },
                        )
                    }
                }
            }
        }
    }

    if (isLandscape) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            nowPlayingHero(Modifier.weight(0.85f).fillMaxSize())
            channelListContent(Modifier.weight(1.3f).fillMaxSize())
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            nowPlayingHero(Modifier.fillMaxWidth().height(175.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Popüler Radyolar (${filtered.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.popular_sorted),
                    style = MaterialTheme.typography.labelSmall,
                    color = PopularAmber,
                )
            }
            channelListContent(Modifier.fillMaxWidth().weight(1f))
        }
    }
}
