package com.dirac.mactrack.ui.feature.foodsearch

import org.junit.Assert.assertEquals
import org.junit.Test

class ServingDisplayLabelTest {
    @Test
    fun butterServingShowsItsWeightOnce() {
        val label = "serving (2 tsp (10 g))"
        assertEquals(label, servingDisplayLabel(label, 10.0))
    }

    @Test
    fun recognizesCompactAndDecimalGramWeights() {
        assertEquals("serving (10g)", servingDisplayLabel("serving (10g)", 10.0))
        assertEquals("slice (12,5 g)", servingDisplayLabel("slice (12,5 g)", 12.5))
    }

    @Test
    fun keepsUsefulWeightsAndLeavesBaseUnitsAlone() {
        assertEquals("tsp (5 g)", servingDisplayLabel("tsp", 5.0))
        assertEquals("2 x 5 g (10 g)", servingDisplayLabel("2 x 5 g", 10.0))
        assertEquals("g", servingDisplayLabel("g", 1.0))
        assertEquals("ml", servingDisplayLabel("ml", 1.0))
        assertEquals("bowl", servingDisplayLabel("bowl", null))
    }
}
