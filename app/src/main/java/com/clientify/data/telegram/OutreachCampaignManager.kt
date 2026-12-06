package com.clientify.data.telegram

import android.content.Context
import android.os.SystemClock
import com.clientify.data.db.ContactDao
import com.clientify.data.db.OutreachLogDao
import com.clientify.data.db.TemplateDao
import com.clientify.data.prefs.PreferencesManager
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.CampaignProgress
import com.clientify.domain.model.Contact
import com.clientify.domain.model.OutreachLog
import com.clientify.domain.model.TdAuthState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Singleton
class OutreachCampaignManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tdLibManager: TdLibManager,
    private val contactDao: ContactDao,
    private val templateDao: TemplateDao,
    private val outreachLogDao: OutreachLogDao,
    private val prefs: PreferencesManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _campaignProgress = MutableStateFlow(CampaignProgress())
    val campaignProgress: StateFlow<CampaignProgress> = _campaignProgress.asStateFlow()

    private var campaignJob: Job? = null

    @Volatile
    private var stopRequested = false

    fun isRunning(): Boolean = campaignJob?.isActive == true

    fun updateIdleStatus(message: String, resetCounters: Boolean = false) {
        if (isRunning()) return
        _campaignProgress.value = if (resetCounters) {
            CampaignProgress(lastMessage = message)
        } else {
            _campaignProgress.value.copy(lastMessage = message)
        }
    }

    fun startCampaign(selectedTemplateId: Long?) {
        if (campaignJob?.isActive == true) return
        if (tdLibManager.authState.value !is TdAuthState.Ready) {
            _campaignProgress.value = _campaignProgress.value.copy(
                lastMessage = "Сначала авторизуйтесь в Telegram"
            )
            return
        }
        campaignJob = scope.launch {
            runCampaignInternal(selectedTemplateId)
        }
    }

    fun requeueAllAndStart(selectedTemplateId: Long?) {
        if (campaignJob?.isActive == true) return
        if (tdLibManager.authState.value !is TdAuthState.Ready) {
            _campaignProgress.value = _campaignProgress.value.copy(
                lastMessage = "Сначала авторизуйтесь в Telegram"
            )
            return
        }
        campaignJob = scope.launch {
            val all = contactDao.getAllOnce()
            all.filter {
                it.contactType.equals("telegram", ignoreCase = true) &&
                    TelegramLinkExtractor.normalizeUsername(it.contactValue) != null &&
                    it.status != "queued"
            }.forEach { contact ->
                contactDao.updateStatus(contact.id, "queued", null)
            }
            runCampaignInternal(selectedTemplateId)
        }
    }

    fun stopCampaign() {
        if (!isRunning()) return
        stopRequested = true
        _campaignProgress.value = _campaignProgress.value.copy(
            stopRequested = true,
            lastMessage = "Останавливаем рассылку..."
        )
        OutreachKeepAliveService.startOrUpdate(context, "Останавливаем рассылку...")
    }

    private suspend fun runCampaignInternal(selectedTemplateId: Long?) {
        val allTemplates = templateDao.getAllOnce()
        val tpl = allTemplates.find { it.id == selectedTemplateId } ?: allTemplates.firstOrNull()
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
        val batchSize = prefs.batchSize.first().coerceIn(1, 20)
        val batchPauseMin = prefs.batchPauseMin.first().coerceIn(0, 60)
        val batchPauseSec = batchPauseMin * 60
        val totalBatches = ((queue.size + batchSize - 1) / batchSize).coerceAtLeast(1)

        stopRequested = false
        var sent = 0
        var failed = 0
        var processed = 0
        var sentInBatch = 0
        var currentBatch = 1
        var consecutivePeerFloods = 0
        var stoppedByPeerFlood = false
        var fatalErr: String? = null

        _campaignProgress.value = CampaignProgress(
            running = true,
            total = queue.size,
            processed = 0,
            sentCount = 0,
            failedCount = 0,
            batchSize = batchSize,
            batchPauseMin = batchPauseMin,
            currentBatch = currentBatch,
            totalBatches = totalBatches,
            sentInBatch = 0,
            batchCooldownSec = 0,
            lastMessage = "Старт: ${queue.size} контактов · по $batchSize каждые ${batchPauseMin}м"
        )
        OutreachKeepAliveService.startOrUpdate(
            context,
            "Старт рассылки: ${queue.size} контактов (по $batchSize каждые ${batchPauseMin}м)"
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
                    currentBatch = currentBatch,
                    totalBatches = maxOf(totalBatches, currentBatch),
                    sentInBatch = sentInBatch,
                    lastMessage = "Отправка $handle (${index + 1}/${queue.size}) · пачка $currentBatch/$totalBatches..."
                )
                OutreachKeepAliveService.startOrUpdate(
                    context,
                    "Отправка $handle · пачка $currentBatch/$totalBatches · отправлено $sent/${queue.size}"
                )

                val renderedBody = renderTemplate(tpl.body, contact)
                var result = tdLibManager.sendToPersonalUsername(contact.contactValue, renderedBody)

                if (result is TdSendResult.FloodWait) {
                    val waitSec = (result.seconds + 2).coerceIn(5, 300)
                    countdownSeconds(waitSec) { rem ->
                        _campaignProgress.value = _campaignProgress.value.copy(
                            floodWaitSec = rem,
                            lastMessage = "FloodWait от Telegram: пауза ${formatDuration(rem)}..."
                        )
                        if (rem == waitSec || rem % 5 == 0) {
                            OutreachKeepAliveService.startOrUpdate(
                                context,
                                "FloodWait Telegram: ждём ${formatDuration(rem)} · отправлено $sent/${queue.size}"
                            )
                        }
                    }
                    _campaignProgress.value = _campaignProgress.value.copy(floodWaitSec = 0)
                    if (!stopRequested) {
                        result = tdLibManager.sendToPersonalUsername(contact.contactValue, renderedBody)
                    }
                }

                if (result is TdSendResult.PeerFlood && !stopRequested) {
                    consecutivePeerFloods++
                    val peerNow = System.currentTimeMillis()
                    outreachLogDao.insert(
                        OutreachLog(
                            contactId = contact.id,
                            channelTitle = contact.channelTitle,
                            contactValue = handle,
                            templateName = tpl.name,
                            status = "failed",
                            detail = result.error,
                            timestamp = peerNow
                        )
                    )
                    if (consecutivePeerFloods == 1) {
                        val cooldownSec = maxOf(batchPauseSec, 300)
                        countdownSeconds(cooldownSec) { rem ->
                            _campaignProgress.value = _campaignProgress.value.copy(
                                batchCooldownSec = rem,
                                lastMessage = "Анти-спам Telegram: пауза ${formatDuration(rem)} перед повтором $handle..."
                            )
                            if (rem == cooldownSec || rem % 5 == 0) {
                                OutreachKeepAliveService.startOrUpdate(
                                    context,
                                    "Анти-спам пауза: ${formatDuration(rem)} · отправлено $sent/${queue.size}"
                                )
                            }
                        }
                        _campaignProgress.value = _campaignProgress.value.copy(batchCooldownSec = 0)
                        if (!stopRequested) {
                            result = tdLibManager.sendToPersonalUsername(contact.contactValue, renderedBody)
                        }
                    }
                }

                if (stopRequested) {
                    _campaignProgress.value = _campaignProgress.value.copy(
                        lastMessage = "Рассылка остановлена пользователем"
                    )
                    break
                }

                if (result is TdSendResult.PeerFlood) {
                    // Keep contact in "queued" so it can be sent once anti-spam lifts
                    stoppedByPeerFlood = true
                    _campaignProgress.value = _campaignProgress.value.copy(
                        lastMessage = "Анти-спам Telegram: неконтактам временно нельзя писать. Остаток сохранён в очереди."
                    )
                    break
                }

                val now = System.currentTimeMillis()
                when (result) {
                    is TdSendResult.Sent -> {
                        consecutivePeerFloods = 0
                        sent++
                        sentInBatch++
                        processed++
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
                            processed = processed,
                            sentCount = sent,
                            sentInBatch = sentInBatch,
                            lastMessage = "Отправлено $handle ($sentInBatch/$batchSize в пачке $currentBatch)"
                        )
                    }
                    is TdSendResult.Skipped -> {
                        consecutivePeerFloods = 0
                        failed++
                        processed++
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
                            processed = processed,
                            failedCount = failed,
                            lastMessage = "Пропущен $handle: ${result.reason}"
                        )
                    }
                    is TdSendResult.FloodWait -> {
                        consecutivePeerFloods = 0
                        failed++
                        processed++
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
                            processed = processed,
                            failedCount = failed,
                            lastMessage = "FloodWait не снят для $handle"
                        )
                    }
                    is TdSendResult.Failed -> {
                        consecutivePeerFloods = 0
                        failed++
                        processed++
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
                            processed = processed,
                            failedCount = failed,
                            lastMessage = "Ошибка $handle: ${result.error.take(60)}"
                        )
                    }
                    is TdSendResult.PeerFlood -> Unit
                }

                if (index < queue.lastIndex && !stopRequested && !stoppedByPeerFlood) {
                    if (sentInBatch >= batchSize) {
                        if (batchPauseSec > 0) {
                            countdownSeconds(batchPauseSec) { rem ->
                                _campaignProgress.value = _campaignProgress.value.copy(
                                    batchCooldownSec = rem,
                                    lastMessage = "Пачка $currentBatch отправлена ($sentInBatch/$batchSize) · пауза ${formatDuration(rem)}"
                                )
                                if (rem == batchPauseSec || rem % 5 == 0) {
                                    OutreachKeepAliveService.startOrUpdate(
                                        context,
                                        "Пауза между пачками: ${formatDuration(rem)} · отправлено $sent/${queue.size}"
                                    )
                                }
                            }
                            _campaignProgress.value = _campaignProgress.value.copy(batchCooldownSec = 0)
                        }
                        if (!stopRequested) {
                            sentInBatch = 0
                            currentBatch++
                            _campaignProgress.value = _campaignProgress.value.copy(
                                sentInBatch = 0,
                                currentBatch = currentBatch,
                                totalBatches = maxOf(totalBatches, currentBatch)
                            )
                        }
                    } else {
                        val waitSec = if (result is TdSendResult.Skipped) {
                            3
                        } else if (maxDelay > minDelay) {
                            Random.nextInt(minDelay, maxDelay + 1)
                        } else {
                            minDelay
                        }
                        countdownSeconds(waitSec) { rem ->
                            _campaignProgress.value = _campaignProgress.value.copy(
                                delayRemainingSec = rem,
                                lastMessage = "Пауза перед следующим сообщением: $rem сек..."
                            )
                            if (rem == waitSec || rem % 5 == 0) {
                                OutreachKeepAliveService.startOrUpdate(
                                    context,
                                    "Пауза ${rem}с · пачка $currentBatch/$totalBatches · отправлено $sent/${queue.size}"
                                )
                            }
                        }
                        _campaignProgress.value = _campaignProgress.value.copy(delayRemainingSec = 0)
                    }
                }
            }
        } catch (t: Throwable) {
            fatalErr = t.message ?: "Ошибка рассылки"
        } finally {
            OutreachKeepAliveService.stop(context)
            campaignJob = null
            _campaignProgress.value = _campaignProgress.value.copy(
                running = false,
                stopRequested = false,
                currentContact = null,
                delayRemainingSec = 0,
                floodWaitSec = 0,
                batchCooldownSec = 0,
                lastMessage = when {
                    stoppedByPeerFlood -> "Анти-спам Telegram: неконтактам временно нельзя писать. Остаток сохранён в очереди · Отправлено: $sent"
                    fatalErr != null -> "Сбой: $fatalErr · Отправлено: $sent"
                    stopRequested -> "Остановлено · Отправлено: $sent, ошибок: $failed"
                    else -> "Рассылка завершена · Отправлено: $sent, ошибок: $failed"
                }
            )
        }
    }

    private suspend fun countdownSeconds(
        totalSec: Int,
        onTick: suspend (remainingSec: Int) -> Unit
    ) {
        if (totalSec <= 0) return
        val deadlineMs = SystemClock.elapsedRealtime() + totalSec * 1000L
        while (!stopRequested) {
            val remMs = deadlineMs - SystemClock.elapsedRealtime()
            if (remMs <= 0L) break
            val remSec = ((remMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            onTick(remSec)
            val sleepMs = (remMs % 1000L).let { if (it == 0L) 1000L else it }.coerceAtMost(1000L)
            delay(sleepMs.coerceAtLeast(200L))
        }
    }

    private fun formatDuration(totalSec: Int): String {
        val safe = totalSec.coerceAtLeast(0)
        val min = safe / 60
        val sec = safe % 60
        return "%d:%02d".format(min, sec)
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
