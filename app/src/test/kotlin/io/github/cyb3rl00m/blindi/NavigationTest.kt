package io.github.cyb3rl00m.blindi

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class NavigationTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appStartsOnHome() {
        composeRule.onNodeWithTag("screen_home").assertIsDisplayed()
        composeRule.onNodeWithText("BLIND-I").assertIsDisplayed()
    }

    @Test
    fun bottomBar_reachesEveryTopLevelScreen() {
        for (route in listOf("privacy", "apps", "security", "settings", "home")) {
            composeRule.onNodeWithTag("nav_$route").performClick()
            composeRule.onNodeWithTag("screen_$route").assertIsDisplayed()
        }
    }

    @Test
    fun settings_reportsInternetPermissionHonestly() {
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.onNodeWithText("Requested. Used only for features you start yourself.").assertIsDisplayed()
    }
}
