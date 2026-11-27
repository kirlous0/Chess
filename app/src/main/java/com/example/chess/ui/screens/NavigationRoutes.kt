package com.example.chess.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val PLAY_MENU = "play_menu"
    const val GAME = "game"
    const val AI_COACH = "ai_coach"
    const val ANALYSIS = "analysis"
    const val GAME_REVIEW = "game_review"
    const val PUZZLES = "puzzles"
    const val OPENINGS = "openings"
    const val TRAINING = "training"
    const val PROFILE = "profile"
    const val ARCHIVE = "archive"
    const val THEMES = "themes"
    const val SETTINGS = "settings"
}

data class TopNavDestination(
    val route: String,
    val labelEn: String,
    val labelAr: String,
    val icon: ImageVector
)

val PRIMARY_NAV_ITEMS = listOf(
    TopNavDestination(Routes.HOME, "Home", "الرئيسية", Icons.Filled.Home),
    TopNavDestination(Routes.PLAY_MENU, "Play", "العب", Icons.Filled.PlayArrow),
    TopNavDestination(Routes.PUZZLES, "Puzzles", "الألغاز", Icons.Filled.Extension),
    TopNavDestination(Routes.TRAINING, "Train", "التدريب", Icons.Filled.School),
    TopNavDestination(Routes.SETTINGS, "More", "المزيد", Icons.Filled.Settings)
)
