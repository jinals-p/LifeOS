package com.lifeos.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.ui.graphics.vector.ImageVector

enum class LifeOsDestination(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "Home", Icons.Rounded.Home),
    Tasks("tasks", "Tasks", Icons.Rounded.CheckCircleOutline),
    Calendar("calendar", "Calendar", Icons.Rounded.CalendarMonth),
    Habits("habits", "Habits", Icons.Rounded.Spa),
    Settings("settings", "Settings", Icons.Rounded.Settings),
}
