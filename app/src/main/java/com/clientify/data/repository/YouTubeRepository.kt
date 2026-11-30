package com.clientify.data.repository

import com.clientify.data.api.YouTubeService
import com.clientify.data.prefs.PreferencesManager
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.CachedSearchBundle
import com.clientify.domain.model.SearchFilters
import com.clientify.domain.model.YouTubeChannel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import retrofit2.HttpException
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
    private fun sanitizeKey(raw: String): String {
        return raw.filter { !it.isWhitespace() && it != '"' && it != '\'' && it != '\u200B' && it != '\u200C' && it != '\u200D' && it != '\uFEFF' }
    }

    suspend fun validateApiKey(rawKey: String): Result<String> {
        val apiKey = sanitizeKey(rawKey)
        if (apiKey.isBlank()) {
            return Result.failure(Exception("Введите YouTube API ключ"))
        }
        return try {
            youTubeService.getChannels(
                part = "id",
                ids = "UC_x5XG1OV2P6uZZ5FSM9Ttw",
                apiKey = apiKey
            )
            Result.success("Ключ действителен ✓")
        } catch (e: HttpException) {
            Result.failure(Exception(parseYouTubeHttpError(e)))
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Ошибка проверки ключа"))
        }
    }

    suspend fun searchChannels(filters: SearchFilters): Result<List<YouTubeChannel>> {
        val apiKey = sanitizeKey(prefs.youtubeApiKey.first())
        if (apiKey.isBlank()) {
            return Result.failure(Exception("YouTube API ключ не указан. Перейдите в Опции."))
        }

        return try {
            val publishedAfter = if (filters.days > 0) {
                val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                sdf.format(Date(System.currentTimeMillis() - filters.days * 86400000L))
            } else null

            val lang = when (filters.lang) {
                "ru" -> "ru"
                "en" -> "en"
                else -> null
            }

            val targetCount = filters.count.coerceIn(1, 50)
            val seenChannelIds = linkedSetOf<String>()
            var nextToken: String? = null
            var pages = 0

            while (seenChannelIds.size < targetCount * 2 && pages < 3) {
                pages++
                val response = try {
                    youTubeService.search(
                        type = "video",
                        order = "date",
                        query = filters.query,
                        maxResults = 50,
                        apiKey = apiKey,
                        publishedAfter = publishedAfter,
                        relevanceLanguage = lang,
                        pageToken = nextToken
                    )
                } catch (e: HttpException) {
                    val detailed = parseYouTubeHttpError(e)
                    // If publishedAfter/order caused 400 (not keyInvalid), retry without publishedAfter
                    if (e.code() == 400 && !detailed.contains("ключ", ignoreCase = true) && !detailed.contains("key", ignoreCase = true)) {
                        youTubeService.search(
                            type = "video",
                            order = "relevance",
                            query = filters.query,
                            maxResults = 50,
                            apiKey = apiKey,
                            publishedAfter = null,
                            relevanceLanguage = lang,
                            pageToken = nextToken
                        )
                    } else {
                        throw Exception(detailed)
                    }
                }

                val items = response.items.orEmpty()
                val videoIds = items.mapNotNull { it.id?.videoId }
                    .filter { it.isNotBlank() }
                    .distinct()

                val shortIds = if (videoIds.isNotEmpty()) {
                    runCatching {
                        youTubeService.getVideos(
                            ids = videoIds.take(50).joinToString(","),
                            apiKey = apiKey
                        ).items.orEmpty()
                            .filter { isShortDuration(it.contentDetails?.duration) }
                            .mapNotNull { it.id }
                            .toSet()
                    }.getOrDefault(emptySet())
                } else emptySet()

                items.forEach { item ->
                    val vid = item.id?.videoId
                    if (vid != null && vid in shortIds) return@forEach
                    val cid = item.snippet?.channelId ?: item.id?.channelId
                    if (!cid.isNullOrBlank()) {
                        seenChannelIds.add(cid)
                    }
                }
                nextToken = response.nextPageToken
                if (nextToken.isNullOrBlank()) break
            }

            if (seenChannelIds.isEmpty()) {
                val fallback = youTubeService.search(
                    type = "channel",
                    order = "relevance",
                    query = filters.query,
                    maxResults = targetCount,
                    apiKey = apiKey,
                    publishedAfter = null,
                    relevanceLanguage = lang
                )
                fallback.items.orEmpty()
                    .mapNotNull { it.id?.channelId ?: it.snippet?.channelId }
                    .forEach { seenChannelIds.add(it) }
            }

            val cappedIds = seenChannelIds.take(50)
            if (cappedIds.isEmpty()) {
                return Result.success(emptyList())
            }

            val details = youTubeService.getChannels(
                ids = cappedIds.joinToString(","),
                apiKey = apiKey
            )
            val rawChannels = details.items.orEmpty().take(targetCount * 2)

            val enriched = coroutineScope {
                rawChannels.map { item ->
                    async {
                        val desc = item.snippet?.description.orEmpty()
                        val channelLinks = TelegramLinkExtractor.extractPersonalLinks(desc)

                        val uploadsId = item.contentDetails?.relatedPlaylists?.uploads
                        val videoLinks = if (!uploadsId.isNullOrBlank()) {
                            fetchRecentVideoTelegramLinks(uploadsId, apiKey)
                        } else emptyList()

                        val allLinks = (channelLinks + videoLinks).distinct()
                        val linkSource = when {
                            channelLinks.isNotEmpty() && videoLinks.isNotEmpty() -> "Описание и видео"
                            channelLinks.isNotEmpty() -> "Описание канала"
                            videoLinks.isNotEmpty() -> "Недавние видео"
                            else -> "none"
                        }

                        val subs = if (item.statistics?.hiddenSubscriberCount == true) 0L
                        else item.statistics?.subscriberCount?.toLongOrNull() ?: 0L

                        YouTubeChannel(
                            channelId = item.id.orEmpty(),
                            title = item.snippet?.title.orEmpty(),
                            description = desc,
                            thumbnailUrl = item.snippet?.thumbnails?.high?.url
                                ?: item.snippet?.thumbnails?.medium?.url
                                ?: item.snippet?.thumbnails?.default?.url.orEmpty(),
                            subscriberCount = subs,
                            videoCount = item.statistics?.videoCount?.toLongOrNull() ?: 0L,
                            viewCount = item.statistics?.viewCount?.toLongOrNull() ?: 0L,
                            publishedAt = item.snippet?.publishedAt.orEmpty(),
                            customUrl = item.snippet?.customUrl,
                            extractedLinks = allLinks,
                            linkSource = linkSource,
                            linkInChannelDescription = channelLinks.isNotEmpty(),
                            linkInRecentVideos = videoLinks.isNotEmpty()
                        )
                    }
                }.awaitAll()
            }

            val filtered = enriched.filter { channel ->
                if (filters.minSubs > 0 && channel.subscriberCount < filters.minSubs) return@filter false
                if (filters.maxSubs != null && channel.subscriberCount > filters.maxSubs) return@filter false
                if (filters.requireChannelLink && !channel.linkInChannelDescription) return@filter false
                if (filters.requireRecentLink && !channel.linkInRecentVideos) return@filter false
                true
            }.take(targetCount)

            prefs.saveCachedSearch(
                CachedSearchBundle(
                    query = filters.query,
                    cachedAt = System.currentTimeMillis(),
                    channels = filtered
                )
            )

            Result.success(filtered)
        } catch (e: HttpException) {
            Result.failure(Exception(parseYouTubeHttpError(e)))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseYouTubeHttpError(e: HttpException): String {
        val rawBody = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
        var reason = ""
        var message = ""
        if (rawBody.isNotBlank()) {
            runCatching {
                val root = JSONObject(rawBody)
                val err = root.optJSONObject("error")
                message = err?.optString("message").orEmpty()
                val arr = err?.optJSONArray("errors")
                if (arr != null && arr.length() > 0) {
                    reason = arr.optJSONObject(0)?.optString("reason").orEmpty()
                }
            }
        }
        return when {
            reason == "keyInvalid" || message.contains("API key not valid", ignoreCase = true) ->
                "Неверный YouTube API ключ. Проверьте ключ в Опциях (без пробелов и ограничений)."
            reason == "accessNotConfigured" || message.contains("has not been used", ignoreCase = true) || message.contains("disabled", ignoreCase = true) ->
                "YouTube Data API v3 не включён в вашем Google Cloud проекте."
            reason == "quotaExceeded" || reason == "dailyLimitExceeded" ->
                "Дневная квота YouTube API в Google Cloud исчерпана."
            reason == "ipRefererBlocked" || message.contains("API_KEY_ANDROID_APP_BLOCKED", ignoreCase = true) ->
                "Ограничение ключа Google Cloud блокирует запрос. Снимите ограничение в Console или выберите тип Android с SHA-1."
            message.isNotBlank() ->
                "YouTube API (${e.code()}): $message"
            else ->
                "Ошибка YouTube API: HTTP ${e.code()}"
        }
    }

    private suspend fun fetchRecentVideoTelegramLinks(uploadsId: String, apiKey: String): List<String> {
        return runCatching {
            val playlist = youTubeService.getPlaylistItems(
                playlistId = uploadsId,
                maxResults = 8,
                apiKey = apiKey
            )
            val items = playlist.items.orEmpty()
            val vids = items.mapNotNull {
                it.snippet?.resourceId?.videoId ?: it.contentDetails?.videoId
            }.filter { it.isNotBlank() }.distinct()

            val shortIds = if (vids.isNotEmpty()) {
                youTubeService.getVideos(ids = vids.joinToString(","), apiKey = apiKey)
                    .items.orEmpty()
                    .filter { isShortDuration(it.contentDetails?.duration) }
                    .mapNotNull { it.id }
                    .toSet()
            } else emptySet()

            val links = linkedSetOf<String>()
            var longCount = 0
            for (v in items) {
                val vid = v.snippet?.resourceId?.videoId ?: v.contentDetails?.videoId ?: continue
                if (vid in shortIds) continue
                val desc = v.snippet?.description.orEmpty()
                links.addAll(TelegramLinkExtractor.extractPersonalLinks(desc))
                longCount++
                if (longCount >= 3) break
            }
            links.toList()
        }.getOrDefault(emptyList())
    }

    private fun isShortDuration(isoDuration: String?): Boolean {
        if (isoDuration.isNullOrBlank()) return false
        val regex = Regex("""^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?$""")
        val m = regex.matchEntire(isoDuration) ?: return false
        val h = m.groupValues[1].toIntOrNull() ?: 0
        val min = m.groupValues[2].toIntOrNull() ?: 0
        val sec = m.groupValues[3].toIntOrNull() ?: 0
        val total = h * 3600 + min * 60 + sec
        return total in 1..62
    }
}
