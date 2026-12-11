package com.awsomeone.just_in_time_stream

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.awsomeone.just_in_time_stream.core.model.DeviceTier
import com.awsomeone.just_in_time_stream.feature.browse.CatalogBrowseScreen
import com.awsomeone.just_in_time_stream.feature.detail.DetailScreen
import com.awsomeone.just_in_time_stream.feature.downloads.OfflineVaultScreen
import com.awsomeone.just_in_time_stream.feature.home.HomeScreen
import com.awsomeone.just_in_time_stream.feature.library.MyLibraryScreen
import com.awsomeone.just_in_time_stream.feature.player.PlayerScreen
import com.awsomeone.just_in_time_stream.feature.search.SearchScreen
import com.awsomeone.just_in_time_stream.feature.settings.ServersAndSettingsScreen
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.CollapsibleNavRail
import com.awsomeone.just_in_time_stream.ui.components.dpadNavigationThrottle
import com.awsomeone.just_in_time_stream.ui.components.NavDestination
import com.awsomeone.just_in_time_stream.ui.components.StardustyPillButton
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyTvTheme
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    override fun onStart() {
        super.onStart()
        (application as? StardustyTvApp)?.haNodeManager?.startForegroundPolling()
    }

    override fun onStop() {
        super.onStop()
        (application as? StardustyTvApp)?.haNodeManager?.stopForegroundPolling()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val detectedTier = (application as? StardustyTvApp)?.detectedTier ?: DeviceTier.STANDARD

        setContent {
            val perfOverride by StardustyRepository.performanceOverride.collectAsState()
            val effectiveTier = remember(perfOverride, detectedTier) {
                StardustyRepository.resolveEffectiveTier(detectedTier)
            }

            StardustyTvTheme(deviceTier = effectiveTier) {
                StardustyTvRoot(onExitApp = { finish() })
            }
        }
    }
}

