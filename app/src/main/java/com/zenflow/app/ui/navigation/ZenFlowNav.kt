package com.zenflow.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zenflow.app.ui.analytics.AnalyticsScreen
import com.zenflow.app.ui.dashboard.DashboardScreen
import com.zenflow.app.ui.habits.HabitsScreen
import com.zenflow.app.ui.majortodo.MajorTodoScreen
import com.zenflow.app.ui.planner.DailyPlannerScreen
import com.zenflow.app.ui.pomodoro.PomodoroScreen
import com.zenflow.app.ui.routines.RoutinesScreen
import com.zenflow.app.ui.settings.SettingsScreen
import com.zenflow.app.ui.study.StudyScreen
import com.zenflow.app.ui.study.TopicDetailScreen
import com.zenflow.app.ui.theme.ZenBackground
import com.zenflow.app.ui.theme.ZenForest
import com.zenflow.app.ui.theme.ZenSurface
import com.zenflow.app.ui.theme.ZenSurfaceVariant
import com.zenflow.app.ui.theme.ZenTextMuted

enum class ZenFlowRoute(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val shortLabel: String = label
) {
    DASHBOARD("dashboard", "Dashboard", Icons.Default.Dashboard, shortLabel = "Home"),
    PLANNER("planner", "Daily Planner", Icons.Default.EventNote, shortLabel = "Planner"),
    HABITS("habits", "Habits", Icons.Default.CheckCircle),
    MAJOR_TODO("major_todo", "Goals", Icons.Default.Star),
    STUDY("study", "Study Tracker", Icons.Default.School),
    ROUTINES("routines", "Routines", Icons.Default.WbSunny),
    ANALYTICS("analytics", "Analytics", Icons.Default.Analytics),
    SETTINGS("settings", "Settings", Icons.Default.Settings),
    POMODORO("pomodoro", "Focus Timer", Icons.Default.Timer)
}

private val BOTTOM_BAR_ROUTES = listOf(
    ZenFlowRoute.DASHBOARD,
    ZenFlowRoute.PLANNER,
    ZenFlowRoute.HABITS,
    ZenFlowRoute.MAJOR_TODO
)

