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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.domain.model.Episode
import com.example.domain.model.MediaContent
import com.example.domain.model.WatchProgress
import com.example.ui.components.ContentPosterRow
import com.example.ui.components.GlassStateCard
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.components.MgBrandLogo
import com.example.ui.components.ShimmerLoadingGrid
import com.example.ui.components.mgGlassSurface
import com.example.ui.theme.MgBlack
import com.example.ui.theme.MgElectricViolet
import com.example.ui.theme.MgGlassBorder
import com.example.ui.theme.MgGoldStar
import com.example.ui.theme.MgNeonPurple
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgSurfaceElevated
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import com.example.ui.viewmodel.DetailViewModel

private enum class SeriesDetailTab(val label: String) {
    SEASONS("Seasons"),
    ABOUT("About")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeriesAnimeDetailScreen(
    viewModel: DetailViewModel,
    onBackClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onPlayEpisode: (MediaContent, Episode, List<Episode>, Long) -> Unit,
    onOpenRelated: (MediaContent) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isInMyList by viewModel.isInMyList.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var activeTab by remember { mutableStateOf(SeriesDetailTab.SEASONS) }
    var visibleEpisodeLimit by remember(uiState.selectedSeasonNumber) { mutableIntStateOf(5) }
    var overviewExpanded by remember { mutableStateOf(false) }

    val bundle = uiState.bundle
    val content = bundle?.content
    val currentEpisodes = uiState.episodesBySeason[uiState.selectedSeasonNumber].orEmpty()

    MgAtmosphericBackground {
        when {
            uiState.isLoading -> {
                Column(modifier = Modifier.statusBarsPadding()) { ShimmerLoadingGrid() }
            }
            uiState.errorMessage != null || content == null -> {
                Column(modifier = Modifier.statusBarsPadding()) {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MgTextPrimary)
                    }
                    GlassStateCard(
                        title = "Details Unavailable",
                        message = uiState.errorMessage ?: "Unable to load title details.",
                        actionLabel = "Retry",
                        onActionClick = { viewModel.load() },
                        isError = true
                    )
                }
            }
            else -> {
                val contentHistory = watchHistory.filter { it.contentId == content.id }
                val latestHistory = contentHistory.firstOrNull()
                val resumeEp = currentEpisodes.firstOrNull { it.id == latestHistory?.episodeId }
                    ?: currentEpisodes.firstOrNull()
                val nextEpPreview = if (latestHistory?.episodeNumber != null) {
                    currentEpisodes.firstOrNull { it.episodeNumber == latestHistory.episodeNumber + 1 }
                        ?: currentEpisodes.firstOrNull()
                } else {
                    currentEpisodes.getOrNull(1) ?: currentEpisodes.firstOrNull()
                }

                val shareContent: () -> Unit = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Watch ${content.title} on M.G STREAMING!")
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share ${content.title}"))
                }

                val launchResume: () -> Unit = {
                    if (resumeEp != null) {
                        val pos = if (latestHistory?.episodeId == resumeEp.id) latestHistory.positionMs else 0L
                        onPlayEpisode(content, resumeEp, currentEpisodes, pos)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Edge-to-edge Banner Header with Overlay Nav, HD Badge & Center Play Button (Reference 2)
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(252.dp)
                        ) {
                            if (!content.backdropUrl.isNullOrBlank() || !content.posterUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = content.backdropUrl ?: content.posterUrl,
                                    contentDescription = content.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_mg_hero_fallback),
                                    contentDescription = content.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Cinematic vignette + atmospheric purple-black blend
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color(0x9906030C),
                                                Color.Transparent,
                                                Color(0xEE07030D)
                                            )
                                        )
                                    )
                            )

                            // Top Bar: < Back + M.G Logo left; Share, Search, Settings right
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onBackClick,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .mgGlassSurface(shape = CircleShape)
                                        .testTag("series_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                MgBrandLogo(modifier = Modifier.weight(1f))

                                IconButton(
                                    onClick = shareContent,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .mgGlassSurface(shape = CircleShape)
                                        .testTag("series_top_share_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = onSearchClick,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .mgGlassSurface(shape = CircleShape)
                                        .testTag("series_top_search_button")
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(19.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = onSettingsClick,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .mgGlassSurface(shape = CircleShape)
                                        .testTag("series_top_settings_button")
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(19.dp))
                                }
                            }

                            // Top-left HD pill badge matching Reference 2
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .statusBarsPadding()
                                    .padding(start = 14.dp, top = 56.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xAA0A0614))
                                    .border(0.9.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "HD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Center Frosted Translucent Play Button
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .align(Alignment.Center)
                                    .padding(top = 12.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x990D0718))
                                    .border(1.4.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                                    .clickable(enabled = resumeEp != null, onClick = launchResume)
                                    .testTag("series_banner_play_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play ${content.title}",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }

                    // 2. Poster + Title + Rating | Year | Type Pill + Synopsis (Reference 2)
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            AsyncImage(
                                model = content.posterUrl ?: content.backdropUrl,
                                contentDescription = content.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(106.dp)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, MgGlassBorder, RoundedCornerShape(14.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = content.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (content.rating > 0) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = MgGoldStar,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = String.format("%.1f", content.rating),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    content.releaseYear?.let { year ->
                                        Text(
                                            text = "|  $year",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MgTextSecondary
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .mgGlassSurface(shape = RoundedCornerShape(50))
                                            .padding(horizontal = 10.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = content.contentType.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                                Text(
                                    text = content.overview.ifBlank { "No description available." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MgTextSecondary,
                                    maxLines = if (overviewExpanded) Int.MAX_VALUE else 4,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { overviewExpanded = !overviewExpanded }
                                )
                            }
                        }
                    }

                    // 3. Action Pill Row: [▶ Resume] [🔖 My List] [🔗 Share] (Reference 2)
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Primary Gradient Glass Resume Button
                            Row(
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(46.dp)
                                    .mgGlassSurface(
                                        shape = RoundedCornerShape(50),
                                        isSelected = true,
                                        accentRed = true
                                    )
                                    .clickable(enabled = resumeEp != null, onClick = launchResume)
                                    .testTag("series_resume_button"),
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
                                    text = if (latestHistory != null) "Resume" else "Watch",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Frosted Glass My List Pill
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .mgGlassSurface(
                                        shape = RoundedCornerShape(50),
                                        isSelected = isInMyList
                                    )
                                    .clickable { viewModel.toggleMyList() }
                                    .testTag("series_mylist_toggle"),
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

                            // Frosted Glass Share Pill
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .mgGlassSurface(shape = RoundedCornerShape(50))
                                    .clickable(onClick = shareContent)
                                    .testTag("series_share_button"),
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

                    // 4. Seasons | About Tab Strip with Neon Red Underline (Reference 2)
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(28.dp)
                            ) {
                                SeriesDetailTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clickable { activeTab = tab }
                                            .padding(vertical = 4.dp)
                                            .testTag("series_tab_${tab.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else MgTextSecondary
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .width(68.dp)
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(if (selected) MgNeonRed else Color.Transparent)
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Color.White.copy(alpha = 0.08f))
                            )
                        }
                    }

                    if (activeTab == SeriesDetailTab.SEASONS) {
                        // 5. Season Selector Pills (Glowing Purple Active Pill matching Reference 2)
                        if (bundle.seasons.isNotEmpty()) {
                            item {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(bundle.seasons, key = { it.id }) { season ->
                                        val isSelected = uiState.selectedSeasonNumber == season.seasonNumber
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(
                                                    if (isSelected) {
                                                        Brush.horizontalGradient(
                                                            listOf(Color(0xFF9D4EDD), Color(0xFF6D28D9))
                                                        )
                                                    } else {
                                                        Brush.horizontalGradient(
                                                            listOf(Color(0x661E1136), Color(0x88120A22))
                                                        )
                                                    }
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    color = if (isSelected) Color.White.copy(alpha = 0.55f) else MgGlassBorder,
                                                    shape = RoundedCornerShape(50)
                                                )
                                                .clickable {
                                                    visibleEpisodeLimit = 5
                                                    viewModel.selectSeason(season.seasonNumber, season.id)
                                                }
                                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                                .testTag("season_chip_${season.seasonNumber}")
                                        ) {
                                            Text(
                                                text = season.title.ifBlank { "Season ${season.seasonNumber}" },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 6. Episode List for Selected Season (Reference 2 Episode Row Cards)
                        if (uiState.isLoadingSeason) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = MgNeonRed)
                                }
                            }
                        } else if (currentEpisodes.isEmpty()) {
                            item {
                                GlassStateCard(
                                    title = "No Episodes Found",
                                    message = "No episodes available for Season ${uiState.selectedSeasonNumber}."
                                )
                            }
                        } else {
                            val visibleEpisodes = currentEpisodes.take(visibleEpisodeLimit)
                            items(visibleEpisodes, key = { it.id }) { episode ->
                                val epProgress = contentHistory.firstOrNull { it.episodeId == episode.id }
                                EpisodeReferenceRowCard(
                                    episode = episode,
                                    fallbackBackdrop = content.backdropUrl ?: content.posterUrl,
                                    progress = epProgress,
                                    onClick = {
                                        onPlayEpisode(content, episode, currentEpisodes, epProgress?.positionMs ?: 0L)
                                    }
                                )
                            }

                            if (currentEpisodes.size > visibleEpisodeLimit) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color(0x992D1252), Color(0xAA4C1D95), Color(0x992D1252))
                                                )
                                            )
                                            .border(1.dp, MgGlassBorder, RoundedCornerShape(50))
                                            .clickable { visibleEpisodeLimit += 5 }
                                            .testTag("load_more_episodes_button"),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Load More Episodes",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // ABOUT Tab Content
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .mgGlassSurface(shape = RoundedCornerShape(18.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Synopsis",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = content.overview.ifBlank { "No description available." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MgTextSecondary
                                )

                                if (content.genres.isNotEmpty()) {
                                    Text(
                                        text = "Genres",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        content.genres.forEach { genre ->
                                            Text(
                                                text = genre,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier
                                                    .mgGlassSurface(shape = RoundedCornerShape(50))
                                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "Seasons: ${bundle.seasons.size.coerceAtLeast(1)}  •  Episodes Loaded: ${currentEpisodes.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MgElectricViolet
                                )
                            }
                        }

                        if (nextEpPreview != null && currentEpisodes.size > 1) {
                            item {
                                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    Text(
                                        text = "Next Episode Preview",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MgElectricViolet,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .mgGlassSurface(shape = RoundedCornerShape(16.dp), isSelected = true)
                                            .clickable { onPlayEpisode(content, nextEpPreview, currentEpisodes, 0L) }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = nextEpPreview.thumbnailUrl ?: content.backdropUrl,
                                            contentDescription = nextEpPreview.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(104.dp)
                                                .height(60.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Episode ${nextEpPreview.episodeNumber} • ${nextEpPreview.title}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = nextEpPreview.overview.ifBlank { "Auto-plays next after current episode." },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MgTextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Play Next", tint = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    // Related Series / Anime
                    if (bundle.related.isNotEmpty()) {
                        item {
                            ContentPosterRow(
                                title = "You May Also Like",
                                items = bundle.related,
                                onItemClick = onOpenRelated
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeReferenceRowCard(
    episode: Episode,
    fallbackBackdrop: String?,
    progress: WatchProgress?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .mgGlassSurface(shape = RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag("episode_card_${episode.episodeNumber}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left 16:9 Thumbnail
        Box(
            modifier = Modifier
                .width(114.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(MgSurfaceElevated)
        ) {
            AsyncImage(
                model = episode.thumbnailUrl ?: fallbackBackdrop,
                contentDescription = episode.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (progress != null && progress.progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.progressFraction)
                            .height(3.dp)
                            .background(MgNeonRed)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Middle: Episode Number + Title (+ Duration)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Episode ${episode.episodeNumber}",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = episode.title,
                style = MaterialTheme.typography.bodySmall,
                color = MgTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            episode.durationMinutes?.let { mins ->
                Text(
                    text = "${mins}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = MgElectricViolet,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Right: Glowing Purple HD Pill + Circular Glass Play Button (Reference 2)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.horizontalGradient(listOf(MgNeonPurple, Color(0xFF6D28D9)))
                )
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = "HD",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0x99120A22))
                .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Play Episode ${episode.episodeNumber}",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
