package com.clientify.ui.broadcast

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.TdAuthState
import com.clientify.ui.components.EmptyIllustrationType
import com.clientify.ui.components.EmptyStateCard
import com.clientify.ui.components.GlassCard
import com.clientify.ui.components.StaggeredItem
import com.clientify.ui.theme.AccentBlue
import com.clientify.ui.theme.AccentPurple
import com.clientify.ui.theme.Error as ErrorColor
import com.clientify.ui.theme.Success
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

    val tgContacts = remember(contacts) {
        contacts.filter {
            it.contactType.equals("telegram", ignoreCase = true) &&
                TelegramLinkExtractor.normalizeUsername(it.contactValue) != null
        }
    }
    val queuedCount = remember(tgContacts) { tgContacts.count { it.status == "queued" } }
    val failedCount = remember(tgContacts) { tgContacts.count { it.status == "failed" || it.status == "skipped" } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            Text(
                text = "MTProto рассылка",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Прямая отправка от вашего Telegram-аккаунта через TDLib",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }

        // Telegram Auth Card
        item {
            TdLibAuthCard(
                authState = authState,
                loading = authLoading,
                error = authError,
                onSaveCredentials = viewModel::saveApiCredentials,
                onSendPhone = viewModel::sendPhone,
                onSubmitCode = viewModel::submitCode,
                onSubmitPassword = viewModel::submitPassword,
                onLogout = viewModel::logoutTelegram
            )
        }

        // Campaign Control Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Параметры кампании",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Пауза: $delayMin–$delayMax сек",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }

                    if (templates.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Warning.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Нет шаблонов сообщений. Создайте шаблон на вкладке «Контакты → Шаблоны».",
                                style = MaterialTheme.typography.bodySmall,
                                color = Warning,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Выберите шаблон:",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            templates.forEach { tpl ->
                                FilterChip(
                                    selected = selectedTemplateId == tpl.id || (selectedTemplateId == null && templates.first().id == tpl.id),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.selectTemplate(tpl.id)
                                    },
                                    label = { Text(tpl.name, style = MaterialTheme.typography.labelSmall) },
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "В очереди: $queuedCount · Всего TG: ${tgContacts.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (failedCount > 0 && !progress.running) {
                            TextButton(onClick = { viewModel.resetFailedToQueued() }) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Повторить ($failedCount)")
                            }
                        }
                    }

                    if (progress.running || progress.processed > 0) {
                        val fraction = if (progress.total > 0) {
                            progress.processed.toFloat() / progress.total.toFloat()
                        } else 0f
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = if (progress.floodWaitSec > 0) Warning else AccentBlue,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Отправлено: ${progress.sentCount} · Ошибок: ${progress.failedCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "${progress.processed}/${progress.total}",
                                style = MaterialTheme.typography.labelSmall,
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
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.stopCampaign()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ErrorColor)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Остановить рассылку")
                        }
                    } else {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.startCampaign()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = authState is TdAuthState.Ready && queuedCount > 0 && templates.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Запустить рассылку ($queuedCount)")
                        }
                    }
                }
            }
        }

        // Contacts status list
        item {
            Text(
                text = "Получатели (${tgContacts.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (tgContacts.isEmpty()) {
            item {
                EmptyStateCard(
                    type = EmptyIllustrationType.BROADCAST,
                    title = "Очередь рассылки пуста",
                    subtitle = "Найдите каналы через Поиск и нажмите «Автосбор TG в базу» или добавьте контакты вручную."
                )
            }
        } else {
            itemsIndexed(
                items = tgContacts,
                key = { _, c -> c.id }
            ) { index, contact ->
                StaggeredItem(index = index) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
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

        // Outreach Logs
        if (logs.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Журнал отправок (${logs.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { viewModel.clearLogs() }) {
                        Text("Очистить")
                    }
                }
            }

            itemsIndexed(
                items = logs.take(40),
                key = { _, log -> log.id }
            ) { _, log ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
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
    onLogout: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var apiIdInput by remember { mutableStateOf("") }
    var apiHashInput by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Telegram аккаунт (TDLib)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            when (authState) {
                is TdAuthState.NeedsCredentials -> {
                    Text(
                        text = "Для MTProto рассылки укажите API ID и API Hash с my.telegram.org (сохраняются в зашифрованном виде).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = apiIdInput,
                        onValueChange = { apiIdInput = it },
                        label = { Text("Telegram API ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = apiHashInput,
                        onValueChange = { apiHashInput = it },
                        label = { Text("Telegram API Hash") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSaveCredentials(apiIdInput, apiHashInput)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Подключить TDLib")
                    }
                }

                is TdAuthState.Idle, is TdAuthState.Initializing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Инициализация зашифрованной сессии TDLib...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                is TdAuthState.WaitPhoneNumber -> {
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Номер телефона") },
                        placeholder = { Text("+79991234567") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSendPhone(phoneInput)
                        },
                        enabled = !loading && phoneInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Отправить код в Telegram")
                    }
                }

                is TdAuthState.WaitCode -> {
                    Text(
                        text = "Код подтверждения отправлен в Telegram (${authState.phoneMasked})",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        label = { Text("Код из Telegram") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSubmitCode(codeInput)
                        },
                        enabled = !loading && codeInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Подтвердить код")
                    }
                }

                is TdAuthState.WaitPassword -> {
                    Text(
                        text = if (authState.hint.isNotBlank()) "Введите 2FA пароль (подсказка: ${authState.hint})" else "Введите облачный пароль 2FA",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Облачный пароль 2FA") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSubmitPassword(passwordInput)
                        },
                        enabled = !loading && passwordInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Войти")
                    }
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
                        IconButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLogout()
                        }) {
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
        else -> "В очереди" to AccentPurple
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun formatLogTime(ts: Long): String {
    return SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault()).format(Date(ts))
}
