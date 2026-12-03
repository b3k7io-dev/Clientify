package com.clientify.ui.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Replay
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.clientify.domain.model.SearchHistoryEntry
import com.clientify.ui.components.EmptyIllustrationType
import com.clientify.ui.components.EmptyStateCard
import com.clientify.ui.components.GlassCard
import com.clientify.ui.components.HeaderMetaPill
import com.clientify.ui.components.StaggeredItem
import com.clientify.ui.components.SwipeToDeleteContainer
import com.clientify.ui.components.TonalInset
import com.clientify.ui.components.UnifiedTopBar
import com.clientify.ui.theme.MonoCaptionStyle
import com.clientify.ui.theme.MonoFont
import com.clientify.ui.theme.SurfaceElevated
import com.clientify.ui.theme.SurfaceElevatedLight
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextMutedLight
import com.clientify.ui.theme.TextSecondary
import com.clientify.ui.theme.TextSecondaryLight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onRerunHistory: (SearchHistoryEntry) -> Unit = {},
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val history by viewModel.history.collectAsState()
    val exportMessage by viewModel.exportMessage.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primary = MaterialTheme.colorScheme.primary
    val secColor = if (isDark) TextSecondary else TextSecondaryLight
    val mutedColor = if (isDark) TextMuted else TextMutedLight

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportHistoryJson(context, it) }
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
            exportMessage?.let { msg ->
                item {
                    TonalInset(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp, contentPadding = 10.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.dismissMessage() }) {
                                Text("ОК", color = primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (history.isEmpty()) {
                item {
                    EmptyStateCard(
                        type = EmptyIllustrationType.HISTORY,
                        title = "История пуста",
                        subtitle = "Поисковые запросы появятся здесь"
                    )
                }
            } else {
                itemsIndexed(
                    items = history,
                    key = { _, entry -> "hist_${entry.id}" }
                ) { index, entry ->
                    StaggeredItem(index = index) {
                        SwipeToDeleteContainer(onDelete = { viewModel.delete(entry) }) {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 16.dp,
                                contentPadding = 13.dp,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRerunHistory(entry)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = entry.query,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${entry.resultCount} кан · ${entry.days}д · ${formatDate(entry.createdAt)}",
                                            style = MonoCaptionStyle,
                                            color = mutedColor
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onRerunHistory(entry)
                                        },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(Icons.Default.Replay, contentDescription = "Повторить", tint = secColor, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        UnifiedTopBar(
            title = "История",
            scrolled = isScrolled,
            logoShimmer = true,
            modifier = Modifier.align(Alignment.TopCenter),
            trailingContent = {
                HeaderMetaPill(text = "${history.size}")
                if (history.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isDark) SurfaceElevated else SurfaceElevatedLight)
                            .clickable { exportLauncher.launch("clientify_history.json") }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "JSON",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        )

        PullToRefreshContainer(
            state = pullRefreshState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
        )
    }
}

private fun formatDate(ts: Long): String {
    val sdf = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())
    return sdf.format(Date(ts))
}
