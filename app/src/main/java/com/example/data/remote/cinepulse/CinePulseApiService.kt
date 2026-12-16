package com.example.data.remote.cinepulse

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

/** Unified CinePulse endpoints. Raw JSON is parsed defensively because the API envelope is provider-owned. */
interface CinePulseApiService {
    @GET("api/v1/home") suspend fun home(@Header("x-api-key") key: String, @Query("source") source: String = "all", @Query("lang") lang: String = "en"): ResponseBody
    @GET("api/v1/reels") suspend fun reels(@Header("x-api-key") key: String, @Query("type") type: String = "all", @Query("page") page: Int = 1): ResponseBody
    @GET("api/v1/categories") suspend fun categories(@Header("x-api-key") key: String): ResponseBody
    @GET("api/v1/catalog") suspend fun catalog(@Header("x-api-key") key: String, @Query("category") category: String, @Query("page") page: Int = 1, @Query("source") source: String = "all"): ResponseBody
    @GET("api/v1/search") suspend fun search(@Header("x-api-key") key: String, @Query("q") query: String, @Query("page") page: Int = 1, @Query("source") source: String = "all"): ResponseBody
    @GET("api/v1/suggest") suspend fun suggest(@Header("x-api-key") key: String, @Query("q") query: String, @Query("source") source: String = "all"): ResponseBody
    @GET("api/v1/updates-24h") suspend fun updates24h(@Header("x-api-key") key: String, @Query("source") source: String = "all"): ResponseBody
    @GET("api/v1/details") suspend fun details(@Header("x-api-key") key: String, @Query("title") title: String? = null, @Query("id") id: String? = null, @Query("source") source: String? = null): ResponseBody
    @GET("api/v1/stream") suspend fun stream(@Header("x-api-key") key: String, @Query("title") title: String? = null, @Query("id") id: String? = null, @Query("se") season: Int = 1, @Query("ep") episode: Int = 1, @Query("source") source: String? = null): ResponseBody
    @GET("api/v1/captions") suspend fun captions(@Header("x-api-key") key: String, @Query("subjectId") subjectId: String, @Query("streamId") streamId: String): ResponseBody
    @GET("api/v1/related") suspend fun related(@Header("x-api-key") key: String, @Query("subjectId") subjectId: String): ResponseBody
    @GET("api/v1/comments") suspend fun comments(@Header("x-api-key") key: String, @Query("subjectId") subjectId: String): ResponseBody
    @GET("api/v1/staff") suspend fun staff(@Header("x-api-key") key: String, @Query("staffId") staffId: String): ResponseBody
    @GET("api/v1/trending") suspend fun trending(@Header("x-api-key") key: String): ResponseBody
    @GET("api/v1/ranking") suspend fun ranking(@Header("x-api-key") key: String, @Query("list") list: String = "top", @Query("source") source: String = "all"): ResponseBody
    @GET("api/v1/hot-search") suspend fun hotSearch(@Header("x-api-key") key: String): ResponseBody
    @GET("api/v1/filter") suspend fun filter(@Header("x-api-key") key: String, @Query("source") source: String = "all", @Query("cat") category: String, @Query("genre") genre: String? = null, @Query("year") year: Int? = null): ResponseBody
    @GET("api/v1/filter-options") suspend fun filterOptions(@Header("x-api-key") key: String): ResponseBody
    @GET("api/v1/platform") suspend fun platform(@Header("x-api-key") key: String, @Query("platform") platform: String): ResponseBody
    @GET("api/v1/upcoming") suspend fun upcoming(@Header("x-api-key") key: String): ResponseBody
    @GET("api/v1/sports/matches") suspend fun sportsMatches(@Header("x-api-key") key: String): ResponseBody
    @GET("api/v1/sports/leagues") suspend fun sportsLeagues(@Header("x-api-key") key: String): ResponseBody
    @GET("api/v1/bottom-tabs") suspend fun bottomTabs(@Header("x-api-key") key: String): ResponseBody
    @GET("api/v1/app-info") suspend fun appInfo(@Header("x-api-key") key: String): ResponseBody
    @GET("api/v1/status") suspend fun status(@Header("x-api-key") key: String): ResponseBody
}
