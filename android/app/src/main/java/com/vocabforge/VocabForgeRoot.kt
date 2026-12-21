package com.vocabforge

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.navigation.VocabForgeApp
import com.vocabforge.ui.VocabForgeSplash
import com.vocabforge.ui.theme.VocabForgeTheme
import kotlinx.coroutines.delay

/** Shortest time the brand splash stays on screen, so it reads as intentional. */
private const val SplashMinMillis = 220L

/** Hard ceiling: never hold the splash longer than this, whatever the storage does. */
private const val SplashMaxMillis = 1_500L

@Composable
fun VocabForgeRoot() {
    val viewModel: AppViewModel = hiltViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()

    var minimumSplashElapsed by remember { mutableStateOf(false) }
    var splashTimedOut by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SplashMinMillis)
        minimumSplashElapsed = true
    }
    LaunchedEffect(Unit) {
        delay(SplashMaxMillis)
        splashTimedOut = true
    }

    // The splash stays until the saved theme and settings are actually in memory.
    // That removes the fixed one-second wait and the light -> dark theme flash that
    // used to happen when a saved theme arrived after the first frame.
    val showSplash = (!settingsLoaded && !splashTimedOut) || !minimumSplashElapsed

    VocabForgeTheme(themeMode = settings.themeMode) {
        Crossfade(
            targetState = showSplash,
            animationSpec = tween(durationMillis = 260),
            label = "splashToApp",
        ) { splashVisible ->
            if (splashVisible) {
                VocabForgeSplash()
            } else {
                VocabForgeApp()
            }
        }
    }
}
