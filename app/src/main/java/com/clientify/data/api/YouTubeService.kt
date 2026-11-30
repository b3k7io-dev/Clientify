package com.clientify.data.api

import retrofit2.http.GET
import retrofit2.http.Query

interface YouTubeService {
    @GET("search")
    suspend fun search(
        @Query("part") part: String = "snippet",
        @Query("type") type: String = "video",
        @Query("order") order: String = "date",
        @Query("q") query: String,
        @Query("maxResults") maxResults: Int = 25,
        @Query("key") apiKey: String,
        @Query("publishedAfter") publishedAfter: String? = null,
        @Query("relevanceLanguage") relevanceLanguage: String? = null,
        @Query("pageToken") pageToken: String? = null
    ): YouTubeSearchResponse

    @GET("channels")
    suspend fun getChannels(
        @Query("part") part: String = "snippet,statistics,contentDetails",
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YouTubeChannelResponse

    @GET("videos")
    suspend fun getVideos(
        @Query("part") part: String = "contentDetails",
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YouTubeVideosResponse

    @GET("playlistItems")
    suspend fun getPlaylistItems(
        @Query("part") part: String = "snippet,contentDetails",
        @Query("playlistId") playlistId: String,
        @Query("maxResults") maxResults: Int = 10,
        @Query("key") apiKey: String
    ): YouTubePlaylistItemsResponse
}
