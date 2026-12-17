package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.AppContainer
import com.example.domain.model.ContentType
import com.example.domain.model.DataSourceOrigin
import com.example.domain.model.Episode
import com.example.domain.model.MediaContent
import com.example.domain.model.WatchProgress
import com.example.ui.components.mgGlassSurface
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MovieDetailScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PostsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesAnimeDetailScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MgBlack
import com.example.ui.theme.MgGlassBorder
import com.example.ui.theme.MgNeonPurple
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgSurfaceCard
import com.example.ui.theme.MgTextMuted
import com.example.ui.theme.MgTextPrimary
import com.example.ui.viewmodel.AccountViewModel
import com.example.ui.viewmodel.CatalogViewModel
import com.example.ui.viewmodel.DetailViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.MgViewModelFactory
import com.example.ui.viewmodel.SearchViewModel
import com.example.data.community.PostsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

// --- Type-safe Navigation Routes ---
@Serializable data object HomeRoute
@Serializable data object MoviesRoute
@Serializable data object SeriesRoute
@Serializable data object AnimeRoute
@Serializable data object MyListRoute
@Serializable data object SearchRoute
@Serializable data object ProfileRoute
@Serializable data object AuthRoute
@Serializable data object NotificationsRoute
@Serializable data object SettingsRoute
@Serializable data object DownloadsRoute
@Serializable data object PostsRoute

@Serializable
data class MovieDetailRoute(
    val contentId: String,
    val originName: String
)

@Serializable
data class SeriesAnimeDetailRoute(
    val contentId: String,
    val contentTypeName: String,
    val originName: String
)

@Serializable
data class PlayerRoute(
    val contentId: String,
    val episodeId: String? = null
)

data class PlayerLaunchPayload(
    val content: MediaContent,
    val initialEpisode: Episode?,
    val episodeQueue: List<Episode>,
    val initialPositionMs: Long
)

object PlayerLaunchStore {
    var currentPayload: PlayerLaunchPayload? = null
}

