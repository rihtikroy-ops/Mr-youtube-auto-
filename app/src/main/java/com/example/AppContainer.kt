package com.example

import android.content.Context
import com.example.data.engine.SequentialPipelineOrchestrator
import com.example.data.engine.ThumbnailRenderer
import com.example.data.local.MrYouTubeDatabase
import com.example.data.network.LocalAiBridgeClient
import com.example.data.network.ModelDownloader
import com.example.data.network.YouTubeDataApi
import com.example.data.network.YouTubeOAuthManager
import com.example.data.preferences.AppPreferences
import com.example.data.repository.AutomationRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            },
        )
        .build()

    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    private val youTubeApi: YouTubeDataApi = Retrofit.Builder()
        .baseUrl("https://www.googleapis.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(YouTubeDataApi::class.java)

    private val database: MrYouTubeDatabase = MrYouTubeDatabase.getInstance(appContext)
    val preferences: AppPreferences = AppPreferences(appContext)
    private val downloader: ModelDownloader = ModelDownloader(appContext, okHttpClient)
    private val bridgeClient: LocalAiBridgeClient = LocalAiBridgeClient(okHttpClient)
    private val oAuthManager: YouTubeOAuthManager = YouTubeOAuthManager(okHttpClient)
    private val thumbnailRenderer: ThumbnailRenderer = ThumbnailRenderer(appContext)

    val orchestrator: SequentialPipelineOrchestrator = SequentialPipelineOrchestrator(
        context = appContext,
        bridgeClient = bridgeClient,
        youTubeApi = youTubeApi,
        oAuthManager = oAuthManager,
        preferences = preferences,
        videoDao = database.videoDao(),
        logDao = database.pipelineLogDao(),
        runDao = database.pipelineRunDao(),
    )

    val repository: AutomationRepository = AutomationRepository(
        context = appContext,
        videoDao = database.videoDao(),
        modelDao = database.modelAssetDao(),
        logDao = database.pipelineLogDao(),
        runDao = database.pipelineRunDao(),
        preferences = preferences,
        downloader = downloader,
        bridgeClient = bridgeClient,
        youTubeApi = youTubeApi,
        oAuthManager = oAuthManager,
        thumbnailRenderer = thumbnailRenderer,
        orchestrator = orchestrator,
    )
}
