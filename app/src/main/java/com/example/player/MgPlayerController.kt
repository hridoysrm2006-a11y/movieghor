package com.example.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.domain.model.StreamProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TrackOption(
    val id: String,
    val label: String,
    val groupIndex: Int = -1,
    val trackIndex: Int = -1,
    val isOffOption: Boolean = false,
    val isAutoOption: Boolean = false
)

data class PlayerUiState(
    val currentUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasEnded: Boolean = false,
    val errorMessage: String? = null,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val videoQualities: List<TrackOption> = listOf(TrackOption("auto", "Auto", isAutoOption = true)),
    val selectedQualityId: String = "auto",
    val audioTracks: List<TrackOption> = emptyList(),
    val selectedAudioId: String? = null,
    val subtitleTracks: List<TrackOption> = listOf(TrackOption("off", "Off", isOffOption = true)),
    val selectedSubtitleId: String = "off"
)

@OptIn(UnstableApi::class)
class MgPlayerController(
    context: Context,
    private val scope: CoroutineScope,
    private val onProgressTick: (positionMs: Long, durationMs: Long) -> Unit = { _, _ -> },
    private val onVideoEnded: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val trackSelector = DefaultTrackSelector(appContext)
    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context)
        .setTrackSelector(trackSelector)
        .build()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var currentTracksSnapshot: Tracks = Tracks.EMPTY
    private var progressJob: Job? = null
    private var lastTickSaveAt: Long = 0L
    private var activeRequestHeaders: Map<String, String> = emptyMap()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> _state.update { it.copy(isBuffering = true, hasEnded = false, errorMessage = null) }
                Player.STATE_READY -> _state.update {
                    it.copy(
                        isBuffering = false,
                        hasEnded = false,
                        errorMessage = null,
                        durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    )
                }
                Player.STATE_ENDED -> {
                    _state.update { it.copy(isBuffering = false, isPlaying = false, hasEnded = true) }
                    onProgressTick(exoPlayer.duration.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
                    onVideoEnded()
                }
                Player.STATE_IDLE -> _state.update { it.copy(isBuffering = false) }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            currentTracksSnapshot = tracks
            parseTracks(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = error.localizedMessage ?: "Playback interrupted. Check network connection."
                )
            }
        }
    }

    init {
        exoPlayer.addListener(playerListener)
        startProgressTicker()
    }

    fun loadStream(
        streamUrl: String,
        protocol: StreamProtocol,
        resumePositionMs: Long = 0L,
        playbackSpeed: Float = 1.0f,
        subtitlesEnabled: Boolean = true,
        requestHeaders: Map<String, String> = emptyMap()
    ) {
        if (_state.value.currentUrl == streamUrl && activeRequestHeaders == requestHeaders && _state.value.errorMessage == null) {
            return
        }
        val mimeType = when (protocol) {
            StreamProtocol.HLS -> MimeTypes.APPLICATION_M3U8
            StreamProtocol.DASH -> MimeTypes.APPLICATION_MPD
            // Some CinePulse/CDN "mp4" endpoints actually return WebM. Let the
            // extractor sniff the container instead of forcing MP4.
            StreamProtocol.MP4 -> null
        }
        val mediaItemBuilder = MediaItem.Builder().setUri(streamUrl)
        if (mimeType != null) {
            mediaItemBuilder.setMimeType(mimeType)
        }
        val mediaItem = mediaItemBuilder.build()

        _state.update {
            it.copy(
                currentUrl = streamUrl,
                isBuffering = true,
                hasEnded = false,
                errorMessage = null,
                playbackSpeed = playbackSpeed
            )
        }

        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
            .build()

        activeRequestHeaders = requestHeaders
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(requestHeaders)
        val dataSourceFactory = DefaultDataSource.Factory(appContext, httpFactory)
        val mediaSource = DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(mediaItem)
        exoPlayer.setMediaSource(mediaSource)
        if (resumePositionMs > 0L) {
            exoPlayer.seekTo(resumePositionMs)
        }
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun togglePlayPause() {
        if (exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
            exoPlayer.play()
        } else if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    fun seekTo(positionMs: Long) {
        exoPlayer.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(currentPositionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun seekForward10s() {
        val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))
        seekTo(target)
    }

    fun seekBackward10s() {
        val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
        seekTo(target)
    }

    fun setPlaybackSpeed(speed: Float) {
        exoPlayer.playbackParameters = PlaybackParameters(speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun selectVideoQuality(option: TrackOption) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        if (option.isAutoOption) {
            builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        } else {
            val group = currentTracksSnapshot.groups.getOrNull(option.groupIndex)
            if (group != null && option.trackIndex >= 0) {
                builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            }
        }
        exoPlayer.trackSelectionParameters = builder.build()
        _state.update { it.copy(selectedQualityId = option.id) }
    }

    fun selectAudioTrack(option: TrackOption) {
        val group = currentTracksSnapshot.groups.getOrNull(option.groupIndex) ?: return
        if (option.trackIndex < 0) return
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        _state.update { it.copy(selectedAudioId = option.id) }
    }

    fun selectSubtitleTrack(option: TrackOption) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        if (option.isOffOption) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val group = currentTracksSnapshot.groups.getOrNull(option.groupIndex) ?: return
            if (option.trackIndex < 0) return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        }
        exoPlayer.trackSelectionParameters = builder.build()
        _state.update { it.copy(selectedSubtitleId = option.id) }
    }

    fun retry() {
        _state.update { it.copy(errorMessage = null, isBuffering = true) }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun release() {
        progressJob?.cancel()
        exoPlayer.removeListener(playerListener)
        exoPlayer.release()
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                _state.update { it.copy(currentPositionMs = pos, durationMs = dur) }
                val now = System.currentTimeMillis()
                if (exoPlayer.isPlaying && dur > 0L && now - lastTickSaveAt >= 5000L) {
                    lastTickSaveAt = now
                    onProgressTick(pos, dur)
                }
                delay(500L)
            }
        }
    }

    private fun parseTracks(tracks: Tracks) {
        val qualities = mutableListOf(TrackOption("auto", "Auto", isAutoOption = true))
        val audioList = mutableListOf<TrackOption>()
        val subtitleList = mutableListOf(TrackOption("off", "Off", isOffOption = true))
        var selectedAudio: String? = null
        var selectedSubtitle: String = "off"

        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (i in 0 until group.length) {
                        if (group.isTrackSupported(i)) {
                            val fmt = group.getTrackFormat(i)
                            val height = fmt.height
                            val label = if (height > 0) "${height}p" else "Stream ${i + 1}"
                            val id = "v_${groupIdx}_$i"
                            if (qualities.none { it.label == label }) {
                                qualities += TrackOption(id = id, label = label, groupIndex = groupIdx, trackIndex = i)
                            }
                        }
                    }
                }
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        if (group.isTrackSupported(i)) {
                            val fmt = group.getTrackFormat(i)
                            val lang = fmt.language?.uppercase() ?: "UND"
                            val label = fmt.label ?: lang
                            val id = "a_${groupIdx}_$i"
                            audioList += TrackOption(id = id, label = "$label ($lang)", groupIndex = groupIdx, trackIndex = i)
                            if (group.isTrackSelected(i)) selectedAudio = id
                        }
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        if (group.isTrackSupported(i)) {
                            val fmt = group.getTrackFormat(i)
                            val lang = fmt.language?.uppercase() ?: "CC"
                            val label = fmt.label ?: lang
                            val id = "t_${groupIdx}_$i"
                            subtitleList += TrackOption(id = id, label = label, groupIndex = groupIdx, trackIndex = i)
                            if (group.isTrackSelected(i)) selectedSubtitle = id
                        }
                    }
                }
            }
        }

        _state.update {
            it.copy(
                videoQualities = qualities,
                audioTracks = audioList,
                selectedAudioId = selectedAudio ?: audioList.firstOrNull()?.id,
                subtitleTracks = subtitleList,
                selectedSubtitleId = selectedSubtitle
            )
        }
    }
}
