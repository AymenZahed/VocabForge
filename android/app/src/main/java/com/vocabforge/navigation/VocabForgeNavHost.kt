package com.vocabforge.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.NavHostController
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
            fadeIn(tween(220)) + slideInHorizontally(tween(280)) { it / 14 }
        },
        exitTransition = { fadeOut(tween(140)) },
        popEnterTransition = { fadeIn(tween(220)) },
        popExitTransition = {
            fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 14 }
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
                onAddWord = { navController.navigateSingle(AppRoutes.ADD_WORD) },
            )
        }
        composable(TopLevelDestination.Progress.route) {
            ProgressScreen(
                onWordClick = { navController.navigateSingle(AppRoutes.wordDetail(it)) },
                onHistoryClick = { navController.navigateSingle(AppRoutes.HISTORY) },
                onAddWord = { navController.navigateSingle(AppRoutes.ADD_WORD) },
            )
        }
        composable(TopLevelDestination.Profile.route) {
            ProfileScreen(onAddWord = { navController.navigateSingle(AppRoutes.ADD_WORD) })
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
