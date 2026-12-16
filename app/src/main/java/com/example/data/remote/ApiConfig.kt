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
        get() = isUsableApiKey(cinePulseApiKey)

    val tmdbApiKey: String
        get() = BuildConfig.TMDB_API_KEY.trim()

    val isTmdbConfigured: Boolean
        get() = isUsableApiKey(tmdbApiKey)

    /** TMDB v4 Read Access Tokens are JWTs and must be sent as Bearer credentials. */
    val isTmdbReadAccessToken: Boolean
        get() = tmdbApiKey.startsWith("eyJ") && tmdbApiKey.count { it == '.' } == 2

    fun tmdbPosterUrl(path: String?): String? =
        if (path.isNullOrBlank()) null else if (path.startsWith("http", true)) path else "$TMDB_IMAGE_POSTER_BASE$path"

    fun tmdbBackdropUrl(path: String?): String? =
        if (path.isNullOrBlank()) null else if (path.startsWith("http", true)) path else "$TMDB_IMAGE_BACKDROP_BASE$path"

    private fun isUsableApiKey(value: String): Boolean {
        if (value.isBlank()) return false
        if (value.equals("DEFAULT_API_KEY", ignoreCase = true)) return false
        if (value.startsWith("YOUR_", ignoreCase = true)) return false
        if (value.contains("replace", ignoreCase = true)) return false
        if (value.contains("placeholder", ignoreCase = true)) return false
        return true
    }
}