private data class BottomNavTab(
    val label: String,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun MgStreamingAppShell(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val homeViewModel: HomeViewModel = viewModel(factory = MgViewModelFactory { HomeViewModel(container) })
    val accountViewModel: AccountViewModel = viewModel(factory = MgViewModelFactory { AccountViewModel(container) })
    val appSettings by accountViewModel.appSettings.collectAsStateWithLifecycle()

    val bottomTabs = remember {
        listOf(
            BottomNavTab("Home", HomeRoute, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            BottomNavTab("Saved", MyListRoute, Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "nav_mylist"),
            BottomNavTab("Downloads", DownloadsRoute, Icons.Filled.Download, Icons.Outlined.Download, "nav_downloads"),
            BottomNavTab("Posts", PostsRoute, Icons.Filled.Forum, Icons.Outlined.Forum, "nav_posts")
        )
    }

    val showBottomBar = currentDest?.let { dest ->
        dest.hasRoute(HomeRoute::class) ||
            dest.hasRoute(MoviesRoute::class) ||
            dest.hasRoute(SeriesRoute::class) ||
            dest.hasRoute(AnimeRoute::class) ||
            dest.hasRoute(MyListRoute::class) ||
            dest.hasRoute(PostsRoute::class)
    } ?: true

    fun navigateToContentDetail(content: MediaContent) {
        if (content.contentType == ContentType.MOVIE) {
            navController.navigate(MovieDetailRoute(content.id, content.origin.name))
        } else {
            navController.navigate(
                SeriesAnimeDetailRoute(
                    contentId = content.id,
                    contentTypeName = content.contentType.name,
                    originName = content.origin.name
                )
            )
        }
    }

    fun navigateToProgressDetail(progress: WatchProgress) {
        if (progress.contentType == ContentType.MOVIE) {
            navController.navigate(MovieDetailRoute(progress.contentId, progress.origin.name))
        } else {
            navController.navigate(
                SeriesAnimeDetailRoute(
                    contentId = progress.contentId,
                    contentTypeName = progress.contentType.name,
                    originName = progress.origin.name
                )
            )
        }
    }

    fun switchBottomTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MgBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                MgBottomNavigationBar(
                    tabs = bottomTabs,
                    isSelected = { tab ->
                        when (tab.route) {
                            is HomeRoute -> currentDest?.hasRoute(HomeRoute::class) == true
                            is MyListRoute -> currentDest?.hasRoute(MyListRoute::class) == true
                            is DownloadsRoute -> currentDest?.hasRoute(DownloadsRoute::class) == true
                            is PostsRoute -> currentDest?.hasRoute(PostsRoute::class) == true
                            else -> false
                        }
                    },
                    onTabClick = { tab -> switchBottomTab(tab.route) }
                )
            }
        },
        floatingActionButton = { if (showBottomBar) SupportFloatingButton() }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.fillMaxSize()
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    viewModel = homeViewModel,
                    onSearchClick = { navController.navigate(SearchRoute) },
                    onNotificationsClick = { navController.navigate(NotificationsRoute) },
                    onProfileClick = { navController.navigate(ProfileRoute) },
                    onMyListClick = { switchBottomTab(MyListRoute) },
                    onSettingsClick = { navController.navigate(SettingsRoute) },
                    onOpenContent = ::navigateToContentDetail,
                    onResumeProgress = ::navigateToProgressDetail,
                    onSeeAllCategory = { type ->
                        when (type) {
                            ContentType.MOVIE -> switchBottomTab(MoviesRoute)
                            ContentType.SERIES -> switchBottomTab(SeriesRoute)
                            ContentType.ANIME -> switchBottomTab(AnimeRoute)
                        }
                    },
                    bottomPadding = innerPadding
                )
            }

            composable<MoviesRoute> {
                val vm: CatalogViewModel = viewModel(
                    key = "catalog_movie",
                    factory = MgViewModelFactory { CatalogViewModel(container, ContentType.MOVIE) }
                )
                CatalogScreen(
                    viewModel = vm,
                    onOpenContent = ::navigateToContentDetail,
                    bottomPadding = innerPadding
                )
            }

            composable<SeriesRoute> {
                val vm: CatalogViewModel = viewModel(
                    key = "catalog_series",
                    factory = MgViewModelFactory { CatalogViewModel(container, ContentType.SERIES) }
                )
                CatalogScreen(
                    viewModel = vm,
                    onOpenContent = ::navigateToContentDetail,
                    bottomPadding = innerPadding
                )
            }

            composable<AnimeRoute> {
                val vm: CatalogViewModel = viewModel(
                    key = "catalog_anime",
                    factory = MgViewModelFactory { CatalogViewModel(container, ContentType.ANIME) }
                )
                CatalogScreen(
                    viewModel = vm,
                    onOpenContent = ::navigateToContentDetail,
                    bottomPadding = innerPadding
                )
            }

            composable<MyListRoute> {
                MyListScreen(
                    viewModel = accountViewModel,
                    onOpenContent = ::navigateToContentDetail,
                    onResumeProgress = ::navigateToProgressDetail,
                    onNavigateToAuth = { navController.navigate(AuthRoute) },
                    bottomPadding = innerPadding
                )
            }

            composable<DownloadsRoute> { DownloadsScreen(repository = container.downloads) }

            composable<PostsRoute> { PostsScreen(repository = container.postsRepository) }

            composable<SearchRoute> {
                val searchVm: SearchViewModel = viewModel(
                    factory = MgViewModelFactory { SearchViewModel(container) }
                )
                SearchScreen(
                    viewModel = searchVm,
                    onBackClick = { navController.popBackStack() },
                    onOpenContent = ::navigateToContentDetail
                )
            }

            composable<MovieDetailRoute> { entry ->
                val args = entry.toRoute<MovieDetailRoute>()
                val detailVm: DetailViewModel = viewModel(
                    key = "movie_${args.contentId}",
                    factory = MgViewModelFactory {
                        DetailViewModel(
                            container = container,
                            contentId = args.contentId,
                            contentType = ContentType.MOVIE,
                            origin = DataSourceOrigin.valueOf(args.originName)
                        )
                    }
                )
                MovieDetailScreen(
                    viewModel = detailVm,
                    autoPlayNextEnabled = appSettings.autoPlayNextEpisode,
                    onToggleAutoPlayNext = { enabled ->
                        accountViewModel.updateSettings { it.copy(autoPlayNextEpisode = enabled) }
                    },
                    onBackClick = { navController.popBackStack() },
                    onSettingsClick = { navController.navigate(SettingsRoute) },
                    onOpenDedicatedPlayer = { movie, resumePos ->
                        PlayerLaunchStore.currentPayload = PlayerLaunchPayload(
                            content = movie,
                            initialEpisode = null,
                            episodeQueue = emptyList(),
                            initialPositionMs = resumePos
                        )
                        navController.navigate(PlayerRoute(movie.id, null))
                    },
                    onOpenRelatedMovie = ::navigateToContentDetail,
                    onSeeAllMovies = { switchBottomTab(MoviesRoute) }
                )
            }

            composable<SeriesAnimeDetailRoute> { entry ->
                val args = entry.toRoute<SeriesAnimeDetailRoute>()
                val type = ContentType.valueOf(args.contentTypeName)
                val origin = DataSourceOrigin.valueOf(args.originName)
                val detailVm: DetailViewModel = viewModel(
                    key = "series_${args.contentId}",
                    factory = MgViewModelFactory {
                        DetailViewModel(
                            container = container,
                            contentId = args.contentId,
                            contentType = type,
                            origin = origin
                        )
                    }
                )
                SeriesAnimeDetailScreen(
                    viewModel = detailVm,
                    onBackClick = { navController.popBackStack() },
                    onSearchClick = { navController.navigate(SearchRoute) },
                    onSettingsClick = { navController.navigate(SettingsRoute) },
                    onPlayEpisode = { content, ep, queue, resumePos ->
                        PlayerLaunchStore.currentPayload = PlayerLaunchPayload(
                            content = content,
                            initialEpisode = ep,
                            episodeQueue = queue,
                            initialPositionMs = resumePos
                        )
                        navController.navigate(PlayerRoute(content.id, ep.id))
                    },
                    onOpenRelated = ::navigateToContentDetail
                )
            }

            composable<PlayerRoute> {
                val payload = PlayerLaunchStore.currentPayload
                if (payload != null) {
                    PlayerScreen(
                        content = payload.content,
                        initialEpisode = payload.initialEpisode,
                        episodeQueue = payload.episodeQueue,
                        initialPositionMs = payload.initialPositionMs,
                        autoPlayNextEnabled = appSettings.autoPlayNextEpisode,
                        defaultPlaybackSpeed = appSettings.preferredPlaybackSpeed,
                        subtitlesEnabled = appSettings.subtitlesEnabled,
                        vidriftServerEnabled = appSettings.vidriftServerEnabled,
                        onSaveProgress = { ep, pos, dur ->
                            CoroutineScope(Dispatchers.IO).launch {
                                container.streamingRepository.savePlaybackProgress(payload.content, ep, pos, dur)
                            }
                        },
                        onToggleAutoPlayNext = { enabled ->
                            accountViewModel.updateSettings { it.copy(autoPlayNextEpisode = enabled) }
                        },
                        downloadRepository = container.downloads,
                        communityRepository = container.communityRepository,
                        onBackClick = { navController.popBackStack() }
                    )
                }
            }

            composable<ProfileRoute> {
                ProfileScreen(
                    viewModel = accountViewModel,
                    onBackClick = { navController.popBackStack() },
                    onOpenAuth = { navController.navigate(AuthRoute) },
                    onOpenNotifications = { navController.navigate(NotificationsRoute) },
                    onOpenSettings = { navController.navigate(SettingsRoute) }
                )
            }

            composable<AuthRoute> {
                AuthScreen(
                    viewModel = accountViewModel,
                    onBackClick = { navController.popBackStack() },
                    onAuthSuccess = { navController.popBackStack() }
                )
            }

            composable<NotificationsRoute> {
                NotificationsScreen(
                    viewModel = accountViewModel,
                    onBackClick = { navController.popBackStack() },
                    onNotificationTarget = { notif ->
                        val cid = notif.targetContentId
                        val type = notif.targetContentType
                        if (cid != null && type != null) {
                            val origin = when {
                                cid.startsWith("cinepulse_") -> DataSourceOrigin.CINEPULSE
                                type == ContentType.ANIME -> DataSourceOrigin.ANILIST
                                else -> DataSourceOrigin.TMDB
                            }
                            if (type == ContentType.MOVIE) {
                                navController.navigate(MovieDetailRoute(cid, origin.name))
                            } else {
                                navController.navigate(SeriesAnimeDetailRoute(cid, type.name, origin.name))
                            }
                        }
                    }
                )
            }

            composable<SettingsRoute> {
                SettingsScreen(
                    viewModel = accountViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun MgBottomNavigationBar(
    tabs: List<BottomNavTab>,
    isSelected: (BottomNavTab) -> Boolean,
    onTabClick: (BottomNavTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xF2161420), RoundedCornerShape(26.dp))
                .border(1.2.dp, Color(0xFF51495F), RoundedCornerShape(26.dp))
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = isSelected(tab)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onTabClick(tab) }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag(tab.testTag)
                ) {
                    Box(
                        modifier = Modifier
                            .then(
                                if (selected) Modifier
                                    .background(Color(0xFF3B2635), RoundedCornerShape(50))
                                    .border(1.dp, Color(0xFFB84A68), RoundedCornerShape(50))
                                else Modifier
                            )
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (selected) MgNeonRed else MgTextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MgTextPrimary else MgTextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportFloatingButton() {
    val context = LocalContext.current
    FloatingActionButton(
        onClick = {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:hridoysrm2006@gmail.com?subject=MovieGhor%20Support")
            }
            runCatching { context.startActivity(intent) }
        },
        containerColor = Color(0xFF342B42),
        contentColor = Color.White
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
            Icon(Icons.Default.SupportAgent, contentDescription = "Support")
            Spacer(Modifier.size(6.dp))
            Text("Support", fontWeight = FontWeight.SemiBold)
        }
    }
}
