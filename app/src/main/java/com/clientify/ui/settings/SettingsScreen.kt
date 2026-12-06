package com.clientify.ui.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.clientify.ui.components.AppTextField
import com.clientify.ui.components.CardDivider
import com.clientify.ui.components.GlassCard
import com.clientify.ui.components.HeaderMetaPill
import com.clientify.ui.components.LiquidGradientButton
import com.clientify.ui.components.SecondaryButton
import com.clientify.ui.components.SectionKicker
import com.clientify.ui.components.SegmentedControl
import com.clientify.ui.components.TonalInset
import com.clientify.ui.components.UnifiedTopBar
import com.clientify.ui.theme.TextSecondary
import com.clientify.ui.theme.TextSecondaryLight

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val apiKey by viewModel.apiKey.collectAsState()
    val keyTestStatus by viewModel.keyTestStatus.collectAsState()
    val testingKey by viewModel.testingKey.collectAsState()
    val tgApiId by viewModel.tgApiId.collectAsState()
    val tgApiHash by viewModel.tgApiHash.collectAsState()
    val delayMin by viewModel.delayMin.collectAsState()
    val delayMax by viewModel.delayMax.collectAsState()
    val batchSize by viewModel.batchSize.collectAsState()
    val batchPauseMin by viewModel.batchPauseMin.collectAsState()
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 64.dp, bottom = 24.dp)
        ) {
            feedback?.let { msg ->
                item {
                    TonalInset(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp, contentPadding = 10.dp) {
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
                        cornerRadius = 16.dp,
                        contentPadding = 14.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppTextField(
                                value = apiKey,
                                onValueChange = { viewModel.updateApiKey(it) },
                                label = "API ключ",
                                placeholder = "AIza...",
                                isMono = true,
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
                                TonalInset(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp, contentPadding = 9.dp) {
                                    Row(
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
                            }
                            SecondaryButton(
                                text = if (testingKey) "Проверка..." else "Проверить ключ",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.saveAndValidateYoutubeKey()
                                },
                                enabled = !testingKey,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Telegram API (canonical place — no duplication with BroadcastScreen)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionKicker("Telegram API")
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = 14.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppTextField(
                                value = tgApiId,
                                onValueChange = { viewModel.updateTgApiId(it) },
                                label = "API ID",
                                placeholder = "12345678",
                                isMono = true
                            )
                            AppTextField(
                                value = tgApiHash,
                                onValueChange = { viewModel.updateTgApiHash(it) },
                                label = "API Hash",
                                placeholder = "my.telegram.org",
                                isMono = true,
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

            // Outreach Delays
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionKicker("Рассылка")
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = 14.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppTextField(
                                    value = delayMin,
                                    onValueChange = { viewModel.updateDelayMin(it) },
                                    label = "Мин. (с)",
                                    isMono = true,
                                    modifier = Modifier.weight(1f)
                                )
                                AppTextField(
                                    value = delayMax,
                                    onValueChange = { viewModel.updateDelayMax(it) },
                                    label = "Макс. (с)",
                                    isMono = true,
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
                                },
                                isMonoNumbers = true
                            )
                            CardDivider()
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppTextField(
                                    value = batchSize,
                                    onValueChange = { viewModel.updateBatchSize(it) },
                                    label = "В пачке (шт)",
                                    isMono = true,
                                    modifier = Modifier.weight(1f)
                                )
                                AppTextField(
                                    value = batchPauseMin,
                                    onValueChange = { viewModel.updateBatchPauseMin(it) },
                                    label = "Пауза пачек (м)",
                                    isMono = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            val batchPreset = when {
                                batchSize == "3" && batchPauseMin == "5" -> "3-5"
                                batchSize == "3" && batchPauseMin == "10" -> "3-10"
                                batchSize == "5" && batchPauseMin == "5" -> "5-5"
                                else -> ""
                            }
                            SegmentedControl(
                                options = listOf("3-5" to "3 / 5м", "3-10" to "3 / 10м", "5-5" to "5 / 5м"),
                                selected = batchPreset,
                                onSelect = { key ->
                                    val (sz, mn) = when (key) {
                                        "3-10" -> 3 to 10
                                        "5-5" -> 5 to 5
                                        else -> 3 to 5
                                    }
                                    viewModel.updateBatchSize(sz.toString())
                                    viewModel.updateBatchPauseMin(mn.toString())
                                },
                                isMonoNumbers = true
                            )
                        }
                    }
                }
            }

            // Theme & Primary Save CTA
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionKicker("Оформление")
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                        cornerRadius = 16.dp,
                        contentPadding = 14.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SegmentedControl(
                                options = listOf("dark" to "Тёмная", "light" to "Светлая", "system" to "Авто"),
                                selected = themeMode,
                                onSelect = { viewModel.setThemeMode(it) }
                            )
                            CardDivider()
                            LiquidGradientButton(
                                text = if (saved) "Сохранено" else "Сохранить",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.saveAllSettings()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Data Cleanup
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionKicker("Данные")
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, contentPadding = 0.dp) {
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
        }

        UnifiedTopBar(
            title = "Опции",
            scrolled = isScrolled,
            logoShimmer = true,
            modifier = Modifier.align(Alignment.TopCenter),
            trailingContent = {
                HeaderMetaPill(text = "v1.6.5")
            }
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Очистить историю?", fontWeight = FontWeight.SemiBold) },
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
            title = { Text("Очистить контакты и журнал?", fontWeight = FontWeight.SemiBold) },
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
