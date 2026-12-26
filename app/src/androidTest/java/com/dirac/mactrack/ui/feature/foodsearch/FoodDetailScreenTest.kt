package com.dirac.mactrack.ui.feature.foodsearch

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirac.mactrack.data.AppDatabase
import com.dirac.mactrack.data.cart.CartRepository
import com.dirac.mactrack.data.cnf.CnfRepository
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.Goal
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.off.OpenFoodFactsRepository
import com.dirac.mactrack.data.repository.FoodRepository
import com.dirac.mactrack.data.repository.GoalRepository
import com.dirac.mactrack.data.repository.MealEntryRepository
import com.dirac.mactrack.data.repository.RecipeRepository
import com.dirac.mactrack.data.session.LogDateStore
import com.dirac.mactrack.ui.theme.MacTrackTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class FoodDetailScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val day = LocalDate.now().minusDays(3)

    // 2100 kcal goal and 250 kcal eaten on `day`; today has a newer 2500 kcal goal and 900 kcal eaten.
    @Test
    fun newFoodIsComparedWithTheSelectedDaysRemainingMacros() =
        checkCalories("custom", "oats", "5% › 1850")

    @Test
    fun loggedEntryIsComparedWithItsOwnDaysGoal() =
        checkCalories("entry", "breakfast", "12% › 2100")

    // Oats weigh 50 g a serving here, so 100 g is two servings: 185 of the 1850 kcal left.
    @Test
    fun gramsFirstOpensAnUnloggedFoodAtOneHundredGrams() =
        checkCalories("custom", "oats", "10% › 1850", servingGrams = 50.0, gramsFirst = true)

    private fun checkCalories(
        source: String, id: String, expected: String, servingGrams: Double? = null, gramsFirst: Boolean = false
    ) {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        try {
            runBlocking {
                fun startOf(date: LocalDate) = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val goal = Goal(calorieGoal = 2100.0, proteinGoalG = 140.0, carbGoalG = 220.0, fatGoalG = 70.0,
                    createdAt = startOf(day))
                database.goalDao().upsert(goal)
                database.goalDao().upsert(Goal(calorieGoal = 2500.0, proteinGoalG = 140.0, carbGoalG = 220.0,
                    fatGoalG = 70.0, createdAt = startOf(LocalDate.now())))
                val breakfast = MealEntry(id = "breakfast", date = day.toString(), timeMinutes = 8 * 60,
                    foodName = "Breakfast", amount = 1.0, calories = 250.0, proteinG = 25.0, carbG = 20.0,
                    fatG = 7.0, sourceType = "quick", unitLabel = "serving")
                database.mealEntryDao().insert(breakfast)
                database.mealEntryDao().insert(breakfast.copy(id = "today", date = LocalDate.now().toString(), calories = 900.0))
                database.foodItemDao().upsert(FoodItem(id = "oats", name = "Oats", calories = 92.5, proteinG = 3.0,
                    carbG = 15.0, fatG = 2.0, servingSize = servingGrams ?: 1.0,
                    servingUnit = if (servingGrams == null) "bowl" else "g"))
            }
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        viewModel<FoodDetailViewModel> {
                            FoodDetailViewModel(
                                FoodRepository(database.foodItemDao()), CnfRepository(activity.applicationContext),
                                OpenFoodFactsRepository(), CartRepository(), MealEntryRepository(database.mealEntryDao()),
                                RecipeRepository(database.recipeDao()), LogDateStore().apply { set(day) },
                                GoalRepository(database.goalDao()), MutableStateFlow(gramsFirst)
                            )
                        }
                        MacTrackTheme { FoodDetailScreen(source = source, id = id, onLogged = {}) }
                    }
                }
                compose.waitUntil(timeoutMillis = 10_000) {
                    compose.onAllNodes(hasText("›", substring = true)).fetchSemanticsNodes().size == 4
                }
                compose.waitForIdle()
                compose.onAllNodesWithText(expected).assertCountEquals(1)
            }
        } finally {
            database.close()
        }
    }
}
