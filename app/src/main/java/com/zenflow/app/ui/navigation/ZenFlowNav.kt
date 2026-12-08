package com.zenflow.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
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
import com.zenflow.app.ui.theme.ZenBorder
import com.zenflow.app.ui.theme.ZenForest
import com.zenflow.app.ui.theme.ZenSurface
import com.zenflow.app.ui.theme.ZenSurfaceVariant
import com.zenflow.app.ui.theme.ZenTextMuted
import kotlinx.coroutines.launch

enum class ZenFlowRoute(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val showInDrawer: Boolean = true
) {
    DASHBOARD("dashboard", "Dashboard", Icons.Default.Dashboard),
    PLANNER("planner", "Daily Planner", Icons.Default.EventNote),
    HABITS("habits", "Habits", Icons.Default.CheckCircle),
    MAJOR_TODO("major_todo", "Goals", Icons.Default.Star),
    STUDY("study", "Study Tracker", Icons.Default.School),
    ROUTINES("routines", "Routines", Icons.Default.WbSunny),
    ANALYTICS("analytics", "Analytics", Icons.Default.Analytics),
    SETTINGS("settings", "Settings", Icons.Default.Settings),
    POMODORO("pomodoro", "Focus Timer", Icons.Default.Timer, showInDrawer = false)
}

@Composable
fun ZenFlowApp(onLockNow: () -> Unit) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = ZenFlowRoute.entries.firstOrNull { it.route == currentDestination?.route }
        ?: ZenFlowRoute.DASHBOARD

    fun navigateTo(route: ZenFlowRoute) {
        navController.navigate(route.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        if (isWideScreen) {
            // Persistent right-side vertical navigation panel on wider screens
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ZenBackground)
            ) {
                Scaffold(
                    containerColor = ZenBackground,
                    modifier = Modifier.weight(1f),
                    topBar = {
                        if (currentRoute != ZenFlowRoute.DASHBOARD) {
                            Surface(color = ZenBackground) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .height(44.dp)
                                        .padding(horizontal = 8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .clip(RoundedCornerShape(50))
                                            .clickable { navigateTo(ZenFlowRoute.DASHBOARD) }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Home,
                                            contentDescription = "Quick Dashboard",
                                            tint = ZenForest
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "Dashboard",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ZenForest
                                        )
                                    }
                                    Text(
                                        text = currentRoute.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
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

                VerticalDivider(color = ZenBorder)

                RightVerticalNavPanel(
                    currentRoute = currentRoute,
                    onSelect = ::navigateTo,
                    modifier = Modifier
                        .width(204.dp)
                        .fillMaxHeight()
                        .background(ZenSurface)
                        .statusBarsPadding()
                )
            }
        } else {
            // Collapsible right-side navigation drawer on smaller screens
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            ModalDrawerSheet(
                                drawerContainerColor = ZenSurface,
                                modifier = Modifier.width(240.dp)
                            ) {
                                RightVerticalNavContent(
                                    currentRoute = currentRoute,
                                    onSelect = { dest ->
                                        scope.launch { drawerState.close() }
                                        navigateTo(dest)
                                    }
                                )
                            }
                        }
                    }
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Scaffold(
                            containerColor = ZenBackground,
                            topBar = {
                                Surface(color = ZenBackground) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .height(46.dp)
                                            .padding(horizontal = 6.dp)
                                    ) {
                                        if (currentRoute != ZenFlowRoute.DASHBOARD) {
                                            IconButton(
                                                onClick = { navigateTo(ZenFlowRoute.DASHBOARD) },
                                                modifier = Modifier.align(Alignment.CenterStart)
                                            ) {
                                                Icon(
                                                    Icons.Default.Home,
                                                    contentDescription = "Quick Dashboard",
                                                    tint = ZenForest
                                                )
                                            }
                                            Text(
                                                text = currentRoute.label,
                                                style = MaterialTheme.typography.titleMedium,
                                                modifier = Modifier.align(Alignment.Center)
                                            )
                                        }
                                        // Right-side drawer toggle
                                        IconButton(
                                            onClick = { scope.launch { drawerState.open() } },
                                            modifier = Modifier.align(Alignment.CenterEnd)
                                        ) {
                                            Icon(Icons.Default.Menu, contentDescription = "Open right menu")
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
                }
            }
        }
    }
}

@Composable
private fun RightVerticalNavPanel(
    currentRoute: ZenFlowRoute,
    onSelect: (ZenFlowRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp)
    ) {
        RightVerticalNavContent(currentRoute = currentRoute, onSelect = onSelect)
    }
}

@Composable
private fun RightVerticalNavContent(
    currentRoute: ZenFlowRoute,
    onSelect: (ZenFlowRoute) -> Unit
) {
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "ZenFlow",
        style = MaterialTheme.typography.titleLarge,
        color = ZenForest,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
    )
    // Quick Dashboard shortcut at top of right-side nav
    if (currentRoute != ZenFlowRoute.DASHBOARD) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ZenSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clickable { onSelect(ZenFlowRoute.DASHBOARD) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Home, contentDescription = null, tint = ZenForest)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Back to Dashboard",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ZenForest
                )
            }
        }
    }
    ZenFlowRoute.entries.filter { it.showInDrawer }.forEach { dest ->
        val selected = currentRoute == dest
        NavigationDrawerItem(
            label = {
                Text(
                    dest.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) ZenForest else ZenTextMuted
                )
            },
            selected = selected,
            onClick = { onSelect(dest) },
            icon = {
                Icon(
                    dest.icon,
                    contentDescription = dest.label,
                    tint = if (selected) ZenForest else ZenTextMuted
                )
            },
            modifier = Modifier
                .height(44.dp)
                .padding(horizontal = 10.dp, vertical = 1.dp)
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
    NavHost(
        navController = navController,
        startDestination = ZenFlowRoute.DASHBOARD.route,
        modifier = modifier,
        enterTransition = { fadeIn(animationSpec = tween(450)) },
        exitTransition = { fadeOut(animationSpec = tween(450)) }
    ) {
        composable(ZenFlowRoute.DASHBOARD.route) {
            DashboardScreen(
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
        composable(ZenFlowRoute.POMODORO.route) { PomodoroScreen() }
        composable(ZenFlowRoute.ANALYTICS.route) { AnalyticsScreen() }
        composable(ZenFlowRoute.SETTINGS.route) {
            SettingsScreen(
                onLockNow = onLockNow,
                onOpenRoutines = { onNavigate(ZenFlowRoute.ROUTINES) }
            )
        }
    }
}
