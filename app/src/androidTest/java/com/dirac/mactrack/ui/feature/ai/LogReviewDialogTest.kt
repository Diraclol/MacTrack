package com.dirac.mactrack.ui.feature.ai

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.ai.MacroParser
import com.dirac.mactrack.ui.common.logDestinationLabel
import com.dirac.mactrack.ui.theme.MacTrackTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class LogReviewDialogTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun namesTheDayAndHourTheEstimateIsLoggedTo() {
        val destination = logDestinationLabel(LocalDate.now().minusDays(3), 12, LocalDate.now())
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MacTrackTheme {
                        LogReviewDialog(
                            estimate = MacroParser.Estimate(calories = 500.0, protein = 30.0, carb = 50.0, fat = 15.0),
                            destination = destination,
                            onDismiss = {},
                            onConfirm = { _, _, _, _, _ -> }
                        )
                    }
                }
            }
            compose.onNodeWithText("Log estimate").assertIsDisplayed()
            compose.onNodeWithText(destination).assertIsDisplayed()
        }
    }
}
