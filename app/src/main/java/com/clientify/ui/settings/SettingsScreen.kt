package com.clientify.ui.settings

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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.clientify.ui.components.GlassCard
import com.clientify.ui.theme.AccentBlue
import com.clientify.ui.theme.Error as ErrorColor
import com.clientify.ui.theme.Success
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val apiKey by viewModel.apiKey.collectAsState()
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
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            Text(
                text = "Настройки",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }

        feedback?.let { msg ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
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
                            Text("ОК")
                        }
                    }
                }
            }
        }

        // YouTube API Key
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "YouTube Data API v3",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { viewModel.updateApiKey(it) },
                        label = { Text("API ключ") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showYtKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showYtKey = !showYtKey }) {
                                Icon(
                                    imageVector = if (showYtKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    Text(
                        text = "console.cloud.google.com → APIs & Services → Credentials",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        }

        // Telegram MTProto Credentials
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Telegram MTProto (TDLib)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = tgApiId,
                        onValueChange = { viewModel.updateTgApiId(it) },
                        label = { Text("API ID") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = tgApiHash,
                        onValueChange = { viewModel.updateTgApiHash(it) },
                        label = { Text("API Hash") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showTgHash) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showTgHash = !showTgHash }) {
                                Icon(
                                    imageVector = if (showTgHash) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    Text(
                        text = "Получите на my.telegram.org. Шифруется через Android KeyStore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        }

        // Broadcast Delays & Default Template
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Параметры рассылки",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Пауза между сообщениями (сек)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = delayMin,
                            onValueChange = { viewModel.updateDelayMin(it) },
                            label = { Text("Мин (сек)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = delayMax,
                            onValueChange = { viewModel.updateDelayMax(it) },
                            label = { Text("Макс (сек)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15 to 25, 20 to 30, 30 to 60).forEach { (minP, maxP) ->
                            FilterChip(
                                selected = delayMin == minP.toString() && delayMax == maxP.toString(),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.updateDelayMin(minP.toString())
                                    viewModel.updateDelayMax(maxP.toString())
                                },
                                label = { Text("${minP}–${maxP}с") }
                            )
                        }
                    }

                    if (templates.isNotEmpty()) {
                        Text(
                            text = "Шаблон по умолчанию",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            templates.forEach { tpl ->
                                FilterChip(
                                    selected = defaultTemplateId == tpl.id,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setDefaultTemplate(tpl.id)
                                    },
                                    label = { Text(tpl.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quota & Save Button
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Квота поисков",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Сегодня: $usedToday / $dailyLimit",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentBlue
                        )
                    }
                    OutlinedTextField(
                        value = dailyLimit,
                        onValueChange = { viewModel.updateDailyLimit(it) },
                        label = { Text("Дневной лимит запросов") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.resetQuota()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Сбросить счётчик квоты вручную")
                    }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.saveAllSettings()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                    ) {
                        Text(if (saved) "Сохранено ✓" else "Сохранить все настройки")
                    }
                }
            }
        }

        // Theme Mode
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(
                        text = "Тема оформления",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = themeMode == "dark",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setThemeMode("dark")
                            },
                            label = { Text("Тёмная") }
                        )
                        FilterChip(
                            selected = themeMode == "light",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setThemeMode("light")
                            },
                            label = { Text("Светлая") }
                        )
                        FilterChip(
                            selected = themeMode == "system",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setThemeMode("system")
                            },
                            label = { Text("Системная") }
                        )
                    }
                }
            }
        }

        // Data Cleanup
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Управление данными",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = { confirmClearHistory = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = ErrorColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Очистить историю поисков", color = ErrorColor)
                    }
                    OutlinedButton(
                        onClick = { confirmClearContacts = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = ErrorColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Очистить контакты и журнал", color = ErrorColor)
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text(
                        text = "О приложении",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Clientify v1.1 · Личный клиент для поиска YouTube-каналов, автосбора контактов и MTProto рассылки через TDLib.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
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
