package com.clientify.data.backend

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.clientify.data.api.SmartDns
import com.clientify.data.telegram.TdHandleInspection
import com.clientify.data.telegram.TdLibManager
import com.clientify.data.util.ExtractedTgCandidates
import com.clientify.data.util.TelegramLinkExtractor
import kotlinx.coroutines.runBlocking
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalBackendServer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tdLibManager: TdLibManager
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

    private val tgWebClient: OkHttpClient = OkHttpClient.Builder()
        .dns(SmartDns)
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(false)
        .build()

    private enum class TgEntityKind { PERSONAL, CHANNEL, BOT, UNKNOWN }

    private data class TgResolution(
        val kind: TgEntityKind,
        val bioHandles: List<String> = emptyList()
    )

    private class TgSearchContext(
        val cache: ConcurrentHashMap<String, TgResolution> = ConcurrentHashMap(),
        val webNetworkFailures: AtomicInteger = AtomicInteger(0),
        val webHasSucceeded: AtomicBoolean = AtomicBoolean(false)
    )

    private data class ResolvedSourceResult(
        val directDmLinks: List<String>,
        val tgkBioDmLinks: List<String>,
        val fallbackTgkLinks: List<String>
    )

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
        val tgContext = TgSearchContext()

        fun matchesQuickPreFilter(chObj: JSONObject): Boolean {
            val stats = chObj.optJSONObject("statistics")
            val hiddenSubs = stats?.optBoolean("hiddenSubscriberCount", false) ?: false
            val subs = if (hiddenSubs) 0L else stats?.optString("subscriberCount")?.toLongOrNull() ?: 0L
            if (filters.minSubs > 0 && subs < filters.minSubs) return false
            if (filters.maxSubs != null && subs > filters.maxSubs) return false
            // Pre-reject by channel bio ONLY when recent video links are not allowed as an alternative
            if (filters.requireChannelLink && !filters.requireRecentLink) {
                val desc = chObj.optJSONObject("snippet")?.optString("description").orEmpty()
                if (!TelegramLinkExtractor.hasAnyTelegramReference(desc)) return false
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
                        enrichPool.submit(Callable { enrichChannel(chObj, apiKey, tgContext) })
                    }
                    futures.mapNotNull { f -> runCatching { f.get(24, TimeUnit.SECONDS) }.getOrNull() }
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

    private fun enrichChannel(
        item: JSONObject,
        apiKey: String,
        tgContext: TgSearchContext
    ): YouTubeChannel {
        val snippet = item.optJSONObject("snippet")
        val stats = item.optJSONObject("statistics")
        val contentDetails = item.optJSONObject("contentDetails")
        val desc = snippet?.optString("description").orEmpty()

        val descCandidates = TelegramLinkExtractor.extractCandidates(desc)
        val descResolved = resolveCandidateGroup(descCandidates, tgContext)

        val uploadsId = contentDetails?.optJSONObject("relatedPlaylists")?.optString("uploads").orEmpty()
        val videoCandidates = if (uploadsId.isNotBlank()) {
            fetchRecentVideoTelegramCandidates(uploadsId, apiKey)
        } else {
            ExtractedTgCandidates(emptyList(), emptyList())
        }
        val videoResolved = resolveCandidateGroup(videoCandidates, tgContext)

        val primaryDmLinks = distinctLinksCaseInsensitive(
            descResolved.directDmLinks +
                videoResolved.directDmLinks +
                descResolved.tgkBioDmLinks +
                videoResolved.tgkBioDmLinks
        )
        val fallbackTgkLinks = distinctLinksCaseInsensitive(
            descResolved.fallbackTgkLinks + videoResolved.fallbackTgkLinks
        )
        val allLinks = if (primaryDmLinks.isNotEmpty()) primaryDmLinks else fallbackTgkLinks

        val hasInDesc = descResolved.directDmLinks.isNotEmpty() ||
            descResolved.tgkBioDmLinks.isNotEmpty() ||
            (primaryDmLinks.isEmpty() && descResolved.fallbackTgkLinks.isNotEmpty())
        val hasInVideos = videoResolved.directDmLinks.isNotEmpty() ||
            videoResolved.tgkBioDmLinks.isNotEmpty() ||
            (primaryDmLinks.isEmpty() && videoResolved.fallbackTgkLinks.isNotEmpty())

        val usedDirect = descResolved.directDmLinks.isNotEmpty() || videoResolved.directDmLinks.isNotEmpty()
        val usedTgkBio = descResolved.tgkBioDmLinks.isNotEmpty() || videoResolved.tgkBioDmLinks.isNotEmpty()

        val linkSource = when {
            usedTgkBio && usedDirect -> when {
                hasInDesc && hasInVideos -> "Описание и видео + ТГК"
                hasInDesc -> "Описание + ТГК"
                else -> "Видео + ТГК"
            }
            usedTgkBio -> when {
                hasInDesc && hasInVideos -> "Описание и видео (ТГК)"
                hasInDesc -> "Из ТГК (описание)"
                else -> "Из ТГК (видео)"
            }
            primaryDmLinks.isEmpty() && allLinks.isNotEmpty() -> "ТГК (без лички)"
            hasInDesc && hasInVideos -> "Описание и видео"
            hasInDesc -> "Описание канала"
            hasInVideos -> "Недавние видео"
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
            linkInChannelDescription = hasInDesc,
            linkInRecentVideos = hasInVideos
        )
    }

    private fun distinctLinksCaseInsensitive(links: List<String>): List<String> {
        val seen = HashSet<String>()
        val out = ArrayList<String>(links.size)
        for (link in links) {
            val norm = TelegramLinkExtractor.normalizeUsername(link)?.lowercase() ?: link.lowercase()
            if (seen.add(norm)) {
                out.add(link)
            }
        }
        return out
    }

    private fun resolveCandidateGroup(
        candidates: ExtractedTgCandidates,
        ctx: TgSearchContext
    ): ResolvedSourceResult {
        if (!candidates.hasAny) {
            return ResolvedSourceResult(emptyList(), emptyList(), emptyList())
        }
        val directDm = mutableListOf<String>()
        val tgkBioDm = mutableListOf<String>()
        val fallbackTgk = mutableListOf<String>()
        val seenTgk = HashSet<String>()

        fun extractDmFromTgkBio(bioHandles: List<String>, originLower: String): List<String> {
            val found = mutableListOf<String>()
            for (b in bioHandles.take(5)) {
                val bLower = b.lowercase()
                if (bLower == originLower) continue
                val bRes = resolveTelegramHandle(b, ctx)
                when (bRes.kind) {
                    TgEntityKind.PERSONAL, TgEntityKind.UNKNOWN -> found.add("https://t.me/$b")
                    TgEntityKind.CHANNEL -> {
                        for (sub in bRes.bioHandles.take(3)) {
                            val subLower = sub.lowercase()
                            if (subLower == originLower || subLower == bLower) continue
                            val subRes = resolveTelegramHandle(sub, ctx)
                            if (subRes.kind == TgEntityKind.PERSONAL || subRes.kind == TgEntityKind.UNKNOWN) {
                                found.add("https://t.me/$sub")
                            }
                        }
                    }
                    TgEntityKind.BOT -> Unit
                }
            }
            return found
        }

        for (handle in candidates.standardHandles.take(6)) {
            val res = resolveTelegramHandle(handle, ctx)
            when (res.kind) {
                TgEntityKind.PERSONAL, TgEntityKind.UNKNOWN -> {
                    directDm.add("https://t.me/$handle")
                }
                TgEntityKind.BOT -> Unit
                TgEntityKind.CHANNEL -> {
                    val lower = handle.lowercase()
                    if (seenTgk.add(lower)) {
                        val bioDms = extractDmFromTgkBio(res.bioHandles, lower)
                        if (bioDms.isNotEmpty()) {
                            tgkBioDm.addAll(bioDms)
                        } else {
                            fallbackTgk.add("https://t.me/$handle")
                        }
                    }
                }
            }
        }

        for (handle in candidates.channelOnlyHandles.take(4)) {
            val lower = handle.lowercase()
            if (!seenTgk.add(lower)) continue
            val res = resolveTelegramHandle(handle, ctx)
            if (res.kind == TgEntityKind.BOT) continue
            val bioDms = extractDmFromTgkBio(res.bioHandles, lower)
            if (bioDms.isNotEmpty()) {
                tgkBioDm.addAll(bioDms)
            } else {
                fallbackTgk.add("https://t.me/$handle")
            }
        }

        return ResolvedSourceResult(
            directDmLinks = distinctLinksCaseInsensitive(directDm),
            tgkBioDmLinks = distinctLinksCaseInsensitive(tgkBioDm),
            fallbackTgkLinks = distinctLinksCaseInsensitive(fallbackTgk)
        )
    }

    private fun resolveTelegramHandle(handle: String, ctx: TgSearchContext): TgResolution {
        val key = handle.lowercase()
        ctx.cache[key]?.let { return it }

        var resolution = fetchTelegramWebResolution(handle, ctx)
        if (resolution.kind == TgEntityKind.UNKNOWN && tdLibManager.isReady()) {
            resolution = inspectViaTdLib(handle)
        }
        ctx.cache.putIfAbsent(key, resolution)
        return resolution
    }

    private fun inspectViaTdLib(handle: String): TgResolution {
        val inspection = runCatching {
            runBlocking { tdLibManager.inspectPublicHandle(handle) }
        }.getOrDefault(TdHandleInspection.Unknown)

        return when (inspection) {
            TdHandleInspection.Personal -> TgResolution(TgEntityKind.PERSONAL)
            TdHandleInspection.BotOrDeleted -> TgResolution(TgEntityKind.BOT)
            TdHandleInspection.Unknown -> TgResolution(TgEntityKind.UNKNOWN)
            is TdHandleInspection.Channel -> {
                val handles = extractBioHandles(inspection.bioText, selfHandle = handle)
                TgResolution(TgEntityKind.CHANNEL, handles)
            }
        }
    }

    private fun fetchTelegramWebResolution(handle: String, ctx: TgSearchContext): TgResolution {
        if (!ctx.webHasSucceeded.get() && ctx.webNetworkFailures.get() >= 4) {
            return TgResolution(TgEntityKind.UNKNOWN)
        }

        return try {
            val req = Request.Builder()
                .url("https://t.me/$handle")
                .get()
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "ru,en;q=0.9")
                .build()

            tgWebClient.newCall(req).execute().use { resp ->
                ctx.webHasSucceeded.set(true)
                ctx.webNetworkFailures.set(0)
                if (!resp.isSuccessful) {
                    return TgResolution(TgEntityKind.UNKNOWN)
                }
                val body = resp.body?.string().orEmpty()
                if (body.isBlank() || !body.contains("tgme_page_title")) {
                    return TgResolution(TgEntityKind.UNKNOWN)
                }

                val extraRaw = Regex(
                    "<div class=\"tgme_page_extra\"[^>]*>(.*?)</div>",
                    setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
                ).find(body)?.groupValues?.getOrNull(1).orEmpty()
                val extraText = unescapeHtml(extraRaw.replace(Regex("<[^>]+>"), " ")).trim()

                val hasPreview = body.contains("tgme_page_context_link") ||
                    body.contains("Preview channel", ignoreCase = true)
                val isChannelOrGroup = hasPreview ||
                    extraText.contains("subscribers", ignoreCase = true) ||
                    extraText.contains("members", ignoreCase = true)

                val isBot = !isChannelOrGroup && (
                    extraText.contains("monthly users", ignoreCase = true) ||
                        (extraText.trim().lowercase().endsWith("bot") &&
                            body.contains("tgme_action_button_new"))
                    )
                if (isBot) {
                    return TgResolution(TgEntityKind.BOT)
                }

                if (!isChannelOrGroup) {
                    return if (extraText.startsWith("@")) {
                        TgResolution(TgEntityKind.PERSONAL)
                    } else {
                        TgResolution(TgEntityKind.UNKNOWN)
                    }
                }

                val descHtml = Regex(
                    "<div class=\"tgme_page_description\"[^>]*>(.*?)</div>",
                    setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
                ).find(body)?.groupValues?.getOrNull(1).orEmpty()

                val hrefs = Regex(
                    "href=[\"']([^\"']+)[\"']",
                    RegexOption.IGNORE_CASE
                ).findAll(descHtml).map { unescapeHtml(it.groupValues[1]) }.toList()

                val descText = unescapeHtml(
                    descHtml
                        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                        .replace(Regex("<[^>]+>"), " ")
                )

                val ogDesc = Regex(
                    "<meta\\s+property=[\"']og:description[\"']\\s+content=[\"']([^\"']*)[\"']",
                    RegexOption.IGNORE_CASE
                ).find(body)?.groupValues?.getOrNull(1).orEmpty()

                val combinedBio = buildString {
                    append(descText)
                    if (hrefs.isNotEmpty()) {
                        append('\n').append(hrefs.joinToString("\n"))
                    }
                    if (isBlank() && ogDesc.isNotBlank()) {
                        append(unescapeHtml(ogDesc))
                    }
                }

                val bioHandles = extractBioHandles(combinedBio, selfHandle = handle)
                TgResolution(TgEntityKind.CHANNEL, bioHandles)
            }
        } catch (_: Exception) {
            ctx.webNetworkFailures.incrementAndGet()
            TgResolution(TgEntityKind.UNKNOWN)
        }
    }

    private fun extractBioHandles(text: String, selfHandle: String): List<String> {
        if (text.isBlank()) return emptyList()
        val selfLower = selfHandle.lowercase()
        val candidates = TelegramLinkExtractor.extractCandidates(text)
        val seen = HashSet<String>()
        val out = ArrayList<String>()
        for (h in candidates.standardHandles + candidates.channelOnlyHandles) {
            val lower = h.lowercase()
            if (lower != selfLower && seen.add(lower)) {
                out.add(h)
            }
        }
        return out
    }

    private fun unescapeHtml(input: String): String {
        if (input.isEmpty() || !input.contains('&')) return input
        var out = input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#039;", "'")
            .replace("&#x27;", "'")
            .replace("&nbsp;", " ")
        out = Regex("&#(\\d+);").replace(out) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null && code in 32..0x10FFFF) String(Character.toChars(code)) else m.value
        }
        return out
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

    private fun fetchRecentVideoTelegramCandidates(uploadsId: String, apiKey: String): ExtractedTgCandidates {
        return runCatching {
            val playlist = callGoogleYouTube(
                endpoint = "playlistItems",
                params = mapOf(
                    "part" to "snippet,contentDetails",
                    "playlistId" to uploadsId,
                    "maxResults" to "12"
                ),
                apiKey = apiKey
            ).getOrNull() ?: return ExtractedTgCandidates(emptyList(), emptyList())

            val items = playlist.optJSONArray("items") ?: return ExtractedTgCandidates(emptyList(), emptyList())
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

            val stdSeen = HashSet<String>()
            val stdOut = mutableListOf<String>()
            val chSeen = HashSet<String>()
            val chOut = mutableListOf<String>()
            for ((_, desc) in orderedDescs) {
                val c = TelegramLinkExtractor.extractCandidates(desc)
                for (h in c.standardHandles) {
                    if (stdSeen.add(h.lowercase())) stdOut.add(h)
                }
                for (h in c.channelOnlyHandles) {
                    val lower = h.lowercase()
                    if (lower !in stdSeen && chSeen.add(lower)) chOut.add(h)
                }
            }
            ExtractedTgCandidates(stdOut, chOut)
        }.getOrDefault(ExtractedTgCandidates(emptyList(), emptyList()))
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
