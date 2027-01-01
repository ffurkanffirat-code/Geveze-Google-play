package com.example.media

import android.app.PendingIntent
import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.example.MainActivity
import com.example.YolMedyaApp
import com.example.data.MediaChannel
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Real Media3 MediaLibraryService exposing popularity-ranked Turkish live radio channels
 * to Android Auto head units, Bluetooth steering controls, and system media notifications.
 */
@OptIn(UnstableApi::class)
class YolMedyaLibraryService : MediaLibraryService() {

    private var player: ExoPlayer? = null
    private var mediaLibrarySession: MediaLibrarySession? = null

    companion object {
        const val ROOT_ID = "yolmedya_root"
        const val NODE_POPULAR_RADIO = "node_popular_radio"
        const val NODE_FAVORITES = "node_favorites"
        const val NODE_POP = "node_pop"
        const val NODE_NEWS = "node_news"
        const val NODE_SLOW_ARABESK = "node_slow_arabesk"
        const val EXTRA_CHANNEL_ID = "extra_channel_id"
        const val EXTRA_STREAM_URL = "extra_stream_url"
    }

    override fun onCreate() {
        super.onCreate()
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
            .setUserAgent("Geveze/3.0 (Android Auto)")

        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player = exoPlayer

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, exoPlayer, AutoLibraryCallback())
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            playFromSearch(intent.getStringExtra(SearchManager.QUERY).orEmpty())
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun playFromSearch(query: String) {
        val radios = appContainer().channelsRepository.radios.value
        if (radios.isEmpty()) return
        val tr = java.util.Locale.forLanguageTag("tr-TR")
        val q = query.trim().lowercase(tr)
        val match = if (q.isBlank()) {
            radios.first()
        } else {
            radios.firstOrNull {
                it.name.lowercase(tr).contains(q) || it.category.lowercase(tr).contains(q)
            } ?: radios.first()
        }
        val exo = player ?: return
        exo.setMediaItem(buildRadioMediaItem(match, radios.indexOf(match) + 1))
        exo.prepare()
        exo.play()
        appContainer().activePlayback.value = com.example.data.ActivePlayback(
            kind = com.example.data.ActiveMediaKind.RADIO,
            channelId = match.id,
            title = match.name,
            subtitle = "${match.category} • ${match.badgeText}",
            isPlaying = true,
            isBuffering = true,
        )
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaLibrarySession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        player = null
        super.onDestroy()
    }

    private fun appContainer() = (application as YolMedyaApp).container

    private fun buildFolderItem(id: String, title: String, subtitle: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                    .build()
            )
            .build()
    }

    private fun buildRadioMediaItem(channel: MediaChannel, rank: Int): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_CHANNEL_ID, channel.id)
            putString(EXTRA_STREAM_URL, channel.streamUrl)
        }
        return MediaItem.Builder()
            .setMediaId(channel.id)
            .setUri(Uri.parse(channel.streamUrl))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("#$rank ${channel.name}")
                    .setArtist(channel.subtitle)
                    .setAlbumTitle("Türkiye Canlı Radyo")
                    .setGenre(channel.category)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                    .setArtworkUri(channel.logoUrl?.let { Uri.parse(it) })
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    private inner class AutoLibraryCallback : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = buildFolderItem(ROOT_ID, "Geveze", "Türkiye Canlı Radyo")
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val container = appContainer()
            val allRadios = container.channelsRepository.radios.value
            val items: List<MediaItem> = when (parentId) {
                ROOT_ID -> listOf(
                    buildFolderItem(NODE_POPULAR_RADIO, "Popüler Radyolar", "Dinlenme sırasına göre Türkiye canlı"),
                    buildFolderItem(NODE_FAVORITES, "Favorilerim", "Kaydedilen kanallar"),
                    buildFolderItem(NODE_POP, "Türkçe Pop", "En çok dinlenen pop radyolar"),
                    buildFolderItem(NODE_NEWS, "Haber", "Canlı haber radyoları"),
                    buildFolderItem(NODE_SLOW_ARABESK, "Slow & Arabesk", "Sakin ve damar klasikleri"),
                )
                NODE_POPULAR_RADIO -> allRadios.mapIndexed { i, ch -> buildRadioMediaItem(ch, i + 1) }
                NODE_FAVORITES -> {
                    val favs = runBlocking { container.preferencesRepository.favoriteIds.first() }
                    allRadios.filter { it.id in favs }.mapIndexed { i, ch -> buildRadioMediaItem(ch, i + 1) }
                }
                NODE_POP -> allRadios.filter { it.category == "Pop" }.mapIndexed { i, ch -> buildRadioMediaItem(ch, i + 1) }
                NODE_NEWS -> allRadios.filter { it.category == "Haber" }.mapIndexed { i, ch -> buildRadioMediaItem(ch, i + 1) }
                NODE_SLOW_ARABESK -> allRadios.filter { it.category == "Slow" || it.category == "Arabesk" }
                    .mapIndexed { i, ch -> buildRadioMediaItem(ch, i + 1) }
                else -> emptyList()
            }
            val safePageSize = pageSize.coerceAtLeast(1)
            val from = (page.coerceAtLeast(0) * safePageSize).coerceAtMost(items.size)
            val paged = if (pageSize <= 0 || pageSize == Int.MAX_VALUE) {
                items
            } else {
                items.drop(from).take(safePageSize)
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val radios = appContainer().channelsRepository.radios.value
            val idx = radios.indexOfFirst { it.id == mediaId }
            return if (idx >= 0) {
                Futures.immediateFuture(LibraryResult.ofItem(buildRadioMediaItem(radios[idx], idx + 1), null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(androidx.media3.session.SessionError.ERROR_BAD_VALUE))
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val radios = appContainer().channelsRepository.radios.value
            val resolved = mediaItems.map { item ->
                val idx = radios.indexOfFirst { it.id == item.mediaId }
                if (idx >= 0) {
                    buildRadioMediaItem(radios[idx], idx + 1)
                } else {
                    val streamUrl = item.requestMetadata.mediaUri?.toString()
                        ?: item.mediaMetadata.extras?.getString(EXTRA_STREAM_URL)
                    if (!streamUrl.isNullOrBlank()) {
                        item.buildUpon().setUri(Uri.parse(streamUrl)).build()
                    } else {
                        item
                    }
                }
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            val radios = appContainer().channelsRepository.radios.value
            val tr = java.util.Locale.forLanguageTag("tr-TR")
            val q = query.trim().lowercase(tr)
            val count = radios.count {
                it.name.lowercase(tr).contains(q) || it.category.lowercase(tr).contains(q)
            }
            session.notifySearchResultChanged(browser, query, count, params)
            return Futures.immediateFuture(LibraryResult.ofVoid(params))
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val radios = appContainer().channelsRepository.radios.value
            val tr = java.util.Locale.forLanguageTag("tr-TR")
            val q = query.trim().lowercase(tr)
            val matches = radios
                .filter { it.name.lowercase(tr).contains(q) || it.category.lowercase(tr).contains(q) }
                .mapIndexed { idx, ch -> buildRadioMediaItem(ch, idx + 1) }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(matches), params))
        }
    }
}
