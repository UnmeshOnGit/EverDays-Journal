package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.viewmodel.JournalViewModel

sealed class Screen(val route: String) {
    object Dashboard : Screen("dashboard")
    object Editor : Screen("editor/{date}") {
        fun createRoute(date: String) = "editor/$date"
    }
}

enum class DashboardTab(
    val title: String,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val testTag: String
) {
    CALENDAR("Calendar", Icons.Default.CalendarMonth, Icons.Default.CalendarMonth, "tab_calendar"),
    TIMELINE("Timeline", Icons.Default.FormatListBulleted, Icons.Default.FormatListBulleted, "tab_timeline"),
    SEARCH("Search", Icons.Default.Search, Icons.Default.Search, "tab_search"),
    STATS("Analytics", Icons.Default.BarChart, Icons.Default.BarChart, "tab_stats"),
    SETTINGS("Settings", Icons.Default.Settings, Icons.Default.Settings, "tab_settings")
}

@Composable
fun MainContainerScreen(
    viewModel: JournalViewModel,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.Dashboard.route,
        modifier = modifier.fillMaxSize()
    ) {
        // Main bottom-navigation dashboard frame
        composable(Screen.Dashboard.route) {
            var selectedTab by remember { mutableStateOf(DashboardTab.CALENDAR) }

            Scaffold(
                modifier = Modifier.testTag("dashboard_frame"),
                bottomBar = {
                    NavigationBar(
                        modifier = Modifier.testTag("bottom_nav_bar")
                    ) {
                        DashboardTab.values().forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.title) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedTab) {
                        DashboardTab.CALENDAR -> {
                            CalendarScreen(
                                viewModel = viewModel,
                                onNavigateToEditor = { date ->
                                    navController.navigate(Screen.Editor.createRoute(date))
                                }
                            )
                        }
                        DashboardTab.TIMELINE -> {
                            TimelineScreen(
                                viewModel = viewModel,
                                onNavigateToEditor = { date ->
                                    navController.navigate(Screen.Editor.createRoute(date))
                                }
                            )
                        }
                        DashboardTab.SEARCH -> {
                            SearchScreen(
                                viewModel = viewModel,
                                onNavigateToEditor = { date ->
                                    navController.navigate(Screen.Editor.createRoute(date))
                                }
                            )
                        }
                        DashboardTab.STATS -> {
                            StatsScreen(viewModel = viewModel)
                        }
                        DashboardTab.SETTINGS -> {
                            SettingsScreen(viewModel = viewModel)
                        }
                    }
                }
            }
        }

        // Focused editor screen
        composable(
            route = Screen.Editor.route,
            arguments = listOf(navArgument("date") { type = NavType.StringType })
        ) { backStackEntry ->
            val date = backStackEntry.arguments?.getString("date") ?: ""
            EditorScreen(
                dateString = date,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
