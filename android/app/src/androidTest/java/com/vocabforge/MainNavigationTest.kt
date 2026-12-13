package com.vocabforge

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainNavigationTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomBarShowsAllFiveDestinations() {
        listOf("Home", "My Words", "Practice", "Progress", "Profile").forEach { label ->
            rule.onNodeWithText(label).assertIsDisplayed()
        }
    }

    @Test
    fun practiceDestinationOpensPracticeScreen() {
        rule.onNodeWithText("Practice").performClick()
        rule.onNodeWithText("Choose a way to retrieve what you are learning.")
            .assertIsDisplayed()
    }
}
