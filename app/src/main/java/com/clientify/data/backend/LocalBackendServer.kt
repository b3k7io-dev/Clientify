package com.clientify.data.backend

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.clientify.data.api.SmartDns
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.SearchFilters
import com.clientify.domain.model.YouTubeChannel
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalBackendServer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val gson = Gson()
    private val startedAt = System.currentTimeMillis()
    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "clientify-backend").apply { isDaemon = true }
    }

    private val packageName = context.packageName
    private val certSha1: String? = getSigningSha1(context)

    private val externalClient: OkHttpClient = OkHttpClient.Builder()
        .dns(SmartDns)
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var port: Int = 0

    @Synchronized
    fun ensureStarted(): Int {
        val current = serverSocket
        if (current != null && !current.isClosed && port > 0) {
            return port
        }
        val loopback = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
        val ss = ServerSocket(0, 50, loopback)
        serverSocket = ss
        port = ss.localPort
        val acceptThread = Thread({
            while (!ss.isClosed) {
                try {
                    val client = ss.accept()
                    executor.execute { handleConnection(client) }
                } catch (_: Exception) {
                    if (ss.isClosed) break
                }
            }
        }, "clientify-backend-accept")
        acceptThread.isDaemon = true
        acceptThread.start()
        return port
    }

    fun baseUrl(): String {
        val p = ensureStarted()
        return "http://127.0.0.1:$p"
    }

    private fun handleConnection(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 155_000
            val input = BufferedInputStream(sock.getInputStream())
            val rawHeaderBytes = readUntilHeaderEnd(input) ?: return
            val headerText = rawHeaderBytes.toString(Charsets.UTF_8)
            val lines = headerText.split("\r\n")
            val requestLine = lines.firstOrNull()?.trim().orEmpty()
            val parts = requestLine.split(" ")
            if (parts.size < 2) {
                writeJsonResponse(sock, 400, """{"ok":false,"error":"Malformed HTTP request"}""")
                return
            }
            val method = parts[0].uppercase(Locale.US)
            val path = parts[1].substringBefore("?")
            var contentLength = 0
            for (i in 1 until lines.size) {
                val idx = lines[i].indexOf(':')
                if (idx > 0) {
                    val name = lines[i].substring(0, idx).trim().lowercase(Locale.US)
                    val value = lines[i].substring(idx + 1).trim()
                    if (name == "content-length") {
                        contentLength = value.toIntOrNull() ?: 0
                    }
                }
            }

            val body = if (contentLength > 0 && contentLength <= 2_000_000) {
                readExactBytes(input, contentLength).toString(Charsets.UTF_8)
            } else ""

            val (status, respJson) = try {
                when {
                    method == "GET" && path == "/api/health" -> {
                        val uptime = (System.currentTimeMillis() - startedAt) / 1000L
                        200 to JSONObject()
                            .put("ok", true)
                            .put("service", "clientify-embedded-backend")
                            .put("port", port)
                            .put("uptimeSec", uptime)
                            .toString()
                    }
                    method == "POST" && path == "/api/youtube/validate" -> handleValidateKey(body)
                    method == "POST" && path == "/api/youtube/search" -> handleSearch(body)
                    else -> 404 to JSONObject().put("ok", false).put("error", "Backend endpoint not found: $path").toString()
                }
            } catch (e: Exception) {
                500 to JSONObject()
                    .put("ok", false)
                    .put("error", e.message ?: "Внутренняя ошибка встроенного бэкенда")
                    .toString()
            }

            writeJsonResponse(sock, status, respJson)
        }
    }

    private fun handleValidateKey(body: String): Pair<Int, String> {
        val req = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
        val apiKey = sanitizeKey(req.optString("apiKey"))
        if (apiKey.isBlank()) {
            return 400 to JSONObject().put("ok", false).put("error", "Введите YouTube API ключ").toString()
        }

        val primary = callGoogleYouTube(
            endpoint = "channels",
            params = mapOf("part" to "id", "id" to "UC_x5XG1OV2P6uZZ5FSM9Ttw"),
            apiKey = apiKey
        )
        if (primary.isSuccess) {
            return 200 to JSONObject()
                .put("ok", true)
                .put("message", "Ключ действителен ✓")
                .toString()
        }

        val msg = primary.exceptionOrNull()?.message.orEmpty()
        if (msg.contains("404") || msg.contains("not found", ignoreCase = true) || msg.contains("notFound", ignoreCase = true)) {
            val secondary = callGoogleYouTube(
                endpoint = "i18nLanguages",
                params = mapOf("part" to "snippet"),
                apiKey = apiKey
            )
            if (secondary.isSuccess) {
                return 200 to JSONObject()
                    .put("ok", true)
                    .put("message", "Ключ действителен ✓")
                    .toString()
            }
        }

        return 400 to JSONObject()
            .put("ok", false)
            .put("error", msg.ifBlank { "Не удалось проверить YouTube API ключ" })
            .toString()
    }

    private fun handleSearch(body: String): Pair<Int, String> {
        val req = runCatching { JSONObject(body) }.getOrElse {
            return 400 to JSONObject().put("ok", false).put("error", "Некорректный формат запроса").toString()
        }
        val apiKey = sanitizeKey(req.optString("apiKey"))
        if (apiKey.isBlank()) {
            return 400 to JSONObject().put("ok", false).put("error", "YouTube API ключ не указан. Перейдите в Опции.").toString()
        }

        val filters = SearchFilters(
            query = req.optString("query").trim(),
            days = req.optInt("days", 7),
            count = req.optInt("count", 10),
            minSubs = req.optInt("minSubs", 0),
            maxSubs = if (req.isNull("maxSubs")) null else req.optInt("maxSubs").takeIf { it > 0 },
            lang = req.optString("lang", "any"),
            requireChannelLink = req.optBoolean("requireChannelLink", false),
            requireRecentLink = req.optBoolean("requireRecentLink", false)
        )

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
        val hasAnyFilter = filters.requireChannelLink || filters.requireRecentLink ||
            filters.minSubs > 0 || filters.maxSubs != null
        val matchedChannels = mutableListOf<YouTubeChannel>()
        val checkedChannelIds = linkedSetOf<String>()
        val searchDeadlineMs = System.currentTimeMillis() + 140_000L

        fun matchesQuickPreFilter(chObj: JSONObject): Boolean {
            val stats = chObj.optJSONObject("statistics")
            val hiddenSubs = stats?.optBoolean("hiddenSubscriberCount", false) ?: false
            val subs = if (hiddenSubs) 0L else stats?.optString("subscriberCount")?.toLongOrNull() ?: 0L
            if (filters.minSubs > 0 && subs < filters.minSubs) return false
            if (filters.maxSubs != null && subs > filters.maxSubs) return false
            // Pre-reject by channel bio ONLY when recent video links are not allowed as an alternative
            if (filters.requireChannelLink && !filters.requireRecentLink) {
                val desc = chObj.optJSONObject("snippet")?.optString("description").orEmpty()
                if (TelegramLinkExtractor.extractPersonalLinks(desc).isEmpty()) return false
            }
            return true
        }

        fun matchesLinkFilter(channel: YouTubeChannel): Boolean {
            return when {
                filters.requireChannelLink && filters.requireRecentLink ->
                    channel.linkInChannelDescription || channel.linkInRecentVideos
                filters.requireChannelLink -> channel.linkInChannelDescription
                filters.requireRecentLink -> channel.linkInRecentVideos
                else -> true
            }
        }

        fun processCandidates(candidateIds: List<String>): String? {
            val fresh = candidateIds.filter { it.isNotBlank() && checkedChannelIds.add(it) }
            if (fresh.isEmpty()) return null
            for (batch in fresh.chunked(50)) {
                if (matchedChannels.size >= targetCount || System.currentTimeMillis() >= searchDeadlineMs) break
                val detailsRes = callGoogleYouTube(
                    endpoint = "channels",
                    params = mapOf(
                        "part" to "snippet,statistics,contentDetails",
                        "id" to batch.joinToString(",")
                    ),
                    apiKey = apiKey
                )
                val detailsJson = detailsRes.getOrElse { err ->
                    return err.message ?: "Ошибка получения каналов"
                }
                val chItems = detailsJson.optJSONArray("items") ?: JSONArray()
                val preFiltered = (0 until chItems.length())
                    .mapNotNull { chItems.optJSONObject(it) }
                    .filter { matchesQuickPreFilter(it) }
                if (preFiltered.isEmpty()) continue
                val toEnrich = if (!hasAnyFilter) {
                    preFiltered.take((targetCount - matchedChannels.size).coerceAtLeast(1))
                } else {
                    preFiltered
                }
                val enrichPool = Executors.newFixedThreadPool(minOf(8, maxOf(1, toEnrich.size)))
                val enriched = try {
                    val futures = toEnrich.map { chObj ->
                        enrichPool.submit(Callable { enrichChannel(chObj, apiKey) })
                    }
                    futures.mapNotNull { f -> runCatching { f.get(20, TimeUnit.SECONDS) }.getOrNull() }
                } finally {
                    enrichPool.shutdownNow()
                }
                for (channel in enriched) {
                    if (filters.minSubs > 0 && channel.subscriberCount < filters.minSubs) continue
                    if (filters.maxSubs != null && channel.subscriberCount > filters.maxSubs) continue
                    if (!matchesLinkFilter(channel)) continue
                    if (matchedChannels.none { it.channelId == channel.channelId }) {
                        matchedChannels.add(channel)
                        if (matchedChannels.size >= targetCount) break
                    }
                }
            }
            return null
        }

        fun extractOrderedChannelIdsFromVideoItems(items: JSONArray): List<String> {
            val videoIds = mutableListOf<String>()
            for (i in 0 until items.length()) {
                val vid = items.optJSONObject(i)?.optJSONObject("id")?.optString("videoId").orEmpty()
                if (vid.isNotBlank()) videoIds.add(vid)
            }
            val shortIds = fetchShortVideoIds(videoIds.distinct(), apiKey)
            val longFormIds = mutableListOf<String>()
            val shortsChannelIds = mutableListOf<String>()
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val vid = item.optJSONObject("id")?.optString("videoId").orEmpty()
                val cid = item.optJSONObject("snippet")?.optString("channelId").orEmpty()
                    .ifBlank { item.optJSONObject("id")?.optString("channelId").orEmpty() }
                if (cid.isBlank()) continue
                if (vid.isNotBlank() && vid in shortIds) {
                    shortsChannelIds.add(cid)
                } else {
                    longFormIds.add(cid)
                }
            }
            // Prioritize long-form creators first, then Shorts creators (do not discard Shorts!)
            return (longFormIds + shortsChannelIds).distinct()
        }

        var lastSearchError: String? = null

        // Phase 1: Video search by relevance (respecting publishedAfter) — best hit rate for active creators with Telegram links
        var relNextToken: String? = null
        var relPages = 0
        val maxRelPages = if (hasAnyFilter) 8 else 3
        while (matchedChannels.size < targetCount &&
            relPages < maxRelPages &&
            System.currentTimeMillis() < searchDeadlineMs
        ) {
            relPages++
            val params = linkedMapOf(
                "part" to "snippet",
                "type" to "video",
                "order" to "relevance",
                "q" to filters.query,
                "maxResults" to "50"
            )
            if (!publishedAfter.isNullOrBlank()) params["publishedAfter"] = publishedAfter
            if (!lang.isNullOrBlank()) params["relevanceLanguage"] = lang
            if (!relNextToken.isNullOrBlank()) params["pageToken"] = relNextToken

            var searchRes = callGoogleYouTube("search", params, apiKey)
            if (searchRes.isFailure && relPages == 1 && !publishedAfter.isNullOrBlank()) {
                val errMsg = searchRes.exceptionOrNull()?.message.orEmpty()
                if (!errMsg.contains("ключ", ignoreCase = true) &&
                    !errMsg.contains("квота", ignoreCase = true) &&
                    !errMsg.contains("не включён", ignoreCase = true) &&
                    !errMsg.contains("ожидания", ignoreCase = true)
                ) {
                    val fallbackParams = linkedMapOf(
                        "part" to "snippet",
                        "type" to "video",
                        "order" to "relevance",
                        "q" to filters.query,
                        "maxResults" to "50",
                        "publishedAfter" to publishedAfter
                    )
                    if (!lang.isNullOrBlank()) fallbackParams["relevanceLanguage"] = lang
                    searchRes = callGoogleYouTube("search", fallbackParams, apiKey)
                }
            }
            val json = searchRes.getOrNull()
            if (json == null) {
                lastSearchError = searchRes.exceptionOrNull()?.message ?: "Ошибка поиска YouTube API"
                val isFatal = lastSearchError.contains("ключ", ignoreCase = true) ||
                    lastSearchError.contains("квота", ignoreCase = true) ||
                    lastSearchError.contains("не включён", ignoreCase = true)
                if (isFatal && matchedChannels.isEmpty()) {
                    return 502 to JSONObject().put("ok", false).put("error", lastSearchError).toString()
                }
                break
            }
            val items = json.optJSONArray("items") ?: JSONArray()
            val pageChannelIds = extractOrderedChannelIdsFromVideoItems(items)
            val procErr = processCandidates(pageChannelIds)
            if (procErr != null) {
                lastSearchError = procErr
                if (matchedChannels.isEmpty() && (
                        procErr.contains("ключ", ignoreCase = true) ||
                        procErr.contains("квота", ignoreCase = true) ||
                        procErr.contains("не включён", ignoreCase = true)
                    )
                ) {
                    return 502 to JSONObject().put("ok", false).put("error", procErr).toString()
                }
            }
            relNextToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
            if (relNextToken == null) break
        }

        // Phase 2: Video search by recent date (if more matches needed)
        var dateNextToken: String? = null
        var datePages = 0
        val maxDatePages = if (hasAnyFilter) 6 else 2
        while (matchedChannels.size < targetCount &&
            datePages < maxDatePages &&
            System.currentTimeMillis() < searchDeadlineMs
        ) {
            datePages++
            val params = linkedMapOf(
                "part" to "snippet",
                "type" to "video",
                "order" to "date",
                "q" to filters.query,
                "maxResults" to "50"
            )
            if (!publishedAfter.isNullOrBlank()) params["publishedAfter"] = publishedAfter
            if (!lang.isNullOrBlank()) params["relevanceLanguage"] = lang
            if (!dateNextToken.isNullOrBlank()) params["pageToken"] = dateNextToken

            val searchRes = callGoogleYouTube("search", params, apiKey)
            val json = searchRes.getOrNull()
            if (json == null) {
                lastSearchError = lastSearchError ?: searchRes.exceptionOrNull()?.message
                break
            }
            val items = json.optJSONArray("items") ?: JSONArray()
            val pageChannelIds = extractOrderedChannelIdsFromVideoItems(items)
            processCandidates(pageChannelIds)
            dateNextToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
            if (dateNextToken == null) break
        }

        // Phase 3: Direct channel search by relevance
        var chNextToken: String? = null
        var chPages = 0
        val maxChannelPages = if (hasAnyFilter) 6 else 2
        while (matchedChannels.size < targetCount &&
            chPages < maxChannelPages &&
            System.currentTimeMillis() < searchDeadlineMs
        ) {
            chPages++
            val chParams = linkedMapOf(
                "part" to "snippet",
                "type" to "channel",
                "order" to "relevance",
                "q" to filters.query,
                "maxResults" to "50"
            )
            if (!lang.isNullOrBlank()) chParams["relevanceLanguage"] = lang
            if (!chNextToken.isNullOrBlank()) chParams["pageToken"] = chNextToken
            val chSearchRes = callGoogleYouTube("search", chParams, apiKey)
            val fj = chSearchRes.getOrNull()
            if (fj == null) {
                lastSearchError = lastSearchError ?: chSearchRes.exceptionOrNull()?.message
                break
            }
            val fItems = fj.optJSONArray("items") ?: JSONArray()
            val pageChannelIds = mutableListOf<String>()
            for (i in 0 until fItems.length()) {
                val item = fItems.optJSONObject(i) ?: continue
                val cid = item.optJSONObject("id")?.optString("channelId").orEmpty()
                    .ifBlank { item.optJSONObject("snippet")?.optString("channelId").orEmpty() }
                if (cid.isNotBlank()) pageChannelIds.add(cid)
            }
            processCandidates(pageChannelIds)
            chNextToken = fj.optString("nextPageToken").takeIf { it.isNotBlank() }
            if (chNextToken == null) break
        }

        if (matchedChannels.isEmpty() && lastSearchError != null && checkedChannelIds.isEmpty()) {
            return 502 to JSONObject().put("ok", false).put("error", lastSearchError).toString()
        }

        val filtered = if (filters.requireChannelLink && filters.requireRecentLink) {
            matchedChannels.sortedByDescending {
                (if (it.linkInChannelDescription) 1 else 0) + (if (it.linkInRecentVideos) 1 else 0)
            }
        } else {
            matchedChannels
        }.take(targetCount)
        val payload = JSONObject()
            .put("ok", true)
            .put("channels", JSONArray(gson.toJson(filtered)))
            .toString()
        return 200 to payload
    }

    private fun enrichChannel(item: JSONObject, apiKey: String): YouTubeChannel {
        val snippet = item.optJSONObject("snippet")
        val stats = item.optJSONObject("statistics")
        val contentDetails = item.optJSONObject("contentDetails")
        val desc = snippet?.optString("description").orEmpty()
        val channelLinks = TelegramLinkExtractor.extractPersonalLinks(desc)
        val uploadsId = contentDetails?.optJSONObject("relatedPlaylists")?.optString("uploads").orEmpty()
        val videoLinks = if (uploadsId.isNotBlank()) {
            fetchRecentVideoTelegramLinks(uploadsId, apiKey)
        } else emptyList()

        val allLinks = (channelLinks + videoLinks).distinct()
        val linkSource = when {
            channelLinks.isNotEmpty() && videoLinks.isNotEmpty() -> "Описание и видео"
            channelLinks.isNotEmpty() -> "Описание канала"
            videoLinks.isNotEmpty() -> "Недавние видео"
            else -> "none"
        }

        val hiddenSubs = stats?.optBoolean("hiddenSubscriberCount", false) ?: false
        val subs = if (hiddenSubs) 0L else stats?.optString("subscriberCount")?.toLongOrNull() ?: 0L
        val thumbs = snippet?.optJSONObject("thumbnails")
        val thumbUrl = thumbs?.optJSONObject("high")?.optString("url")
            ?.ifBlank { thumbs.optJSONObject("medium")?.optString("url") }
            ?.ifBlank { thumbs.optJSONObject("default")?.optString("url") }
            .orEmpty()

        return YouTubeChannel(
            channelId = item.optString("id"),
            title = snippet?.optString("title").orEmpty(),
            description = desc,
            thumbnailUrl = thumbUrl,
            subscriberCount = subs,
            videoCount = stats?.optString("videoCount")?.toLongOrNull() ?: 0L,
            viewCount = stats?.optString("viewCount")?.toLongOrNull() ?: 0L,
            publishedAt = snippet?.optString("publishedAt").orEmpty(),
            customUrl = snippet?.optString("customUrl")?.takeIf { it.isNotBlank() },
            extractedLinks = allLinks,
            linkSource = linkSource,
            linkInChannelDescription = channelLinks.isNotEmpty(),
            linkInRecentVideos = videoLinks.isNotEmpty()
        )
    }

    private fun fetchShortVideoIds(videoIds: List<String>, apiKey: String): Set<String> {
        if (videoIds.isEmpty()) return emptySet()
        return runCatching {
            val json = callGoogleYouTube(
                endpoint = "videos",
                params = mapOf("part" to "contentDetails", "id" to videoIds.take(50).joinToString(",")),
                apiKey = apiKey
            ).getOrNull() ?: return emptySet()

            val items = json.optJSONArray("items") ?: return emptySet()
            val shorts = mutableSetOf<String>()
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val dur = obj.optJSONObject("contentDetails")?.optString("duration")
                if (id.isNotBlank() && isShortDuration(dur)) {
                    shorts.add(id)
                }
            }
            shorts
        }.getOrDefault(emptySet())
    }

    private fun fetchRecentVideoTelegramLinks(uploadsId: String, apiKey: String): List<String> {
        return runCatching {
            val playlist = callGoogleYouTube(
                endpoint = "playlistItems",
                params = mapOf(
                    "part" to "snippet,contentDetails",
                    "playlistId" to uploadsId,
                    "maxResults" to "12"
                ),
                apiKey = apiKey
            ).getOrNull() ?: return emptyList()

            val items = playlist.optJSONArray("items") ?: return emptyList()
            val vids = mutableListOf<String>()
            val entryPairs = mutableListOf<Pair<String, String>>()
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val sn = obj.optJSONObject("snippet")
                val vid = sn?.optJSONObject("resourceId")?.optString("videoId").orEmpty()
                    .ifBlank { obj.optJSONObject("contentDetails")?.optString("videoId").orEmpty() }
                val desc = sn?.optString("description").orEmpty()
                if (vid.isNotBlank()) vids.add(vid)
                if (desc.isNotBlank()) entryPairs.add(vid to desc)
            }

            val shortIds = fetchShortVideoIds(vids.distinct(), apiKey)
            val orderedDescs = (
                entryPairs.filter { it.first !in shortIds } +
                    entryPairs.filter { it.first in shortIds }
                ).take(8)

            val links = linkedSetOf<String>()
            for ((_, desc) in orderedDescs) {
                links.addAll(TelegramLinkExtractor.extractPersonalLinks(desc))
            }
            links.toList()
        }.getOrDefault(emptyList())
    }

    private fun callGoogleYouTube(
        endpoint: String,
        params: Map<String, String>,
        apiKey: String
    ): Result<JSONObject> {
        val hosts = listOf(
            "https://www.googleapis.com/youtube/v3",
            "https://youtube.googleapis.com/youtube/v3"
        )
        var lastError: Exception = IOException("Не удалось подключиться к YouTube API")

        for (base in hosts) {
            val urlBuilder = "$base/$endpoint".toHttpUrl().newBuilder()
            params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
            urlBuilder.addQueryParameter("key", apiKey)
            val fullUrl = urlBuilder.build()

            val firstAttempt = executeHttpGet(fullUrl, includeAndroidHeaders = false)
            if (firstAttempt.isSuccess) return firstAttempt

            val err = firstAttempt.exceptionOrNull()
            if (err is AndroidKeyBlockedException) {
                val androidAttempt = executeHttpGet(fullUrl, includeAndroidHeaders = true)
                if (androidAttempt.isSuccess) return androidAttempt
                lastError = (androidAttempt.exceptionOrNull() as? Exception) ?: Exception(err.message)
                return Result.failure(lastError)
            }

            if (err is DefinitiveGoogleApiException) {
                return Result.failure(err)
            }

            if (err is Exception) {
                lastError = err
            }
        }
        return Result.failure(lastError)
    }

    private fun executeHttpGet(url: HttpUrl, includeAndroidHeaders: Boolean): Result<JSONObject> {
        return try {
            val reqBuilder = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .header("User-Agent", "Clientify/1.4")

            if (includeAndroidHeaders) {
                reqBuilder.header("X-Android-Package", packageName)
                if (!certSha1.isNullOrBlank()) {
                    reqBuilder.header("X-Android-Cert", certSha1)
                }
            }

            externalClient.newCall(reqBuilder.build()).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val json = JSONObject(bodyStr.ifBlank { "{}" })
                    Result.success(json)
                } else {
                    val parsed = parseGoogleHttpError(resp.code, bodyStr)
                    Result.failure(parsed)
                }
            }
        } catch (_: SocketTimeoutException) {
            Result.failure(
                IOException("Превышено время ожидания ответа от Google API. Проверьте подключение к интернету или отключите блокирующий VPN/прокси.")
            )
        } catch (_: UnknownHostException) {
            Result.failure(
                IOException("Нет ответа от DNS / серверов Google. Проверьте интернет или смените сеть.")
            )
        } catch (e: Exception) {
            Result.failure(IOException("Сетевая ошибка: ${e.message ?: "нет подключения"}"))
        }
    }

    private fun parseGoogleHttpError(code: Int, rawBody: String): Exception {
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

        if (message.contains("API_KEY_ANDROID_APP_BLOCKED", ignoreCase = true) ||
            message.contains("Android client application", ignoreCase = true)
        ) {
            return AndroidKeyBlockedException(
                "Ограничение Android-приложения в Google Cloud блокирует запрос. Выберите «Без ограничений» для ключа или проверьте SHA-1."
            )
        }

        return when {
            reason == "keyInvalid" || message.contains("API key not valid", ignoreCase = true) ->
                DefinitiveGoogleApiException("Неверный YouTube API ключ. Проверьте ключ без пробелов и кавычек.")
            reason == "accessNotConfigured" || message.contains("has not been used", ignoreCase = true) || message.contains("disabled", ignoreCase = true) ->
                DefinitiveGoogleApiException("YouTube Data API v3 не включён в Google Cloud Console для этого ключа.")
            reason == "quotaExceeded" || reason == "dailyLimitExceeded" ->
                DefinitiveGoogleApiException("Дневная квота YouTube Data API v3 в Google Cloud исчерпана.")
            reason == "ipRefererBlocked" ->
                DefinitiveGoogleApiException("Ограничение IP/реферера на ключе Google Cloud блокирует запросы с телефона. Снимите ограничение в Console.")
            code == 404 ->
                IOException("Сервер API вернул 404${if (message.isNotBlank()) ": $message" else ""}")
            message.isNotBlank() ->
                DefinitiveGoogleApiException("YouTube API ($code): $message")
            else ->
                IOException("Ошибка YouTube API: HTTP $code")
        }
    }

    private class AndroidKeyBlockedException(msg: String) : Exception(msg)
    private class DefinitiveGoogleApiException(msg: String) : Exception(msg)

    private fun sanitizeKey(raw: String): String {
        return raw.filter {
            !it.isWhitespace() && it != '"' && it != '\'' &&
                it != '\u200B' && it != '\u200C' && it != '\u200D' && it != '\uFEFF'
        }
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

    private fun readUntilHeaderEnd(input: BufferedInputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        var state = 0
        while (true) {
            val b = input.read()
            if (b == -1) return if (out.size() == 0) null else out.toByteArray()
            out.write(b)
            state = when {
                state == 0 && b == '\r'.code -> 1
                state == 1 && b == '\n'.code -> 2
                state == 2 && b == '\r'.code -> 3
                state == 3 && b == '\n'.code -> return out.toByteArray()
                b == '\r'.code -> 1
                else -> 0
            }
            if (out.size() > 65536) return null
        }
    }

    private fun readExactBytes(input: BufferedInputStream, length: Int): ByteArray {
        val buf = ByteArray(length)
        var readTotal = 0
        while (readTotal < length) {
            val n = input.read(buf, readTotal, length - readTotal)
            if (n <= 0) break
            readTotal += n
        }
        return if (readTotal == length) buf else buf.copyOf(readTotal)
    }

    private fun writeJsonResponse(socket: Socket, statusCode: Int, json: String) {
        val reason = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            404 -> "Not Found"
            502 -> "Bad Gateway"
            else -> "Error"
        }
        val bodyBytes = json.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 ").append(statusCode).append(' ').append(reason).append("\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ").append(bodyBytes.size).append("\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }.toByteArray(Charsets.US_ASCII)

        val out = socket.getOutputStream()
        out.write(headers)
        out.write(bodyBytes)
        out.flush()
    }

    @Suppress("DEPRECATION")
    private fun getSigningSha1(context: Context): String? {
        return try {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                info.signingInfo?.apkContentsSigners
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                info.signatures
            }
            val cert = signatures?.firstOrNull()?.toByteArray() ?: return null
            val digest = MessageDigest.getInstance("SHA-1").digest(cert)
            digest.joinToString("") { "%02X".format(it) }
        } catch (_: Exception) {
            null
        }
    }
}
