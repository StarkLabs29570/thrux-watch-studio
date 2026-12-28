package com.thrux.watchstudio.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DesignServices
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppDestination(
    val route: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "Dashboard", "Home", Icons.Outlined.Dashboard),
    EDITOR("editor", "Watch Face Editor", "Editor", Icons.Outlined.DesignServices),
    LIBRARY("library", "Theme Library", "Themes", Icons.Outlined.CollectionsBookmark),
    DEVICE("device", "Device Manager", "Device", Icons.Outlined.Bluetooth),
    COMPATIBILITY("compatibility", "Compatibility", "Compat", Icons.Outlined.VerifiedUser),
    SETTINGS("settings", "Settings", "Settings", Icons.Outlined.Settings)
}
