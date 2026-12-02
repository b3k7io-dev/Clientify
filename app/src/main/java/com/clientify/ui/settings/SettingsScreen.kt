package com.clientify.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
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
import com.clientify.ui.theme.Border
import com.clientify.ui.theme.BorderHighlight
import com.clientify.ui.theme.BorderLight
import com.clientify.ui.theme.SurfaceElevated
import com.clientify.ui.theme.SurfaceElevatedLight
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextMutedLight
import com.clientify.ui.theme.TextSecondary
import com.clientify.ui.theme.TextSecondaryLight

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

    var showYoutubeKey by remember { mutableStateOf(false) }
    var showTgHash by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var confirmClearContacts by remember { mutableStateOf(false) }

    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primary = MaterialTheme.colorScheme.primary
    val secColor = if (isDark) TextSecondary else TextSecondaryLight
    val mutedColor = if (isDark) TextMuted else TextMutedLight

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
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
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp, contentPadding = 10.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.dismissFeedback() }) {
                            Text("ОК", color = primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // YouTube API
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("YouTube API")
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                    cornerRadius = 14.dp,
                    contentPadding = 12.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppTextField(
                            value = apiKey,
                            onValueChange = { viewModel.updateApiKey(it) },
                            label = "API ключ",
                            placeholder = "AIza...",
                            visualTransformation = if (showYoutubeKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showYoutubeKey = !showYoutubeKey },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showYoutubeKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Показать",
                                        tint = secColor,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        )
                        keyTestStatus?.let { (ok, msg) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isDark) SurfaceElevated else SurfaceElevatedLight)
                                    .border(1.dp, if (ok) primary else if (isDark) BorderHighlight else BorderLight, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (ok) primary else secColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        LiquidGradientButton(
                            text = if (testingKey) "Проверка..." else "Сохранить и проверить",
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

        // Telegram MTProto
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("Telegram")
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                    cornerRadius = 14.dp,
                    contentPadding = 12.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            placeholder = "my.telegram.org",
                            visualTransformation = if (showTgHash) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(
                                    onClick = { showTgHash = !showTgHash },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showTgHash) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Показать",
                                        tint = secColor,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // Outreach Settings
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("Рассылка")
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                    cornerRadius = 14.dp,
                    contentPadding = 12.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextField(
                                value = delayMin,
                                onValueChange = { viewModel.updateDelayMin(it) },
                                label = "Мин. (с)",
                                modifier = Modifier.weight(1f)
                            )
                            AppTextField(
                                value = delayMax,
                                onValueChange = { viewModel.updateDelayMax(it) },
                                label = "Макс. (с)",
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
                            options = listOf("15-25" to "15–25с", "20-30" to "20–30с", "30-60" to "30–60с"),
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
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Шаблон",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = secColor
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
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

        // Quota & Theme
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("Квота и тема")
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                    cornerRadius = 14.dp,
                    contentPadding = 12.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Использовано",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$usedToday / $dailyLimit",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = secColor
                            )
                        }
                        AppTextField(
                            value = dailyLimit,
                            onValueChange = { viewModel.updateDailyLimit(it) },
                            label = "Лимит / день"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(
                                text = "Сброс квоты",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.resetQuota()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            LiquidGradientButton(
                                text = if (saved) "Сохранено" else "Сохранить",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.saveAllSettings()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        CardDivider()
                        SegmentedControl(
                            options = listOf("dark" to "Тёмная", "light" to "Светлая", "system" to "Авто"),
                            selected = themeMode,
                            onSelect = { viewModel.setThemeMode(it) }
                        )
                    }
                }
            }
        }

        // Data Cleanup
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionKicker("Данные")
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, contentPadding = 0.dp) {
                    Column {
                        TextButton(
                            onClick = { confirmClearHistory = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = secColor, modifier = Modifier.size(17.dp))
                                Text("Очистить историю", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        CardDivider()
                        TextButton(
                            onClick = { confirmClearContacts = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = secColor, modifier = Modifier.size(17.dp))
                                Text("Очистить контакты", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // Compact brand row
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 14.dp,
                contentPadding = 12.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedClientifyLogo(
                            size = 34.dp,
                            cornerRadius = 9.dp,
                            shimmerIdle = true
                        )
                        Text(
                            text = "Clientify",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "v1.5.2",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = mutedColor
                    )
                }
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Очистить историю?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearHistory()
                        confirmClearHistory = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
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
            title = { Text("Очистить контакты и журнал?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearContacts()
                        confirmClearContacts = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Очистить")
                }
            },
            dismissButton = { TextButton(onClick = { confirmClearContacts = false }) { Text("Отмена") } }
        )
    }
}
