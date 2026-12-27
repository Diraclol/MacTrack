package com.dirac.mactrack.data.builder

import android.os.Bundle
import android.os.Parcel
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import com.dirac.mactrack.ui.feature.meals.MealsViewModel
import com.dirac.mactrack.ui.feature.recipes.RecipesViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IngredientDraftTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    private val foods = FoodRepository(db.foodItemDao())
    private val recipes = RecipeRepository(db.recipeDao())
    private val meals = MealTemplateRepository(db.mealTemplateDao())
    private val builder = IngredientBuilderRepository()
    private val state = SavedStateHandle()

    @After fun close() = db.close()

    // Round-trip the activity bundle and recreate the editor's navigation state separately.
    private fun restore(): Pair<IngredientBuilderRepository, SavedStateHandle> {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(requireNotNull(builder.saveTask()))
            parcel.setDataPosition(0)
            val restored = IngredientBuilderRepository()
            restored.startTask(parcel.readBundle(Bundle::class.java.classLoader))
            return restored to SavedStateHandle(state.keys().associateWith { state.get<Any>(it) })
        } finally {
            parcel.recycle()
        }
    }

    // finishLoading publishes the items just before it marks the draft loaded, both in one main-thread
    // step. The app also saves on the main thread, but this test does not, so let that step finish first.
    private suspend fun awaitLoaded() {
        withTimeout(10_000) { builder.items.first { it.isNotEmpty() } }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {}
    }

    @Test fun restoredPickerCanAddBeforeReturningToNewMeal() {
        MealsViewModel(foods, meals, builder, null, state)
        builder.add("a", "Apple")
        builder.setServings("a", 1.25)
        val (draft, handle) = restore()
        draft.add("b", "Banana")
        MealsViewModel(foods, meals, draft, null, handle)
        assertEquals(listOf(DraftIngredient("a", "Apple", 1.25), DraftIngredient("b", "Banana")), draft.items.value)
        RecipesViewModel(foods, recipes, draft, null)
        assertTrue(draft.items.value.isEmpty())
    }

    @Test fun mealEditKeepsChangedServingsUntilSaved() = runBlocking {
        foods.addFood(FoodItem(id = "a", name = "Apple", calories = 80.0, proteinG = 0.0, carbG = 20.0, fatG = 0.0))
        meals.saveTemplate("Lunch", listOf("a" to 1.0))
        val id = meals.getTemplates().first().single().id
        val editor = MealsViewModel(foods, meals, builder, id, state)
        awaitLoaded()
        editor.setServings("a", 0.5)
        val (draft, handle) = restore()
        val restored = MealsViewModel(foods, meals, draft, id, handle)
        withTimeout(10_000) { restored.initialName.first { it == "Lunch" } }
        assertEquals(1.0, meals.getItems(id).single().amount, 0.0)
        assertEquals(0.5, draft.items.value.single().servings, 0.0)
    }

    @Test fun recipeEditKeepsEmptyListAndStillLoadsMetadata() = runBlocking {
        foods.addFood(FoodItem(id = "a", name = "Apple", calories = 80.0, proteinG = 0.0, carbG = 20.0, fatG = 0.0))
        val id = recipes.saveRecipe("Pie", 2.0, null, "P", listOf("a" to 2.0))
        val editor = RecipesViewModel(foods, recipes, builder, id, state)
        awaitLoaded()
        editor.removeIngredient("a")
        val (draft, handle) = restore()
        val restored = RecipesViewModel(foods, recipes, draft, id, handle)
        val recipe = withTimeout(10_000) { restored.initial.first { it != null } }
        assertEquals("P", recipe?.emoji)
        assertFalse(draft.open(handle, editing = true))
        assertTrue(draft.items.value.isEmpty())
        assertEquals(2.0, recipes.getIngredients(id).single().amount, 0.0)
    }

    @Test fun interruptedLoadCanFinishWithoutDroppingPickerChanges() {
        assertTrue(builder.open(state, editing = true))
        builder.add("a", "Apple")
        val (draft, handle) = restore()
        assertTrue(draft.open(handle, editing = true))
        draft.finishLoading(listOf(DraftIngredient("a", "Apple", 1.5)))
        assertEquals(2.5, draft.items.value.single().servings, 0.0)
        draft.startTask(null)
        assertTrue(draft.items.value.isEmpty())
    }
}
