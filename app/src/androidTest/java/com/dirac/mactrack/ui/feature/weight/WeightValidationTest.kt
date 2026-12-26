package com.dirac.mactrack.ui.feature.weight

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.entity.WeightEntry
import com.dirac.mactrack.data.repository.WeightRepository
import com.dirac.mactrack.ui.feature.more.WeightViewModel
import com.dirac.mactrack.ui.feature.onboarding.OnboardingScreen
import com.dirac.mactrack.ui.theme.MacTrackTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class WeightValidationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun rejectBadWeightsAndFutureDatesBeforeReplacingExistingRows() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            val repository = WeightRepository(database.weightEntryDao())
            val today = LocalDate.now()
            val valid = WeightEntry(date = today.toString(), weightKg = 74.0)
            repository.logWeight(valid)
            repository.logWeight(valid.copy(weightKg = 501.0))
            repository.logWeight(valid.copy(weightKg = 19.0))
            repository.logWeight(WeightEntry(date = today.plusDays(1).toString(), weightKg = 80.0))
            assertEquals(listOf(valid), database.weightEntryDao().getAllOnce())
        } finally {
            database.close()
        }
    }

    @Test fun dialogBlocksTyposAndAllowsBackfill() {
        val today = LocalDate.of(2026, 5, 15)
        var saved: Pair<Double, LocalDate>? = null
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MacTrackTheme {
                        WeightLogDialog(null, today, { kg, date -> saved = kg to date }, {})
                    }
                }
            }
            val field = compose.onNodeWithText("Weight (kg)")
            field.performTextReplacement("501")
            compose.onNodeWithText("Save").assertIsNotEnabled()
            field.performTextReplacement("19,9")
            compose.onNodeWithText("Save").assertIsNotEnabled()
            field.performTextReplacement("64,5")
            compose.onNodeWithText("Today").performClick()
            compose.onNodeWithText("16", substring = true).assertIsNotEnabled()
            compose.onNodeWithText("14", substring = true).performClick()
            compose.onNodeWithText("OK").performClick()
            compose.onNodeWithText("Save").performClick()
            compose.runOnIdle { assertEquals(64.5 to today.minusDays(1), saved) }
        }
    }

    @Test fun oldInvalidEntriesStayInHistoryButDoNotSetCurrentWeight() {
        val today = LocalDate.of(2026, 5, 15)
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            runBlocking {
                val dao = database.weightEntryDao()
                dao.insert(WeightEntry(date = "2026-05-14", weightKg = 75.0))
                dao.insert(WeightEntry(date = "2026-05-15", weightKg = 750.0))
                dao.insert(WeightEntry(date = "2026-05-16", weightKg = 76.0))
            }
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        viewModel { WeightViewModel(WeightRepository(database.weightEntryDao()), MutableStateFlow(today)) }
                        MacTrackTheme { WeightScreen() }
                    }
                }
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithText("Excluded from goals and trends").fetchSemanticsNodes().size == 2
                }
                // Current, trend and the history row.
                compose.onAllNodesWithText("75.0 kg").assertCountEquals(3)
                compose.onNodeWithText("Log at least two weigh-ins to see a trend.").assertIsDisplayed()
            }
        } finally {
            database.close()
        }
    }

    @Test fun chartShowsTrendFigureLegendAndDescriptionForEachRange() {
        val today = LocalDate.of(2026, 5, 15)
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            runBlocking {
                val dao = database.weightEntryDao()
                dao.insert(WeightEntry(date = "2025-01-01", weightKg = 90.0))
                dao.insert(WeightEntry(date = "2026-03-01", weightKg = 80.0))
                dao.insert(WeightEntry(date = "2026-03-08", weightKg = 70.0))
            }
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        viewModel { WeightViewModel(WeightRepository(database.weightEntryDao()), MutableStateFlow(today)) }
                        MacTrackTheme { WeightScreen() }
                    }
                }
                // Seven days close 63.2% of the 10 kg gap.
                val chart = "Weight chart from 2026-03-01 to 2026-03-08. 2 weigh-ins between 70.0 and 80.0 kg. " +
                    "Smoothed trend from 80.0 to 73.7 kg."
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithContentDescription(chart).fetchSemanticsNodes().size == 1
                }
                compose.onNodeWithText("73.7 kg").assertIsDisplayed()
                compose.onNodeWithText("Weigh-ins").assertIsDisplayed()
                compose.onNodeWithText("Smoothed trend").assertIsDisplayed()
                compose.onNodeWithText("1M").performClick()
                compose.onNodeWithText("No weigh-ins in this range.").assertIsDisplayed()
                compose.onNodeWithText("73.7 kg").assertIsDisplayed()
            }
        } finally {
            database.close()
        }
    }

    private fun showOnboarding(scenario: ActivityScenario<ComponentActivity>) {
        scenario.onActivity { activity ->
            activity.setContent { MacTrackTheme { OnboardingScreen() } }
        }
    }

    @Test fun onboardingUsesTheSameLimits() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            showOnboarding(scenario)
            compose.onNodeWithText("Continue without an account").performClick()
            val next = compose.onNodeWithText("Next")
            next.performClick()
            compose.onNodeWithText("Age").performTextReplacement("30")
            next.performClick()
            compose.onNodeWithText("Height (cm)").performTextReplacement("180")
            next.performClick()
            val field = compose.onNodeWithText("Weight (kg)")
            field.performTextReplacement("5")
            compose.onNodeWithText("Enter a weight from 20 to 500 kg.").assertIsDisplayed()
            next.assertIsNotEnabled()
            field.performTextReplacement("501")
            next.assertIsNotEnabled()
            field.performTextReplacement("20")
            next.assertIsEnabled()
            field.performTextReplacement("500")
            next.assertIsEnabled()
            scenario.recreate()
            showOnboarding(scenario)
            compose.onNodeWithText("500").assertIsDisplayed()
            compose.onNodeWithText("Next").assertIsEnabled()
        }
    }
}
