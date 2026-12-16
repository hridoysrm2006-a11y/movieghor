package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Login
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.MediaContent
import com.example.domain.model.WatchProgress
import com.example.ui.components.ContentPosterCard
import com.example.ui.components.GlassFilterChip
import com.example.ui.components.GlassStateCard
import com.example.ui.components.MgAtmosphericBackground
import com.example.ui.components.mgGlassSurface
import com.example.ui.theme.MgGlassBorder
import com.example.ui.theme.MgNeonPurple
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgSurfaceCard
import com.example.ui.theme.MgSurfaceGlass
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import com.example.ui.viewmodel.AccountViewModel

@Composable
fun MyListScreen(
    viewModel: AccountViewModel,
    onOpenContent: (MediaContent) -> Unit,
    onResumeProgress: (WatchProgress) -> Unit,
    onNavigateToAuth: () -> Unit,
    bottomPadding: PaddingValues
) {
    val myList by viewModel.myList.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }

    MgAtmosphericBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "My Library",
                    style = MaterialTheme.typography.displayMedium,
                    color = MgTextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassFilterChip(
                        label = "My List (${myList.size})",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.testTag("tab_my_list")
                    )
                    GlassFilterChip(
                        label = "Watch History (${watchHistory.size})",
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("tab_watch_history")
                    )
                }
            }

            if (currentUser?.isGuest != false) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .mgGlassSurface(shape = RoundedCornerShape(18.dp), accentRed = true)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Guest Mode Active", style = MaterialTheme.typography.titleSmall, color = MgTextPrimary)
                        Text(
                            "Sign in to sync your watchlist & progress across devices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MgTextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onNavigateToAuth,
                        colors = ButtonDefaults.buttonColors(containerColor = MgNeonRed)
                    ) {
                        Icon(Icons.Default.Login, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sign In")
                    }
                }
            }

            if (selectedTab == 0) {
                if (myList.isEmpty()) {
                    GlassStateCard(
                        title = "Your List Is Empty",
                        message = "Tap + My List on any movie, series, or anime to save it here."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = bottomPadding.calculateBottomPadding() + 20.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(myList, key = { it.id }) { item ->
                            ContentPosterCard(
                                content = item,
                                onClick = { onOpenContent(item) }
                            )
                        }
                    }
                }
            } else {
                if (watchHistory.isEmpty()) {
                    GlassStateCard(
                        title = "No Watch History Yet",
                        message = "Titles and episodes you watch will appear here with resume progress."
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { viewModel.clearWatchHistory() }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MgNeonRed)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear History", color = MgNeonRed)
                        }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = bottomPadding.calculateBottomPadding() + 20.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(watchHistory, key = { "${it.contentId}_${it.episodeId.orEmpty()}" }) { progress ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mgGlassSurface(shape = RoundedCornerShape(18.dp))
                                    .clickable { onResumeProgress(progress) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = progress.backdropUrl ?: progress.posterUrl,
                                    contentDescription = progress.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(68.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = progress.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MgTextPrimary,
                                        maxLines = 1
                                    )
                                    val sub = if (progress.seasonNumber != null && progress.episodeNumber != null) {
                                        "Season ${progress.seasonNumber} • Ep ${progress.episodeNumber}"
                                    } else {
                                        progress.contentType.label
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MgTextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White.copy(alpha = 0.15f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(progress.progressFraction)
                                                .height(4.dp)
                                                .background(Brush.horizontalGradient(listOf(MgNeonRed, MgNeonPurple)))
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
