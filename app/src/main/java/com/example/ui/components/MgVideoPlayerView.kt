package com.example.ui.components

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.player.MgPlayerController
import com.example.player.PlayerUiState
import com.example.player.TrackOption
import com.example.ui.theme.MgBlack
import com.example.ui.theme.MgDeepPurple
import com.example.ui.theme.MgGlassBorder
import com.example.ui.theme.MgNeonPurple
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgSurfaceCard
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import kotlinx.coroutines.delay

private enum class PlayerMenuType {
    QUALITY,
    AUDIO,
    SUBTITLES,
    SPEED
}

@OptIn(UnstableApi::class)
@Composable
fun MgVideoPlayerView(
    controller: MgPlayerController,
    playerState: PlayerUiState,
    title: String,
    subtitleLabel: String?,
    isFullscreen: Boolean,
    hasNextEpisode: Boolean,
    autoPlayCountdownSec: Int?,
    onBackClick: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onPlayNextEpisode: () -> Unit,
    onCancelAutoPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var activeMenu by remember { mutableStateOf<PlayerMenuType?>(null) }

    LaunchedEffect(controlsVisible, playerState.isPlaying, activeMenu) {
        if (controlsVisible && playerState.isPlaying && activeMenu == null) {
            delay(3500L)
            controlsVisible = false
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = controller.exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player !== controller.exoPlayer) {
                    view.player = controller.exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Buffering spinner
        if (playerState.isBuffering && playerState.errorMessage == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = MgNeonRed,
                    trackColor = MgNeonPurple.copy(alpha = 0.25f),
                    strokeWidth = 3.dp
                )
            }
        }

        // Error overlay with network recovery retry
        if (playerState.errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MgBlack.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "Stream Interrupted",
                        style = MaterialTheme.typography.titleLarge,
                        color = MgTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = playerState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MgTextSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { controller.retry() },
                        colors = ButtonDefaults.buttonColors(containerColor = MgNeonRed),
                        modifier = Modifier.testTag("player_retry_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reconnect Stream")
                    }
                }
            }
        }

        // Auto-Play Next Episode countdown overlay
        if (autoPlayCountdownSec != null && hasNextEpisode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MgBlack.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .mgGlassSurface(shape = RoundedCornerShape(22.dp), accentRed = true)
                        .padding(22.dp)
                ) {
                    Text(
                        text = "Next Episode in ${autoPlayCountdownSec}s",
                        style = MaterialTheme.typography.titleMedium,
                        color = MgTextPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onCancelAutoPlay,
                            colors = ButtonDefaults.buttonColors(containerColor = MgDeepPurple)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = onPlayNextEpisode,
                            colors = ButtonDefaults.buttonColors(containerColor = MgNeonRed),
                            modifier = Modifier.testTag("player_next_episode_now")
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play Now")
                        }
                    }
                }
            }
        }

        // Custom M.G Cinematic Overlay Controls
        AnimatedVisibility(
            visible = controlsVisible && playerState.errorMessage == null && autoPlayCountdownSec == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MgBlack.copy(alpha = 0.78f),
                                Color.Transparent,
                                MgBlack.copy(alpha = 0.85f)
                            )
                        )
                    )
                    .padding(12.dp)
            ) {
                // Top Glass Player Bar matching Reference 3
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .size(40.dp)
                            .mgGlassSurface(shape = CircleShape)
                            .testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MgTextPrimary
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    ) {
                        if (!subtitleLabel.isNullOrBlank()) {
                            Text(
                                text = "$title • $subtitleLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MgTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = { activeMenu = PlayerMenuType.QUALITY },
                        modifier = Modifier
                            .size(38.dp)
                            .mgGlassSurface(shape = CircleShape)
                            .testTag("player_quality_button")
                    ) {
                        Icon(Icons.Default.HighQuality, contentDescription = "Video Quality", tint = MgTextPrimary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = { activeMenu = PlayerMenuType.SUBTITLES },
                        modifier = Modifier
                            .size(38.dp)
                            .mgGlassSurface(shape = CircleShape)
                            .testTag("player_subtitles_button")
                    ) {
                        Icon(Icons.Default.ClosedCaption, contentDescription = "Subtitles", tint = MgTextPrimary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = { activeMenu = PlayerMenuType.AUDIO },
                        modifier = Modifier
                            .size(38.dp)
                            .mgGlassSurface(shape = CircleShape)
                            .testTag("player_audio_button")
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = "Audio Track", tint = MgTextPrimary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = { activeMenu = PlayerMenuType.SPEED },
                        modifier = Modifier
                            .size(38.dp)
                            .mgGlassSurface(shape = CircleShape)
                            .testTag("player_speed_button")
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = "Playback Speed", tint = MgTextPrimary, modifier = Modifier.size(20.dp))
                    }
                }

                // Center Frosted Glass Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { controller.seekBackward10s() },
                        modifier = Modifier
                            .size(50.dp)
                            .mgGlassSurface(shape = CircleShape)
                            .testTag("player_rewind_10s")
                    ) {
                        Icon(Icons.Default.Replay10, contentDescription = "Rewind 10 seconds", tint = MgTextPrimary)
                    }

                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .mgGlassSurface(shape = CircleShape, isSelected = true, accentRed = true)
                            .clickable { controller.togglePlayPause() }
                            .testTag("player_play_pause"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    IconButton(
                        onClick = { controller.seekForward10s() },
                        modifier = Modifier
                            .size(50.dp)
                            .mgGlassSurface(shape = CircleShape)
                            .testTag("player_forward_10s")
                    ) {
                        Icon(Icons.Default.Forward10, contentDescription = "Forward 10 seconds", tint = MgTextPrimary)
                    }
                }

                // Bottom Seek & Fullscreen Bar matching Reference 3
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${formatDurationMs(playerState.currentPositionMs)} / ${formatDurationMs(playerState.durationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${playerState.playbackSpeed}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = MgTextSecondary
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (hasNextEpisode) {
                            IconButton(
                                onClick = onPlayNextEpisode,
                                modifier = Modifier.testTag("player_next_episode_button")
                            ) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Next Episode", tint = MgTextPrimary)
                            }
                        }
                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier.testTag("player_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullscreen) "Exit Fullscreen" else "Fullscreen",
                                tint = Color.White
                            )
                        }
                    }
                    val duration = playerState.durationMs.coerceAtLeast(1L)
                    val progress = (playerState.currentPositionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                    Slider(
                        value = progress,
                        onValueChange = { fraction ->
                            controller.seekTo((fraction * duration).toLong())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = MgNeonRed,
                            activeTrackColor = MgNeonRed,
                            inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .testTag("player_seek_slider")
                    )
                }
            }
        }
    }

    if (activeMenu != null) {
        PlayerOptionBottomSheet(
            menuType = activeMenu!!,
            playerState = playerState,
            onSelectQuality = {
                controller.selectVideoQuality(it)
                activeMenu = null
            },
            onSelectAudio = {
                controller.selectAudioTrack(it)
                activeMenu = null
            },
            onSelectSubtitle = {
                controller.selectSubtitleTrack(it)
                activeMenu = null
            },
            onSelectSpeed = {
                controller.setPlaybackSpeed(it)
                activeMenu = null
            },
            onDismiss = { activeMenu = null }
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerOptionBottomSheet(
    menuType: PlayerMenuType,
    playerState: PlayerUiState,
    onSelectQuality: (TrackOption) -> Unit,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MgSurfaceCard,
        contentColor = MgTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val title = when (menuType) {
                PlayerMenuType.QUALITY -> "Video Quality"
                PlayerMenuType.AUDIO -> "Audio Track"
                PlayerMenuType.SUBTITLES -> "Subtitles"
                PlayerMenuType.SPEED -> "Playback Speed"
            }
            Text(text = title, style = MaterialTheme.typography.titleLarge, color = MgTextPrimary)
            Spacer(modifier = Modifier.height(4.dp))

            when (menuType) {
                PlayerMenuType.QUALITY -> {
                    playerState.videoQualities.forEach { option ->
                        TrackOptionRow(
                            label = option.label,
                            selected = option.id == playerState.selectedQualityId,
                            onClick = { onSelectQuality(option) }
                        )
                    }
                }
                PlayerMenuType.AUDIO -> {
                    if (playerState.audioTracks.isEmpty()) {
                        Text(
                            "Default audio track active",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MgTextSecondary
                        )
                    } else {
                        playerState.audioTracks.forEach { option ->
                            TrackOptionRow(
                                label = option.label,
                                selected = option.id == playerState.selectedAudioId,
                                onClick = { onSelectAudio(option) }
                            )
                        }
                    }
                }
                PlayerMenuType.SUBTITLES -> {
                    playerState.subtitleTracks.forEach { option ->
                        TrackOptionRow(
                            label = option.label,
                            selected = option.id == playerState.selectedSubtitleId,
                            onClick = { onSelectSubtitle(option) }
                        )
                    }
                }
                PlayerMenuType.SPEED -> {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                        TrackOptionRow(
                            label = "${speed}x",
                            selected = playerState.playbackSpeed == speed,
                            onClick = { onSelectSpeed(speed) }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TrackOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .mgGlassSurface(shape = RoundedCornerShape(14.dp), isSelected = selected)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = MgTextPrimary,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Text(
                text = "ACTIVE",
                style = MaterialTheme.typography.labelSmall,
                color = MgNeonRed
            )
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
