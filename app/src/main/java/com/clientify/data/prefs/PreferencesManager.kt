package com.clientify.data.prefs

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.clientify.data.util.CryptoUtils
import com.clientify.domain.model.CachedSearchBundle
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "clientify_prefs")

class PreferencesManager(private val context: Context) {
    private val gson = Gson()

    companion object {
        val YOUTUBE_API_KEY = stringPreferencesKey("youtube_api_key")
        val DAILY_LIMIT = intPreferencesKey("daily_limit")
        val USED_TODAY = intPreferencesKey("used_today")
        val PT_DATE = stringPreferencesKey("pt_date")
        val THEME_MODE = stringPreferencesKey("theme_mode")

        // Encrypted Telegram MTProto config & session metadata
        val TELEGRAM_API_ID = intPreferencesKey("telegram_api_id")
        val TELEGRAM_API_HASH_ENC = stringPreferencesKey("telegram_api_hash_enc")
        val TDLIB_DB_KEY_ENC = stringPreferencesKey("tdlib_db_key_enc")
        val TELEGRAM_PHONE_ENC = stringPreferencesKey("telegram_phone_enc")
        val TELEGRAM_SESSION_ACTIVE = stringPreferencesKey("telegram_session_meta_enc")

        // Outreach campaign settings
        val DELAY_MIN_SEC = intPreferencesKey("delay_min_sec")
        val DELAY_MAX_SEC = intPreferencesKey("delay_max_sec")
        val DEFAULT_TEMPLATE_ID = longPreferencesKey("default_template_id")
        val DEFAULT_TEMPLATES_SEEDED = booleanPreferencesKey("default_templates_seeded")

        // Offline search cache
        val CACHED_SEARCH_JSON = stringPreferencesKey("cached_search_json")
    }

    val youtubeApiKey: Flow<String> = context.dataStore.data.map { it[YOUTUBE_API_KEY] ?: "" }
    val dailyLimit: Flow<Int> = context.dataStore.data.map { it[DAILY_LIMIT] ?: 15 }
    val usedToday: Flow<Int> = context.dataStore.data.map { it[USED_TODAY] ?: 0 }
    val ptDate: Flow<String> = context.dataStore.data.map { it[PT_DATE] ?: "" }
    val themeMode: Flow<String> = context.dataStore.data.map { it[THEME_MODE] ?: "dark" }

    val telegramApiId: Flow<Int> = context.dataStore.data.map { it[TELEGRAM_API_ID] ?: 0 }
    val telegramApiHash: Flow<String> = context.dataStore.data.map { prefs ->
        CryptoUtils.decrypt(prefs[TELEGRAM_API_HASH_ENC] ?: "")
    }
    val telegramPhone: Flow<String> = context.dataStore.data.map { prefs ->
        CryptoUtils.decrypt(prefs[TELEGRAM_PHONE_ENC] ?: "")
    }
    val delayMinSec: Flow<Int> = context.dataStore.data.map { it[DELAY_MIN_SEC] ?: 20 }
    val delayMaxSec: Flow<Int> = context.dataStore.data.map { it[DELAY_MAX_SEC] ?: 30 }
    val defaultTemplateId: Flow<Long> = context.dataStore.data.map { it[DEFAULT_TEMPLATE_ID] ?: -1L }
    val defaultTemplatesSeeded: Flow<Boolean> = context.dataStore.data.map { it[DEFAULT_TEMPLATES_SEEDED] ?: false }

    val cachedSearch: Flow<CachedSearchBundle?> = context.dataStore.data.map { prefs ->
        val raw = prefs[CACHED_SEARCH_JSON] ?: return@map null
        try {
            gson.fromJson(raw, CachedSearchBundle::class.java)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun setYoutubeApiKey(key: String) {
        val clean = key.filter { !it.isWhitespace() && it != '"' && it != '\'' && it != '\u200B' && it != '\u200C' && it != '\u200D' && it != '\uFEFF' }
        context.dataStore.edit { it[YOUTUBE_API_KEY] = clean }
    }

    suspend fun setDailyLimit(limit: Int) {
        context.dataStore.edit { it[DAILY_LIMIT] = limit.coerceIn(1, 500) }
    }

    suspend fun setUsedToday(count: Int) {
        context.dataStore.edit { it[USED_TODAY] = count.coerceAtLeast(0) }
    }

    suspend fun setPtDate(date: String) {
        context.dataStore.edit { it[PT_DATE] = date }
    }

    suspend fun resetQuotaToday() {
        context.dataStore.edit { it[USED_TODAY] = 0 }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[THEME_MODE] = mode }
    }

    suspend fun setTelegramCredentials(apiId: Int, apiHash: String) {
        val encHash = CryptoUtils.encrypt(apiHash.trim())
        context.dataStore.edit {
            it[TELEGRAM_API_ID] = apiId
            it[TELEGRAM_API_HASH_ENC] = encHash
        }
    }

    suspend fun setTelegramPhone(phone: String) {
        val encPhone = CryptoUtils.encrypt(phone.trim())
        context.dataStore.edit { it[TELEGRAM_PHONE_ENC] = encPhone }
    }

    suspend fun saveEncryptedSessionMeta(meta: String) {
        val enc = CryptoUtils.encrypt(meta)
        context.dataStore.edit { it[TELEGRAM_SESSION_ACTIVE] = enc }
    }

    suspend fun getEncryptedSessionMeta(): String {
        val raw = context.dataStore.data.first()[TELEGRAM_SESSION_ACTIVE] ?: ""
        return CryptoUtils.decrypt(raw)
    }

    suspend fun getOrCreateTdlibDbKey(): ByteArray {
        val existingEnc = context.dataStore.data.first()[TDLIB_DB_KEY_ENC] ?: ""
        val existingB64 = CryptoUtils.decrypt(existingEnc)
        if (existingB64.isNotBlank()) {
            return try {
                Base64.decode(existingB64, Base64.NO_WRAP)
            } catch (_: Exception) {
                ByteArray(32)
            }
        }
        val keyBytes = CryptoUtils.generateRandomKeyBytes(32)
        val b64 = Base64.encodeToString(keyBytes, Base64.NO_WRAP)
        val enc = CryptoUtils.encrypt(b64)
        context.dataStore.edit { it[TDLIB_DB_KEY_ENC] = enc }
        return keyBytes
    }

    suspend fun setBroadcastDelays(minSec: Int, maxSec: Int) {
        val safeMin = minSec.coerceIn(5, 180)
        val safeMax = maxSec.coerceIn(safeMin, 300)
        context.dataStore.edit {
            it[DELAY_MIN_SEC] = safeMin
            it[DELAY_MAX_SEC] = safeMax
        }
    }

    suspend fun setDefaultTemplateId(templateId: Long) {
        context.dataStore.edit { it[DEFAULT_TEMPLATE_ID] = templateId }
    }

    suspend fun markDefaultTemplatesSeeded() {
        context.dataStore.edit { it[DEFAULT_TEMPLATES_SEEDED] = true }
    }

    suspend fun saveCachedSearch(bundle: CachedSearchBundle) {
        val json = gson.toJson(bundle)
        context.dataStore.edit { it[CACHED_SEARCH_JSON] = json }
    }
}
