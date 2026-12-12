package com.recme.recorder.presentation.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    object Home : Screen("home", "Home", Icons.Default.Home)
    object Recordings : Screen("recordings", "Recordings", Icons.Default.VideoLibrary)
    object Quality : Screen("quality", "Quality", Icons.Default.Tune)
    object Storage : Screen("storage", "Storage", Icons.Default.SdStorage)
    object Settings : Screen("settings", "Settings", Icons.Default.Settings)

    companion object {
        val items get() = listOf(Home, Recordings, Quality, Storage, Settings)
    }
}
