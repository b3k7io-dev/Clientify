package com.clientify.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.clientify.ui.components.AnimatedClientifyLogo
import com.clientify.ui.components.AppTextField
import com.clientify.ui.components.CardDivider
import com.clientify.ui.components.GlassCard
import com.clientify.ui.components.LiquidChip
import com.clientify.ui.components.LiquidGradientButton
import com.clientify.ui.components.SecondaryButton
import com.clientify.ui.components.SectionKicker
import com.clientify.ui.components.SegmentedControl
import com.clientify.ui.theme.AccentBlue
import com.clientify.ui.theme.Error as ErrorColor
import com.clientify.ui.theme.Success
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val apiKey by viewModel.apiKey.collectAsState()
    val keyTestStatus by viewModel.keyTestStatus.collectAsState()
    val testingKey by viewModel.testingKey.collectAsState()
    val tgApiId by viewModel.tgApiId.collectAsState()
    val tgApiHash by viewModel.tgApiHash.collectAsState()
    val delayMin by viewModel.delayMin.collectAsState()
    val delayMax by viewModel.delayMax.collectAsState()
    val dailyLimit by viewModel.dailyLimit.collectAsState()
    val usedToday by viewModel.usedToday.collectAsState()
    val templates by viewModel.templates.collectAsState()
    val defaultTemplateId by viewModel.defaultTemplateId.collectAsState()
    val saved by viewModel.saved.collectAsState()
    val feedback by viewModel.feedbackMessage.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()

    var showYtKey by remember { mutableStateOf(false) }
    var showTgHash by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var confirmClearContacts by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp)
    ) {
        item {
            Text(
                text = "Настройки",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
        }

        feedback?.let { msg ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp, contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Success, modifier = Modifier.size(18.dp))
                            Text(msg, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { viewModel.dismissFeedback() }) {
                            Text("ОК", color = AccentBlue)
                        }
                    }
                }
            }
        }

        // Section: YouTube Data API v3
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("YouTube Data API v3")
                GlassCard(modifier = Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)), cornerRadius = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField(
                            value = apiKey,
                            onValueChange = { viewModel.updateApiKey(it) },
                            label = "API ключ",
                            placeholder = "AIza...",
                            visualTransformation = if (showYtKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showYtKey = !showYtKey },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showYtKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Показать/скрыть ключ",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        )
                        Text(
                            text = "Google Cloud → APIs & Services → Credentials (без ограничений или Android SHA-1)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        keyTestStatus?.let { (ok, statusMsg) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (ok) Success else ErrorColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = statusMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ok) Success else ErrorColor
                                )
                            }
                        }
                        LiquidGradientButton(
                            text = if (testingKey) "Проверяем ключ..." else "Сохранить и проверить API",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.saveAndValidateYoutubeKey()
                            },
                            loading = testingKey,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Section: Telegram MTProto
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("Telegram MTProto (TDLib)")
                GlassCard(modifier = Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)), cornerRadius = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField(
                            value = tgApiId,
                            onValueChange = { viewModel.updateTgApiId(it) },
                            label = "API ID",
                            placeholder = "12345678"
                        )
                        AppTextField(
                            value = tgApiHash,
                            onValueChange = { viewModel.updateTgApiHash(it) },
                            label = "API Hash",
                            placeholder = "32-символьный хеш с my.telegram.org",
                            visualTransformation = if (showTgHash) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showTgHash = !showTgHash },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showTgHash) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Показать/скрыть",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        )
                        Text(
                            text = "Получите на my.telegram.org. Шифруется локально через Android KeyStore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }

        // Section: Outreach Settings
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("Параметры рассылки")
                GlassCard(modifier = Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)), cornerRadius = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppTextField(
                                value = delayMin,
                                onValueChange = { viewModel.updateDelayMin(it) },
                                label = "Пауза мин. (сек)",
                                modifier = Modifier.weight(1f)
                            )
                            AppTextField(
                                value = delayMax,
                                onValueChange = { viewModel.updateDelayMax(it) },
                                label = "Пауза макс. (сек)",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        val presetSelected = when {
                            delayMin == "15" && delayMax == "25" -> "15-25"
                            delayMin == "20" && delayMax == "30" -> "20-30"
                            delayMin == "30" && delayMax == "60" -> "30-60"
                            else -> ""
                        }
                        SegmentedControl(
                            options = listOf("15-25" to "15–25 с", "20-30" to "20–30 с", "30-60" to "30–60 с"),
                            selected = presetSelected,
                            onSelect = { key ->
                                val (minP, maxP) = when (key) {
                                    "15-25" -> 15 to 25
                                    "30-60" -> 30 to 60
                                    else -> 20 to 30
                                }
                                viewModel.updateDelayMin(minP.toString())
                                viewModel.updateDelayMax(maxP.toString())
                            }
                        )
                        if (templates.isNotEmpty()) {
                            CardDivider()
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Шаблон по умолчанию",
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
                                            selected = defaultTemplateId == tpl.id || (defaultTemplateId == -1L && tpl == templates.first()),
                                            onClick = { viewModel.setDefaultTemplate(tpl.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section: Quota & Appearance
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("Квота и оформление")
                GlassCard(modifier = Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)), cornerRadius = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Дневная квота поисков",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$usedToday / $dailyLimit",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = AccentBlue
                            )
                        }
                        AppTextField(
                            value = dailyLimit,
                            onValueChange = { viewModel.updateDailyLimit(it) },
                            label = "Лимит запросов в сутки"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SecondaryButton(
                                text = "Сбросить квоту",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.resetQuota()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            LiquidGradientButton(
                                text = if (saved) "Сохранено" else "Сохранить всё",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.saveAllSettings()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        CardDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Тема оформления",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            SegmentedControl(
                                options = listOf("dark" to "Тёмная", "light" to "Светлая", "system" to "Система"),
                                selected = themeMode,
                                onSelect = { viewModel.setThemeMode(it) }
                            )
                        }
                    }
                }
            }
        }

        // Section: Data Cleanup
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("Данные")
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, contentPadding = 0.dp) {
                    Column {
                        TextButton(
                            onClick = { confirmClearHistory = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = ErrorColor, modifier = Modifier.size(18.dp))
                                Text("Очистить историю поисков", color = ErrorColor, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        CardDivider()
                        TextButton(
                            onClick = { confirmClearContacts = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = ErrorColor, modifier = Modifier.size(18.dp))
                                Text("Очистить контакты и журнал", color = ErrorColor, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = 14.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedClientifyLogo(
                        size = 42.dp,
                        cornerRadius = 11.dp,
                        shimmerIdle = true
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Clientify v1.5.1",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Встроенный YouTube-бэкенд · MTProto TDLib · Локальное шифрование",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Очистить историю?") },
            text = { Text("Все сохранённые поисковые запросы будут удалены.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearHistory()
                        confirmClearHistory = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorColor)
                ) {
                    Text("Очистить")
                }
            },
            dismissButton = { TextButton(onClick = { confirmClearHistory = false }) { Text("Отмена") } }
        )
    }

    if (confirmClearContacts) {
        AlertDialog(
            onDismissRequest = { confirmClearContacts = false },
            title = { Text("Очистить контакты?") },
            text = { Text("Будут удалены все сохранённые контакты и журнал отправок.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearContacts()
                        confirmClearContacts = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorColor)
                ) {
                    Text("Очистить")
                }
            },
            dismissButton = { TextButton(onClick = { confirmClearContacts = false }) { Text("Отмена") } }
        )
    }
}
