package com.clientify.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import androidx.navigation.NavHostController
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
import com.clientify.ui.theme.AccentPurple

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object Search : Screen("search", "Поиск", Icons.Filled.Search)
    data object History : Screen("history", "История", Icons.Filled.History)
    data object Contacts : Screen("contacts", "Лиды", Icons.Filled.People)
    data object Broadcast : Screen("broadcast", "Рассылка", Icons.Filled.Send)
    data object Settings : Screen("settings", "Опции", Icons.Filled.Tune)
}

val bottomNavItems = listOf(
    Screen.Search,
    Screen.History,
    Screen.Contacts,
    Screen.Broadcast,
    Screen.Settings
)

@Composable
fun ClientifyNavHost(navController: NavHostController = rememberNavController()) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val context = LocalContext.current
    val isOnline by NetworkUtils.observeConnectivity(context).collectAsState(
        initial = NetworkUtils.isOnline(context)
    )

    MeshBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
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
                    enterTransition = { fadeIn(animationSpec = tween(220)) },
                    exitTransition = { fadeOut(animationSpec = tween(220)) }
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

            // Floating iPhone-style Liquid Glass Bottom Dock
            LiquidFloatingDock(
                items = bottomNavItems,
                currentRoute = currentRoute,
                onSelect = { screen ->
                    navController.navigate(screen.route) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun LiquidFloatingDock(
    items: List<Screen>,
    currentRoute: String?,
    onSelect: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dockShape = RoundedCornerShape(32.dp)

    val dockBg = if (isDark) {
        Brush.linearGradient(
            listOf(
                Color(0xD910121B),
                Color(0xCC090A0F)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color(0xEEFFFFFF),
                Color(0xDCF1F5F9)
            )
        )
    }

    val dockRim = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.42f else 0.95f),
            Color.White.copy(alpha = if (isDark) 0.10f else 0.45f),
            Color.White.copy(alpha = if (isDark) 0.24f else 0.85f)
        ),
        start = Offset(0f, 0f),
        end = Offset(1000f, 200f)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 20.dp,
                shape = dockShape,
                ambientColor = AccentBlue.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
            .clip(dockShape)
            .background(dockBg)
            .border(width = 1.dp, brush = dockRim, shape = dockShape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { screen ->
            val selected = currentRoute == screen.route
            val scale by animateFloatAsState(
                targetValue = if (selected) 1.04f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "dockItemScale"
            )
            val pillShape = RoundedCornerShape(24.dp)
            val itemInteraction = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .scale(scale)
                    .clip(pillShape)
                    .then(
                        if (selected) {
                            Modifier
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            AccentBlue.copy(alpha = if (isDark) 0.28f else 0.18f),
                                            AccentPurple.copy(alpha = if (isDark) 0.24f else 0.14f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = if (isDark) 0.45f else 0.9f),
                                            AccentBlue.copy(alpha = 0.50f)
                                        )
                                    ),
                                    shape = pillShape
                                )
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        interactionSource = itemInteraction,
                        indication = null
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(screen)
                    }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = screen.icon,
                        contentDescription = screen.title,
                        tint = if (selected) {
                            if (isDark) Color.White else AccentBlue
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = screen.title,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) {
                            if (isDark) Color.White else AccentBlue
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
