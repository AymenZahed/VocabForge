package com.vocabforge.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.vocabforge.R

enum class TopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Home("home", R.string.nav_home, Icons.Outlined.Home),
    Words("words", R.string.nav_words, Icons.AutoMirrored.Outlined.MenuBook),
    Practice("practice", R.string.nav_practice, Icons.Outlined.Extension),
    Progress("progress", R.string.nav_progress, Icons.Outlined.Insights),
    Profile("profile", R.string.nav_profile, Icons.Outlined.Person),
    ;

    companion object {
        val startRoute: String = Home.route
    }
}
