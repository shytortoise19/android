package com.zenflow.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.zenflow.app.ui.theme.ZenTextPrimary
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

enum class ZenFlowRoute(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val shortLabel: String = label
) {
    DASHBOARD("dashboard", "Dashboard", Icons.Default.Dashboard, shortLabel = "Home"),
    PLANNER("planner", "Daily Planner", Icons.AutoMirrored.Filled.EventNote, shortLabel = "Planner"),
    HABITS("habits", "Habits", Icons.Default.CheckCircle),
    JOURNAL("journal", "Journal", Icons.Default.Star),
    STUDY("study", "Study Tracker", Icons.Default.School, shortLabel = "Study"),
    ROUTINES("routines", "Routines", Icons.Default.WbSunny),
    FINANCE("finance", "Finance", Icons.Default.AccountBalanceWallet),
    ANALYTICS("analytics", "Analytics", Icons.Default.Analytics),
    SETTINGS("settings", "Settings", Icons.Default.Settings),
    POMODORO("pomodoro", "Focus Timer", Icons.Default.Timer)
}

private val BOTTOM_BAR_ROUTES = listOf(
    ZenFlowRoute.DASHBOARD,
    ZenFlowRoute.PLANNER,
    ZenFlowRoute.STUDY,
    ZenFlowRoute.ANALYTICS,
    ZenFlowRoute.FINANCE
)

private const val TOPIC_DETAIL_ROUTE = "topic_detail/{topicId}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenFlowApp(onLockNow: () -> Unit) {
    val navController = rememberNavController()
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
        val startId = navController.graph.findStartDestination().id
        if (route == ZenFlowRoute.DASHBOARD) {
            if (currentRoute != ZenFlowRoute.DASHBOARD) {
                if (!navController.popBackStack(startId, inclusive = false)) {
                    navController.navigate(route.route) { launchSingleTop = true }
                }
            }
            return
        }
        navController.navigate(route.route) {
            popUpTo(startId) { saveState = true }
            launchSingleTop = true
            restoreState = true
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(32.dp),
                        color = ZenTextPrimary,
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BOTTOM_BAR_ROUTES.forEach { dest ->
                                val selected = currentRoute == dest
                                val tint = if (selected) ZenSurface else ZenSurfaceVariant.copy(alpha = 0.72f)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(if (selected) ZenSurface.copy(alpha = 0.16f) else Color.Transparent)
                                        .selectable(
                                            selected = selected,
                                            role = Role.Tab,
                                            onClick = { navigateTo(dest) }
                                        )
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        dest.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = tint
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        dest.shortLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = tint,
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
    val notebook = androidx.hilt.navigation.compose.hiltViewModel<com.zenflow.app.ui.dashboard.DashboardViewModel>()
    val habits = androidx.hilt.navigation.compose.hiltViewModel<com.zenflow.app.ui.habits.HabitsViewModel>()
    val routines = androidx.hilt.navigation.compose.hiltViewModel<com.zenflow.app.ui.routines.RoutinesViewModel>()
    val timer = androidx.hilt.navigation.compose.hiltViewModel<com.zenflow.app.ui.pomodoro.PomodoroViewModel>().engine
    val coach = androidx.hilt.navigation.compose.hiltViewModel<com.zenflow.app.ui.study.StudyPlanViewModel>()
    com.zenflow.app.ui.habits.HabitRecorder(habits)
    NavHost(
        navController = navController,
        startDestination = ZenFlowRoute.DASHBOARD.route,
        modifier = modifier,
        enterTransition = { fadeIn(animationSpec = tween(450)) },
        exitTransition = { fadeOut(animationSpec = tween(450)) }
    ) {
        composable(ZenFlowRoute.DASHBOARD.route) {
            DashboardScreen(notebook, habits, routines, timer,
                focus = { onNavigate(ZenFlowRoute.POMODORO) },
                settings = { onNavigate(ZenFlowRoute.SETTINGS) },
                openHabits = { onNavigate(ZenFlowRoute.HABITS) },
                planner = { onNavigate(ZenFlowRoute.PLANNER) },
                journal = {
                    navController.navigate(ZenFlowRoute.JOURNAL.route) { launchSingleTop = true }
                })
        }
        composable(ZenFlowRoute.PLANNER.route) { DailyPlannerScreen() }
        composable(ZenFlowRoute.HABITS.route) {
            HabitsScreen(habits, routines, openRoutines = { onNavigate(ZenFlowRoute.ROUTINES) })
        }
        composable(ZenFlowRoute.JOURNAL.route) { com.zenflow.app.ui.dashboard.JournalScreen(notebook) }
        composable(ZenFlowRoute.ROUTINES.route) { RoutinesScreen(routines, habits) }
        composable(ZenFlowRoute.STUDY.route) {
            StudyScreen(
                studyActions = { insights ->
                    com.zenflow.app.ui.study.StudyActions(coach, timer, insights = insights,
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
        composable(ZenFlowRoute.FINANCE.route) { com.zenflow.app.ui.notebook.FinanceScreen() }
        composable(ZenFlowRoute.ANALYTICS.route) { AnalyticsScreen() }
        composable(ZenFlowRoute.SETTINGS.route) {
            SettingsScreen(onLockNow = onLockNow)
        }
    }
}
