package com.clientify.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clientify.data.db.ContactDao
import com.clientify.data.db.SearchHistoryDao
import com.clientify.data.prefs.PreferencesManager
import com.clientify.data.repository.YouTubeRepository
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.Contact
import com.clientify.domain.model.SearchFilters
import com.clientify.domain.model.SearchHistoryEntry
import com.clientify.domain.model.YouTubeChannel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val days: Int = 7,
    val count: Int = 10,
    val minSubs: Int = 0,
    val maxSubs: Int? = null,
    val lang: String = "any",
    val requireChannelLink: Boolean = false,
    val requireRecentLink: Boolean = false,
    val results: List<YouTubeChannel> = emptyList(),
    val stats: Triple<Int, Int, Int>? = null, // withTg, inDesc, inVideos
    val loading: Boolean = false,
    val error: String? = null,
    val quota: Triple<Int, Int, Int>? = null, // dailyLimit, usedToday, remaining
    val advancedOpen: Boolean = false,
    val isFromCache: Boolean = false,
    val cachedAt: Long? = null,
    val harvestMessage: String? = null
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: YouTubeRepository,
    private val prefs: PreferencesManager,
    private val searchHistoryDao: SearchHistoryDao,
    private val contactDao: ContactDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val savedUsernames: StateFlow<Set<String>> = contactDao.getAll()
        .map { list ->
            list.mapNotNull { TelegramLinkExtractor.normalizeUsername(it.contactValue)?.lowercase() }.toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    init {
        loadQuota()
        loadCachedSearchIfEmpty()
    }

    fun refreshQuota() {
        loadQuota()
    }

    private fun loadQuota() {
        viewModelScope.launch {
            val limit = prefs.dailyLimit.first()
            val used = prefs.usedToday.first()
            val ptDate = prefs.ptDate.first()
            val today = currentPtDate()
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

    private fun loadCachedSearchIfEmpty() {
        viewModelScope.launch {
            val cached = prefs.cachedSearch.first() ?: return@launch
            if (_uiState.value.results.isEmpty() && cached.channels.isNotEmpty()) {
                val withTg = cached.channels.count { it.extractedLinks.isNotEmpty() }
                val inDesc = cached.channels.count { it.linkInChannelDescription }
                val inVid = cached.channels.count { it.linkInRecentVideos }
                _uiState.value = _uiState.value.copy(
                    query = cached.query,
                    results = cached.channels,
                    stats = Triple(withTg, inDesc, inVid),
                    isFromCache = true,
                    cachedAt = cached.cachedAt
                )
            }
        }
    }

    fun updateQuery(q: String) { _uiState.value = _uiState.value.copy(query = q, error = null) }
    fun updateDays(d: Int) { _uiState.value = _uiState.value.copy(days = d) }
    fun updateCount(c: Int) { _uiState.value = _uiState.value.copy(count = c) }
    fun updateMinSubs(m: Int) { _uiState.value = _uiState.value.copy(minSubs = m) }
    fun updateMaxSubs(m: Int?) { _uiState.value = _uiState.value.copy(maxSubs = m) }
    fun updateLang(l: String) { _uiState.value = _uiState.value.copy(lang = l) }
    fun updateRequireChannelLink(v: Boolean) { _uiState.value = _uiState.value.copy(requireChannelLink = v) }
    fun updateRequireRecentLink(v: Boolean) { _uiState.value = _uiState.value.copy(requireRecentLink = v) }
    fun toggleAdvanced() { _uiState.value = _uiState.value.copy(advancedOpen = !_uiState.value.advancedOpen) }
    fun dismissHarvestMessage() { _uiState.value = _uiState.value.copy(harvestMessage = null) }

    private fun currentPtDate(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("America/Los_Angeles")
        return fmt.format(Date())
    }

    fun searchWithQuery(newQuery: String) {
        _uiState.value = _uiState.value.copy(query = newQuery, error = null)
        search()
    }

    fun searchWithHistoryEntry(entry: SearchHistoryEntry) {
        _uiState.value = _uiState.value.copy(
            query = entry.query,
            days = entry.days,
            count = entry.count,
            minSubs = entry.minSubs,
            maxSubs = entry.maxSubs,
            lang = entry.lang,
            requireChannelLink = entry.requireChannelLink,
            requireRecentLink = entry.requireRecentLink,
            error = null
        )
        search()
    }

    fun search() {
        val state = _uiState.value
        if (state.query.trim().length < 2) {
            _uiState.value = state.copy(error = "Введите тему (минимум 2 символа)")
            return
        }

        viewModelScope.launch {
            val today = currentPtDate()
            val ptDate = prefs.ptDate.first()
            val limit = prefs.dailyLimit.first()
            val currentUsed = if (ptDate == today) prefs.usedToday.first() else {
                prefs.setPtDate(today)
                prefs.setUsedToday(0)
                0
            }
            _uiState.value = _uiState.value.copy(
                quota = Triple(limit, currentUsed, (limit - currentUsed).coerceAtLeast(0))
            )
            if (currentUsed >= limit) {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = "Дневной лимит поисков ($limit) исчерпан. Увеличьте лимит или сбросьте счётчик в Опциях."
                )
                return@launch
            }

            _uiState.value = _uiState.value.copy(loading = true, error = null, harvestMessage = null)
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
                val withTg = channels.count { it.extractedLinks.isNotEmpty() }
                val inDesc = channels.count { it.linkInChannelDescription }
                val inVid = channels.count { it.linkInRecentVideos }

                _uiState.value = _uiState.value.copy(
                    results = channels,
                    stats = Triple(withTg, inDesc, inVid),
                    loading = false,
                    error = null,
                    isFromCache = false,
                    cachedAt = System.currentTimeMillis()
                )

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

    fun queueAllResultsForBroadcast() {
        val channels = _uiState.value.results
        if (channels.isEmpty()) return
        viewModelScope.launch {
            val allExisting = contactDao.getAllOnce()
            val byUsername = HashMap<String, Contact>()
            for (c in allExisting) {
                val u = TelegramLinkExtractor.normalizeUsername(c.contactValue)?.lowercase()
                if (u != null && u !in byUsername) byUsername[u] = c
            }
            val seen = HashSet<String>()
            val toInsert = mutableListOf<Contact>()
            var requeued = 0
            for (ch in channels) {
                for (link in ch.extractedLinks) {
                    val username = TelegramLinkExtractor.normalizeUsername(link) ?: continue
                    val key = username.lowercase()
                    if (!seen.add(key)) continue
                    val existing = byUsername[key]
                    if (existing == null) {
                        toInsert.add(
                            Contact(
                                channelTitle = ch.title,
                                contactValue = "@$username",
                                contactType = "telegram",
                                status = "queued",
                                notes = "${ch.linkSource} · ${ch.subscriberCount} подп."
                            )
                        )
                    } else if (existing.status != "queued") {
                        contactDao.updateStatus(existing.id, "queued", null)
                        requeued++
                    }
                }
            }
            if (toInsert.isNotEmpty()) {
                contactDao.insertAll(toInsert)
            }
            val msg = when {
                toInsert.isNotEmpty() && requeued > 0 -> "В очередь: +${toInsert.size} новых, $requeued повторно"
                toInsert.isNotEmpty() -> "Добавлено в очередь рассылки: ${toInsert.size}"
                requeued > 0 -> "Возвращено в очередь рассылки: $requeued"
                seen.isNotEmpty() -> "Все ${seen.size} контактов уже в очереди"
                else -> "В результатах нет личных Telegram-ссылок"
            }
            _uiState.value = _uiState.value.copy(harvestMessage = msg)
        }
    }

    fun harvestAllContacts() {
        val channels = _uiState.value.results
        if (channels.isEmpty()) return

        viewModelScope.launch {
            val existingUsernames = contactDao.getAllOnce()
                .mapNotNull { TelegramLinkExtractor.normalizeUsername(it.contactValue)?.lowercase() }
                .toMutableSet()

            val toInsert = mutableListOf<Contact>()
            for (ch in channels) {
                for (link in ch.extractedLinks) {
                    val username = TelegramLinkExtractor.normalizeUsername(link) ?: continue
                    val key = username.lowercase()
                    if (existingUsernames.add(key)) {
                        toInsert.add(
                            Contact(
                                channelTitle = ch.title,
                                contactValue = "@$username",
                                contactType = "telegram",
                                status = "queued",
                                notes = "${ch.linkSource} · ${ch.subscriberCount} подп."
                            )
                        )
                    }
                }
            }

            if (toInsert.isNotEmpty()) {
                contactDao.insertAll(toInsert)
                _uiState.value = _uiState.value.copy(
                    harvestMessage = "Добавлено ${toInsert.size} личных Telegram-контактов в базу"
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    harvestMessage = "Новых личных Telegram-контактов не найдено (или уже в базе)"
                )
            }
        }
    }

    fun addSingleChannelContact(channel: YouTubeChannel, link: String) {
        viewModelScope.launch {
            val username = TelegramLinkExtractor.normalizeUsername(link)
            val normalizedValue = if (username != null) "@$username" else link
            val existing = contactDao.getAllOnce().any {
                val u = TelegramLinkExtractor.normalizeUsername(it.contactValue)
                if (username != null && u != null) u.equals(username, ignoreCase = true)
                else it.contactValue.equals(normalizedValue, ignoreCase = true)
            }
            if (existing) {
                _uiState.value = _uiState.value.copy(
                    harvestMessage = "$normalizedValue уже есть в базе"
                )
            } else {
                contactDao.insert(
                    Contact(
                        channelTitle = channel.title,
                        contactValue = normalizedValue,
                        contactType = "telegram",
                        status = "queued",
                        notes = "${channel.linkSource} · ${channel.subscriberCount} подп."
                    )
                )
                _uiState.value = _uiState.value.copy(
                    harvestMessage = "Контакт $normalizedValue добавлен"
                )
            }
        }
    }

    fun clearResults() {
        _uiState.value = _uiState.value.copy(results = emptyList(), stats = null, isFromCache = false)
    }

    fun retry() {
        search()
    }
}
