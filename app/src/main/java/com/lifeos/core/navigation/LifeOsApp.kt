package com.lifeos.core.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lifeos.core.designsystem.LifeOsBottomNavigation
import com.lifeos.feature.calendar.CalendarRoute
import com.lifeos.feature.dashboard.DashboardRoute
import com.lifeos.feature.habits.HabitsRoute
import com.lifeos.feature.settings.SettingsRoute
import com.lifeos.feature.tasks.TasksRoute

@Composable
fun LifeOsApp(
    darkAppearance: Boolean,
    onDarkAppearanceChange: (Boolean) -> Unit,
    notificationDestination: String? = null,
    notificationRelatedId: Long? = null,
    onNotificationHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: LifeOsDestination.Home.route
    var addTaskRequest by remember { mutableIntStateOf(0) }
    var openTaskIdRequest by remember { androidx.compose.runtime.mutableStateOf<Long?>(null) }

    LaunchedEffect(notificationDestination, notificationRelatedId) {
        val destination = notificationDestination
        if (destination == LifeOsDestination.Tasks.route) openTaskIdRequest = notificationRelatedId
        if (destination != null) {
            navController.navigate(destination) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            onNotificationHandled()
        }
    }

    fun openTasks(openEditor: Boolean = false) {
        if (openEditor) addTaskRequest += 1
        navController.navigate(LifeOsDestination.Tasks.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            LifeOsBottomNavigation(
                selectedRoute = currentRoute,
                onDestinationSelected = { destination ->
                    navController.navigate(destination.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        },
    ) { contentPadding ->
        NavHost(
            navController = navController,
            startDestination = LifeOsDestination.Home.route,
            modifier = Modifier.padding(contentPadding),
            enterTransition = { fadeIn(tween(160)) },
            exitTransition = { fadeOut(tween(100)) },
        ) {
            composable(LifeOsDestination.Home.route) {
                DashboardRoute(
                    onAddTask = { openTasks(openEditor = true) },
                    onViewAllTasks = { openTasks() },
                    onOpenHabits = { navController.navigate(LifeOsDestination.Habits.route) },
                    onOpenCalendar = { navController.navigate(LifeOsDestination.Calendar.route) },
                )
            }
            composable(LifeOsDestination.Tasks.route) {
                TasksRoute(
                    openTaskEditorRequest = addTaskRequest,
                    onAddTaskRequestConsumed = { addTaskRequest = 0 },
                    openTaskId = openTaskIdRequest,
                    onTaskRequestConsumed = { openTaskIdRequest = null },
                )
            }
            composable(LifeOsDestination.Calendar.route) {
                CalendarRoute(onOpenTask = { taskId -> openTaskIdRequest = taskId; openTasks() })
            }
            composable(LifeOsDestination.Habits.route) { HabitsRoute() }
            composable(LifeOsDestination.Settings.route) {
                SettingsRoute(darkAppearance = darkAppearance, onDarkAppearanceChange = onDarkAppearanceChange)
            }
        }
    }
}
