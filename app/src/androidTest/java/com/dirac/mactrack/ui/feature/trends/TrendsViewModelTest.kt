package com.dirac.mactrack.ui.feature.trends

import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class TrendsViewModelTest {
    @Test
    fun plannedMealsEnterTrendsOnlyWhenTheirDayArrives() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        val entries = MealEntryRepository(db.mealEntryDao())
        val day = LocalDate.of(2026, 12, 31)
        val today = MutableStateFlow(day)
        val vm = TrendsViewModel(entries, GoalRepository(db.goalDao()), today)
        try {
            for ((offset, calories) in listOf(-7L to 100.0, -6L to 200.0, 0L to 400.0, 1L to 900.0)) {
                entries.logEntry(
                    MealEntry(
                        id = offset.toString(), date = day.plusDays(offset).toString(), timeMinutes = 480,
                        foodName = "Breakfast", amount = 1.0, quantity = 1.0, calories = calories,
                        proteinG = 10.0, carbG = 20.0, fatG = 5.0, sourceType = "quick", unitLabel = "serving"
                    )
                )
            }
            withTimeout(10_000) {
                vm.setPeriod(TrendPeriod.W1)
                val week = vm.daily.first { it.isNotEmpty() }
                assertEquals(listOf(200.0, 400.0), week.map { it.calories })
                vm.setPeriod(TrendPeriod.ALL)
                val all = vm.daily.first { it != week }
                assertEquals(listOf(100.0, 200.0, 400.0), all.map { it.calories })
                today.value = day.plusDays(1)
                val nextDay = vm.daily.first { it != all }
                assertEquals(listOf(100.0, 200.0, 400.0, 900.0), nextDay.map { it.calories })
            }
        } finally {
            vm.viewModelScope.cancel()
            db.close()
        }
    }
}
