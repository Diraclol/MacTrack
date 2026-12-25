package com.dirac.mactrack.ui.feature.dashboard

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsOn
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
import com.dirac.mactrack.data.repository.ThemeRepository
import com.dirac.mactrack.data.repository.WeightRepository
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.data.session.SelectedDayPolicy
import com.dirac.mactrack.ui.theme.MacTrackTheme
import com.dirac.mactrack.ui.theme.DashboardSection
import com.dirac.mactrack.ui.theme.ThemeViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class DashboardScreenTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settingsContext = object : ContextWrapper(context) {
        override fun getSharedPreferences(name: String, mode: Int) =
            super.getSharedPreferences("dashboard_screen_test_$name", mode)
    }

    private fun resetSettings(): ThemeRepository {
        settingsContext.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().apply()
        return ThemeRepository(settingsContext)
    }

    @Test
    fun tapShowsTheDaysHistoricalTargetAndSecondTapRestoresTheLoggedDayAverage() {
        val today = LocalDate.now()
        val oldDay = today.minusDays(4)
        val title = oldDay.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
        val settings = resetSettings()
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
                launchDashboard(scenario, database, settings)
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

    @Test
    fun customizingKeepsTodayPinnedAndPersistsOrderAndVisibility() {
        val settings = resetSettings()
        settings.setDashboardWeightGraph(true)
        val openedFoodHistory = AtomicBoolean(false)
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchDashboard(scenario, database, settings, onOpenStreak = { openedFoodHistory.set(true) })
                compose.onNodeWithContentDescription("Customize Dashboard").performClick()
                compose.onNodeWithText("Today stays at the top.").assertIsDisplayed()
                compose.onNodeWithContentDescription("Show Weight").assertIsOn().performClick()
                compose.onNodeWithContentDescription("Show Nutrients").performClick()
                repeat(2) { compose.onNodeWithContentDescription("Move Food Logging up").performClick() }
                compose.onNodeWithText("Save").performClick()

                val layout = ThemeRepository(settingsContext).dashboardLayout.value
                assertEquals(DashboardSection.FoodLogging, layout.order.first())
                assertEquals(setOf(DashboardSection.Nutrients, DashboardSection.Weight), layout.hidden)
                compose.onNodeWithText("Today").assertIsDisplayed()
                compose.onNodeWithContentDescription("See all food logging days").performScrollTo().performClick()
                assertTrue(openedFoodHistory.get())
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun todayCardMovesOnWhenANewDayStarts() {
        val firstDay = LocalDate.now().minusDays(1)
        var clock = firstDay
        val dates = LogDateStore { clock }
        val settings = resetSettings()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            runBlocking {
                val entry = MealEntry(date = firstDay.toString(), timeMinutes = 12 * 60, foodName = "Dinner",
                    amount = 1.0, calories = 1900.0, proteinG = 0.0, carbG = 0.0, fatG = 0.0)
                database.mealEntryDao().insertAll(listOf(
                    entry, entry.copy(id = "breakfast", date = firstDay.plusDays(1).toString(), calories = 310.0)
                ))
            }
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                launchDashboard(scenario, database, settings, dates = dates)
                compose.waitUntil(timeoutMillis = 10_000) {
                    compose.onAllNodesWithText("1900 cal").fetchSemanticsNodes().isNotEmpty()
                }
                clock = firstDay.plusDays(1)
                compose.runOnIdle { dates.refreshToday(SelectedDayPolicy.FOLLOW) }
                compose.waitUntil(timeoutMillis = 10_000) {
                    compose.onAllNodesWithText("310 cal").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText("1900 cal").assertDoesNotExist()
            }
        } finally {
            database.close()
        }
    }

    private fun launchDashboard(
        scenario: ActivityScenario<ComponentActivity>,
        database: AppDatabase,
        settings: ThemeRepository,
        onOpenStreak: () -> Unit = {},
        dates: LogDateStore = LogDateStore()
    ) {
        scenario.onActivity { activity ->
            activity.setContent {
                viewModel<ThemeViewModel> { ThemeViewModel(settings) }
                viewModel<DashboardViewModel> {
                    DashboardViewModel(
                        GoalRepository(database.goalDao()), MealEntryRepository(database.mealEntryDao()),
                        WeightRepository(database.weightEntryDao()), dates.today
                    )
                }
                MacTrackTheme { DashboardScreen(onOpenStreak = onOpenStreak) }
            }
        }
    }
}
