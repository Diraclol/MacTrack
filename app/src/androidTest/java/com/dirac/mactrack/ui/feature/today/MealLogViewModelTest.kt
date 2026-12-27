package com.dirac.mactrack.ui.feature.today

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.food.entryFoodDetail
import com.dirac.mactrack.data.food.mealEntryDetail
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.repository.MealTemplateRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import com.dirac.mactrack.data.session.LogDateStore
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MealLogViewModelTest {
    private val coffee = MealEntry(
        id = "coffee", date = "2026-05-01", timeMinutes = 8 * 60, foodName = "Coffee", amount = 2.0,
        quantity = 2.0, calories = 10.0, proteinG = 1.0, carbG = 0.0, fatG = 0.0, caffeineMg = 180.0,
        sourceType = "quick", unitLabel = "cup"
    )

    @Test
    fun changingThePortionRescalesCaffeine() = editCoffee { viewModel ->
        viewModel.updateEntry(coffee, 1.0, mealEntryDetail(coffee).units.first())
    }

    @Test
    fun changingTheQuantityRescalesCaffeine() = editCoffee { viewModel ->
        viewModel.updateEntryQuantity(coffee, 1.0)
    }

    // Logged as 2 x 30 g servings at 100 cal each. The food is later corrected to 500 cal per 50 g.
    @Test
    fun editingAnOldEntryKeepsTheNutritionSavedWhenItWasLogged() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            val foods = FoodRepository(database.foodItemDao())
            val food = FoodItem(id = "bar", name = "Bar", calories = 100.0, proteinG = 10.0, carbG = 10.0, fatG = 2.0,
                servingSize = 30.0, servingUnit = "g")
            val entry = MealEntry(id = "bar-entry", date = "2026-05-01", timeMinutes = 8 * 60, foodName = "Bar",
                amount = 2.0, quantity = 60.0, unit = "g", calories = 200.0, proteinG = 20.0, carbG = 20.0, fatG = 4.0,
                sourceType = "custom", sourceId = "bar", unitLabel = "serving")
            foods.addFood(food.copy(calories = 500.0, servingSize = 50.0))

            val detail = entryFoodDetail(entry, CnfRepository(ApplicationProvider.getApplicationContext()), foods)
            fun calories(label: String, amount: Double) =
                detail.units.single { it.label == label }.per.kcal * amount
            assertEquals(listOf("serving", "g"), detail.units.map { it.label })
            assertEquals(200.0, calories("serving", 2.0), 1e-9)
            assertEquals(300.0, calories("serving", 3.0), 1e-9)
            assertEquals(200.0, calories("g", 60.0), 1e-9)
        } finally {
            database.close()
        }
    }

    // The date picker already rules this out; the view model must refuse it too.
    @Test
    fun copyingToTheSameDateAddsNothing() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            val entries = MealEntryRepository(database.mealEntryDao())
            entries.logEntry(coffee)
            val viewModel = MealLogViewModel(
                entries, GoalRepository(database.goalDao()),
                CnfRepository(ApplicationProvider.getApplicationContext()),
                FoodRepository(database.foodItemDao()), MealTemplateRepository(database.mealTemplateDao()),
                RecipeRepository(database.recipeDao()), LogDateStore()
            )
            val day = LocalDate.parse(coffee.date)
            val source = FoodLogCopySource(day, listOf(coffee))
            // A refused copy never starts, so the real one after it is the only one that lands.
            viewModel.copyToDate(source, day) { error("A same-date copy ran") }
            val done = CompletableDeferred<Boolean>()
            viewModel.copyToDate(source, day.plusDays(1)) { done.complete(it) }
            assertEquals(true, withTimeout(10_000) { done.await() })
            assertEquals(
                listOf("2026-05-01", "2026-05-02"),
                database.mealEntryDao().getAllOnce().map { it.date }.sorted()
            )
            assertEquals("1 entry copied", viewModel.notice.value?.message)
        } finally {
            database.close()
        }
    }

    private fun editCoffee(edit: (MealLogViewModel) -> Unit) = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            val entries = MealEntryRepository(database.mealEntryDao())
            entries.logEntry(coffee)
            edit(
                MealLogViewModel(
                    entries, GoalRepository(database.goalDao()),
                    CnfRepository(ApplicationProvider.getApplicationContext()),
                    FoodRepository(database.foodItemDao()), MealTemplateRepository(database.mealTemplateDao()),
                RecipeRepository(database.recipeDao()), LogDateStore()
                )
            )
            val saved = withTimeout(10_000) {
                entries.getEntriesForDate(coffee.date).map { it.single() }.first { it.amount == 1.0 }
            }
            assertEquals(5.0, saved.calories, 1e-9)
            assertEquals(90.0, saved.caffeineMg, 1e-9)
        } finally {
            database.close()
        }
    }
}
