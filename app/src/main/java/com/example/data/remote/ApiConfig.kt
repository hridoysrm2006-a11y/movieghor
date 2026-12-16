package com.example.data.remote

import com.example.BuildConfig

object ApiConfig {
    const val TMDB_BASE_URL = "https://api.themoviedb.org/3/"
    const val TMDB_IMAGE_POSTER_BASE = "https://image.tmdb.org/t/p/w500"
    const val TMDB_IMAGE_BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280"
    const val ANILIST_BASE_URL = "https://graphql.anilist.co/"
    const val CINEPULSE_BASE_URL = "https://inepulse-edge.siamvai9474737.workers.dev/"

    val cinePulseApiKey: String
        get() = BuildConfig.CINEPULSE_API_KEY.trim()

    val isCinePulseConfigured: Boolean
        get() = cinePulseApiKey.isNotBlank() && !cinePulseApiKey.contains("replace", true) && !cinePulseApiKey.contains("your_", true)

    val tmdbApiKey: String
        get() = BuildConfig.TMDB_API_KEY.trim()

    val isTmdbConfigured: Boolean
        get() = tmdbApiKey.isNotBlank() &&
            !tmdbApiKey.startsWith("your_tmdb", ignoreCase = true)

    fun tmdbPosterUrl(path: String?): String? =
        if (path.isNullOrBlank()) null else if (path.startsWith("http")) path else "$TMDB_IMAGE_POSTER_BASE$path"

    fun tmdbBackdropUrl(path: String?): String? =
        if (path.isNullOrBlank()) null else if (path.startsWith("http")) path else "$TMDB_IMAGE_BACKDROP_BASE$path"
}
