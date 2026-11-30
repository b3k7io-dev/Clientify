package com.clientify.data.repository

import com.clientify.data.api.YouTubeService
import com.clientify.data.prefs.PreferencesManager
import com.clientify.domain.model.YouTubeChannel
import com.clientify.domain.model.SearchFilters
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeRepository @Inject constructor(
    private val youTubeService: YouTubeService,
    private val prefs: PreferencesManager
) {
    suspend fun searchChannels(filters: SearchFilters): Result<List<YouTubeChannel>> {
        val apiKey = prefs.youtubeApiKey.first()
        if (apiKey.isBlank()) {
            return Result.failure(Exception("YouTube API key not configured. Go to Settings."))
        }

        return try {
            val publishedAfter = if (filters.days > 0) {
                val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val cutoff = Date(System.currentTimeMillis() - filters.days * 86400000L)
                sdf.format(cutoff)
            } else null

            val lang = when (filters.lang) {
                "ru" -> "ru"
                "en" -> "en"
                else -> null
            }

            val response = youTubeService.search(
                query = filters.query,
                maxResults = filters.count.coerceIn(1, 50),
                apiKey = apiKey,
                publishedAfter = publishedAfter,
                relevanceLanguage = lang
            )

            val channelIds = response.items?.mapNotNull { it.id?.channelId }?.distinct() ?: emptyList()
            if (channelIds.isEmpty()) {
                return Result.success(emptyList())
            }

            val details = youTubeService.getChannels(
                ids = channelIds.joinToString(","),
                apiKey = apiKey
            )

            val channels = details.items?.map { item ->
                YouTubeChannel(
                    channelId = item.id ?: "",
                    title = item.snippet?.title ?: "",
                    description = item.snippet?.description ?: "",
                    thumbnailUrl = item.snippet?.thumbnails?.high?.url
                        ?: item.snippet?.thumbnails?.medium?.url
                        ?: item.snippet?.thumbnails?.default?.url ?: "",
                    subscriberCount = item.statistics?.subscriberCount?.toLongOrNull() ?: 0,
                    videoCount = item.statistics?.videoCount?.toLongOrNull() ?: 0,
                    viewCount = item.statistics?.viewCount?.toLongOrNull() ?: 0,
                    publishedAt = item.snippet?.publishedAt ?: "",
                    customUrl = item.snippet?.customUrl
                )
            }?.filter { channel ->
                // Apply subscriber filters
                if (filters.minSubs > 0 && channel.subscriberCount < filters.minSubs) return@filter false
                if (filters.maxSubs != null && channel.subscriberCount > filters.maxSubs) return@filter false
                true
            } ?: emptyList()

            Result.success(channels)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
