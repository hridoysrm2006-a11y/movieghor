package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ContentType
import com.example.domain.model.MediaContent
import com.example.domain.model.UiState
import com.example.domain.model.WatchProgress
import com.example.ui.components.ContentPosterRow
import com.example.ui.components.ContinueWatchingRow
import com.example.ui.components.GlassStateCard
import com.example.ui.components.HeroBannerCarousel
import com.example.ui.components.HomeTopCategory
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.components.MgBrandHeader
import com.example.ui.components.MgCategoryPillBar
import com.example.ui.components.MgHomePosterGridCard
import com.example.ui.components.ShimmerLoadingGrid
import com.example.ui.components.mgGlassSurface
import com.example.ui.theme.MgElectricViolet
import com.example.ui.theme.MgNeonPurple
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgSurfaceCard
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import com.example.ui.viewmodel.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onSearchClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onProfileClick: () -> Unit,
    onMyListClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onOpenContent: (MediaContent) -> Unit,
    onResumeProgress: (WatchProgress) -> Unit,
    onSeeAllCategory: (ContentType) -> Unit,
    bottomPadding: PaddingValues
) {
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableStateOf(HomeTopCategory.ALL) }
    var showMoreSheet by remember { mutableStateOf(false) }

    val unreadCount = notifications.count { !it.isRead }

    MgAtmosphericBackground {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top M.G Brand Header (Reference 1)
            item(span = { GridItemSpan(maxLineSpan) }) {
                MgBrandHeader(
                    unreadNotifications = unreadCount,
                    avatarUrl = currentUser?.avatarUrl,
                    onSearchClick = onSearchClick,
                    onNotificationsClick = onNotificationsClick,
                    onProfileClick = onProfileClick,
                    modifier = Modifier.padding(horizontal = 0.dp)
                )
            }

            // Frosted Glass Category Pills: All | Movies | Series | Anime | More (Reference 1)
            item(span = { GridItemSpan(maxLineSpan) }) {
                MgCategoryPillBar(
                    selected = selectedCategory,
                    onSelect = { category ->
                        if (category == HomeTopCategory.MORE) {
                            showMoreSheet = true
                        } else {
                            selectedCategory = category
                        }
                    }
                )
            }

            when (val state = feedState) {
                is UiState.Loading -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ShimmerLoadingGrid()
                    }
                }
                is UiState.Error -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        GlassStateCard(
                            title = "Unable to Load Feed",
                            message = state.message,
                            actionLabel = "Retry",
                            onActionClick = { viewModel.refresh() },
                            isError = true
                        )
                    }
                }
                is UiState.Success -> {
                    val data = state.data

                    val primaryGridItems: List<MediaContent> = when (selectedCategory) {
                        HomeTopCategory.ALL -> {
                            buildList {
                                addAll(data.trendingMovies.take(6))
                                addAll(data.popularSeries.take(3))
                                addAll(data.latestAnime.take(6))
                                addAll(data.popularMovies.take(3))
                                addAll(data.latestMovies.take(3))
                            }.distinctBy { it.id }.take(12)
                        }
                        HomeTopCategory.MOVIES -> {
                            (data.trendingMovies + data.popularMovies + data.latestMovies)
                                .distinctBy { it.id }
                        }
                        HomeTopCategory.SERIES -> {
                            data.popularSeries.distinctBy { it.id }
                        }
                        HomeTopCategory.ANIME -> {
                            data.latestAnime.distinctBy { it.id }
                        }
                        HomeTopCategory.MORE -> {
                            (data.recommended + data.trendingMovies).distinctBy { it.id }
                        }
                    }

                    if (primaryGridItems.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            GlassStateCard(
                                title = "No Titles Loaded",
                                message = "Check your internet connection or configure CINEPULSE_API_KEY in your local .env file.",
                                actionLabel = "Retry",
                                onActionClick = { viewModel.refresh() }
                            )
                        }
                    } else {
                        // Primary 3-Column Poster Grid matching Reference 1
                        items(
                            items = primaryGridItems,
                            key = { "grid_${selectedCategory.name}_${it.id}" }
                        ) { item ->
                            MgHomePosterGridCard(
                                content = item,
                                onClick = { onOpenContent(item) }
                            )
                        }
                    }

                    // Backend configuration hint (if any keys aren't set yet)
                    if (data.notices.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .mgGlassSurface(shape = RoundedCornerShape(16.dp))
                                    .clickable(onClick = onSettingsClick)
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = "Backend settings",
                                    tint = MgElectricViolet
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = data.notices.first(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MgTextSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Below the main 3-column grid: Featured Hero Banner & Streaming Rows
                    if (data.heroBanners.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column {
                                Spacer(modifier = Modifier.height(6.dp))
                                HeroBannerCarousel(
                                    banners = data.heroBanners,
                                    onBannerClick = onOpenContent,
                                    onWatchClick = onOpenContent,
                                    onAddToListClick = { viewModel.toggleMyList(it) }
                                )
                            }
                        }
                    }

                    if (continueWatching.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContinueWatchingRow(
                                items = continueWatching,
                                onItemClick = onResumeProgress
                            )
                        }
                    }

                    if (data.trendingMovies.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContentPosterRow(
                                title = "Trending Movies",
                                items = data.trendingMovies,
                                onItemClick = onOpenContent,
                                onSeeAllClick = { onSeeAllCategory(ContentType.MOVIE) }
                            )
                        }
                    }

                    if (data.popularMovies.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContentPosterRow(
                                title = "Popular Movies",
                                items = data.popularMovies,
                                onItemClick = onOpenContent,
                                onSeeAllClick = { onSeeAllCategory(ContentType.MOVIE) }
                            )
                        }
                    }

                    if (data.latestMovies.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContentPosterRow(
                                title = "Latest Movies",
                                items = data.latestMovies,
                                onItemClick = onOpenContent,
                                onSeeAllClick = { onSeeAllCategory(ContentType.MOVIE) }
                            )
                        }
                    }

                    if (data.popularSeries.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContentPosterRow(
                                title = "Popular Series",
                                items = data.popularSeries,
                                onItemClick = onOpenContent,
                                onSeeAllClick = { onSeeAllCategory(ContentType.SERIES) }
                            )
                        }
                    }

                    if (data.latestAnime.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContentPosterRow(
                                title = "Latest Anime",
                                items = data.latestAnime,
                                onItemClick = onOpenContent,
                                onSeeAllClick = { onSeeAllCategory(ContentType.ANIME) }
                            )
                        }
                    }

                    if (data.recommended.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            ContentPosterRow(
                                title = "Recommended For You",
                                items = data.recommended,
                                onItemClick = onOpenContent
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            containerColor = MgSurfaceCard,
            contentColor = MgTextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Explore M.G STREAMING",
                    style = MaterialTheme.typography.titleLarge,
                    color = MgTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                MoreQuickActionItem(
                    icon = Icons.Default.Bookmark,
                    title = "My List & Watch History",
                    subtitle = "Saved titles and resume progress",
                    testTag = "more_mylist_item",
                    onClick = {
                        showMoreSheet = false
                        onMyListClick()
                    }
                )
                MoreQuickActionItem(
                    icon = Icons.Default.Person,
                    title = "Profile & Account",
                    subtitle = currentUser?.displayName ?: "Manage account or sign in",
                    testTag = "more_profile_item",
                    onClick = {
                        showMoreSheet = false
                        onProfileClick()
                    }
                )
                MoreQuickActionItem(
                    icon = Icons.Default.Notifications,
                    title = "Notification Center",
                    subtitle = if (unreadCount > 0) "$unreadCount unread updates" else "All caught up",
                    testTag = "more_notifications_item",
                    onClick = {
                        showMoreSheet = false
                        onNotificationsClick()
                    }
                )
                MoreQuickActionItem(
                    icon = Icons.Default.Settings,
                    title = "App Settings",
                    subtitle = "Playback, auto-play, and backend configuration",
                    testTag = "more_settings_item",
                    onClick = {
                        showMoreSheet = false
                        onSettingsClick()
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MoreQuickActionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .mgGlassSurface(shape = RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MgNeonPurple,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MgTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MgTextSecondary
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MgTextSecondary,
            modifier = Modifier.size(22.dp)
        )
    }
}
