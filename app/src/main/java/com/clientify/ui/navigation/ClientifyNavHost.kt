package com.clientify.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import com.clientify.ui.components.AnimatedClientifyLogo
import com.clientify.ui.components.MeshBackground
import com.clientify.ui.components.OfflineStatusBanner
import com.clientify.ui.contacts.ContactsScreen
import com.clientify.ui.history.HistoryScreen
import com.clientify.ui.search.SearchScreen
import com.clientify.ui.settings.SettingsScreen
import com.clientify.ui.theme.SurfaceActive
import com.clientify.ui.theme.SurfaceElevatedLight
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextMutedLight
import com.google.gson.Gson
import kotlinx.coroutines.delay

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

private fun routeIndex(route: String?): Int {
    val idx = bottomNavItems.indexOfFirst { it.route == route }
    return if (idx >= 0) idx else 0
}

@Composable
fun ClientifyNavHost() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val context = LocalContext.current
    val isOnline by NetworkUtils.observeConnectivity(context).collectAsState(
        initial = NetworkUtils.isOnline(context)
    )
    var showBrandIntro by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(420L)
        showBrandIntro = false
    }

    val navigateTab: (Screen) -> Unit = { screen ->
        navController.navigate(screen.route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    MeshBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                NativeBottomNavBar(
                    items = bottomNavItems,
                    currentRoute = currentRoute,
                    onSelect = navigateTab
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
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180))
                ) {
                    OfflineStatusBanner(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                }

                NavHost(
                    navController = navController,
                    startDestination = Screen.Search.route,
                    modifier = Modifier.weight(1f),
                    enterTransition = {
                        val from = routeIndex(initialState.destination.route)
                        val to = routeIndex(targetState.destination.route)
                        val dir = if (to >= from) 1 else -1
                        slideInHorizontally(
                            animationSpec = tween(250, easing = FastOutSlowInEasing),
                            initialOffsetX = { fullWidth -> dir * (fullWidth / 5) }
                        ) + fadeIn(tween(210, easing = FastOutSlowInEasing))
                    },
                    exitTransition = {
                        val from = routeIndex(initialState.destination.route)
                        val to = routeIndex(targetState.destination.route)
                        val dir = if (to >= from) 1 else -1
                        slideOutHorizontally(
                            animationSpec = tween(210, easing = FastOutSlowInEasing),
                            targetOffsetX = { fullWidth -> -dir * (fullWidth / 5) }
                        ) + fadeOut(tween(170, easing = FastOutSlowInEasing))
                    },
                    popEnterTransition = {
                        slideInHorizontally(
                            animationSpec = tween(250, easing = FastOutSlowInEasing),
                            initialOffsetX = { fullWidth -> -fullWidth / 5 }
                        ) + fadeIn(tween(210))
                    },
                    popExitTransition = {
                        slideOutHorizontally(
                            animationSpec = tween(210, easing = FastOutSlowInEasing),
                            targetOffsetX = { fullWidth -> fullWidth / 5 }
                        ) + fadeOut(tween(170))
                    }
                ) {
                    composable(Screen.Search.route) {
                        val savedHandle = navController.currentBackStackEntry?.savedStateHandle
                        val entryJson = savedHandle?.get<String>("rerun_entry_json")
                        val rerunEntry = remember(entryJson) {
                            entryJson?.let {
                                runCatching { Gson().fromJson(it, SearchHistoryEntry::class.java) }.getOrNull()
                            }
                        }
                        SearchScreen(
                            rerunEntry = rerunEntry,
                            onRerunHandled = {
                                savedHandle?.remove<String>("rerun_entry_json")
                            }
                        )
                    }
                    composable(Screen.History.route) {
                        HistoryScreen(
                            onRerunHistory = { entry: SearchHistoryEntry ->
                                val json = Gson().toJson(entry)
                                navigateTab(Screen.Search)
                                navController.getBackStackEntry(Screen.Search.route)
                                    .savedStateHandle["rerun_entry_json"] = json
                            }
                        )
                    }
                    composable(Screen.Contacts.route) { ContactsScreen() }
                    composable(Screen.Broadcast.route) {
                        BroadcastScreen(
                            onOpenSettings = { navigateTab(Screen.Settings) }
                        )
                    }
                    composable(Screen.Settings.route) { SettingsScreen() }
                }
            }
        }

        AnimatedVisibility(
            visible = showBrandIntro,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(250, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 1.04f, animationSpec = tween(250, easing = FastOutSlowInEasing))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedClientifyLogo(
                        size = 78.dp,
                        cornerRadius = 21.dp,
                        active = true
                    )
                    Text(
                        text = "Clientify",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun NativeBottomNavBar(
    items: List<Screen>,
    currentRoute: String?,
    onSelect: (Screen) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val barBg = if (isDark) Color(0xFF0E0E11) else Color(0xFFFCFCFE)
    val topDivider = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)
    val pillColor = if (isDark) SurfaceActive.copy(alpha = 0.65f) else SurfaceElevatedLight
    val selectedIdx = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val activeColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = if (isDark) TextMuted else TextMutedLight

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(barBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 0.75.dp, color = topDivider)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            val tabWidth = maxWidth / items.size.coerceAtLeast(1)
            val pillWidth = (tabWidth - 6.dp).coerceAtLeast(36.dp)
            val pillOffset by animateDpAsState(
                targetValue = tabWidth * selectedIdx + (tabWidth - pillWidth) / 2,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = 430f
                ),
                label = "navPillOffset"
            )
            Box(
                modifier = Modifier
                    .offset(x = pillOffset, y = 2.dp)
                    .width(pillWidth)
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(pillColor)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { screen ->
                    val selected = currentRoute == screen.route
                    val itemInteraction = remember { MutableInteractionSource() }
                    val pressed by itemInteraction.collectIsPressedAsState()
                    val animColor by animateColorAsState(
                        targetValue = if (selected) activeColor else mutedColor,
                        animationSpec = tween(180),
                        label = "navColor"
                    )
                    val itemScale by animateFloatAsState(
                        targetValue = when {
                            pressed -> 0.93f
                            selected -> 1.03f
                            else -> 1f
                        },
                        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium),
                        label = "navScale"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .scale(itemScale)
                            .clip(RoundedCornerShape(12.dp))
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
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = screen.icon,
                                contentDescription = screen.title,
                                tint = animColor,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = screen.title,
                                fontSize = 10.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = animColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
