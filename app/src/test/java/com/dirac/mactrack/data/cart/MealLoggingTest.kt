package com.dirac.mactrack.data.cart

import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.MealTemplateItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MealLoggingTest {
    // Every nutrient has its own value, so a swapped or dropped field fails the test.
    private val oats = FoodItem(
        id = "oats", name = "Oats", calories = 150.0, proteinG = 5.0, carbG = 27.0, fatG = 3.0,
        fiberG = 4.0, sugarG = 1.0, satFatG = 0.5, sodiumMg = 2.0, potassiumMg = 140.0,
        cholesterolMg = 6.0, caffeineMg = 7.0, servingSize = 40.0, servingUnit = "g"
    )
    private val item = MealTemplateItem(templateId = "m", foodId = "oats", amount = 2.0)

    @Test
    fun aMealFoodBecomesAFrozenEntryWithItsSource() = runBlocking {
        val cart = mealCartItems(listOf(item)) { oats }!!.single()
        val entry = cart.toMealEntry("2026-05-04", 8 * 60)
        assertEquals(cart.id, entry.id)
        assertEquals("2026-05-04", entry.date)
        assertEquals(480, entry.timeMinutes)
        assertEquals("Oats", entry.foodName)
        assertEquals(listOf(2.0, 80.0), listOf(entry.amount, entry.quantity))
        assertEquals(listOf("g", "serving"), listOf(entry.unit, entry.unitLabel))
        assertEquals(listOf("custom", "oats"), listOf(entry.sourceType, entry.sourceId))
        assertEquals(
            listOf(300.0, 10.0, 54.0, 6.0, 8.0, 2.0, 1.0, 4.0, 280.0, 12.0, 14.0),
            with(entry) {
                listOf(calories, proteinG, carbG, fatG, fiberG, sugarG, satFatG, sodiumMg, potassiumMg, cholesterolMg, caffeineMg)
            }
        )
    }

    @Test
    fun aMealWithAMissingFoodOrNoFoodsIsNeverPartlyLogged() = runBlocking {
        val gone = item.copy(id = "2", foodId = "gone")
        assertNull(mealCartItems(listOf(item, gone)) { id -> oats.takeIf { it.id == id } })
        assertNull(mealCartItems(emptyList()) { oats })
    }
}