private const val TOPIC_DETAIL_ROUTE = "topic_detail/{topicId}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenFlowApp(onLockNow: () -> Unit) {
    val navController = rememberNavController()
    var showMore by remember { mutableStateOf(false) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = ZenFlowRoute.entries.firstOrNull { it.route == currentDestination?.route }
        ?: ZenFlowRoute.DASHBOARD

    val rawRoute = currentDestination?.route
    val isDetailScreen = rawRoute == TOPIC_DETAIL_ROUTE
    // Detail screens draw their own header with a back button, so no shell top bar there either
    val isDashboard = currentRoute == ZenFlowRoute.DASHBOARD || isDetailScreen
    val screenTitle = currentRoute.label
    // Hide the bar on immersive/detail screens (focus timer, topic detail)
    val hideBottomBar = isDetailScreen || currentRoute == ZenFlowRoute.POMODORO

    fun navigateTo(route: ZenFlowRoute) {
        navController.navigate(route.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (showMore) {
        ModalBottomSheet(onDismissRequest = { showMore = false }, containerColor = ZenSurface) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ZenFlowRoute.entries.filter {
                    it !in BOTTOM_BAR_ROUTES && it != ZenFlowRoute.POMODORO
                }.forEach { dest ->
                    ListItem(
                        headlineContent = { Text(dest.label) },
                        leadingContent = { Icon(dest.icon, contentDescription = null, tint = ZenForest) },
                        modifier = Modifier.fillMaxWidth().clickable {
                            showMore = false
                            if (currentRoute != dest) navigateTo(dest)
                        }
                    )
                }
            }
        }
    }

    Scaffold(
        containerColor = ZenBackground,
        topBar = {
            if (!isDashboard) {
                Surface(color = ZenBackground) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(56.dp)
                            .padding(horizontal = 4.dp)
                    ) {
                        IconButton(
                            onClick = { navigateTo(ZenFlowRoute.DASHBOARD) },
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Icon(
                                Icons.Default.Home,
                                contentDescription = "Go to Dashboard",
                                tint = ZenForest
                            )
                        }
                        Text(
                            text = screenTitle,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (!hideBottomBar) {
                NavigationBar(containerColor = ZenSurface) {
                    BOTTOM_BAR_ROUTES.forEach { dest ->
                        val selected = currentRoute == dest
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTo(dest) },
                            icon = { Icon(dest.icon, contentDescription = null) },
                            label = { Text(dest.shortLabel, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ZenForest,
                                selectedTextColor = ZenForest,
                                indicatorColor = ZenSurfaceVariant,
                                unselectedIconColor = ZenTextMuted,
                                unselectedTextColor = ZenTextMuted
                            )
                        )
                    }
                    NavigationBarItem(
                        selected = currentRoute !in BOTTOM_BAR_ROUTES,
                        onClick = { showMore = true },
                        icon = { Icon(Icons.Default.MoreHoriz, contentDescription = null) },
                        label = { Text("More", maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ZenForest,
                            selectedTextColor = ZenForest,
                            indicatorColor = ZenSurfaceVariant,
                            unselectedIconColor = ZenTextMuted,
                            unselectedTextColor = ZenTextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        ZenFlowNavHost(
            navController = navController,
            modifier = Modifier.padding(innerPadding),
            onNavigate = ::navigateTo,
            onLockNow = onLockNow
        )
    }
}

@Composable
private fun ZenFlowNavHost(
    navController: NavHostController,
    modifier: Modifier,
    onNavigate: (ZenFlowRoute) -> Unit,
    onLockNow: () -> Unit
) {
    val timer = androidx.hilt.navigation.compose.hiltViewModel<com.zenflow.app.ui.pomodoro.PomodoroViewModel>()
    val coach = androidx.hilt.navigation.compose.hiltViewModel<com.zenflow.app.ui.study.StudyPlanViewModel>()
    NavHost(
        navController = navController,
        startDestination = ZenFlowRoute.DASHBOARD.route,
        modifier = modifier,
        enterTransition = { fadeIn(animationSpec = tween(450)) },
        exitTransition = { fadeOut(animationSpec = tween(450)) }
    ) {
        composable(ZenFlowRoute.DASHBOARD.route) {
            DashboardScreen(
                studyActions = {
                    com.zenflow.app.ui.study.StudyActions(coach, timer, compact = true,
                        openTimer = { onNavigate(ZenFlowRoute.POMODORO) },
                        openHabits = { onNavigate(ZenFlowRoute.HABITS) })
                },
                onNavigateToPomodoro = { onNavigate(ZenFlowRoute.POMODORO) },
                onNavigateToHabits = { onNavigate(ZenFlowRoute.HABITS) },
                onNavigateToGoals = { onNavigate(ZenFlowRoute.PLANNER) },
                onNavigateToJournal = { onNavigate(ZenFlowRoute.PLANNER) }
            )
        }
        composable(ZenFlowRoute.PLANNER.route) { DailyPlannerScreen() }
        composable(ZenFlowRoute.HABITS.route) { HabitsScreen() }
        composable(ZenFlowRoute.MAJOR_TODO.route) { MajorTodoScreen() }
        composable(ZenFlowRoute.ROUTINES.route) { RoutinesScreen() }
        composable(ZenFlowRoute.STUDY.route) {
            StudyScreen(
                studyActions = {
                    com.zenflow.app.ui.study.StudyActions(coach, timer, compact = false,
                        openTimer = { onNavigate(ZenFlowRoute.POMODORO) })
                },
                onOpenTopicDetail = { topicId ->
                    navController.navigate("topic_detail/$topicId")
                }
            )
        }
        composable(
            route = "topic_detail/{topicId}",
            arguments = listOf(navArgument("topicId") { type = NavType.StringType })
        ) {
            TopicDetailScreen(onBack = { navController.popBackStack() })
        }
        composable(ZenFlowRoute.POMODORO.route) { PomodoroScreen(timer) }
        composable(ZenFlowRoute.ANALYTICS.route) { AnalyticsScreen() }
        composable(ZenFlowRoute.SETTINGS.route) {
            SettingsScreen(onLockNow = onLockNow)
        }
    }
}
