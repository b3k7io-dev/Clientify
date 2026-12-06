package com.clientify.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import com.clientify.domain.model.SearchHistoryEntry
import com.clientify.ui.components.AppTextField
import com.clientify.ui.components.CardDivider
import com.clientify.ui.components.EmptyIllustrationType
import com.clientify.ui.components.EmptyStateCard
import com.clientify.ui.components.GlassCard
import com.clientify.ui.components.KpiBentoBar
import com.clientify.ui.components.LiquidGradientButton
import com.clientify.ui.components.SecondaryButton
import com.clientify.ui.components.SearchResultSkeleton
import com.clientify.ui.components.SegmentedControl
import com.clientify.ui.components.StaggeredItem
import com.clientify.ui.components.TonalInset
import com.clientify.ui.components.UnifiedTopBar
import com.clientify.ui.theme.MonoCaptionStyle
import com.clientify.ui.theme.MonoFont
import com.clientify.ui.theme.SurfaceActive
import com.clientify.ui.theme.SurfaceActiveLight
import com.clientify.ui.theme.SurfaceElevated
import com.clientify.ui.theme.SurfaceElevatedLight
import com.clientify.ui.theme.SurfaceInput
import com.clientify.ui.theme.SurfaceInputLight
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextMutedLight
import com.clientify.ui.theme.TextSecondary
import com.clientify.ui.theme.TextSecondaryLight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    rerunEntry: SearchHistoryEntry? = null,
    onRerunHandled: () -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val savedUsernames by viewModel.savedUsernames.collectAsState()
    val context = LocalContext.current
    val isOnline by NetworkUtils.observeConnectivity(context).collectAsState(
        initial = NetworkUtils.isOnline(context)
    )
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primary = MaterialTheme.colorScheme.primary
    val secColor = if (isDark) TextSecondary else TextSecondaryLight
    val mutedColor = if (isDark) TextMuted else TextMutedLight

    LaunchedEffect(rerunEntry?.id) {
        if (rerunEntry != null) {
            viewModel.searchWithHistoryEntry(rerunEntry)
            onRerunHandled()
        }
    }

    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }

    val pullRefreshState = rememberPullToRefreshState()
    LaunchedEffect(pullRefreshState.isRefreshing) {
        if (pullRefreshState.isRefreshing) {
            if (isOnline && state.query.trim().length >= 2) viewModel.search()
            pullRefreshState.endRefresh()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(pullRefreshState.nestedScrollConnection)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 64.dp, bottom = 24.dp)
        ) {
            // Search Controls Card
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)),
                    cornerRadius = 16.dp,
                    contentPadding = 12.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppTextField(
                                value = state.query,
                                onValueChange = { viewModel.updateQuery(it) },
                                placeholder = "Тема каналов...",
                                modifier = Modifier.weight(1f),
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = mutedColor, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    if (state.query.isNotEmpty()) {
                                        IconButton(
                                            onClick = { viewModel.updateQuery("") },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Очистить", tint = mutedColor, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    keyboard?.hide()
                                    if (isOnline) viewModel.search()
                                })
                            )

                            val filterInteraction = remember { MutableInteractionSource() }
                            val filterPressed by filterInteraction.collectIsPressedAsState()
                            val filterScale by animateFloatAsState(
                                targetValue = if (filterPressed) 0.94f else 1f,
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 500f),
                                label = "filterBtnScale"
                            )
                            val filterBg by animateColorAsState(
                                targetValue = when {
                                    state.advancedOpen -> if (isDark) SurfaceActive else SurfaceActiveLight
                                    isDark -> SurfaceInput
                                    else -> SurfaceInputLight
                                },
                                animationSpec = tween(180),
                                label = "filterBg"
                            )
                            val filterEdge = if (state.advancedOpen) {
                                if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
                            } else Color.Transparent

                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .scale(filterScale)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(filterBg)
                                    .border(0.75.dp, filterEdge, RoundedCornerShape(12.dp))
                                    .clickable(
                                        interactionSource = filterInteraction,
                                        indication = null
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.toggleAdvanced()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Фильтры",
                                    tint = if (state.advancedOpen) MaterialTheme.colorScheme.onSurface else secColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SegmentedControl(
                                    options = listOf(0 to "Все", 7 to "7д", 14 to "14д", 30 to "30д"),
                                    selected = state.days,
                                    onSelect = { viewModel.updateDays(it) },
                                    isMonoNumbers = true
                                )
                            }
                            Box(modifier = Modifier.weight(0.9f)) {
                                SegmentedControl(
                                    options = listOf(5 to "5", 10 to "10", 15 to "15", 25 to "25"),
                                    selected = state.count,
                                    onSelect = { viewModel.updateCount(it) },
                                    isMonoNumbers = true
                                )
                            }
                        }

                        AnimatedVisibility(visible = state.advancedOpen) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                CardDivider()
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AppTextField(
                                        value = if (state.minSubs == 0) "" else state.minSubs.toString(),
                                        onValueChange = { viewModel.updateMinSubs(it.toIntOrNull() ?: 0) },
                                        label = "От подп.",
                                        placeholder = "0",
                                        isMono = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AppTextField(
                                        value = state.maxSubs?.toString() ?: "",
                                        onValueChange = { viewModel.updateMaxSubs(it.toIntOrNull()) },
                                        label = "До подп.",
                                        placeholder = "∞",
                                        isMono = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                SegmentedControl(
                                    options = listOf("any" to "Любой", "ru" to "RU", "en" to "EN"),
                                    selected = state.lang,
                                    onSelect = { viewModel.updateLang(it) }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { viewModel.updateRequireChannelLink(!state.requireChannelLink) }
                                    ) {
                                        Checkbox(
                                            checked = state.requireChannelLink,
                                            onCheckedChange = { viewModel.updateRequireChannelLink(it) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = if (isDark) SurfaceActive else SurfaceActiveLight,
                                                checkmarkColor = MaterialTheme.colorScheme.onSurface
                                            )
                                        )
                                        Text(
                                            text = "TG в описании",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = secColor
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { viewModel.updateRequireRecentLink(!state.requireRecentLink) }
                                    ) {
                                        Checkbox(
                                            checked = state.requireRecentLink,
                                            onCheckedChange = { viewModel.updateRequireRecentLink(it) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = if (isDark) SurfaceActive else SurfaceActiveLight,
                                                checkmarkColor = MaterialTheme.colorScheme.onSurface
                                            )
                                        )
                                        Text(
                                            text = "TG в видео",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = secColor
                                        )
                                    }
                                }
                            }
                        }

                        LiquidGradientButton(
                            text = when {
                                state.loading -> "Поиск..."
                                !isOnline -> "Нет сети"
                                else -> "Найти"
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
                            TonalInset(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp, contentPadding = 10.dp) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = secColor, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { viewModel.retry() }) {
                                        Text("Повтор", color = primary, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Tabular KPI strip
            item {
                val withTg = state.stats?.first ?: state.results.count { it.extractedLinks.isNotEmpty() }
                KpiBentoBar(
                    items = listOf(
                        Triple("Каналы", "${state.results.size}", MaterialTheme.colorScheme.onSurface),
                        Triple("Telegram", "$withTg", MaterialTheme.colorScheme.onSurface),
                        Triple("В базе", "${savedUsernames.size}", secColor)
                    )
                )
            }

            if (!state.loading && state.results.isNotEmpty()) {
                val uniqueHandles = state.results
                    .flatMap { it.extractedLinks }
                    .mapNotNull { TelegramLinkExtractor.normalizeUsername(it)?.lowercase() }
                    .distinct()
                if (uniqueHandles.isNotEmpty()) {
                    val newCount = uniqueHandles.count { it !in savedUsernames }
                    item {
                        SecondaryButton(
                            text = if (newCount > 0) {
                                "В очередь рассылки (+$newCount)"
                            } else {
                                "Добавить все в очередь (${uniqueHandles.size})"
                            },
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.queueAllResultsForBroadcast()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (state.isFromCache && state.results.isNotEmpty()) {
                item {
                    val dateStr = state.cachedAt?.let {
                        SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(it))
                    } ?: ""
                    Text(
                        text = "Кэш · $dateStr",
                        style = MonoCaptionStyle,
                        color = mutedColor,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            state.harvestMessage?.let { msg ->
                item {
                    TonalInset(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp, contentPadding = 10.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.dismissHarvestMessage() }) {
                                Text("ОК", color = primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (state.loading) {
                items(3) { SearchResultSkeleton() }
            } else if (state.results.isNotEmpty()) {
                itemsIndexed(
                    items = state.results,
                    key = { _, ch -> "ch_${ch.channelId}" }
                ) { index, channel ->
                    StaggeredItem(index = index) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            contentPadding = 14.dp
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AsyncImage(
                                        model = channel.thumbnailUrl,
                                        contentDescription = channel.title,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(if (isDark) SurfaceElevated else SurfaceElevatedLight),
                                        contentScale = ContentScale.Crop
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = channel.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatSubs(channel.subscriberCount)} · ${channel.videoCount} видео · ${formatSubs(channel.viewCount)}" + if (channel.linkSource.contains("ТГК")) " · ТГК" else "",
                                            style = MonoCaptionStyle,
                                            color = mutedColor,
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
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = "Открыть", tint = secColor, modifier = Modifier.size(16.dp))
                                    }
                                }

                                if (channel.description.isNotBlank()) {
                                    Text(
                                        text = channel.description.take(140) + if (channel.description.length > 140) "…" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = secColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (channel.extractedLinks.isNotEmpty()) {
                                    CardDivider()
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        channel.extractedLinks.forEach { link ->
                                            val normalized = TelegramLinkExtractor.normalizeUsername(link)?.lowercase()
                                            val isSaved = normalized != null && normalized in savedUsernames
                                            val chipInteraction = remember { MutableInteractionSource() }
                                            val chipPressed by chipInteraction.collectIsPressedAsState()
                                            val chipScale by animateFloatAsState(
                                                targetValue = if (chipPressed) 0.94f else 1f,
                                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 500f),
                                                label = "handleChipScale"
                                            )
                                            val chipBg by animateColorAsState(
                                                targetValue = when {
                                                    isSaved -> if (isDark) SurfaceActive else SurfaceActiveLight
                                                    isDark -> SurfaceInput
                                                    else -> SurfaceInputLight
                                                },
                                                animationSpec = tween(180),
                                                label = "handleChipBg"
                                            )
                                            val fg = if (isSaved) MaterialTheme.colorScheme.onSurface else secColor
                                            val edge = if (isSaved) {
                                                if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
                                            } else Color.Transparent

                                            Row(
                                                modifier = Modifier
                                                    .scale(chipScale)
                                                    .heightIn(min = 32.dp)
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(chipBg)
                                                    .border(0.75.dp, edge, RoundedCornerShape(9.dp))
                                                    .clickable(
                                                        interactionSource = chipInteraction,
                                                        indication = null
                                                    ) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        if (!isSaved) {
                                                            viewModel.addSingleChannelContact(channel, link)
                                                        } else {
                                                            clipboard.setText(AnnotatedString(TelegramLinkExtractor.formatHandle(link)))
                                                        }
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isSaved) Icons.Default.Check else Icons.Default.Link,
                                                    contentDescription = null,
                                                    tint = fg,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = TelegramLinkExtractor.formatHandle(link),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = MonoFont
                                                    ),
                                                    fontWeight = FontWeight.Medium,
                                                    color = fg
                                                )
                                                Icon(
                                                    imageVector = if (isSaved) Icons.Default.ContentCopy else Icons.Default.Add,
                                                    contentDescription = null,
                                                    tint = fg.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(12.dp)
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
                    if (state.hasSearched) {
                        EmptyStateCard(
                            type = EmptyIllustrationType.SEARCH,
                            title = "Ничего не найдено",
                            subtitle = "Попробуйте ослабить фильтры или изменить запрос",
                            actionLabel = "Сбросить фильтры",
                            onAction = { viewModel.resetFiltersAndRetry() }
                        )
                    } else {
                        EmptyStateCard(
                            type = EmptyIllustrationType.SEARCH,
                            title = "Поиск каналов",
                            subtitle = "Введите тему для подбора лидов"
                        )
                    }
                }
            }
        }

        UnifiedTopBar(
            title = "Поиск",
            scrolled = isScrolled,
            logoActive = state.loading,
            logoShimmer = true,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        PullToRefreshContainer(
            state = pullRefreshState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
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
