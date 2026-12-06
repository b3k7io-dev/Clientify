package com.clientify.ui.broadcast

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clientify.data.db.ContactDao
import com.clientify.data.db.OutreachLogDao
import com.clientify.data.db.TemplateDao
import com.clientify.data.prefs.PreferencesManager
import com.clientify.data.telegram.OutreachCampaignManager
import com.clientify.data.telegram.TdLibManager
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.CampaignProgress
import com.clientify.domain.model.Contact
import com.clientify.domain.model.MessageTemplate
import com.clientify.domain.model.OutreachLog
import com.clientify.domain.model.TdAuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BroadcastViewModel @Inject constructor(
    private val tdLibManager: TdLibManager,
    private val campaignManager: OutreachCampaignManager,
    private val contactDao: ContactDao,
    private val templateDao: TemplateDao,
    private val outreachLogDao: OutreachLogDao,
    private val prefs: PreferencesManager
) : ViewModel() {

    val authState: StateFlow<TdAuthState> = tdLibManager.authState

    val contacts: StateFlow<List<Contact>> = contactDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val templates: StateFlow<List<MessageTemplate>> = templateDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<OutreachLog>> = outreachLogDao.getRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val delayMinSec: StateFlow<Int> = prefs.delayMinSec
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 20)

    val delayMaxSec: StateFlow<Int> = prefs.delayMaxSec
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 30)

    val batchSize: StateFlow<Int> = prefs.batchSize
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3)

    val batchPauseMin: StateFlow<Int> = prefs.batchPauseMin
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 5)

    private val _selectedTemplateId = MutableStateFlow<Long?>(null)
    val selectedTemplateId: StateFlow<Long?> = _selectedTemplateId.asStateFlow()

    private val _authActionLoading = MutableStateFlow(false)
    val authActionLoading: StateFlow<Boolean> = _authActionLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    val campaignProgress: StateFlow<CampaignProgress> = campaignManager.campaignProgress

    init {
        tdLibManager.ensureInitialized()
        viewModelScope.launch {
            combine(templateDao.getAll(), prefs.defaultTemplateId) { allTpls, defaultTplId ->
                allTpls to defaultTplId
            }.collect { (allTpls, defaultTplId) ->
                val currentId = _selectedTemplateId.value
                val validCurrent = currentId != null && allTpls.any { it.id == currentId }
                if (!validCurrent) {
                    _selectedTemplateId.value = when {
                        defaultTplId > 0 && allTpls.any { it.id == defaultTplId } -> defaultTplId
                        else -> allTpls.firstOrNull()?.id
                    }
                }
            }
        }
    }

    fun selectTemplate(id: Long) {
        _selectedTemplateId.value = id
    }

    fun saveApiCredentials(apiIdStr: String, apiHash: String) {
        val apiId = apiIdStr.trim().toIntOrNull()
        if (apiId == null || apiId <= 0 || apiHash.trim().length < 10) {
            _authError.value = "Введите корректные API ID и API Hash с my.telegram.org"
            return
        }
        viewModelScope.launch {
            _authError.value = null
            prefs.setTelegramCredentials(apiId, apiHash.trim())
            tdLibManager.reinitializeWithCredentials()
        }
    }

    fun sendPhone(phone: String) {
        viewModelScope.launch {
            _authActionLoading.value = true
            _authError.value = null
            val res = tdLibManager.sendPhoneNumber(phone)
            _authActionLoading.value = false
            res.onFailure { _authError.value = it.message ?: "Ошибка отправки номера" }
        }
    }

    fun submitCode(code: String) {
        viewModelScope.launch {
            _authActionLoading.value = true
            _authError.value = null
            val res = tdLibManager.submitCode(code)
            _authActionLoading.value = false
            res.onFailure { _authError.value = it.message ?: "Неверный код" }
        }
    }

    fun submitPassword(password: String) {
        viewModelScope.launch {
            _authActionLoading.value = true
            _authError.value = null
            val res = tdLibManager.submitPassword(password)
            _authActionLoading.value = false
            res.onFailure { _authError.value = it.message ?: "Неверный пароль 2FA" }
        }
    }

    fun retryInit() {
        _authError.value = null
        tdLibManager.reinitializeWithCredentials()
    }

    fun logoutTelegram() {
        stopCampaign()
        viewModelScope.launch {
            tdLibManager.logout()
        }
    }

    fun resetFailedToQueued() {
        if (campaignManager.isRunning()) return
        viewModelScope.launch {
            val all = contactDao.getAllOnce()
            var count = 0
            all.filter { it.status == "failed" || it.status == "skipped" }.forEach {
                contactDao.updateStatus(it.id, "queued", null)
                count++
            }
            if (count > 0) {
                campaignManager.updateIdleStatus("Ошибки возвращены в очередь: $count")
            }
        }
    }

    fun resetAllToQueued() {
        if (campaignManager.isRunning()) return
        viewModelScope.launch {
            val all = contactDao.getAllOnce()
            val tgTargets = all.filter {
                it.contactType.equals("telegram", ignoreCase = true) &&
                    TelegramLinkExtractor.normalizeUsername(it.contactValue) != null &&
                    it.status != "queued"
            }
            tgTargets.forEach { contactDao.updateStatus(it.id, "queued", null) }
            val msg = if (tgTargets.isNotEmpty()) {
                "В очередь возвращено: ${tgTargets.size}"
            } else {
                "Все контакты уже в очереди"
            }
            campaignManager.updateIdleStatus(msg, resetCounters = true)
        }
    }

    fun toggleContactQueueStatus(contact: Contact) {
        if (campaignManager.isRunning()) return
        viewModelScope.launch {
            val nextStatus = if (contact.status == "queued") "skipped" else "queued"
            contactDao.updateStatus(contact.id, nextStatus, null)
        }
    }

    fun clearLogs() {
        viewModelScope.launch { outreachLogDao.deleteAll() }
    }

    fun startCampaign() {
        campaignManager.startCampaign(_selectedTemplateId.value)
    }

    fun requeueAllAndStart() {
        campaignManager.requeueAllAndStart(_selectedTemplateId.value)
    }

    fun stopCampaign() {
        campaignManager.stopCampaign()
    }
}
