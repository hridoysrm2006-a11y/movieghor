package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_contents")
data class CachedContentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val rating: Double,
    val releaseYear: Int?,
    val releaseDate: String? = null,
    val runtimeMinutes: Int?,
    val genresCsv: String,
    val contentType: String,
    val origin: String,
    val externalTmdbId: Int?,
    val externalAniListId: Int?,
    val seasonsCount: Int,
    val episodesCount: Int?,
    val sectionTag: String,
    val cachedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val key: String, // contentId or contentId_episodeId
    val contentId: String,
    val episodeId: String?,
    val title: String,
    val episodeTitle: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val contentType: String,
    val origin: String,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long
)

@Entity(tableName = "my_list")
data class MyListEntity(
    @PrimaryKey val contentId: String,
    val title: String,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val rating: Double,
    val releaseYear: Int?,
    val genresCsv: String,
    val contentType: String,
    val origin: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_notifications")
data class LocalNotificationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val createdAt: String,
    val isRead: Boolean,
    val targetContentId: String?,
    val targetContentType: String?
)
