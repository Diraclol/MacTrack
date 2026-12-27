package com.dirac.mactrack.ui.feature.meals

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.builder.IngredientBuilderRepository
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.MealTemplate
import com.dirac.mactrack.data.entity.MealTemplateItem
import com.dirac.mactrack.data.entity.RecurringMeal
import com.dirac.mactrack.data.entity.weekdayBit
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.ui.theme.MacTrackTheme
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecurringSectionTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    private val foods = FoodRepository(database.foodItemDao())
    private val meals = MealTemplateRepository(database.mealTemplateDao())

    @Before
    fun seed() = runBlocking {
        foods.addFood(FoodItem(id = "oats", name = "Oats", calories = 150.0, proteinG = 5.0, carbG = 27.0, fatG = 3.0))
        database.mealTemplateDao().insertTemplate(MealTemplate(id = "meal", name = "Breakfast"))
        database.mealTemplateDao().insertItem(MealTemplateItem("item", "meal", "oats", 1.0))
    }

    @After
    fun close() = database.close()

    private fun show(mealId: String?, check: () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    viewModel { MealsViewModel(foods, meals, IngredientBuilderRepository(), mealId) }
                    MacTrackTheme { MealsScreen() }
                }
            }
            check()
        }
    }

    private fun inDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))
    private fun day(day: DayOfWeek) = inDialog(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
    private fun rules() = runBlocking { database.mealTemplateDao().getAllRecurringOnce() }
    private fun scrollTo(text: String) {
        compose.waitUntil(10_000) {
            runCatching { compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text)) }.isSuccess
        }
    }

    @Test
    fun aRepeatNeedsADayAndIsSavedWithoutSavingTheMeal() = show("meal") {
        scrollTo("Repeat")
        compose.onNodeWithContentDescription("Add repeat").performClick()
        inDialog("Save").assertIsNotEnabled()
        day(DayOfWeek.MONDAY).performClick()
        day(DayOfWeek.FRIDAY).performClick()
        inDialog("Save").assertIsEnabled().performClick()
        compose.waitUntil(10_000) { rules().isNotEmpty() }
        val saved = rules().single()
        assertEquals("meal" to 8, saved.templateId to saved.hour)
        assertEquals(weekdayBit(DayOfWeek.MONDAY) or weekdayBit(DayOfWeek.FRIDAY), saved.weekdays)
        scrollTo("8 AM")
    }

    @Test
    fun aRepeatCanBeChangedAndRemoved() {
        runBlocking { meals.saveRecurring(RecurringMeal("rule", "meal", 8, 127, handledDate = "2026-05-04")) }
        show("meal") {
            scrollTo("Every day")
            compose.onNodeWithText("Every day").performClick()
            inDialog("8 AM").performClick()
            compose.onNodeWithText("9 AM").performScrollTo().performClick()
            day(DayOfWeek.SUNDAY).performClick()
            inDialog("Save").performClick()
            compose.waitUntil(10_000) { rules().single().hour == 9 }
            assertEquals(RecurringMeal("rule", "meal", 9, 63, handledDate = "2026-05-04"), rules().single())

            scrollTo("9 AM")
            compose.onNodeWithText("9 AM").performClick()
            inDialog("Remove").performClick()
            compose.waitUntil(10_000) { rules().isEmpty() }
        }
    }

    @Test
    fun aNewMealHasNoRepeatSection() = show(null) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Create Meal").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(0, compose.onAllNodesWithText("Repeat").fetchSemanticsNodes().size)
    }
}
