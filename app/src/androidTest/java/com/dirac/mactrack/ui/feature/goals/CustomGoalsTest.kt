package com.dirac.mactrack.ui.feature.goals

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.ui.theme.MacTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomGoalsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun commasAreSavedAndUnreadableNumbersBlockSaving() {
        var saved: List<Double>? = null
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MacTrackTheme {
                        Column {
                            CustomReassess(2000.0, 140.0, 200.0, 70.0, onSwitch = {},
                                onSave = { calories, protein, carb, fat -> saved = listOf(calories, protein, carb, fat) })
                        }
                    }
                }
            }
            compose.onNodeWithText("Calories").performTextReplacement("-2200")
            compose.onNodeWithText("Enter a number, like 12.5").assertIsDisplayed()
            compose.onNodeWithText("Save new goal").assertIsNotEnabled()

            compose.onNodeWithText("Protein (g)").performTextReplacement("137,5")
            compose.onNodeWithText("Calories").performTextReplacement("2,200")
            compose.onNodeWithText("Enter a number, like 12.5").assertDoesNotExist()
            compose.onNodeWithText("Save new goal").performClick()
            compose.runOnIdle { assertEquals(listOf(2200.0, 137.5, 200.0, 70.0), saved) }
        }
    }

    @Test
    fun macrosUpdateCaloriesWhichCanStillBeChanged() {
        var saved: List<Double>? = null
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MacTrackTheme {
                        Column {
                            CustomReassess(2000.0, 140.0, 200.0, 70.0, onSwitch = {},
                                onSave = { calories, protein, carb, fat -> saved = listOf(calories, protein, carb, fat) })
                        }
                    }
                }
            }
            // Opening the form keeps the saved calories, even when the macros add up to something else.
            compose.onNodeWithText("Calories").assertTextContains("2000")
            compose.onNodeWithText("Protein (g)").performTextReplacement("150")
            compose.onNodeWithText("Calories").assertTextContains("2030")
            compose.onNodeWithText("Carbs (g)").performTextReplacement("100")
            compose.onNodeWithText("Calories").assertTextContains("1630")
            compose.onNodeWithText("Fat (g)").performTextReplacement("80")
            compose.onNodeWithText("Calories").assertTextContains("1720")

            compose.onNodeWithText("Calories").performTextReplacement("1800")
            compose.onNodeWithText("Fat (g)").assertTextContains("80")
            compose.onNodeWithText("Save new goal").performClick()
            compose.runOnIdle { assertEquals(listOf(1800.0, 150.0, 100.0, 80.0), saved) }

            compose.onNodeWithText("Protein (g)").performTextReplacement("160")
            compose.onNodeWithText("Calories").assertTextContains("1760")
        }
    }
}
