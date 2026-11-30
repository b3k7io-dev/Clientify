package com.clientify.ui.search

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.clientify.ui.components.EmptyIllustrationType
import com.clientify.ui.components.EmptyStateCard
import com.clientify.ui.components.GlassCard
import com.clientify.ui.components.GlassKpiTile
import com.clientify.ui.components.LiquidChip
import com.clientify.ui.components.LiquidGradientButton
import com.clientify.ui.components.SearchResultSkeleton
import com.clientify.ui.components.StaggeredItem
import com.clientify.ui.theme.AccentBlue
import com.clientify.ui.theme.AccentPurple
import com.clientify.ui.theme.Error as ErrorColor
import com.clientify.ui.theme.Success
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp)
        ) {
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Clientify",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Поиск YouTube-каналов и автосбор Telegram",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // 3-Tile Liquid Glass KPI Strip
            item {
                val quotaText = state.quota?.let { (limit, used, _) -> "$used/$limit" } ?: "0/15"
                val withTg = state.stats?.first ?: state.results.count { it.extractedLinks.isNotEmpty() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassKpiTile(
                        label = "Каналы",
                        value = "${state.results.size}",
                        accent = AccentBlue,
                        modifier = Modifier.weight(1f)
                    )
                    GlassKpiTile(
                        label = "С Telegram",
                        value = "$withTg",
                        accent = Success,
                        modifier = Modifier.weight(1f)
                    )
                    GlassKpiTile(
                        label = "Квота",
                        value = quotaText,
                        accent = AccentPurple,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Search Card (Liquid Glass)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                    Column {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = { viewModel.updateQuery(it) },
                            label = { Text("Тема / ключевое слово") },
                            placeholder = { Text("Например: обзоры гаджетов, дизайн") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, tint = AccentBlue)
                            },
                            trailingIcon = {
                                if (state.query.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateQuery("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "Очистить", tint = TextMuted)
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                viewModel.search()
                            }),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AccentBlue,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.14f)
                            )
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Период публикации",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0 to "Все", 7 to "7 дн", 14 to "14 дн", 30 to "30 дн").forEach { (days, label) ->
                                LiquidChip(
                                    label = label,
                                    selected = state.days == days,
                                    onClick = { viewModel.updateDays(days) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Количество каналов",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15, 25).forEach { c ->
                                LiquidChip(
                                    label = "$c",
                                    selected = state.count == c,
                                    onClick = { viewModel.updateCount(c) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Расширенные фильтры",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            Switch(
                                checked = state.advancedOpen,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleAdvanced()
                                }
                            )
                        }

                        AnimatedVisibility(visible = state.advancedOpen) {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = if (state.minSubs == 0) "" else state.minSubs.toString(),
                                        onValueChange = { viewModel.updateMinSubs(it.toIntOrNull() ?: 0) },
                                        label = { Text("Мин. подп.") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    OutlinedTextField(
                                        value = state.maxSubs?.toString() ?: "",
                                        onValueChange = { viewModel.updateMaxSubs(it.toIntOrNull()) },
                                        label = { Text("Макс. подп.") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Язык контента",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("any" to "Любой", "ru" to "RU", "en" to "EN").forEach { (code, label) ->
                                        LiquidChip(
                                            label = label,
                                            selected = state.lang == code,
                                            onClick = { viewModel.updateLang(code) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = state.requireChannelLink,
                                        onCheckedChange = { viewModel.updateRequireChannelLink(it) }
                                    )
                                    Text(
                                        text = "Только с Telegram в описании канала",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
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

                        Spacer(modifier = Modifier.height(16.dp))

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
                            Spacer(modifier = Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(ErrorColor.copy(alpha = 0.12f))
                                    .border(1.dp, ErrorColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                    .padding(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = err,
                                        color = ErrorColor,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(onClick = { viewModel.retry() }) {
                                        Text("Повторить", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                                    }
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
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, contentPadding = 12.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Cached, contentDescription = null, tint = AccentPurple, modifier = Modifier.size(18.dp))
                            val dateStr = state.cachedAt?.let {
                                SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(it))
                            } ?: ""
                            Text(
                                text = "Кэшированные результаты ($dateStr)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            state.harvestMessage?.let { msg ->
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, contentPadding = 12.dp) {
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Результаты (${state.results.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Канал: $inDesc · Видео: $inVid",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }

                        if (withTg > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                AccentBlue.copy(alpha = 0.16f),
                                                AccentPurple.copy(alpha = 0.14f)
                                            )
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        Brush.linearGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.35f),
                                                AccentBlue.copy(alpha = 0.45f)
                                            )
                                        ),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.harvestAllContacts()
                                    }
                                    .padding(vertical = 12.dp, horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = AccentBlue)
                                    Text(
                                        text = "Автосбор всех Telegram в базу ($withTg)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = state.results,
                    key = { _, ch -> ch.channelId }
                ) { index, channel ->
                    StaggeredItem(index = index) {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                            Column {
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
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = channel.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${formatSubs(channel.subscriberCount)} подп. · ${channel.videoCount} видео · ${formatSubs(channel.viewCount)} просм.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    IconButton(onClick = {
                                        val url = if (!channel.customUrl.isNullOrBlank()) {
                                            "https://www.youtube.com/${channel.customUrl}"
                                        } else {
                                            "https://www.youtube.com/channel/${channel.channelId}"
                                        }
                                        runCatching { uriHandler.openUri(url) }
                                    }) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = "Открыть канал", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }

                                if (channel.description.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = channel.description.take(200) + if (channel.description.length > 200) "…" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (channel.extractedLinks.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Telegram (${channel.linkSource}):",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        channel.extractedLinks.forEach { link ->
                                            val normalized = TelegramLinkExtractor.normalizeUsername(link)?.lowercase()
                                            val isSaved = normalized != null && normalized in savedUsernames
                                            val pillColor = if (isSaved) Success else AccentBlue
                                            val pillShape = RoundedCornerShape(50)

                                            Row(
                                                modifier = Modifier
                                                    .clip(pillShape)
                                                    .background(pillColor.copy(alpha = 0.16f))
                                                    .border(1.dp, pillColor.copy(alpha = 0.45f), pillShape)
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        if (!isSaved) {
                                                            viewModel.addSingleChannelContact(channel, link)
                                                        } else {
                                                            clipboard.setText(AnnotatedString(TelegramLinkExtractor.formatHandle(link)))
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isSaved) Icons.Default.Check else Icons.Default.Link,
                                                    contentDescription = null,
                                                    tint = pillColor,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = TelegramLinkExtractor.formatHandle(link),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = pillColor
                                                )
                                                Icon(
                                                    imageVector = if (isSaved) Icons.Default.ContentCopy else Icons.Default.Add,
                                                    contentDescription = null,
                                                    tint = pillColor,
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
                        subtitle = "Введите тему и фильтры — Clientify найдёт каналы и соберёт личные Telegram-аккаунты из описаний и видео."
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
