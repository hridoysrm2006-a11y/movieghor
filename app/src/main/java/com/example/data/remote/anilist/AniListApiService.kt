package com.example.data.remote.anilist

import retrofit2.http.Body
import retrofit2.http.POST

data class AniListGraphQlRequest(
    val query: String,
    val variables: Map<String, Any?> = emptyMap()
)

data class AniListGraphQlResponse(
    val data: AniListData? = null
)

data class AniListData(
    val Page: AniListPage? = null,
    val Media: AniListMedia? = null
)

data class AniListPage(
    val media: List<AniListMedia> = emptyList()
)

data class AniListMedia(
    val id: Int,
    val title: AniListTitle? = null,
    val description: String? = null,
    val coverImage: AniListCoverImage? = null,
    val bannerImage: String? = null,
    val averageScore: Int? = null,
    val seasonYear: Int? = null,
    val startDate: AniListFuzzyDate? = null,
    val duration: Int? = null,
    val episodes: Int? = null,
    val status: String? = null,
    val genres: List<String> = emptyList(),
    val streamingEpisodes: List<AniListStreamingEpisode> = emptyList(),
    val relations: AniListRelations? = null,
    val recommendations: AniListRecommendations? = null
)

data class AniListFuzzyDate(val year: Int? = null, val month: Int? = null, val day: Int? = null)

data class AniListTitle(
    val romaji: String? = null,
    val english: String? = null,
    val native: String? = null
) {
    fun bestTitle(): String = english?.takeIf { it.isNotBlank() }
        ?: romaji?.takeIf { it.isNotBlank() }
        ?: native.orEmpty()
}

data class AniListCoverImage(
    val extraLarge: String? = null,
    val large: String? = null,
    val medium: String? = null
) {
    fun bestUrl(): String? = extraLarge ?: large ?: medium
}

data class AniListStreamingEpisode(
    val title: String? = null,
    val thumbnail: String? = null,
    val url: String? = null
)

data class AniListRelations(
    val edges: List<AniListRelationEdge> = emptyList()
)

data class AniListRelationEdge(
    val relationType: String? = null,
    val node: AniListMedia? = null
)

data class AniListRecommendations(
    val nodes: List<AniListRecommendationNode> = emptyList()
)

data class AniListRecommendationNode(
    val mediaRecommendation: AniListMedia? = null
)

interface AniListApiService {
    @POST(".")
    suspend fun query(@Body request: AniListGraphQlRequest): AniListGraphQlResponse
}

object AniListQueries {
    const val BROWSE_ANIME = """
        query (${'$'}page: Int, ${'$'}perPage: Int, ${'$'}sort: [MediaSort], ${'$'}genre: String, ${'$'}search: String) {
          Page(page: ${'$'}page, perPage: ${'$'}perPage) {
            media(type: ANIME, sort: ${'$'}sort, genre: ${'$'}genre, search: ${'$'}search, isAdult: false) {
              id
              title { romaji english native }
              description(asHtml: false)
              coverImage { extraLarge large medium }
              bannerImage
              averageScore
              seasonYear
              startDate { year month day }
              duration
              episodes
              status
              genres
            }
          }
        }
    """

    const val ANIME_DETAIL = """
        query (${'$'}id: Int) {
          Media(id: ${'$'}id, type: ANIME) {
            id
            title { romaji english native }
            description(asHtml: false)
            coverImage { extraLarge large medium }
            bannerImage
            averageScore
            seasonYear
            startDate { year month day }
            duration
            episodes
            status
            genres
            streamingEpisodes { title thumbnail url }
            relations {
              edges {
                relationType
                node {
                  id
                  title { romaji english }
                  coverImage { large }
                  episodes
                  seasonYear
                  averageScore
                }
              }
            }
            recommendations(perPage: 10, sort: RATING_DESC) {
              nodes {
                mediaRecommendation {
                  id
                  title { romaji english }
                  coverImage { extraLarge large }
                  bannerImage
                  averageScore
                  seasonYear
                  genres
                  episodes
                }
              }
            }
          }
        }
    """
}
