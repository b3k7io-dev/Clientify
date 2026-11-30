package com.clientify.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.clientify.data.util.NetworkUtils
import com.clientify.domain.model.SearchHistoryEntry
import com.clientify.ui.broadcast.BroadcastScreen
import com.clientify.ui.components.MeshBackground
import com.clientify.ui.components.OfflineStatusBanner
import com.clientify.ui.contacts.ContactsScreen
import com.clientify.ui.history.HistoryScreen
import com.clientify.ui.search.SearchScreen
import com.clientify.ui.settings.SettingsScreen
import com.clientify.ui.theme.AccentBlue
import com.clientify.ui.theme.Border
import com.clientify.ui.theme.BorderLight
import com.clientify.ui.theme.TextMuted

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Search : Screen("search", "Поиск", Icons.Default.Search)
    object History : Screen("history", "История", Icons.Default.History)
    object Contacts : Screen("contacts", "Лиды", Icons.Default.People)
    object Broadcast : Screen("broadcast", "Рассылка", Icons.Default.Send)
    object Settings : Screen("settings", "Опции", Icons.Default.Settings)
}

val bottomNavItems = listOf(
    Screen.Search,
    Screen.History,
    Screen.Contacts,
    Screen.Broadcast,
    Screen.Settings
)

@Composable
fun ClientifyNavHost() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val context = LocalContext.current
    val isOnline by NetworkUtils.observeConnectivity(context).collectAsState(
        initial = NetworkUtils.isOnline(context)
    )

    MeshBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                NativeBottomNavBar(
                    items = bottomNavItems,
                    currentRoute = currentRoute,
                    onSelect = { screen ->
                        navController.navigate(screen.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                AnimatedVisibility(
                    visible = !isOnline,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    OfflineStatusBanner()
                }
                NavHost(
                    navController = navController,
                    startDestination = Screen.Search.route,
                    modifier = Modifier.weight(1f),
                    enterTransition = { fadeIn(animationSpec = tween(180)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) }
                ) {
                    composable(Screen.Search.route) {
                        val entryQuery = navController.currentBackStackEntry
                            ?.savedStateHandle?.get<String>("rerun_query")
                        SearchScreen(
                            rerunQuery = entryQuery,
                            onRerunHandled = {
                                navController.currentBackStackEntry?.savedStateHandle?.remove<String>("rerun_query")
                            }
                        )
                    }
                    composable(Screen.History.route) {
                        HistoryScreen(
                            onRerunHistory = { entry: SearchHistoryEntry ->
                                navController.navigate(Screen.Search.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                }
                                navController.getBackStackEntry(Screen.Search.route)
                                    .savedStateHandle["rerun_query"] = entry.query
                            }
                        )
                    }
                    composable(Screen.Contacts.route) { ContactsScreen() }
                    composable(Screen.Broadcast.route) { BroadcastScreen() }
                    composable(Screen.Settings.route) { SettingsScreen() }
                }
            }
        }
    }
}

/**
 * Anchored opaque-frosted bottom navigation bar inside Scaffold.bottomBar
 * so scrollable content never bleeds through behind tab icons and labels.
 */
@Composable
private fun NativeBottomNavBar(
    items: List<Screen>,
    currentRoute: String?,
    onSelect: (Screen) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val barBg = if (isDark) Color(0xFF0C0E13) else Color(0xFFFAFAFC)
    val topDivider = if (isDark) Border else BorderLight

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(barBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 0.75.dp, color = topDivider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { screen ->
                val selected = currentRoute == screen.route
                val itemInteraction = remember { MutableInteractionSource() }
                val activeColor = if (isDark) Color.White else AccentBlue
                val inactiveColor = if (isDark) TextMuted else Color(0xFF6B7280)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = itemInteraction,
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(screen)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Subtle top accent bar for active tab (no bulky pill bubble)
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) AccentBlue else Color.Transparent)
                        )
                        Icon(
                            imageVector = screen.icon,
                            contentDescription = screen.title,
                            tint = if (selected) activeColor else inactiveColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = screen.title,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) activeColor else inactiveColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
