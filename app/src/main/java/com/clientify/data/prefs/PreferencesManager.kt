package com.clientify.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "clientify_prefs")

class PreferencesManager(private val context: Context) {
    companion object {
        val YOUTUBE_API_KEY = stringPreferencesKey("youtube_api_key")
        val DAILY_LIMIT = intPreferencesKey("daily_limit")
        val USED_TODAY = intPreferencesKey("used_today")
        val PT_DATE = stringPreferencesKey("pt_date")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val youtubeApiKey: Flow<String> = context.dataStore.data.map { it[YOUTUBE_API_KEY] ?: "" }
    val dailyLimit: Flow<Int> = context.dataStore.data.map { it[DAILY_LIMIT] ?: 5 }
    val usedToday: Flow<Int> = context.dataStore.data.map { it[USED_TODAY] ?: 0 }
    val ptDate: Flow<String> = context.dataStore.data.map { it[PT_DATE] ?: "" }
    val themeMode: Flow<String> = context.dataStore.data.map { it[THEME_MODE] ?: "dark" }

    suspend fun setYoutubeApiKey(key: String) {
        context.dataStore.edit { it[YOUTUBE_API_KEY] = key }
    }

    suspend fun setDailyLimit(limit: Int) {
        context.dataStore.edit { it[DAILY_LIMIT] = limit }
    }

    suspend fun setUsedToday(count: Int) {
        context.dataStore.edit { it[USED_TODAY] = count }
    }

    suspend fun setPtDate(date: String) {
        context.dataStore.edit { it[PT_DATE] = date }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[THEME_MODE] = mode }
    }
}
