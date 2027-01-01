package com.example.media

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.ActiveMediaKind
import com.example.data.ActivePlayback
import com.example.data.MediaChannel
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Coordinates live Radio playback through YolMedyaLibraryService (synced with Android Auto)
 * and provides a dedicated ExoPlayer HLS instance for live Turkish TV video playback.
 */
@OptIn(UnstableApi::class)
class MediaControllerManager(private val context: Context) {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var radioController: MediaController? = null

    private var tvExoPlayer: ExoPlayer? = null
    private val _tvPlayerState = MutableStateFlow<ExoPlayer?>(null)
    val tvPlayer: StateFlow<ExoPlayer?> = _tvPlayerState.asStateFlow()

    private val _tvStreamError = MutableStateFlow<String?>(null)
    val tvStreamError: StateFlow<String?> = _tvStreamError.asStateFlow()

    private val _tvBuffering = MutableStateFlow(false)
    val tvBuffering: StateFlow<Boolean> = _tvBuffering.asStateFlow()

    private val _playback: MutableStateFlow<ActivePlayback> =
        (context.applicationContext as? com.example.YolMedyaApp)?.container?.activePlayback
            ?: MutableStateFlow(ActivePlayback())
    val playback: StateFlow<ActivePlayback> = _playback.asStateFlow()

    private var pendingRadioToPlay: MediaChannel? = null

    private val radioListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (_playback.value.kind == ActiveMediaKind.RADIO) {
                _playback.update { it.copy(isPlaying = isPlaying, isBuffering = false) }
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            if (_playback.value.kind == ActiveMediaKind.RADIO) {
                when (state) {
                    Player.STATE_BUFFERING -> _playback.update { it.copy(isBuffering = true, errorMessage = null) }
                    Player.STATE_READY -> _playback.update { it.copy(isBuffering = false, errorMessage = null) }
                    Player.STATE_ENDED, Player.STATE_IDLE -> _playback.update { it.copy(isBuffering = false, isPlaying = false) }
                    else -> Unit
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (_playback.value.kind == ActiveMediaKind.RADIO) {
                _playback.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "Yayın bağlantısı kurulamadı. Tekrar deneyin veya başka bir kanal seçin.",
                    )
                }
            }
        }
    }

    private val tvListener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            _tvBuffering.value = state == Player.STATE_BUFFERING
            if (state == Player.STATE_READY) {
                _tvStreamError.value = null
            }
            if (_playback.value.kind == ActiveMediaKind.TV) {
                _playback.update {
                    it.copy(
                        isBuffering = state == Player.STATE_BUFFERING,
                        isPlaying = state == Player.STATE_READY && (tvExoPlayer?.isPlaying == true),
                    )
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (_playback.value.kind == ActiveMediaKind.TV) {
                _playback.update { it.copy(isPlaying = isPlaying) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _tvBuffering.value = false
            _tvStreamError.value = "Doğrudan akış yanıt vermedi. Web Yayın moduna geçiliyor."
            if (_playback.value.kind == ActiveMediaKind.TV) {
                _playback.update { it.copy(isPlaying = false, isBuffering = false, errorMessage = _tvStreamError.value) }
            }
        }
    }

    fun connectRadioSession() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, YolMedyaLibraryService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    radioController = controller
                    controller.addListener(radioListener)
                    pendingRadioToPlay?.let { channel ->
                        pendingRadioToPlay = null
                        dispatchRadio(controller, channel)
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun playRadio(channel: MediaChannel) {
        pauseTv()
        _playback.value = ActivePlayback(
            kind = ActiveMediaKind.RADIO,
            channelId = channel.id,
            title = channel.name,
            subtitle = "${channel.category} • ${channel.badgeText}",
            isPlaying = false,
            isBuffering = true,
            errorMessage = null,
        )
        val controller = radioController
        if (controller != null) {
            dispatchRadio(controller, channel)
        } else {
            pendingRadioToPlay = channel
            connectRadioSession()
        }
    }

    private fun dispatchRadio(controller: MediaController, channel: MediaChannel) {
        val extras = Bundle().apply {
            putString(YolMedyaLibraryService.EXTRA_CHANNEL_ID, channel.id)
            putString(YolMedyaLibraryService.EXTRA_STREAM_URL, channel.streamUrl)
        }
        val item = MediaItem.Builder()
            .setMediaId(channel.id)
            .setUri(Uri.parse(channel.streamUrl))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(channel.name)
                    .setArtist(channel.subtitle)
                    .setAlbumTitle("Türkiye Canlı Radyo")
                    .setGenre(channel.category)
                    .setIsPlayable(true)
                    .setIsBrowsable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                    .setArtworkUri(channel.logoUrl?.let { Uri.parse(it) })
                    .setExtras(extras)
                    .build()
            )
            .build()

        controller.setMediaItem(item)
        controller.prepare()
        controller.play()
    }

    fun playTvChannel(channel: MediaChannel, useWebFallback: Boolean) {
        pauseRadio()
        _tvStreamError.value = null
        _playback.value = ActivePlayback(
            kind = ActiveMediaKind.TV,
            channelId = channel.id,
            title = channel.name,
            subtitle = channel.subtitle,
            isPlaying = true,
            isBuffering = !useWebFallback && channel.streamUrl.isNotBlank(),
            errorMessage = null,
        )

        if (useWebFallback || channel.streamUrl.isBlank()) {
            pauseTv()
            return
        }

        val exo = ensureTvPlayer()
        val item = MediaItem.Builder()
            .setMediaId(channel.id)
            .setUri(Uri.parse(channel.streamUrl))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(channel.name)
                    .setArtist("Canlı TV")
                    .build()
            )
            .build()
        exo.setMediaItem(item)
        exo.prepare()
        exo.playWhenReady = true
    }

    fun notifyExternalSourceActive(kind: ActiveMediaKind, title: String, subtitle: String) {
        if (kind == ActiveMediaKind.YOUTUBE || kind == ActiveMediaKind.YOUTUBE_MUSIC) {
            pauseRadio()
            pauseTv()
            _playback.value = ActivePlayback(
                kind = kind,
                channelId = null,
                title = title,
                subtitle = subtitle,
                isPlaying = true,
                isBuffering = false,
            )
        }
    }

    fun togglePlayPause() {
        when (_playback.value.kind) {
            ActiveMediaKind.RADIO -> {
                radioController?.let { ctrl ->
                    if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
                }
            }
            ActiveMediaKind.TV -> {
                tvExoPlayer?.let { exo ->
                    if (exo.isPlaying) exo.pause() else exo.play()
                }
            }
            else -> Unit
        }
    }

    fun pauseRadio() {
        radioController?.pause()
    }

    fun pauseTv() {
        tvExoPlayer?.pause()
    }

    private fun ensureTvPlayer(): ExoPlayer {
        tvExoPlayer?.let { return it }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) YolMedya/1.0")

        val exo = ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(tvListener)
            }

        tvExoPlayer = exo
        _tvPlayerState.value = exo
        return exo
    }

    fun release() {
        radioController?.removeListener(radioListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        radioController = null

        tvExoPlayer?.removeListener(tvListener)
        tvExoPlayer?.release()
        tvExoPlayer = null
        _tvPlayerState.value = null
    }
}
