package com.example.ui.screens

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.ActiveMediaKind
import com.example.data.MediaChannel
import com.example.data.TurkishChannelsCatalog
import com.example.ui.MainUiState
import com.example.ui.components.ChannelRowCard
import com.example.ui.components.EmbeddedWebPlayer
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.PopularAmber
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun TvScreen(
    state: MainUiState,
    tvPlayer: ExoPlayer?,
    isLandscape: Boolean,
    onSelectChannel: (MediaChannel) -> Unit,
    onSwitchMode: (useWeb: Boolean) -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onSearchChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeChannel = state.activeTvChannel ?: state.tvs.firstOrNull()
    val trLocale = remember { Locale.forLanguageTag("tr-TR") }

    // Auto-switch to official web broadcast if direct HLS fails
    LaunchedEffect(state.tvStreamError) {
        if (state.tvStreamError != null && !state.tvUseWebMode && activeChannel != null) {
            onSwitchMode(true)
        }
    }

    val filtered = remember(state.tvs, state.selectedTvCategory, state.tvSearchQuery, state.favoriteIds) {
        val query = state.tvSearchQuery.trim().lowercase(trLocale)
        state.tvs.filter { ch ->
            val catMatch = when (state.selectedTvCategory) {
                "Tümü" -> true
                "Favoriler" -> ch.id in state.favoriteIds
                else -> ch.category.equals(state.selectedTvCategory, ignoreCase = true)
            }
            val queryMatch = query.isBlank() ||
                ch.name.lowercase(trLocale).contains(query) ||
                ch.subtitle.lowercase(trLocale).contains(query) ||
                ch.category.lowercase(trLocale).contains(query)
            catMatch && queryMatch
        }
    }

    val playerArea: @Composable (Modifier) -> Unit = { playerMod ->
        Column(modifier = playerMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (state.isTvFullscreen || isLandscape) it.weight(1f) else it.aspectRatio(16f / 9f) },
                shape = RoundedCornerShape(20.dp),
                color = Color.Black,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (activeChannel != null && (state.tvUseWebMode || activeChannel.streamUrl.isBlank())) {
                        EmbeddedWebPlayer(
                            url = activeChannel.fallbackWebUrl,
                            title = activeChannel.name,
                            showToolbar = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (tvPlayer != null) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)),
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    layoutParams = FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    useController = true
                                    player = tvPlayer
                                }
                            },
                            update = { view ->
                                if (view.player != tvPlayer) view.player = tvPlayer
                            },
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = LiveCrimson)
                        }
                    }

                    if (state.tvBuffering && !state.tvUseWebMode) {
                        Box(
                            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = LiveCrimson)
                        }
                    }

                    // Overlay LIVE pill & Fullscreen button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.68f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(7.dp).clip(CircleShape).background(LiveCrimson),
                            )
                            Text(
                                text = listOfNotNull(
                                    activeChannel?.name ?: "Canlı TV",
                                    activeChannel?.category,
                                    "HD",
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.68f),
                        ) {
                            IconButton(
                                onClick = onToggleFullscreen,
                                modifier = Modifier.testTag("tv_fullscreen_btn"),
                            ) {
                                Icon(
                                    imageVector = if (state.isTvFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                    contentDescription = if (state.isTvFullscreen) {
                                        stringResource(R.string.fullscreen_exit)
                                    } else {
                                        stringResource(R.string.fullscreen_enter)
                                    },
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
            }

            // Stream vs Official Web toggle strip
            if (activeChannel != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (state.tvStreamError != null) {
                            stringResource(R.string.tv_fallback_hint)
                        } else {
                            "${activeChannel.name} • ${activeChannel.subtitle}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.tvStreamError != null) PopularAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (activeChannel.streamUrl.isNotBlank()) {
                        TextButton(
                            onClick = { onSwitchMode(!state.tvUseWebMode) },
                            modifier = Modifier.height(48.dp).testTag("tv_mode_switch_btn"),
                        ) {
                            Icon(
                                imageVector = if (state.tvUseWebMode) Icons.Outlined.LiveTv else Icons.Outlined.Language,
                                contentDescription = null,
                                tint = LiveCrimson,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.size(4.dp))
                            Text(
                                text = if (state.tvUseWebMode) {
                                    stringResource(R.string.player_mode_stream)
                                } else {
                                    stringResource(R.string.player_mode_web)
                                },
                                color = LiveCrimson,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.isTvFullscreen) {
        playerArea(modifier.fillMaxSize().padding(8.dp))
        return
    }

    val channelListArea: @Composable (Modifier) -> Unit = { listMod ->
        Column(modifier = listMod, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.tvSearchQuery,
                onValueChange = onSearchChanged,
                placeholder = { Text(stringResource(R.string.search_channel_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.tvSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChanged("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Temizle")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("tv_search_input"),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TurkishChannelsCatalog.tvCategories) { cat ->
                    FilterChip(
                        selected = state.selectedTvCategory == cat,
                        onClick = { onCategorySelected(cat) },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LiveCrimson.copy(alpha = 0.2f),
                            selectedLabelColor = LiveCrimson,
                        ),
                        modifier = Modifier.testTag("tv_cat_$cat"),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                itemsIndexed(filtered, key = { _, ch -> ch.id }) { idx, channel ->
                    val isActive = activeChannel?.id == channel.id
                    ChannelRowCard(
                        channel = channel,
                        rank = idx + 1,
                        isActive = isActive,
                        isPlaying = isActive && state.playback.kind == ActiveMediaKind.TV,
                        isFavorite = channel.id in state.favoriteIds,
                        onSelect = { onSelectChannel(channel) },
                        onToggleFavorite = { onToggleFavorite(channel.id) },
                    )
                }
            }
        }
    }

    if (isLandscape) {
        Row(
            modifier = modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            playerArea(Modifier.weight(1.35f).fillMaxHeight())
            channelListArea(Modifier.weight(0.95f).fillMaxHeight())
        }
    } else {
        Column(
            modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            playerArea(Modifier.fillMaxWidth())
            channelListArea(Modifier.fillMaxWidth().weight(1f))
        }
    }
}
