package com.dirac.mactrack.ui.feature.dashboard

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.repository.WeightRepository
import com.dirac.mactrack.ui.theme.MacTrackTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun tapShowsTheDaysHistoricalTargetAndSecondTapRestoresTheLoggedDayAverage() {
        val today = LocalDate.now()
        val oldDay = today.minusDays(4)
        val title = oldDay.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            runBlocking {
                val oldGoal = Goal(calorieGoal = 2000.0, proteinGoalG = 120.0, carbGoalG = 245.0, fatGoalG = 60.0,
                    createdAt = oldDay.minusDays(2).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
                database.goalDao().upsert(oldGoal)
                database.goalDao().upsert(oldGoal.copy(id = "new", calorieGoal = 2400.0, proteinGoalG = 145.0,
                    createdAt = today.minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
                val entry = MealEntry(date = oldDay.toString(), timeMinutes = 12 * 60, foodName = "Sample intake",
                    amount = 1.0, calories = 2100.0, proteinG = 135.0, carbG = 230.0, fatG = 70.0)
                database.mealEntryDao().insertAll(listOf(
                    entry,
                    entry.copy(id = "second", date = oldDay.plusDays(1).toString(), calories = 1500.0,
                        proteinG = 110.0, carbG = 150.0, fatG = 48.0),
                    entry.copy(id = "third", date = today.minusDays(1).toString(), calories = 2100.0,
                        proteinG = 150.0, carbG = 240.0, fatG = 60.0),
                    entry.copy(id = "today", date = today.toString(), calories = 1100.0,
                        proteinG = 90.0, carbG = 125.0, fatG = 26.0)
                ))
            }
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        viewModel<DashboardViewModel> {
                            DashboardViewModel(
                                GoalRepository(database.goalDao()), MealEntryRepository(database.mealEntryDao()),
                                WeightRepository(database.weightEntryDao())
                            )
                        }
                        MacTrackTheme { DashboardScreen() }
                    }
                }
                compose.onNodeWithText("7-day intake average").performScrollTo()
                compose.waitUntil(timeoutMillis = 10_000) {
                    compose.onAllNodesWithText("Week average · 4 of 7 days logged").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText("1700 kcal").performScrollTo().assertIsDisplayed()
                val dayColumn = compose.onNodeWithContentDescription(title)
                dayColumn.assert(SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription, "2100 kcal logged, target 2000 kcal, target reached"
                )).performClick().assertIsSelected()
                compose.onNodeWithText("2100 kcal").assertIsDisplayed()
                compose.onNodeWithText("Target 120").assertIsDisplayed()
                compose.onNodeWithText("Target 2000").assertIsDisplayed()
                dayColumn.performClick()
                compose.onNodeWithText("1700 kcal").assertIsDisplayed()
            }
        } finally {
            database.close()
        }
    }
}
