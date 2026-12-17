package com.example.domain.model

enum class ContentType(val label: String) {
    MOVIE("Movie"),
    SERIES("Series"),
    ANIME("Anime");

    companion object {
        fun fromRaw(raw: String?): ContentType = when (raw?.lowercase()) {
            "series", "tv", "show" -> SERIES
            "anime" -> ANIME
            else -> MOVIE
        }
    }
}

enum class DataSourceOrigin {
    TMDB,
    ANILIST,
    CINEPULSE
}

data class MediaContent(
    val id: String,
    val title: String,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val rating: Double,
    val releaseYear: Int?,
    val releaseDate: String? = null,
    val runtimeMinutes: Int?,
    val genres: List<String>,
    val contentType: ContentType,
    val origin: DataSourceOrigin,
    val externalTmdbId: Int? = null,
    val externalAniListId: Int? = null,
    val seasonsCount: Int = 1,
    val episodesCount: Int? = null,
    val isPublished: Boolean = true,
    val status: String? = null,
    val trailerUrl: String? = null,
    val videoSources: List<VideoSource> = emptyList()
) {
    /** True for the release date and the following two calendar days. */
    val isPremiereNow: Boolean
        get() {
            val date = runCatching { java.time.LocalDate.parse(releaseDate?.take(10)) }.getOrNull() ?: return false
            val today = java.time.LocalDate.now()
            return !date.isAfter(today) && !date.isBefore(today.minusDays(2))
        }
}

data class Season(
    val id: String,
    val contentId: String,
    val seasonNumber: Int,
    val title: String,
    val overview: String,
    val posterUrl: String?,
    val episodeCount: Int
)

data class Episode(
    val id: String,
    val seasonId: String,
    val contentId: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val overview: String,
    val thumbnailUrl: String?,
    val durationMinutes: Int?,
    val airDate: String? = null,
    val videoSources: List<VideoSource> = emptyList()
)

enum class StreamProtocol {
    HLS,
    DASH,
    MP4
}

data class VideoSource(
    val id: String,
    val contentId: String,
    val episodeId: String? = null,
    val streamUrl: String,
    val protocol: StreamProtocol,
    val qualityLabel: String = "Auto",
    val language: String = "en",
    val isDefault: Boolean = false,
    val requestHeaders: Map<String, String> = emptyMap()
)

data class WatchProgress(
    val contentId: String,
    val episodeId: String? = null,
    val title: String,
    val episodeTitle: String? = null,
    val posterUrl: String?,
    val backdropUrl: String?,
    val contentType: ContentType,
    val origin: DataSourceOrigin,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class CategoryItem(
    val id: String,
    val name: String,
    val slug: String,
    val contentType: ContentType? = null
)

data class HeroBanner(
    val id: String,
    val content: MediaContent,
    val tagline: String? = null,
    val badgeText: String = "FEATURED"
)

data class UserProfile(
    val id: String,
    val email: String,
    val displayName: String,
    val avatarUrl: String?,
    val isGuest: Boolean = false
)

data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val createdAt: String,
    val isRead: Boolean = false,
    val targetContentId: String? = null,
    val targetContentType: ContentType? = null
)

data class AppSettings(
    val autoPlayNextEpisode: Boolean = true,
    val wifiOnlyStreaming: Boolean = false,
    val subtitlesEnabled: Boolean = true,
    val preferredQuality: String = "Auto",
    val preferredPlaybackSpeed: Float = 1.0f,
    val vidriftServerEnabled: Boolean = false
)

data class BackendConfigStatus(
    val tmdbConfigured: Boolean,
    val aniListAvailable: Boolean = true,
    val cinePulseConfigured: Boolean = false
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String, val retryable: Boolean = true) : UiState<Nothing>
}
