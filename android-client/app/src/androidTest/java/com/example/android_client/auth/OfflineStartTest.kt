package com.example.android_client.auth

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.android_client.MainActivity
import com.example.android_client.detection.UsageAccess
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Run without the backend: a saved session must open the app even when the server can't be reached. */
@RunWith(AndroidJUnit4::class)
class OfflineStartTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val sessionStore = SecureSessionStore(instrumentation.targetContext)

    @Before
    fun allowLocalNetwork() {
        if (Build.VERSION.SDK_INT >= 37) instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName, Manifest.permission.ACCESS_LOCAL_NETWORK)
    }

    /** The introduction to usage access would otherwise open on top of Today. */
    @Before
    fun skipIntroduction() = UsageAccess(instrumentation.targetContext).markIntroduced()

    @After
    fun forgetSession() = sessionStore.clear()

    @Test
    fun savedSessionOpensTheAppAndSurvivesRotation() {
        sessionStore.save("not-a-real-token")
        sessionStore.saveUser(RegisteredUser("11111111-1111-1111-1111-111111111111", "Ana", null))

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Time reclaimed this week").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Time reclaimed this week").assertIsDisplayed()

            compose.onNodeWithContentDescription("Settings").performClick()
            compose.onNodeWithText("Account and devices").performClick()
            compose.onNodeWithText("You're in, Ana.").assertIsDisplayed()

            scenario.recreate()
            compose.onNodeWithText("You're in, Ana.").assertIsDisplayed()
        }
    }

    @Test
    fun withoutASessionTheWelcomeScreenShows() {
        sessionStore.clear()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Sign in with Google").assertIsDisplayed()
        }
    }
}
