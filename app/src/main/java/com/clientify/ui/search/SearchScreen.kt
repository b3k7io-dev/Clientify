package com.clientify.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.clientify.ui.components.GlassCard
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextSecondary

@Composable
fun SearchScreen(viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            Text(
                text = "Clientify",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Поиск YouTube-каналов",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Quota info
        state.quota?.let { (limit, used, remaining) ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Квота: $used / $limit", style = MaterialTheme.typography.labelMedium)
                        Text("Осталось: $remaining", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                }
            }
        }

        // Search input
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = { viewModel.updateQuery(it) },
                        label = { Text("Тема / ключевое слово") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Filter chips
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.days == 7,
                            onClick = { viewModel.updateDays(7) },
                            label = { Text("7 дн") }
                        )
                        FilterChip(
                            selected = state.days == 14,
                            onClick = { viewModel.updateDays(14) },
                            label = { Text("14 дн") }
                        )
                        FilterChip(
                            selected = state.days == 30,
                            onClick = { viewModel.updateDays(30) },
                            label = { Text("30 дн") }
                        )
                        FilterChip(
                            selected = state.days == 0,
                            onClick = { viewModel.updateDays(0) },
                            label = { Text("Все") }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 25).forEach { c ->
                            FilterChip(
                                selected = state.count == c,
                                onClick = { viewModel.updateCount(c) },
                                label = { Text("$c") }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Advanced toggle
                    TextButton(onClick = { viewModel.toggleAdvanced() }) {
                        Text(if (state.advancedOpen) "Скрыть фильтры" else "Расширенные фильтры")
                    }

                    AnimatedVisibility(visible = state.advancedOpen) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = state.minSubs.toString(),
                                onValueChange = { viewModel.updateMinSubs(it.toIntOrNull() ?: 0) },
                                label = { Text("Мин. подписчиков") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            // Language
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("any" to "Любой", "ru" to "RU", "en" to "EN").forEach { (code, label) ->
                                    FilterChip(
                                        selected = state.lang == code,
                                        onClick = { viewModel.updateLang(code) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { viewModel.search() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.loading
                    ) {
                        if (state.loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Искать")
                        }
                    }

                    state.error?.let { err ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Results
        state.stats?.let { (inDesc, _, noLinks) ->
            item {
                Text(
                    text = "Найдено: ${state.results.size} каналов (в описании: $inDesc)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }

        itemsIndexed(state.results) { index, channel ->
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(
                    animationSpec = spring(
                        stiffness = Spring.StiffnessLow,
                        dampingRatio = Spring.DampingRatioNoBouncy
                    )
                ) + slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            ) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            text = channel.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatSubs(channel.subscriberCount) + " подписчиков · " + channel.videoCount + " видео",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (channel.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = channel.description.take(150) + if (channel.description.length > 150) "…" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (channel.extractedLinks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "🔗 " + channel.extractedLinks.first(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatSubs(n: Long): String {
    return when {
        n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000.0)
        n >= 1_000 -> String.format("%.1fK", n / 1_000.0)
        else -> n.toString()
    }
}