@Composable
private fun StardustyTvRoot(onExitApp: () -> Unit) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val currentTabId = backStackEntry?.arguments?.getString("tabId").orEmpty()

    val downloads by StardustyRepository.downloadQueue.collectAsState()
    val haNodes by StardustyRepository.haNodes.collectAsState()
    val primaryLatency = haNodes.firstOrNull { it.isPrimary }?.latencyMs ?: 38

    val railFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var navSelectTick by remember { mutableStateOf(0) }
    var showExitDialog by remember { mutableStateOf(false) }

    LaunchedEffect(navSelectTick) {
        if (navSelectTick > 0) {
            delay(60)
            focusManager.moveFocus(FocusDirection.Right)
        }
    }

    val activeNav = when {
        currentRoute == "search" -> NavDestination.SEARCH
        currentRoute == "home" -> NavDestination.HOME
        currentRoute.startsWith("browse") -> NavDestination.entries.firstOrNull {
            it.tabId.equals(currentTabId, ignoreCase = true)
        } ?: NavDestination.DISCOVER
        currentRoute.startsWith("library") -> NavDestination.entries.firstOrNull {
            it.tabId.equals(currentTabId, ignoreCase = true)
        } ?: NavDestination.MYLIST
        currentRoute == "vault" -> NavDestination.VAULT
        currentRoute == "servers" -> NavDestination.SERVERS
        currentRoute == "settings" -> NavDestination.SETTINGS
        else -> NavDestination.HOME
    }

    val isTopLevelRoute = currentRoute == "home" ||
        currentRoute.startsWith("browse") ||
        currentRoute.startsWith("library") ||
        currentRoute == "search" ||
        currentRoute == "vault" ||
        currentRoute == "servers" ||
        currentRoute == "settings"

    BackHandler(enabled = isTopLevelRoute) {
        if (activeNav != NavDestination.HOME) {
            navController.navigate(NavDestination.HOME.route) {
                popUpTo(0) { inclusive = true }
            }
        } else {
            showExitDialog = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StardustyColors.BgCanvas)
            .dpadNavigationThrottle()
    ) {
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier
                .fillMaxSize()
                .padding(start = if (isTopLevelRoute) StardustyDimens.RailCollapsedWidth else 0.dp)
        ) {
            composable("home") {
                HomeScreen(
                    onOpenDetail = { mediaId -> navController.navigate("detail/$mediaId") },
                    onPlayMedia = { mediaId -> navController.navigate("player/$mediaId?offline=false&season=1&episode=1") },
                    onOpenDiscover = {
                        navController.navigate(NavDestination.DISCOVER.route) {
                            popUpTo("home") { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(
                route = "browse/{tabId}",
                arguments = listOf(navArgument("tabId") { type = NavType.StringType })
            ) { entry ->
                val tabId = entry.arguments?.getString("tabId") ?: "discover"
                CatalogBrowseScreen(
                    tabId = tabId,
                    onOpenDetail = { mediaId -> navController.navigate("detail/$mediaId") },
                    onPlayMedia = { mediaId -> navController.navigate("player/$mediaId?offline=false&season=1&episode=1") }
                )
            }

            composable(
                route = "library/{tabId}",
                arguments = listOf(navArgument("tabId") { type = NavType.StringType })
            ) { entry ->
                val tabId = entry.arguments?.getString("tabId") ?: "mylist"
                MyLibraryScreen(
                    tabId = tabId,
                    onOpenDetail = { mediaId -> navController.navigate("detail/$mediaId") },
                    onPlayMedia = { mediaId -> navController.navigate("player/$mediaId?offline=false&season=1&episode=1") }
                )
            }

            composable("search") {
                SearchScreen(
                    onOpenDetail = { mediaId -> navController.navigate("detail/$mediaId") },
                    onPlayMedia = { mediaId -> navController.navigate("player/$mediaId?offline=false&season=1&episode=1") }
                )
            }

            composable("vault") {
                OfflineVaultScreen(
                    onPlayOffline = { mediaId -> navController.navigate("player/$mediaId?offline=true&season=1&episode=1") }
                )
            }

            composable("servers") {
                ServersAndSettingsScreen(initialFocusServers = true)
            }

            composable("settings") {
                ServersAndSettingsScreen(initialFocusServers = false)
            }

            composable(
                route = "detail/{mediaId}",
                arguments = listOf(navArgument("mediaId") { type = NavType.LongType })
            ) { entry ->
                val mediaId = entry.arguments?.getLong("mediaId") ?: 0L
                DetailScreen(
                    mediaId = mediaId,
                    onBack = { navController.popBackStack() },
                    onPlay = { id, offline, season, episode ->
                        navController.navigate("player/$id?offline=$offline&season=$season&episode=$episode")
                    }
                )
            }

            composable(
                route = "player/{mediaId}?offline={offline}&season={season}&episode={episode}",
                arguments = listOf(
                    navArgument("mediaId") { type = NavType.LongType },
                    navArgument("offline") { type = NavType.BoolType; defaultValue = false },
                    navArgument("season") { type = NavType.IntType; defaultValue = 1 },
                    navArgument("episode") { type = NavType.IntType; defaultValue = 1 }
                )
            ) { entry ->
                val mediaId = entry.arguments?.getLong("mediaId") ?: 0L
                val isOffline = entry.arguments?.getBoolean("offline") ?: false
                val season = entry.arguments?.getInt("season") ?: 1
                val episode = entry.arguments?.getInt("episode") ?: 1
                PlayerScreen(
                    mediaId = mediaId,
                    isOfflineMode = isOffline,
                    initialSeason = season,
                    initialEpisode = episode,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        if (isTopLevelRoute) {
            CollapsibleNavRail(
                activeDestination = activeNav,
                downloadCount = downloads.size,
                primaryLatencyMs = primaryLatency,
                railFocusRequester = railFocusRequester,
                onSelect = { dest ->
                    navController.navigate(dest.route) {
                        popUpTo("home") { inclusive = false }
                        launchSingleTop = true
                    }
                    navSelectTick++
                }
            )
        }
    }

    if (showExitDialog) {
        ExitConfirmDialog(
            onDismiss = { showExitDialog = false },
            onConfirmExit = onExitApp
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ExitConfirmDialog(
    onDismiss: () -> Unit,
    onConfirmExit: () -> Unit
) {
    val stayFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { stayFocus.requestFocus() }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(380.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(StardustyColors.BgSurface)
                .border(1.5.dp, StardustyColors.AccentRose.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "Exit Stardusty TV?", style = StardustyType.ShelfHeader)
            Text(
                text = "Background downloads continue in the Foreground Download Service.",
                style = StardustyType.Body
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StardustyPillButton(
                    text = "Stay",
                    icon = Icons.Rounded.Close,
                    isPrimary = true,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).focusRequester(stayFocus)
                )
                StardustyPillButton(
                    text = "Exit",
                    icon = Icons.AutoMirrored.Rounded.ExitToApp,
                    onClick = onConfirmExit,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
