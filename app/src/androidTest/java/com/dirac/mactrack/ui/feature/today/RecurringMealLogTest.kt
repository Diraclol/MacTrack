package com.dirac.mactrack.ui.feature.today

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.MealTemplate
import com.dirac.mactrack.data.entity.MealTemplateItem
import com.dirac.mactrack.data.entity.RecurringMeal
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import com.dirac.mactrack.data.repository.ThemeRepository
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.ui.theme.FoodLogTotalsMode
import com.dirac.mactrack.ui.theme.MacTrackTheme
import com.dirac.mactrack.ui.theme.ThemeViewModel
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecurringMealLogTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val monday = LocalDate.of(2026, 5, 4)
    private var clock = monday
    private val dates = LogDateStore { clock }
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    private var repaired: String? = null
    private val settingsContext = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
        override fun getSharedPreferences(name: String, mode: Int) =
            super.getSharedPreferences("recurring_meal_test_$name", mode)
    }

    @Before
    fun seed() = runBlocking {
        for (id in listOf("oats", "milk")) database.foodItemDao().upsert(
            FoodItem(id = id, name = id, calories = 100.0, proteinG = 10.0, carbG = 5.0, fatG = 2.0)
        )
        with(database.mealTemplateDao()) {
            insertTemplate(MealTemplate(id = "meal", name = "Breakfast"))
            insertItem(MealTemplateItem("i1", "meal", "oats", 2.0))
            insertItem(MealTemplateItem("i2", "meal", "milk", 1.0))
            upsertRecurring(RecurringMeal("rule", "meal", hour = 8, weekdays = 1))
        }
    }

    @After
    fun close() = database.close()

    private fun newViewModel() = MealLogViewModel(
        MealEntryRepository(database.mealEntryDao()), GoalRepository(database.goalDao()),
        CnfRepository(ApplicationProvider.getApplicationContext()), FoodRepository(database.foodItemDao()),
        MealTemplateRepository(database.mealTemplateDao()), RecipeRepository(database.recipeDao()), dates
    )

    private fun showLog(check: () -> Unit) {
        val theme = ThemeRepository(settingsContext).apply {
            setFoodLogTotalsMode(FoodLogTotalsMode.Remaining)
            setShowEmptyLogHours(false)
            setShowLogNutrients(false)
        }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    viewModel<ThemeViewModel> { ThemeViewModel(theme) }
                    viewModel<MealLogViewModel> { newViewModel() }
                    MacTrackTheme {
                        TodayScreen(
                            onOpenSearch = {}, onOpenSearchAtHour = {}, onOpenEntry = {},
                            onRepairMeal = { repaired = it }
                        )
                    }
                }
            }
            check()
        }
    }

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size
    private fun waitFor(text: String) = compose.waitUntil(10_000) { count(text) > 0 }
    private fun waitGone(text: String) = compose.waitUntil(10_000) { count(text) == 0 }
    private fun entries() = runBlocking { database.mealEntryDao().getForDate(monday.toString()).first() }
    private fun handledDate() = runBlocking { database.mealTemplateDao().getAllRecurringOnce().single().handledDate }

    @Test
    fun aSuggestionCountsOnlyOnceTappedAndUndoBringsItBack() = showLog {
        waitFor("Tap to log")
        compose.onNodeWithText("8 AM").assertIsDisplayed()
        assertEquals(4, count("0 eaten"))
        assertEquals(0, entries().size)

        compose.onNodeWithText("Breakfast").performClick()
        waitFor("2 entries logged")
        waitGone("Tap to log")
        waitFor("300 eaten")
        assertEquals(
            setOf(listOf("oats", 480, 200.0, "custom", "oats"), listOf("milk", 480, 100.0, "custom", "milk")),
            entries().map { listOf(it.foodName, it.timeMinutes, it.calories, it.sourceType, it.sourceId) }.toSet()
        )

        compose.onNodeWithText("Undo").performClick()
        waitFor("Tap to log")
        assertEquals(0, entries().size)
        assertNull(handledDate())
    }

    @Test
    fun skipTodayHidesItWithoutLoggingAndCanBeUndone() = showLog {
        waitFor("Skip today")
        compose.onNodeWithText("Skip today").performClick()
        waitGone("Tap to log")
        assertEquals("2026-05-04", handledDate())
        assertEquals(0, entries().size)
        waitFor("Breakfast skipped today")
        compose.onNodeWithText("Undo").performClick()
        waitFor("Tap to log")
    }

    @Test
    fun aMissingIngredientOffersRepairInsteadOfLogging() {
        runBlocking { database.mealTemplateDao().insertItem(MealTemplateItem("i3", "meal", "gone", 1.0)) }
        showLog {
            waitFor("Missing ingredient")
            assertEquals(0, count("Tap to log"))
            compose.onNodeWithText("Repair").performClick()
            compose.runOnIdle { assertEquals("meal", repaired) }
            repaired = null
            compose.onNodeWithText("Breakfast").performClick()
            compose.runOnIdle { assertEquals("meal", repaired) }
            assertEquals(0, entries().size)
        }
    }

    @Test
    fun otherDaysShowNoSuggestion() = showLog {
        waitFor("Tap to log")
        for (day in listOf(monday.minusDays(7), monday.plusDays(7))) {
            compose.runOnIdle { dates.set(day) }
            waitGone("Tap to log")
            compose.runOnIdle { dates.set(monday) }
            waitFor("Tap to log")
        }
    }

    // Two view models, so the second tap is not stopped by the first one's busy flag.
    @Test
    fun aSecondTapLogsNothingMore() = runBlocking {
        val models = List(2) { newViewModel() }
        val suggestion = withTimeout(10_000) { models.first().recurring.first { it.isNotEmpty() } }.single()
        val done = models.map { CompletableDeferred<Boolean>() }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            models.forEachIndexed { i, model ->
                model.logRecurring(suggestion) { done[i].complete(it) }
                model.logRecurring(suggestion) { error("A second tap ran") }
            }
        }
        withTimeout(10_000) { done.forEach { assertEquals(true, it.await()) } }
        assertEquals(2, entries().size)
    }

    @Test
    fun aTapJustAfterMidnightLogsNothing() = runBlocking {
        val model = newViewModel()
        val suggestion = withTimeout(10_000) { model.recurring.first { it.isNotEmpty() } }.single()
        clock = monday.plusDays(1)
        val done = CompletableDeferred<Boolean>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model.logRecurring(suggestion) { done.complete(it) }
        }
        withTimeout(10_000) { done.await() }
        assertEquals(0, database.mealEntryDao().getAllOnce().size)
        assertNull(handledDate())
    }
}
