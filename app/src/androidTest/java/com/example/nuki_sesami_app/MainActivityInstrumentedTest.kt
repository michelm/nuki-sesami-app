package com.example.nuki_sesami_app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun usesExpectedApplicationId() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.example.nuki_sesami_app", appContext.packageName)
    }

    @Test
    fun navigatesBetweenStatusSettingsAndHomeViews() {
        composeRule.onNodeWithContentDescription("Status").performClick()
        composeRule.onNodeWithText("Status").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Nuki device identifier").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Home").performClick()
        composeRule.onNodeWithText("hold").assertIsDisplayed()
    }

    @Test
    fun opensAndClosesAboutDialogFromNavigationMenu() {
        composeRule.onNodeWithContentDescription("Menu").performClick()
        composeRule.onNodeWithText("About").performClick()
        composeRule.onNodeWithText("Nuki Sesami").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
    }
}
