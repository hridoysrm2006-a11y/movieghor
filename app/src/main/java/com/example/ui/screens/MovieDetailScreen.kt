package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.MediaContent
import com.example.player.MgPlayerController
import com.example.ui.components.GlassStateCard
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.components.MgHomePosterGridCard
import com.example.ui.components.MgVideoPlayerView
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.ShimmerLoadingGrid
import com.example.ui.components.formatDurationMs
import com.example.ui.components.mgGlassSurface
import com.example.ui.theme.MgBlack
import com.example.ui.theme.MgGlassBorder
import com.example.ui.theme.MgGoldStar
import com.example.ui.theme.MgNeonPurple
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgSurfaceElevated
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import com.example.ui.viewmodel.DetailViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MovieDetailScreen(
    viewModel: DetailViewModel,
    autoPlayNextEnabled: Boolean,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    onBackClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onOpenDedicatedPlayer: (MediaContent, Long) -> Unit,
    onOpenRelatedMovie: (MediaContent) -> Unit,
    onSeeAllMovies: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isInMyList by viewModel.isInMyList.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var overviewExpanded by remember { mutableStateOf(false) }

    val inlineController = remember {
        MgPlayerController(
            context = context,
            scope = scope,
            onProgressTick = { pos, dur -> viewModel.saveProgress(null, pos, dur) }
        )
    }

    DisposableEffect(Unit) {
        onDispose { inlineController.release() }
    }

    val bundle = uiState.bundle
    val movie = bundle?.content
    val primarySource = movie?.videoSources?.firstOrNull { it.isDefault } ?: movie?.videoSources?.firstOrNull()

    LaunchedEffect(primarySource?.streamUrl, uiState.resumePositionMs) {
        if (primarySource != null) {
            inlineController.loadStream(
                streamUrl = primarySource.streamUrl,
                protocol = primarySource.protocol,
                resumePositionMs = uiState.resumePositionMs,
                requestHeaders = primarySource.requestHeaders
            )
        }
    }

    val playerState by inlineController.state.collectAsStateWithLifecycle()

    MgAtmosphericBackground {
        when {
            uiState.isLoading -> {
                Column(modifier = Modifier.statusBarsPadding()) { ShimmerLoadingGrid() }
            }
            uiState.errorMessage != null || movie == null -> {
                Column(modifier = Modifier.statusBarsPadding()) {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MgTextPrimary)
                    }
                    GlassStateCard(
                        title = "Movie Unavailable",
                        message = uiState.errorMessage ?: "Unable to load movie details.",
                        actionLabel = "Retry",
                        onActionClick = { viewModel.load() },
                        isError = true
                    )
                }
            }
            else -> {
                val shareMovie: () -> Unit = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Watch ${movie.title} on M.G STREAMING!")
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share Movie"))
                }

                val hasResume = uiState.resumePositionMs > 5000L
                val nextUpMovie = bundle.related.firstOrNull()
                val recommendedMovies = if (bundle.related.size > 1) bundle.related.drop(1) else bundle.related

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Edge-to-edge Inline Video Player Stage matching Reference 3
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .aspectRatio(16f / 9f)
                                .background(Color.Black)
                        ) {
                            if (primarySource != null) {
                                MgVideoPlayerView(
                                    controller = inlineController,
                                    playerState = playerState,
                                    title = movie.title,
                                    subtitleLabel = movie.releaseYear?.toString(),
                                    isFullscreen = false,
                                    hasNextEpisode = false,
                                    autoPlayCountdownSec = null,
                                    onBackClick = onBackClick,
                                    onToggleFullscreen = {
                                        onOpenDedicatedPlayer(movie, playerState.currentPositionMs)
                                    },
                                    onPlayNextEpisode = {},
                                    onCancelAutoPlay = {},
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                // Theater stage fallback matching Reference 3 controls when a stream URL is not attached yet
                                if (!movie.backdropUrl.isNullOrBlank() || !movie.posterUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = movie.backdropUrl ?: movie.posterUrl,
                                        contentDescription = movie.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_mg_hero_fallback),
                                        contentDescription = movie.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    MgBlack.copy(alpha = 0.65f),
                                                    Color.Transparent,
                                                    MgBlack.copy(alpha = 0.88f)
                                                )
                                            )
                                        )
                                )

                                // Top overlay bar: < Back left; Quality / CC / Settings right
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.TopCenter)
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = onBackClick,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .mgGlassSurface(shape = CircleShape)
                                            .testTag("movie_back_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    IconButton(
                                        onClick = { onOpenDedicatedPlayer(movie, uiState.resumePositionMs) },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .mgGlassSurface(shape = CircleShape)
                                    ) {
                                        Icon(Icons.Default.HighQuality, contentDescription = "Player Quality", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(
                                        onClick = { onOpenDedicatedPlayer(movie, uiState.resumePositionMs) },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .mgGlassSurface(shape = CircleShape)
                                    ) {
                                        Icon(Icons.Default.ClosedCaption, contentDescription = "Subtitles", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(
                                        onClick = onSettingsClick,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .mgGlassSurface(shape = CircleShape)
                                    ) {
                                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }

                                // Center 10s Rewind / Play / 10s Forward glass controls
                                Row(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { onOpenDedicatedPlayer(movie, uiState.resumePositionMs) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .mgGlassSurface(shape = CircleShape)
                                    ) {
                                        Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s", tint = Color.White)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .mgGlassSurface(shape = CircleShape, isSelected = true, accentRed = true)
                                            .clickable { onOpenDedicatedPlayer(movie, uiState.resumePositionMs) }
                                            .testTag("movie_stage_play_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Play Movie", tint = Color.White, modifier = Modifier.size(34.dp))
                                    }
                                    IconButton(
                                        onClick = { onOpenDedicatedPlayer(movie, uiState.resumePositionMs) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .mgGlassSurface(shape = CircleShape)
                                    ) {
                                        Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White)
                                    }
                                }

                                // Bottom timestamp + fullscreen + red progress bar
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val totalLabel = movie.runtimeMinutes?.let {
                                            formatDurationMs(it * 60_000L)
                                        } ?: "--:--"
                                        Text(
                                            text = "${formatDurationMs(uiState.resumePositionMs)} / $totalLabel",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                        IconButton(
                                            onClick = { onOpenDedicatedPlayer(movie, uiState.resumePositionMs) },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("movie_fullscreen_launch")
                                        ) {
                                            Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen", tint = Color.White)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = 0.28f))
                                    ) {
                                        val progressFrac = if (movie.runtimeMinutes != null && movie.runtimeMinutes > 0) {
                                            (uiState.resumePositionMs.toFloat() / (movie.runtimeMinutes * 60_000f)).coerceIn(0f, 1f)
                                        } else 0f
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(progressFrac)
                                                .height(4.dp)
                                                .background(MgNeonRed)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Poster + Title + Bordered Pills [HD] [8.8★] [2023] [3h 0m] + Genres + Synopsis (Reference 3)
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            AsyncImage(
                                model = movie.posterUrl ?: movie.backdropUrl,
                                contentDescription = movie.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(106.dp)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, MgGlassBorder, RoundedCornerShape(14.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(
                                    text = movie.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MetadataGlassPill(label = "HD", highlighted = true)
                                    if (movie.rating > 0) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .mgGlassSurface(shape = RoundedCornerShape(50))
                                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = String.format("%.1f", movie.rating),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = MgGoldStar,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                    movie.releaseYear?.let { year ->
                                        MetadataGlassPill(label = year.toString())
                                    }
                                    movie.runtimeMinutes?.let { mins ->
                                        val h = mins / 60
                                        val m = mins % 60
                                        val label = if (h > 0) "${h}h ${m}m" else "${m}m"
                                        MetadataGlassPill(label = label)
                                    }
                                }

                                if (movie.genres.isNotEmpty()) {
                                    Text(
                                        text = movie.genres.take(3).joinToString(" • "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MgTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Text(
                                    text = movie.overview.ifBlank { "No synopsis available." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MgTextSecondary,
                                    maxLines = if (overviewExpanded) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { overviewExpanded = !overviewExpanded }
                                )
                            }
                        }
                    }

                    // 3. Action Pill Row: [▶ Resume] [🔖 My List] [🔗 Share] (Reference 3)
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(46.dp)
                                    .mgGlassSurface(
                                        shape = RoundedCornerShape(50),
                                        isSelected = true,
                                        accentRed = true
                                    )
                                    .clickable {
                                        onOpenDedicatedPlayer(movie, uiState.resumePositionMs)
                                    }
                                    .testTag("movie_play_resume_button"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (hasResume) "Resume" else "Play",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .mgGlassSurface(
                                        shape = RoundedCornerShape(50),
                                        isSelected = isInMyList
                                    )
                                    .clickable { viewModel.toggleMyList() }
                                    .testTag("movie_mylist_toggle"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isInMyList) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "My List",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isInMyList) "Saved" else "My List",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .mgGlassSurface(shape = RoundedCornerShape(50))
                                    .clickable(onClick = shareMovie)
                                    .testTag("movie_share_button"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Share",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // 4. Next Up Section with Auto Play Switch + Horizontal Glass Card (Reference 3)
                    if (nextUpMovie != null) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Next Up",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Auto Play",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MgTextSecondary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = autoPlayNextEnabled,
                                        onCheckedChange = onToggleAutoPlayNext,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = MgNeonPurple,
                                            uncheckedThumbColor = MgTextSecondary,
                                            uncheckedTrackColor = MgSurfaceElevated
                                        ),
                                        modifier = Modifier.testTag("movie_next_up_autoplay_switch")
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .mgGlassSurface(shape = RoundedCornerShape(16.dp))
                                        .clickable { onOpenRelatedMovie(nextUpMovie) }
                                        .padding(8.dp)
                                        .testTag("movie_next_up_card"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(126.dp)
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MgSurfaceElevated)
                                    ) {
                                        AsyncImage(
                                            model = nextUpMovie.backdropUrl ?: nextUpMovie.posterUrl,
                                            contentDescription = nextUpMovie.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xB3090512))
                                                .border(0.8.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "HD",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = nextUpMovie.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (nextUpMovie.rating > 0) {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = null,
                                                    tint = MgGoldStar,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = String.format("%.1f", nextUpMovie.rating),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White
                                                )
                                            }
                                            nextUpMovie.releaseYear?.let { yr ->
                                                Text(
                                                    text = "  |  $yr",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MgTextSecondary
                                                )
                                            }
                                        }
                                        if (nextUpMovie.genres.isNotEmpty()) {
                                            Text(
                                                text = nextUpMovie.genres.take(3).joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MgTextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x99120A22))
                                            .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play ${nextUpMovie.title}",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. You May Also Like Horizontal Poster Row (Reference 3)
                    if (recommendedMovies.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SectionHeaderRow(
                                    title = "You May Also Like",
                                    actionLabel = "See All",
                                    onActionClick = onSeeAllMovies
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(recommendedMovies, key = { "rec_${it.id}" }) { rel ->
                                        MgHomePosterGridCard(
                                            content = rel,
                                            onClick = { onOpenRelatedMovie(rel) },
                                            modifier = Modifier.width(114.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataGlassPill(
    label: String,
    highlighted: Boolean = false
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (highlighted) Color(0xAA0C0816) else Color(0x661C1230))
            .border(
                width = 1.dp,
                color = if (highlighted) Color.White.copy(alpha = 0.6f) else MgGlassBorder,
                shape = RoundedCornerShape(50)
            )
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium
        )
    }
}
