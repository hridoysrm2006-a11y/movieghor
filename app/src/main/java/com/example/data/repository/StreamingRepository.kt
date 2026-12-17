package com.example.data.repository

import com.example.data.local.CachedContentEntity
import com.example.data.local.LocalNotificationEntity
import com.example.data.local.MgDao
import com.example.data.local.MyListEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.RecentSearchEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.remote.ApiConfig
import com.example.data.remote.anilist.AniListApiService
import com.example.data.remote.anilist.AniListGraphQlRequest
import com.example.data.remote.anilist.AniListMedia
import com.example.data.remote.anilist.AniListQueries
import com.example.data.remote.tmdb.TmdbApiService
import com.example.data.remote.tmdb.TmdbMediaDto
import com.example.data.remote.cinepulse.CinePulseApiService
import com.example.data.remote.cinepulse.CinePulseJsonMapper
import com.example.domain.model.AppNotification
import com.example.domain.model.AppSettings
import com.example.domain.model.ContentType
import com.example.domain.model.DataSourceOrigin
import com.example.domain.model.Episode
import com.example.domain.model.HeroBanner
import com.example.domain.model.MediaContent
import com.example.domain.model.Season
import com.example.domain.model.WatchProgress
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.concurrent.ConcurrentHashMap

data class HomeFeedData(
    val heroBanners: List<HeroBanner>,
    val trendingMovies: List<MediaContent>,
    val popularMovies: List<MediaContent>,
    val latestMovies: List<MediaContent>,
    val popularSeries: List<MediaContent>,
    val latestAnime: List<MediaContent>,
    val recommended: List<MediaContent>,
    val notices: List<String> = emptyList()
)

data class ContentDetailBundle(
    val content: MediaContent,
    val seasons: List<Season> = emptyList(),
    val episodesBySeason: Map<Int, List<Episode>> = emptyMap(),
    val related: List<MediaContent> = emptyList()
)

