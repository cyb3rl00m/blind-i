package io.github.cyb3rl00m.blindi

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import io.github.cyb3rl00m.blindi.core.flows.SetupPrefs
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Sets whether the setup wizard was finished, before the activity starts. */
class SetupDoneRule(private val done: Boolean) : ExternalResource() {
    override fun before() {
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences(SetupPrefs.FILE, Context.MODE_PRIVATE).edit().putBoolean(SetupPrefs.KEY_DONE, done).commit()
    }
}

/** The launch animation runs first; wait until [tag] appears behind it. */
fun AndroidComposeTestRule<*, *>.waitForTag(tag: String) =
    waitUntil(10_000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class NavigationTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val setupRule = SetupDoneRule(done = true)

    @get:Rule(order = 2)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appStartsOnHomeAfterSplash() {
        composeRule.waitForTag("screen_home")
        composeRule.onNodeWithTag("screen_home").assertIsDisplayed()
        composeRule.onNodeWithText("BLIND-I").assertIsDisplayed()
    }

    @Test
    fun bottomBar_reachesEveryTab() {
        composeRule.waitForTag("screen_home")
        for (route in listOf("apps", "privacy", "permissions", "vault", "home")) {
            composeRule.onNodeWithTag("nav_$route").performClick()
            composeRule.waitForTag("screen_$route")
            composeRule.onNodeWithTag("screen_$route").assertIsDisplayed()
        }
    }

    @Test
    fun settings_reportsInternetPermissionHonestly() {
        composeRule.waitForTag("screen_home")
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.onNodeWithText("Requested. Used only for features you start yourself.").assertIsDisplayed()
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class OnboardingTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val setupRule = SetupDoneRule(done = false)

    @get:Rule(order = 2)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun firstLaunch_showsWelcomeThenSetupSteps() {
        composeRule.waitForTag("get_started")
        composeRule.onNodeWithTag("get_started").performClick()
        composeRule.waitForTag("onboarding_next")
        composeRule.onNodeWithTag("onboarding_next").assertIsDisplayed()
    }
}
