package com.example

import android.app.Application
import com.example.data.community.CommunityRepository
import com.example.data.community.PostsRepository
import com.example.data.local.MgDatabase
import com.example.data.local.PreferencesManager
import com.example.data.remote.ApiConfig
import com.example.data.remote.anilist.AniListApiService
import com.example.data.remote.tmdb.TmdbApiService
import com.example.data.remote.cinepulse.CinePulseApiService
import com.example.data.repository.AuthRepository
import com.example.data.repository.StreamingRepository
import com.example.download.DownloadRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(75, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val original = chain.request()
            if (original.url.host == "api.themoviedb.org" && ApiConfig.isTmdbReadAccessToken) {
                val safeUrl = original.url.newBuilder()
                    .removeAllQueryParameters("api_key")
                    .build()
                val authenticated = original.newBuilder()
                    .url(safeUrl)
                    .header("Authorization", "Bearer ${ApiConfig.tmdbApiKey}")
                    .build()
                chain.proceed(authenticated)
            } else {
                chain.proceed(original)
            }
        }
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
                else HttpLoggingInterceptor.Level.NONE
            }
        )
        .build()

    private val tmdbRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl(ApiConfig.TMDB_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val cinePulseRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl(ApiConfig.CINEPULSE_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val aniListRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl(ApiConfig.ANILIST_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()



    val downloads: DownloadRepository = DownloadRepository(application)
    val communityRepository: CommunityRepository = CommunityRepository(application)
    val postsRepository: PostsRepository = PostsRepository(application)
    val database: MgDatabase = MgDatabase.getInstance(application)
    val preferencesManager: PreferencesManager = PreferencesManager(application)

    private val tmdbApi: TmdbApiService = tmdbRetrofit.create(TmdbApiService::class.java)
    private val aniListApi: AniListApiService = aniListRetrofit.create(AniListApiService::class.java)
    private val cinePulseApi: CinePulseApiService = cinePulseRetrofit.create(CinePulseApiService::class.java)

    val authRepository: AuthRepository = AuthRepository(
        preferencesManager = preferencesManager
    )

    val streamingRepository: StreamingRepository = StreamingRepository(
        dao = database.mgDao(),
        preferencesManager = preferencesManager,
        tmdbApi = tmdbApi,
        aniListApi = aniListApi,
        cinePulseApi = cinePulseApi
    )
}

class MgStreamingApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
