package com.dirac.mactrack.data.food

import com.dirac.mactrack.data.entity.MealEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class LoggedNutritionTest {
    private fun nutrients(kcal: Double) = Nutrients.ZERO.copy(kcal = kcal, caffeine = kcal / 10)

    private val food = FoodDetail(
        "Renamed bar",
        listOf(
            PortionUnit("serving", nutrients(500.0), 50.0),
            PortionUnit("g", nutrients(10.0), 1.0),
            PortionUnit("piece", nutrients(70.0), null)
        ),
        defaultUnitLabel = "serving", defaultAmount = 1.0
    )
    private val entry = MealEntry(
        date = "2026-05-01", timeMinutes = 0, foodName = "Bar", amount = 2.0, quantity = 60.0, unit = "g",
        calories = 200.0, proteinG = 0.0, carbG = 0.0, fatG = 0.0, caffeineMg = 20.0, unitLabel = "serving"
    )

    @Test
    fun unitsUseTheLoggedNutritionAndWeight() {
        val detail = food.withLoggedNutrition(entry, "serving")
        assertEquals("Bar", detail.name)
        assertEquals(listOf("serving", "g"), detail.units.map { it.label })
        assertEquals(2.0, detail.defaultAmount, 0.0)
        val (serving, gram) = detail.units
        assertEquals(100.0, serving.per.kcal, 1e-9)
        assertEquals(30.0, serving.grams!!, 1e-9)
        assertEquals(100.0 / 30, gram.per.kcal, 1e-9)
        assertEquals(10.0 / 30, gram.per.caffeine, 1e-9)
    }

    @Test
    fun anEntrySavedInGramsStillConvertsToServings() {
        val gram = food.withLoggedNutrition(entry, "serving").units[1]
        val staged = stagePortion(60.0, gram)
        val inGrams = entry.copy(amount = 60.0, quantity = staged.quantity, unit = staged.unit,
            calories = staged.nutrients.kcal, unitLabel = "g")
        val serving = food.withLoggedNutrition(inGrams, "g").units.first()
        // The food's serving is 50 g now, so one serving is 50 g of the logged nutrition.
        assertEquals(200.0 * 50 / 60, serving.per.kcal, 1e-9)
    }

    @Test
    fun withoutASavedWeightOnlyTheLoggedUnitIsOffered() {
        val detail = food.withLoggedNutrition(entry.copy(quantity = 2.0, unit = "serving"), "serving")
        assertEquals(listOf("serving"), detail.units.map { it.label })
        assertEquals(100.0, detail.units.single().per.kcal, 1e-9)
    }
}