class StreamingRepository(
    private val dao: MgDao,
    private val preferencesManager: PreferencesManager,
    private val tmdbApi: TmdbApiService,
    private val aniListApi: AniListApiService,
    private val cinePulseApi: CinePulseApiService
) {

    private var tmdbMovieGenres: Map<Int, String> = defaultTmdbGenres
    private var tmdbTvGenres: Map<Int, String> = defaultTmdbGenres

    /** Keeps the heavy `/details` payload (episodes + sources) for the open title. */
    private val cinePulseDetailCache = ConcurrentHashMap<String, ContentDetailBundle>()

    val watchHistoryFlow: Flow<List<WatchProgress>> = dao.observeWatchHistory().map { list ->
        list.map { it.toDomain() }
    }

    val myListFlow: Flow<List<MediaContent>> = dao.observeMyList().map { list ->
        list.map { it.toDomain() }
    }

    val recentSearchesFlow: Flow<List<String>> = dao.observeRecentSearches().map { list ->
        list.map { it.query }
    }

    val notificationsFlow: Flow<List<AppNotification>> = dao.observeNotifications().map { list ->
        list.map {
            AppNotification(
                id = it.id,
                title = it.title,
                body = it.body,
                createdAt = it.createdAt,
                isRead = it.isRead,
                targetContentId = it.targetContentId,
                targetContentType = it.targetContentType?.let { raw -> ContentType.fromRaw(raw) }
            )
        }
    }

    val appSettingsFlow: Flow<AppSettings> = preferencesManager.appSettingsFlow

    fun observeIsInMyList(contentId: String): Flow<Boolean> = dao.observeIsInMyList(contentId)

    private suspend fun loadLegacyHomeFeed(): HomeFeedData = coroutineScope {
        val notices = mutableListOf<String>()

        val tmdbGenresDeferred = async { ensureTmdbGenresLoaded() }
        val animeDeferred = async { fetchAniListBrowse(sort = listOf("TRENDING_DESC", "POPULARITY_DESC"), page = 1, perPage = 16) }
        val animeLatestDeferred = async { fetchAniListBrowse(sort = listOf("START_DATE_DESC", "TRENDING_DESC"), page = 1, perPage = 16) }

        tmdbGenresDeferred.await()

        val trendingMoviesDeferred = async {
            if (ApiConfig.isTmdbConfigured) {
                runCatching {
                    tmdbApi.getTrendingMovies(ApiConfig.tmdbApiKey).results.map {
                        it.toDomain(ContentType.MOVIE, tmdbMovieGenres)
                    }
                }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
        }
        val popularMoviesDeferred = async {
            if (ApiConfig.isTmdbConfigured) {
                runCatching {
                    tmdbApi.getPopularMovies(ApiConfig.tmdbApiKey).results.map {
                        it.toDomain(ContentType.MOVIE, tmdbMovieGenres)
                    }
                }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
        }
        val latestMoviesDeferred = async {
            if (ApiConfig.isTmdbConfigured) {
                runCatching {
                    tmdbApi.getLatestMovies(ApiConfig.tmdbApiKey).results.map {
                        it.toDomain(ContentType.MOVIE, tmdbMovieGenres)
                    }
                }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
        }
        val popularSeriesDeferred = async {
            if (ApiConfig.isTmdbConfigured) {
                runCatching {
                    tmdbApi.getPopularSeries(ApiConfig.tmdbApiKey).results.map {
                        it.toDomain(ContentType.SERIES, tmdbTvGenres)
                    }
                }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
        }

        val trendingMovies = trendingMoviesDeferred.await()
            .distinctBy { it.id }
        val popularMovies = popularMoviesDeferred.await().ifEmpty { trendingMovies }
        val latestMovies = latestMoviesDeferred.await().ifEmpty { trendingMovies.reversed() }
        val popularSeries = popularSeriesDeferred.await()
            .distinctBy { it.id }
        val trendingAnime = animeDeferred.await()
        val latestAnime = animeLatestDeferred.await()
            .distinctBy { it.id }

        if (!ApiConfig.isTmdbConfigured) {
            notices += "TMDB API key not set in Secrets — displaying live AniList catalog."
        }

        val heroCandidates = buildList {
            addAll(trendingMovies.take(3))
            addAll(popularSeries.take(2))
            addAll(trendingAnime.take(3))
        }.distinctBy { it.id }.take(6)

        val heroBanners = heroCandidates.mapIndexed { idx, item ->
            HeroBanner(
                id = "banner_${item.id}",
                content = item,
                tagline = item.genres.take(3).joinToString(" • ").ifBlank { item.contentType.label },
                badgeText = if (idx == 0) "PREMIERE" else item.contentType.label.uppercase()
            )
        }

        val recommended = (trendingAnime.take(6) + popularSeries.take(5) + popularMovies.take(5))
            .distinctBy { it.id }

        // Cache locally for offline resilience
        val toCache = (heroCandidates + trendingMovies.take(10) + popularSeries.take(10) + latestAnime.take(10))
            .distinctBy { it.id }
            .map { it.toEntity("home") }
        if (toCache.isNotEmpty()) {
            dao.upsertCachedContents(toCache)
        }

        HomeFeedData(
            heroBanners = heroBanners,
            trendingMovies = trendingMovies,
            popularMovies = popularMovies,
            latestMovies = latestMovies,
            popularSeries = popularSeries,
            latestAnime = latestAnime,
            recommended = recommended,
            notices = notices
        )
    }


    suspend fun loadHomeFeed(): HomeFeedData {
        if (!ApiConfig.isCinePulseConfigured) return loadLegacyHomeFeed()
        val items = runCatching {
            CinePulseJsonMapper.mediaList(
                cinePulseApi.home(ApiConfig.cinePulseApiKey, source = "all", lang = "en").string()
            )
        }.getOrElse { emptyList() }
        if (items.isEmpty()) return loadCachedHomeFeed() ?: loadLegacyHomeFeed()
        val movies = items.filter { it.contentType == ContentType.MOVIE }
        val series = items.filter { it.contentType == ContentType.SERIES }
        val anime = items.filter { it.contentType == ContentType.ANIME }
        val hero = (series.take(2) + anime.take(2) + movies.take(2))
            .filter { !it.posterUrl.isNullOrBlank() || !it.backdropUrl.isNullOrBlank() }
            .distinctBy { it.id }
            .ifEmpty { items.take(6) }
            .take(6)
        val cached = items.take(120).map { it.toEntity("cinepulse_home") }
        if (cached.isNotEmpty()) dao.upsertCachedContents(cached)
        return HomeFeedData(
            heroBanners = hero.mapIndexed { index, media ->
                HeroBanner(
                    id = "banner_${media.id}",
                    content = media,
                    tagline = media.genres.take(3).joinToString(" • ").ifBlank { media.contentType.label },
                    badgeText = if (index == 0) "TRENDING" else media.contentType.label.uppercase()
                )
            },
            trendingMovies = movies.take(20),
            popularMovies = movies.drop(20).ifEmpty { movies.take(20) },
            latestMovies = movies.takeLast(20).ifEmpty { movies },
            popularSeries = series.take(24),
            latestAnime = anime.take(24),
            recommended = (anime.take(8) + series.take(8) + movies.take(8)).distinctBy { it.id },
            notices = listOf("Powered by CinePulse · MovieBox + MovieLinkBD")
        )
    }

    /** Used when the provider is reachable but returns nothing (offline, quota, trial expiry). */
    private suspend fun loadCachedHomeFeed(): HomeFeedData? {
        val cached = dao.getRecentCachedContents(120).map { it.toDomain() }
        if (cached.isEmpty()) return null
        val movies = cached.filter { it.contentType == ContentType.MOVIE }
        val series = cached.filter { it.contentType == ContentType.SERIES }
        val anime = cached.filter { it.contentType == ContentType.ANIME }
        val hero = (series.take(2) + anime.take(2) + movies.take(2)).distinctBy { it.id }.take(6)
        return HomeFeedData(
            heroBanners = hero.mapIndexed { index, media ->
                HeroBanner(
                    id = "banner_${media.id}",
                    content = media,
                    tagline = media.genres.take(3).joinToString(" • ").ifBlank { media.contentType.label },
                    badgeText = if (index == 0) "OFFLINE" else media.contentType.label.uppercase()
                )
            },
            trendingMovies = movies.take(20),
            popularMovies = movies.drop(20).ifEmpty { movies.take(20) },
            latestMovies = movies.takeLast(20).ifEmpty { movies },
            popularSeries = series.take(24),
            latestAnime = anime.take(24),
            recommended = (anime.take(8) + series.take(8) + movies.take(8)).distinctBy { it.id },
            notices = listOf("Showing offline catalog — CinePulse could not be reached.")
        )
    }

    private suspend fun loadLegacyCatalogPage(
        type: ContentType,
        genreFilter: String? = null,
        page: Int = 1
    ): List<MediaContent> {
        val remoteItems = when (type) {
            ContentType.MOVIE -> {
                if (!ApiConfig.isTmdbConfigured) emptyList()
                else {
                    ensureTmdbGenresLoaded()
                    val genreId = genreFilter?.let { name ->
                        tmdbMovieGenres.entries.firstOrNull { it.value.equals(name, ignoreCase = true) }?.key
                    }
                    runCatching {
                        tmdbApi.discoverMovies(ApiConfig.tmdbApiKey, genreId = genreId, page = page).results
                            .map { it.toDomain(ContentType.MOVIE, tmdbMovieGenres) }
                    }.getOrElse { emptyList() }
                }
            }
            ContentType.SERIES -> {
                if (!ApiConfig.isTmdbConfigured) emptyList()
                else {
                    ensureTmdbGenresLoaded()
                    val genreId = genreFilter?.let { name ->
                        tmdbTvGenres.entries.firstOrNull { it.value.equals(name, ignoreCase = true) }?.key
                    }
                    runCatching {
                        tmdbApi.discoverSeries(ApiConfig.tmdbApiKey, genreId = genreId, page = page).results
                            .map { it.toDomain(ContentType.SERIES, tmdbTvGenres) }
                    }.getOrElse { emptyList() }
                }
            }
            ContentType.ANIME -> {
                fetchAniListBrowse(
                    sort = listOf("TRENDING_DESC", "POPULARITY_DESC"),
                    genre = genreFilter,
                    page = page,
                    perPage = 24
                )
            }
        }

        val combined = remoteItems.distinctBy { it.id }
        if (combined.isNotEmpty() && page == 1) {
            dao.upsertCachedContents(combined.map { it.toEntity(type.name) })
        }
        return combined
    }


    suspend fun loadCatalogPage(type: ContentType, genreFilter: String? = null, page: Int = 1): List<MediaContent> {
        if (!ApiConfig.isCinePulseConfigured) return loadLegacyCatalogPage(type, genreFilter, page)
        val category = when (type) { ContentType.MOVIE -> "/movies"; ContentType.SERIES -> "/series"; ContentType.ANIME -> "/anime" }
        val response = runCatching {
            if (!genreFilter.isNullOrBlank()) cinePulseApi.filter(ApiConfig.cinePulseApiKey, category = when(type) { ContentType.MOVIE -> "movies"; ContentType.SERIES -> "series"; ContentType.ANIME -> "anime" }, genre = genreFilter)
            else cinePulseApi.catalog(ApiConfig.cinePulseApiKey, category = category, page = page, source = "all")
        }.getOrNull() ?: return loadLegacyCatalogPage(type, genreFilter, page)
        val list = CinePulseJsonMapper.mediaList(response.string(), type)
        if (list.isNotEmpty() && page == 1) dao.upsertCachedContents(list.map { it.toEntity("${type.name}_cinepulse") })
        return list.ifEmpty { loadLegacyCatalogPage(type, genreFilter, page) }
    }

    private suspend fun legacySearch(
        query: String,
        typeFilter: ContentType? = null,
        genreFilter: String? = null
    ): List<MediaContent> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.isNotBlank()) {
            dao.upsertRecentSearch(RecentSearchEntity(query = trimmed))
        }

        val tmdbTask = async {
            if (!ApiConfig.isTmdbConfigured || trimmed.isBlank() || typeFilter == ContentType.ANIME) {
                emptyList()
            } else {
                ensureTmdbGenresLoaded()
                runCatching {
                    tmdbApi.searchMulti(ApiConfig.tmdbApiKey, trimmed).results.mapNotNull { dto ->
                        when (dto.mediaType) {
                            "movie" -> if (typeFilter == null || typeFilter == ContentType.MOVIE) {
                                dto.toDomain(ContentType.MOVIE, tmdbMovieGenres)
                            } else null
                            "tv" -> if (typeFilter == null || typeFilter == ContentType.SERIES) {
                                dto.toDomain(ContentType.SERIES, tmdbTvGenres)
                            } else null
                            else -> null
                        }
                    }.filter { item ->
                        genreFilter.isNullOrBlank() || item.genres.any { it.equals(genreFilter, ignoreCase = true) }
                    }
                }.getOrElse { emptyList() }
            }
        }

        val aniListTask = async {
            if (typeFilter == ContentType.MOVIE || typeFilter == ContentType.SERIES) {
                emptyList()
            } else {
                fetchAniListBrowse(
                    sort = listOf("SEARCH_MATCH", "POPULARITY_DESC"),
                    genre = genreFilter,
                    search = trimmed.ifBlank { null },
                    page = 1,
                    perPage = 20
                )
            }
        }

        (tmdbTask.await() + aniListTask.await()).distinctBy { it.id }
    }


    suspend fun search(query: String, typeFilter: ContentType? = null, genreFilter: String? = null): List<MediaContent> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return emptyList()
        dao.upsertRecentSearch(RecentSearchEntity(query = trimmed))
        if (!ApiConfig.isCinePulseConfigured) return legacySearch(trimmed, typeFilter, genreFilter)
        val response = runCatching { cinePulseApi.search(ApiConfig.cinePulseApiKey, trimmed, page = 1, source = "all") }.getOrNull()
            ?: return legacySearch(trimmed, typeFilter, genreFilter)
        val parsed = CinePulseJsonMapper.mediaList(response.string()).filter { item ->
            (typeFilter == null || item.contentType == typeFilter) &&
                (genreFilter.isNullOrBlank() || item.genres.any { it.equals(genreFilter, true) })
        }
        if (parsed.isNotEmpty()) dao.upsertCachedContents(parsed.map { it.toEntity("search_cinepulse") })
        return parsed.ifEmpty { legacySearch(trimmed, typeFilter, genreFilter) }
    }

    suspend fun loadContentDetail(
        contentId: String,
        contentType: ContentType,
        origin: DataSourceOrigin
    ): ContentDetailBundle? = coroutineScope {

        when (origin) {
            DataSourceOrigin.TMDB -> {
                val tmdbId = contentId.removePrefix("tmdb_movie_").removePrefix("tmdb_tv_").toIntOrNull()
                    ?: return@coroutineScope dao.getCachedContent(contentId)?.toDomain()?.let { ContentDetailBundle(it) }
                if (!ApiConfig.isTmdbConfigured) {
                    return@coroutineScope dao.getCachedContent(contentId)?.toDomain()?.let { ContentDetailBundle(it) }
                }

                if (contentType == ContentType.MOVIE) {
                    val detail = runCatching { tmdbApi.getMovieDetail(tmdbId, ApiConfig.tmdbApiKey) }.getOrNull()
                        ?: return@coroutineScope dao.getCachedContent(contentId)?.toDomain()?.let { ContentDetailBundle(it) }
                    val media = MediaContent(
                        id = contentId,
                        title = detail.title,
                        overview = detail.overview.orEmpty(),
                        posterUrl = ApiConfig.tmdbPosterUrl(detail.posterPath),
                        backdropUrl = ApiConfig.tmdbBackdropUrl(detail.backdropPath) ?: ApiConfig.tmdbPosterUrl(detail.posterPath),
                        rating = detail.voteAverage,
                        releaseYear = detail.releaseDate?.take(4)?.toIntOrNull(),
                        runtimeMinutes = detail.runtime,
                        genres = detail.genres.map { it.name },
                        contentType = ContentType.MOVIE,
                        origin = DataSourceOrigin.TMDB,
                        externalTmdbId = detail.id,
                        status = detail.status,
                    )
                    val related = detail.recommendations?.results.orEmpty()
                        .map { it.toDomain(ContentType.MOVIE, tmdbMovieGenres) }
                    val playableMedia = media.copy(
                        videoSources = fetchCinePulseSources(media.title, media.id, 1, 1)
                    )
                    ContentDetailBundle(content = playableMedia, related = related)
                } else {
                    val detail = runCatching { tmdbApi.getTvDetail(tmdbId, ApiConfig.tmdbApiKey) }.getOrNull()
                        ?: return@coroutineScope dao.getCachedContent(contentId)?.toDomain()?.let { ContentDetailBundle(it) }
                    val media = MediaContent(
                        id = contentId,
                        title = detail.name,
                        overview = detail.overview.orEmpty(),
                        posterUrl = ApiConfig.tmdbPosterUrl(detail.posterPath),
                        backdropUrl = ApiConfig.tmdbBackdropUrl(detail.backdropPath) ?: ApiConfig.tmdbPosterUrl(detail.posterPath),
                        rating = detail.voteAverage,
                        releaseYear = detail.firstAirDate?.take(4)?.toIntOrNull(),
                        runtimeMinutes = detail.episodeRunTime.firstOrNull(),
                        genres = detail.genres.map { it.name },
                        contentType = ContentType.SERIES,
                        origin = DataSourceOrigin.TMDB,
                        externalTmdbId = detail.id,
                        seasonsCount = detail.numberOfSeasons.coerceAtLeast(1),
                        episodesCount = detail.numberOfEpisodes,
                        status = detail.status,
                    )
                    val seasons = detail.seasons.filter { it.seasonNumber > 0 }.map { s ->
                        Season(
                            id = "${contentId}_s${s.seasonNumber}",
                            contentId = contentId,
                            seasonNumber = s.seasonNumber,
                            title = s.name.ifBlank { "Season ${s.seasonNumber}" },
                            overview = s.overview.orEmpty(),
                            posterUrl = ApiConfig.tmdbPosterUrl(s.posterPath),
                            episodeCount = s.episodeCount
                        )
                    }.ifEmpty {
                        listOf(Season("${contentId}_s1", contentId, 1, "Season 1", "", media.posterUrl, detail.numberOfEpisodes ?: 0))
                    }

                    val firstSeasonNum = seasons.first().seasonNumber
                    val firstSeasonEpisodes = loadTmdbSeasonEpisodes(contentId, tmdbId, firstSeasonNum, media.title)
                    val related = detail.recommendations?.results.orEmpty()
                        .map { it.toDomain(ContentType.SERIES, tmdbTvGenres) }
                    ContentDetailBundle(
                        content = media,
                        seasons = seasons,
                        episodesBySeason = mapOf(firstSeasonNum to firstSeasonEpisodes),
                        related = related
                    )
                }
            }
            DataSourceOrigin.CINEPULSE -> {
                val cached = dao.getCachedContent(contentId)?.toDomain()
                val providerSource = cinePulseProviderSource(contentId)
                val rawTitle = cached?.title ?: contentId.removePrefix("cinepulse_").replace('_', ' ')
                val lookupTitle = cleanCinePulseLookupTitle(rawTitle).ifBlank { rawTitle }
                val detailBody = runCatching {
                    cinePulseApi.details(
                        ApiConfig.cinePulseApiKey,
                        title = lookupTitle,
                        source = providerSource
                    ).string()
                }.getOrNull()

                val parsed = detailBody?.let {
                    CinePulseJsonMapper.detail(it, contentId, contentType)
                }
                if (parsed != null) {
                    val bundle = ContentDetailBundle(
                        content = parsed.media,
                        seasons = parsed.seasons,
                        episodesBySeason = parsed.episodesBySeason
                    )
                    cinePulseDetailCache[contentId] = bundle
                    dao.upsertCachedContents(listOf(parsed.media.toEntity("cinepulse_detail")))
                    bundle
                } else {
                    // Provider did not resolve the title: still open from cache instead of failing.
                    val fallback = cached ?: return@coroutineScope null
                    val streams = if (contentType == ContentType.MOVIE) {
                        fetchCinePulseSources(
                            rawTitle, contentId, 1, 1,
                            source = providerSource
                        )
                    } else {
                        emptyList()
                    }
                    ContentDetailBundle(content = fallback.copy(videoSources = streams))
                }
            }
            DataSourceOrigin.ANILIST -> {
                val aniId = contentId.removePrefix("anilist_").toIntOrNull()
                    ?: return@coroutineScope dao.getCachedContent(contentId)?.toDomain()?.let { ContentDetailBundle(it) }
                val detail = runCatching {
                    aniListApi.query(
                        AniListGraphQlRequest(
                            query = AniListQueries.ANIME_DETAIL,
                            variables = mapOf("id" to aniId)
                        )
                    ).data?.Media
                }.getOrNull() ?: return@coroutineScope dao.getCachedContent(contentId)?.toDomain()?.let { ContentDetailBundle(it) }

                val cleanOverview = detail.description
                    .orEmpty()
                    .replace(Regex("<[^>]*>"), "")
                    .replace("&quot;", "\"")
                    .replace("&amp;", "&")
                    .trim()

                val media = MediaContent(
                    id = contentId,
                    title = detail.title?.bestTitle().orEmpty(),
                    overview = cleanOverview,
                    posterUrl = detail.coverImage?.bestUrl(),
                    backdropUrl = detail.bannerImage ?: detail.coverImage?.bestUrl(),
                    rating = (detail.averageScore ?: 0) / 10.0,
                    releaseYear = detail.seasonYear,
                    runtimeMinutes = detail.duration,
                    genres = detail.genres,
                    contentType = ContentType.ANIME,
                    origin = DataSourceOrigin.ANILIST,
                    externalAniListId = detail.id,
                    seasonsCount = 1,
                    episodesCount = detail.episodes,
                    status = detail.status,
                )

                // AniList supplies episode metadata; playable stream URLs are supplied independently.
                val count = detail.episodes ?: detail.streamingEpisodes.size.coerceAtLeast(1)
                val season1Episodes = (1..count.coerceAtMost(100)).map { epNum ->
                    val streamEp = detail.streamingEpisodes.getOrNull(epNum - 1)
                    val epId = "${contentId}_s1_e$epNum"
                    Episode(
                        id = epId,
                        seasonId = "${contentId}_s1",
                        contentId = contentId,
                        seasonNumber = 1,
                        episodeNumber = epNum,
                        title = streamEp?.title ?: "Episode $epNum",
                        overview = media.overview,
                        thumbnailUrl = streamEp?.thumbnail ?: media.backdropUrl ?: media.posterUrl,
                        durationMinutes = detail.duration ?: 24,
                        videoSources = fetchCinePulseSources(media.title, contentId, 1, epNum, epId)
                    )
                }

                val relatedSeasons = detail.relations?.edges.orEmpty()
                    .filter { it.relationType in setOf("SEQUEL", "PREQUEL", "SIDE_STORY") && it.node != null }
                    .mapIndexed { idx, edge ->
                        val node = edge.node!!
                        Season(
                            id = "anilist_${node.id}",
                            contentId = contentId,
                            seasonNumber = idx + 2,
                            title = node.title?.bestTitle() ?: "Season ${idx + 2}",
                            overview = edge.relationType.orEmpty(),
                            posterUrl = node.coverImage?.bestUrl(),
                            episodeCount = node.episodes ?: 12
                        )
                    }

                val seasons = listOf(
                    Season(
                        id = "${contentId}_s1",
                        contentId = contentId,
                        seasonNumber = 1,
                        title = "Season 1",
                        overview = media.overview,
                        posterUrl = media.posterUrl,
                        episodeCount = season1Episodes.size
                    )
                ) + relatedSeasons

                val related = detail.recommendations?.nodes.orEmpty()
                    .mapNotNull { it.mediaRecommendation?.toDomain() }

                ContentDetailBundle(
                    content = media,
                    seasons = seasons,
                    episodesBySeason = mapOf(1 to season1Episodes),
                    related = related
                )
            }
        }
    }

    suspend fun loadSeasonEpisodes(
        contentId: String,
        contentType: ContentType,
        origin: DataSourceOrigin,
        seasonNumber: Int,
        seasonId: String
    ): List<Episode> {

        if (origin == DataSourceOrigin.TMDB && contentType == ContentType.SERIES && ApiConfig.isTmdbConfigured) {
            val tmdbId = contentId.removePrefix("tmdb_tv_").toIntOrNull() ?: return emptyList()
            return loadTmdbSeasonEpisodes(contentId, tmdbId, seasonNumber, dao.getCachedContent(contentId)?.title)
        }

        if (origin == DataSourceOrigin.CINEPULSE) {
            // `/details` already contains every season, so reuse the cached bundle
            // instead of issuing one stream request per episode.
            val bundle = cinePulseDetailCache[contentId]
                ?: loadContentDetail(contentId, contentType, DataSourceOrigin.CINEPULSE)
            return bundle?.episodesBySeason?.get(seasonNumber).orEmpty()
        }

        if (origin == DataSourceOrigin.ANILIST && seasonId.startsWith("anilist_")) {
            val relAniId = seasonId.removePrefix("anilist_").toIntOrNull() ?: return emptyList()
            val detail = runCatching {
                aniListApi.query(
                    AniListGraphQlRequest(
                        query = AniListQueries.ANIME_DETAIL,
                        variables = mapOf("id" to relAniId)
                    )
                ).data?.Media
            }.getOrNull() ?: return emptyList()
            val count = detail.episodes ?: detail.streamingEpisodes.size.coerceAtLeast(1)
            return (1..count.coerceAtMost(100)).map { epNum ->
                val streamEp = detail.streamingEpisodes.getOrNull(epNum - 1)
                val epId = "${seasonId}_e$epNum"
                Episode(
                    id = epId,
                    seasonId = seasonId,
                    contentId = contentId,
                    seasonNumber = seasonNumber,
                    episodeNumber = epNum,
                    title = streamEp?.title ?: "Episode $epNum",
                    overview = detail.description.orEmpty().replace(Regex("<[^>]*>"), "").trim(),
                    thumbnailUrl = streamEp?.thumbnail ?: detail.bannerImage ?: detail.coverImage?.bestUrl(),
                    durationMinutes = detail.duration ?: 24,
                    videoSources = fetchCinePulseSources(detail.title?.bestTitle().orEmpty(), contentId, seasonNumber, epNum, epId)
                )
            }
        }
        return emptyList()
    }

    suspend fun savePlaybackProgress(
        content: MediaContent,
        episode: Episode?,
        positionMs: Long,
        durationMs: Long
    ) {
        val key = if (episode != null) "${content.id}_${episode.id}" else content.id
        val entity = WatchHistoryEntity(
            key = key,
            contentId = content.id,
            episodeId = episode?.id,
            title = content.title,
            episodeTitle = episode?.title,
            posterUrl = content.posterUrl,
            backdropUrl = episode?.thumbnailUrl ?: content.backdropUrl,
            contentType = content.contentType.name,
            origin = content.origin.name,
            seasonNumber = episode?.seasonNumber,
            episodeNumber = episode?.episodeNumber,
            positionMs = positionMs,
            durationMs = durationMs,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertWatchHistory(entity)


    }

    suspend fun getSavedPositionMs(contentId: String, episodeId: String?): Long {
        val key = if (episodeId != null) "${contentId}_${episodeId}" else contentId
        return dao.getProgressByKey(key)?.positionMs ?: 0L
    }

    suspend fun toggleMyList(content: MediaContent): Boolean {
        val currentlyInList = dao.observeIsInMyList(content.id).first()
        return if (currentlyInList) {
            dao.removeFromMyList(content.id)
            false
        } else {
            dao.addToMyList(
                MyListEntity(
                    contentId = content.id,
                    title = content.title,
                    overview = content.overview,
                    posterUrl = content.posterUrl,
                    backdropUrl = content.backdropUrl,
                    rating = content.rating,
                    releaseYear = content.releaseYear,
                    genresCsv = content.genres.joinToString(","),
                    contentType = content.contentType.name,
                    origin = content.origin.name
                )
            )
            true
        }
    }

    suspend fun loadCinePulseCaptions(subjectId: String, streamId: String): String? =
        runCatching { cinePulseApi.captions(ApiConfig.cinePulseApiKey, subjectId, streamId).string() }.getOrNull()

    suspend fun loadCinePulseRelated(subjectId: String): List<MediaContent> =
        runCatching { CinePulseJsonMapper.mediaList(cinePulseApi.related(ApiConfig.cinePulseApiKey, subjectId).string()) }.getOrDefault(emptyList())

    suspend fun loadCinePulseReels(page: Int = 1): List<MediaContent> =
        runCatching { CinePulseJsonMapper.mediaList(cinePulseApi.reels(ApiConfig.cinePulseApiKey, page = page).string()) }.getOrDefault(emptyList())

    suspend fun loadCinePulseUpdates(): List<MediaContent> =
        runCatching { CinePulseJsonMapper.mediaList(cinePulseApi.updates24h(ApiConfig.cinePulseApiKey).string()) }.getOrDefault(emptyList())

    suspend fun loadCinePulseTrending(): List<MediaContent> =
        runCatching { CinePulseJsonMapper.mediaList(cinePulseApi.trending(ApiConfig.cinePulseApiKey).string()) }.getOrDefault(emptyList())

    suspend fun submitRating(contentId: String, score: Double): Boolean = false

    suspend fun refreshNotifications() {
        if (!ApiConfig.isCinePulseConfigured) return

        val updates = runCatching { loadCinePulseUpdates() }.getOrElse { emptyList() }
        if (updates.isEmpty()) return

        val existingById = dao.observeNotifications().first().associateBy { it.id }
        val refreshedAt = System.currentTimeMillis().toString()
        val notifications = updates.take(50).map { media ->
            val id = "cinepulse_update_${media.id}"
            LocalNotificationEntity(
                id = id,
                title = "New ${media.contentType.label}",
                body = "${media.title} is now available.",
                createdAt = refreshedAt,
                isRead = existingById[id]?.isRead ?: false,
                targetContentId = media.id,
                targetContentType = media.contentType.name
            )
        }
        dao.upsertNotifications(notifications)
    }

    suspend fun markNotificationRead(id: String) {
        dao.markNotificationRead(id)
    }

    suspend fun clearRecentSearches() = dao.clearRecentSearches()
    suspend fun deleteRecentSearch(query: String) = dao.deleteRecentSearch(query)
    suspend fun clearWatchHistory() = dao.clearWatchHistory()
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) = preferencesManager.updateSettings(transform)

    // --- Private Helpers ---

    private suspend fun fetchCinePulseSources(
        title: String,
        contentId: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeId: String? = null,
        source: String? = null
    ) = if (!ApiConfig.isCinePulseConfigured || title.isBlank()) {
        emptyList()
    } else {
        runCatching {
            val json = cinePulseApi.stream(
                ApiConfig.cinePulseApiKey,
                title = cleanCinePulseLookupTitle(title).ifBlank { title },
                season = seasonNumber,
                episode = episodeNumber,
                source = source
            ).string()
            CinePulseJsonMapper.streams(json, contentId, episodeId)
        }.getOrDefault(emptyList())
    }

    /**
     * MovieBox items are prefixed with `mb_`; MovieLinkBD uses `_movie_`,
     * `_series_`, `_anime_` ... The provider needs the matching `source`
     * parameter, otherwise MovieLinkBD titles resolve against MovieBox.
     */
    private fun cinePulseProviderSource(contentId: String): String =
        if (contentId.removePrefix("cinepulse_").startsWith("mb_")) "moviebox" else "movielinkbd"

    /** Removes dub tags, years and season suffixes that break provider lookups. */
    private fun cleanCinePulseLookupTitle(title: String): String = title
        .replace(Regex("\\[[^\\]]*\\]"), " ")
        .replace(Regex("\\(\\s*\\d{4}\\s*\\)"), " ")
        .replace(Regex("\\bS\\d{1,2}(\\s*-\\s*S\\d{1,2})?\\b"), " ")
        .replace(Regex("\\b(?:Full\\s*HD|WEB-?DL|HDRip|CAMRip|ORG)\\b", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private suspend fun loadTmdbSeasonEpisodes(
        contentId: String,
        tmdbId: Int,
        seasonNumber: Int,
        seriesTitle: String? = null
    ): List<Episode> {
        return runCatching {
            val seasonDetail = tmdbApi.getTvSeason(tmdbId, seasonNumber, ApiConfig.tmdbApiKey)
            val lookupTitle = seriesTitle?.takeIf { it.isNotBlank() }
                ?: dao.getCachedContent(contentId)?.title.orEmpty()
            seasonDetail.episodes.map { ep ->
                val epId = "${contentId}_s${seasonNumber}_e${ep.episodeNumber}"
                Episode(
                    id = epId,
                    seasonId = "${contentId}_s$seasonNumber",
                    contentId = contentId,
                    seasonNumber = ep.seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    title = ep.name,
                    overview = ep.overview.orEmpty(),
                    thumbnailUrl = ApiConfig.tmdbBackdropUrl(ep.stillPath),
                    durationMinutes = ep.runtime,
                    airDate = ep.airDate,
                    videoSources = fetchCinePulseSources(
                        lookupTitle,
                        contentId,
                        seasonNumber,
                        ep.episodeNumber,
                        epId
                    )
                )
            }
        }.getOrElse { emptyList() }
    }

    private suspend fun fetchAniListBrowse(
        sort: List<String>,
        genre: String? = null,
        search: String? = null,
        page: Int = 1,
        perPage: Int = 16
    ): List<MediaContent> {
        return runCatching {
            val vars = mutableMapOf<String, Any?>(
                "page" to page,
                "perPage" to perPage,
                "sort" to sort
            )
            if (!genre.isNullOrBlank()) vars["genre"] = genre
            if (!search.isNullOrBlank()) vars["search"] = search
            aniListApi.query(
                AniListGraphQlRequest(
                    query = AniListQueries.BROWSE_ANIME,
                    variables = vars
                )
            ).data?.Page?.media.orEmpty().map { it.toDomain() }
        }.getOrElse { emptyList() }
    }

    private suspend fun ensureTmdbGenresLoaded() {
        if (!ApiConfig.isTmdbConfigured) return
        if (tmdbMovieGenres.size <= defaultTmdbGenres.size) {
            runCatching {
                tmdbMovieGenres = tmdbApi.getMovieGenres(ApiConfig.tmdbApiKey).genres.associate { it.id to it.name }
                tmdbTvGenres = tmdbApi.getTvGenres(ApiConfig.tmdbApiKey).genres.associate { it.id to it.name }
            }
        }
    }

    // --- Mappers ---

    private fun TmdbMediaDto.toDomain(type: ContentType, genreMap: Map<Int, String>) = MediaContent(
        id = if (type == ContentType.MOVIE) "tmdb_movie_$id" else "tmdb_tv_$id",
        title = title ?: name.orEmpty(),
        overview = overview.orEmpty(),
        posterUrl = ApiConfig.tmdbPosterUrl(posterPath),
        backdropUrl = ApiConfig.tmdbBackdropUrl(backdropPath) ?: ApiConfig.tmdbPosterUrl(posterPath),
        rating = voteAverage,
        releaseYear = (releaseDate ?: firstAirDate)?.take(4)?.toIntOrNull(),
        releaseDate = releaseDate ?: firstAirDate,
        runtimeMinutes = null,
        genres = genreIds.mapNotNull { genreMap[it] },
        contentType = type,
        origin = DataSourceOrigin.TMDB,
        externalTmdbId = id
    )

    private fun AniListMedia.toDomain() = MediaContent(
        id = "anilist_$id",
        title = title?.bestTitle().orEmpty(),
        overview = description.orEmpty().replace(Regex("<[^>]*>"), "").trim(),
        posterUrl = coverImage?.bestUrl(),
        backdropUrl = bannerImage ?: coverImage?.bestUrl(),
        rating = (averageScore ?: 0) / 10.0,
        releaseYear = seasonYear,
        releaseDate = startDate?.let { date -> if (date.year == null) null else "%04d-%02d-%02d".format(date.year, date.month ?: 1, date.day ?: 1) },
        runtimeMinutes = duration,
        genres = genres,
        contentType = ContentType.ANIME,
        origin = DataSourceOrigin.ANILIST,
        externalAniListId = id,
        episodesCount = episodes,
        status = status
    )

    private fun MediaContent.toEntity(tag: String) = CachedContentEntity(
        id = id,
        title = title,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        rating = rating,
        releaseYear = releaseYear,
        releaseDate = releaseDate,
        runtimeMinutes = runtimeMinutes,
        genresCsv = genres.joinToString(","),
        contentType = contentType.name,
        origin = origin.name,
        externalTmdbId = externalTmdbId,
        externalAniListId = externalAniListId,
        releaseDate = releaseDate,
        seasonsCount = seasonsCount,
        episodesCount = episodesCount,
        sectionTag = tag
    )

    private fun String.toDataSourceOrigin(): DataSourceOrigin = when (this) {
        DataSourceOrigin.ANILIST.name -> DataSourceOrigin.ANILIST
        DataSourceOrigin.CINEPULSE.name -> DataSourceOrigin.CINEPULSE
        else -> DataSourceOrigin.TMDB // Also safely handles legacy local entries from the removed cloud backend.
    }

    private fun CachedContentEntity.toDomain() = MediaContent(
        id = id,
        title = title,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        rating = rating,
        releaseYear = releaseYear,
        releaseDate = releaseDate,
        runtimeMinutes = runtimeMinutes,
        genres = genresCsv.split(",").filter { it.isNotBlank() },
        contentType = ContentType.valueOf(contentType),
        origin = origin.toDataSourceOrigin(),
        externalTmdbId = externalTmdbId,
        externalAniListId = externalAniListId,
        seasonsCount = seasonsCount,
        episodesCount = episodesCount
    )

    private fun WatchHistoryEntity.toDomain() = WatchProgress(
        contentId = contentId,
        episodeId = episodeId,
        title = title,
        episodeTitle = episodeTitle,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        contentType = ContentType.valueOf(contentType),
        origin = origin.toDataSourceOrigin(),
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        positionMs = positionMs,
        durationMs = durationMs,
        updatedAt = updatedAt
    )

    private fun MyListEntity.toDomain() = MediaContent(
        id = contentId,
        title = title,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        rating = rating,
        releaseYear = releaseYear,
        releaseDate = releaseDate,
        runtimeMinutes = null,
        genres = genresCsv.split(",").filter { it.isNotBlank() },
        contentType = ContentType.valueOf(contentType),
        origin = origin.toDataSourceOrigin()
    )

    companion object {
        private val defaultTmdbGenres = mapOf(
            28 to "Action",
            12 to "Adventure",
            16 to "Animation",
            35 to "Comedy",
            80 to "Crime",
            18 to "Drama",
            14 to "Fantasy",
            27 to "Horror",
            9648 to "Mystery",
            10749 to "Romance",
            878 to "Sci-Fi",
            53 to "Thriller",
            10759 to "Action & Adventure",
            10765 to "Sci-Fi & Fantasy"
        )
    }
}
