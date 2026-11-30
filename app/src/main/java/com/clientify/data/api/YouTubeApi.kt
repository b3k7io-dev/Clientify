package com.clientify.data.api

import com.google.gson.annotations.SerializedName

data class YouTubeSearchResponse(
    @SerializedName("items") val items: List<YouTubeSearchItem>?,
    @SerializedName("nextPageToken") val nextPageToken: String?,
    @SerializedName("pageInfo") val pageInfo: PageInfo?
)

data class YouTubeSearchItem(
    @SerializedName("id") val id: VideoId?,
    @SerializedName("snippet") val snippet: Snippet?
)

data class VideoId(
    @SerializedName("channelId") val channelId: String?,
    @SerializedName("videoId") val videoId: String?
)

data class Snippet(
    @SerializedName("title") val title: String?,
    @SerializedName("description") val description: String?,
    @SerializedName("channelId") val channelId: String?,
    @SerializedName("channelTitle") val channelTitle: String?,
    @SerializedName("publishedAt") val publishedAt: String?,
    @SerializedName("thumbnails") val thumbnails: Thumbnails?
)

data class Thumbnails(
    @SerializedName("default") val default: Thumbnail?,
    @SerializedName("medium") val medium: Thumbnail?,
    @SerializedName("high") val high: Thumbnail?
)

data class Thumbnail(
    @SerializedName("url") val url: String?
)

data class PageInfo(
    @SerializedName("totalResults") val totalResults: Int?,
    @SerializedName("resultsPerPage") val resultsPerPage: Int?
)

data class YouTubeChannelResponse(
    @SerializedName("items") val items: List<YouTubeChannelItem>?
)

data class YouTubeChannelItem(
    @SerializedName("id") val id: String?,
    @SerializedName("snippet") val snippet: ChannelSnippet?,
    @SerializedName("statistics") val statistics: ChannelStatistics?,
    @SerializedName("contentDetails") val contentDetails: ContentDetails?
)

data class ChannelSnippet(
    @SerializedName("title") val title: String?,
    @SerializedName("description") val description: String?,
    @SerializedName("customUrl") val customUrl: String?,
    @SerializedName("country") val country: String?,
    @SerializedName("defaultLanguage") val defaultLanguage: String?,
    @SerializedName("publishedAt") val publishedAt: String?,
    @SerializedName("thumbnails") val thumbnails: Thumbnails?
)

data class ChannelStatistics(
    @SerializedName("subscriberCount") val subscriberCount: String?,
    @SerializedName("videoCount") val videoCount: String?,
    @SerializedName("viewCount") val viewCount: String?,
    @SerializedName("hiddenSubscriberCount") val hiddenSubscriberCount: Boolean?
)

data class ContentDetails(
    @SerializedName("relatedPlaylists") val relatedPlaylists: RelatedPlaylists?
)

data class RelatedPlaylists(
    @SerializedName("uploads") val uploads: String?
)

data class YouTubeVideosResponse(
    @SerializedName("items") val items: List<YouTubeVideoItem>?
)

data class YouTubeVideoItem(
    @SerializedName("id") val id: String?,
    @SerializedName("contentDetails") val contentDetails: VideoContentDetails?
)

data class VideoContentDetails(
    @SerializedName("duration") val duration: String?
)

data class YouTubePlaylistItemsResponse(
    @SerializedName("items") val items: List<YouTubePlaylistItem>?
)

data class YouTubePlaylistItem(
    @SerializedName("snippet") val snippet: PlaylistItemSnippet?,
    @SerializedName("contentDetails") val contentDetails: PlaylistItemContentDetails?
)

data class PlaylistItemSnippet(
    @SerializedName("title") val title: String?,
    @SerializedName("description") val description: String?,
    @SerializedName("publishedAt") val publishedAt: String?,
    @SerializedName("resourceId") val resourceId: ResourceId?
)

data class PlaylistItemContentDetails(
    @SerializedName("videoId") val videoId: String?
)

data class ResourceId(
    @SerializedName("videoId") val videoId: String?
)
