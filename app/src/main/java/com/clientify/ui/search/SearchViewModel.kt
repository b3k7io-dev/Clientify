package com.clientify.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clientify.data.db.SearchHistoryDao
import com.clientify.data.prefs.PreferencesManager
import com.clientify.data.repository.YouTubeRepository
import com.clientify.domain.model.SearchFilters
import com.clientify.domain.model.SearchHistoryEntry
import com.clientify.domain.model.YouTubeChannel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val days: Int = 7,
    val count: Int = 5,
    val minSubs: Int = 0,
    val maxSubs: Int? = null,
    val lang: String = "any",
    val requireChannelLink: Boolean = false,
    val requireRecentLink: Boolean = false,
    val results: List<YouTubeChannel> = emptyList(),
    val stats: Triple<Int, Int, Int>? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val quota: Triple<Int, Int, Int>? = null, // dailyLimit, usedToday, remaining
    val advancedOpen: Boolean = false
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: YouTubeRepository,
    private val prefs: PreferencesManager,
    private val searchHistoryDao: SearchHistoryDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        loadQuota()
    }

    private fun loadQuota() {
        viewModelScope.launch {
            val limit = prefs.dailyLimit.first()
            val used = prefs.usedToday.first()
            val ptDate = prefs.ptDate.first()
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            val actualUsed = if (ptDate == today) used else 0
            if (ptDate != today) {
                prefs.setPtDate(today)
                prefs.setUsedToday(0)
            }
            _uiState.value = _uiState.value.copy(
                quota = Triple(limit, actualUsed, (limit - actualUsed).coerceAtLeast(0))
            )
        }
    }

    fun updateQuery(q: String) { _uiState.value = _uiState.value.copy(query = q) }
    fun updateDays(d: Int) { _uiState.value = _uiState.value.copy(days = d) }
    fun updateCount(c: Int) { _uiState.value = _uiState.value.copy(count = c) }
    fun updateMinSubs(m: Int) { _uiState.value = _uiState.value.copy(minSubs = m) }
    fun updateMaxSubs(m: Int?) { _uiState.value = _uiState.value.copy(maxSubs = m) }
    fun updateLang(l: String) { _uiState.value = _uiState.value.copy(lang = l) }
    fun toggleAdvanced() { _uiState.value = _uiState.value.copy(advancedOpen = !_uiState.value.advancedOpen) }

    fun search() {
        val state = _uiState.value
        if (state.query.trim().length < 2) {
            _uiState.value = state.copy(error = "Введите тему (минимум 2 символа)")
            return
        }

        viewModelScope.launch {
            _uiState.value = state.copy(loading = true, error = null)

            val filters = SearchFilters(
                query = state.query.trim(),
                days = state.days,
                count = state.count,
                minSubs = state.minSubs,
                maxSubs = state.maxSubs,
                lang = state.lang,
                requireChannelLink = state.requireChannelLink,
                requireRecentLink = state.requireRecentLink
            )

            val result = repository.searchChannels(filters)
            result.onSuccess { channels ->
                val inDesc = channels.count { it.extractedLinks.isNotEmpty() }
                _uiState.value = _uiState.value.copy(
                    results = channels,
                    stats = Triple(inDesc, 0, channels.size - inDesc),
                    loading = false,
                    error = null
                )
                // Save to history
                searchHistoryDao.insert(
                    SearchHistoryEntry(
                        query = filters.query,
                        days = filters.days,
                        count = filters.count,
                        minSubs = filters.minSubs,
                        maxSubs = filters.maxSubs,
                        lang = filters.lang,
                        requireChannelLink = filters.requireChannelLink,
                        requireRecentLink = filters.requireRecentLink,
                        resultCount = channels.size
                    )
                )
                // Update quota
                val used = prefs.usedToday.first() + 1
                prefs.setUsedToday(used)
                val limit = prefs.dailyLimit.first()
                _uiState.value = _uiState.value.copy(
                    quota = Triple(limit, used, (limit - used).coerceAtLeast(0))
                )
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = e.message ?: "Ошибка поиска"
                )
            }
        }
    }

    fun clearResults() {
        _uiState.value = _uiState.value.copy(results = emptyList(), stats = null)
    }

    fun retry() {
        search()
    }
}
