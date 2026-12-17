package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ContentType
import com.example.domain.model.MediaContent
import com.example.ui.components.ContentPosterCard
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.GlassStateCard
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.components.ShimmerLoadingGrid
import com.example.ui.components.mgGlassSurface
import com.example.ui.theme.MgElectricViolet
import com.example.ui.theme.MgGlassBorder
import com.example.ui.theme.MgNeonPurple
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgSurfaceCard
import com.example.ui.theme.MgSurfaceElevated
import com.example.ui.theme.MgTextMuted
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import com.example.ui.viewmodel.SearchViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBackClick: () -> Unit,
    onOpenContent: (MediaContent) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val genres = listOf("Action", "Adventure", "Fantasy", "Sci-Fi", "Thriller", "Drama", "Romance", "Comedy")

    MgAtmosphericBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Search Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("search_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MgTextPrimary
                    )
                }
                OutlinedTextField(
                    value = uiState.query,
                    onValueChange = { viewModel.onQueryChange(it) },
                    placeholder = { Text("Search movies, series, anime...", color = MgTextMuted) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MgNeonRed) },
                    trailingIcon = {
                        if (uiState.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = MgTextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.executeSearchNow() }),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MgNeonRed,
                        unfocusedBorderColor = MgGlassBorder,
                        focusedContainerColor = MgSurfaceElevated.copy(alpha = 0.6f),
                        unfocusedContainerColor = MgSurfaceCard.copy(alpha = 0.5f),
                        focusedTextColor = MgTextPrimary,
                        unfocusedTextColor = MgTextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_input_field")
                )
            }

            // Live title autocomplete suggestions
            if (uiState.showSuggestions && uiState.query.trim().length >= 2 && !uiState.isSearching && uiState.results.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .mgGlassSurface(shape = RoundedCornerShape(16.dp))
                        .padding(vertical = 6.dp)
                ) {
                    uiState.results.take(6).forEach { suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.applySuggestion(suggestion.title) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = MgTextSecondary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = suggestion.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MgTextPrimary
                                )
                                Text(
                                    text = suggestion.contentType.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MgTextMuted
                                )
                            }
                        }
                    }
                }
            }

            // Content Type Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    GlassFilterChip(
                        label = "All",
                        selected = uiState.selectedType == null,
                        onClick = { viewModel.selectType(null) }
                    )
                }
                items(ContentType.entries) { type ->
                    GlassFilterChip(
                        label = type.label,
                        selected = uiState.selectedType == type,
                        onClick = { viewModel.selectType(type) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Genre Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                uiState.isSearching -> ShimmerLoadingGrid()
                uiState.errorMessage != null -> {
                    GlassStateCard(
                        title = "Search Error",
                        message = uiState.errorMessage!!,
                        actionLabel = "Retry",
                        onActionClick = { viewModel.executeSearchNow() },
                        isError = true
                    )
                }
                uiState.hasSearched && uiState.results.isEmpty() -> {
                    GlassStateCard(
                        title = "No Matches Found",
                        message = "Try another title, switch content type, or clear genre filters."
                    )
                }
                uiState.hasSearched && !uiState.showSuggestions -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(uiState.results, key = { it.id }) { item ->
                            ContentPosterCard(
                                content = item,
                                onClick = { onOpenContent(item) }
                            )
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (recentSearches.isNotEmpty()) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Recent Searches",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MgTextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { viewModel.clearRecents() }) {
                                        Text("Clear All", color = MgElectricViolet)
                                    }
                                }
                                recentSearches.forEach { query ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                            .mgGlassSurface(shape = RoundedCornerShape(14.dp))
                                            .clickable { viewModel.applySuggestion(query) }
                                            .padding(vertical = 6.dp, horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.History, contentDescription = null, tint = MgTextSecondary)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = query,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MgTextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { viewModel.deleteRecent(query) }) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = MgTextMuted)
                                        }
                                    }
                                }
                            }
                        }

                        Column {
                            Text(
                                text = "Trending Searches",
                                style = MaterialTheme.typography.titleMedium,
                                color = MgTextPrimary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                viewModel.suggestions.forEach { suggestion ->
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MgTextPrimary,
                                        modifier = Modifier
                                            .mgGlassSurface(shape = RoundedCornerShape(50))
                                            .clickable { viewModel.applySuggestion(suggestion) }
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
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
