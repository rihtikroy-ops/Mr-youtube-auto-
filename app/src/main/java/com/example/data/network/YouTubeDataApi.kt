package com.example.data.network

import com.squareup.moshi.JsonClass
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class YouTubeChannelResponse(val items: List<YouTubeChannelItem> = emptyList())

@JsonClass(generateAdapter = true)
data class YouTubeChannelItem(
    val id: String = "",
    val snippet: YouTubeChannelSnippet = YouTubeChannelSnippet(),
    val statistics: YouTubeChannelStats = YouTubeChannelStats(),
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelSnippet(val title: String = "", val customUrl: String? = null)

@JsonClass(generateAdapter = true)
data class YouTubeChannelStats(
    val viewCount: String? = "0",
    val subscriberCount: String? = "0",
    val videoCount: String? = "0",
)

@JsonClass(generateAdapter = true)
data class YouTubeVideosResponse(val items: List<YouTubeVideoItem> = emptyList())

@JsonClass(generateAdapter = true)
data class YouTubeVideoItem(
    val id: String = "",
    val snippet: YouTubeVideoSnippet? = null,
    val statistics: YouTubeVideoStats? = null,
)

@JsonClass(generateAdapter = true)
data class YouTubeVideoSnippet(val title: String = "", val description: String = "")

@JsonClass(generateAdapter = true)
data class YouTubeVideoStats(
    val viewCount: String? = "0",
    val likeCount: String? = "0",
    val commentCount: String? = "0",
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchResponse(val items: List<YouTubeSearchItem> = emptyList())

@JsonClass(generateAdapter = true)
data class YouTubeSearchItem(
    val id: YouTubeSearchId = YouTubeSearchId(),
    val snippet: YouTubeVideoSnippet = YouTubeVideoSnippet(),
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchId(val videoId: String? = null)

interface YouTubeDataApi {
    @GET("youtube/v3/channels")
    suspend fun getMyChannel(
        @Header("Authorization") bearer: String,
        @Query("part") part: String = "snippet,statistics",
        @Query("mine") mine: Boolean = true,
    ): Response<YouTubeChannelResponse>

    @GET("youtube/v3/search")
    suspend fun searchTrendingShorts(
        @Header("Authorization") bearer: String,
        @Query("part") part: String = "snippet",
        @Query("q") query: String,
        @Query("type") type: String = "video",
        @Query("videoDuration") videoDuration: String = "short",
        @Query("order") order: String = "viewCount",
        @Query("maxResults") maxResults: Int = 8,
    ): Response<YouTubeSearchResponse>

    @GET("youtube/v3/channels")
    suspend fun getChannelByHandle(
        @Header("Authorization") bearer: String,
        @Query("part") part: String = "snippet,statistics",
        @Query("forHandle") forHandle: String,
    ): Response<YouTubeChannelResponse>

    @GET("youtube/v3/search")
    suspend fun searchChannelVideos(
        @Header("Authorization") bearer: String,
        @Query("part") part: String = "snippet",
        @Query("channelId") channelId: String,
        @Query("type") type: String = "video",
        @Query("order") order: String = "viewCount",
        @Query("maxResults") maxResults: Int = 10,
    ): Response<YouTubeSearchResponse>

    @GET("youtube/v3/videos")
    suspend fun getVideoStatistics(
        @Header("Authorization") bearer: String,
        @Query("part") part: String = "snippet,statistics",
        @Query("id") videoIds: String,
    ): Response<YouTubeVideosResponse>

    @POST("upload/youtube/v3/videos")
    suspend fun initResumableUpload(
        @Header("Authorization") bearer: String,
        @Query("uploadType") uploadType: String = "resumable",
        @Query("part") part: String = "snippet,status",
        @Header("X-Upload-Content-Type") contentType: String = "video/mp4",
        @Header("X-Upload-Content-Length") contentLength: Long,
        @Body metadataJson: RequestBody,
    ): Response<ResponseBody>

    @PUT
    suspend fun uploadVideoBytes(
        @Url uploadUrl: String,
        @Header("Content-Type") contentType: String = "video/mp4",
        @Body videoBody: RequestBody,
    ): Response<ResponseBody>

    @POST("upload/youtube/v3/thumbnails/set")
    suspend fun setThumbnail(
        @Header("Authorization") bearer: String,
        @Query("videoId") videoId: String,
        @Query("uploadType") uploadType: String = "media",
        @Body imageBody: RequestBody,
    ): Response<ResponseBody>
}
