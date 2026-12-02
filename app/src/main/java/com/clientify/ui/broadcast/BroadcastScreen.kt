package com.clientify.ui.broadcast

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.TdAuthState
import com.clientify.ui.components.AnimatedClientifyLogo
import com.clientify.ui.components.AppTextField
import com.clientify.ui.components.CardDivider
import com.clientify.ui.components.EmptyIllustrationType
import com.clientify.ui.components.EmptyStateCard
import com.clientify.ui.components.GlassCard
import com.clientify.ui.components.LiquidChip
import com.clientify.ui.components.LiquidGradientButton
import com.clientify.ui.components.SectionKicker
import com.clientify.ui.components.StaggeredItem
import com.clientify.ui.theme.AccentBlue
import com.clientify.ui.theme.Border
import com.clientify.ui.theme.BorderLight
import com.clientify.ui.theme.Error as ErrorColor
import com.clientify.ui.theme.Success
import com.clientify.ui.theme.SurfaceInput
import com.clientify.ui.theme.SurfaceInputLight
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextSecondary
import com.clientify.ui.theme.Warning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BroadcastScreen(viewModel: BroadcastViewModel = hiltViewModel()) {
    val authState by viewModel.authState.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val templates by viewModel.templates.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val selectedTemplateId by viewModel.selectedTemplateId.collectAsState()
    val authLoading by viewModel.authActionLoading.collectAsState()
    val authError by viewModel.authError.collectAsState()
    val progress by viewModel.campaignProgress.collectAsState()
    val delayMin by viewModel.delayMinSec.collectAsState()
    val delayMax by viewModel.delayMaxSec.collectAsState()
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val tgContacts = remember(contacts) {
        contacts.filter {
            it.contactType.equals("telegram", ignoreCase = true) &&
                TelegramLinkExtractor.normalizeUsername(it.contactValue) != null
        }
    }
    val queuedContacts = remember(tgContacts) { tgContacts.filter { it.status == "queued" } }
    val failedCount = remember(tgContacts) { tgContacts.count { it.status == "failed" || it.status == "skipped" } }
    val activeTemplate = remember(templates, selectedTemplateId) {
        templates.find { it.id == selectedTemplateId } ?: templates.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedClientifyLogo(
                        size = 30.dp,
                        cornerRadius = 8.dp,
                        active = progress.running
                    )
                    Text(
                        text = "Рассылка",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Пауза ${delayMin}–${delayMax} с",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = TextSecondary
                )
            }
        }

        // Telegram Auth Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("Telegram аккаунт (TDLib)")
                TdLibAuthCard(
                    authState = authState,
                    loading = authLoading,
                    error = authError,
                    onSaveCredentials = viewModel::saveApiCredentials,
                    onSendPhone = viewModel::sendPhone,
                    onSubmitCode = viewModel::submitCode,
                    onSubmitPassword = viewModel::submitPassword,
                    onLogout = viewModel::logoutTelegram,
                    onRetryInit = viewModel::retryInit
                )
            }
        }

        // Campaign Control Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("Запуск кампании")
                GlassCard(modifier = Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)), cornerRadius = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "В очереди: ${queuedContacts.size} · Всего TG: ${tgContacts.size}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = TextSecondary
                            )
                            if (failedCount > 0 && !progress.running) {
                                TextButton(onClick = { viewModel.resetFailedToQueued() }) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Повтор ($failedCount)", color = AccentBlue)
                                }
                            }
                        }

                        if (templates.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Шаблон сообщения",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    templates.forEach { tpl ->
                                        LiquidChip(
                                            label = tpl.name,
                                            selected = activeTemplate?.id == tpl.id,
                                            onClick = { viewModel.selectTemplate(tpl.id) }
                                        )
                                    }
                                }
                                if (activeTemplate != null) {
                                    val sampleContact = queuedContacts.firstOrNull() ?: tgContacts.firstOrNull()
                                    val previewText = if (sampleContact != null) {
                                        activeTemplate.body
                                            .replace("{title}", sampleContact.channelTitle)
                                            .replace("{{title}}", sampleContact.channelTitle)
                                            .replace("{url}", sampleContact.contactValue)
                                            .replace("{{url}}", sampleContact.contactValue)
                                    } else {
                                        activeTemplate.body
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isDark) SurfaceInput else SurfaceInputLight)
                                            .border(1.dp, if (isDark) Border else BorderLight, RoundedCornerShape(12.dp))
                                            .padding(12.dp)
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = "Предпросмотр",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                            Text(
                                                text = previewText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (progress.running || progress.processed > 0) {
                            CardDivider()
                            val fraction = if (progress.total > 0) {
                                (progress.processed.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = if (progress.floodWaitSec > 0) Warning else AccentBlue,
                                trackColor = if (isDark) Color(0xFF1F2430) else BorderLight
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Отправлено: ${progress.sentCount} · Ошибок: ${progress.failedCount}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = TextSecondary
                                )
                                Text(
                                    text = "${progress.processed}/${progress.total}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = AccentBlue
                                )
                            }
                        }

                        if (progress.lastMessage.isNotBlank()) {
                            Text(
                                text = progress.lastMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (progress.floodWaitSec > 0) Warning else TextSecondary
                            )
                        }

                        if (progress.running) {
                            LiquidGradientButton(
                                text = "Остановить рассылку",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.stopCampaign()
                                },
                                colors = listOf(ErrorColor, ErrorColor),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LiquidGradientButton(
                                text = "Запустить рассылку (${queuedContacts.size})",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.startCampaign()
                                },
                                enabled = authState is TdAuthState.Ready && queuedContacts.isNotEmpty() && templates.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionKicker("Получатели · ${tgContacts.size}")
        }

        if (tgContacts.isEmpty()) {
            item {
                EmptyStateCard(
                    type = EmptyIllustrationType.BROADCAST,
                    title = "Очередь рассылки пуста",
                    subtitle = "Найдите каналы в разделе Поиск и добавьте Telegram-контакты в базу."
                )
            }
        } else {
            itemsIndexed(
                items = tgContacts,
                key = { _, c -> "contact_${c.id}" }
            ) { index, contact ->
                StaggeredItem(index = index) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.channelTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = TelegramLinkExtractor.formatHandle(contact.contactValue),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentBlue
                                )
                            }
                            StatusLabel(contact.status)
                        }
                    }
                }
            }
        }

        if (logs.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionKicker("Журнал отправок · ${logs.size}")
                    TextButton(onClick = { viewModel.clearLogs() }) {
                        Text("Очистить", color = AccentBlue)
                    }
                }
            }
            itemsIndexed(
                items = logs.take(40),
                key = { _, log -> "log_${log.id}" }
            ) { _, log ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${log.contactValue} · ${log.channelTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${log.detail} · ${formatLogTime(log.timestamp)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 2
                            )
                        }
                        Icon(
                            imageVector = when (log.status) {
                                "sent" -> Icons.Default.CheckCircle
                                "skipped" -> Icons.Default.Warning
                                else -> Icons.Default.Error
                            },
                            contentDescription = log.status,
                            tint = when (log.status) {
                                "sent" -> Success
                                "skipped" -> Warning
                                else -> ErrorColor
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TdLibAuthCard(
    authState: TdAuthState,
    loading: Boolean,
    error: String?,
    onSaveCredentials: (String, String) -> Unit,
    onSendPhone: (String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onLogout: () -> Unit,
    onRetryInit: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var apiIdInput by remember { mutableStateOf("") }
    var apiHashInput by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    GlassCard(modifier = Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)), cornerRadius = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (authState) {
                is TdAuthState.NeedsCredentials -> {
                    Text(
                        text = "Укажите API ID и API Hash с my.telegram.org (шифруются через Android KeyStore).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    AppTextField(
                        value = apiIdInput,
                        onValueChange = { apiIdInput = it },
                        label = "Telegram API ID",
                        placeholder = "12345678"
                    )
                    AppTextField(
                        value = apiHashInput,
                        onValueChange = { apiHashInput = it },
                        label = "Telegram API Hash"
                    )
                    LiquidGradientButton(
                        text = "Подключить TDLib",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSaveCredentials(apiIdInput, apiHashInput)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is TdAuthState.Idle, is TdAuthState.Initializing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentBlue)
                        Text("Инициализация зашифрованной сессии TDLib...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                is TdAuthState.WaitPhoneNumber -> {
                    AppTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = "Номер телефона",
                        placeholder = "+79991234567",
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(18.dp)) }
                    )
                    LiquidGradientButton(
                        text = if (loading) "Отправляем..." else "Отправить код в Telegram",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSendPhone(phoneInput)
                        },
                        enabled = !loading && phoneInput.isNotBlank(),
                        loading = loading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is TdAuthState.WaitCode -> {
                    Text(
                        text = "Код отправлен в Telegram (${authState.phoneMasked})",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    AppTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        label = "Код из Telegram"
                    )
                    LiquidGradientButton(
                        text = if (loading) "Проверяем..." else "Подтвердить код",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSubmitCode(codeInput)
                        },
                        enabled = !loading && codeInput.isNotBlank(),
                        loading = loading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is TdAuthState.WaitPassword -> {
                    AppTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = if (authState.hint.isNotBlank()) "Облачный пароль 2FA (${authState.hint})" else "Облачный пароль 2FA",
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(18.dp)) },
                        visualTransformation = PasswordVisualTransformation()
                    )
                    LiquidGradientButton(
                        text = if (loading) "Входим..." else "Войти",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSubmitPassword(passwordInput)
                        },
                        enabled = !loading && passwordInput.isNotBlank(),
                        loading = loading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is TdAuthState.Ready -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Success, modifier = Modifier.size(18.dp))
                                Text(
                                    text = authState.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            val sub = listOfNotNull(
                                authState.username?.let { "@$it" },
                                authState.phone?.takeIf { it.isNotBlank() }?.let { "+$it".replace("++", "+") }
                            ).joinToString(" · ")
                            if (sub.isNotBlank()) {
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLogout()
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Default.Logout, contentDescription = "Выйти", tint = ErrorColor)
                        }
                    }
                }
                is TdAuthState.Error -> {
                    Text(
                        text = authState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorColor
                    )
                    LiquidGradientButton(
                        text = "Повторить подключение",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRetryInit()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorColor
                )
            }
        }
    }
}

@Composable
private fun StatusLabel(status: String) {
    val (label, color) = when (status) {
        "sent" -> "Отправлено" to Success
        "failed" -> "Ошибка" to ErrorColor
        "skipped" -> "Пропущен" to Warning
        else -> "В очереди" to AccentBlue
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

private fun formatLogTime(ts: Long): String {
    return SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault()).format(Date(ts))
}
