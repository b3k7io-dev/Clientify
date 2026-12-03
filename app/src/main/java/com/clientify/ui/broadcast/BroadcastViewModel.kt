package com.clientify.ui.broadcast

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clientify.data.db.ContactDao
import com.clientify.data.db.OutreachLogDao
import com.clientify.data.db.TemplateDao
import com.clientify.data.prefs.PreferencesManager
import com.clientify.data.telegram.TdLibManager
import com.clientify.data.telegram.TdSendResult
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.CampaignProgress
import com.clientify.domain.model.Contact
import com.clientify.domain.model.MessageTemplate
import com.clientify.domain.model.OutreachLog
import com.clientify.domain.model.TdAuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.random.Random

@HiltViewModel
class BroadcastViewModel @Inject constructor(
    private val tdLibManager: TdLibManager,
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

    private val _selectedTemplateId = MutableStateFlow<Long?>(null)
    val selectedTemplateId: StateFlow<Long?> = _selectedTemplateId.asStateFlow()

    private val _authActionLoading = MutableStateFlow(false)
    val authActionLoading: StateFlow<Boolean> = _authActionLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _campaignProgress = MutableStateFlow(CampaignProgress())
    val campaignProgress: StateFlow<CampaignProgress> = _campaignProgress.asStateFlow()

    private var campaignJob: Job? = null

    @Volatile
    private var stopRequested = false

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
        if (campaignJob?.isActive == true) return
        viewModelScope.launch {
            val all = contactDao.getAllOnce()
            var count = 0
            all.filter { it.status == "failed" || it.status == "skipped" }.forEach {
                contactDao.updateStatus(it.id, "queued", null)
                count++
            }
            if (count > 0) {
                _campaignProgress.value = _campaignProgress.value.copy(
                    lastMessage = "Ошибки возвращены в очередь: $count"
                )
            }
        }
    }

    fun resetAllToQueued() {
        if (campaignJob?.isActive == true) return
        viewModelScope.launch {
            val all = contactDao.getAllOnce()
            val tgTargets = all.filter {
                it.contactType.equals("telegram", ignoreCase = true) &&
                    TelegramLinkExtractor.normalizeUsername(it.contactValue) != null &&
                    it.status != "queued"
            }
            tgTargets.forEach { contactDao.updateStatus(it.id, "queued", null) }
            _campaignProgress.value = CampaignProgress(
                lastMessage = if (tgTargets.isNotEmpty()) {
                    "В очередь возвращено: ${tgTargets.size}"
                } else {
                    "Все контакты уже в очереди"
                }
            )
        }
    }

    fun toggleContactQueueStatus(contact: Contact) {
        if (campaignJob?.isActive == true) return
        viewModelScope.launch {
            val nextStatus = if (contact.status == "queued") "skipped" else "queued"
            contactDao.updateStatus(contact.id, nextStatus, null)
        }
    }

    fun clearLogs() {
        viewModelScope.launch { outreachLogDao.deleteAll() }
    }

    fun startCampaign() {
        if (campaignJob?.isActive == true) return
        if (authState.value !is TdAuthState.Ready) {
            _campaignProgress.value = _campaignProgress.value.copy(
                lastMessage = "Сначала авторизуйтесь в Telegram"
            )
            return
        }
        campaignJob = viewModelScope.launch {
            runCampaignInternal()
        }
    }

    fun requeueAllAndStart() {
        if (campaignJob?.isActive == true) return
        if (authState.value !is TdAuthState.Ready) {
            _campaignProgress.value = _campaignProgress.value.copy(
                lastMessage = "Сначала авторизуйтесь в Telegram"
            )
            return
        }
        campaignJob = viewModelScope.launch {
            val all = contactDao.getAllOnce()
            all.filter {
                it.contactType.equals("telegram", ignoreCase = true) &&
                    TelegramLinkExtractor.normalizeUsername(it.contactValue) != null &&
                    it.status != "queued"
            }.forEach { contact ->
                contactDao.updateStatus(contact.id, "queued", null)
            }
            runCampaignInternal()
        }
    }

    private suspend fun runCampaignInternal() {
        val allTemplates = templateDao.getAllOnce()
        val tpl = allTemplates.find { it.id == _selectedTemplateId.value } ?: allTemplates.firstOrNull()
        if (tpl == null) {
            _campaignProgress.value = _campaignProgress.value.copy(
                lastMessage = "Создайте хотя бы один шаблон во вкладке Лиды"
            )
            campaignJob = null
            return
        }
        val queue = contactDao.getAllOnce().filter {
            it.status == "queued" &&
                it.contactType.equals("telegram", ignoreCase = true) &&
                TelegramLinkExtractor.normalizeUsername(it.contactValue) != null
        }
        if (queue.isEmpty()) {
            _campaignProgress.value = _campaignProgress.value.copy(
                lastMessage = "В очереди нет контактов со статусом «Очередь»"
            )
            campaignJob = null
            return
        }

        val minDelay = prefs.delayMinSec.first().coerceIn(5, 180)
        val maxDelay = prefs.delayMaxSec.first().coerceIn(minDelay, 300)
        stopRequested = false
        var sent = 0
        var failed = 0
        var fatalErr: String? = null

        _campaignProgress.value = CampaignProgress(
            running = true,
            total = queue.size,
            processed = 0,
            sentCount = 0,
            failedCount = 0,
            lastMessage = "Старт рассылки: ${queue.size} получателей"
        )

        try {
            for ((index, contact) in queue.withIndex()) {
                if (stopRequested) {
                    _campaignProgress.value = _campaignProgress.value.copy(
                        lastMessage = "Рассылка остановлена пользователем"
                    )
                    break
                }
                val handle = TelegramLinkExtractor.formatHandle(contact.contactValue)
                _campaignProgress.value = _campaignProgress.value.copy(
                    currentContact = handle,
                    lastMessage = "Отправка $handle (${index + 1}/${queue.size})..."
                )
                val renderedBody = renderTemplate(tpl.body, contact)
                var result = tdLibManager.sendToPersonalUsername(contact.contactValue, renderedBody)

                if (result is TdSendResult.FloodWait) {
                    val waitSec = (result.seconds + 2).coerceIn(5, 300)
                    for (rem in waitSec downTo 1) {
                        if (stopRequested) break
                        _campaignProgress.value = _campaignProgress.value.copy(
                            floodWaitSec = rem,
                            lastMessage = "FloodWait от Telegram: пауза $rem сек..."
                        )
                        delay(1000L)
                    }
                    _campaignProgress.value = _campaignProgress.value.copy(floodWaitSec = 0)
                    if (!stopRequested) {
                        result = tdLibManager.sendToPersonalUsername(contact.contactValue, renderedBody)
                    }
                }

                val now = System.currentTimeMillis()
                when (result) {
                    is TdSendResult.Sent -> {
                        sent++
                        contactDao.updateStatus(contact.id, "sent", now)
                        outreachLogDao.insert(
                            OutreachLog(
                                contactId = contact.id,
                                channelTitle = contact.channelTitle,
                                contactValue = handle,
                                templateName = tpl.name,
                                status = "sent",
                                detail = result.detail,
                                timestamp = now
                            )
                        )
                        _campaignProgress.value = _campaignProgress.value.copy(
                            processed = index + 1,
                            sentCount = sent,
                            lastMessage = "Отправлено $handle"
                        )
                    }
                    is TdSendResult.Skipped -> {
                        failed++
                        contactDao.updateStatus(contact.id, "skipped", null)
                        outreachLogDao.insert(
                            OutreachLog(
                                contactId = contact.id,
                                channelTitle = contact.channelTitle,
                                contactValue = handle,
                                templateName = tpl.name,
                                status = "skipped",
                                detail = result.reason,
                                timestamp = now
                            )
                        )
                        _campaignProgress.value = _campaignProgress.value.copy(
                            processed = index + 1,
                            failedCount = failed,
                            lastMessage = "Пропущен $handle: ${result.reason}"
                        )
                    }
                    is TdSendResult.FloodWait -> {
                        failed++
                        contactDao.updateStatus(contact.id, "failed", null)
                        outreachLogDao.insert(
                            OutreachLog(
                                contactId = contact.id,
                                channelTitle = contact.channelTitle,
                                contactValue = handle,
                                templateName = tpl.name,
                                status = "failed",
                                detail = "Повторный FloodWait (${result.seconds}с)",
                                timestamp = now
                            )
                        )
                        _campaignProgress.value = _campaignProgress.value.copy(
                            processed = index + 1,
                            failedCount = failed,
                            lastMessage = "FloodWait не снят для $handle"
                        )
                    }
                    is TdSendResult.Failed -> {
                        failed++
                        contactDao.updateStatus(contact.id, "failed", null)
                        outreachLogDao.insert(
                            OutreachLog(
                                contactId = contact.id,
                                channelTitle = contact.channelTitle,
                                contactValue = handle,
                                templateName = tpl.name,
                                status = "failed",
                                detail = result.error,
                                timestamp = now
                            )
                        )
                        _campaignProgress.value = _campaignProgress.value.copy(
                            processed = index + 1,
                            failedCount = failed,
                            lastMessage = "Ошибка $handle: ${result.error.take(60)}"
                        )
                    }
                }

                if (index < queue.lastIndex && !stopRequested) {
                    val waitSec = if (maxDelay > minDelay) {
                        Random.nextInt(minDelay, maxDelay + 1)
                    } else {
                        minDelay
                    }
                    for (rem in waitSec downTo 1) {
                        if (stopRequested) break
                        _campaignProgress.value = _campaignProgress.value.copy(
                            delayRemainingSec = rem,
                            lastMessage = "Пауза перед следующим сообщением: $rem сек..."
                        )
                        delay(1000L)
                    }
                    _campaignProgress.value = _campaignProgress.value.copy(delayRemainingSec = 0)
                }
            }
        } catch (t: Throwable) {
            fatalErr = t.message ?: "Ошибка рассылки"
        } finally {
            campaignJob = null
            _campaignProgress.value = _campaignProgress.value.copy(
                running = false,
                stopRequested = false,
                currentContact = null,
                delayRemainingSec = 0,
                floodWaitSec = 0,
                lastMessage = when {
                    fatalErr != null -> "Сбой: $fatalErr · Отправлено: $sent"
                    stopRequested -> "Остановлено · Отправлено: $sent, ошибок: $failed"
                    else -> "Рассылка завершена · Отправлено: $sent, ошибок: $failed"
                }
            )
        }
    }

    fun stopCampaign() {
        stopRequested = true
        _campaignProgress.value = _campaignProgress.value.copy(
            stopRequested = true,
            lastMessage = "Останавливаем рассылку..."
        )
    }

    private fun renderTemplate(body: String, contact: Contact): String {
        val url = TelegramLinkExtractor.normalizeUsername(contact.contactValue)
            ?.let { "https://t.me/$it" }
            ?: contact.contactValue
        return body
            .replace("{title}", contact.channelTitle)
            .replace("{{title}}", contact.channelTitle)
            .replace("{url}", url)
            .replace("{{url}}", url)
            .replace("{contact}", contact.contactValue)
            .replace("{{contact}}", contact.contactValue)
    }
}
