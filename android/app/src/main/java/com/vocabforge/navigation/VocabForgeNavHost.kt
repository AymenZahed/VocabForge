package com.vocabforge.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.vocabforge.feature.addword.AddWordScreen
import com.vocabforge.feature.editword.EditWordScreen
import com.vocabforge.feature.exercise.ExerciseSessionScreen
import com.vocabforge.feature.history.ReviewHistoryScreen
import com.vocabforge.feature.home.HomeScreen
import com.vocabforge.feature.library.LibraryScreen
import com.vocabforge.feature.practice.PracticeScreen
import com.vocabforge.feature.profile.ProfileScreen
import com.vocabforge.feature.progress.ProgressScreen
import com.vocabforge.feature.review.ReviewScreen
import com.vocabforge.feature.worddetail.WordDetailScreen
import com.vocabforge.ui.theme.Motion

/** True when this entry is one of the five tab destinations. */
private fun NavBackStackEntry.isTopLevelRoute(): Boolean =
    TopLevelDestination.entries.any { it.route == destination.route }

/**
 * Tabs sit next to each other in a hierarchy, so switching between them cross-fades
 * instead of sliding sideways: it is cheaper to draw and reads as instant.
 * Push/pop to a detail or session screen keeps the horizontal slide.
 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
    initialState.isTopLevelRoute() && targetState.isTopLevelRoute()

@Composable
fun VocabForgeNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = TopLevelDestination.startRoute,
        modifier = modifier,
        enterTransition = {
            if (isTabSwitch()) {
                fadeIn(tween(Motion.tab))
            } else {
                fadeIn(tween(Motion.standard)) +
                    slideInHorizontally(tween(Motion.standard)) { it / 12 }
            }
        },
        exitTransition = {
            // The outgoing screen is only a backdrop; keep its exit short so the
            // incoming screen is usable as soon as possible.
            fadeOut(tween(Motion.fast))
        },
        popEnterTransition = {
            if (isTabSwitch()) {
                fadeIn(tween(Motion.tab))
            } else {
                fadeIn(tween(Motion.fast)) +
                    slideInHorizontally(tween(Motion.standard)) { -it / 12 }
            }
        },
        popExitTransition = {
            if (isTabSwitch()) {
                fadeOut(tween(Motion.tab))
            } else {
                fadeOut(tween(Motion.fast)) +
                    slideOutHorizontally(tween(Motion.standard)) { it / 12 }
            }
        },
    ) {
        composable(TopLevelDestination.Home.route) {
            HomeScreen(
                onStartReview = { navController.navigateSingle(AppRoutes.REVIEW) },
                onAddWord = { navController.navigateSingle(AppRoutes.ADD_WORD) },
                onWordClick = { navController.navigateSingle(AppRoutes.wordDetail(it)) },
                onSeeAllWords = { navController.navigateToTopLevel(TopLevelDestination.Words) },
                onPractice = { navController.navigateToTopLevel(TopLevelDestination.Practice) },
            )
        }
        composable(TopLevelDestination.Words.route) {
            LibraryScreen(
                onAddWord = { navController.navigateSingle(AppRoutes.ADD_WORD) },
                onWordClick = { navController.navigateSingle(AppRoutes.wordDetail(it)) },
            )
        }
        composable(TopLevelDestination.Practice.route) {
            PracticeScreen(
                onStartMode = { navController.navigateSingle(AppRoutes.exercise(it)) },
                onStartReview = { navController.navigateSingle(AppRoutes.REVIEW) },
                onStats = { navController.navigateToTopLevel(TopLevelDestination.Progress) },
            )
        }
        composable(TopLevelDestination.Progress.route) {
            ProgressScreen(
                onWordClick = { navController.navigateSingle(AppRoutes.wordDetail(it)) },
                onHistoryClick = { navController.navigateSingle(AppRoutes.HISTORY) },
            )
        }
        composable(TopLevelDestination.Profile.route) {
            ProfileScreen()
        }
        composable(AppRoutes.HISTORY) {
            ReviewHistoryScreen(
                onBack = { navController.popBackStack() },
                onWordClick = { navController.navigateSingle(AppRoutes.wordDetail(it)) },
            )
        }
        composable(AppRoutes.REVIEW) {
            ReviewScreen(onClose = { navController.popBackStack() })
        }
        composable(AppRoutes.ADD_WORD) {
            AddWordScreen(
                onBack = { navController.popBackStack() },
                onSaved = { id ->
                    // Replace the editor with the new entry instead of animating
                    // back to the list and then forward again.
                    navController.popBackStack()
                    navController.navigateSingle(AppRoutes.wordDetail(id))
                },
            )
        }
        composable(
            route = AppRoutes.WORD_DETAIL,
            arguments = listOf(navArgument("wordId") { type = NavType.StringType }),
        ) {
            WordDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigateSingle(AppRoutes.editWord(id)) },
                onDeleted = { navController.popBackStack() },
            )
        }
        composable(
            route = AppRoutes.EDIT_WORD,
            arguments = listOf(navArgument("wordId") { type = NavType.StringType }),
        ) {
            EditWordScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = AppRoutes.EXERCISE,
            arguments = listOf(navArgument("mode") { type = NavType.StringType }),
        ) {
            ExerciseSessionScreen(onBack = { navController.popBackStack() })
        }
    }
}
