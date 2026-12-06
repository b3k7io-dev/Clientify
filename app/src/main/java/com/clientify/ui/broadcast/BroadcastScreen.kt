package com.clientify.ui.broadcast

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.luminance
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.TdAuthState
import com.clientify.ui.components.AppTextField
import com.clientify.ui.components.CardDivider
import com.clientify.ui.components.EmptyIllustrationType
import com.clientify.ui.components.EmptyStateCard
import com.clientify.ui.components.GlassCard
import com.clientify.ui.components.HeaderMetaPill
import com.clientify.ui.components.LiquidChip
import com.clientify.ui.components.LiquidGradientButton
import com.clientify.ui.components.SecondaryButton
import com.clientify.ui.components.SectionKicker
import com.clientify.ui.components.StaggeredItem
import com.clientify.ui.components.TonalInset
import com.clientify.ui.components.UnifiedTopBar
import com.clientify.ui.theme.MonoCaptionStyle
import com.clientify.ui.theme.MonoFont
import com.clientify.ui.theme.SurfaceActive
import com.clientify.ui.theme.SurfaceActiveLight
import com.clientify.ui.theme.SurfaceInput
import com.clientify.ui.theme.SurfaceInputLight
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextMutedLight
import com.clientify.ui.theme.TextSecondary
import com.clientify.ui.theme.TextSecondaryLight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BroadcastScreen(
    onOpenSettings: () -> Unit = {},
    viewModel: BroadcastViewModel = hiltViewModel()
) {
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
    val batchSize by viewModel.batchSize.collectAsState()
    val batchPauseMin by viewModel.batchPauseMin.collectAsState()

    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )
    val ensureNotifPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primary = MaterialTheme.colorScheme.primary
    val mutedColor = if (isDark) TextMuted else TextMutedLight
    val secColor = if (isDark) TextSecondary else TextSecondaryLight

    val tgContacts = remember(contacts) {
        contacts.filter {
            it.contactType.equals("telegram", ignoreCase = true) &&
                TelegramLinkExtractor.normalizeUsername(it.contactValue) != null
        }
    }
    val queuedContacts = remember(tgContacts) { tgContacts.filter { it.status == "queued" } }
    val failedCount = remember(tgContacts) { tgContacts.count { it.status == "failed" || it.status == "skipped" } }
    val doneCount = remember(tgContacts) { tgContacts.count { it.status != "queued" } }
    val activeTemplate = remember(templates, selectedTemplateId) {
        templates.find { it.id == selectedTemplateId } ?: templates.firstOrNull()
    }

    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 64.dp, bottom = 24.dp)
        ) {
            // Compact Telegram Connection Status Card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionKicker("Статус Telegram")
                    TelegramConnectionCard(
                        authState = authState,
                        loading = authLoading,
                        error = authError,
                        onOpenSettings = onOpenSettings,
                        onSendPhone = viewModel::sendPhone,
                        onSubmitCode = viewModel::submitCode,
                        onSubmitPassword = viewModel::submitPassword,
                        onLogout = viewModel::logoutTelegram,
                        onRetryInit = viewModel::retryInit
                    )
                }
            }

            // Campaign Control Card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionKicker("Кампания")
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                        cornerRadius = 16.dp,
                        contentPadding = 14.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Очередь: ${queuedContacts.size}/${tgContacts.size} · По $batchSize · ${batchPauseMin}м",
                                    style = MonoCaptionStyle,
                                    color = secColor
                                )
                                if (doneCount > 0 && !progress.running) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (failedCount > 0) {
                                            TextButton(onClick = { viewModel.resetFailedToQueued() }) {
                                                Text("Ошибки ($failedCount)", color = secColor, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                        TextButton(onClick = { viewModel.resetAllToQueued() }) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("В очередь", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }

                            if (templates.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                        TonalInset(
                                            modifier = Modifier.fillMaxWidth(),
                                            cornerRadius = 12.dp,
                                            contentPadding = 11.dp
                                        ) {
                                            Text(
                                                text = previewText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = secColor,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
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
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = primary,
                                    trackColor = if (isDark) SurfaceInput else SurfaceInputLight
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Отправлено: ${progress.sentCount} · Ошибок: ${progress.failedCount}",
                                        style = MonoCaptionStyle,
                                        color = secColor
                                    )
                                    Text(
                                        text = if (progress.running && progress.totalBatches > 0) {
                                            "Пачка ${progress.currentBatch}/${progress.totalBatches} · ${progress.processed}/${progress.total}"
                                        } else {
                                            "${progress.processed}/${progress.total}"
                                        },
                                        style = MonoCaptionStyle,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            if (progress.lastMessage.isNotBlank()) {
                                Text(
                                    text = progress.lastMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secColor
                                )
                            }

                            when {
                                progress.running -> {
                                    SecondaryButton(
                                        text = "Остановить",
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.stopCampaign()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                queuedContacts.isNotEmpty() -> {
                                    LiquidGradientButton(
                                        text = "Запустить (${queuedContacts.size})",
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            ensureNotifPermission()
                                            viewModel.startCampaign()
                                        },
                                        enabled = authState is TdAuthState.Ready && templates.isNotEmpty(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                tgContacts.isNotEmpty() -> {
                                    LiquidGradientButton(
                                        text = "Повторить рассылку (${tgContacts.size})",
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            ensureNotifPermission()
                                            viewModel.requeueAllAndStart()
                                        },
                                        enabled = authState is TdAuthState.Ready && templates.isNotEmpty(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                else -> {
                                    LiquidGradientButton(
                                        text = "Запустить (0)",
                                        onClick = {},
                                        enabled = false,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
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
                        title = "Очередь пуста",
                        subtitle = "Добавьте лиды с Telegram из поиска"
                    )
                }
            } else {
                itemsIndexed(
                    items = tgContacts,
                    key = { _, c -> "contact_${c.id}" }
                ) { index, contact ->
                    StaggeredItem(index = index) {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, contentPadding = 13.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = contact.channelTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = TelegramLinkExtractor.formatHandle(contact.contactValue),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFont),
                                        color = secColor
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (contact.status != "queued" && !progress.running) {
                                        IconButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.toggleContactQueueStatus(contact)
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Replay,
                                                contentDescription = "В очередь",
                                                tint = secColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    StatusLabel(
                                        status = contact.status,
                                        enabled = !progress.running,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.toggleContactQueueStatus(contact)
                                        }
                                    )
                                }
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
                        SectionKicker("Журнал · ${logs.size}")
                        TextButton(onClick = { viewModel.clearLogs() }) {
                            Text("Очистить", color = secColor, fontWeight = FontWeight.Medium)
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
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${log.contactValue} · ${log.channelTitle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${log.detail} · ${formatLogTime(log.timestamp)}",
                                    style = MonoCaptionStyle,
                                    color = mutedColor,
                                    maxLines = 2
                                )
                            }
                            Icon(
                                imageVector = when (log.status) {
                                    "sent" -> Icons.Default.CheckCircle
                                    "skipped" -> Icons.Default.Schedule
                                    else -> Icons.Default.ErrorOutline
                                },
                                contentDescription = log.status,
                                tint = if (log.status == "sent") MaterialTheme.colorScheme.onSurface else mutedColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        UnifiedTopBar(
            title = "Рассылка",
            scrolled = isScrolled,
            logoActive = progress.running,
            logoShimmer = true,
            modifier = Modifier.align(Alignment.TopCenter),
            trailingContent = {
                HeaderMetaPill(
                    text = "${batchSize}/${batchPauseMin}м · ${delayMin}–${delayMax}с",
                    dotColor = if (authState is TdAuthState.Ready) primary else mutedColor
                )
            }
        )
    }
}

@Composable
private fun TelegramConnectionCard(
    authState: TdAuthState,
    loading: Boolean,
    error: String?,
    onOpenSettings: () -> Unit,
    onSendPhone: (String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onLogout: () -> Unit,
    onRetryInit: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primary = MaterialTheme.colorScheme.primary
    val secColor = if (isDark) TextSecondary else TextSecondaryLight
    val mutedColor = if (isDark) TextMuted else TextMutedLight

    var phoneInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
        cornerRadius = 16.dp,
        contentPadding = 13.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (authState) {
                is TdAuthState.NeedsCredentials -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(mutedColor)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "API не настроен",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Укажите API ID и Hash в Опциях",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secColor
                                )
                            }
                        }
                        SecondaryButton(
                            text = "Опции",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenSettings()
                            }
                        )
                    }
                }
                is TdAuthState.Idle, is TdAuthState.Initializing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = primary)
                        Text("Подключение к Telegram...", style = MaterialTheme.typography.bodySmall, color = secColor)
                    }
                }
                is TdAuthState.WaitPhoneNumber -> {
                    AppTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = "Телефон",
                        placeholder = "+79991234567",
                        isMono = true,
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = secColor, modifier = Modifier.size(17.dp)) }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(
                            text = "API в Опциях",
                            onClick = onOpenSettings
                        )
                        LiquidGradientButton(
                            text = if (loading) "Отправка..." else "Отправить код",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSendPhone(phoneInput)
                            },
                            enabled = !loading && phoneInput.isNotBlank(),
                            loading = loading,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is TdAuthState.WaitCode -> {
                    Text(
                        text = "Код: ${authState.phoneMasked}",
                        style = MonoCaptionStyle,
                        color = secColor
                    )
                    AppTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        label = "Код подтверждения",
                        isMono = true
                    )
                    LiquidGradientButton(
                        text = if (loading) "Проверка..." else "Войти",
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
                        label = if (authState.hint.isNotBlank()) "Пароль 2FA (${authState.hint})" else "Пароль 2FA",
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = secColor, modifier = Modifier.size(17.dp)) },
                        visualTransformation = PasswordVisualTransformation()
                    )
                    LiquidGradientButton(
                        text = if (loading) "Вход..." else "Войти",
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(primary)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = authState.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = listOfNotNull(
                                    authState.username?.let { "@$it" },
                                    authState.phone?.takeIf { it.isNotBlank() }?.let { "+$it".replace("++", "+") }
                                ).joinToString(" · ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MonoCaptionStyle,
                                        color = secColor
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLogout()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Logout, contentDescription = "Выйти", tint = secColor, modifier = Modifier.size(17.dp))
                        }
                    }
                }
                is TdAuthState.Error -> {
                    Text(
                        text = authState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(
                            text = "Опции",
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryButton(
                            text = "Повторить",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRetryInit()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            error?.let {
                TonalInset(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp, contentPadding = 9.dp) {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusLabel(
    status: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val secColor = if (isDark) TextSecondary else TextSecondaryLight
    val isQueued = status == "queued"
    val isSent = status == "sent"
    val label = when (status) {
        "sent" -> "Готово"
        "failed" -> "Ошибка"
        "skipped" -> "Пропуск"
        else -> "Очередь"
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 500f),
        label = "statusLabelScale"
    )
    val bg by animateColorAsState(
        targetValue = when {
            isSent -> if (isDark) SurfaceActive else SurfaceActiveLight
            isQueued -> if (isDark) SurfaceActive.copy(alpha = 0.75f) else SurfaceActiveLight
            isDark -> SurfaceInput
            else -> SurfaceInputLight
        },
        animationSpec = tween(180),
        label = "statusLabelBg"
    )

    Box(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSent || isQueued) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isSent || isQueued) MaterialTheme.colorScheme.onSurface else secColor
        )
    }
}

private fun formatLogTime(ts: Long): String {
    return SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault()).format(Date(ts))
}
