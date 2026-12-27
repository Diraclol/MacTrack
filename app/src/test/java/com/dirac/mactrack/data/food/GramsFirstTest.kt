package com.dirac.mactrack.data.food

import com.dirac.mactrack.data.cnf.CnfFood
import com.dirac.mactrack.data.cnf.CnfMeasure
import com.dirac.mactrack.data.entity.FoodItem
import com.dirac.mactrack.data.entity.MealEntry
import com.dirac.mactrack.data.off.OffProduct
import com.dirac.mactrack.data.off.asFoodDetail
import com.dirac.mactrack.ui.feature.foodsearch.gramsFirstLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GramsFirstTest {
    private fun food(size: Double, unit: String) = foodItemDetail(
        FoodItem(id = "oats", name = "Oats", calories = 152.0, proteinG = 5.2, carbG = 26.8, fatG = 2.8,
            servingSize = size, servingUnit = unit)
    )

    private fun logged(amount: Double, label: String?) = MealEntry(
        date = "2026-05-01", timeMinutes = 0, foodName = "Oats", amount = amount, calories = 999.0,
        proteinG = 0.0, carbG = 0.0, fatG = 0.0, sourceType = "custom", sourceId = "oats", unitLabel = label
    )

    private fun line(food: FoodDetail, last: MealEntry? = null) =
        gramsFirstLine(if (last == null) emptyMap() else mapOf(("custom" to "oats") to last), "custom", "oats") { food }

    private fun FoodDetail.portion() = defaultAmount to defaultUnitLabel

    @Test
    fun foodNeverLoggedStartsAtOneHundredGrams() {
        assertEquals(100.0 to "g", food(40.0, "g").withGramsFirst(null)?.portion())
        assertEquals("380 cal · 13P 67C 7F · per 100 g", line(food(40.0, "g")))
    }

    @Test
    fun commonFoodStartsAtOneHundredGramsInsteadOfItsMeasure() {
        val bread = cnfFoodDetail(
            CnfFood(1, "Bread", 250.0, 9.0, 48.0, 3.0, 2.0, 5.0, 1.0, 400.0, 100.0, 0.0),
            listOf(CnfMeasure("1 slice", 35.0))
        )
        assertEquals(1.0 to "1 slice", bread.portion())
        assertEquals(100.0 to "g", bread.withGramsFirst(null)?.portion())
        assertEquals("250 cal · 9P 48C 3F · per 100 g", line(bread))
    }

    @Test
    fun brandedFoodStartsAtOneHundredGramsInsteadOfItsServing() {
        val bar = OffProduct("123", "Bar", 400.0, 10.0, 60.0, 12.0, "serving (45 g)", 1.0, 45.0, true).asFoodDetail()
        assertEquals(1.0 to "serving (45 g)", bar.portion())
        assertEquals(180.0, bar.units.first().per.kcal, 1e-9)
        assertEquals("400 cal · 10P 60C 12F · per 100 g", line(bar))
    }

    @Test
    fun loggedFoodStartsAtItsLastPortionWithTheFoodsCurrentNutrition() {
        val last = logged(2.0, "serving")
        assertEquals(2.0 to "serving", food(40.0, "g").withGramsFirst(last)?.portion())
        assertEquals("Last 2 serving · 304 cal · 10P 54C 6F", line(food(40.0, "g"), last))
    }

    @Test
    fun lastPortionInAPinnedUnitIsKept() {
        val start = requireNotNull(food(40.0, "g").withGramsFirst(logged(1.0, "cup")))
        assertEquals(1.0 to "cup", start.portion())
        assertEquals(240.0, start.units.first { it.label == "cup" }.grams)
    }

    @Test
    fun foodWithoutAGramUnitKeepsItsServing() {
        assertNull(food(1.0, "bowl").withGramsFirst(null))
        assertNull(food(250.0, "ml").withGramsFirst(null))
        assertNull(line(food(1.0, "bowl")))
    }

    @Test
    fun loggedFoodWhoseUnitIsGoneKeepsItsServingRatherThanJumpingToGrams() {
        assertNull(food(40.0, "g").withGramsFirst(logged(2.0, "1 slice")))
        assertNull(food(40.0, "g").withGramsFirst(logged(2.0, null)))
        assertNull(food(40.0, "g").withGramsFirst(logged(0.0, "serving")))
    }

    @Test
    fun settingOffLeavesTheRowAlone() {
        assertNull(gramsFirstLine(null, "custom", "oats") { error("not needed") })
    }
}
