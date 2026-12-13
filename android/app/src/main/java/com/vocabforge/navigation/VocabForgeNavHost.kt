package com.vocabforge.navigation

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
    ) {
        composable(TopLevelDestination.Home.route) {
            HomeScreen(
                onStartReview = { navController.navigate(AppRoutes.REVIEW) },
                onAddWord = { navController.navigate(AppRoutes.ADD_WORD) },
                onWordClick = { navController.navigate(AppRoutes.wordDetail(it)) },
                onSeeAllWords = { navController.navigate(TopLevelDestination.Words.route) },
            )
        }
        composable(TopLevelDestination.Words.route) {
            LibraryScreen(
                onAddWord = { navController.navigate(AppRoutes.ADD_WORD) },
                onWordClick = { navController.navigate(AppRoutes.wordDetail(it)) },
            )
        }
        composable(TopLevelDestination.Practice.route) {
            PracticeScreen(
                onStartMode = { navController.navigate(AppRoutes.exercise(it)) },
                onStartReview = { navController.navigate(AppRoutes.REVIEW) },
                onStats = { navController.navigate(TopLevelDestination.Progress.route) },
            )
        }
        composable(TopLevelDestination.Progress.route) {
            ProgressScreen(
                onWordClick = { navController.navigate(AppRoutes.wordDetail(it)) },
                onHistoryClick = { navController.navigate(AppRoutes.HISTORY) },
            )
        }
        composable(TopLevelDestination.Profile.route) {
            ProfileScreen()
        }
        composable(AppRoutes.HISTORY) {
            ReviewHistoryScreen(onBack = { navController.popBackStack() })
        }
        composable(AppRoutes.REVIEW) {
            ReviewScreen(onClose = { navController.popBackStack() })
        }
        composable(AppRoutes.ADD_WORD) {
            AddWordScreen(
                onBack = { navController.popBackStack() },
                onSaved = { id ->
                    navController.popBackStack()
                    navController.navigate(AppRoutes.wordDetail(id))
                },
            )
        }
        composable(
            route = AppRoutes.WORD_DETAIL,
            arguments = listOf(navArgument("wordId") { type = NavType.StringType }),
        ) {
            WordDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(AppRoutes.editWord(id)) },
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
