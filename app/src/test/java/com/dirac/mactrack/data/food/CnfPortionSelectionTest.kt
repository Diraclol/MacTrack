package com.dirac.mactrack.data.food

import com.dirac.mactrack.data.cnf.CnfFood
import com.dirac.mactrack.data.cnf.CnfMeasure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CnfPortionSelectionTest {

    private val sampleFood = CnfFood(
        code = 100,
        name = "Egg, chicken, whole, raw",
        kcal = 143.0, protein = 12.6, carb = 0.7, fat = 9.5,
        fiber = 0.0, sugar = 0.4, satFat = 3.1,
        sodium = 142.0, potassium = 138.0, cholesterol = 372.0
    )

    @Test
    fun prefersHouseholdWholeUnitOverRawGramOrSpoonMeasures() {
        val measures = listOf(
            CnfMeasure("1 g", 1.0),
            CnfMeasure("1 tsp", 5.0),
            CnfMeasure("1 oz", 28.35),
            CnfMeasure("1 large", 50.0),
            CnfMeasure("100 g", 100.0)
        )
        val picked = pickPreferredCnfMeasure(measures)
        assertEquals("1 large", picked?.description)

        val detail = cnfFoodDetail(sampleFood, measures)
        assertEquals("1 large", detail.defaultUnitLabel)
        assertEquals(1.0, detail.defaultAmount, 0.01)
    }

    @Test
    fun defaultsToSliceInsteadOfWholePie() {
        val slice = CnfMeasure("1/8 pie (23cm dia)", 180.0)
        val whole = CnfMeasure("1 pie (23 cm dia)", 1437.0)
        val detail = cnfFoodDetail(sampleFood, listOf(CnfMeasure("110 g", 110.0), slice, whole))
        assertEquals(slice.description, detail.defaultUnitLabel)
        assertEquals(1437.0, detail.units.single { it.label == whole.description }.grams!!, 0.0)
    }

    @Test
    fun fallsBackTo100gWhenOnlyJunkOrRawWeightMeasuresExist() {
        val measures = listOf(
            CnfMeasure("1 g", 1.0),
            CnfMeasure("100 ml", 100.0),
            CnfMeasure("1 cubic inch", 16.4),
            CnfMeasure("as purchased, with refuse", 120.0)
        )
        assertNull(pickPreferredCnfMeasure(measures))

        val detail = cnfFoodDetail(sampleFood, measures)
        assertEquals("g", detail.defaultUnitLabel)
        assertEquals(100.0, detail.defaultAmount, 0.01)
    }
}
