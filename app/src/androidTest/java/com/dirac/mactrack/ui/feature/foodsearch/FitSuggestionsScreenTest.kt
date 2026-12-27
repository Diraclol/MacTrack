package com.dirac.mactrack.ui.feature.foodsearch

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.builder.IngredientBuilderRepository
import com.dirac.mactrack.data.cart.CartRepository
import com.dirac.mactrack.data.cart.toCartItem
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.off.OpenFoodFactsRepository
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.ui.theme.MacTrackTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class FitSuggestionsScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val heading = "Fits what's left"
    private val day = LocalDate.of(2026, 5, 1)
    private val dates = LogDateStore().apply { set(day) }
    private val cart = CartRepository()
    private val opened = CopyOnWriteArrayList<Pair<String, String>>()
    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(), AppDatabase::class.java
    ).build()

    // 1600 of 2000 kcal eaten on the selected day; nothing logged on any other day.
    private val eaten = MealEntry(
        date = day.toString(), timeMinutes = 480, foodName = "Earlier", amount = 1.0, calories = 1600.0,
        proteinG = 90.0, carbG = 180.0, fatG = 60.0, sourceType = "quick"
    )

    @After
    fun closeDatabase() = database.close()

    @Test
    fun savedItemsFitTheSelectedDayAndActLikeTheirOwnTabs() {
        seed()
        launch { scenario ->
            show(scenario)
            waitForText(heading)
            compose.onNodeWithText("330 cal · 62P 0C 7F · per 150 g").assertExists()
            compose.onNodeWithText("330 cal · 62P 0C 7F · whole meal").assertExists()
            compose.onNodeWithText("165 cal · 31P 0C 4F · per serving").assertExists()
            compose.onNodeWithText("Pizza").assertDoesNotExist()
            compose.onNodeWithText("Broken meal").assertDoesNotExist()
            assertEquals(0, cart.forDay(day).items.value.size)

            compose.onNodeWithText("Chicken").assertHasClickAction().performClick()
            compose.onNodeWithContentDescription("Log Soup").performClick()
            compose.onNodeWithText("Chicken plate").performClick()
            assertEquals(listOf("custom" to "chicken", "recipe"), opened.map { if (it.first == "recipe") it.first else it })

            compose.onNodeWithContentDescription("Add Chicken plate to cart").performClick()
            compose.waitUntil(10_000) { cart.forDay(day).items.value.size == 1 }
            assertEquals("chicken", cart.forDay(day).items.value.single().sourceId)
        }
    }

    @Test
    fun queuedFoodsUseUpWhatIsLeft() {
        seed()
        launch { scenario ->
            show(scenario)
            waitForText(heading)
            val queued = eaten.copy(calories = 380.0, proteinG = 60.0, carbG = 20.0, fatG = 8.0).toCartItem()
            compose.runOnIdle { cart.forDay(day).add(queued) }
            waitForNoText(heading)
            compose.runOnIdle { cart.forDay(day).remove(queued.id) }
            waitForText(heading)
        }
    }

    @Test
    fun typingAndIngredientPickingHideSuggestions() {
        seed()
        launch { scenario ->
            show(scenario)
            waitForText(heading)
            compose.onNode(hasSetTextAction()).performTextInput("zz")
            compose.onAllNodesWithText(heading).assertCountEquals(0)
        }
        launch { scenario ->
            show(scenario, picker = "recipe")
            // The hearted food is on screen, so the saved foods have loaded.
            waitForText("Favorites")
            compose.waitForIdle()
            compose.onAllNodesWithText(heading).assertCountEquals(0)
        }
    }

    @Test
    fun noGoalMeansNoSuggestions() {
        seed(withGoal = false)
        launch { scenario ->
            show(scenario)
            waitForText("Favorites")
            waitForText("1600 kcal logged")
            compose.onAllNodesWithText(heading).assertCountEquals(0)
        }
    }

    private fun seed(withGoal: Boolean = true) = runBlocking {
        if (withGoal) database.goalDao().upsert(
            Goal(calorieGoal = 2000.0, proteinGoalG = 150.0, carbGoalG = 200.0, fatGoalG = 70.0,
                createdAt = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
        )
        database.mealEntryDao().insert(eaten)
        val foods = FoodRepository(database.foodItemDao())
        foods.addFood(FoodItem(id = "chicken", name = "Chicken", calories = 330.0, proteinG = 62.0, carbG = 0.0,
            fatG = 7.0, servingSize = 150.0, servingUnit = "g"))
        foods.addFood(FoodItem(id = "pizza", name = "Pizza", calories = 900.0, proteinG = 35.0, carbG = 100.0,
            fatG = 38.0, favorite = !withGoal))
        // Hearted, but with no calories it can never be a suggestion itself.
        foods.addFood(FoodItem(id = "water", name = "Water", calories = 0.0, proteinG = 0.0, carbG = 0.0,
            fatG = 0.0, favorite = true))
        val meals = MealTemplateRepository(database.mealTemplateDao())
        meals.saveTemplate("Chicken plate", listOf("chicken" to 1.0))
        meals.saveTemplate("Broken meal", listOf("chicken" to 1.0, "missing" to 1.0))
        RecipeRepository(database.recipeDao()).saveRecipe("Soup", 2.0, null, null, listOf("chicken" to 1.0))
        Unit
    }

    private fun launch(block: (ActivityScenario<ComponentActivity>) -> Unit) =
        ActivityScenario.launch(ComponentActivity::class.java).use(block)

    private fun waitForText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForNoText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
    }

    private fun show(scenario: ActivityScenario<ComponentActivity>, picker: String = "") {
        scenario.onActivity { activity ->
            activity.setContent {
                viewModel<UnifiedSearchViewModel> {
                    UnifiedSearchViewModel(
                        FoodRepository(database.foodItemDao()), CnfRepository(activity.applicationContext),
                        cart, MealEntryRepository(database.mealEntryDao()),
                        MealTemplateRepository(database.mealTemplateDao()), RecipeRepository(database.recipeDao()),
                        IngredientBuilderRepository(), dates, OpenFoodFactsRepository(),
                        GoalRepository(database.goalDao())
                    )
                }
                MacTrackTheme {
                    UnifiedSearchScreen(
                        onOpenFood = { source, id -> opened.add(source to id) },
                        onLoggedCart = {}, onBack = {}, targetHour = 12, picker = picker
                    )
                }
            }
        }
    }
}
