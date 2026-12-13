package com.vocabforge.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.vocabforge.R

enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Home("home", R.string.nav_home, Icons.Filled.Home),
    Words("words", R.string.nav_words, Icons.AutoMirrored.Filled.MenuBook),
    Practice("practice", R.string.nav_practice, Icons.Filled.Hub),
    Progress("progress", R.string.nav_progress, Icons.Filled.BarChart),
    Profile("profile", R.string.nav_profile, Icons.Filled.Person),
    ;

    companion object {
        val startRoute: String = Home.route
    }
}
