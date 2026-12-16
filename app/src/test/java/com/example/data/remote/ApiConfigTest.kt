package com.example.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ApiConfigTest {
    @Test
    fun posterUrlHandlesRelativeAndAbsolutePaths() {
        assertEquals(
            "https://image.tmdb.org/t/p/w500/poster.jpg",
            ApiConfig.tmdbPosterUrl("/poster.jpg")
        )
        assertEquals(
            "https://cdn.example.com/poster.jpg",
            ApiConfig.tmdbPosterUrl("https://cdn.example.com/poster.jpg")
        )
        assertNull(ApiConfig.tmdbPosterUrl(null))
        assertNull(ApiConfig.tmdbPosterUrl(""))
    }

    @Test
    fun backdropUrlUsesWideImageBase() {
        assertEquals(
            "https://image.tmdb.org/t/p/w1280/backdrop.jpg",
            ApiConfig.tmdbBackdropUrl("/backdrop.jpg")
        )
        assertNull(ApiConfig.tmdbBackdropUrl(null))
    }

    @Test
    fun placeholderApiKeysAreNotReportedAsConfigured() {
        assertFalse(ApiConfig.isTmdbConfigured && ApiConfig.tmdbApiKey == "DEFAULT_API_KEY")
        assertFalse(ApiConfig.isCinePulseConfigured && ApiConfig.cinePulseApiKey == "DEFAULT_API_KEY")
    }
}
