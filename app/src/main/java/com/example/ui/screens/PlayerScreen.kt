package com.example.ui.screens

import android.app.Activity
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import android.webkit.CookieManager
import android.content.pm.ActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.MainActivity
import com.example.domain.model.ContentType
import com.example.domain.model.Episode
import com.example.domain.model.MediaContent
import com.example.domain.model.VideoSource
import com.example.data.community.CommunityRepository
import com.example.download.DownloadRepository
import com.example.player.MgPlayerController
import com.example.ui.components.GlassStateCard
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.components.MgVideoPlayerView
import com.example.ui.components.mgGlassSurface
import com.example.ui.theme.MgElectricViolet
import com.example.ui.theme.MgGlassBorder
import com.example.ui.theme.MgNeonPurple
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgSurfaceCard
import com.example.ui.theme.MgSurfaceElevated
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(
    content: MediaContent,
    initialEpisode: Episode?,
    episodeQueue: List<Episode>,
    initialPositionMs: Long,
    autoPlayNextEnabled: Boolean,
    defaultPlaybackSpeed: Float,
    subtitlesEnabled: Boolean,
    vidriftServerEnabled: Boolean,
    onSaveProgress: (Episode?, Long, Long) -> Unit,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    downloadRepository: DownloadRepository,
    communityRepository: CommunityRepository,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    var currentEpisode by remember(initialEpisode) { mutableStateOf(initialEpisode) }
    var isFullscreen by remember { mutableStateOf(false) }
    var autoPlayCountdown by remember { mutableStateOf<Int?>(null) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var downloadMessage by remember { mutableStateOf<String?>(null) }

    val currentIdx = remember(currentEpisode, episodeQueue) {
        if (currentEpisode == null) -1 else episodeQueue.indexOfFirst { it.id == currentEpisode!!.id }
    }
    val nextEpisode = remember(currentIdx, episodeQueue) {
        if (currentIdx in 0 until episodeQueue.lastIndex) episodeQueue[currentIdx + 1] else null
    }

    val vidriftEmbedUrl = remember(content, currentEpisode, vidriftServerEnabled) {
        if (!vidriftServerEnabled) {
            null
        } else {
            when (content.contentType) {
                ContentType.MOVIE -> {
                    val tmdbId = content.externalTmdbId
                        ?: content.id.substringAfterLast("_").toIntOrNull()
                    tmdbId?.let { "https://embed.vidrift.net/embed/movie/$it" }
                }
                ContentType.SERIES -> {
                    val tmdbId = content.externalTmdbId
                        ?: content.id.substringAfterLast("_").toIntOrNull()
                    tmdbId?.let {
                        val season = currentEpisode?.seasonNumber ?: 1
                        val episode = currentEpisode?.episodeNumber ?: 1
                        "https://embed.vidrift.net/embed/tv/$it/$season/$episode"
                    }
                }
                ContentType.ANIME -> {
                    val aniListId = content.externalAniListId
                        ?: content.id.substringAfterLast("_").toIntOrNull()
                    aniListId?.let {
                        val episode = currentEpisode?.episodeNumber ?: 1
                        "https://embed.vidrift.net/embed/anilist/$it/$episode"
                    }
                }
            }
        }
    }

    val activeSource: VideoSource? = remember(content, currentEpisode) {
        val epSources = currentEpisode?.videoSources.orEmpty()
        epSources.firstOrNull { it.isDefault }
            ?: epSources.firstOrNull()
            ?: content.videoSources.firstOrNull { it.isDefault }
            ?: content.videoSources.firstOrNull()
    }

    // Keep callbacks in the long-lived player controller synchronized with the latest Compose state.
    val currentEpisodeForCallbacks by rememberUpdatedState(currentEpisode)
    val nextEpisodeForCallbacks by rememberUpdatedState(nextEpisode)
    val autoPlayNextEnabledForCallbacks by rememberUpdatedState(autoPlayNextEnabled)
    val saveProgressForCallbacks by rememberUpdatedState(onSaveProgress)

    val controller = remember {
        MgPlayerController(
            context = context,
            scope = scope,
            onProgressTick = { pos, dur -> saveProgressForCallbacks(currentEpisodeForCallbacks, pos, dur) },
            onVideoEnded = {
                if (autoPlayNextEnabledForCallbacks && nextEpisodeForCallbacks != null) {
                    autoPlayCountdown = 5
                }
            }
        )
    }

    // Orientation + System Bars Management
    DisposableEffect(isFullscreen) {
        if (activity != null) {
            val window = activity.window
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val insetsController = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
            (activity as? MainActivity)?.setPlayerPlaybackActive(false)
            controller.release()
        }
    }

    LaunchedEffect(vidriftServerEnabled, activeSource?.streamUrl, currentEpisode?.id) {
        if (!vidriftServerEnabled && activeSource != null) {
            val resumePos = if (currentEpisode?.id == initialEpisode?.id) initialPositionMs else 0L
            controller.loadStream(
                streamUrl = activeSource.streamUrl,
                protocol = activeSource.protocol,
                resumePositionMs = resumePos,
                playbackSpeed = defaultPlaybackSpeed,
                subtitlesEnabled = subtitlesEnabled,
                requestHeaders = activeSource.requestHeaders
            )
        }
    }

    LaunchedEffect(autoPlayCountdown) {
        val count = autoPlayCountdown ?: return@LaunchedEffect
        if (count <= 0) {
            autoPlayCountdown = null
            if (nextEpisode != null) {
                currentEpisode = nextEpisode
            }
        } else {
            delay(1000L)
            if (autoPlayCountdown != null) {
                autoPlayCountdown = count - 1
            }
        }
    }

    val playerState by controller.state.collectAsStateWithLifecycle()

    LaunchedEffect(playerState.isPlaying) {
        (activity as? MainActivity)?.setPlayerPlaybackActive(!vidriftServerEnabled && playerState.isPlaying)
    }

    MgAtmosphericBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            // Video Player Viewport
            Box(
                modifier = Modifier
                    .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().statusBarsPadding().aspectRatio(16f / 9f))
                    .background(Color.Black)
            ) {
                if (vidriftServerEnabled) {
                    if (vidriftEmbedUrl != null) {
                        AndroidView(
                            factory = { viewContext ->
                                WebView(viewContext).apply {
                                    // Embedded video frames may render black without a hardware-backed surface.
                                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                                    setBackgroundColor(android.graphics.Color.BLACK)
                                    settings.javaScriptEnabled = true
                                    // Hide the Android WebView marker so VidRift serves its regular browser player.
                                    settings.userAgentString = settings.userAgentString
                                        .replace("; wv", "")
                                        .replace("Version/4.0 ", "")
                                    settings.domStorageEnabled = true
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    settings.databaseEnabled = true
                                    settings.loadsImagesAutomatically = true
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    settings.javaScriptCanOpenWindowsAutomatically = true
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    webChromeClient = WebChromeClient()
                                    webViewClient = object : WebViewClient() {
                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: android.webkit.WebResourceRequest?,
                                            error: android.webkit.WebResourceError?
                                        ) {
                                            super.onReceivedError(view, request, error)
                                        }
                                    }
                                    tag = vidriftEmbedUrl
                                    loadUrl(vidriftEmbedUrl)
                                }
                            },
                            update = { webView ->
                                if (webView.tag != vidriftEmbedUrl) {
                                    webView.tag = vidriftEmbedUrl
                                    webView.loadUrl(vidriftEmbedUrl)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                "Server 1 needs a valid TMDB ID for this title.",
                                color = MgTextPrimary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else if (activeSource != null) {
                    MgVideoPlayerView(
                        controller = controller,
                        playerState = playerState,
                        title = content.title,
                        subtitleLabel = currentEpisode?.let { "S${it.seasonNumber} • E${it.episodeNumber} — ${it.title}" },
                        isFullscreen = isFullscreen,
                        hasNextEpisode = nextEpisode != null,
                        autoPlayCountdownSec = autoPlayCountdown,
                        onBackClick = {
                            if (isFullscreen) isFullscreen = false else onBackClick()
                        },
                        onToggleFullscreen = { isFullscreen = !isFullscreen },
                        onPlayNextEpisode = {
                            autoPlayCountdown = null
                            if (nextEpisode != null) currentEpisode = nextEpisode
                        },
                        onCancelAutoPlay = { autoPlayCountdown = null },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Show release status for upcoming titles; otherwise show the normal missing-stream state.
                    val releaseStatus = content.status.orEmpty().trim().lowercase()
                    val isNotReleased = releaseStatus.contains("upcoming") ||
                        releaseStatus.contains("not released") ||
                        releaseStatus.contains("in production") ||
                        releaseStatus.contains("post production") ||
                        releaseStatus == "planned"
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = currentEpisode?.thumbnailUrl ?: content.backdropUrl ?: content.posterUrl,
                            contentDescription = content.title,
                            contentScale = ContentScale.Crop,
                            alpha = 0.3f,
                            modifier = Modifier.fillMaxSize()
                        )
                        IconButton(
                            onClick = {
                                if (isFullscreen) isFullscreen = false else onBackClick()
                            },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MgTextPrimary)
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isNotReleased) "Not Released" else "Authorized Stream Not Configured",
                                style = MaterialTheme.typography.titleMedium,
                                color = MgTextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (isNotReleased) "This title has not been released yet. Please check back after its release." else "No playable stream URL is configured for ${content.title}. Add a legal HLS (.m3u8), DASH (.mpd), or MP4 stream source to enable playback.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MgTextSecondary
                            )
                        }
                    }
                }
            }

            // Portrait Details & Episode Queue
            if (!isFullscreen) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        MovieCommunitySection(
                            contentId = content.id,
                            repository = communityRepository
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = content.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MgTextPrimary
                            )
                            if (currentEpisode != null) {
                                Text(
                                    text = "S${currentEpisode!!.seasonNumber} • E${currentEpisode!!.episodeNumber}: ${currentEpisode!!.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MgElectricViolet
                                )
                            }
                            Text(
                                text = currentEpisode?.overview?.ifBlank { content.overview } ?: content.overview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MgTextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().mgGlassSurface(shape = RoundedCornerShape(14.dp))
                                    .clickable { showDownloadDialog = true }
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Download", color = MgTextPrimary, style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.weight(1f))
                                Text("Choose quality", color = MgNeonRed, style = MaterialTheme.typography.labelMedium)
                            }
                            downloadMessage?.let { message ->
                                Text(message, color = MgTextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    if (episodeQueue.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mgGlassSurface(shape = RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Auto-Play Next Episode",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MgTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = autoPlayNextEnabled,
                                    onCheckedChange = onToggleAutoPlayNext,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MgNeonRed)
                                )
                            }
                        }

                        if (nextEpisode != null) {
                            item {
                                Text("Up Next", style = MaterialTheme.typography.titleMedium, color = MgTextPrimary)
                            }
                        }

                        itemsIndexed(episodeQueue, key = { _, ep -> ep.id }) { _, ep ->
                            val isCurrent = ep.id == currentEpisode?.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mgGlassSurface(shape = RoundedCornerShape(16.dp), isSelected = isCurrent)
                                    .clickable {
                                        autoPlayCountdown = null
                                        currentEpisode = ep
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = ep.thumbnailUrl ?: content.backdropUrl,
                                    contentDescription = ep.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(96.dp)
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "E${ep.episodeNumber} • ${ep.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MgTextPrimary,
                                        maxLines = 1
                                    )
                                    ep.durationMinutes?.let { mins ->
                                        Text(
                                            text = "${mins}m",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MgTextSecondary
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play",
                                    tint = if (isCurrent) MgNeonRed else MgTextSecondary
                                )
                            }
                        }
                    } else if (activeSource == null) {
                        item {
                            GlassStateCard(
                                title = "Stream Configuration",
                                message = "This title's metadata comes from ${content.origin.name}. A legal HLS (.m3u8), DASH (.mpd), or MP4 stream URL is required to play it."
                            )
                        }
                    }
                }
            }
        }
    if (showDownloadDialog) {
        val choices = remember(currentEpisode, content) {
            val episodeSources = currentEpisode?.videoSources.orEmpty()
            (episodeSources.ifEmpty { content.videoSources }).filter { it.protocol == com.example.domain.model.StreamProtocol.MP4 }.distinctBy { it.id }
        }
        AlertDialog(
            onDismissRequest = { showDownloadDialog = false },
            title = { Text("Download quality") },
            text = {
                Column {
                    if (choices.isEmpty()) {
                        Text("No direct MP4 download source is available for this title. HLS/DASH downloads are not enabled yet.")
                    } else {
                        choices.forEach { source ->
                            Row(verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    try {
                                        val downloadId = "${content.id}_${currentEpisode?.id.orEmpty()}_${source.id}"
                                        downloadRepository.enqueue(downloadId, currentEpisode?.let { "${content.title} • E${it.episodeNumber}" } ?: content.title,
                                            source.streamUrl, source.qualityLabel, source.requestHeaders)
                                        downloadMessage = "Download started: ${source.qualityLabel}"
                                    } catch (error: Exception) {
                                        downloadMessage = error.message ?: "Unable to start download"
                                    }
                                    showDownloadDialog = false
                                }.padding(vertical = 7.dp)
                            ) {
                                RadioButton(selected = source.isDefault, onClick = {
                                    try {
                                        val downloadId = "${content.id}_${currentEpisode?.id.orEmpty()}_${source.id}"
                                        downloadRepository.enqueue(downloadId, currentEpisode?.let { "${content.title} • E${it.episodeNumber}" } ?: content.title,
                                            source.streamUrl, source.qualityLabel, source.requestHeaders)
                                        downloadMessage = "Download started: ${source.qualityLabel}"
                                    } catch (error: Exception) {
                                        downloadMessage = error.message ?: "Unable to start download"
                                    }
                                    showDownloadDialog = false
                                })
                                Text(source.qualityLabel + if (source.isDefault) " • Default" else "")
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDownloadDialog = false }) { Text("Close") } }
        )
    }

    }
}
