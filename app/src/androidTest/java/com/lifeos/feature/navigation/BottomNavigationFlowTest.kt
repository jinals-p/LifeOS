package com.lifeos.feature.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lifeos.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BottomNavigationFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun allFiveBottomNavigationSectionsOpen() {
        composeRule.onNodeWithTag("bottom_nav_tasks").performClick()
        composeRule.onNodeWithText("Your tasks").assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_calendar").performClick()
        composeRule.onNodeWithText("Daily agenda").assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_habits").performClick()
        composeRule.onNodeWithText("Your routine").assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_settings").performClick()
        composeRule.onNodeWithText("Dark appearance").assertIsDisplayed()

        composeRule.onNodeWithTag("bottom_nav_home").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(androidx.compose.ui.test.hasText("Today's progress")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Today's progress").assertIsDisplayed()
    }
}
