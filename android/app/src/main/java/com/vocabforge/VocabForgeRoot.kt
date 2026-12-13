package com.vocabforge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vocabforge.domain.model.ThemeMode
import com.vocabforge.navigation.VocabForgeApp
import com.vocabforge.ui.VocabForgeSplash
import com.vocabforge.ui.theme.VocabForgeTheme
import kotlinx.coroutines.delay

@Composable
fun VocabForgeRoot() {
    val viewModel: AppViewModel = hiltViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(900)
        showSplash = false
    }
    VocabForgeTheme(themeMode = settings.themeMode) {
        if (showSplash) {
            VocabForgeSplash()
        } else {
            VocabForgeApp()
        }
    }
}
