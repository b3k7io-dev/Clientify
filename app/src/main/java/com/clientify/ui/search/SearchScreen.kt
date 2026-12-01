package com.clientify.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.clientify.app.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.clientify.data.util.NetworkUtils
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.ui.components.AppTextField
import com.clientify.ui.components.CardDivider
import com.clientify.ui.components.EmptyIllustrationType
import com.clientify.ui.components.EmptyStateCard
import com.clientify.ui.components.GlassCard
import com.clientify.ui.components.KpiBentoBar
import com.clientify.ui.components.LiquidGradientButton
import com.clientify.ui.components.SearchResultSkeleton
import com.clientify.ui.components.SecondaryButton
import com.clientify.ui.components.SegmentedControl
import com.clientify.ui.components.StaggeredItem
import com.clientify.ui.theme.AccentBlue
import com.clientify.ui.theme.Border
import com.clientify.ui.theme.BorderLight
import com.clientify.ui.theme.Error as ErrorColor
import com.clientify.ui.theme.Success
import com.clientify.ui.theme.SurfaceElevated
import com.clientify.ui.theme.SurfaceElevatedLight
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    rerunQuery: String? = null,
    onRerunHandled: () -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val savedUsernames by viewModel.savedUsernames.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val isOnline by NetworkUtils.observeConnectivity(context).collectAsState(
        initial = NetworkUtils.isOnline(context)
    )

    LaunchedEffect(rerunQuery) {
        if (!rerunQuery.isNullOrBlank()) {
            viewModel.searchWithQuery(rerunQuery)
            onRerunHandled()
        }
    }

    val pullRefreshState = rememberPullToRefreshState()
    LaunchedEffect(pullRefreshState.isRefreshing) {
        if (pullRefreshState.isRefreshing) {
            viewModel.refreshQuota()
            if (state.query.trim().length >= 2 && isOnline) {
                viewModel.search()
            }
            pullRefreshState.endRefresh()
        }
    }
    LaunchedEffect(state.loading) {
        if (!state.loading && pullRefreshState.isRefreshing) {
            pullRefreshState.endRefresh()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(pullRefreshState.nestedScrollConnection)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp)
        ) {
            // Single-row clean top header
            item {
                val quotaText = state.quota?.let { (limit, used, _) -> "$used / $limit" } ?: "0 / 15"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_clientify_logo),
                            contentDescription = "Clientify",
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(0.75.dp, if (isDark) Border else BorderLight, RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Text(
                            text = "Clientify",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Квота $quotaText",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = TextSecondary
                    )
                }
            }

            // Unified 3-column Bento KPI Bar
            item {
                val quotaText = state.quota?.let { (limit, used, _) -> "$used/$limit" } ?: "0/15"
                val withTg = state.stats?.first ?: state.results.count { it.extractedLinks.isNotEmpty() }
                KpiBentoBar(
                    items = listOf(
                        Triple("Каналы", "${state.results.size}", MaterialTheme.colorScheme.onSurface),
                        Triple("С Telegram", "$withTg", Success),
                        Triple("Запросы", quotaText, AccentBlue)
                    )
                )
            }

            // Search Controls Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)), cornerRadius = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        AppTextField(
                            value = state.query,
                            onValueChange = { viewModel.updateQuery(it) },
                            label = "Тема или ключевое слово",
                            placeholder = "Например: обзоры техники, дизайн",
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (state.query.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.updateQuery("") },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Очистить", tint = TextMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                viewModel.search()
                            })
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Период активности",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            SegmentedControl(
                                options = listOf(0 to "Все", 7 to "7 дн", 14 to "14 дн", 30 to "30 дн"),
                                selected = state.days,
                                onSelect = { viewModel.updateDays(it) }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Количество каналов",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            SegmentedControl(
                                options = listOf(5 to "5", 10 to "10", 15 to "15", 25 to "25"),
                                selected = state.count,
                                onSelect = { viewModel.updateCount(it) }
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleAdvanced()
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(17.dp))
                                Text(
                                    text = "Расширенные фильтры",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = if (state.advancedOpen) "Скрыть" else "Настроить",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentBlue
                            )
                        }

                        AnimatedVisibility(visible = state.advancedOpen) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CardDivider()
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AppTextField(
                                        value = if (state.minSubs == 0) "" else state.minSubs.toString(),
                                        onValueChange = { viewModel.updateMinSubs(it.toIntOrNull() ?: 0) },
                                        label = "Мин. подписчиков",
                                        placeholder = "0",
                                        modifier = Modifier.weight(1f)
                                    )
                                    AppTextField(
                                        value = state.maxSubs?.toString() ?: "",
                                        onValueChange = { viewModel.updateMaxSubs(it.toIntOrNull()) },
                                        label = "Макс. подписчиков",
                                        placeholder = "Без лимита",
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Язык каналов",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                    SegmentedControl(
                                        options = listOf("any" to "Любой", "ru" to "RU", "en" to "EN"),
                                        selected = state.lang,
                                        onSelect = { viewModel.updateLang(it) }
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.updateRequireChannelLink(!state.requireChannelLink) }
                                    ) {
                                        Checkbox(
                                            checked = state.requireChannelLink,
                                            onCheckedChange = { viewModel.updateRequireChannelLink(it) }
                                        )
                                        Text(
                                            text = "Только с Telegram в описании канала",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.updateRequireRecentLink(!state.requireRecentLink) }
                                    ) {
                                        Checkbox(
                                            checked = state.requireRecentLink,
                                            onCheckedChange = { viewModel.updateRequireRecentLink(it) }
                                        )
                                        Text(
                                            text = "Только с Telegram в недавних видео",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }

                        LiquidGradientButton(
                            text = when {
                                state.loading -> "Поиск и сбор Telegram..."
                                !isOnline -> "Нет подключения"
                                else -> "Искать каналы"
                            },
                            onClick = {
                                keyboard?.hide()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.search()
                            },
                            enabled = !state.loading && isOnline,
                            loading = state.loading,
                            modifier = Modifier.fillMaxWidth()
                        )

                        state.error?.let { err ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ErrorColor.copy(alpha = 0.12f))
                                    .border(1.dp, ErrorColor.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = ErrorColor, modifier = Modifier.size(18.dp))
                                Text(
                                    text = err,
                                    color = ErrorColor,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { viewModel.retry() }) {
                                    Text("Повтор", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            if (state.loading) {
                items(3) { SearchResultSkeleton() }
            }

            if (!state.loading && state.isFromCache && state.results.isNotEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp, contentPadding = 12.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Cached, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                            val dateStr = state.cachedAt?.let {
                                SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(it))
                            } ?: ""
                            Text(
                                text = "Показаны кэшированные результаты · $dateStr",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            state.harvestMessage?.let { msg ->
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
                            TextButton(onClick = { viewModel.dismissHarvestMessage() }) {
                                Text("ОК", color = AccentBlue)
                            }
                        }
                    }
                }
            }

            if (!state.loading && state.results.isNotEmpty()) {
                item {
                    val (withTg, inDesc, inVid) = state.stats ?: Triple(0, 0, 0)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Результаты · ${state.results.size}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Описание: $inDesc · Видео: $inVid",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        if (withTg > 0) {
                            SecondaryButton(
                                text = "Добавить все найденные Telegram в базу ($withTg)",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.harvestAllContacts()
                                },
                                tint = AccentBlue,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = state.results,
                    key = { _, ch -> ch.channelId }
                ) { index, channel ->
                    StaggeredItem(index = index) {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (channel.thumbnailUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = channel.thumbnailUrl,
                                            contentDescription = channel.title,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .border(1.dp, if (isDark) Border else BorderLight, CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = channel.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatSubs(channel.subscriberCount)} подп. · ${channel.videoCount} видео · ${formatSubs(channel.viewCount)} просм.",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val url = if (!channel.customUrl.isNullOrBlank()) {
                                                "https://www.youtube.com/${channel.customUrl}"
                                            } else {
                                                "https://www.youtube.com/channel/${channel.channelId}"
                                            }
                                            runCatching { uriHandler.openUri(url) }
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = "Открыть канал", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }

                                if (channel.description.isNotBlank()) {
                                    Text(
                                        text = channel.description.take(180) + if (channel.description.length > 180) "…" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (channel.extractedLinks.isNotEmpty()) {
                                    CardDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Telegram · ${channel.linkSource}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        channel.extractedLinks.forEach { link ->
                                            val normalized = TelegramLinkExtractor.normalizeUsername(link)?.lowercase()
                                            val isSaved = normalized != null && normalized in savedUsernames
                                            val chipBg = if (isSaved) {
                                                Success.copy(alpha = 0.14f)
                                            } else if (isDark) SurfaceElevated else SurfaceElevatedLight
                                            val chipBorder = if (isSaved) Success.copy(alpha = 0.45f) else if (isDark) Border else BorderLight
                                            val fg = if (isSaved) Success else AccentBlue

                                            Row(
                                                modifier = Modifier
                                                    .heightIn(min = 36.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(chipBg)
                                                    .border(1.dp, chipBorder, RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        if (!isSaved) {
                                                            viewModel.addSingleChannelContact(channel, link)
                                                        } else {
                                                            clipboard.setText(AnnotatedString(TelegramLinkExtractor.formatHandle(link)))
                                                        }
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isSaved) Icons.Default.Check else Icons.Default.Link,
                                                    contentDescription = null,
                                                    tint = fg,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = TelegramLinkExtractor.formatHandle(link),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isSaved) Success else MaterialTheme.colorScheme.onSurface
                                                )
                                                Icon(
                                                    imageVector = if (isSaved) Icons.Default.ContentCopy else Icons.Default.Add,
                                                    contentDescription = null,
                                                    tint = fg,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (!state.loading && state.error == null) {
                item {
                    EmptyStateCard(
                        type = EmptyIllustrationType.SEARCH,
                        title = "Готово к поиску",
                        subtitle = "Укажите тему и фильтры — Clientify соберёт YouTube-каналы и извлечёт личные Telegram-аккаунты."
                    )
                }
            }
        }

        PullToRefreshContainer(
            state = pullRefreshState,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

private fun formatSubs(n: Long): String {
    return when {
        n >= 1_000_000 -> String.format(Locale.US, "%.1fM", n / 1_000_000.0)
        n >= 1_000 -> String.format(Locale.US, "%.1fK", n / 1_000.0)
        else -> n.toString()
    }
}
