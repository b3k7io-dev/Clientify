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
    val sentAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "templates")
data class MessageTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val body: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "outreach_logs")
data class OutreachLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactId: Long,
    val channelTitle: String,
    val contactValue: String,
    val templateName: String,
    val status: String, // "sent", "failed", "skipped"
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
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
    val linkSource: String = "none",
    val linkInChannelDescription: Boolean = false,
    val linkInRecentVideos: Boolean = false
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

data class CachedSearchBundle(
    val query: String,
    val cachedAt: Long,
    val channels: List<YouTubeChannel>
)

sealed class TdAuthState {
    data object Idle : TdAuthState()
    data object NeedsCredentials : TdAuthState()
    data object Initializing : TdAuthState()
    data object WaitPhoneNumber : TdAuthState()
    data class WaitCode(val phoneMasked: String) : TdAuthState()
    data class WaitPassword(val hint: String) : TdAuthState()
    data class Ready(
        val userId: Long,
        val displayName: String,
        val username: String?,
        val phone: String?
    ) : TdAuthState()
    data class Error(val message: String) : TdAuthState()
}

data class CampaignProgress(
    val running: Boolean = false,
    val stopRequested: Boolean = false,
    val total: Int = 0,
    val processed: Int = 0,
    val sentCount: Int = 0,
    val failedCount: Int = 0,
    val currentContact: String? = null,
    val delayRemainingSec: Int = 0,
    val floodWaitSec: Int = 0,
    val batchSize: Int = 3,
    val batchPauseMin: Int = 5,
    val currentBatch: Int = 0,
    val totalBatches: Int = 0,
    val sentInBatch: Int = 0,
    val batchCooldownSec: Int = 0,
    val lastMessage: String = ""
)
