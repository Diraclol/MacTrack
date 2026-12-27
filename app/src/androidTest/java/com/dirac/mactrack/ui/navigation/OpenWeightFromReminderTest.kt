package com.dirac.mactrack.ui.navigation

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.MacTrackApplication
import com.dirac.mactrack.MainActivity
import com.dirac.mactrack.ui.theme.MacTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OpenWeightFromReminderTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun weightOpensOverTheCurrentScreenAndBackReturnsToIt() {
        var openWeight by mutableStateOf(false)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MacTrackTheme { MacTrackApp(openWeight = openWeight, onWeightOpened = { openWeight = false }) }
                }
            }
            compose.onNodeWithText("More").performClick()
            compose.onNodeWithText("Your profile").assertIsDisplayed()

            compose.runOnIdle { openWeight = true }
            compose.onNodeWithText("Log weight").assertIsDisplayed()
            compose.runOnIdle { assertFalse(openWeight) }

            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithText("Your profile").assertIsDisplayed()
        }
    }

    @Test
    fun aRequestBeforeTheFirstScreenStillOpensWeight() {
        var openWeight by mutableStateOf(true)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MacTrackTheme { MacTrackApp(openWeight = openWeight, onWeightOpened = { openWeight = false }) }
                }
            }
            compose.onNodeWithText("Log weight").assertIsDisplayed()
        }
    }

    @Test
    fun reminderReusesTheOpenActivityAndKeepsTheDraft() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val builder = (context as MacTrackApplication).ingredientBuilder
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { builder.add("reminder-test", "Apple") }
            context.startActivity(MainActivity.openWeightIntent(context))
            // Without a goal the app shows onboarding, so the request stays pending on the activity.
            compose.waitUntil(timeoutMillis = 10_000) {
                var pending = false
                scenario.onActivity { pending = it.openWeight }
                pending || compose.onAllNodesWithText("Log weight").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(listOf("reminder-test"), builder.items.value.map { it.foodId })
        }
        builder.startTask(null)
    }
}
