package com.clientify.data.telegram

import android.content.Context
import android.os.Build
import com.clientify.data.prefs.PreferencesManager
import com.clientify.data.util.MediaPrivacyHelper
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.TdAuthState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

sealed class TdSendResult {
    data class Sent(val detail: String) : TdSendResult()
    data class FloodWait(val seconds: Int, val message: String) : TdSendResult()
    data class PeerFlood(val error: String) : TdSendResult()
    data class Skipped(val reason: String) : TdSendResult()
    data class Failed(val error: String) : TdSendResult()
}

sealed class TdHandleInspection {
    data object Personal : TdHandleInspection()
    data object BotOrDeleted : TdHandleInspection()
    data class Channel(val bioText: String) : TdHandleInspection()
    data object Unknown : TdHandleInspection()
}

@Singleton
class TdLibManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: PreferencesManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _authState = MutableStateFlow<TdAuthState>(TdAuthState.Idle)
    val authState: StateFlow<TdAuthState> = _authState.asStateFlow()

    @Volatile
    private var client: Client? = null
    private var lastPhoneInput: String = ""
    private val initMutex = Mutex()
    private val inspectMutex = Mutex()
    @Volatile
    private var lastInspectAtMs: Long = 0L

    private sealed class TdSendOutcome {
        data object Succeeded : TdSendOutcome()
        data class Failed(val code: Int, val message: String) : TdSendOutcome()
    }

    private val sendOutcomeLock = Any()
    private val pendingSendWaiters = HashMap<String, CompletableDeferred<TdSendOutcome>>()
    private val recentSendOutcomes = object : LinkedHashMap<String, TdSendOutcome>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TdSendOutcome>?): Boolean = size > 100
    }

    fun isReady(): Boolean = client != null && _authState.value is TdAuthState.Ready

    fun ensureInitialized() {
        if (client != null) return
        scope.launch {
            ensureInitializedLocked()
        }
    }

    private suspend fun ensureInitializedLocked() = initMutex.withLock {
        if (client != null) return@withLock
        val apiId = prefs.telegramApiId.first()
        val apiHash = prefs.telegramApiHash.first()
        if (apiId <= 0 || apiHash.isBlank()) {
            _authState.value = TdAuthState.NeedsCredentials
            return@withLock
        }
        _authState.value = TdAuthState.Initializing

        try {
            runCatching {
                Client.execute(TdApi.SetLogVerbosityLevel(1))
            }
            client = Client.create(
                { obj -> handleUpdate(obj) },
                { err ->
                    _authState.value = TdAuthState.Error(err.message ?: "TDLib runtime error")
                },
                { err ->
                    _authState.value = TdAuthState.Error(err.message ?: "TDLib exception")
                }
            )
        } catch (t: Throwable) {
            _authState.value = TdAuthState.Error(
                "Не удалось загрузить TDLib: ${t.message ?: t::class.java.simpleName}"
            )
        }
    }

    fun reinitializeWithCredentials() {
        scope.launch {
            initMutex.withLock {
                val current = client
                client = null
                if (current != null) {
                    runCatching { sendRequestOn(current, TdApi.Close()) }
                }
            }
            ensureInitializedLocked()
        }
    }

    private fun handleUpdate(obj: TdApi.Object) {
        when (obj) {
            is TdApi.UpdateAuthorizationState -> onAuthStateUpdated(obj.authorizationState)
            is TdApi.UpdateMessageSendSucceeded -> {
                val msg = obj.message
                if (msg != null) {
                    val key = "${msg.chatId}:${obj.oldMessageId}"
                    resolvePendingSend(key, TdSendOutcome.Succeeded)
                }
            }
            is TdApi.UpdateMessageSendFailed -> {
                val msg = obj.message
                if (msg != null) {
                    val key = "${msg.chatId}:${obj.oldMessageId}"
                    val code = obj.error?.code ?: 0
                    val errMsg = obj.error?.message.orEmpty()
                    resolvePendingSend(key, TdSendOutcome.Failed(code, errMsg))
                }
            }
            is TdApi.UpdateDeleteMessages -> {
                if (obj.isPermanent && !obj.fromCache && obj.messageIds != null) {
                    for (mid in obj.messageIds) {
                        val key = "${obj.chatId}:$mid"
                        val hasWaiter = synchronized(sendOutcomeLock) { key in pendingSendWaiters }
                        if (hasWaiter) {
                            resolvePendingSend(key, TdSendOutcome.Failed(400, "Сообщение отклонено сервером Telegram"))
                        }
                    }
                }
            }
        }
    }

    private fun resolvePendingSend(key: String, outcome: TdSendOutcome) {
        val waiter = synchronized(sendOutcomeLock) {
            val w = pendingSendWaiters.remove(key)
            if (w == null) {
                recentSendOutcomes[key] = outcome
            }
            w
        }
        waiter?.complete(outcome)
    }

    private suspend fun awaitMessageDelivery(chatId: Long, tempMessageId: Long, username: String): TdSendResult {
        val key = "$chatId:$tempMessageId"
        val (alreadyOutcome, deferred) = synchronized(sendOutcomeLock) {
            val cached = recentSendOutcomes.remove(key)
            if (cached != null) {
                cached to null
            } else {
                val d = CompletableDeferred<TdSendOutcome>()
                pendingSendWaiters[key] = d
                null to d
            }
        }
        val outcome = alreadyOutcome ?: try {
            withTimeoutOrNull(18_000L) { deferred!!.await() }
        } finally {
            synchronized(sendOutcomeLock) { pendingSendWaiters.remove(key) }
        }

        return when (outcome) {
            is TdSendOutcome.Succeeded -> TdSendResult.Sent("Отправлено @$username")
            is TdSendOutcome.Failed -> mapSendFailure(outcome.code, outcome.message)
            null -> TdSendResult.Failed("Нет подтверждения доставки от Telegram (таймаут 18с)")
        }
    }

    private fun mapSendFailure(code: Int, rawMessage: String): TdSendResult {
        val msg = rawMessage.trim()
        val floodSec = parseFloodWaitSeconds(TdApi.Error(code, msg))
        if (floodSec != null) {
            return TdSendResult.FloodWait(floodSec, msg.ifBlank { "FLOOD_WAIT_$floodSec" })
        }
        if (msg.contains("PEER_FLOOD", ignoreCase = true) ||
            msg.contains("mutual contacts", ignoreCase = true) ||
            msg.contains("spam", ignoreCase = true) ||
            (msg.contains("too many requests", ignoreCase = true) && code == 400)
        ) {
            return TdSendResult.PeerFlood(
                "Анти-спам Telegram (PEER_FLOOD): временно нельзя писать неконтактам"
            )
        }
        if (msg.contains("USER_PRIVACY_RESTRICTED", ignoreCase = true) ||
            msg.contains("USER_IS_BLOCKED", ignoreCase = true) ||
            msg.contains("INPUT_USER_DEACTIVATED", ignoreCase = true) ||
            msg.contains("CHAT_WRITE_FORBIDDEN", ignoreCase = true) ||
            msg.contains("ALLOW_PAYMENT_REQUIRED", ignoreCase = true)
        ) {
            return TdSendResult.Skipped("Пользователь ограничил входящие или принимает платные сообщения")
        }
        return TdSendResult.Failed(msg.ifBlank { "Ошибка доставки Telegram ($code)" })
    }

    private fun onAuthStateUpdated(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                scope.launch {
                    val apiId = prefs.telegramApiId.first()
                    val apiHash = prefs.telegramApiHash.first()
                    if (apiId <= 0 || apiHash.isBlank()) {
                        _authState.value = TdAuthState.NeedsCredentials
                        return@launch
                    }
                    val dbKey = runCatching { prefs.getOrCreateTdlibDbKey() }.getOrElse { err ->
                        _authState.value = TdAuthState.Error(err.message ?: "Ошибка ключа безопасности TDLib")
                        return@launch
                    }
                    val dbDir = File(context.filesDir, "tdlib_db").apply { mkdirs() }
                    MediaPrivacyHelper.ensureDirNoMedia(dbDir)
                    val filesDir = File(context.filesDir, "tdlib_files").apply { mkdirs() }
                    MediaPrivacyHelper.ensureDirNoMedia(filesDir)

                    val params = TdApi.SetTdlibParameters().apply {
                        useTestDc = false
                        databaseDirectory = dbDir.absolutePath
                        this.filesDirectory = filesDir.absolutePath
                        databaseEncryptionKey = dbKey
                        useFileDatabase = false
                        useChatInfoDatabase = true
                        useMessageDatabase = true
                        useSecretChats = false
                        this.apiId = apiId
                        this.apiHash = apiHash
                        systemLanguageCode = Locale.getDefault().language.ifBlank { "ru" }
                        deviceModel = Build.MODEL ?: "Android"
                        systemVersion = Build.VERSION.RELEASE ?: "14"
                        applicationVersion = "1.1"
                    }

                    val resp = sendRequest(params)
                    if (resp is TdApi.Error) {
                        _authState.value = TdAuthState.Error("Ошибка параметров TDLib: ${resp.message}")
                    }
                }
            }

            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _authState.value = TdAuthState.WaitPhoneNumber
            }

            is TdApi.AuthorizationStateWaitCode -> {
                val masked = maskPhone(lastPhoneInput)
                _authState.value = TdAuthState.WaitCode(masked)
            }

            is TdApi.AuthorizationStateWaitPassword -> {
                _authState.value = TdAuthState.WaitPassword(state.passwordHint.orEmpty())
            }

            is TdApi.AuthorizationStateReady -> {
                scope.launch {
                    val meResp = sendRequest(TdApi.GetMe())
                    if (meResp is TdApi.User) {
                        val fullName = listOf(meResp.firstName, meResp.lastName)
                            .filter { !it.isNullOrBlank() }
                            .joinToString(" ")
                            .ifBlank { "Telegram Account" }
                        val username = meResp.usernames?.activeUsernames?.firstOrNull()
                            ?: meResp.usernames?.editableUsername
                        val phone = meResp.phoneNumber
                        if (!phone.isNullOrBlank()) {
                            prefs.setTelegramPhone(phone)
                        }
                        prefs.saveEncryptedSessionMeta("${meResp.id}:$username:$fullName")
                        _authState.value = TdAuthState.Ready(
                            userId = meResp.id,
                            displayName = fullName,
                            username = username,
                            phone = phone
                        )
                    } else {
                        _authState.value = TdAuthState.Ready(0L, "Telegram подключён", null, null)
                    }
                }
            }

            is TdApi.AuthorizationStateLoggingOut -> {
                _authState.value = TdAuthState.Initializing
            }

            is TdApi.AuthorizationStateClosed -> {
                client = null
                _authState.value = TdAuthState.Idle
            }
        }
    }

    suspend fun sendPhoneNumber(rawPhone: String): Result<Unit> {
        val c = client ?: return Result.failure(Exception("TDLib не инициализирован"))
        val normalized = rawPhone.trim().replace(Regex("[^+\\d]"), "")
        if (normalized.length < 8) {
            return Result.failure(Exception("Введите корректный номер телефона (+7...)"))
        }
        lastPhoneInput = normalized
        val req = TdApi.SetAuthenticationPhoneNumber(
            normalized,
            TdApi.PhoneNumberAuthenticationSettings()
        )
        return when (val res = sendRequestOn(c, req)) {
            is TdApi.Ok -> Result.success(Unit)
            is TdApi.Error -> Result.failure(Exception(res.message))
            else -> Result.success(Unit)
        }
    }

    suspend fun submitCode(rawCode: String): Result<Unit> {
        val c = client ?: return Result.failure(Exception("TDLib не инициализирован"))
        val code = rawCode.replace(Regex("[^\\d]"), "")
        if (code.length < 4) {
            return Result.failure(Exception("Введите цифровой код подтверждения"))
        }
        return when (val res = sendRequestOn(c, TdApi.CheckAuthenticationCode(code))) {
            is TdApi.Ok -> Result.success(Unit)
            is TdApi.Error -> Result.failure(Exception(res.message))
            else -> Result.success(Unit)
        }
    }

    suspend fun submitPassword(password: String): Result<Unit> {
        val c = client ?: return Result.failure(Exception("TDLib не инициализирован"))
        if (password.isBlank()) {
            return Result.failure(Exception("Введите облачный пароль 2FA"))
        }
        return when (val res = sendRequestOn(c, TdApi.CheckAuthenticationPassword(password))) {
            is TdApi.Ok -> Result.success(Unit)
            is TdApi.Error -> Result.failure(Exception(res.message))
            else -> Result.success(Unit)
        }
    }

    suspend fun logout() {
        val c = client
        prefs.saveEncryptedSessionMeta("")
        prefs.setTelegramPhone("")
        if (c != null) {
            runCatching { sendRequestOn(c, TdApi.LogOut()) }
        } else {
            _authState.value = TdAuthState.WaitPhoneNumber
        }
    }

    suspend fun inspectPublicHandle(rawHandle: String): TdHandleInspection {
        val c = client ?: return TdHandleInspection.Unknown
        if (_authState.value !is TdAuthState.Ready) return TdHandleInspection.Unknown
        val handle = TelegramLinkExtractor.normalizeUsername(rawHandle)
            ?: rawHandle.trim().removePrefix("@").trim()
        if (handle.isBlank()) return TdHandleInspection.Unknown

        return inspectMutex.withLock {
            val elapsed = System.currentTimeMillis() - lastInspectAtMs
            if (elapsed in 0..219) {
                delay(220L - elapsed)
            }
            lastInspectAtMs = System.currentTimeMillis()

            withTimeoutOrNull(4500L) {
                try {
                    val searchResp = sendRequestOn(c, TdApi.SearchPublicChat(handle))
                    if (searchResp !is TdApi.Chat) {
                        return@withTimeoutOrNull TdHandleInspection.Unknown
                    }
                    when (val chatType = searchResp.type) {
                        is TdApi.ChatTypePrivate -> {
                            val userResp = sendRequestOn(c, TdApi.GetUser(chatType.userId))
                            if (userResp is TdApi.User && (userResp.type is TdApi.UserTypeBot || userResp.type is TdApi.UserTypeDeleted)) {
                                TdHandleInspection.BotOrDeleted
                            } else {
                                TdHandleInspection.Personal
                            }
                        }
                        is TdApi.ChatTypeSupergroup -> {
                            val full = sendRequestOn(c, TdApi.GetSupergroupFullInfo(chatType.supergroupId))
                            val bio = (full as? TdApi.SupergroupFullInfo)?.description.orEmpty()
                            TdHandleInspection.Channel(bio)
                        }
                        is TdApi.ChatTypeBasicGroup -> {
                            val full = sendRequestOn(c, TdApi.GetBasicGroupFullInfo(chatType.basicGroupId))
                            val bio = (full as? TdApi.BasicGroupFullInfo)?.description.orEmpty()
                            TdHandleInspection.Channel(bio)
                        }
                        else -> TdHandleInspection.Unknown
                    }
                } catch (_: Throwable) {
                    TdHandleInspection.Unknown
                }
            } ?: TdHandleInspection.Unknown
        }
    }

    suspend fun sendToPersonalUsername(rawContact: String, messageText: String): TdSendResult {
        return try {
            val c = client ?: return TdSendResult.Failed("TDLib не подключён")
            if (_authState.value !is TdAuthState.Ready) {
                return TdSendResult.Failed("Требуется авторизация в Telegram")
            }

            val username = TelegramLinkExtractor.normalizeUsername(rawContact)
                ?: return TdSendResult.Skipped("Некорректный или неличный Telegram контакт")

            val searchResp = sendRequestOn(c, TdApi.SearchPublicChat(username))
            if (searchResp is TdApi.Error) {
                val floodSec = parseFloodWaitSeconds(searchResp)
                if (floodSec != null) return TdSendResult.FloodWait(floodSec, searchResp.message ?: "FLOOD_WAIT")
                if ((searchResp.message ?: "").contains("PEER_FLOOD", ignoreCase = true)) {
                    return TdSendResult.PeerFlood("Анти-спам Telegram (PEER_FLOOD): временно нельзя писать неконтактам")
                }
                return TdSendResult.Failed("Пользователь @$username не найден: ${searchResp.message ?: "ошибка"}")
            }
            if (searchResp !is TdApi.Chat) {
                return TdSendResult.Failed("Не удалось получить чат для @$username")
            }

            val privateType = searchResp.type as? TdApi.ChatTypePrivate
                ?: return TdSendResult.Skipped("@$username — канал или группа, пропущено")

            val userResp = sendRequestOn(c, TdApi.GetUser(privateType.userId))
            if (userResp is TdApi.User) {
                if (userResp.type is TdApi.UserTypeBot) {
                    return TdSendResult.Skipped("@$username — это бот, пропущено")
                }
                if (userResp.type is TdApi.UserTypeDeleted) {
                    return TdSendResult.Skipped("@$username — удалённый аккаунт")
                }
            }

            val chatResp = sendRequestOn(c, TdApi.CreatePrivateChat(privateType.userId, false))
            val targetChatId = (chatResp as? TdApi.Chat)?.id ?: searchResp.id

            val inputMsg = TdApi.InputMessageText(
                TdApi.FormattedText(messageText, emptyArray()),
                null,
                false
            )
            val sendReq = TdApi.SendMessage().apply {
                chatId = targetChatId
                inputMessageContent = inputMsg
            }

            when (val sendResp = sendRequestOn(c, sendReq)) {
                is TdApi.Error -> mapSendFailure(sendResp.code, sendResp.message.orEmpty())
                is TdApi.Message -> {
                    when (val st = sendResp.sendingState) {
                        null -> TdSendResult.Sent("Отправлено @$username")
                        is TdApi.MessageSendingStateFailed -> {
                            if (st.requiredPaidMessageStarCount > 0) {
                                TdSendResult.Skipped("У @$username включены платные сообщения")
                            } else {
                                mapSendFailure(st.error?.code ?: 0, st.error?.message.orEmpty())
                            }
                        }
                        is TdApi.MessageSendingStatePending -> {
                            awaitMessageDelivery(sendResp.chatId, sendResp.id, username)
                        }
                        else -> awaitMessageDelivery(sendResp.chatId, sendResp.id, username)
                    }
                }
                else -> TdSendResult.Failed("Неожиданный ответ TDLib при отправке")
            }
        } catch (t: Throwable) {
            TdSendResult.Failed(t.message ?: "Сбой отправки через TDLib")
        }
    }

    private fun parseFloodWaitSeconds(error: TdApi.Error): Int? {
        val msg = error.message ?: ""
        val match = Regex("""(?:FLOOD_WAIT_|retry after )(\d+)""", RegexOption.IGNORE_CASE).find(msg)
        val sec = match?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (sec != null) return sec.coerceIn(5, 300)
        if (error.code == 429) return 30
        return null
    }

    private suspend fun sendRequest(function: TdApi.Function<*>): TdApi.Object {
        val c = client ?: return TdApi.Error(0, "Client not initialized")
        return sendRequestOn(c, function)
    }

    private suspend fun sendRequestOn(c: Client, function: TdApi.Function<*>): TdApi.Object {
        return suspendCancellableCoroutine { cont ->
            try {
                c.send(function, { obj ->
                    if (cont.isActive) cont.resume(obj)
                }, { err ->
                    if (cont.isActive) cont.resume(TdApi.Error(500, err.message ?: "TDLib error"))
                })
            } catch (t: Throwable) {
                if (cont.isActive) cont.resume(TdApi.Error(500, t.message ?: "TDLib request exception"))
            }
        }
    }

    private fun maskPhone(phone: String): String {
        val clean = phone.trim()
        if (clean.length <= 6) return clean
        return "${clean.take(4)} ••• ${clean.takeLast(3)}"
    }
}
