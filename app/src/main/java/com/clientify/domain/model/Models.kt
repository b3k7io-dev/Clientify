package com.clientify.domain.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "search_history")
data class SearchHistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val days: Int,
    val count: Int,
    val minSubs: Int,
    val maxSubs: Int?,
    val lang: String,
    val requireChannelLink: Boolean,
    val requireRecentLink: Boolean,
    val resultCount: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "contacts")
data class Contact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelTitle: String,
    val contactValue: String,
    val contactType: String,
    val status: String = "queued",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "templates")
data class MessageTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val body: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class YouTubeChannel(
    val channelId: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val subscriberCount: Long,
    val videoCount: Long,
    val viewCount: Long,
    val publishedAt: String,
    val customUrl: String?,
    val extractedLinks: List<String> = emptyList(),
    val linkSource: String = "none"
)

data class SearchFilters(
    val query: String = "",
    val days: Int = 7,
    val count: Int = 5,
    val minSubs: Int = 0,
    val maxSubs: Int? = null,
    val lang: String = "any",
    val requireChannelLink: Boolean = false,
    val requireRecentLink: Boolean = false
)

data class QuotaInfo(
    val dailyLimit: Int,
    val usedToday: Int,
    val remainingDaily: Int,
    val ptDate: String
)
