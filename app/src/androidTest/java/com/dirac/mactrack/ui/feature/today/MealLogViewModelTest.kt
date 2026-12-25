package com.dirac.mactrack.ui.feature.today

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.food.mealEntryDetail
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.session.LogDateStore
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

    private fun editCoffee(edit: (MealLogViewModel) -> Unit) = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            val entries = MealEntryRepository(database.mealEntryDao())
            entries.logEntry(coffee)
            edit(
                MealLogViewModel(
                    entries, GoalRepository(database.goalDao()),
                    CnfRepository(ApplicationProvider.getApplicationContext()),
                    FoodRepository(database.foodItemDao()), LogDateStore()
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
