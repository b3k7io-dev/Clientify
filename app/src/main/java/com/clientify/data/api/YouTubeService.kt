package com.clientify.data.api

import retrofit2.http.GET
import retrofit2.http.Query

interface YouTubeService {
    @GET("search")
    suspend fun search(
        @Query("part") part: String = "snippet",
        @Query("type") type: String = "channel",
        @Query("q") query: String,
        @Query("maxResults") maxResults: Int = 5,
        @Query("key") apiKey: String,
        @Query("publishedAfter") publishedAfter: String? = null,
        @Query("relevanceLanguage") relevanceLanguage: String? = null
    ): YouTubeSearchResponse

    @GET("channels")
    suspend fun getChannels(
        @Query("part") part: String = "snippet,statistics,contentDetails",
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YouTubeChannelResponse
}
