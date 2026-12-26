package com.dirac.mactrack.ui.feature.library

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.builder.IngredientBuilderRepository
import com.dirac.mactrack.data.entity.*
import com.dirac.mactrack.data.repository.*
import com.dirac.mactrack.ui.feature.food.CreateFoodScreen
import com.dirac.mactrack.ui.feature.food.FoodViewModel
import com.dirac.mactrack.ui.feature.meals.MealsScreen
import com.dirac.mactrack.ui.feature.meals.MealsViewModel
import com.dirac.mactrack.ui.feature.recipes.RecipesScreen
import com.dirac.mactrack.ui.feature.recipes.RecipesViewModel
import com.dirac.mactrack.ui.theme.MacTrackTheme
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.*

class DeleteFoodTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    private val foods = FoodRepository(db.foodItemDao())
    private val recipes = RecipeRepository(db.recipeDao())
    private val meals = MealTemplateRepository(db.mealTemplateDao())
    private val food = FoodItem(id = "cnf_1234", name = "Banana", calories = 720.0, proteinG = 1.0, carbG = 19.0, fatG = 0.0)
    private val recipe = Recipe(name = "Testrecipe")
    private val meal = MealTemplate(name = "Breakfast")

    @Before fun seed() = runBlocking {
        foods.addFood(food)
        db.recipeDao().insertRecipe(recipe)
        db.recipeDao().insertIngredient(RecipeIngredient(recipeId = recipe.id, foodId = food.id, amount = 1.0))
        db.mealTemplateDao().insertTemplate(meal)
        db.mealTemplateDao().insertItem(MealTemplateItem(templateId = meal.id, foodId = food.id, amount = 1.0))
    }

    @After fun close() = db.close()

    private fun show(content: @Composable () -> Unit, check: () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { MacTrackTheme { content() } } }
            check()
        }
    }

    private fun waitFor(text: String) {
        compose.waitUntil(5000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForConfirmation(name: String) {
        waitFor("Delete \"$name\"?")
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Past Food Log entries", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Delete").assertIsEnabled()
    }

    private fun requestDelete(kind: String, name: String) {
        waitFor(name)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Delete $kind"))
        compose.onNodeWithText("Delete $kind").performClick()
        waitForConfirmation(name)
    }

    @Test fun foodEditorWarnsAndProtectsHistory() {
        val entry = MealEntry(date = "2026-12-24", timeMinutes = 480, foodName = food.name, amount = 1.0,
            calories = 720.0, proteinG = 1.0, carbG = 19.0, fatG = 0.0,
            sourceType = "custom", sourceId = food.id, unitLabel = "serving")
        runBlocking { db.mealEntryDao().insert(entry) }
        show({
            viewModel { FoodViewModel(foods, food.id) }
            CreateFoodScreen({}, {})
        }) {
            requestDelete("Food", food.name)
            compose.onNodeWithText("Testrecipe", substring = true).assertIsDisplayed()
            compose.onNodeWithText("Breakfast", substring = true).assertIsDisplayed()
            compose.onNodeWithText("Cancel").performClick()
            runBlocking { Assert.assertEquals(food, foods.getFood(food.id)) }
            compose.onNodeWithText("Delete Food").performClick()
            waitForConfirmation(food.name)
            compose.onNodeWithText("Delete").performClick()
            compose.waitUntil(5000) { runBlocking { foods.getFood(food.id) == null } }
            runBlocking {
                Assert.assertEquals(entry, db.mealEntryDao().getById(entry.id))
                Assert.assertTrue(db.recipeDao().getIngredients(recipe.id).isEmpty())
                Assert.assertTrue(db.mealTemplateDao().getItems(meal.id).isEmpty())
            }
        }
    }

    @Test fun countsParentsEvenWithDuplicateNamesAndRepeatedIngredients() {
        runBlocking {
            repeat(2) {
                val copy = Recipe(name = recipe.name)
                db.recipeDao().insertRecipe(copy)
                repeat(2) {
                    db.recipeDao().insertIngredient(
                        RecipeIngredient(recipeId = copy.id, foodId = food.id, amount = 1.0)
                    )
                }
            }
        }
        show({
            viewModel { FoodViewModel(foods, food.id) }
            CreateFoodScreen({}, {})
        }) {
            requestDelete("Food", food.name)
            compose.onNodeWithText("and 1 more", substring = true).assertIsDisplayed()
        }
    }

    @Test fun replaceMissingRecipeFoodPreservesServingsAndHistory() {
        val entry = MealEntry(date = "2026-12-24", timeMinutes = 480, foodName = recipe.name, amount = 1.0,
            calories = 720.0, proteinG = 1.0, carbG = 19.0, fatG = 0.0,
            sourceType = "recipe", sourceId = recipe.id, unitLabel = "serving")
        runBlocking {
            db.mealEntryDao().insert(entry)
            db.foodItemDao().delete(food)
            foods.addFood(food.copy(id = "new", name = "Apple", calories = 80.0))
            Assert.assertEquals(listOf(recipe.id), recipes.repairIds().first())
            Assert.assertEquals(listOf(meal.id), meals.repairIds().first())
        }
        show({
            viewModel { RecipesViewModel(foods, recipes, IngredientBuilderRepository(), recipe.id) }
            RecipesScreen()
        }) {
            waitFor("Replace")
            compose.onNodeWithText("Save").assertIsNotEnabled()
            compose.onNodeWithText("Replace").performScrollTo().performClick()
            compose.onNodeWithText("Apple").performClick()
            compose.onNodeWithText("Save").assertIsEnabled()
            runBlocking { Assert.assertEquals(food.id, recipes.getIngredients(recipe.id).single().foodId) }
            compose.onNodeWithText("Save").performClick()
            compose.waitUntil(10_000) { runBlocking { recipes.repairIds().first().isEmpty() } }
            runBlocking {
                val row = recipes.getIngredients(recipe.id).single()
                Assert.assertEquals("new", row.foodId)
                Assert.assertEquals(1.0, row.amount, 0.0)
                Assert.assertEquals(entry, db.mealEntryDao().getById(entry.id))
            }
        }
    }

    @Test fun removeMissingMealFoodKeepsValidRows() {
        runBlocking {
            db.mealTemplateDao().insertItem(MealTemplateItem(templateId = meal.id, foodId = "gone", amount = 1.25))
            Assert.assertEquals(listOf(meal.id), meals.repairIds().first())
        }
        show({
            viewModel { MealsViewModel(foods, meals, IngredientBuilderRepository(), meal.id) }
            MealsScreen()
        }) {
            waitFor("Remove")
            compose.onNodeWithText("Save").assertIsNotEnabled()
            compose.onNodeWithText("Missing ingredient · 1.25 servings").assertExists()
            compose.onNodeWithText("Remove").performScrollTo().performClick()
            compose.onNodeWithText("Save").performClick()
            compose.waitUntil(10_000) { runBlocking { meals.repairIds().first().isEmpty() } }
            runBlocking { Assert.assertEquals(food.id, meals.getItems(meal.id).single().foodId) }
        }
    }

    @Test fun emptyParentsNeedRepair() = runBlocking {
        foods.deleteFood(food)
        Assert.assertEquals(listOf(recipe.id), recipes.repairIds().first())
        Assert.assertEquals(listOf(meal.id), meals.repairIds().first())
    }

    @Test fun recipeEditorAsksFirst() = show({
        viewModel { RecipesViewModel(foods, recipes, IngredientBuilderRepository(), recipe.id) }
        RecipesScreen()
    }) {
        requestDelete("Recipe", recipe.name)
        compose.onNodeWithText("Cancel").performClick()
        runBlocking { Assert.assertEquals(recipe, db.recipeDao().getRecipe(recipe.id)) }
    }

    @Test fun mealEditorAsksFirst() = show({
        viewModel { MealsViewModel(foods, meals, IngredientBuilderRepository(), meal.id) }
        MealsScreen()
    }) {
        requestDelete("Meal", meal.name)
        compose.onNodeWithText("Cancel").performClick()
        runBlocking { Assert.assertEquals(meal, db.mealTemplateDao().getTemplate(meal.id)) }
    }

    @Test fun kitchenTrashAsksForEveryType() {
        runBlocking { foods.addFood(food.copy(id = "unused", name = "Apple")) }
        show({
            viewModel { KitchenViewModel(foods, meals, recipes) }
            LibraryScreen()
        }) {
            for (name in listOf(recipe.name, meal.name, food.name, "Apple")) {
                waitFor(name)
                compose.onNodeWithText(name).performTouchInput { swipeLeft() }
                compose.onNodeWithContentDescription("Delete $name").performClick()
                waitForConfirmation(name)
                if (name == food.name) {
                    compose.onNodeWithText("ingredient", substring = true).assertIsDisplayed()
                } else {
                    compose.onNodeWithText("Past Food Log entries will stay the same.").assertIsDisplayed()
                }
                compose.onNodeWithText("Cancel").performClick()
            }
        }
    }
}
