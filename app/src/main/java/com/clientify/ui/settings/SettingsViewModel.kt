package com.clientify.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clientify.data.db.ContactDao
import com.clientify.data.db.OutreachLogDao
import com.clientify.data.db.SearchHistoryDao
import com.clientify.data.db.TemplateDao
import com.clientify.data.prefs.PreferencesManager
import com.clientify.data.repository.YouTubeRepository
import com.clientify.data.telegram.TdLibManager
import com.clientify.domain.model.MessageTemplate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: PreferencesManager,
    private val youTubeRepository: YouTubeRepository,
    private val templateDao: TemplateDao,
    private val contactDao: ContactDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val outreachLogDao: OutreachLogDao,
    private val tdLibManager: TdLibManager
) : ViewModel() {

    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _keyTestStatus = MutableStateFlow<Pair<Boolean, String>?>(null)
    val keyTestStatus: StateFlow<Pair<Boolean, String>?> = _keyTestStatus.asStateFlow()

    private val _testingKey = MutableStateFlow(false)
    val testingKey: StateFlow<Boolean> = _testingKey.asStateFlow()

    private val _tgApiId = MutableStateFlow("")
    val tgApiId: StateFlow<String> = _tgApiId.asStateFlow()

    private val _tgApiHash = MutableStateFlow("")
    val tgApiHash: StateFlow<String> = _tgApiHash.asStateFlow()

    private val _delayMin = MutableStateFlow("20")
    val delayMin: StateFlow<String> = _delayMin.asStateFlow()

    private val _delayMax = MutableStateFlow("30")
    val delayMax: StateFlow<String> = _delayMax.asStateFlow()

    private val _batchSize = MutableStateFlow("3")
    val batchSize: StateFlow<String> = _batchSize.asStateFlow()

    private val _batchPauseMin = MutableStateFlow("5")
    val batchPauseMin: StateFlow<String> = _batchPauseMin.asStateFlow()

    val defaultTemplateId: StateFlow<Long> = prefs.defaultTemplateId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), -1L)

    val templates: StateFlow<List<MessageTemplate>> = templateDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _themeMode = MutableStateFlow("dark")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    init {
        viewModelScope.launch {
            _apiKey.value = prefs.youtubeApiKey.first()
            _themeMode.value = prefs.themeMode.first()
            val id = prefs.telegramApiId.first()
            _tgApiId.value = if (id > 0) id.toString() else ""
            _tgApiHash.value = prefs.telegramApiHash.first()
            _delayMin.value = prefs.delayMinSec.first().toString()
            _delayMax.value = prefs.delayMaxSec.first().toString()
            _batchSize.value = prefs.batchSize.first().toString()
            _batchPauseMin.value = prefs.batchPauseMin.first().toString()
        }
    }

    fun updateApiKey(key: String) {
        _apiKey.value = key
        _saved.value = false
        _keyTestStatus.value = null
    }

    fun saveAndValidateYoutubeKey() {
        viewModelScope.launch {
            _testingKey.value = true
            prefs.setYoutubeApiKey(_apiKey.value)
            val clean = prefs.youtubeApiKey.first()
            _apiKey.value = clean
            val res = youTubeRepository.validateApiKey(clean)
            _testingKey.value = false
            res.onSuccess { msg ->
                _keyTestStatus.value = true to "$msg (сохранено)"
                _saved.value = true
            }.onFailure { err ->
                _keyTestStatus.value = false to (err.message ?: "Ошибка проверки ключа")
            }
        }
    }

    fun updateTgApiId(v: String) {
        _tgApiId.value = v.filter { it.isDigit() }
        _saved.value = false
    }

    fun updateTgApiHash(v: String) {
        _tgApiHash.value = v
        _saved.value = false
    }

    fun updateDelayMin(v: String) {
        _delayMin.value = v.filter { it.isDigit() }
    }

    fun updateDelayMax(v: String) {
        _delayMax.value = v.filter { it.isDigit() }
    }

    fun updateBatchSize(v: String) {
        _batchSize.value = v.filter { it.isDigit() }
    }

    fun updateBatchPauseMin(v: String) {
        _batchPauseMin.value = v.filter { it.isDigit() }
    }

    fun saveAllSettings() {
        viewModelScope.launch {
            prefs.setYoutubeApiKey(_apiKey.value)
            _apiKey.value = prefs.youtubeApiKey.first()

            val parsedTgId = _tgApiId.value.toIntOrNull() ?: 0
            if (parsedTgId > 0 && _tgApiHash.value.isNotBlank()) {
                prefs.setTelegramCredentials(parsedTgId, _tgApiHash.value)
                tdLibManager.reinitializeWithCredentials()
            }

            val minD = (_delayMin.value.toIntOrNull() ?: 20).coerceIn(5, 180)
            val maxD = (_delayMax.value.toIntOrNull() ?: 30).coerceIn(minD, 300)
            _delayMin.value = minD.toString()
            _delayMax.value = maxD.toString()
            prefs.setBroadcastDelays(minD, maxD)

            val bSize = (_batchSize.value.toIntOrNull() ?: 3).coerceIn(1, 20)
            val bPause = (_batchPauseMin.value.toIntOrNull() ?: 5).coerceIn(0, 60)
            _batchSize.value = bSize.toString()
            _batchPauseMin.value = bPause.toString()
            prefs.setBatchPacing(bSize, bPause)

            _saved.value = true
            _feedbackMessage.value = "Все настройки сохранены"
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
            _themeMode.value = mode
        }
    }

    fun setDefaultTemplate(id: Long) {
        viewModelScope.launch {
            prefs.setDefaultTemplateId(id)
            _feedbackMessage.value = "Шаблон по умолчанию обновлён"
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            searchHistoryDao.deleteAll()
            _feedbackMessage.value = "История поисков очищена"
        }
    }

    fun clearContacts() {
        viewModelScope.launch {
            contactDao.deleteAll()
            outreachLogDao.deleteAll()
            _feedbackMessage.value = "Контакты и журнал очищены"
        }
    }

    fun dismissFeedback() {
        _feedbackMessage.value = null
    }
}
