package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ContentType
import com.example.domain.model.MediaContent
import com.example.ui.components.ContentPosterCard
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.GlassStateCard
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.components.ShimmerLoadingGrid
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import com.example.ui.viewmodel.CatalogViewModel

@Composable
fun CatalogScreen(
    viewModel: CatalogViewModel,
    onOpenContent: (MediaContent) -> Unit,
    bottomPadding: PaddingValues
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val genres = when (viewModel.contentType) {
        ContentType.ANIME -> listOf("Action", "Adventure", "Fantasy", "Sci-Fi", "Drama", "Romance", "Thriller", "Mystery", "Comedy")
        else -> listOf("Action", "Adventure", "Sci-Fi", "Thriller", "Drama", "Fantasy", "Horror", "Mystery", "Comedy", "Romance")
    }

    MgAtmosphericBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = when (viewModel.contentType) {
                        ContentType.MOVIE -> "Movies"
                        ContentType.SERIES -> "TV Series"
                        ContentType.ANIME -> "Anime"
                    },
                    style = MaterialTheme.typography.displayMedium,
                    color = MgTextPrimary
                )
                Text(
                    text = when (viewModel.contentType) {
                        ContentType.MOVIE -> "Blockbusters, neo-noir thrillers & cinema releases"
                        ContentType.SERIES -> "Binge-worthy multi-season originals & drama"
                        ContentType.ANIME -> "Live AniList seasonal hits, shonen & classics"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MgTextSecondary
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    GlassFilterChip(
                        label = "All",
                        selected = uiState.selectedGenre == null,
                        onClick = { viewModel.selectGenre(null) }
                    )
                }
                items(genres) { genre ->
                    GlassFilterChip(
                        label = genre,
                        selected = uiState.selectedGenre == genre,
                        onClick = { viewModel.selectGenre(genre) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                uiState.isLoading -> ShimmerLoadingGrid()
                uiState.errorMessage != null -> {
                    GlassStateCard(
                        title = "Unable to Load ${viewModel.contentType.label}",
                        message = uiState.errorMessage!!,
                        actionLabel = "Retry",
                        onActionClick = { viewModel.loadFirstPage() },
                        isError = true
                    )
                }
                uiState.items.isEmpty() -> {
                    val hint = if (viewModel.contentType != ContentType.ANIME) {
                        "Configure CINEPULSE_API_KEY in your local .env file to populate ${viewModel.contentType.label} catalog."
                    } else {
                        "No anime titles matched this filter."
                    }
                    GlassStateCard(
                        title = "No ${viewModel.contentType.label} Found",
                        message = hint,
                        actionLabel = "Reload",
                        onActionClick = { viewModel.loadFirstPage() }
                    )
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = bottomPadding.calculateBottomPadding() + 20.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(uiState.items, key = { _, item -> item.id }) { index, item ->
                            if (index >= uiState.items.size - 4 && !uiState.isLoadingMore && !uiState.endReached) {
                                LaunchedEffect(index) {
                                    viewModel.loadNextPage()
                                }
                            }
                            ContentPosterCard(
                                content = item,
                                onClick = { onOpenContent(item) }
                            )
                        }
                        if (uiState.isLoadingMore) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = MgNeonRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
