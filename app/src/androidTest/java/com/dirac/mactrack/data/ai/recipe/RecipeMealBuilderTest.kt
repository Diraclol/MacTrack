package com.dirac.mactrack.data.ai.recipe

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.off.OpenFoodFactsRepository
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecipeMealBuilderTest {
    private lateinit var database: AppDatabase
    private lateinit var builder: RecipeMealBuilder

    @Before fun setup() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val foods = FoodRepository(database.foodItemDao())
        foods.addFood(FoodItem(id = "test-rice", name = "Test rice", calories = 130.0,
            proteinG = 3.0, carbG = 28.0, fatG = 1.0, servingSize = 100.0, servingUnit = "g"))
        foods.addFood(FoodItem(id = "test-chicken", name = "Test chicken", calories = 160.0,
            proteinG = 30.0, carbG = 0.0, fatG = 4.0, servingSize = 100.0, servingUnit = "g"))
        builder = RecipeMealBuilder(IngredientResolver(foods, CnfRepository(context), OpenFoodFactsRepository()),
            RecipeRepository(database.recipeDao()), MealTemplateRepository(database.mealTemplateDao()))
    }

    @After fun cleanup() { database.close() }

    private fun request(target: String) = RecipeRequestParser.parse("""
        {"target":"$target","name":"Rice bowl","ingredients":[
          {"name":"Test rice","quantity":"200","unit":"g"},
          {"name":"Test chicken","quantity":100,"unit":"g"}]}
    """)!!

    @Test fun recipePreviewDoesNotSaveUntilConfirmed() = runBlocking {
        val preview = builder.preview(request("recipe"))
        assertTrue(preview.canSave)
        assertEquals(420.0, preview.total.kcal, 0.001)
        assertEquals(36.0, preview.total.protein, 0.001)
        assertEquals(56.0, preview.total.carb, 0.001)
        assertEquals(6.0, preview.total.fat, 0.001)
        assertTrue(database.recipeDao().getAllRecipesOnce().isEmpty())
        assertTrue(database.mealTemplateDao().getAllTemplatesOnce().isEmpty())
        val id = builder.commit(preview)!!
        val recipe = database.recipeDao().getRecipe(id)!!
        assertEquals("Rice bowl", recipe.name)
        assertEquals(1.0, recipe.makesServings, 0.0)
        val amounts = database.recipeDao().getIngredients(id).associate { it.foodId to it.amount }
        assertEquals(mapOf("test-rice" to 2.0, "test-chicken" to 1.0), amounts)
        assertTrue(database.mealTemplateDao().getAllTemplatesOnce().isEmpty())
    }

    @Test fun mealSavesOnlyConvertibleIngredients() = runBlocking {
        val request = request("meal").let {
            it.copy(ingredients = it.ingredients + ParsedIngredient("Test rice", 2.0, "slice"))
        }
        val preview = builder.preview(request)
        assertEquals(1, preview.skipped.size)
        assertEquals("Test rice", preview.skipped.single().parsed.name)
        assertEquals(420.0, preview.total.kcal, 0.001)
        assertTrue(database.mealTemplateDao().getAllTemplatesOnce().isEmpty())
        builder.commit(preview)
        val meal = database.mealTemplateDao().getAllTemplatesOnce().single()
        assertEquals("Rice bowl", meal.name)
        assertEquals(mapOf("test-rice" to 2.0, "test-chicken" to 1.0),
            database.mealTemplateDao().getItems(meal.id).associate { it.foodId to it.amount })
        assertTrue(database.recipeDao().getAllRecipesOnce().isEmpty())
    }

    @Test fun noConvertibleIngredientsSavesNothing() = runBlocking {
        val preview = builder.preview(RecipeBuildRequest(BuildTarget.RECIPE, "Unusable",
            listOf(ParsedIngredient("Test rice", 1.0, "slice"))))
        assertFalse(preview.canSave)
        assertEquals(0.0, preview.total.kcal, 0.0)
        assertNull(builder.commit(preview))
        assertTrue(database.recipeDao().getAllRecipesOnce().isEmpty())
        assertTrue(database.mealTemplateDao().getAllTemplatesOnce().isEmpty())
    }

    @Test fun realModelReplyResolvesBundledFoodsAndSavesRecipe() = runBlocking {
        database.clearAllTables()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cnf = CnfRepository(context)
        // Check availability first: this case must never need an online fallback.
        for (name in listOf("egg", "chicken breast", "white rice")) {
            assertTrue("Missing CNF fixture: $name", cnf.search(name).isNotEmpty())
        }
        // Captured from the successful Gemini 3.5 Flash-Lite streaming trial, 2026-12-16.
        val request = RecipeRequestParser.parse("""
            {"target":"recipe","name":"Chicken and Egg Rice Bowl","ingredients":[
              {"name":"egg","quantity":100,"unit":"g"},
              {"name":"chicken breast","quantity":100,"unit":"g"},
              {"name":"white rice","quantity":200,"unit":"g"}]}
        """)!!
        val preview = builder.preview(request)
        assertEquals(3, preview.resolved.size)
        assertTrue(preview.skipped.isEmpty())
        assertTrue(preview.resolved.all { it.source == "cnf" && it.foodId!!.startsWith("cnf_") })
        assertTrue(preview.total.kcal.isFinite() && preview.total.kcal > 0.0)
        assertTrue(database.recipeDao().getAllRecipesOnce().isEmpty())
        val id = builder.commit(preview)!!
        assertEquals("Chicken and Egg Rice Bowl", database.recipeDao().getRecipe(id)!!.name)
        assertEquals(preview.resolved.associate { it.foodId!! to it.servings },
            database.recipeDao().getIngredients(id).associate { it.foodId to it.amount })
    }

    @Test fun parserAcceptsFencesAndRejectsInvalidReplies() {
        val json = """{"target":"recipe","name":"Rice","ingredients":[{"name":"Test rice","quantity":100,"unit":"g"}]}"""
        assertEquals("Rice", RecipeRequestParser.parse("```json\n$json\n```")!!.name)
        assertNull(RecipeRequestParser.parse("Here's an ordinary nutrition reply."))
        assertNull(RecipeRequestParser.parse("{broken}"))
        assertNull(RecipeRequestParser.parse(json.replace("recipe", "unknown")))
        assertNull(RecipeRequestParser.parse(json.replace("100", "0")))
    }

    @Test fun parserRejectsNonFiniteQuantities() {
        for (quantity in listOf("NaN", "Infinity", "-Infinity", "1e309")) {
            assertNull(quantity, RecipeRequestParser.parse("""
                {"target":"recipe","name":"Invalid","ingredients":[
                  {"name":"Test rice","quantity":"$quantity","unit":"g"}]}
            """))
        }
    }
}
