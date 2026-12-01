package com.clientify.data.repository

import com.clientify.data.backend.LocalBackendServer
import com.clientify.data.prefs.PreferencesManager
import com.clientify.domain.model.CachedSearchBundle
import com.clientify.domain.model.SearchFilters
import com.clientify.domain.model.YouTubeChannel
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeRepository @Inject constructor(
    private val localBackend: LocalBackendServer,
    private val httpClient: OkHttpClient,
    private val prefs: PreferencesManager
) {
    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun sanitizeKey(raw: String): String {
        return raw.filter {
            !it.isWhitespace() && it != '"' && it != '\'' &&
                it != '\u200B' && it != '\u200C' && it != '\u200D' && it != '\uFEFF'
        }
    }

    suspend fun validateApiKey(rawKey: String): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = sanitizeKey(rawKey)
        if (apiKey.isBlank()) {
            return@withContext Result.failure(Exception("Введите YouTube API ключ"))
        }

        return@withContext try {
            val payload = JSONObject().put("apiKey", apiKey).toString()
            val req = Request.Builder()
                .url("${localBackend.baseUrl()}/api/youtube/validate")
                .post(payload.toRequestBody(jsonMedia))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                if (resp.isSuccessful && json?.optBoolean("ok", false) == true) {
                    Result.success(json.optString("message", "Ключ действителен ✓"))
                } else {
                    val err = json?.optString("error").orEmpty()
                        .ifBlank { "Ошибка проверки ключа (${resp.code})" }
                    Result.failure(Exception(err))
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Ошибка соединения со встроенным сервером"))
        }
    }

    suspend fun searchChannels(filters: SearchFilters): Result<List<YouTubeChannel>> = withContext(Dispatchers.IO) {
        val apiKey = sanitizeKey(prefs.youtubeApiKey.first())
        if (apiKey.isBlank()) {
            return@withContext Result.failure(Exception("YouTube API ключ не указан. Перейдите в Опции."))
        }

        return@withContext try {
            val payload = JSONObject()
                .put("apiKey", apiKey)
                .put("query", filters.query)
                .put("days", filters.days)
                .put("count", filters.count)
                .put("minSubs", filters.minSubs)
                .put("maxSubs", filters.maxSubs ?: JSONObject.NULL)
                .put("lang", filters.lang)
                .put("requireChannelLink", filters.requireChannelLink)
                .put("requireRecentLink", filters.requireRecentLink)
                .toString()

            val req = Request.Builder()
                .url("${localBackend.baseUrl()}/api/youtube/search")
                .post(payload.toRequestBody(jsonMedia))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                if (resp.isSuccessful && json?.optBoolean("ok", false) == true) {
                    val arrStr = json.optJSONArray("channels")?.toString() ?: "[]"
                    val listType = object : TypeToken<List<YouTubeChannel>>() {}.type
                    val channels: List<YouTubeChannel> = gson.fromJson(arrStr, listType) ?: emptyList()
                    prefs.saveCachedSearch(
                        CachedSearchBundle(
                            query = filters.query,
                            cachedAt = System.currentTimeMillis(),
                            channels = channels
                        )
                    )
                    Result.success(channels)
                } else {
                    val err = json?.optString("error").orEmpty()
                        .ifBlank { "Ошибка поиска (${resp.code})" }
                    Result.failure(Exception(err))
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Ошибка выполнения поиска"))
        }
    }
}
