package com.example.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.DefaultHlsDataSourceFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.hls.playlist.DefaultHlsPlaylistTracker
import androidx.media3.exoplayer.hls.playlist.HlsPlaylistTracker
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import com.example.data.model.LayoutMode
import com.example.data.model.PlaybackEngineMode
import com.example.data.model.SlotPlaybackStatus
import com.example.data.model.SlotTelemetry
import com.example.data.model.VideoQualityCap
import com.example.data.youtube.ResolvedStream
import com.example.data.youtube.YouTubeLiveResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class QuadPlayerManager(context: Context) {

    private val appContext = context.applicationContext
    private val resolver = YouTubeLiveResolver()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val httpDataSourceFactory = DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(6_000)
        .setReadTimeoutMs(10_000)
        .setUserAgent(
            "Mozilla/5.0 (Linux; Android 13; Google TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        )

    private val loadErrorHandlingPolicy = DefaultLoadErrorHandlingPolicy(3)

    private val hlsMediaSourceFactory = HlsMediaSource.Factory(DefaultHlsDataSourceFactory(httpDataSourceFactory))
        .setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
        .setAllowChunklessPreparation(true)
        .setPlaylistTrackerFactory { dataSourceFactory, errorPolicy, playlistParserFactory, cmcdConfiguration ->
            DefaultHlsPlaylistTracker(
                dataSourceFactory,
                errorPolicy,
                playlistParserFactory,
                cmcdConfiguration,
                12.0
            )
        }

    private val _telemetryFlow = MutableStateFlow(
        List(4) { index -> SlotTelemetry(slotIndex = index) }
    )
    val telemetryFlow: StateFlow<List<SlotTelemetry>> = _telemetryFlow.asStateFlow()

    private val requestedSourceUrls = MutableList<String?>(4) { null }
    private val requestedFallbackUrls = MutableList<String?>(4) { null }
    private val hasTriedYouTubeBackup = MutableList(4) { false }
    private val autoRetryCounts = IntArray(4)
    private val lastReadyTimestampMs = LongArray(4)
    private val slotJobs = MutableList<Job?>(4) { null }

    private var currentQualityCap = VideoQualityCap.LOW_360P
    private var currentLayoutMode = LayoutMode.QUAD_2X2
    private var currentFocusedSlot = 0

    val players: List<ExoPlayer> = List(4) { slotIndex ->
        createSlotPlayer(slotIndex)
    }

    private fun createSlotPlayer(slotIndex: Int): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 1500,
                /* maxBufferMs = */ 6000,
                /* bufferForPlaybackMs = */ 400,
                /* bufferForPlaybackAfterRebufferMs = */ 1000
            )
            .setTargetBufferBytes(5 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val mediaSourceFactory = DefaultMediaSourceFactory(appContext)
            .setDataSourceFactory(httpDataSourceFactory)
            .setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
            .setLiveTargetOffsetMs(4000)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
                playWhenReady = true
                volume = if (slotIndex == 0) 1f else 0f

                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        val currentMode = _telemetryFlow.value[slotIndex].engineMode
                        if (currentMode != PlaybackEngineMode.EXO_HLS) return

                        val status = when (playbackState) {
                            Player.STATE_BUFFERING -> SlotPlaybackStatus.BUFFERING
                            Player.STATE_READY -> {
                                val now = System.currentTimeMillis()
                                if (lastReadyTimestampMs[slotIndex] == 0L) {
                                    lastReadyTimestampMs[slotIndex] = now
                                } else if (now - lastReadyTimestampMs[slotIndex] > 120_000L) {
                                    autoRetryCounts[slotIndex] = 0
                                    lastReadyTimestampMs[slotIndex] = now
                                }
                                SlotPlaybackStatus.PLAYING
                            }
                            Player.STATE_ENDED -> SlotPlaybackStatus.IDLE
                            else -> SlotPlaybackStatus.IDLE
                        }
                        updateSlot(slotIndex) {
                            it.copy(
                                status = status,
                                errorMessage = if (status == SlotPlaybackStatus.PLAYING) null else it.errorMessage
                            )
                        }
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            updateSlot(slotIndex) {
                                it.copy(
                                    videoWidth = videoSize.width,
                                    videoHeight = videoSize.height
                                )
                            }
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val isPlaylistStuck = hasCause<HlsPlaylistTracker.PlaylistStuckException>(error) ||
                            hasCause<HlsPlaylistTracker.PlaylistResetException>(error)

                        if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                            seekToDefaultPosition()
                            prepare()
                            play()
                            return
                        }

                        if (isPlaylistStuck && autoRetryCounts[slotIndex] < 5) {
                            autoRetryCounts[slotIndex] += 1
                            lastReadyTimestampMs[slotIndex] = 0L
                            updateSlot(slotIndex) {
                                it.copy(status = SlotPlaybackStatus.BUFFERING, errorMessage = null)
                            }
                            slotJobs[slotIndex]?.cancel()
                            slotJobs[slotIndex] = scope.launch {
                                delay(2000L * autoRetryCounts[slotIndex])
                                seekToDefaultPosition()
                                prepare()
                                play()
                            }
                            return
                        }

                        // If direct HLS failed and a YouTube source URL exists, try resolving YouTube live stream!
                        val ytUrl = requestedSourceUrls[slotIndex]
                        if (!hasTriedYouTubeBackup[slotIndex] && !ytUrl.isNullOrBlank()) {
                            hasTriedYouTubeBackup[slotIndex] = true
                            autoRetryCounts[slotIndex] = 0
                            lastReadyTimestampMs[slotIndex] = 0L
                            resolveAndPlayYouTube(
                                slotIndex = slotIndex,
                                expectedSourceUrl = ytUrl,
                                fallbackHlsUrl = null,
                                forceRefresh = true
                            )
                            return
                        }

                        val friendlyMsg = when {
                            isPlaylistStuck -> "Canlı akış geçici olarak durakladı"
                            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                                "Bağlantı zaman aşımı"
                            error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                                "Yayın sunucusu erişilemiyor"
                            error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                                error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ->
                                "Donanım çözücü sınırı"
                            else -> "Yayın açılamadı"
                        }
                        updateSlot(slotIndex) {
                            it.copy(
                                status = SlotPlaybackStatus.ERROR,
                                errorMessage = friendlyMsg
                            )
                        }
                    }
                })
            }
    }

    private inline fun <reified T : Throwable> hasCause(throwable: Throwable?): Boolean {
        var current = throwable
        while (current != null) {
            if (current is T) return true
            current = current.cause
        }
        return false
    }

    fun loadSlot(
        slotIndex: Int,
        sourceUrl: String?,
        fallbackHlsUrl: String? = null,
        forceReload: Boolean = false
    ) {
        if (slotIndex !in 0..3) return
        val cleanUrl = sourceUrl?.trim()?.takeIf { it.isNotBlank() }
        val cleanFallback = fallbackHlsUrl?.trim()?.takeIf { it.isNotBlank() }

        if (cleanUrl == null && cleanFallback == null) {
            slotJobs[slotIndex]?.cancel()
            requestedSourceUrls[slotIndex] = null
            requestedFallbackUrls[slotIndex] = null
            hasTriedYouTubeBackup[slotIndex] = false
            players[slotIndex].stop()
            players[slotIndex].clearMediaItems()
            updateSlot(slotIndex) { SlotTelemetry(slotIndex = slotIndex, status = SlotPlaybackStatus.IDLE) }
            return
        }

        val currentTelemetry = _telemetryFlow.value[slotIndex]
        if (!forceReload &&
            requestedSourceUrls[slotIndex] == cleanUrl &&
            requestedFallbackUrls[slotIndex] == cleanFallback &&
            currentTelemetry.status != SlotPlaybackStatus.ERROR &&
            (currentTelemetry.engineMode == PlaybackEngineMode.YOUTUBE_EMBED ||
                players[slotIndex].playbackState != Player.STATE_IDLE)
        ) {
            return
        }

        requestedSourceUrls[slotIndex] = cleanUrl
        requestedFallbackUrls[slotIndex] = cleanFallback
        hasTriedYouTubeBackup[slotIndex] = false
        autoRetryCounts[slotIndex] = 0
        lastReadyTimestampMs[slotIndex] = 0L
        slotJobs[slotIndex]?.cancel()
        players[slotIndex].stop()
        players[slotIndex].clearMediaItems()

        if (!cleanFallback.isNullOrBlank()) {
            // Instant startup: launch verified direct HLS stream at t=0ms without waiting on YouTube scraping
            startExoHlsPlayback(slotIndex, cleanFallback, videoId = null)
        } else if (!cleanUrl.isNullOrBlank()) {
            hasTriedYouTubeBackup[slotIndex] = true
            resolveAndPlayYouTube(
                slotIndex = slotIndex,
                expectedSourceUrl = cleanUrl,
                fallbackHlsUrl = null,
                forceRefresh = forceReload
            )
        }
    }

    private fun resolveAndPlayYouTube(
        slotIndex: Int,
        expectedSourceUrl: String,
        fallbackHlsUrl: String?,
        forceRefresh: Boolean
    ) {
        updateSlot(slotIndex) {
            SlotTelemetry(
                slotIndex = slotIndex,
                status = SlotPlaybackStatus.BUFFERING,
                engineMode = PlaybackEngineMode.EXO_HLS,
                videoId = null,
                errorMessage = null
            )
        }

        slotJobs[slotIndex]?.cancel()
        slotJobs[slotIndex] = scope.launch {
            val result = resolver.resolve(expectedSourceUrl, forceRefresh = forceRefresh)
            if (requestedSourceUrls[slotIndex] != expectedSourceUrl) return@launch

            result.onSuccess { resolved ->
                when (resolved) {
                    is ResolvedStream.DirectHls -> {
                        startExoHlsPlayback(slotIndex, resolved.hlsUrl, resolved.videoId)
                    }
                    is ResolvedStream.EmbedAvailable -> {
                        if (!fallbackHlsUrl.isNullOrBlank()) {
                            startExoHlsPlayback(slotIndex, fallbackHlsUrl, resolved.videoId)
                        } else {
                            updateSlot(slotIndex) {
                                it.copy(
                                    engineMode = PlaybackEngineMode.EXO_HLS,
                                    videoId = resolved.videoId,
                                    status = SlotPlaybackStatus.ERROR,
                                    errorMessage = resolved.reason
                                )
                            }
                        }
                    }
                }
            }.onFailure { err ->
                if (!fallbackHlsUrl.isNullOrBlank()) {
                    startExoHlsPlayback(slotIndex, fallbackHlsUrl, null)
                } else {
                    updateSlot(slotIndex) {
                        it.copy(
                            status = SlotPlaybackStatus.ERROR,
                            errorMessage = err.message ?: "Canlı yayın bulunamadı"
                        )
                    }
                }
            }
        }
    }

    private fun startExoHlsPlayback(slotIndex: Int, hlsUrl: String, videoId: String?) {
        val player = players[slotIndex]
        updateSlot(slotIndex) {
            it.copy(
                engineMode = PlaybackEngineMode.EXO_HLS,
                videoId = videoId,
                status = SlotPlaybackStatus.BUFFERING,
                errorMessage = null
            )
        }

        applySlotQualityConstraint(slotIndex, currentQualityCap, currentLayoutMode, currentFocusedSlot)

        val isHlsStream = hlsUrl.contains(".m3u8", ignoreCase = true) ||
            hlsUrl.contains("manifest.googlevideo.com", ignoreCase = true)
        val itemBuilder = MediaItem.Builder().setUri(hlsUrl)
        if (isHlsStream) {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        } else if (hlsUrl.contains(".mpd", ignoreCase = true)) {
            itemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
        }

        val mediaItem = itemBuilder.build()
        if (isHlsStream) {
            player.setMediaSource(hlsMediaSourceFactory.createMediaSource(mediaItem))
        } else {
            player.setMediaItem(mediaItem)
        }
        player.prepare()
        player.playWhenReady = true
    }

    fun openSlotInYouTubeEmbed(slotIndex: Int) {
        if (slotIndex !in 0..3) return
        val videoId = _telemetryFlow.value[slotIndex].videoId ?: return
        players[slotIndex].stop()
        players[slotIndex].clearMediaItems()
        updateSlot(slotIndex) {
            it.copy(
                engineMode = PlaybackEngineMode.YOUTUBE_EMBED,
                videoId = videoId,
                status = SlotPlaybackStatus.PLAYING,
                videoWidth = 0,
                videoHeight = 0,
                errorMessage = null
            )
        }
    }

    fun reportEmbedStatus(slotIndex: Int, isError: Boolean, message: String? = null) {
        if (slotIndex !in 0..3) return
        if (_telemetryFlow.value[slotIndex].engineMode != PlaybackEngineMode.YOUTUBE_EMBED) return
        updateSlot(slotIndex) {
            it.copy(
                status = if (isError) SlotPlaybackStatus.ERROR else SlotPlaybackStatus.PLAYING,
                errorMessage = message
            )
        }
    }

    fun reloadSlot(slotIndex: Int) {
        if (slotIndex !in 0..3) return
        loadSlot(
            slotIndex = slotIndex,
            sourceUrl = requestedSourceUrls[slotIndex],
            fallbackHlsUrl = requestedFallbackUrls[slotIndex],
            forceReload = true
        )
    }

    fun reloadAll() {
        for (i in 0..3) {
            if (requestedSourceUrls[i] != null || requestedFallbackUrls[i] != null) {
                reloadSlot(i)
            }
        }
    }

    fun applyAudioRouting(activeAudioSlot: Int, isAllMuted: Boolean) {
        players.forEachIndexed { index, player ->
            player.volume = if (!isAllMuted && index == activeAudioSlot) 1f else 0f
        }
    }

    fun applyQualityStrategy(
        qualityCap: VideoQualityCap,
        layoutMode: LayoutMode,
        focusedSlot: Int
    ) {
        currentQualityCap = qualityCap
        currentLayoutMode = layoutMode
        currentFocusedSlot = focusedSlot
        for (i in 0..3) {
            applySlotQualityConstraint(i, qualityCap, layoutMode, focusedSlot)
        }
    }

    private fun applySlotQualityConstraint(
        slotIndex: Int,
        qualityCap: VideoQualityCap,
        layoutMode: LayoutMode,
        focusedSlot: Int
    ) {
        val player = players[slotIndex]
        val paramsBuilder = player.trackSelectionParameters.buildUpon()
            .setPreferredVideoMimeType(MimeTypes.VIDEO_H264)
            .setForceLowestBitrate(qualityCap == VideoQualityCap.ULTRA_LOW_240P)
            .setMaxVideoSize(qualityCap.maxWidth, qualityCap.maxHeight)
            .setMaxVideoBitrate(qualityCap.maxBitrateBps)

        player.trackSelectionParameters = paramsBuilder.build()
    }

    fun setPlaying(isPlaying: Boolean) {
        players.forEach { player ->
            player.playWhenReady = isPlaying
        }
    }

    fun releaseAll() {
        slotJobs.forEach { it?.cancel() }
        scope.cancel()
        players.forEach { it.release() }
    }

    private fun updateSlot(slotIndex: Int, transform: (SlotTelemetry) -> SlotTelemetry) {
        _telemetryFlow.update { current ->
            current.mapIndexed { idx, item ->
                if (idx == slotIndex) transform(item) else item
            }
        }
    }
}
